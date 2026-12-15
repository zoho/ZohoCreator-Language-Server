package com.zoho.deluge.langserver;

import java.net.URI;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.zoho.deluge.langserver.util.DelugeLanguageServerException;
import com.zoho.deluge.langserver.document.DocumentAnalysisCache;
import com.zoho.deluge.langserver.document.DocumentStore;
import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.provider.ApplicationDeclarationProvider;
import com.zoho.deluge.langserver.v1.provider.CompletionProvider;
import com.zoho.deluge.langserver.v1.provider.DeclarationProvider;
import com.zoho.deluge.langserver.v1.provider.HoverProvider;
import com.zoho.deluge.langserver.v1.provider.SignatureHelpProvider;
import com.zoho.deluge.langserver.v1.provider.navigation.SymbolRename;
import com.zoho.deluge.langserver.v1.provider.script.ScriptAnalysis;
import com.zoho.deluge.langserver.v1.provider.script.ScriptBlock;
import org.eclipse.lsp4j.*;
import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.jsonrpc.ResponseErrorException;
import org.eclipse.lsp4j.jsonrpc.messages.Either;
import org.eclipse.lsp4j.jsonrpc.messages.Either3;
import org.eclipse.lsp4j.jsonrpc.messages.ResponseError;
import org.eclipse.lsp4j.jsonrpc.messages.ResponseErrorCode;
import org.eclipse.lsp4j.services.TextDocumentService;

public class DelugeTextDocumentService implements TextDocumentService {

    private static final Logger LOGGER = Logger.getLogger(DelugeTextDocumentService.class.getName());

    private static final String RETURN_TYPE   = "returnType";
    private static final String FUNCTION_NAME = "functionName";

    private final DelugeLanguageServer         langServer;
    private final FileContentsTracker          fileContentsTracker = new FileContentsTracker();
    private final DocumentStore                documents = fileContentsTracker.documents();
    private final DocumentAnalysisCache        analysis  = fileContentsTracker.analysis();
    private final WorkspaceFileScanner         fileScanner = fileContentsTracker.getWorkspaceFileScanner();
    private final AppFileValidator             appFileValidator;
    private final CrossFileRevalidationTracker revalidationTracker = new CrossFileRevalidationTracker();
    private final FileValidationPipeline       pipeline;
    private final ValidationResultSink         sink;
    private final DependencyResolver           dependencyResolver;
    private final AppDiagnosticsScanner        appDiagnosticsScanner;
    private final ValidationQueue              validationQueue;
    private final WorkspaceScanManager         workspaceScanManager;
    private final ExternalFileEventHandler     externalFileEventHandler;
    private final ScriptBlockLocator           scriptBlocks;
    private final DocumentOutline              outline;

    private final Map<URI, ScriptAnalysis>     scriptAnalyses = new java.util.concurrent.ConcurrentHashMap<>();

    public DelugeTextDocumentService(DelugeLanguageServer delugeLanguageServer) {
        this.langServer         = delugeLanguageServer;
        this.appFileValidator   = new AppFileValidator(fileContentsTracker, langServer);
        this.scriptBlocks       = new ScriptBlockLocator(appFileValidator, fileContentsTracker);
        this.outline            = new DocumentOutline(scriptBlocks, fileContentsTracker);
        this.pipeline           = new FileValidationPipeline(fileContentsTracker, appFileValidator, langServer);
        this.sink               = new ValidationResultSink(revalidationTracker, langServer);
        this.dependencyResolver = new DependencyResolver(documents, fileContentsTracker.getSymbolTable(),
                revalidationTracker, appFileValidator);
        this.appDiagnosticsScanner = new AppDiagnosticsScanner(
                fileContentsTracker, appFileValidator, revalidationTracker, pipeline, sink, langServer);

        this.validationQueue = new ValidationQueue(documents,
                uri -> validateOpenFile(uri, false, false, DiagnosticChannel.ALL),
                appDiagnosticsScanner::validateAndPublish);
        this.workspaceScanManager = new WorkspaceScanManager(
                documents, fileContentsTracker.getSymbolTable(), fileScanner,
                revalidationTracker, appDiagnosticsScanner, validationQueue);
        this.externalFileEventHandler = new ExternalFileEventHandler(
                fileContentsTracker.getSymbolTable(), fileScanner,
                appFileValidator, revalidationTracker, appDiagnosticsScanner,
                sink, dependencyResolver, validationQueue, langServer);
    }

    @Override
    public void didOpen(DidOpenTextDocumentParams params) {
        try {
            documents.open(params);
            String uri = params.getTextDocument().getUri();
            URI documentURI = DocumentStore.parseDocumentUri(uri);

            workspaceScanManager.ensureAppScanned(documentURI);
            validateOpenFile(documentURI, false, true, DiagnosticChannel.ALL);
        } catch (DelugeLanguageServerException dEx) {
            LOGGER.log(Level.SEVERE, "DelugeLanguageServerException in didOpen", dEx);
            langServer.close(dEx);
        } catch (Exception ex) {
            LOGGER.log(Level.SEVERE, "Exception in didOpen", ex);
        }
    }

    @Override
    public void didChange(DidChangeTextDocumentParams params) {
        try {

            analysis.invalidateSemanticOnEdit(
                    DocumentStore.parseDocumentUri(params.getTextDocument().getUri()), params.getContentChanges());
            documents.change(params);
            String url = params.getTextDocument().getUri();
            URI documentURI = DocumentStore.parseDocumentUri(url);
            boolean semantic = false;
            if (url.contains("semantic=")) {
                semantic = Boolean.parseBoolean(url.substring(url.indexOf("semantic=") + 9));
            } else if (url.contains("function=")) {
                JsonObject details = new JsonParser().parse(
                        url.substring(url.indexOf("function=") + 9)).getAsJsonObject();
                if (details.has(RETURN_TYPE))   { langServer.getFunctionDetails().addProperty(RETURN_TYPE, details.get(RETURN_TYPE).getAsString()); }
                if (details.has(FUNCTION_NAME)) { langServer.getFunctionDetails().addProperty(FUNCTION_NAME, details.get(FUNCTION_NAME).getAsString()); }
                if (details.has("args"))        { langServer.getFunctionDetails().add("args", details.get("args").getAsJsonArray()); }
                return;
            }
            validateOpenFile(documentURI, semantic, true, DiagnosticChannel.ALL);
        } catch (DelugeLanguageServerException dEx) {
            LOGGER.log(Level.SEVERE, "DelugeLanguageServerException in didChange", dEx);
            langServer.close(dEx);
        } catch (Exception ex) {
            LOGGER.log(Level.SEVERE, "Exception in didChange", ex);
        }
    }

    @Override
    public void didClose(DidCloseTextDocumentParams params) {
        URI uri = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        appFileValidator.invalidateTypeCache(uri);
        revalidationTracker.remove(uri);
        if ("file".equals(uri.getScheme())) {
            try {
                if (!new java.io.File(uri).exists()) {
                    langServer.getLanguageClient().publishDiagnostics(
                            new PublishDiagnosticsParams(uri.toString(), Collections.emptyList()));
                    langServer.getLanguageClient().publishDiagnostics(
                            new PublishDiagnosticsParams(uri.toString() + "?semantic=true", Collections.emptyList()));
                }
            } catch (Exception e) {  }
        }
        documents.close(uri);
        analysis.evict(uri);
        scriptBlocks.evict(uri);
        scriptAnalyses.remove(uri);
        fileScanner.onDocumentClosed(uri);
    }

    @Override
    public void didSave(DidSaveTextDocumentParams params) {}

    @Override
    public CompletableFuture<Either<List<CompletionItem>, CompletionList>> completion(CompletionParams params) {
        URI fileURI = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        ScriptAnalysis script = scriptAt(fileURI, params.getPosition());
        if (script == null) {
            return CompletableFuture.completedFuture(Either.forLeft(Collections.emptyList()));
        }
        return CompletionProvider.provideCompletion(script, params.getPosition());
    }

    private ScriptAnalysis analyse(URI fileURI, ScriptBlock block) {
        ScriptAnalysis cached = scriptAnalyses.get(fileURI);
        if (cached != null && cached.block().equals(block)) {
            return cached;
        }
        ScriptAnalysis fresh = ScriptAnalysis.of(block, fileContentsTracker.getAppSymbolTable(fileURI));
        scriptAnalyses.put(fileURI, fresh);
        return fresh;
    }

    private ScriptAnalysis scriptAt(URI fileURI, Position position) {
        try {
            String content = documents.getContents(fileURI);
            ScriptBlock block = scriptBlocks.blockAt(appFileValidator.cachedFileType(fileURI), fileURI, content, position);
            return block != null ? analyse(fileURI, block) : null;
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, "Could not analyse the script at " + fileURI + " " + position, e);
            return null;
        }
    }

    @Override
    public CompletableFuture<Either<List<? extends Location>, List<? extends LocationLink>>> declaration(DeclarationParams params) {
        URI fileURI = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        Position position = params.getPosition();

        return fileTypeDeclaration(params).thenApply(found -> {
            List<? extends Location> local = found.isLeft() ? found.getLeft() : null;
            if ((local != null && !local.isEmpty()) || (found.isRight() && !found.getRight().isEmpty())) {
                return found;
            }
            return Either.forLeft(com.zoho.deluge.langserver.v1.provider.navigation.SymbolNavigation
                    .declaration(fileContentsTracker, fileURI, position));
        });
    }

    @Override
    public CompletableFuture<Either<List<? extends Location>, List<? extends LocationLink>>> definition(DefinitionParams params) {
        return declaration(new DeclarationParams(params.getTextDocument(), params.getPosition()));
    }

    @Override
    public CompletableFuture<List<? extends Location>> references(ReferenceParams params) {
        URI fileURI = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        boolean includeDeclaration = params.getContext() != null && params.getContext().isIncludeDeclaration();
        return CompletableFuture.supplyAsync(() -> com.zoho.deluge.langserver.v1.provider.navigation.SymbolNavigation
                .references(fileContentsTracker, fileURI, params.getPosition(), includeDeclaration));
    }

    @Override
    public CompletableFuture<SignatureHelp> signatureHelp(SignatureHelpParams params) {
        URI fileURI = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        ScriptAnalysis script = scriptAt(fileURI, params.getPosition());
        return CompletableFuture.completedFuture(script != null ? SignatureHelpProvider.provide(script, params.getPosition()) : null);
    }

    @Override
    public CompletableFuture<List<Either<SymbolInformation, DocumentSymbol>>> documentSymbol(DocumentSymbolParams params) {
        URI fileURI = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        return CompletableFuture.supplyAsync(() -> {
            List<Either<SymbolInformation, DocumentSymbol>> out = new ArrayList<>();
            String content = fileContentsTracker.getContents(fileURI);
            for (DocumentSymbol symbol : outline.symbols(appFileValidator.cachedFileType(fileURI), fileURI, content)) {
                out.add(Either.forRight(symbol));
            }
            return out;
        });
    }

    @Override
    public CompletableFuture<Either3<Range, PrepareRenameResult, PrepareRenameDefaultBehavior>> prepareRename(PrepareRenameParams params) {
        URI fileURI = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        return CompletableFuture.supplyAsync(() -> {
            ScriptAnalysis script = scriptAt(fileURI, params.getPosition());
            Token variable = script != null ? script.variableTokenAt(script.block().toLocal(params.getPosition())) : null;
            if (variable != null) {
                return Either3.forFirst(script.block().toFile(tokenRange(variable)));
            }
            Range symbol = SymbolRename.nameRange(fileContentsTracker, fileURI, params.getPosition());
            return symbol != null ? Either3.forFirst(symbol) : null;
        });
    }

    @Override
    public CompletableFuture<WorkspaceEdit> rename(RenameParams params) {
        URI fileURI = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        String newName = params.getNewName();
        return CompletableFuture.supplyAsync(() -> {
            try {
                ScriptAnalysis script = scriptAt(fileURI, params.getPosition());
                Token variable = script != null ? script.variableTokenAt(script.block().toLocal(params.getPosition())) : null;
                if (variable != null) {
                    return renameVariable(fileURI, script, variable.getText(), newName);
                }
                return SymbolRename.rename(fileContentsTracker, fileURI, params.getPosition(), newName,
                        langServer.clientSupportsResourceOperation(ResourceOperationKind.Rename));
            } catch (SymbolRename.RenameRejected e) {
                throw new ResponseErrorException(new ResponseError(ResponseErrorCode.InvalidRequest, e.getMessage(), null));
            }
        });
    }

    private static WorkspaceEdit renameVariable(URI fileURI, ScriptAnalysis script, String oldName, String newName) {
        if (newName == null || !newName.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new SymbolRename.RenameRejected("'" + newName + "' is not a valid variable name");
        }
        if (!newName.equals(oldName) && script.declaredVariables().containsKey(newName)) {
            throw new SymbolRename.RenameRejected("A variable named '" + newName + "' already exists here");
        }
        List<TextEdit> edits = new ArrayList<>();
        for (Range r : script.variableOccurrences(oldName)) {
            edits.add(new TextEdit(script.block().toFile(r), newName));
        }
        return new WorkspaceEdit(Map.of(fileURI.toString(), edits));
    }

    private static Range tokenRange(Token t) {
        int line = t.getLine() - 1;
        int col = t.getCharPositionInLine();
        return new Range(new Position(line, col), new Position(line, col + t.getText().length()));
    }

    @Override
    public CompletableFuture<List<Either<Command, CodeAction>>> codeAction(CodeActionParams params) {
        URI fileURI = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        return CompletableFuture.supplyAsync(() -> {
            List<Diagnostic> diagnostics = params.getContext() != null ? params.getContext().getDiagnostics() : null;
            List<Either<Command, CodeAction>> out = new ArrayList<>();
            for (CodeAction action : QuickFixes.actions(fileURI, fileContentsTracker.getContents(fileURI), diagnostics,
                    fileContentsTracker.getAppSymbolTable(fileURI), this::scriptAt,
                    langServer.clientSupportsResourceOperation(ResourceOperationKind.Create))) {
                out.add(Either.forRight(action));
            }
            return out;
        });
    }

    private CompletableFuture<Either<List<? extends Location>, List<? extends LocationLink>>> fileTypeDeclaration(DeclarationParams params) {
        URI fileURI = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());

        return CompletableFuture.supplyAsync(() -> {
            ScriptAnalysis script = scriptAt(fileURI, params.getPosition());
            return script != null
                    ? DeclarationProvider.provideDeclaration(script, fileURI, params, langServer.getClient())
                    : Collections.<Location>emptyList();
        }).thenCompose(variables -> !variables.isEmpty()
                ? CompletableFuture.completedFuture(Either.<List<? extends Location>, List<? extends LocationLink>>forLeft(variables))
                : fileStructureDeclaration(params));
    }

    private CompletableFuture<Either<List<? extends Location>, List<? extends LocationLink>>> fileStructureDeclaration(DeclarationParams params) {
        URI fileURI = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        DelugeFileType fileType = appFileValidator.cachedFileType(fileURI);
        if (fileType == DelugeFileType.REPORT) {
            return CompletableFuture.supplyAsync(() -> Either.forLeft(ApplicationDeclarationProvider.provideReportDeclaration(fileContentsTracker, params)));
        }
        if (fileType == DelugeFileType.NEW_REPORT) {
            return CompletableFuture.supplyAsync(() -> Either.forLeft(ApplicationDeclarationProvider.provideNewReportDeclaration(fileContentsTracker, params)));
        }
        if (fileType == DelugeFileType.VIEW) {
            return CompletableFuture.supplyAsync(() -> Either.forLeft(ApplicationDeclarationProvider.provideViewDeclaration(fileContentsTracker, params)));
        }
        if (fileType == DelugeFileType.FORM) {
            return CompletableFuture.supplyAsync(() -> Either.forLeft(ApplicationDeclarationProvider.provideFormDeclaration(fileContentsTracker, params)));
        }
        if (fileType == DelugeFileType.PAGE_DS) {
            return CompletableFuture.supplyAsync(() -> Either.forLeft(DeclarationProvider.providePageDsDeclaration(fileContentsTracker, params, fileURI)));
        }
        return CompletableFuture.completedFuture(Either.forLeft(Collections.emptyList()));
    }

    @Override
    public CompletableFuture<Hover> hover(HoverParams params) {
        URI fileURI = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        ScriptAnalysis script = scriptAt(fileURI, params.getPosition());
        if (script == null) {
            return CompletableFuture.completedFuture(null);
        }
        return HoverProvider.provideHover(script, params, langServer.getClient(), langServer.getEditor());
    }

    private void validateOpenFile(URI documentURI, boolean semantic, boolean cascade,
                                  DiagnosticChannel channel) {
        String content = documents.getContents(documentURI);
        if (content == null) { return; }
        FileValidationPipeline.Result result = pipeline.validate(
                documentURI, content, FileValidationPipeline.Options.editor(semantic));
        if (result.failed()) { return; }
        sink.publish(documentURI, result.diagnostics(), semantic, channel);
        sink.record(documentURI, result);
        if (cascade && !result.events().isEmpty()) {
            validationQueue.enqueue(dependencyResolver.resolve(result.events()));
        }
    }

    public void initWorkspace(String rootPath) {

        sink.diskCache().clear();
        fileScanner.initialScan(rootPath);
        workspaceScanManager.execute(() -> {
            workspaceScanManager.runWorkspaceScan();
            workspaceScanManager.validateDeferredRelatedForms();
        });
    }

    void scheduleWorkspaceScan(boolean debounce) {
        workspaceScanManager.scheduleWorkspaceScan(debounce);
    }

    void handleExternalFileCreated(URI fileUri) {
        externalFileEventHandler.handleExternalFileCreated(fileUri);
    }

    void handleExternalFileDeleted(URI fileUri) {
        externalFileEventHandler.handleExternalFileDeleted(fileUri);
        sink.forget(fileUri);
    }

    void handleExternalFolderDeleted(URI folderUri) {
        if (folderUri.getPath() == null) {
            return;
        }
        java.nio.file.Path folder = java.nio.file.Paths.get(folderUri.getPath());
        Set<URI> files = new TreeSet<>(sink.knownFilesUnder(folder));
        for (URI open : documents.getOpenURIs()) {
            if (AppDiagnosticsScanner.isUnder(open, folder)) {
                files.add(open);
            }
        }
        for (var cached : sink.diskCache().entriesUnder(folder).values()) {
            files.add(cached.uri());
        }
        var app = fileContentsTracker.getSymbolTable().getAppForDocument(folderUri);
        if (app != null) {
            for (var form : app.getForms().values()) {
                if (form.getSourceUri() != null && AppDiagnosticsScanner.isUnder(form.getSourceUri(), folder)) {
                    files.add(form.getSourceUri());
                }
            }
        }
        for (URI file : files) {
            handleExternalFileDeleted(file);
        }
    }

    void handleExternalFileChanged(URI fileUri) {
        if (documents.isOpen(fileUri)) {
            return;
        }
        validationQueue.execute(() -> {
            FileValidationPipeline.Result result = appDiagnosticsScanner.validateResult(
                    fileUri, com.zoho.deluge.langserver.util.ContentSource.DISK_ONLY);
            if (result == null) {
                return;
            }
            sink.publish(fileUri, result.diagnostics(), false, DiagnosticChannel.ALL);
            if (!result.events().isEmpty()) {
                validationQueue.enqueue(dependencyResolver.resolve(result.events()));
            }
        });
    }

    public void scanAppDirectoryForDiagnostics(java.nio.file.Path appDir) {
        Set<URI> openUris = new HashSet<>(documents.getOpenURIs());
        appDiagnosticsScanner.scanAppDirectory(appDir, AppDiagnosticsScanner.ScanPolicy.diskSnapshot(openUris));
        workspaceScanManager.markAppScanned(appDir);
        restoreOpenFilesInApp(appDir, openUris);
    }

    public record AppDiagnostics(Map<String, List<Diagnostic>> diagnostics, String scan, int revalidatedFiles) {}

    public AppDiagnostics diagnosticsForApp(java.nio.file.Path appDir, boolean fullScan) throws Exception {
        java.nio.file.Path dir = appDir.toAbsolutePath().normalize();
        return validationQueue.call(() -> computeAppDiagnostics(dir, fullScan));
    }

    private AppDiagnostics computeAppDiagnostics(java.nio.file.Path appDir, boolean fullScan) {
        DiskDiagnosticsCache cache = sink.diskCache();
        Map<String, DiskDiagnosticsCache.Stamp> onDisk = AppDiagnosticsScanner.listAppFiles(appDir);
        Map<String, DiskDiagnosticsCache.Entry> cached = cache.entriesUnder(appDir);
        List<ChangeEvent> events = new ArrayList<>();
        int revalidated = 0;

        for (Map.Entry<String, DiskDiagnosticsCache.Entry> e : cached.entrySet()) {
            if (!onDisk.containsKey(e.getKey())) {
                URI gone = e.getValue().uri();
                events.addAll(externalFileEventHandler.collecting(() -> externalFileEventHandler.handleExternalFileDeleted(gone)));
                sink.forget(gone);
                revalidated++;
            }
        }

        Set<URI> openUris = new HashSet<>();
        Set<String> openPaths = new HashSet<>();
        for (URI open : documents.getOpenURIs()) {
            java.io.File f = DiskDiagnosticsCache.asFile(open);

            if (f != null && AppDiagnosticsScanner.isUnder(open, appDir)
                    && CreatorApplicationDirectorySchema.isApplicationFile(f.getName())) {
                openUris.add(open);
                openPaths.add(f.getPath());
            }
        }

        String scan;
        if (fullScan || cached.isEmpty()) {
            if (fullScan) {

                fileScanner.resetApp(appDir.toFile());
            }
            scanAppDirectoryForDiagnostics(appDir);
            scan = "full";
            revalidated = onDisk.size();
        } else {

            Set<URI> unsaved = new HashSet<>();
            for (URI open : openUris) {
                java.io.File file = DiskDiagnosticsCache.asFile(open);
                DiskDiagnosticsCache.Entry entry = cache.get(file);
                String disk = documents.readFileContents(file, com.zoho.deluge.langserver.util.ContentSource.DISK_ONLY);
                if (disk != null && disk.equals(documents.getContents(open)) && entry != null
                        && entry.matches(DiskDiagnosticsCache.Stamp.of(file))) {
                    continue;
                }
                unsaved.add(open);
            }
            for (URI open : unsaved) {
                FileValidationPipeline.Result result = appDiagnosticsScanner.validateResult(
                        open, com.zoho.deluge.langserver.util.ContentSource.DISK_ONLY);
                if (result != null) {
                    sink.publish(open, result.diagnostics(), false, DiagnosticChannel.MCP);
                    events.addAll(result.events());
                }
            }

            List<URI> changed = new ArrayList<>();
            for (Map.Entry<String, DiskDiagnosticsCache.Stamp> f : onDisk.entrySet()) {
                if (openPaths.contains(f.getKey())) {
                    continue;
                }
                DiskDiagnosticsCache.Entry entry = cached.get(f.getKey());
                if (entry == null || !entry.matches(f.getValue())) {
                    URI uri = new java.io.File(f.getKey()).toURI();
                    if (entry == null) {

                        events.addAll(externalFileEventHandler.collecting(() -> externalFileEventHandler.handleExternalFileCreated(uri)));
                    }
                    changed.add(uri);
                }
            }

            changed.sort(java.util.Comparator.comparingInt(DelugeTextDocumentService::validationOrder)
                    .thenComparing(URI::toString));
            Set<URI> done = new HashSet<>();
            for (URI uri : changed) {
                FileValidationPipeline.Result result = appDiagnosticsScanner.validateResult(
                        uri, com.zoho.deluge.langserver.util.ContentSource.DISK_ONLY);
                if (result != null) {
                    sink.publish(uri, result.diagnostics(), false, DiagnosticChannel.ALL);
                    events.addAll(result.events());
                }
                done.add(uri);
            }

            for (URI dependent : dependencyResolver.resolve(events)) {
                if (done.contains(dependent) || documents.isOpen(dependent)
                        || !AppDiagnosticsScanner.isUnder(dependent, appDir)) {
                    continue;
                }
                appDiagnosticsScanner.validateAndPublish(dependent,
                        com.zoho.deluge.langserver.util.ContentSource.DISK_ONLY, DiagnosticChannel.ALL);
                done.add(dependent);
            }
            revalidated += done.size();

            for (URI open : unsaved) {
                validateOpenFile(open, false, true, DiagnosticChannel.EDITOR);
            }
            scan = revalidated == 0 ? "cached" : "verified";
        }

        Map<String, List<Diagnostic>> out = new java.util.TreeMap<>();
        for (DiskDiagnosticsCache.Entry entry : cache.entriesUnder(appDir).values()) {
            java.io.File f = DiskDiagnosticsCache.asFile(entry.uri());
            out.put(f != null ? f.toPath().toUri().toString() : entry.uri().toString(), entry.diagnostics());
        }
        return new AppDiagnostics(out, scan, revalidated);
    }

    private static int validationOrder(URI uri) {
        String path = uri.getPath() != null ? uri.getPath().toLowerCase(java.util.Locale.ROOT) : "";
        if (path.contains(CreatorApplicationDirectorySchema.segment(CreatorApplicationDirectorySchema.FORM_SUBDIR))) {
            return 0;
        }
        return path.contains(CreatorApplicationDirectorySchema.segment(CreatorApplicationDirectorySchema.REPORT_DEVICES_SUBDIR)) ? 2 : 1;
    }

    private void restoreOpenFilesInApp(java.nio.file.Path appDir, Set<URI> openUris) {
        for (URI openUri : openUris) {
            if (AppDiagnosticsScanner.isUnder(openUri, appDir)) {
                validateOpenFile(openUri, false, false, DiagnosticChannel.EDITOR);
            }
        }
    }

    public FileContentsTracker getFileContentsTracker() { return fileContentsTracker; }
}
