package com.zoho.deluge.langserver;

import com.zoho.deluge.langserver.v1.util.ScriptParsing;
import com.zoho.deluge.langserver.util.ContentSource;
import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.CreatorApplicationAnalyzer;
import com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser;
import com.zoho.deluge.langserver.v1.compiler.page.DsHtmlValidation;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeErrorListener;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeSyntaxError;
import org.antlr.v4.runtime.CommonTokenStream;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;
import org.json.JSONObject;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

final class FileValidationPipeline {

    private static final Logger LOGGER = Logger.getLogger(FileValidationPipeline.class.getName());

    record Options(ContentSource source, boolean editorState, boolean semantic) {
        static Options editor(boolean semantic) {
            return new Options(ContentSource.EDITOR_THEN_DISK, true, semantic);
        }
        static Options closed(ContentSource source) {
            return new Options(source, false, false);
        }
    }

    record Result(List<Diagnostic> diagnostics, DelugeFileType fileType,
                  List<ChangeEvent> events, boolean failed) {}

    private final FileContentsTracker  fileContentsTracker;
    private final AppFileValidator     appFileValidator;
    private final DelugeLanguageServer langServer;

    FileValidationPipeline(FileContentsTracker fileContentsTracker,
                           AppFileValidator appFileValidator,
                           DelugeLanguageServer langServer) {
        this.fileContentsTracker = fileContentsTracker;
        this.appFileValidator    = appFileValidator;
        this.langServer          = langServer;
    }

    Result validate(URI uri, String content, Options opts) {
        List<Diagnostic> diagnostics = new ArrayList<>();
        List<ChangeEvent> events = new ArrayList<>();
        DelugeFileType fileType = DelugeFileType.INVALID_FILE;
        try {

            AppSymbolTable preAppTable = appTableFor(uri);
            if (preAppTable != null) {
                preAppTable.clearReferencesFrom(uri);
                appFileValidator.registerReportUsedLocation(uri);
            }
            fileType = appFileValidator.detectFileType(uri, content);
            if (opts.editorState()) {
                appFileValidator.putTypeCache(uri, fileType);
            }

            List<SymbolReferenceIndex.Kind> declared = declaredKinds(fileType);
            Map<SymbolReferenceIndex.Kind, Map<String, String>> before = snapshot(preAppTable, declared);
            if (preAppTable != null && fileType == DelugeFileType.BLUEPRINT_WORKFLOW) {

                preAppTable.removeBlueprintsByUri(uri);
            }
            if (preAppTable != null && fileType == DelugeFileType.DATASOURCE) {

                preAppTable.setDatasourceForFile(uri, null);
            }
            if (preAppTable != null && declared.contains(SymbolReferenceIndex.Kind.WORKFLOW)) {

                preAppTable.removeWorkflowsByUri(uri);
            }
            if (preAppTable != null && fileType == DelugeFileType.UI_DEVICE_REPORT) {

                java.io.File self = uriAsFile(uri);
                WorkspaceFileScanner.refreshDeviceUiForFile(uri, preAppTable,
                        f -> self != null && self.equals(f.getAbsoluteFile()) ? content
                                : fileContentsTracker.documents().readFileContents(f, opts.source()));
            }
            boolean isViewFile = fileType == DelugeFileType.VIEW || fileType == DelugeFileType.REPORT
                    || fileType == DelugeFileType.NEW_REPORT;
            Map<String, Set<String>> viewsBefore = (preAppTable != null && isViewFile)
                    ? preAppTable.viewNamesByUri(uri) : Map.of();

            switch (fileType) {
                case APPLICATION_PACKED -> {

                }
                case UNHANDLED_DS -> {

                }
                case NOT_APPLICATION_FILE -> {

                }
                case CUSTOM_CONNECTOR -> com.zoho.deluge.langserver.v1.compiler.library.ConnectorValidator
                        .validate(uri, content, preAppTable, diagnostics);
                case DSHTML -> DsHtmlValidation.validateDsHtml(content, uri, fileContentsTracker, diagnostics);
                default -> {
                    if (appFileValidator.validateXmlComponent(uri, fileType, content, diagnostics, opts.source())) {
                        if (fileType == DelugeFileType.PAGE_DS) {
                            addPageDsEvent(uri, events);
                        }
                    } else {
                        AppFileValidator.AnalyzedGrammarFile analyzed =
                                appFileValidator.parseAndAnalyzeGrammarFile(uri, fileType, content, diagnostics);
                        if (analyzed != null) {
                            addGrammarEvents(uri, analyzed.parseResult, analyzed.analyzer, events);
                        } else if (fileType == DelugeFileType.INVALID_FILE) {
                            diagnostics.add(invalidFileDiagnostic());
                        } else {
                            validateScriptFile(uri, fileType, content, diagnostics, opts, events);
                        }
                    }
                }
            }
            if (preAppTable != null && isViewFile && WorkspaceFileScanner.stripComments(content).isBlank()) {

                preAppTable.removeViewsByUri(uri);
            }
            addSymbolEvents(uri, fileType, preAppTable, declared, before, events);
            if (preAppTable != null && isViewFile) {
                addViewNameEvents(uri, viewsBefore, preAppTable.viewNamesByUri(uri), events);
            }
            return new Result(diagnostics, fileType, events, false);
        } catch (Exception ex) {
            LOGGER.log(Level.SEVERE, "Exception validating: " + uri, ex);
            return new Result(diagnostics, fileType, Collections.emptyList(), true);
        }
    }

    private static java.io.File uriAsFile(URI uri) {
        try {
            return uri != null && "file".equalsIgnoreCase(uri.getScheme())
                    ? new java.io.File(uri).getAbsoluteFile() : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static void addViewNameEvents(URI uri, Map<String, Set<String>> before,
                                          Map<String, Set<String>> after, List<ChangeEvent> events) {
        diffViewNames(uri, before, after, events);
        diffViewNames(uri, after, before, events);
    }

    private static void diffViewNames(URI uri, Map<String, Set<String>> from,
                                      Map<String, Set<String>> to, List<ChangeEvent> events) {
        for (Map.Entry<String, Set<String>> e : from.entrySet()) {
            Set<String> other = to.get(e.getKey());
            for (String name : e.getValue()) {
                if (other == null || !other.contains(name)) {
                    events.add(new ChangeEvent.ViewEdited(uri, e.getKey(), name));
                }
            }
        }
    }

    private static List<SymbolReferenceIndex.Kind> declaredKinds(DelugeFileType type) {
        switch (type) {
            case CONNECTION:         return List.of(SymbolReferenceIndex.Kind.CONNECTION);

            case CUSTOM_CONNECTOR:   return List.of(SymbolReferenceIndex.Kind.CUSTOM_CONNECTOR);

            case DATASOURCE, FORM:   return List.of(SymbolReferenceIndex.Kind.DATASOURCE);
            case APP_VARIABLES:      return List.of(SymbolReferenceIndex.Kind.APP_VARIABLE);
            case BLUEPRINT_WORKFLOW: return List.of(SymbolReferenceIndex.Kind.BLUEPRINT);
            case CHAT:               return List.of(SymbolReferenceIndex.Kind.CHAT);

            case REPORT_WORKFLOW, VIEW, REPORT, NEW_REPORT:
                                     return List.of(SymbolReferenceIndex.Kind.REPORT_WORKFLOW);
            case PAGE_DS, PAGE, DSCRIPT:
                                     return List.of(SymbolReferenceIndex.Kind.PAGE_PARAMETERS);

            case UI_DEVICE_CONFIG:   return List.of(SymbolReferenceIndex.Kind.DEVICE_MENU);

            case UI_DEVICE_REPORT:   return List.of(SymbolReferenceIndex.Kind.DEVICE_UI);

            case WORKFLOW:           return List.of(SymbolReferenceIndex.Kind.WORKFLOW);
            default:                 return List.of();
        }
    }

    private static Map<SymbolReferenceIndex.Kind, Map<String, String>> snapshot(
            AppSymbolTable app, List<SymbolReferenceIndex.Kind> kinds) {
        Map<SymbolReferenceIndex.Kind, Map<String, String>> out = new java.util.EnumMap<>(SymbolReferenceIndex.Kind.class);
        if (app != null) {
            for (SymbolReferenceIndex.Kind k : kinds) {
                out.put(k, app.symbolSignature(k));
            }
        }
        return out;
    }

    private static void addSymbolEvents(URI uri, DelugeFileType type, AppSymbolTable app,
                                        List<SymbolReferenceIndex.Kind> kinds,
                                        Map<SymbolReferenceIndex.Kind, Map<String, String>> before,
                                        List<ChangeEvent> events) {
        if (app != null) {
            for (SymbolReferenceIndex.Kind k : kinds) {
                Set<String> changed = AppSymbolTable.changedKeys(before.get(k), app.symbolSignature(k));
                if (!changed.isEmpty()) {
                    events.add(new ChangeEvent.SymbolsChanged(uri, k, changed));
                }
            }
        }

        if (type == DelugeFileType.DSCRIPT) {
            String page = WorkspaceFileScanner.dscriptPageFolder(uri);
            if (page != null) {
                events.add(new ChangeEvent.SymbolsChanged(uri, SymbolReferenceIndex.Kind.DSCRIPT_PAGE, Set.of(page)));
            }
        }
    }

    private void validateScriptFile(URI uri, DelugeFileType fileType, String content,
                                    List<Diagnostic> diagnostics, Options opts,
                                    List<ChangeEvent> events) throws Exception {
        if (fileType != DelugeFileType.STANDALONE_FUNCTION) {
            return;
        }
        ScriptParsing.Parsed<DelugeV1Parser.DelugefunctionContext> parsed =
                ScriptParsing.parse(content, DelugeV1Parser::delugefunction);
        DelugeV1Parser parser = parsed.parser();
        DelugeV1Parser.DelugefunctionContext tree = parsed.tree();

        AppSymbolTable appTable = appTableFor(uri);
        if (appTable != null) {
            for (String fn : AppFileValidator.registerFunctionSymbol(uri, tree, appTable)) {
                events.add(new ChangeEvent.FunctionChanged(uri, fn));
            }
        }
        for (DelugeSyntaxError e : ((DelugeErrorListener) parser.getErrorListeners().get(0)).getSyntaxError()) {
            if (LOGGER.isLoggable(Level.FINE)) { LOGGER.log(Level.FINE, e.getMessage()); }
            diagnostics.add(appFileValidator.createDiagnostic(e));
        }
        if (opts.editorState()) {
            fileContentsTracker.analysis().setTokens(uri, ((CommonTokenStream) parser.getTokenStream()).getTokens());
        }

        DelugeScriptAnalyser analyser = new DelugeScriptAnalyser(diagnostics);
        analyser.setDocumentURI(uri);

        if (appTable != null) {
            analyser.setAppSymbolTable(appTable);
        }
        analyser.visit(tree);

        if (opts.editorState()) {
            processDREValidation(uri, diagnostics, content, opts.semantic());
            fileContentsTracker.analysis().setDeclaredVariables(uri, analyser.getDeclaredVariables());
        }
    }

    private static Diagnostic invalidFileDiagnostic() {
        Diagnostic d = new Diagnostic();
        d.setCode(DiagnosticsCodeRegistry.INVALID_FILE_LOCATION.code());
        d.setRange(new Range(new Position(0, 1), new Position(0, 1)));
        d.setMessage("Invalid ds file location. file may misplaced directory or invalid content");
        return d;
    }

    private void addPageDsEvent(URI uri, List<ChangeEvent> events) {
        var symbolTable = fileContentsTracker.getSymbolTable();
        String oldPage = symbolTable.takePendingPageRename(uri);
        String currentPage = symbolTable.getPageNameForUri(uri);
        if (oldPage != null || currentPage != null) {
            events.add(new ChangeEvent.PageNamed(uri, oldPage, currentPage));
        }
    }

    private void addGrammarEvents(URI uri, AppFileValidator.ParseResult pr,
                                  CreatorApplicationAnalyzer analyzer, List<ChangeEvent> events) {
        if ((pr.isForm || pr.isReport || pr.isWorkflow) && analyzer.isFormDefinitionChanged()) {
            Set<String> changedFields = new java.util.HashSet<>();
            if (analyzer.getRemovedFieldNames() != null) { changedFields.addAll(analyzer.getRemovedFieldNames()); }
            if (analyzer.getChangedFieldNames() != null) { changedFields.addAll(analyzer.getChangedFieldNames()); }
            events.add(new ChangeEvent.FormDefinitionChanged(uri,
                    fileContentsTracker.getSymbolTable().getFormName(uri),
                    analyzer.isFormNameChanged(), analyzer.getOldFormName(),
                    analyzer.getChangedFormName(), changedFields));
        }
        if (analyzer.isPermissionDefinitionChanged()) {
            events.add(new ChangeEvent.PermissionsChanged(uri,
                    analyzer.getChangedRoleNames(), analyzer.getChangedProfileNames()));
        }
        if (pr.isReport) {

            String[] formAndView = deriveFormViewFromPath(uri);
            if (formAndView != null) {
                events.add(new ChangeEvent.ViewEdited(uri, formAndView[0], formAndView[1]));
            }
            String oldPage = analyzer.getRenamedPageOldName();
            String newPage = analyzer.getRenamedPageNewName();
            if (oldPage != null || newPage != null) {
                events.add(new ChangeEvent.PageNamed(uri, oldPage, newPage));
            }
        }
    }

    static String[] deriveFormViewFromPath(URI uri) {
        String path = uri.getPath();
        if (path == null) {
            return null;
        }
        String[] parts = path.replace('\\', '/').split("/");
        for (int i = 1; i < parts.length; i++) {
            if (CreatorApplicationDirectorySchema.REPORTS_DIR.equalsIgnoreCase(parts[i]) && i >= 2
                    && CreatorApplicationDirectorySchema.COMPONENTS_DIR.equalsIgnoreCase(parts[i - 2])) {
                String form = parts[i - 1];
                if (i + 1 >= parts.length) {
                    return null;
                }
                String after = parts[i + 1];
                if (CreatorApplicationDirectorySchema.REPORT_DEVICES_SUBDIR.equalsIgnoreCase(after)) {
                    return null;
                }
                String view = after.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)
                        ? after.substring(0, after.length() - 3)
                        : after;
                return new String[]{form, view};
            }
        }
        return null;
    }

    private void processDREValidation(URI uri, List<Diagnostic> diagnostics, String script,
                                      boolean semantic) throws Exception {
        if (diagnostics.isEmpty() && semantic && !langServer.isCreator()) {
            String response = langServer.getEditor().validate(langServer.getScopeId(), script, langServer.getServiceName());
            JSONObject responseJSON = new JSONObject(response);
            if (responseJSON.has("error")) {
                JSONObject error = responseJSON.getJSONObject("error");
                int line  = error.getInt("line");
                int index = error.getInt("index");
                Position pos = new Position(line - 1, index);
                Diagnostic d = new Diagnostic(new Range(pos, new Position(line - 1, index + 1)),
                        error.getString("message"));
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.DRE_VALIDATION_ERROR.code());
                diagnostics.add(d);
                fileContentsTracker.analysis().putSemanticDiagnostic(uri, d);
            }
        } else if (fileContentsTracker.analysis().getSemanticDiagnostic(uri) != null) {
            diagnostics.add(fileContentsTracker.analysis().getSemanticDiagnostic(uri));
        }
    }

    private AppSymbolTable appTableFor(URI uri) {
        var symbolTable = fileContentsTracker.getSymbolTable();
        return symbolTable != null && symbolTable.isLoaded() ? symbolTable.getAppForDocument(uri) : null;
    }
}
