package com.zoho.deluge.langserver;

import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.zoho.deluge.langserver.util.DelugeLanguageServerException;
import com.zoho.deluge.langserver.v1.client.EditorInterface;
import com.zoho.deluge.langserver.v1.util.ProviderUtil;
import org.eclipse.lsp4j.ClientCapabilities;
import org.eclipse.lsp4j.CodeActionKind;
import org.eclipse.lsp4j.CodeActionOptions;
import org.eclipse.lsp4j.CompletionOptions;
import org.eclipse.lsp4j.DidChangeWatchedFilesRegistrationOptions;
import org.eclipse.lsp4j.FileSystemWatcher;
import org.eclipse.lsp4j.InitializeParams;
import org.eclipse.lsp4j.InitializeResult;
import org.eclipse.lsp4j.InitializedParams;
import org.eclipse.lsp4j.Registration;
import org.eclipse.lsp4j.RenameOptions;
import org.eclipse.lsp4j.RegistrationParams;
import org.eclipse.lsp4j.ServerCapabilities;
import org.eclipse.lsp4j.SignatureHelpOptions;
import org.eclipse.lsp4j.TextDocumentSyncKind;
import org.eclipse.lsp4j.WatchKind;
import org.eclipse.lsp4j.WorkspaceClientCapabilities;
import org.eclipse.lsp4j.WorkspaceEditCapabilities;
import org.eclipse.lsp4j.WorkspaceFoldersOptions;
import org.eclipse.lsp4j.WorkspaceServerCapabilities;
import org.eclipse.lsp4j.jsonrpc.messages.Either;
import org.eclipse.lsp4j.services.LanguageClient;
import org.eclipse.lsp4j.services.LanguageClientAware;
import org.eclipse.lsp4j.services.LanguageServer;
import org.eclipse.lsp4j.services.TextDocumentService;
import org.eclipse.lsp4j.services.WorkspaceService;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import org.eclipse.lsp4j.WorkspaceFolder;

public class DelugeLanguageServer implements LanguageServer, LanguageClientAware {

    private static final Logger LOGGER = Logger.getLogger(DelugeLanguageServer.class.getName());

    private final EditorInterface editor;
    private LanguageClient languageClient;
    private final DelugeTextDocumentService delugeTextDocumentService;
    private final DelugeWorkSpaceService delugeWorkspaceService;

    private String serviceName;
    private String scopeId;
    private String client;
    private JsonObject functionDetails;
    private boolean isCreator;

    private java.util.List<String> resourceOperations = java.util.List.of();

    public DelugeLanguageServer(EditorInterface editor) {
        this.delugeTextDocumentService = new DelugeTextDocumentService(this);
        this.delugeWorkspaceService = new DelugeWorkSpaceService(delugeTextDocumentService);
        this.editor = editor;
    }

    @Override
    public CompletableFuture<InitializeResult> initialize(InitializeParams params) {

        CompletionOptions completionOptions = new CompletionOptions(false, Arrays.asList(".", "["));
        ServerCapabilities capabilities = new ServerCapabilities();
        capabilities.setCompletionProvider(completionOptions);
        capabilities.setTextDocumentSync(TextDocumentSyncKind.Full);
        capabilities.setDeclarationProvider(true);

        capabilities.setDefinitionProvider(true);
        capabilities.setReferencesProvider(true);
        capabilities.setHoverProvider(true);
        capabilities.setSignatureHelpProvider(new SignatureHelpOptions(Arrays.asList("(", ",")));
        capabilities.setDocumentSymbolProvider(true);
        capabilities.setRenameProvider(new RenameOptions(true));
        capabilities.setCodeActionProvider(new CodeActionOptions(Arrays.asList(CodeActionKind.QuickFix)));
        resourceOperations = resourceOperationsOf(params);

        WorkspaceFoldersOptions workspaceFoldersOptions = new WorkspaceFoldersOptions();
        workspaceFoldersOptions.setSupported(true);
        workspaceFoldersOptions.setChangeNotifications(Either.forLeft("workspace/didChangeWatchedFiles"));
        WorkspaceServerCapabilities workspaceCaps = new WorkspaceServerCapabilities();
        workspaceCaps.setWorkspaceFolders(workspaceFoldersOptions);
        capabilities.setWorkspace(workspaceCaps);
        InitializeResult result = new InitializeResult(capabilities);

        if (params.getInitializationOptions() != null && params.getInitializationOptions() != JsonNull.INSTANCE) {
            setInitializeOptions(params);
        }
        initWorkspaceFromParams(params);
        return CompletableFuture.completedFuture(result);
    }

    private static java.util.List<String> resourceOperationsOf(InitializeParams params) {
        ClientCapabilities caps = params.getCapabilities();
        WorkspaceClientCapabilities workspace = caps != null ? caps.getWorkspace() : null;
        WorkspaceEditCapabilities edit = workspace != null ? workspace.getWorkspaceEdit() : null;
        return edit != null && edit.getResourceOperations() != null ? edit.getResourceOperations() : java.util.List.of();
    }

    public boolean clientSupportsResourceOperation(String kind) {
        return resourceOperations.contains(kind);
    }

    @Override
    public void initialized(InitializedParams params) {

        try {
            FileSystemWatcher watcher = new FileSystemWatcher(Either.forLeft("**/*.{ds,dscript,dshtml,dszml,zml}"));
            watcher.setKind(WatchKind.Create | WatchKind.Change | WatchKind.Delete);

            FileSystemWatcher folderDeletes = new FileSystemWatcher(Either.forLeft("**/*"));
            folderDeletes.setKind(WatchKind.Delete);
            DidChangeWatchedFilesRegistrationOptions options = new DidChangeWatchedFilesRegistrationOptions(
                    java.util.List.of(watcher, folderDeletes));
            Registration registration = new Registration("deluge-file-watcher", "workspace/didChangeWatchedFiles", options);
            languageClient.registerCapability(new RegistrationParams(Collections.singletonList(registration)));
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Failed to register file watcher", ex);
        }
    }

    private void setInitializeOptions(InitializeParams params) {
        try {
            JsonObject initialParam = (JsonObject) params.getInitializationOptions();
            LOGGER.log(Level.INFO, "::: initialize Option ::: {0}", initialParam);
            this.serviceName = initialParam.has("serviceName") ? initialParam.get("serviceName").getAsString() : null;
            this.scopeId = initialParam.has("scopeId") ? initialParam.get("scopeId").getAsString() : null;
            this.client = initialParam.has("client") ? initialParam.get("client").getAsString() : null;

            if (initialParam.has("function")) {
                this.functionDetails = initialParam.get("function").getAsJsonObject();
            }
            if (this.serviceName != null && this.serviceName.equals(ProviderUtil.ZOHO_CREATOR)) {
                this.isCreator = true;
            }

        } catch (Exception ex) {
            LOGGER.log(Level.SEVERE, "Exception Occurred in Initialization", ex);
            this.functionDetails = null;
        }
    }

    private void initWorkspaceFromParams(InitializeParams params) {
        try {
            String rootPath = null;
            if (params.getWorkspaceFolders() != null && !params.getWorkspaceFolders().isEmpty()) {
                WorkspaceFolder folder = params.getWorkspaceFolders().get(0);
                String uri = folder.getUri();
                if (uri != null && uri.startsWith("file://")) {
                    rootPath = java.net.URI.create(uri).getPath();
                }
            }
            if (rootPath == null && params.getRootUri() != null) {
                String uri = params.getRootUri();
                if (uri.startsWith("file://")) {
                    rootPath = java.net.URI.create(uri).getPath();
                }
            }
            if (rootPath != null) {
                delugeTextDocumentService.initWorkspace(rootPath);
            }
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Failed to scan workspace for app/form discovery", ex);
        }
    }

    @Override
    public CompletableFuture<Object> shutdown() {

        System.exit(0);
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public void exit() {
        LOGGER.log(Level.INFO, "languageServer exit");
    }

    @Override
    public TextDocumentService getTextDocumentService() {
        return delugeTextDocumentService;
    }

    @Override
    public WorkspaceService getWorkspaceService() {
        return delugeWorkspaceService;
    }

    public LanguageClient getLanguageClient() {
        return this.languageClient;
    }

    @Override
    public void connect(LanguageClient client) {
        this.languageClient = client;
    }

    public void close(DelugeLanguageServerException dEx) {
        editor.close(dEx);
    }

    public String getServiceName() {
        return serviceName;
    }

    public String getScopeId() {
        return scopeId;
    }

    public JsonObject getFunctionDetails() {
        return functionDetails;
    }

    public String getClient() {
        return client;
    }

    public boolean isCreator() {
        return isCreator;
    }

    public EditorInterface getEditor() {
        return editor;
    }

}
