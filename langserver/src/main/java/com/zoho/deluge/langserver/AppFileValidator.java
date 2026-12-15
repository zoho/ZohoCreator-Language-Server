package com.zoho.deluge.langserver;

import com.zoho.deluge.langserver.v1.util.ScriptParsing;
import static com.zoho.deluge.langserver.CreatorApplicationDirectorySchema.*;

import com.zoho.deluge.langserver.dscript.DScriptLSP;
import com.zoho.deluge.langserver.dscript.lsp.DScriptDiagnostic;
import com.zoho.deluge.langserver.dscript.lsp.DScriptLSPDetails;
import com.zoho.deluge.langserver.util.ContentSource;
import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.CreatorApplicationAnalyzer;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol.FunctionParam;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.DelugefunctionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FunctionReturnDatatypeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ParameterContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ParameterDatatypeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.ParserGeneratorUtil;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeErrorListener;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeSyntaxError;
import org.antlr.v4.runtime.tree.ParseTree;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

class AppFileValidator {

    private static final Logger LOGGER = Logger.getLogger(AppFileValidator.class.getName());

    private static final Pattern FUNCTION_REGEX_V1   = Pattern.compile("^\\w+ +[A-Za-z_0-9.]+\\(.*\\)");
    private static final Pattern FORM_REGEX_V1       = Pattern.compile("(?im)^\\s*form\\s+\\w+\\s*\\{");
    private static final Pattern VIEW_REGEX_V1       = Pattern.compile("(?im)^\\s*(?:default\\s+)?(?:custom|summary|list|grid|spreadsheet|calendar|timeline|map|kanban|chart)\\s+\\w+\\s*\\n?\\s*\\{");
    private static final Pattern REPORT_REGEX_V1     = Pattern.compile("(?im)^\\s*report\\s+\\w+\\s*\\n?\\s*\\{");
    private static final Pattern NEW_REPORT_REGEX_V1 = Pattern.compile("(?im)^\\s*(?:pivottable|pivotchart)\\s+\\w+\\s*\\n?\\s*\\{");
    private static final Pattern PAGE_REGEX_V1       = Pattern.compile("(?im)^\\s*page\\s+\\w+\\s*(?:\\([^)]*\\))?\\s*\\n?\\s*\\{");
    private static final Pattern PANEL_REGEX_V1      = Pattern.compile("(?im)^\\s*<(?:panel|pr)[\\s>]");
    private static final Pattern CHART_REGEX_V1      = Pattern.compile("(?im)^\\s*<chart[\\s>/]");
    private static final Pattern SEARCH_DS_REGEX     = Pattern.compile("(?im)^\\s*<search[\\s>/]");
    private static final Pattern GAUGE_DS_REGEX      = Pattern.compile("(?im)^\\s*<gauge[\\s>/]");
    private static final Pattern EMBED_DS_REGEX      = Pattern.compile("(?im)^\\s*<embed[\\s>/]");
    private static final Pattern FORM_DS_REGEX       = Pattern.compile("(?im)^\\s*<form[\\s>/]");
    private static final Pattern DSP_DS_REGEX        = Pattern.compile("(?im)^\\s*<dsp(?:Zml)?[\\s>/]");
    private static final Pattern WIDGETS_DS_REGEX    = Pattern.compile("(?im)^\\s*<widgets[\\s>/]");
    private static final Pattern VIEWER_DS_REGEX     = Pattern.compile("(?im)^\\s*<viewer[\\s>/]");
    private static final Pattern UIBLOCK_DS_REGEX    = Pattern.compile("(?im)^\\s*<uiblock[\\s>/]");
    private static final Pattern BOARD_DS_REGEX      = Pattern.compile("(?im)^\\s*<board[\\s>/]");
    private static final Pattern REPORT_DS_REGEX     = Pattern.compile("(?im)^\\s*<report[\\s>/]");
    private static final Pattern CHAT_REGEX_V1       = Pattern.compile("(?im)^\\s*chat\\s+\\w+\\s*\\n?\\s*\\{");

    private static final Pattern CHATS_WRAPPER_REGEX = Pattern.compile("(?i)^\\s*chats\\s*\\{");
    private static final Pattern WORKFLOW_REGEX_V1   = Pattern.compile("(?im)^\\s*\\w+\\s+as\\s+\"[^\"]*\"\\s*\\{");

    private static final Map<String, DelugeFileType> WORKFLOW_SUBDIR_TYPES = new java.util.LinkedHashMap<>();
    static {
        WORKFLOW_SUBDIR_TYPES.put("/" + REPORT_BUTTON_WORKFLOWS_DIR + "/", DelugeFileType.REPORT_WORKFLOW);
        WORKFLOW_SUBDIR_TYPES.put("/" + WORKFLOWS_BLUEPRINT_DIR + "/", DelugeFileType.BLUEPRINT_WORKFLOW);
        WORKFLOW_SUBDIR_TYPES.put("/" + WORKFLOWS_BATCH_DIR + "/", DelugeFileType.BATCH_WORKFLOW);
        WORKFLOW_SUBDIR_TYPES.put("/" + WORKFLOWS_APPROVAL_DIR + "/", DelugeFileType.WORKFLOW);
        WORKFLOW_SUBDIR_TYPES.put("/" + WORKFLOWS_FORM_SCHEDULES_DIR + "/", DelugeFileType.WORKFLOW);
        WORKFLOW_SUBDIR_TYPES.put("/" + WORKFLOWS_PAYMENT_DIR + "/", DelugeFileType.WORKFLOW);
        WORKFLOW_SUBDIR_TYPES.put("/" + WORKFLOWS_FIELD_DIR + "/", DelugeFileType.WORKFLOW);
        WORKFLOW_SUBDIR_TYPES.put("/" + WORKFLOWS_FORM_DIR + "/", DelugeFileType.WORKFLOW);
    }

    private final FileContentsTracker fileContentsTracker;
    private final DelugeLanguageServer langServer;
    private final Map<URI, DelugeFileType> fileTypeCache = new ConcurrentHashMap<>();

    AppFileValidator(FileContentsTracker fileContentsTracker, DelugeLanguageServer langServer) {
        this.fileContentsTracker = fileContentsTracker;
        this.langServer = langServer;
    }

    DelugeFileType detectFileType(URI documentURI, String content) {
        String uriStr = documentURI.toString().toLowerCase();
        String path = documentURI.getPath();

        if (uriStr.endsWith(DSHTML_EXTENSION))   { return DelugeFileType.DSHTML; }
        if (uriStr.endsWith(DSCRIPT_EXTENSION)) { return DelugeFileType.DSCRIPT; }

        if (uriStr.endsWith(DSZML_EXTENSION))   { return DelugeFileType.ZML; }
        boolean isZmlFile = uriStr.endsWith(ZML_EXTENSION);

        if (isZmlFile && WorkspaceFileScanner.pageNameOfMainFile(documentURI) != null) {
            return DelugeFileType.PAGE_DS;
        }

        if (path == null) { return DelugeFileType.INVALID_FILE; }
        if (!CreatorApplicationDirectorySchema.isApplicationFile(path)) { return DelugeFileType.NOT_APPLICATION_FILE; }

        String head = content.length() <= 2048 ? content : content.substring(0, 2048);

        if (isZmlFile
                && (CreatorApplicationDirectorySchema.isSnippetEnvelope(head) || head.stripLeading().startsWith("<%"))) {
            return DelugeFileType.ZML;
        }
        boolean isDsFile = path.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION);
        boolean inComponents = path.contains("/" + COMPONENTS_DIR + "/");
        boolean inPages = path.contains("/" + PAGES_DIR + "/");

        if (isDsFile && inComponents
                && path.contains("/" + RECORD_TEMPLATE_DIR + "/")) {
            return DelugeFileType.PRINT_TEMPLATE;
        }

        if (isDsFile && path.contains("/" + LIBRARY_CONNECTORS_DIR + "/")) {
            return DelugeFileType.CUSTOM_CONNECTOR;
        }

        if (isDsFile && path.contains("/" + COMMON_CONTEXTUAL_MESSAGES_DIR + "/")) {
            return DelugeFileType.CONTEXTUAL_MESSAGES;
        }

        if (isDsFile && (
                path.contains("/" + LIBRARY_PRESETS_DIR + "/")
                || path.contains("/" + PERMISSIONS_DATA_SHARING_DIR + "/")
                || path.endsWith("/" + COMMON_HEADER_DS_FILENAME)
                || path.endsWith("/" + COMMON_REPORT_CONFIG_FILENAME))) {
            return DelugeFileType.UNHANDLED_DS;
        }

            if (isDsFile && !inComponents && !inPages) {
                int lastSlash = path.lastIndexOf('/');
                if (lastSlash > 0) {
                    String fileBase = path.substring(lastSlash + 1, path.length() - 3);
                    int prevSlash = path.lastIndexOf('/', lastSlash - 1);
                    String dirName = path.substring(prevSlash + 1, lastSlash);
                    if (dirName.equals(fileBase)) {
                        return DelugeFileType.APPLICATION_PACKED;
                    }
                }
            }
            if (inComponents && isDsFile && path.contains("/" + FORM_SUBDIR + "/")) {
                if (FORM_REGEX_V1.matcher(head).find())       { return DelugeFileType.FORM; }
            }
            if (path.endsWith("/" + COMMON_DIR + "/" + APP_SETTINGS_FILENAME)) {
                return DelugeFileType.APP_CONFIG;
            }
            if (path.endsWith("/" + CUSTOMIZATION_DIR + "/" + CUSTOMIZATION_DS_FILENAME)
                    || path.endsWith("/" + COMMON_DIR + "/" + CUSTOMIZATION_DS_FILENAME)) {

                return DelugeFileType.CUSTOMIZATION;
            }
            if (path.endsWith("/" + PERMISSIONS_DIR + "/" + ROLES_DS_FILENAME)) {
                return DelugeFileType.ROLES;
            }

            if (isDsFile && path.contains("/" + PERMISSIONS_DIR + "/")
                    && !path.endsWith("/" + ROLES_DS_FILENAME)) {
                String afterPermissions = path.substring(
                        path.lastIndexOf("/" + PERMISSIONS_DIR + "/") + PERMISSIONS_DIR.length() + 2);

                if (!afterPermissions.contains("/")
                        || (afterPermissions.startsWith(PERMISSIONS_PORTAL_SUBDIR + "/")
                            && !afterPermissions.substring(PERMISSIONS_PORTAL_SUBDIR.length() + 1).contains("/"))) {
                    return DelugeFileType.PROFILE;
                }
            }
            if (path.contains("/" + LOCALIZATION_DIR + "/")) {
                return DelugeFileType.TRANSLATION;
            }

            int pagesIdx = path.lastIndexOf("/" + PAGES_DIR + "/");
            if (pagesIdx >= 0 && isDsFile) {
                String afterPages = path.substring(pagesIdx + PAGES_DIR.length() + 2);
                int slash = afterPages.indexOf('/');
                if (slash < 0) {

                    return DelugeFileType.PAGE_DS;
                }
                String dir = afterPages.substring(0, slash);
                String rest = afterPages.substring(slash + 1);
                if (!rest.contains("/")) {
                    return DelugeFileType.PAGE_DS;
                } else {

                    String[] parts = afterPages.split("/", -1);
                    if (parts.length == 3 && DSCRIPT_SCRIPT_SUBDIR.equals(parts[1])) {
                        return DelugeFileType.DSCRIPT_ACTION;
                    }
                }
            }

            if (isDsFile && path.contains("/" + LIBRARY_FUNCTIONS_DIR + "/")) {
                return DelugeFileType.STANDALONE_FUNCTION;
            }
            if (isDsFile && path.contains("/" + COMMON_SCHEDULES_DIR + "/")) {
                return DelugeFileType.CUSTOM_SCHEDULE;
            }

            if (inComponents && isDsFile) {
                for (Map.Entry<String, DelugeFileType> entry : WORKFLOW_SUBDIR_TYPES.entrySet()) {
                    if (path.contains(entry.getKey())) { return entry.getValue(); }
                }
            }

            if (isDsFile && path.contains("/" + LIBRARY_CONNECTIONS_DIR + "/")) {
                return DelugeFileType.CONNECTION;
            }

            if (isDsFile && path.contains("/" + LIBRARY_DATASOURCES_DIR + "/")) {
                return DelugeFileType.DATASOURCE;
            }

            if (isDsFile && path.contains("/" + LIBRARY_CUSTOM_APIS_DIR + "/")) {
                return DelugeFileType.CUSTOM_API;
            }
            if (path.endsWith("/" + LIBRARY_APP_VARIABLES_PATH)) {
                return DelugeFileType.APP_VARIABLES;
            }

            String lowerPath = path.toLowerCase(java.util.Locale.ROOT);
            for (String device : UI_DEVICE_DIRS) {
                String prefix = "/" + DEVICES_DIR.toLowerCase(java.util.Locale.ROOT) + "/" + device + "/";
                if (lowerPath.endsWith(prefix + UI_FORMS_FILENAME)
                        || lowerPath.endsWith(prefix + UI_MENU_FILENAME)
                        || lowerPath.endsWith(prefix + UI_CUSTOMIZE_FILENAME)) {
                    return DelugeFileType.UI_DEVICE_CONFIG;
                }
            }

            if (lowerPath.contains("/" + COMPONENTS_DIR + "/")
                    && lowerPath.contains("/" + REPORTS_DIR + "/")
                    && lowerPath.contains("/" + REPORT_DEVICES_SUBDIR + "/")
                    && lowerPath.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
                String afterDevices = lowerPath.substring(lowerPath.lastIndexOf("/" + REPORT_DEVICES_SUBDIR + "/") + REPORT_DEVICES_SUBDIR.length() + 2);
                if (!afterDevices.contains("/")) {
                    return DelugeFileType.UI_DEVICE_REPORT;
                }
            }

            if (isDsFile && inComponents && path.contains("/" + REPORTS_DIR + "/")) {
                if (VIEW_REGEX_V1.matcher(head).find())       { return DelugeFileType.VIEW; }
                if (REPORT_REGEX_V1.matcher(head).find())     { return DelugeFileType.REPORT; }
                if(NEW_REPORT_REGEX_V1.matcher(head).find())    {return DelugeFileType.NEW_REPORT;}
            }

            if (inPages && (isDsFile || isZmlFile)) {
                if (PANEL_REGEX_V1.matcher(head).find())      { return DelugeFileType.PANEL; }
                if (CHART_REGEX_V1.matcher(head).find())      { return DelugeFileType.CHART; }
                if (SEARCH_DS_REGEX.matcher(head).find())     { return DelugeFileType.SEARCH_DS; }
                if (GAUGE_DS_REGEX.matcher(head).find())      { return DelugeFileType.GAUGE_DS; }
                if (EMBED_DS_REGEX.matcher(head).find())      { return DelugeFileType.EMBED_DS; }
                if (FORM_DS_REGEX.matcher(head).find())       { return DelugeFileType.FORM_DS; }
                if (DSP_DS_REGEX.matcher(head).find())        { return DelugeFileType.DSP_DS; }
                if (WIDGETS_DS_REGEX.matcher(head).find())    { return DelugeFileType.WIDGETS_DS; }
                if (VIEWER_DS_REGEX.matcher(head).find())     { return DelugeFileType.VIEWER_DS; }
                if (UIBLOCK_DS_REGEX.matcher(head).find())    { return DelugeFileType.UIBLOCK_DS; }
                if (BOARD_DS_REGEX.matcher(head).find())      { return DelugeFileType.BOARD_DS; }
                if (REPORT_DS_REGEX.matcher(head).find())     { return DelugeFileType.REPORT_DS; }
                if (PAGE_REGEX_V1.matcher(head).find())       { return DelugeFileType.PAGE; }
            }
        if (inComponents && CHAT_REGEX_V1.matcher(head).find()) { return DelugeFileType.CHAT; }
        if (inComponents && CHATS_WRAPPER_REGEX.matcher(head).find()) { return DelugeFileType.UNHANDLED_DS; }
        return DelugeFileType.INVALID_FILE;
    }

    DelugeFileType cachedFileType(URI uri) {
        DelugeFileType cached = fileTypeCache.get(uri);
        if (cached != null) { return cached; }
        String content = fileContentsTracker.documents().getContents(uri);
        if (content == null) { return DelugeFileType.INVALID_FILE; }
        DelugeFileType type = detectFileType(uri, content);
        fileTypeCache.put(uri, type);
        return type;
    }

    void putTypeCache(URI uri, DelugeFileType type)  { fileTypeCache.put(uri, type); }
    void invalidateTypeCache(URI uri)                { fileTypeCache.remove(uri); }

    Diagnostic createDiagnostic(DelugeSyntaxError e) {
        Position start = new Position(e.getStartLine() - 1, e.getStartPositionInLine());
        Position end   = new Position(e.getEndLine()   - 1, e.getEndPositionInLine());
        Diagnostic d = new Diagnostic(new Range(start, end), e.getMessage());
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.SYNTAX_ERROR.code());
        d.setSource(e.getErrorReference().getReferenceLink());
        return d;
    }

    boolean validateXmlComponent(URI documentURI, DelugeFileType fileType,
                                  String content, List<Diagnostic> diagnostics, ContentSource source) {
        switch (fileType) {
            case PANEL:      com.zoho.deluge.langserver.v1.compiler.page.component.PanelValidation.validatePanel(content, diagnostics, fileContentsTracker, documentURI); return true;
            case CHART:      com.zoho.deluge.langserver.v1.compiler.page.component.ChartValidation.validateChart(content, diagnostics, fileContentsTracker, documentURI); return true;
            case SEARCH_DS:  com.zoho.deluge.langserver.v1.compiler.page.component.SearchValidation.validateSearch(content, diagnostics); return true;
            case GAUGE_DS: {
                com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable _gaugeAppTable =
                        fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
                com.zoho.deluge.langserver.v1.compiler.page.component.GaugeValidation.validateGauge(content, diagnostics, _gaugeAppTable, documentURI); return true;
            }
            case EMBED_DS:   com.zoho.deluge.langserver.v1.compiler.page.component.EmbedValidation.validateEmbed(content, diagnostics); return true;
            case FORM_DS: {
                com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable _formAppTable =
                        fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
                com.zoho.deluge.langserver.v1.compiler.page.component.FormComponentValidation.validateFormComponent(
                        content, _formAppTable, diagnostics, documentURI);
                return true;
            }
            case DSP_DS:     com.zoho.deluge.langserver.v1.compiler.page.component.DspValidation.validateDsp(content, diagnostics); return true;
            case WIDGETS_DS: com.zoho.deluge.langserver.v1.compiler.page.component.WidgetsValidation.validateWidgets(content, diagnostics); return true;
            case VIEWER_DS:  com.zoho.deluge.langserver.v1.compiler.page.component.ViewerValidation.validateViewer(content, diagnostics); return true;
            case UIBLOCK_DS: com.zoho.deluge.langserver.v1.compiler.page.component.UiblockValidation.validateUiblock(content, diagnostics); return true;
            case BOARD_DS:   com.zoho.deluge.langserver.v1.compiler.page.component.BoardValidation.validateBoard(content, diagnostics); return true;
            case REPORT_DS: {
                com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable _reportAppTable =
                        fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
                String _reportPageName = _reportAppTable != null
                        ? _reportAppTable.pageNameForFolder(extractParentPageLinkName(documentURI))
                        : extractParentPageLinkName(documentURI);
                com.zoho.deluge.langserver.v1.compiler.page.component.ReportComponentValidation.validateReportComponent(
                        content, _reportAppTable, _reportPageName, diagnostics, documentURI);
                return true;
            }
            case PAGE_DS: {
                com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable _appTable =
                        fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
                com.zoho.deluge.langserver.v1.compiler.page.PageDsValidation.validatePageDs(
                        content, java.nio.file.Paths.get(documentURI), documentURI,
                        fileContentsTracker, _appTable, diagnostics);
                return true;
            }
            case TRANSLATION: com.zoho.deluge.langserver.v1.compiler.localization.TranslationValidation.validateTranslation(content, diagnostics); return true;
            case ZML:        com.zoho.deluge.langserver.v1.compiler.page.ZmlValidation.validateZml(content, documentURI, fileContentsTracker, diagnostics); return true;
            case DSCRIPT:        validateDScript(content, documentURI, diagnostics, source); return true;
            case DSCRIPT_ACTION: validateDScriptAction(content, documentURI, diagnostics, source); return true;
            case APPLICATION_PACKED: return true;
            default: return false;
        }
    }

    ParseResult parseGrammarFile(URI documentURI, DelugeFileType fileType, String content) {
        java.util.function.Function<DelugeV1ApplicationParser, org.antlr.v4.runtime.ParserRuleContext> rule;
        boolean isForm = false, isReport = false, isWorkflow = false, isConfigFile = false;

        switch (fileType) {
            case APP_CONFIG:       rule = DelugeV1ApplicationParser::appAttributeFile;                    isConfigFile = true; break;
            case CUSTOMIZATION:    rule = DelugeV1ApplicationParser::customizationFile;                   isConfigFile = true; break;
            case ROLES:            rule = DelugeV1ApplicationParser::rolesFile;                           isConfigFile = true; break;
            case PROFILE:          rule = DelugeV1ApplicationParser::profileFile;                         isConfigFile = true; break;

            case UI_DEVICE_REPORT: rule = DelugeV1ApplicationParser::deviceSpecificViewConfigFile;        isConfigFile = true; break;
            case UI_DEVICE_CONFIG: rule = resolveDeviceConfigRule(documentURI);                            isConfigFile = true; break;
            case FORM:             rule = DelugeV1ApplicationParser::formFile;                            isForm = true;   break;
            case VIEW:             rule = DelugeV1ApplicationParser::viewFile;                            isReport = true; break;
            case REPORT:           rule = DelugeV1ApplicationParser::reportFile;                          isReport = true; break;
            case NEW_REPORT:       rule = DelugeV1ApplicationParser::newreportFile;                       isReport = true; break;
            case PAGE:             rule = DelugeV1ApplicationParser::pagesFile;                           isReport = true; break;
            case WORKFLOW,
                 CUSTOM_SCHEDULE,
                 REPORT_WORKFLOW,
                 BLUEPRINT_WORKFLOW:
                                    rule = DelugeV1ApplicationParser::appWorkFlowFile;                     isWorkflow = true; break;
            case BATCH_WORKFLOW: rule = DelugeV1ApplicationParser::batchWorkflowFile;                        isWorkflow = true; break;
            case CONNECTION:       rule = DelugeV1ApplicationParser::connectionFile;                     isConfigFile = true; break;
            case DATASOURCE:       rule = AppFileValidator::datasourceFile;                               isConfigFile = true; break;
            case CUSTOM_API:       rule = DelugeV1ApplicationParser::apiDefFile;                          isConfigFile = true; break;
            case APP_VARIABLES:    rule = DelugeV1ApplicationParser::appVariablesFile;                    isConfigFile = true; break;
            case CHAT:             rule = DelugeV1ApplicationParser::chatFile;                            isConfigFile = true; break;
            case PRINT_TEMPLATE:    rule = DelugeV1ApplicationParser::printTemplateFile;                  break;
            case CONTEXTUAL_MESSAGES: rule = AppFileValidator::contextualMessagesFile;                   isConfigFile = true; break;
            default: return null;
        }

        ParserGeneratorUtil.ParsedApplication pa = ParserGeneratorUtil.parseApplication(content, rule);
        List<DelugeSyntaxError> syntaxErrors =
                ((DelugeErrorListener) pa.parser.getErrorListeners().get(0)).getSyntaxError();
        return new ParseResult(pa.tree, pa.parser, syntaxErrors, isForm, isReport, isWorkflow, isConfigFile);
    }

    static org.antlr.v4.runtime.ParserRuleContext datasourceFile(DelugeV1ApplicationParser parser) {
        retypeDatasourceFieldTypes(parser);
        org.antlr.v4.runtime.ParserRuleContext ctx = parser.datasourceDef();
        org.antlr.v4.runtime.Token next = parser.getCurrentToken();
        if (next != null && next.getType() != org.antlr.v4.runtime.Token.EOF) {
            parser.notifyErrorListeners(next, "extraneous input '" + next.getText() + "' expecting <EOF>", null);
        }
        return ctx;
    }

    static org.antlr.v4.runtime.ParserRuleContext contextualMessagesFile(DelugeV1ApplicationParser parser) {
        org.antlr.v4.runtime.ParserRuleContext ctx = parser.eachForm();
        org.antlr.v4.runtime.Token next = parser.getCurrentToken();
        if (next != null && next.getType() != org.antlr.v4.runtime.Token.EOF) {
            parser.notifyErrorListeners(next, "extraneous input '" + next.getText() + "' expecting <EOF>", null);
        }
        return ctx;
    }

    private static final java.util.Set<String> KEYWORD_FIELD_TYPES = java.util.Set.of("datetime", "decimal");

    private static void retypeDatasourceFieldTypes(DelugeV1ApplicationParser parser) {
        if (!(parser.getTokenStream() instanceof org.antlr.v4.runtime.BufferedTokenStream stream)) {
            return;
        }
        stream.fill();
        org.antlr.v4.runtime.Token prev1 = null;
        org.antlr.v4.runtime.Token prev2 = null;
        for (org.antlr.v4.runtime.Token t : stream.getTokens()) {
            if (t.getChannel() != org.antlr.v4.runtime.Token.DEFAULT_CHANNEL) {
                continue;
            }
            if (t instanceof org.antlr.v4.runtime.WritableToken w && prev1 != null && prev2 != null
                    && "=".equals(prev1.getText()) && "type".equalsIgnoreCase(prev2.getText())
                    && KEYWORD_FIELD_TYPES.contains(t.getText().toLowerCase())) {
                w.setType(DelugeV1ApplicationParser.FIELDTYPES);
            }
            prev2 = prev1;
            prev1 = t;
        }
    }

    private static java.util.function.Function<DelugeV1ApplicationParser, org.antlr.v4.runtime.ParserRuleContext>
    resolveDeviceConfigRule(URI documentURI) {
        String path = documentURI.getPath();
        String filename = path != null ? path.substring(path.lastIndexOf('/') + 1) : "";
        if (UI_FORMS_FILENAME.equals(filename)) { return DelugeV1ApplicationParser::deviceSpecificComponentsConfigFile; }
        if (UI_MENU_FILENAME.equals(filename))  { return DelugeV1ApplicationParser::deviceSpecificMenuFile; }
        return DelugeV1ApplicationParser::deviceCustomizationFile;
    }

    static final class ParseResult {
        final ParseTree tree;
        final DelugeV1ApplicationParser parser;
        final List<DelugeSyntaxError> syntaxErrors;
        final boolean isForm, isReport, isWorkflow, isConfigFile;

        ParseResult(ParseTree tree, DelugeV1ApplicationParser parser,
                    List<DelugeSyntaxError> syntaxErrors,
                    boolean isForm, boolean isReport, boolean isWorkflow, boolean isConfigFile) {
            this.tree = tree; this.parser = parser; this.syntaxErrors = syntaxErrors;
            this.isForm = isForm; this.isReport = isReport;
            this.isWorkflow = isWorkflow; this.isConfigFile = isConfigFile;
        }
    }

    static final class AnalyzedGrammarFile {
        final ParseResult parseResult;
        final CreatorApplicationAnalyzer analyzer;

        AnalyzedGrammarFile(ParseResult parseResult, CreatorApplicationAnalyzer analyzer) {
            this.parseResult = parseResult;
            this.analyzer = analyzer;
        }
    }

    AnalyzedGrammarFile parseAndAnalyzeGrammarFile(URI documentURI, DelugeFileType fileType,
                                                    String content, List<Diagnostic> diagnostics) {
        ParseResult result = parseGrammarFile(documentURI, fileType, content);
        if (result == null) { return null; }
        for (DelugeSyntaxError e : result.syntaxErrors) {
            if (LOGGER.isLoggable(Level.FINE)) { LOGGER.log(Level.FINE, e.getMessage()); }
            diagnostics.add(createDiagnostic(e));
        }
        CreatorApplicationAnalyzer analyzer = new CreatorApplicationAnalyzer(diagnostics, fileContentsTracker, documentURI);
        analyzer.visit(result.tree);
        return new AnalyzedGrammarFile(result, analyzer);
    }

    void preParseFormFile(URI formUri, ContentSource source) {
        try {
            if (!langServer.getEditor().fileExists(formUri)
                    || langServer.getEditor().fileSize(formUri) > 50_000_000L) {
                return;
            }

            boolean openInTracker = fileContentsTracker.documents().getContents(formUri) != null;
            long lastModified = openInTracker
                    ? Long.MAX_VALUE
                    : langServer.getEditor().fileLastModified(formUri);
            if (!openInTracker
                    && fileContentsTracker.getSymbolTable().getFormFieldsCacheTimestamp(formUri) >= lastModified) {
                LOGGER.log(Level.INFO, "[preParseForm] SKIP (unchanged since last parse): {0}", formUri);
                return;
            }
            String content = fileContentsTracker.documents().readContents(formUri, source,
                    u -> langServer.getEditor().readFileContent(formUri));
            if (content == null) {
                return;
            }

            if (detectFileType(formUri, content) != DelugeFileType.FORM) {
                return;
            }
            ParserGeneratorUtil.ParsedApplication pa =
                    ParserGeneratorUtil.parseApplication(content, DelugeV1ApplicationParser::formFile);

            new CreatorApplicationAnalyzer(new ArrayList<>(), fileContentsTracker, formUri).visit(pa.tree);
            if (!openInTracker) {
                fileContentsTracker.getSymbolTable().setFormFieldsCacheTimestamp(formUri, lastModified);
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to pre-parse form file: " + formUri, e);
        }
    }

    void preParsePageFile(URI pageUri, ContentSource source) {
        try {
            if (!langServer.getEditor().fileExists(pageUri)
                    || langServer.getEditor().fileSize(pageUri) > 50_000_000L) {
                return;
            }
            String content = fileContentsTracker.documents().readContents(pageUri, source,
                    u -> langServer.getEditor().readFileContent(pageUri));
            if (content == null) { return; }
            String linkname = com.zoho.deluge.langserver.v1.compiler.page.PageDsValidation
                    .extractPageLinkName(content);
            if (linkname != null) {
                fileContentsTracker.getSymbolTable().setPageName(pageUri, linkname);

                com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable appTable
                        = fileContentsTracker.getSymbolTable().getAppForDocument(pageUri);
                if (appTable != null) {
                    String parametersRaw = com.zoho.deluge.langserver.v1.compiler.page.PageDsValidation
                            .extractPageParameters(content);
                    java.util.Map<String, com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType> params
                            = com.zoho.deluge.langserver.v1.compiler.page.PageDsValidation
                            .parsePageParameters(parametersRaw);
                    appTable.setPageParameters(linkname, params);
                }
            }
        } catch (Exception e) {
            LOGGER.log(java.util.logging.Level.WARNING,
                    "Failed to pre-parse page file: " + pageUri, e);
        }
    }

    private static final Pattern DSCRIPT_PAGE_VARIABLES =
            Pattern.compile("<Page\\b[^>]*?\\bvariables\\s*=\\s*\"([^\"]*)\"", Pattern.CASE_INSENSITIVE);

    void preParseDscriptPageFile(URI pageUri, ContentSource source) {
        try {
            if (!langServer.getEditor().fileExists(pageUri)
                    || langServer.getEditor().fileSize(pageUri) > 50_000_000L) {
                return;
            }
            String linkname = dscriptLinkName(pageUri);
            if (linkname == null) { return; }
            fileContentsTracker.getSymbolTable().setPageName(pageUri, linkname);

            String content = fileContentsTracker.documents().readContents(pageUri, source,
                    u -> langServer.getEditor().readFileContent(pageUri));
            AppSymbolTable appTable = fileContentsTracker.getSymbolTable().getAppForDocument(pageUri);
            if (content != null && appTable != null) {
                setDscriptPageParameters(appTable, linkname, content);
            }
        } catch (Exception e) {
            LOGGER.log(java.util.logging.Level.WARNING,
                    "Failed to pre-parse Design Studio page file: " + pageUri, e);
        }
    }

    private static String dscriptLinkName(URI pageUri) {
        String path = pageUri != null ? pageUri.getPath() : null;
        if (path == null || !path.endsWith(DSCRIPT_EXTENSION)) { return null; }
        return WorkspaceFileScanner.pageNameOfMainFile(pageUri);
    }

    private static void setDscriptPageParameters(AppSymbolTable appTable, String linkname, String content) {
        if (linkname == null) { return; }
        java.util.regex.Matcher variables = DSCRIPT_PAGE_VARIABLES.matcher(content);
        String parametersRaw = variables.find() ? variables.group(1) : null;
        appTable.setPageParameters(linkname, com.zoho.deluge.langserver.v1.compiler.page.PageDsValidation
                .parsePageParameters(parametersRaw));
    }

    void preParseFunctionFile(URI functionUri, ContentSource source) {
        try {
            if (!langServer.getEditor().fileExists(functionUri)
                    || langServer.getEditor().fileSize(functionUri) > 50_000_000L) {
                return;
            }
            var symbolTable = fileContentsTracker.getSymbolTable();
            if (!symbolTable.isLoaded()) {
                return;
            }
            AppSymbolTable appTable = symbolTable.getAppForDocument(functionUri);
            if (appTable == null) {
                return;
            }
            String content = fileContentsTracker.documents().readContents(functionUri, source,
                    u -> langServer.getEditor().readFileContent(functionUri));
            if (content == null) {
                return;
            }
            DelugefunctionContext fnCtx = ParserGeneratorUtil.getFunctionContext(content);
            registerFunctionSymbol(functionUri, fnCtx, appTable);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to pre-parse function file: {0}", functionUri);
        }
    }

    void preParseConnectionsFile(URI connectionsUri, ContentSource source) {
        try {
            if (!langServer.getEditor().fileExists(connectionsUri)
                    || langServer.getEditor().fileSize(connectionsUri) > 50_000_000L) {
                return;
            }
            String content = fileContentsTracker.documents().readContents(connectionsUri, source,
                    u -> langServer.getEditor().readFileContent(connectionsUri));
            if (content == null) {
                return;
            }
            ParserGeneratorUtil.ParsedApplication pa = ParserGeneratorUtil.parseApplication(
                    content, DelugeV1ApplicationParser::connectionFile);
            new CreatorApplicationAnalyzer(new ArrayList<>(), fileContentsTracker, connectionsUri)
                    .visit(pa.tree);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to pre-parse connections file: {0}", connectionsUri);
        }
    }

    void preParseConnectorFile(URI connectorUri, ContentSource source) {
        try {
            if (!langServer.getEditor().fileExists(connectorUri)
                    || langServer.getEditor().fileSize(connectorUri) > 50_000_000L) {
                return;
            }
            String content = fileContentsTracker.documents().readContents(connectorUri, source,
                    u -> langServer.getEditor().readFileContent(connectorUri));
            if (content == null) {
                return;
            }
            com.zoho.deluge.langserver.v1.compiler.library.ConnectorValidator.register(connectorUri, content,
                    fileContentsTracker.getSymbolTable().getAppForDocument(connectorUri));
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to pre-parse connector file: {0}", connectorUri);
        }
    }

    void preParseDatasourceFile(URI datasourceUri, ContentSource source) {
        try {
            if (!langServer.getEditor().fileExists(datasourceUri)
                    || langServer.getEditor().fileSize(datasourceUri) > 50_000_000L) {
                return;
            }
            String content = fileContentsTracker.documents().readContents(datasourceUri, source,
                    u -> langServer.getEditor().readFileContent(datasourceUri));
            if (content == null) {
                return;
            }
            ParserGeneratorUtil.ParsedApplication pa = ParserGeneratorUtil.parseApplication(
                    content, AppFileValidator::datasourceFile);
            new CreatorApplicationAnalyzer(new ArrayList<>(), fileContentsTracker, datasourceUri)
                    .visit(pa.tree);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to pre-parse datasource file: {0}", datasourceUri);
        }
    }

    void preParseAppVariablesFile(URI variablesUri, ContentSource source) {
        try {
            if (!langServer.getEditor().fileExists(variablesUri)
                    || langServer.getEditor().fileSize(variablesUri) > 50_000_000L) {
                return;
            }
            String content = fileContentsTracker.documents().readContents(variablesUri, source,
                    u -> langServer.getEditor().readFileContent(variablesUri));
            if (content == null) {
                return;
            }
            ParserGeneratorUtil.ParsedApplication pa = ParserGeneratorUtil.parseApplication(
                    content, DelugeV1ApplicationParser::appVariablesFile);
            new CreatorApplicationAnalyzer(new ArrayList<>(), fileContentsTracker, variablesUri)
                    .visit(pa.tree);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to pre-parse app variables file: {0}", variablesUri);
        }
    }

    static List<String> registerFunctionSymbol(URI functionUri,
                                               DelugefunctionContext fnCtx,
                                               AppSymbolTable appTable) {
        if (fnCtx == null || fnCtx.functionName() == null) {
            return java.util.Collections.emptyList();
        }

        String namespace = null;
        if (fnCtx.functionNamespace() != null && fnCtx.functionNamespace().fetchEndless() != null) {
            namespace = fnCtx.functionNamespace().fetchEndless().getText();
        }
        String linkName = namespace != null
                ? namespace + "." + fnCtx.functionName().getText()
                : fnCtx.functionName().getText();
        DataType returnType = parseFunctionReturnType(fnCtx.functionReturnDatatype());
        List<FunctionParam> params = new ArrayList<>();
        if (fnCtx.parameters() != null) {
            for (ParameterContext pCtx : fnCtx.parameters().parameter()) {
                String paramName = pCtx.identifier() != null ? pCtx.identifier().getText() : "";
                ParameterDatatypeContext paramTypeCtx = pCtx.parameterDatatype();
                DataType paramType = parseParameterDatatype(paramTypeCtx);

                String formName = (paramType == DataType.NVIEW && paramTypeCtx != null)
                        ? paramTypeCtx.getStart().getText() : null;
                String typeName = paramTypeCtx != null ? paramTypeCtx.getText().toLowerCase() : null;
                params.add(new FunctionParam(paramName, paramType, formName, typeName));
            }
        }
        UserFunctionSymbol previousInFile = appTable.getUserFunctionByUri(functionUri);
        if (previousInFile != null && !previousInFile.getLinkName().equalsIgnoreCase(linkName)) {

            appTable.removeUserFunctionByUri(functionUri);
        }
        UserFunctionSymbol previousByName = appTable.getUserFunction(linkName);
        UserFunctionSymbol current = new UserFunctionSymbol(linkName, returnType, params, functionUri);
        org.antlr.v4.runtime.Token nameToken = fnCtx.functionName().getStart();
        if (nameToken != null && nameToken.getLine() > 0) {
            int line = nameToken.getLine() - 1;
            int col = nameToken.getCharPositionInLine();
            current.setDeclarationRange(new Range(new Position(line, col),
                    new Position(line, col + fnCtx.functionName().getText().length())));
        }

        if (previousByName != null && previousByName.getSourceUri() != null
                && !isSameFile(previousByName.getSourceUri(), functionUri)) {
            current.setDuplicateOf(previousByName.getSourceUri());
        }
        appTable.putUserFunction(current);

        List<String> changed = new ArrayList<>(2);
        if (previousInFile != null && !previousInFile.getLinkName().equalsIgnoreCase(linkName)) {
            changed.add(previousInFile.getLinkName());
        }
        if (!sameSignature(previousByName, current)) {
            changed.add(linkName);
        }
        return changed;
    }

    private static boolean isSameFile(URI a, URI b) {
        try {
            return java.nio.file.Paths.get(a).equals(java.nio.file.Paths.get(b));
        } catch (Exception e) {
            return a.equals(b);
        }
    }

    private static boolean sameSignature(UserFunctionSymbol a, UserFunctionSymbol b) {
        if (a == null || b == null || a.getReturnType() != b.getReturnType()
                || a.getParams().size() != b.getParams().size()) {
            return false;
        }
        for (int i = 0; i < a.getParams().size(); i++) {
            FunctionParam pa = a.getParams().get(i);
            FunctionParam pb = b.getParams().get(i);
            if (pa.getType() != pb.getType()
                    || !java.util.Objects.equals(pa.getName(), pb.getName())
                    || !java.util.Objects.equals(pa.getFormName(), pb.getFormName())) {
                return false;
            }
        }
        return true;
    }

    private static DataType parseFunctionReturnType(FunctionReturnDatatypeContext ctx) {
        if (ctx == null || ctx.identifier() == null) {
            return DataType.OBJECT;
        }
        int tokenType = ctx.identifier().getStart().getType();
        if (tokenType == DelugeV1Parser.VOID_DATATYPE) {
            return DataType.NULL;
        }
        return datatypeTokenToDataType(tokenType);
    }

    private static DataType parseParameterDatatype(ParameterDatatypeContext ctx) {
        if (ctx == null) {
            return DataType.OBJECT;
        }
        if (ctx.collectiveDatatypes() != null) {
            int type = ctx.collectiveDatatypes().getStart().getType();
            if (type == DelugeV1Parser.MAP_DATATYPE) { return DataType.MAP; }
            if (type == DelugeV1Parser.LIST_DATATYPE) { return DataType.LIST; }
            return DataType.COLLECTION;
        }

        if (ctx.identifier() == null) {
            return DataType.NVIEW;
        }
        DataType dt = datatypeTokenToDataType(ctx.identifier().getStart().getType());
        return dt != DataType.OBJECT ? dt : DataType.NVIEW;
    }

    private static DataType datatypeTokenToDataType(int tokenType) {
        switch (tokenType) {
            case DelugeV1Parser.INT_DATATYPE:
            case DelugeV1Parser.FLOAT_DATATYPE:    return DataType.NUMBER;
            case DelugeV1Parser.STRING_DATATYPE:   return DataType.STRING;
            case DelugeV1Parser.BOOLEAN_DATATYPE:  return DataType.BOOLEAN;
            case DelugeV1Parser.MAP_DATATYPE:      return DataType.MAP;
            case DelugeV1Parser.LIST_DATATYPE:     return DataType.LIST;
            case DelugeV1Parser.DATE_DATATYPE:
            case DelugeV1Parser.DATETIME_DATATYPE: return DataType.TIMESTAMP;
            case DelugeV1Parser.COLLECTION_DATATYPE: return DataType.COLLECTION;
            default:                                return DataType.OBJECT;
        }
    }

    void validateDScript(String content, URI documentURI, List<Diagnostic> diagnostics, ContentSource source) {
        DScriptLSPDetails result = DScriptLSP.analyze(content);
        for (DScriptDiagnostic d : result.getDiagnostics()) {

            int lspLine  = Math.max(0, d.getLine() - 1);
            int startCol = d.getColumn();
            Position start = new Position(lspLine, startCol);

            Position end   = new Position(lspLine, startCol + 32);
            Diagnostic lspDiag = new Diagnostic(new Range(start, end), d.getMessage());
            lspDiag.setSeverity(toSeverity(d.getSeverity()));
            lspDiag.setCode(DiagnosticsCodeRegistry.DSCRIPT_DIAGNOSTIC.code());
            diagnostics.add(lspDiag);
        }

        recordDscriptPage(documentURI, WorkspaceFileScanner.dscriptPageFolder(documentURI));

        AppSymbolTable pageApp = WorkspaceFileScanner.pageNameOfMainFile(documentURI) != null
                ? fileContentsTracker.getSymbolTable().getAppForDocument(documentURI) : null;
        if (pageApp != null && content != null) {
            setDscriptPageParameters(pageApp, dscriptLinkName(documentURI), content);
        }
        validateScriptReferences(result.getScriptReferences(), documentURI, diagnostics, source);
    }

    private void validateScriptReferences(
            java.util.List<com.zoho.deluge.langserver.dscript.model.ScriptReference> scriptRefs,
            URI documentURI, List<Diagnostic> diagnostics, ContentSource source) {
        if (scriptRefs == null || scriptRefs.isEmpty() || documentURI == null) { return; }
        String path = documentURI.getPath();
        if (path == null) { return; }
        int lastSlash = path.lastIndexOf('/');
        if (lastSlash < 0) { return; }
        String pageDir  = path.substring(0, lastSlash);
        String pageName = pageDir.substring(pageDir.lastIndexOf('/') + 1);

        for (com.zoho.deluge.langserver.dscript.model.ScriptReference ref : scriptRefs) {
            String scriptPath = pageDir + "/" + DSCRIPT_SCRIPT_SUBDIR + "/" + ref.getFileName();
            URI scriptUri;
            try {
                scriptUri = new URI(documentURI.getScheme(), documentURI.getAuthority(), scriptPath, null, null);
            } catch (java.net.URISyntaxException e) {
                continue;
            }
            boolean exists = langServer.getEditor().fileExists(scriptUri)
                    || fileContentsTracker.documents().readContents(scriptUri, source, u -> langServer.getEditor().readFileContent(u)) != null;
            if (exists) { continue; }

            int lspLine  = Math.max(0, ref.getLine() - 1);
            int startCol = ref.getColumn();
            Position start = new Position(lspLine, startCol);
            Position end   = new Position(lspLine, startCol + 32);
            String owner = ref.getElementName() != null ? "<" + ref.getElementName() + ">" : "<" + ref.getTagName() + ">";
            Diagnostic lspDiag = new Diagnostic(new Range(start, end),
                    "\"" + ref.getTrigger() + "\" on " + owner + " references script \"" + ref.getFileName()
                            + "\" which does not exist at pages/" + pageName + "/" + DSCRIPT_SCRIPT_SUBDIR + "/" + ref.getFileName());
            lspDiag.setSeverity(DiagnosticSeverity.Error);
            lspDiag.setCode(DiagnosticsCodeRegistry.DSCRIPT_ACTION_MISSING.code());
            diagnostics.add(lspDiag);
        }
    }

    private void validateDScriptAction(String content, URI documentURI, List<Diagnostic> diagnostics, ContentSource source) {
        if (content == null || content.isBlank()) { return; }
        ScriptParsing.Parsed<com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.StatementsContext> parsed =
                ScriptParsing.parse(content, com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser::statements);
        com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser parser = parsed.parser();
        com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.StatementsContext stmts = parsed.tree();
        for (com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeSyntaxError e :
                ((com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeErrorListener)
                        parser.getErrorListeners().get(0)).getSyntaxError()) {
            diagnostics.add(createDiagnostic(e));
        }
        com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser analyser =
                new com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser(diagnostics);
        analyser.setDocumentURI(documentURI);

        AppSymbolTable appSymbolTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        if (appSymbolTable != null) {
            analyser.setAppSymbolTable(appSymbolTable);
        }

        String page = ExternalFileEventHandler.dscriptScriptPage(documentURI);
        recordDscriptPage(documentURI, page);
        DScriptLSPDetails pageDetails = loadDScriptDetailsForActionFile(documentURI, source);
        if (pageDetails != null) {
            analyser.setPageClientScript(true);
            analyser.setPageElements(pageDetails.getPageElements());
            analyser.setPageParameters(toDataTypeMap(pageDetails.getPageParameters()));
        } else {

            analyser.setWorkflowType(com.zoho.deluge.langserver.v1.compiler.WorkflowType.PAGE_SCRIPT);
            java.util.Map<String, DataType> pageParams = zmlPageParameters(appSymbolTable, page);
            if (pageParams != null) {
                analyser.setPageParameters(pageParams);
            }
        }
        analyser.visit(stmts);
    }

    private static java.util.Map<String, DataType> zmlPageParameters(AppSymbolTable appSymbolTable, String page) {
        return appSymbolTable != null && page != null
                ? appSymbolTable.getPageParameters(appSymbolTable.pageNameForFolder(page)) : null;
    }

    java.util.Map<String, DataType> dscriptActionPageParameters(URI actionUri) {
        DScriptLSPDetails pageDetails = loadDScriptDetailsForActionFile(actionUri, ContentSource.EDITOR_THEN_DISK);
        if (pageDetails != null) {
            return toDataTypeMap(pageDetails.getPageParameters());
        }
        java.util.Map<String, DataType> pageParams = zmlPageParameters(
                fileContentsTracker.getSymbolTable().getAppForDocument(actionUri),
                ExternalFileEventHandler.dscriptScriptPage(actionUri));
        return pageParams != null ? pageParams : java.util.Collections.emptyMap();
    }

    private static java.util.Map<String, DataType> toDataTypeMap(
            java.util.List<com.zoho.deluge.langserver.dscript.model.PageParameter> pageParams) {
        if (pageParams == null || pageParams.isEmpty()) { return java.util.Collections.emptyMap(); }
        java.util.Map<String, DataType> result = new java.util.LinkedHashMap<>();
        for (com.zoho.deluge.langserver.dscript.model.PageParameter param : pageParams) {
            result.put(param.getName(), toPageParamDataType(param.getType()));
        }
        return result;
    }

    private static DataType toPageParamDataType(String rawType) {
        switch (rawType.toLowerCase()) {
            case "collection": return DataType.COLLECTION;
            case "int":
            case "long":
            case "float":
            case "double":     return DataType.NUMBER;
            case "decimal":    return DataType.DECIMAL;
            case "string":     return DataType.STRING;
            case "bool":
            case "boolean":    return DataType.BOOLEAN;
            case "date":       return DataType.DATE;
            case "datetime":   return DataType.TIMESTAMP;
            case "list":       return DataType.LIST;
            case "map":        return DataType.MAP;
            case "file":       return DataType.FILE;
            default:           return DataType.OBJECT;
        }
    }

    private static String extractParentPageLinkName(URI uri) {
        if (uri == null) { return null; }
        String path = uri.getPath();
        if (path == null) { return null; }
        int lastSlash = path.lastIndexOf('/');
        if (lastSlash < 0) { return null; }
        String pageDir = path.substring(0, lastSlash);
        if (pageDir.endsWith("/" + CreatorApplicationDirectorySchema.PAGE_CONTENT_DIR)) {
            pageDir = pageDir.substring(0, pageDir.lastIndexOf('/'));
        }
        int pageDirSlash = pageDir.lastIndexOf('/');
        if (pageDirSlash < 0) { return null; }
        return pageDir.substring(pageDirSlash + 1);
    }

    private DScriptLSPDetails loadDScriptDetailsForActionFile(URI actionUri, ContentSource source) {
        if (actionUri == null) { return null; }
        String path = actionUri.getPath();
        if (path == null) { return null; }
        int scriptSlash = path.lastIndexOf("/" + DSCRIPT_SCRIPT_SUBDIR + "/");
        if (scriptSlash < 0) { return null; }
        String pageDir = path.substring(0, scriptSlash);
        java.io.File pageDirFile = new java.io.File(pageDir);
        java.io.File[] dscriptFiles = pageDirFile.listFiles(
                f -> f.isFile() && f.getName().endsWith(DSCRIPT_EXTENSION));
        if (dscriptFiles == null || dscriptFiles.length == 0) { return null; }
        java.io.File dscriptFile = dscriptFiles[0];
        URI dscriptUri;
        try {
            dscriptUri = new URI(actionUri.getScheme(), actionUri.getAuthority(),
                    dscriptFile.getPath(), null, null);
        } catch (java.net.URISyntaxException e) {
            LOGGER.log(java.util.logging.Level.WARNING, "Bad dscript URI for action file: " + actionUri, e);
            return null;
        }
        String dscriptContent = fileContentsTracker.documents().readContents(dscriptUri, source,
                u -> langServer.getEditor().readFileContent(u));
        if (dscriptContent == null || dscriptContent.isBlank()) { return null; }
        try {
            return com.zoho.deluge.langserver.dscript.DScriptLSP.analyze(dscriptContent);
        } catch (Exception e) {
            LOGGER.log(java.util.logging.Level.WARNING,
                    "Could not load page details for DScript action file: " + dscriptUri, e);
            return null;
        }
    }

    private void recordDscriptPage(URI documentURI, String page) {
        if (documentURI == null || page == null) {
            return;
        }
        AppSymbolTable app = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        if (app != null) {
            app.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.DSCRIPT_PAGE, documentURI, page);
        }
    }

    private static DiagnosticSeverity toSeverity(DScriptDiagnostic.Severity severity) {
        switch (severity) {
            case ERROR:   return DiagnosticSeverity.Error;
            case WARNING: return DiagnosticSeverity.Warning;
            default:      return DiagnosticSeverity.Information;
        }
    }

    void registerReportUsedLocation(URI reportUri) {
        String path = reportUri.getPath();
        if (path == null) { return; }
        String[] parts = path.replace('\\', '/').split("/");
        for (int i = 1; i < parts.length; i++) {
            if (REPORTS_DIR.equalsIgnoreCase(parts[i]) && i >= 2
                    && COMPONENTS_DIR.equalsIgnoreCase(parts[i - 2])) {
                var symbolTable = fileContentsTracker.getSymbolTable();
                if (!symbolTable.isLoaded()) { return; }
                var appTable = symbolTable.getAppForDocument(reportUri);
                if (appTable == null) { return; }
                appTable.recordFormReference(reportUri, parts[i - 1]);
                return;
            }
        }
    }
}
