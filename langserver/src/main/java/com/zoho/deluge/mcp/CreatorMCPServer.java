package com.zoho.deluge.mcp;

import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.zoho.deluge.langserver.DelugeLanguageServer;
import com.zoho.deluge.langserver.DelugeTextDocumentService;
import com.zoho.deluge.langserver.WorkspaceFileScanner;
import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.ProfileFieldEntry;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.ProfileModuleEntry;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.ProfileSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkflowEntry;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable;
import org.eclipse.lsp4j.*;

import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CreatorMCPServer {

    private static final Logger LOGGER = Logger.getLogger(CreatorMCPServer.class.getName());

    private static final Logger PERF_LOGGER = Logger.getLogger("deluge.perf");
    private static final Gson GSON = new Gson();

    static {

        String logDirProp = System.getProperty("deluge.log.dir");
        if (logDirProp != null && !logDirProp.isBlank()) {
            try {
                File logDir = new File(logDirProp);
                if (!logDir.isDirectory() && !logDir.mkdirs()) {
                    throw new IOException("Could not create log directory " + logDir);
                }
                String logPath = new File(logDir, "langserver.log").getPath();
                FileHandler fileHandler = new FileHandler(logPath, true);
                fileHandler.setFormatter(new SimpleFormatter());
                fileHandler.setLevel(Level.ALL);

                java.util.logging.Logger delugeRootLogger = java.util.logging.Logger.getLogger("com.zoho.deluge");
                delugeRootLogger.addHandler(fileHandler);
                delugeRootLogger.setLevel(Level.ALL);
            } catch (IOException e) {
                LOGGER.log(Level.WARNING, "Could not set up langserver.log file handler", e);
            }
        }
    }

    private static final String JSONRPC = "jsonrpc";
    private static final String JSONRPC_VERSION = "2.0";
    private static final String METHOD = "method";
    private static final String PARAMS = "params";
    private static final String ID = "id";
    private static final String RESULT = "result";
    private static final String ERROR = "error";

    private static final String SERVER_NAME = "creator-mcp-server";
    private static final String SERVER_VERSION = "1.0.0";

    private final DelugeLanguageServer languageServer;
    private final DelugeTextDocumentService textDocumentService;
    private final MCPLanguageClient mcpLanguageClient;
    private final FileContentsTracker fileContentsTracker;

    private volatile boolean running = true;
    private final List<String> workspaceRoots = new ArrayList<>();

    public CreatorMCPServer(DelugeLanguageServer sharedServer, MCPLanguageClient mcpLangClient) {
        this.languageServer = sharedServer;
        this.mcpLanguageClient = mcpLangClient;
        this.textDocumentService = (DelugeTextDocumentService) sharedServer.getTextDocumentService();
        this.fileContentsTracker = textDocumentService.getFileContentsTracker();
    }

    public boolean isRunning() {
        return running;
    }

    public void runLoop(BufferedReader reader, OutputStream out) throws IOException {
        while (running) {
            String message = readMessage(reader);
            if (message == null) {
                break;
            }
            String response = handleMessage(message);
            if (response != null) {
                writeMessage(out, response);
            }
        }
    }

    private String readMessage(BufferedReader reader) throws IOException {

        int contentLength = -1;
        String headerLine;
        while ((headerLine = reader.readLine()) != null) {
            headerLine = headerLine.trim();
            if (headerLine.isEmpty()) {
                break;
            }
            if (headerLine.toLowerCase().startsWith("content-length:")) {
                contentLength = Integer.parseInt(headerLine.substring(15).trim());
            }
        }
        if (headerLine == null || contentLength <= 0) {
            return null;
        }
        char[] body = new char[contentLength];
        int totalRead = 0;
        while (totalRead < contentLength) {
            int read = reader.read(body, totalRead, contentLength - totalRead);
            if (read == -1) {
                return null;
            }
            totalRead += read;
        }
        return new String(body);
    }

    private void writeMessage(OutputStream out, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        String header = "Content-Length: " + bytes.length + "\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.UTF_8));
        out.write(bytes);
        out.flush();
    }

    public String handleMessage(String json) {
        try {
            JsonObject request = GSON.fromJson(json, JsonObject.class);
            String method = request.has(METHOD) ? request.get(METHOD).getAsString() : null;

            if (method == null) {
                return null;
            }

            JsonObject params = new JsonObject();
            if (request.has(PARAMS) && request.get(PARAMS).isJsonObject()) {
                params = request.getAsJsonObject(PARAMS);
            }
            Object id = (request.has(ID) && !request.get(ID).isJsonNull()) ? request.get(ID) : null;

            if (id == null) {
                switch (method) {
                    case "initialized":
                    case "notifications/initialized":
                    case "$/cancelRequest":

                        break;
                    default:
                        LOGGER.log(Level.FINE, "Ignoring unknown notification: {0}", method);
                        break;
                }
                return null;
            }

            switch (method) {
                case "initialize":
                    return buildResponse(id, new JsonObject());
                case "shutdown":
                    running = false;
                    return buildResponse(id, new JsonObject());
                case "ping":
                    return buildResponse(id, new JsonObject());
                case "tools/list":
                    return buildResponse(id, handleToolsList());
                case "tools/call":
                    return buildResponse(id, handleToolsCall(params));
                default:
                    return buildErrorResponse(id, -32601, "Method not found: " + method);
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error handling message", e);
            return buildErrorResponse(null, -32603, "Internal error: " + e.getMessage());
        }
    }

    private JsonObject handleToolsList() {
        JsonObject result = new JsonObject();
        JsonArray toolsArray = new JsonArray();

        toolsArray.add(buildToolDefinition(
                "deluge/listApps",
                "List all Creator applications discovered from the workspace folder structure. " +
                        "Returns app names and their associated form names.",
                buildSchema(new String[]{}, new String[]{}, new String[]{}, new String[]{})));

        toolsArray.add(buildToolDefinition(
                "deluge/listForms",
                "List all Creator forms (with fields) in the workspace. Returns structured JSON " +
                        "sourced from the symbol table. Each form includes its fields with types and " +
                        "lookup references. Optionally filter by app name and/or form name.",
                buildSchema(new String[]{"appName", "formName"},
                        new String[]{"string", "string"},
                        new String[]{
                                "Optional app name to filter (returns forms for all apps if omitted)",
                                "Optional form link name to filter (returns all forms if omitted)"},
                        new String[]{})));

        toolsArray.add(buildToolDefinition(
                "deluge/getFormFields",
                "Return a compact text summary of Creator forms and their fields from the symbol table. " +
                        "Each form shows its name and line count, followed by fields sorted by declaration line. " +
                        "Each field entry shows: line number, link name, type, required flag, and lookup target. " +
                        "Example output:\n" +
                        "form Bay_Master (73 lines)\n" +
                        "    L5:  Bay_Details (section)\n" +
                        "    L12: Bay_Number (number, required)\n" +
                        "    L22: Room (picklist, required, lookup -> Room_Master)\n" +
                        "Optionally filter by app name and/or form name.",
                buildSchema(new String[]{"appName", "formName"},
                        new String[]{"string", "string"},
                        new String[]{
                                "Optional app name to filter (returns fields for all apps if omitted)",
                                "Optional form link name to filter (returns fields for all forms if omitted)"},
                        new String[]{})));

        toolsArray.add(buildToolDefinition(
                "deluge/getDiagnostics",
                "Return all compilation diagnostics (errors/warnings) across the entire application, " +
                        "as saved on disk. The application is determined from the given URI (any file within " +
                        "the app directory). Answered from the server's validation results; only files changed, " +
                        "added or deleted since they were last validated are re-checked (with their dependents). " +
                        "Pass fullScan=true to re-validate the whole application.",
                buildSchema(
                        new String[]{"uri", "fullScan"},
                        new String[]{"string", "boolean"},
                        new String[]{"File URI of any file within the application directory",
                                "Re-validate every file of the application (default false)"},
                        new String[]{"uri"})));

        toolsArray.add(buildToolDefinition(
                "deluge/applicationGraph",
                "Return a JSON graph of the application symbol table filtered by a profile name. " +
                        "Each form in the result includes only the modules/fields that the given profile " +
                        "has access to, together with their permission details (enabled permissions, " +
                        "field visibility, read-only state). " +
                        "Optionally filter to a single app with the 'appName' parameter.",
                buildSchema(
                        new String[]{"profileName", "appName"},
                        new String[]{"string", "string"},
                        new String[]{
                                "Profile link name to filter by (case-insensitive)",
                                "Optional app name to restrict the result to a single application"},
                        new String[]{"profileName"})));

        toolsArray.add(buildToolDefinition(
                "deluge/applicationPlainGraph",
                "Return a JSON graph of the application containing all forms, reports, workflows, and pages " +
                        "without any profile-based filtering or permission details. " +
                        "Each form includes its fields, reports/views, and workflow lifecycle entries. " +
                        "App-level pages are included as a flat list. " +
                        "Optionally filter to a single app with the 'appName' parameter.",
                buildSchema(
                        new String[]{"appName"},
                        new String[]{"string"},
                        new String[]{"Optional app name to restrict the result to a single application"},
                        new String[]{})));

        toolsArray.add(buildToolDefinition(
                "deluge/applicationFullGraph",
                "Return a JSON graph of the application without any profile filtering. " +
                        "Mirrors the on-disk Creator layout: forms (with fields, reports + their button " +
                        "workflows, lifecycle events, workflows/ entries grouped by category), pages " +
                        "(with panels/boards/charts/gauges/embedded reports/forms/search bars, .dshtml/.dszml " +
                        "snippets, and widget folders), permissions (roles.ds + profiles), and an " +
                        "appWorkflows block (library/functions/deluge/, common/custom-schedules/). " +
                        "Every script-bearing node carries a 'references' object listing the forms / fields / " +
                        "views / pages / roles / profiles / functions it references. " +
                        "Optionally filter to a single app with the 'appName' parameter.",
                buildSchema(
                        new String[]{"appName"},
                        new String[]{"string"},
                        new String[]{"Optional app name to restrict the result to a single application"},
                        new String[]{})));

        toolsArray.add(buildToolDefinition(
                "deluge/listProfiles",
                "List all Creator profiles defined in the workspace symbol table. " +
                        "Returns each profile's link name, display name, type, source URI, and the number " +
                        "of module-permission entries it contains. " +
                        "Optionally filter to a single application with the 'appName' parameter.",
                buildSchema(
                        new String[]{"appName"},
                        new String[]{"string"},
                        new String[]{"Optional app name to restrict results to a single application"},
                        new String[]{})));

        result.add("tools", toolsArray);
        return result;
    }

    private JsonObject handleToolsCall(JsonObject params) {
        String toolName = params.has("name") ? params.get("name").getAsString() : "";
        JsonObject arguments = params.has("arguments") ? params.getAsJsonObject("arguments") : new JsonObject();

        try {
            switch (toolName) {
                case "deluge/listApps":
                    return toolListApps(arguments);
                case "deluge/listForms":
                    return toolListForms(arguments);
                case "deluge/getFormFields":
                    return toolGetFormFields(arguments);
                case "deluge/getDiagnostics":
                    return toolGetDiagnostics(arguments);
                case "deluge/applicationGraph":
                    return toolApplicationGraph(arguments);
                case "deluge/applicationPlainGraph":
                    return toolApplicationPlainGraph(arguments);
                case "deluge/applicationFullGraph":
                    return toolApplicationFullGraph(arguments);
                case "deluge/listProfiles":
                    return toolListProfiles(arguments);
                default:
                    return buildToolError("Unknown tool: " + toolName);
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error executing tool: " + toolName, e);
            return buildToolError("Tool execution error: " + e.getMessage());
        }
    }

    private JsonObject toolListApps(JsonObject args) {

        Map<String, Set<String>> workspaceApps = fileContentsTracker.getWorkspaceApps();

        JsonArray appsArray = new JsonArray();
        for (Map.Entry<String, Set<String>> entry : workspaceApps.entrySet()) {
            JsonObject appJson = new JsonObject();
            appJson.addProperty("appName", entry.getKey());
            appJson.addProperty("formCount", entry.getValue().size());
            JsonArray formNamesArray = new JsonArray();
            List<String> sortedForms = new ArrayList<>(entry.getValue());
            Collections.sort(sortedForms);
            for (String formName : sortedForms) {
                formNamesArray.add(formName);
            }
            appJson.add("forms", formNamesArray);
            appsArray.add(appJson);
        }

        JsonObject content = new JsonObject();
        content.addProperty("appCount", appsArray.size());
        content.add("apps", appsArray);

        return buildToolResult(content);
    }

    private JsonObject toolListForms(JsonObject args) {
        String filterApp = (args.has("appName") && !args.get("appName").isJsonNull())
                ? args.get("appName").getAsString().toLowerCase() : null;
        String filterForm = (args.has("formName") && !args.get("formName").isJsonNull())
                ? args.get("formName").getAsString().toLowerCase() : null;

        WorkspaceSymbolTable symbolTable = fileContentsTracker.getSymbolTable();

        if (filterApp != null) {
            AppSymbolTable appTable = symbolTable.getApp(filterApp);
            JsonObject appObj = buildAppFormsJson(filterApp, appTable, filterForm);
            return buildToolResult(appObj);
        }

        JsonArray appsArray = new JsonArray();
        List<String> appNames = new ArrayList<>(symbolTable.getAppNames());
        Collections.sort(appNames);
        for (String appName : appNames) {
            AppSymbolTable appTable = symbolTable.getApp(appName);
            appsArray.add(buildAppFormsJson(appName, appTable, filterForm));
        }
        JsonObject content = new JsonObject();
        content.add("apps", appsArray);
        return buildToolResult(content);
    }

    private JsonObject buildAppFormsJson(String appName, AppSymbolTable appTable, String filterForm) {
        JsonObject appObj = new JsonObject();
        appObj.addProperty("appName", appName);

        String appUri = "";
        if (appTable != null) {
            for (FormSymbol fs : appTable.getForms().values()) {
                String derived = deriveAppUriString(fs.getSourceUri());
                if (derived != null) {
                    appUri = derived;
                    break;
                }
            }
        }
        appObj.addProperty("appUri", appUri);

        JsonArray formsArray = new JsonArray();
        if (appTable != null) {
            List<FormSymbol> formList = new ArrayList<>(appTable.getForms().values());
            formList.sort(Comparator.comparing(f -> f.getLinkName() != null ? f.getLinkName().toLowerCase() : ""));

            for (FormSymbol formSymbol : formList) {
                String formLinkName = formSymbol.getLinkName();
                if (formLinkName == null || formSymbol.getSourceUri() == null) {
                    continue;
                }
                if (filterForm != null && !filterForm.equals(formLinkName.toLowerCase())) {
                    continue;
                }

                JsonObject formObj = new JsonObject();
                formObj.addProperty("name", formLinkName);
                String displayName = formSymbol.getDisplayName();
                formObj.addProperty("displayName", displayName != null ? displayName : formLinkName);
                formObj.addProperty("uri", formSymbol.getSourceUri().toString());

                List<FieldSymbol> fieldList = new ArrayList<>();
                for (String key : formSymbol.getFieldNames()) {
                    FieldSymbol fs = formSymbol.getField(key);
                    if (fs != null) {
                        fieldList.add(fs);
                    }
                }
                fieldList.sort((a, b) -> {
                    int lineA = a.getDeclarationRange() != null ? a.getDeclarationRange().getStart().getLine() : Integer.MAX_VALUE;
                    int lineB = b.getDeclarationRange() != null ? b.getDeclarationRange().getStart().getLine() : Integer.MAX_VALUE;
                    int cmp = Integer.compare(lineA, lineB);
                    return cmp != 0 ? cmp : String.CASE_INSENSITIVE_ORDER.compare(
                            a.getLinkName() != null ? a.getLinkName() : "",
                            b.getLinkName() != null ? b.getLinkName() : "");
                });

                JsonArray fieldsArray = new JsonArray();
                for (FieldSymbol fs : fieldList) {
                    if (fs.getLinkName() == null) {
                        continue;
                    }
                    JsonObject fieldObj = new JsonObject();
                    fieldObj.addProperty("name", fs.getLinkName());
                    String fieldDisplayName = fs.getDisplayName();
                    fieldObj.addProperty("displayName", fieldDisplayName != null ? fieldDisplayName : fs.getLinkName());
                    fieldObj.addProperty("type", fs.getFieldType() != null ? fs.getFieldType() : "");
                    if (fs.isLookup()) {
                        JsonObject lookupObj = new JsonObject();
                        lookupObj.addProperty("target", fs.getLookupFormName());
                        String displayFormat = fs.getLookupFieldName();
                        if (displayFormat != null && !displayFormat.isEmpty()) {
                            lookupObj.addProperty("displayFormat", displayFormat);
                        }
                        fieldObj.add("lookup", lookupObj);
                    }
                    fieldsArray.add(fieldObj);
                }
                formObj.add("fields", fieldsArray);
                formsArray.add(formObj);
            }
        }
        appObj.add("forms", formsArray);
        return appObj;
    }

    private static String deriveAppUriString(URI formUri) {
        if (formUri == null) {
            return null;
        }
        String path = formUri.getPath();
        if (path == null) {
            return null;
        }
        String lower = path.toLowerCase();
        int idx = lower.indexOf(CreatorApplicationDirectorySchema.segment(CreatorApplicationDirectorySchema.COMPONENTS_DIR));
        if (idx < 0) {
            return null;
        }
        return "file://" + path.substring(0, idx);
    }

    private JsonObject toolGetFormFields(JsonObject args) {
        String filterApp  = (args.has("appName")  && !args.get("appName").isJsonNull())
                ? args.get("appName").getAsString().toLowerCase() : null;
        String filterForm = (args.has("formName") && !args.get("formName").isJsonNull())
                ? args.get("formName").getAsString().toLowerCase() : null;

        WorkspaceSymbolTable symbolTable =
                fileContentsTracker.getSymbolTable();

        StringBuilder sb = new StringBuilder();
        int totalFormCount = 0;

        for (String appName : symbolTable.getAppNames()) {
            if (filterApp != null && !filterApp.equals(appName)) {
                continue;
            }
            AppSymbolTable appTable =
                    symbolTable.getApp(appName);
            if (appTable == null) {
                continue;
            }
            for (Map.Entry<String, FormSymbol> entry
                    : appTable.getForms().entrySet()) {
                FormSymbol formSymbol = entry.getValue();
                String formLinkName = formSymbol.getLinkName();
                if (filterForm != null && !filterForm.equals(formLinkName != null ? formLinkName.toLowerCase() : "")) {
                    continue;
                }

                int lineCount = 0;
                if (formSymbol.getSourceUri() != null) {
                    String content = fileContentsTracker.getContents(formSymbol.getSourceUri());
                    if (content != null) {
                        lineCount = content.split("\n", -1).length;
                    }
                }

                String displayFormName = formLinkName != null ? formLinkName : entry.getKey();
                if (totalFormCount > 0) {
                    sb.append('\n');
                }
                sb.append("form ").append(displayFormName);
                if (lineCount > 0) {
                    sb.append(" (").append(lineCount).append(" lines)");
                }
                sb.append('\n');

                List<FieldSymbol> fieldSymbols = new ArrayList<>();
                for (String fieldName : formSymbol.getFieldNames()) {
                    FieldSymbol fs = formSymbol.getField(fieldName);
                    if (fs != null) {
                        fieldSymbols.add(fs);
                    }
                }
                fieldSymbols.sort((a, b) -> {
                    int lineA = a.getDeclarationRange() != null ? a.getDeclarationRange().getStart().getLine() : Integer.MAX_VALUE;
                    int lineB = b.getDeclarationRange() != null ? b.getDeclarationRange().getStart().getLine() : Integer.MAX_VALUE;
                    int cmp = Integer.compare(lineA, lineB);
                    return cmp != 0 ? cmp : String.CASE_INSENSITIVE_ORDER.compare(
                            a.getLinkName() != null ? a.getLinkName() : "",
                            b.getLinkName() != null ? b.getLinkName() : "");
                });

                for (FieldSymbol fs : fieldSymbols) {
                    int fieldLine = fs.getDeclarationRange() != null
                            ? fs.getDeclarationRange().getStart().getLine() + 1 : 0;
                    String lineLabel = fieldLine > 0 ? "L" + fieldLine : "L?";

                    StringBuilder attrs = new StringBuilder();
                    if (fs.getFieldType() != null && !fs.getFieldType().isEmpty()) {
                        attrs.append(fs.getFieldType());
                    }
                    if (fs.isRequired()) {
                        if (attrs.length() > 0) {
                            attrs.append(", ");
                        }
                        attrs.append("required");
                    }
                    if (fs.isLookup()) {
                        if (attrs.length() > 0) {
                            attrs.append(", ");
                        }
                        attrs.append("lookup -> ").append(fs.getLookupFormName());
                        if (fs.getLookupFieldName() != null) {
                            attrs.append('.').append(fs.getLookupFieldName());
                        }
                    }

                    sb.append("    ").append(lineLabel).append(": ");
                    sb.append(fs.getLinkName());
                    if (attrs.length() > 0) {
                        sb.append(" (").append(attrs).append(')');
                    }
                    sb.append('\n');
                }

                totalFormCount++;
            }
        }

        JsonObject result = new JsonObject();
        JsonArray contentArray = new JsonArray();
        JsonObject textContent = new JsonObject();
        textContent.addProperty("type", "text");
        textContent.addProperty("text", sb.toString());
        contentArray.add(textContent);
        result.add("content", contentArray);
        return result;
    }

    private JsonObject toolGetDiagnostics(JsonObject args) {
        String uri = args.get("uri").getAsString();

        String appName = extractAppNameFromUri(uri);
        if (appName == null) {
            return buildToolError("Could not determine application name from URI: " + uri);
        }

        java.nio.file.Path appDir = getAppDirectoryFromUri(uri);
        if (appDir == null || !java.nio.file.Files.isDirectory(appDir)) {
            return buildToolError("Could not find application directory for: " + uri);
        }

        boolean fullScan = args.has("fullScan") && args.get("fullScan").getAsBoolean();
        appDir = appDir.toAbsolutePath().normalize();
        String appDirUri = appDir.toUri().toString();

        DelugeTextDocumentService.AppDiagnostics result;
        try {
            result = textDocumentService.diagnosticsForApp(appDir, fullScan);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "[getDiagnostics] failed for " + appDir, e);
            return buildToolError("Could not compute diagnostics: " + e.getMessage());
        }
        LOGGER.log(Level.INFO, "[getDiagnostics] app ''{0}'': {1}, {2} file(s) re-validated",
                new Object[]{appName, result.scan(), result.revalidatedFiles()});

        JsonArray diagArray = new JsonArray();
        int totalErrors = 0;
        int totalWarnings = 0;

        for (Map.Entry<String, List<Diagnostic>> entry : result.diagnostics().entrySet()) {
            String fileUri = entry.getKey();
            if (!fileUri.startsWith(appDirUri)) {
                continue;
            }
            List<Diagnostic> diagnostics = new ArrayList<>(entry.getValue());
            if (diagnostics.isEmpty()) {
                continue;
            }
            diagnostics.sort(Comparator.comparingInt(d -> d.getRange() != null ? d.getRange().getStart().getLine() : 0));

            String relativePath = fileUri.substring(appDirUri.length());
            if (relativePath.startsWith("/")) {
                relativePath = relativePath.substring(1);
            }

            for (Diagnostic d : diagnostics) {
                JsonObject diagJson = new JsonObject();
                diagJson.addProperty("file", relativePath);
                diagJson.addProperty("line", d.getRange() != null ? d.getRange().getStart().getLine() + 1 : 0);
                diagJson.addProperty("message", d.getMessage());
                diagJson.addProperty("severity", d.getSeverity() == DiagnosticSeverity.Warning ? "warning" : "error");
                diagArray.add(diagJson);

                if (d.getSeverity() == DiagnosticSeverity.Warning) {
                    totalWarnings++;
                } else {
                    totalErrors++;
                }
            }
        }

        for (String uiFile : CreatorApplicationDirectorySchema.UI_MANDATORY_WEB_FILES) {
            String mandatoryFile = CreatorApplicationDirectorySchema.DEVICES_DIR + "/"
                    + CreatorApplicationDirectorySchema.UI_WEB_DEVICE_DIR + "/" + uiFile;
            if (!java.nio.file.Files.exists(appDir.resolve(mandatoryFile))) {
                JsonObject diagJson = new JsonObject();
                diagJson.addProperty("file", mandatoryFile);
                diagJson.addProperty("line", 0);
                diagJson.addProperty("message", "Mandatory UI file '" + mandatoryFile + "' is missing.");
                diagJson.addProperty("severity", "error");
                diagArray.add(diagJson);
                totalErrors++;
            }
        }

        JsonObject content = new JsonObject();
        content.addProperty("appName", appName);
        content.addProperty("totalErrors", totalErrors);
        content.addProperty("totalWarnings", totalWarnings);
        if (totalErrors == 0 && totalWarnings == 0) {
            content.addProperty("status", "success");
            content.addProperty("message", "No compilation errors found.");
        } else {
            content.addProperty("status", "failed");
        }
        content.add("diagnostics", diagArray);
        content.addProperty("scan", result.scan());
        content.addProperty("revalidatedFiles", result.revalidatedFiles());

        return buildToolResult(content);
    }

    private String buildResponse(Object id, JsonObject result) {
        JsonObject response = new JsonObject();
        response.addProperty(JSONRPC, JSONRPC_VERSION);
        if (id != null) {
            if (id instanceof com.google.gson.JsonElement) {
                response.add(ID, (com.google.gson.JsonElement) id);
            }
        }
        response.add(RESULT, result);
        return GSON.toJson(response);
    }

    private String buildErrorResponse(Object id, int code, String message) {
        JsonObject response = new JsonObject();
        response.addProperty(JSONRPC, JSONRPC_VERSION);
        if (id != null) {
            if (id instanceof com.google.gson.JsonElement) {
                response.add(ID, (com.google.gson.JsonElement) id);
            }
        }
        JsonObject error = new JsonObject();
        error.addProperty("code", code);
        error.addProperty("message", message);
        response.add(ERROR, error);
        return GSON.toJson(response);
    }

    private JsonObject buildToolResult(JsonObject data) {
        JsonObject result = new JsonObject();
        JsonArray contentArray = new JsonArray();
        JsonObject textContent = new JsonObject();
        textContent.addProperty("type", "text");
        textContent.addProperty("text", GSON.toJson(data));
        contentArray.add(textContent);
        result.add("content", contentArray);
        return result;
    }

    private JsonObject buildToolError(String message) {
        JsonObject result = new JsonObject();
        JsonArray contentArray = new JsonArray();
        JsonObject textContent = new JsonObject();
        textContent.addProperty("type", "text");
        textContent.addProperty("text", message);
        contentArray.add(textContent);
        result.add("content", contentArray);
        result.addProperty("isError", true);
        return result;
    }

    private JsonObject toolListProfiles(JsonObject args) {
        String filterApp = args.has("appName") && !args.get("appName").isJsonNull()
                ? args.get("appName").getAsString().toLowerCase() : null;

        WorkspaceSymbolTable symbolTable = fileContentsTracker.getSymbolTable();

        JsonArray appsArray = new JsonArray();
        List<String> appNames = new ArrayList<>(symbolTable.getAppNames());
        Collections.sort(appNames);

        for (String appName : appNames) {
            if (filterApp != null && !filterApp.equals(appName)) {
                continue;
            }
            AppSymbolTable appTable = symbolTable.getApp(appName);
            if (appTable == null) {
                continue;
            }

            JsonArray profilesArray = new JsonArray();
            List<ProfileSymbol> profileList = new ArrayList<>(appTable.getProfiles().values());
            profileList.sort(Comparator.comparing(p -> p.getProfileLinkName().toLowerCase()));

            for (ProfileSymbol profile : profileList) {
                JsonObject profileObj = new JsonObject();
                profileObj.addProperty("linkName", profile.getProfileLinkName());
                profileObj.addProperty("displayName", profile.getProfileDisplayName());
                profileObj.addProperty("type", profile.getProfileType());
                if (profile.getSourceUri() != null) {
                    profileObj.addProperty("uri", profile.getSourceUri().toString());
                }
                profileObj.addProperty("moduleCount", profile.getModules().size());
                profilesArray.add(profileObj);
            }

            JsonObject appObj = new JsonObject();
            appObj.addProperty("appName", appName);
            appObj.addProperty("profileCount", profilesArray.size());
            appObj.add("profiles", profilesArray);
            appsArray.add(appObj);
        }

        JsonObject content = new JsonObject();
        content.add("apps", appsArray);
        return buildToolResult(content);
    }

    private JsonObject toolApplicationGraph(JsonObject args) {
        String profileName = args.has("profileName") && !args.get("profileName").isJsonNull()
                ? args.get("profileName").getAsString() : null;
        String filterApp = args.has("appName") && !args.get("appName").isJsonNull()
                ? args.get("appName").getAsString().toLowerCase() : null;

        WorkspaceSymbolTable symbolTable = fileContentsTracker.getSymbolTable();

        JsonArray appsArray = new JsonArray();
        List<String> appNames = new ArrayList<>(symbolTable.getAppNames());
        Collections.sort(appNames);

        for (String appName : appNames) {
            if (filterApp != null && !filterApp.equals(appName)) {
                continue;
            }
            AppSymbolTable appTable = symbolTable.getApp(appName);
            if (appTable == null) {
                continue;
            }

            List<ProfileSymbol> profilesToEmit = new ArrayList<>();
            if (profileName == null || profileName.isEmpty()) {
                List<ProfileSymbol> all = new ArrayList<>(appTable.getProfiles().values());
                all.sort(Comparator.comparing(p -> p.getProfileLinkName().toLowerCase()));
                profilesToEmit.addAll(all);
            } else {
                ProfileSymbol p = appTable.getProfile(profileName);
                if (p != null) {
                    profilesToEmit.add(p);
                }
            }
            if (profilesToEmit.isEmpty()) {

                profilesToEmit.add(null);
            }

            String appUri = "";
            for (FormSymbol fs : appTable.getForms().values()) {
                String derived = deriveAppUriString(fs.getSourceUri());
                if (derived != null) {
                    appUri = derived;
                    break;
                }
            }

            for (ProfileSymbol profile : profilesToEmit) {
            JsonObject appObj = new JsonObject();
            appObj.addProperty("appName", appName);
            appObj.addProperty("appUri", appUri);
            if (profile != null) {
                appObj.addProperty("profileLinkName", profile.getProfileLinkName());
                appObj.addProperty("profileDisplayName", profile.getProfileDisplayName());
                appObj.addProperty("profileType", profile.getProfileType());
            }

            JsonArray formsArray = new JsonArray();

            List<String> moduleNames = new ArrayList<>(
                    profile != null ? profile.getModules().keySet() : appTable.getForms().keySet());
            Collections.sort(moduleNames);

            for (String moduleLinkName : moduleNames) {
                ProfileModuleEntry moduleEntry = profile != null ? profile.getModule(moduleLinkName) : null;
                if (profile != null && moduleEntry == null) {
                    continue;
                }

                FormSymbol formSymbol = appTable.getForm(moduleLinkName);

                if (formSymbol == null || formSymbol.getSourceUri() == null) {
                    continue;
                }

                JsonObject formObj = new JsonObject();
                formObj.addProperty("name", formSymbol.getLinkName());
                String dn = formSymbol.getDisplayName();
                formObj.addProperty("displayName", dn != null ? dn : formSymbol.getLinkName());
                formObj.addProperty("uri", formSymbol.getSourceUri().toString());

                if (moduleEntry != null) {
                    List<String> perms = new ArrayList<>(moduleEntry.getEnabledPermissions());
                    Collections.sort(perms);
                    if (!perms.isEmpty()) {
                        JsonArray permArray = new JsonArray();
                        for (String perm : perms) {
                            permArray.add(perm);
                        }
                        formObj.add("enabledPermissions", permArray);
                    }
                }

                JsonArray fieldsArray = new JsonArray();

                List<FieldSymbol> fieldList = new ArrayList<>();
                for (String fieldKey : formSymbol.getFieldNames()) {
                    FieldSymbol fieldSymbol = formSymbol.getField(fieldKey);
                    if (fieldSymbol != null) {
                        fieldList.add(fieldSymbol);
                    }
                }
                fieldList.sort((a, b) -> {
                    int la = a.getDeclarationRange() != null ? a.getDeclarationRange().getStart().getLine() : Integer.MAX_VALUE;
                    int lb = b.getDeclarationRange() != null ? b.getDeclarationRange().getStart().getLine() : Integer.MAX_VALUE;
                    int cmp = Integer.compare(la, lb);
                    return cmp != 0 ? cmp : String.CASE_INSENSITIVE_ORDER.compare(
                            a.getLinkName() != null ? a.getLinkName() : "",
                            b.getLinkName() != null ? b.getLinkName() : "");
                });

                for (FieldSymbol fieldSymbol : fieldList) {
                    if (fieldSymbol.getLinkName() == null) {
                        continue;
                    }
                    ProfileFieldEntry pfe = moduleEntry != null ? moduleEntry.getField(fieldSymbol.getLinkName()) : null;

                    boolean visible;
                    if (moduleEntry == null) {
                        visible = true;
                    } else {
                        visible = pfe != null ? pfe.isVisible() : moduleEntry.isAllFieldsVisible();
                    }
                    if (!visible) {
                        continue;
                    }

                    JsonObject fieldObj = new JsonObject();
                    fieldObj.addProperty("name", fieldSymbol.getLinkName());
                    String fdn = fieldSymbol.getDisplayName();
                    fieldObj.addProperty("displayName", fdn != null ? fdn : fieldSymbol.getLinkName());
                    fieldObj.addProperty("type", fieldSymbol.getFieldType() != null ? fieldSymbol.getFieldType() : "");
                    if (fieldSymbol.isLookup()) {
                        JsonObject lookupObj = new JsonObject();
                        lookupObj.addProperty("target", fieldSymbol.getLookupFormName());
                        String fmt = fieldSymbol.getLookupFieldName();
                        if (fmt != null && !fmt.isEmpty()) {
                            lookupObj.addProperty("displayFormat", fmt);
                        }
                        fieldObj.add("lookup", lookupObj);
                    }
                    fieldObj.addProperty("readOnly", pfe != null && pfe.isReadOnly());
                    fieldsArray.add(fieldObj);
                }
                formObj.add("fields", fieldsArray);

                JsonArray reportsArray = new JsonArray();
                List<String> viewNames = new ArrayList<>(formSymbol.getViewNames());
                Collections.sort(viewNames);
                for (String viewName : viewNames) {
                    JsonObject reportObj = new JsonObject();
                    reportObj.addProperty("name", viewName);
                    URI viewUri = formSymbol.getViewUri(viewName);
                    if (viewUri != null) {
                        reportObj.addProperty("uri", viewUri.toString());
                    }
                    reportsArray.add(reportObj);
                }
                formObj.add("reports", reportsArray);

                final List<String> STANDARD_EVENTS = java.util.Arrays.asList(
                        "on add", "on edit", "on add or edit", "on validate", "on delete");
                JsonObject eventsObj = new JsonObject();
                for (String key : STANDARD_EVENTS) {
                    eventsObj.add(key, new JsonArray());
                }
                JsonArray scheduledArray = new JsonArray();

                for (WorkflowEntry we : formSymbol.getWorkflowEntries()) {
                    String recordEvent = we.getRecordEvent();
                    JsonObject wfObj = new JsonObject();
                    wfObj.addProperty("name", we.getWorkflowLinkName());
                    wfObj.addProperty("displayName", we.getWorkflowDisplayName());
                    wfObj.addProperty("stage", workflowTypeToStage(we.getEventType()));
                    String wfUri = we.getSourceUri() != null ? we.getSourceUri().toString() : null;
                    if (wfUri != null) {
                        wfObj.addProperty("uri", wfUri);
                    }
                    if (recordEvent != null && !recordEvent.isEmpty()) {
                        if (!eventsObj.has(recordEvent)) {
                            eventsObj.add(recordEvent, new JsonArray());
                        }
                        eventsObj.getAsJsonArray(recordEvent).add(wfObj);
                    } else {
                        scheduledArray.add(wfObj);
                    }
                }

                List<String> emptyKeys = new ArrayList<>();
                for (java.util.Map.Entry<String, com.google.gson.JsonElement> e : eventsObj.entrySet()) {
                    if (e.getValue().isJsonArray() && e.getValue().getAsJsonArray().size() == 0) {
                        emptyKeys.add(e.getKey());
                    }
                }
                for (String k : emptyKeys) {
                    eventsObj.remove(k);
                }
                if (eventsObj.size() > 0) {
                    formObj.add("events", eventsObj);
                }
                if (scheduledArray.size() > 0) {
                    formObj.add("scheduled", scheduledArray);
                }

                formsArray.add(formObj);
            }
            appObj.add("forms", formsArray);

            JsonArray pagesArray = new JsonArray();
            List<String> pageNames = new ArrayList<>(appTable.getPageNames());
            Collections.sort(pageNames);
            for (String pageName : pageNames) {
                pagesArray.add(pageName);
            }
            appObj.add("pages", pagesArray);

            appsArray.add(appObj);
            }
        }

        JsonObject content = new JsonObject();
        content.addProperty("profileName", profileName);
        content.add("apps", appsArray);
        return buildToolResult(content);
    }

    private JsonObject toolApplicationPlainGraph(JsonObject args) {
        String filterApp = args.has("appName") && !args.get("appName").isJsonNull()
                ? args.get("appName").getAsString().toLowerCase() : null;

        WorkspaceSymbolTable symbolTable = fileContentsTracker.getSymbolTable();

        JsonArray appsArray = new JsonArray();
        List<String> appNames = new ArrayList<>(symbolTable.getAppNames());
        Collections.sort(appNames);

        for (String appName : appNames) {
            if (filterApp != null && !filterApp.equals(appName)) {
                continue;
            }
            AppSymbolTable appTable = symbolTable.getApp(appName);
            if (appTable == null) {
                continue;
            }

            String appUri = "";
            for (FormSymbol fs : appTable.getForms().values()) {
                String derived = deriveAppUriString(fs.getSourceUri());
                if (derived != null) {
                    appUri = derived;
                    break;
                }
            }

            JsonObject appObj = new JsonObject();
            appObj.addProperty("appName", appName);
            appObj.addProperty("appUri", appUri);

            JsonArray formsArray = new JsonArray();
            List<String> formNames = new ArrayList<>(appTable.getForms().keySet());
            Collections.sort(formNames);

            for (String formLinkName : formNames) {
                FormSymbol formSymbol = appTable.getForm(formLinkName);
                if (formSymbol == null || formSymbol.getSourceUri() == null) {
                    continue;
                }

                JsonObject formObj = new JsonObject();
                formObj.addProperty("name", formSymbol.getLinkName());
                String dn = formSymbol.getDisplayName();
                formObj.addProperty("displayName", dn != null ? dn : formSymbol.getLinkName());
                formObj.addProperty("uri", formSymbol.getSourceUri().toString());

                JsonArray fieldsArray = new JsonArray();
                List<FieldSymbol> fieldList = new ArrayList<>();
                for (String fieldKey : formSymbol.getFieldNames()) {
                    FieldSymbol fieldSymbol = formSymbol.getField(fieldKey);
                    if (fieldSymbol != null) {
                        fieldList.add(fieldSymbol);
                    }
                }
                fieldList.sort((a, b) -> {
                    int la = a.getDeclarationRange() != null ? a.getDeclarationRange().getStart().getLine() : Integer.MAX_VALUE;
                    int lb = b.getDeclarationRange() != null ? b.getDeclarationRange().getStart().getLine() : Integer.MAX_VALUE;
                    int cmp = Integer.compare(la, lb);
                    return cmp != 0 ? cmp : String.CASE_INSENSITIVE_ORDER.compare(
                            a.getLinkName() != null ? a.getLinkName() : "",
                            b.getLinkName() != null ? b.getLinkName() : "");
                });

                for (FieldSymbol fieldSymbol : fieldList) {
                    if (fieldSymbol.getLinkName() == null) {
                        continue;
                    }
                    JsonObject fieldObj = new JsonObject();
                    fieldObj.addProperty("name", fieldSymbol.getLinkName());
                    String fdn = fieldSymbol.getDisplayName();
                    fieldObj.addProperty("displayName", fdn != null ? fdn : fieldSymbol.getLinkName());
                    fieldObj.addProperty("type", fieldSymbol.getFieldType() != null ? fieldSymbol.getFieldType() : "");
                    if (fieldSymbol.isLookup()) {
                        JsonObject lookupObj = new JsonObject();
                        lookupObj.addProperty("target", fieldSymbol.getLookupFormName());
                        String fmt = fieldSymbol.getLookupFieldName();
                        if (fmt != null && !fmt.isEmpty()) {
                            lookupObj.addProperty("displayFormat", fmt);
                        }
                        fieldObj.add("lookup", lookupObj);
                    }
                    fieldsArray.add(fieldObj);
                }
                formObj.add("fields", fieldsArray);

                JsonArray reportsArray = new JsonArray();
                List<String> viewNames = new ArrayList<>(formSymbol.getViewNames());
                Collections.sort(viewNames);
                for (String viewName : viewNames) {
                    JsonObject reportObj = new JsonObject();
                    reportObj.addProperty("name", viewName);
                    URI viewUri = formSymbol.getViewUri(viewName);
                    if (viewUri != null) {
                        reportObj.addProperty("uri", viewUri.toString());
                    }
                    reportsArray.add(reportObj);
                }
                formObj.add("reports", reportsArray);

                final List<String> STANDARD_EVENTS = java.util.Arrays.asList(
                        "on add", "on edit", "on add or edit", "on validate", "on delete");
                JsonObject eventsObj = new JsonObject();
                for (String key : STANDARD_EVENTS) {
                    eventsObj.add(key, new JsonArray());
                }
                JsonArray scheduledArray = new JsonArray();

                for (WorkflowEntry we : formSymbol.getWorkflowEntries()) {
                    String recordEvent = we.getRecordEvent();
                    JsonObject wfObj = new JsonObject();
                    wfObj.addProperty("name", we.getWorkflowLinkName());
                    wfObj.addProperty("displayName", we.getWorkflowDisplayName());
                    wfObj.addProperty("stage", workflowTypeToStage(we.getEventType()));
                    String wfUri = we.getSourceUri() != null ? we.getSourceUri().toString() : null;
                    if (wfUri != null) {
                        wfObj.addProperty("uri", wfUri);
                    }
                    if (recordEvent != null && !recordEvent.isEmpty()) {
                        if (!eventsObj.has(recordEvent)) {
                            eventsObj.add(recordEvent, new JsonArray());
                        }
                        eventsObj.getAsJsonArray(recordEvent).add(wfObj);
                    } else {
                        scheduledArray.add(wfObj);
                    }
                }

                List<String> emptyKeys = new ArrayList<>();
                for (java.util.Map.Entry<String, com.google.gson.JsonElement> e : eventsObj.entrySet()) {
                    if (e.getValue().isJsonArray() && e.getValue().getAsJsonArray().size() == 0) {
                        emptyKeys.add(e.getKey());
                    }
                }
                for (String k : emptyKeys) {
                    eventsObj.remove(k);
                }
                if (eventsObj.size() > 0) {
                    formObj.add("events", eventsObj);
                }
                if (scheduledArray.size() > 0) {
                    formObj.add("scheduled", scheduledArray);
                }

                formsArray.add(formObj);
            }
            appObj.add("forms", formsArray);

            JsonArray pagesArray = new JsonArray();
            List<String> pageNames = new ArrayList<>(appTable.getPageNames());
            Collections.sort(pageNames);
            for (String pageName : pageNames) {
                pagesArray.add(pageName);
            }
            appObj.add("pages", pagesArray);

            appsArray.add(appObj);
        }

        JsonObject content = new JsonObject();
        content.add("apps", appsArray);
        return buildToolResult(content);
    }

    private JsonObject toolApplicationFullGraph(JsonObject args) {
        String filterApp = args.has("appName") && !args.get("appName").isJsonNull()
                ? args.get("appName").getAsString().toLowerCase() : null;

        WorkspaceSymbolTable symbolTable = fileContentsTracker.getSymbolTable();

        JsonArray appsArray = new JsonArray();
        List<String> appNames = new ArrayList<>(symbolTable.getAppNames());
        Collections.sort(appNames);

        for (String appName : appNames) {
            if (filterApp != null && !filterApp.equals(appName)) {
                continue;
            }
            AppSymbolTable appTable = symbolTable.getApp(appName);
            if (appTable == null) {
                continue;
            }

            String appUri = "";
            for (FormSymbol fs : appTable.getForms().values()) {
                String derived = deriveAppUriString(fs.getSourceUri());
                if (derived != null) {
                    appUri = derived;
                    break;
                }
            }

            JsonObject appObj = new JsonObject();
            appObj.addProperty("appName", appName);
            appObj.addProperty("appUri", appUri);

            JsonArray formsArray = new JsonArray();
            List<String> formNames = new ArrayList<>(appTable.getForms().keySet());
            Collections.sort(formNames);

            for (String formLinkName : formNames) {
                FormSymbol formSymbol = appTable.getForm(formLinkName);
                if (formSymbol == null || formSymbol.getSourceUri() == null) {
                    continue;
                }

                JsonObject formObj = new JsonObject();
                formObj.addProperty("name", formSymbol.getLinkName());
                String dn = formSymbol.getDisplayName();
                formObj.addProperty("displayName", dn != null ? dn : formSymbol.getLinkName());
                formObj.addProperty("uri", formSymbol.getSourceUri().toString());

                JsonArray fieldsArray = new JsonArray();
                List<FieldSymbol> fieldList = new ArrayList<>();
                for (String fieldKey : formSymbol.getFieldNames()) {
                    FieldSymbol fieldSymbol = formSymbol.getField(fieldKey);
                    if (fieldSymbol != null) {
                        fieldList.add(fieldSymbol);
                    }
                }
                fieldList.sort((a, b) -> {
                    int la = a.getDeclarationRange() != null ? a.getDeclarationRange().getStart().getLine() : Integer.MAX_VALUE;
                    int lb = b.getDeclarationRange() != null ? b.getDeclarationRange().getStart().getLine() : Integer.MAX_VALUE;
                    int cmp = Integer.compare(la, lb);
                    return cmp != 0 ? cmp : String.CASE_INSENSITIVE_ORDER.compare(
                            a.getLinkName() != null ? a.getLinkName() : "",
                            b.getLinkName() != null ? b.getLinkName() : "");
                });
                for (FieldSymbol fieldSymbol : fieldList) {
                    if (fieldSymbol.getLinkName() == null) {
                        continue;
                    }
                    JsonObject fieldObj = new JsonObject();
                    fieldObj.addProperty("name", fieldSymbol.getLinkName());
                    String fdn = fieldSymbol.getDisplayName();
                    fieldObj.addProperty("displayName", fdn != null ? fdn : fieldSymbol.getLinkName());
                    fieldObj.addProperty("type", fieldSymbol.getFieldType() != null ? fieldSymbol.getFieldType() : "");
                    if (fieldSymbol.isLookup()) {
                        JsonObject lookupObj = new JsonObject();
                        String targetForm = fieldSymbol.getLookupFormName();
                        lookupObj.addProperty("form", targetForm);

                        FormSymbol targetSymbol = targetForm != null
                                ? appTable.getForm(targetForm) : null;
                        if (targetSymbol != null && targetSymbol.getSourceUri() != null) {
                            lookupObj.addProperty("formUri", targetSymbol.getSourceUri().toString());
                        }
                        String fmt = fieldSymbol.getLookupFieldName();
                        if (fmt != null && !fmt.isEmpty()) {
                            lookupObj.addProperty("field", fmt);
                        }
                        fieldObj.add("lookup", lookupObj);
                    }
                    fieldsArray.add(fieldObj);
                }
                formObj.add("fields", fieldsArray);

                File formDirForButtons = deriveFormDir(formSymbol.getSourceUri());
                Map<String, JsonArray> reportButtons = new java.util.HashMap<>();
                if (formDirForButtons != null) {

                    File[] reportDirs = new File(formDirForButtons, CreatorApplicationDirectorySchema.REPORTS_DIR)
                            .listFiles(File::isDirectory);
                    if (reportDirs != null) {
                        for (File reportDir : reportDirs) {
                            bucketReportWorkflowFiles(
                                    new File(reportDir, CreatorApplicationDirectorySchema.REPORT_BUTTON_WORKFLOWS_DIR),
                                    appTable, reportButtons);
                        }
                    }
                }

                JsonArray reportsArray = new JsonArray();
                List<String> viewNames = new ArrayList<>(formSymbol.getViewNames());
                Collections.sort(viewNames);
                for (String viewName : viewNames) {
                    JsonObject reportObj = new JsonObject();
                    reportObj.addProperty("name", viewName);
                    URI viewUri = formSymbol.getViewUri(viewName);
                    if (viewUri != null) {
                        reportObj.addProperty("uri", viewUri.toString());
                    }

                    JsonArray buttons = reportButtons.remove(viewName.toLowerCase());
                    if (buttons != null && buttons.size() > 0) {
                        reportObj.add("workflows", buttons);
                    }
                    reportsArray.add(reportObj);
                }

                formObj.add("reports", reportsArray);

                final List<String> STANDARD_EVENTS = java.util.Arrays.asList(
                        "on add", "on edit", "on add or edit", "on validate", "on delete");
                JsonObject eventsObj = new JsonObject();
                for (String key : STANDARD_EVENTS) {
                    eventsObj.add(key, new JsonArray());
                }
                JsonArray scheduledArray = new JsonArray();
                for (WorkflowEntry we : formSymbol.getWorkflowEntries()) {
                    String recordEvent = we.getRecordEvent();
                    JsonObject wfObj = new JsonObject();
                    wfObj.addProperty("name", we.getWorkflowLinkName());
                    wfObj.addProperty("displayName", we.getWorkflowDisplayName());
                    wfObj.addProperty("stage", workflowTypeToStage(we.getEventType()));
                    String wfUri = we.getSourceUri() != null ? we.getSourceUri().toString() : null;
                    if (wfUri != null) {
                        wfObj.addProperty("uri", wfUri);
                    }
                    if (recordEvent != null && !recordEvent.isEmpty()) {
                        if (!eventsObj.has(recordEvent)) {
                            eventsObj.add(recordEvent, new JsonArray());
                        }
                        eventsObj.getAsJsonArray(recordEvent).add(wfObj);
                    } else {
                        scheduledArray.add(wfObj);
                    }
                }
                List<String> emptyKeys = new ArrayList<>();
                for (java.util.Map.Entry<String, com.google.gson.JsonElement> e : eventsObj.entrySet()) {
                    if (e.getValue().isJsonArray() && e.getValue().getAsJsonArray().size() == 0) {
                        emptyKeys.add(e.getKey());
                    }
                }
                for (String k : emptyKeys) { eventsObj.remove(k); }
                if (eventsObj.size() > 0)        { formObj.add("events", eventsObj); }
                if (scheduledArray.size() > 0)   { formObj.add("scheduled", scheduledArray); }

                if (formDirForButtons != null) {
                    JsonArray formWorkflowsArray = new JsonArray();
                    collectFormWorkflowFiles(new File(formDirForButtons, CreatorApplicationDirectorySchema.WORKFLOWS_DIR),
                            "event", appTable, formWorkflowsArray);
                    if (formWorkflowsArray.size() > 0) {
                        formObj.add("formWorkflows", formWorkflowsArray);
                    }
                }

                formsArray.add(formObj);
            }
            appObj.add("forms", formsArray);

            JsonArray pagesArray = new JsonArray();
            List<String> pageNames = new ArrayList<>(appTable.getPageNames());
            Collections.sort(pageNames);
            for (String pageName : pageNames) {
                JsonObject pageObj = new JsonObject();
                pageObj.addProperty("name", pageName);
                URI pageUri = appTable.getPageUri(pageName);
                if (pageUri != null) {
                    pageObj.addProperty("uri", pageUri.toString());
                    attachReferences(pageObj, appTable.getReferencesFromFile(pageUri));
                }
                if (pageUri != null) {
                    File pageDir = derivePageDir(pageUri);
                    if (pageDir != null) {
                        emitPageChildren(pageDir, appTable, pageObj);
                    }
                }
                pagesArray.add(pageObj);
            }
            appObj.add("pages", pagesArray);

            JsonObject permissionsObj = new JsonObject();

            JsonObject rolesObj = new JsonObject();
            List<String> roleNames = new ArrayList<>(appTable.getRoleNames());
            Collections.sort(roleNames);
            if (!roleNames.isEmpty()) {
                JsonArray namesArr = new JsonArray();
                for (String r : roleNames) { namesArr.add(r); }
                rolesObj.add("names", namesArr);
            }
            File appRootForPerms = deriveAppRootDir(appTable);
            if (appRootForPerms != null) {
                File rolesFile = new File(new File(appRootForPerms, CreatorApplicationDirectorySchema.PERMISSIONS_DIR),
                        CreatorApplicationDirectorySchema.ROLES_DS_FILENAME);
                if (rolesFile.isFile()) {
                    URI rolesUri = rolesFile.toURI();
                    rolesObj.addProperty("uri", rolesUri.toString());
                    attachReferences(rolesObj, appTable.getReferencesFromFile(rolesUri));
                }
            }
            if (rolesObj.size() > 0) {
                permissionsObj.add("roles", rolesObj);
            }

            JsonArray profilesArr = new JsonArray();
            List<ProfileSymbol> profiles = new ArrayList<>(appTable.getProfiles().values());
            profiles.sort(Comparator.comparing(p -> p.getProfileLinkName().toLowerCase()));
            for (ProfileSymbol p : profiles) {
                JsonObject pObj = new JsonObject();
                pObj.addProperty("name", p.getProfileLinkName());
                String dispName = p.getProfileDisplayName();
                if (dispName != null && !dispName.isEmpty()) {
                    pObj.addProperty("displayName", dispName);
                }
                String pType = p.getProfileType();
                if (pType != null && !pType.isEmpty()) {
                    pObj.addProperty("type", pType);
                }
                URI pUri = p.getSourceUri();
                if (pUri != null) {
                    pObj.addProperty("uri", pUri.toString());
                    attachReferences(pObj, appTable.getReferencesFromFile(pUri));
                }
                profilesArr.add(pObj);
            }
            if (profilesArr.size() > 0) {
                permissionsObj.add("profiles", profilesArr);
            }

            if (permissionsObj.size() > 0) {
                appObj.add("permissions", permissionsObj);
            }

            JsonObject appWorkflowsObj = new JsonObject();
            JsonArray functionsArray = new JsonArray();
            Map<String, UserFunctionSymbol> userFunctions = appTable.getUserFunctions();
            List<String> fnNames = new ArrayList<>(userFunctions.keySet());
            Collections.sort(fnNames);
            for (String fnKey : fnNames) {
                UserFunctionSymbol fn = userFunctions.get(fnKey);
                if (fn == null) { continue; }
                JsonObject fnObj = new JsonObject();
                fnObj.addProperty("name", fn.getLinkName());
                if (fn.getReturnType() != null) {
                    fnObj.addProperty("returnType", fn.getReturnType().toString());
                }
                if (fn.getSourceUri() != null) {
                    fnObj.addProperty("uri", fn.getSourceUri().toString());
                    attachReferences(fnObj, appTable.getReferencesFromFile(fn.getSourceUri()));
                }
                if (fn.getParams() != null && !fn.getParams().isEmpty()) {
                    JsonArray params = new JsonArray();
                    for (UserFunctionSymbol.FunctionParam p : fn.getParams()) {
                        JsonObject pObj = new JsonObject();
                        pObj.addProperty("name", p.getName());
                        if (p.getType() != null) {
                            pObj.addProperty("type", p.getType().toString());
                        }
                        params.add(pObj);
                    }
                    fnObj.add("params", params);
                }
                functionsArray.add(fnObj);
            }
            if (functionsArray.size() > 0) {
                appWorkflowsObj.add("functions", functionsArray);
            }

            File appDir = deriveAppRootDir(appTable);
            if (appDir != null) {
                JsonArray customSchedulesArray = new JsonArray();
                File customSchedulesDir = new File(appDir, CreatorApplicationDirectorySchema.COMMON_SCHEDULES_DIR);
                File[] csEntries = customSchedulesDir.isDirectory()
                        ? customSchedulesDir.listFiles() : null;
                if (csEntries != null) {
                    java.util.Arrays.sort(csEntries,
                            Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
                    for (File entry : csEntries) {
                        if (entry.isFile() && entry.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
                            customSchedulesArray.add(workflowFileEntry(entry, null, appTable));
                        }
                    }
                }
                if (customSchedulesArray.size() > 0) {
                    appWorkflowsObj.add("customSchedules", customSchedulesArray);
                }
            }
            if (appWorkflowsObj.size() > 0) {
                appObj.add("appWorkflows", appWorkflowsObj);
            }

            appsArray.add(appObj);
        }

        JsonObject content = new JsonObject();
        content.add("apps", appsArray);
        return buildToolResult(content);
    }

    private static File deriveFormDir(URI formUri) {
        if (formUri == null) { return null; }
        try {
            File formFile = new File(formUri);
            File formsDir = formFile.getParentFile();
            if (formsDir == null || !CreatorApplicationDirectorySchema.FORM_SUBDIR.equalsIgnoreCase(formsDir.getName())) {
                return null;
            }
            File componentDir = formsDir.getParentFile();
            return (componentDir != null && componentDir.isDirectory()) ? componentDir : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static final Map<String, String> WORKFLOW_CATEGORIES = Map.of(
            CreatorApplicationDirectorySchema.leafName(CreatorApplicationDirectorySchema.WORKFLOWS_FORM_DIR), "event",
            CreatorApplicationDirectorySchema.leafName(CreatorApplicationDirectorySchema.WORKFLOWS_FIELD_DIR), "field",
            CreatorApplicationDirectorySchema.leafName(CreatorApplicationDirectorySchema.WORKFLOWS_APPROVAL_DIR), "approval",
            CreatorApplicationDirectorySchema.leafName(CreatorApplicationDirectorySchema.WORKFLOWS_FORM_SCHEDULES_DIR), "schedule",
            CreatorApplicationDirectorySchema.leafName(CreatorApplicationDirectorySchema.WORKFLOWS_BLUEPRINT_DIR), "blueprint",
            CreatorApplicationDirectorySchema.leafName(CreatorApplicationDirectorySchema.WORKFLOWS_BATCH_DIR), "batch",
            CreatorApplicationDirectorySchema.leafName(CreatorApplicationDirectorySchema.WORKFLOWS_PAYMENT_DIR), "payment");

    private static void collectFormWorkflowFiles(File formWorkflowsDir,
                                                  String topLevelCategory,
                                                  AppSymbolTable appTable,
                                                  JsonArray out) {
        if (formWorkflowsDir == null || !formWorkflowsDir.isDirectory()) { return; }
        File[] entries = formWorkflowsDir.listFiles();
        if (entries == null) { return; }
        java.util.Arrays.sort(entries, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
        for (File entry : entries) {
            if (entry.isFile() && entry.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
                out.add(workflowFileEntry(entry, topLevelCategory, appTable));
            } else if (entry.isDirectory()) {
                String sub = entry.getName();
                String category;
                category = WORKFLOW_CATEGORIES.getOrDefault(sub.toLowerCase(java.util.Locale.ROOT),
                        sub.toLowerCase(java.util.Locale.ROOT));
                File[] nested = entry.listFiles();
                if (nested == null) { continue; }
                java.util.Arrays.sort(nested, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
                for (File nestedFile : nested) {
                    if (nestedFile.isFile() && nestedFile.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
                        out.add(workflowFileEntry(nestedFile, category, appTable));
                    }
                }
            }
        }
    }

    private static void bucketReportWorkflowFiles(File reportWorkflowsDir,
                                                   AppSymbolTable appTable,
                                                   Map<String, JsonArray> byReport) {
        if (reportWorkflowsDir == null || !reportWorkflowsDir.isDirectory()) { return; }
        File[] entries = reportWorkflowsDir.listFiles();
        if (entries == null) { return; }
        java.util.Arrays.sort(entries, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
        for (File entry : entries) {
            if (!entry.isFile() || !entry.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) { continue; }
            String view = extractViewBinding(entry);
            if (view == null || view.isEmpty()) { continue; }
            JsonObject obj = workflowFileEntry(entry, null, appTable);
            obj.addProperty("view", view);
            byReport.computeIfAbsent(view.toLowerCase(), k -> new JsonArray()).add(obj);
        }
    }

   private static final Pattern VIEW_BINDING =
            Pattern.compile("(?im)^\\s*view\\s*=\\s*\"?([A-Za-z0-9_]+)\"?\\s*;?\\s*$");

    private static String extractViewBinding(File file) {
        if (file == null || !file.isFile() || file.length() > 50_000_000L) { return null; }
        try {
            byte[] head = new byte[(int) Math.min(file.length(), 4096L)];
            try (java.io.FileInputStream in = new java.io.FileInputStream(file)) {
                int read = in.read(head);
                if (read <= 0) { return null; }
                String text = new String(head, 0, read, StandardCharsets.UTF_8);
                Matcher m = VIEW_BINDING.matcher(text);
                return m.find() ? m.group(1) : null;
            }
        } catch (Exception e) {
            return null;
        }
    }

    private static JsonObject workflowFileEntry(File file, String category, AppSymbolTable appTable) {
        JsonObject obj = new JsonObject();
        String name = file.getName();
        if (name.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) { name = name.substring(0, name.length() - 3); }
        obj.addProperty("name", name);
        URI uri = file.toURI();
        obj.addProperty("uri", uri.toString());
        if (category != null && !category.isEmpty()) {
            obj.addProperty("category", category);
        }
        if (appTable != null) {
            attachReferences(obj, appTable.getReferencesFromFile(uri));
        }
        return obj;
    }

    private static File deriveAppRootDir(AppSymbolTable appTable) {
        URI probe = null;
        for (FormSymbol fs : appTable.getForms().values()) {
            if (fs.getSourceUri() != null) { probe = fs.getSourceUri(); break; }
        }
        if (probe == null) {
            for (UserFunctionSymbol fn : appTable.getUserFunctions().values()) {
                if (fn.getSourceUri() != null) { probe = fn.getSourceUri(); break; }
            }
        }
        if (probe == null) {
            for (String pageName : appTable.getPageNames()) {
                URI pu = appTable.getPageUri(pageName);
                if (pu != null) { probe = pu; break; }
            }
        }
        if (probe == null) { return null; }
        try {
            File f = new File(probe).getParentFile();
            while (f != null) {
                String name = f.getName();
                if (CreatorApplicationDirectorySchema.isAppTopLevelDir(name)) {
                    return f.getParentFile();
                }
                f = f.getParentFile();
            }
        } catch (Exception e) {  }
        return null;
    }

    private static File derivePageDir(URI pageUri) {
        if (pageUri == null) { return null; }
        try {
            File pageFile = new File(pageUri);

            File contentDir = new File(pageFile.getParentFile(), CreatorApplicationDirectorySchema.PAGE_CONTENT_DIR);
            if (WorkspaceFileScanner.pageNameOfMainFile(pageUri) != null && contentDir.isDirectory()) {
                return contentDir;
            }
            String name = pageFile.getName();
            if (!name.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) { return null; }
            String base = name.substring(0, name.length() - 3);
            File parent = pageFile.getParentFile();
            if (parent == null) { return null; }
            File dir = new File(parent, base);
            return dir.isDirectory() ? dir : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static final Map<String, String> ZML_ROOT_TO_CATEGORY = buildZmlCategoryMap();
    private static Map<String, String> buildZmlCategoryMap() {
        Map<String, String> m = new java.util.HashMap<>();
        m.put("panel",  "panel");
        m.put("board",  "board");
        m.put("chart",  "chart");
        m.put("gauge",  "gauge");
        m.put("report", "report");
        m.put("form",   "form");
        m.put("search", "search");
        return m;
    }

    private static final Pattern ZML_ROOT_TAG =
            Pattern.compile("<\\s*([A-Za-z][A-Za-z0-9_]*)\\b");

    private static void emitPageChildren(File pageDir, AppSymbolTable appTable, JsonObject pageObj) {
        File[] entries = pageDir.listFiles();
        if (entries == null) { return; }
        java.util.Arrays.sort(entries, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
        JsonArray components = new JsonArray();
        JsonArray snippets   = new JsonArray();
        JsonArray widgets    = new JsonArray();
        for (File entry : entries) {
            String name = entry.getName();
            if (entry.isFile()) {
                if (name.endsWith(CreatorApplicationDirectorySchema.DSZML_EXTENSION)
                        || (name.endsWith(CreatorApplicationDirectorySchema.ZML_EXTENSION) && isZmlSnippetFile(entry))) {

                    JsonObject obj = pageChildEntry(entry, appTable);
                    obj.addProperty("type", "zml");
                    snippets.add(obj);
                } else if (name.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)
                        || name.endsWith(CreatorApplicationDirectorySchema.ZML_EXTENSION)) {
                    JsonObject obj = pageChildEntry(entry, appTable);
                    obj.addProperty("type", detectZmlRootCategory(entry));
                    components.add(obj);
                } else if (name.endsWith(CreatorApplicationDirectorySchema.DSHTML_EXTENSION)) {
                    JsonObject obj = pageChildEntry(entry, appTable);
                    obj.addProperty("type", "dshtml");
                    snippets.add(obj);
                }
            } else if (entry.isDirectory()
                    && new File(entry, "plugin-manifest.json").isFile()) {
                JsonObject obj = new JsonObject();
                obj.addProperty("name", name);
                obj.addProperty("uri",  entry.toURI().toString());
                obj.addProperty("type", "widget");
                File html = new File(new File(entry, "app"), "widget.html");
                if (html.isFile()) {
                    obj.addProperty("entry", html.toURI().toString());
                }
                widgets.add(obj);
            }
        }
        if (components.size() > 0) { pageObj.add("components", components); }
        if (snippets.size() > 0)   { pageObj.add("snippets",   snippets); }
        if (widgets.size() > 0)    { pageObj.add("widgets",    widgets); }
    }

    private static JsonObject pageChildEntry(File file, AppSymbolTable appTable) {
        JsonObject obj = new JsonObject();
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        obj.addProperty("name", dot > 0 ? name.substring(0, dot) : name);
        URI uri = file.toURI();
        obj.addProperty("uri", uri.toString());
        if (appTable != null) {
            attachReferences(obj, appTable.getReferencesFromFile(uri));
        }
        return obj;
    }

    private static boolean isZmlSnippetFile(File file) {
        try (java.io.FileInputStream in = new java.io.FileInputStream(file)) {
            String head = new String(in.readNBytes(2048), StandardCharsets.UTF_8);
            return CreatorApplicationDirectorySchema.isSnippetEnvelope(head) || head.stripLeading().startsWith("<%");
        } catch (java.io.IOException e) {
            return false;
        }
    }

    private static String detectZmlRootCategory(File file) {
        if (file == null || !file.isFile() || file.length() > 50_000_000L) { return "ds"; }
        try {
            byte[] head = new byte[(int) Math.min(file.length(), 2048L)];
            try (java.io.FileInputStream in = new java.io.FileInputStream(file)) {
                int read = in.read(head);
                if (read <= 0) { return "ds"; }
                String text = new String(head, 0, read, StandardCharsets.UTF_8);
                Matcher m = ZML_ROOT_TAG.matcher(text);
                while (m.find()) {
                    String tag = m.group(1).toLowerCase();
                    String category = ZML_ROOT_TO_CATEGORY.get(tag);
                    if (category != null) { return category; }
                }
                return "ds";
            }
        } catch (Exception e) {
            return "ds";
        }
    }

    private static void attachReferences(JsonObject obj, Map<String, Set<String>> refs) {
        if (refs == null || refs.isEmpty()) { return; }
        JsonObject referencesObj = new JsonObject();
        List<String> kinds = new ArrayList<>(refs.keySet());
        Collections.sort(kinds);
        for (String kind : kinds) {
            List<String> names = new ArrayList<>(refs.get(kind));
            Collections.sort(names);
            JsonArray arr = new JsonArray();
            for (String n : names) { arr.add(n); }
            referencesObj.add(kind, arr);
        }
        obj.add("references", referencesObj);
    }

    private static String workflowTypeToStage(WorkflowType type) {
        if (type == null) {
            return "";
        }
        switch (type) {
            case ON_SUCCESS:  return "on success";
            case ON_VALIDATE: return "on validate";
            case ON_SUBMIT:   return "on validate";
            case ON_LOAD:     return "on load";
            case ON_ADD:      return "on add";
            case ON_EDIT:     return "on edit";
            case ON_DELETE:   return "on delete";
            case ON_CLICK:    return "on click";
            case ON_UPDATE:   return "on update";
            case ON_COMMIT:   return "on success";
            default:          return type.name().toLowerCase().replace('_', ' ');
        }
    }

    private JsonObject buildToolDefinition(String name, String description, JsonObject inputSchema) {
        JsonObject tool = new JsonObject();
        tool.addProperty("name", name);
        tool.addProperty("description", description);
        tool.add("inputSchema", inputSchema);
        return tool;
    }

    private JsonObject buildSchema(String[] properties, String[] types, String[] descriptions, String[] required) {
        JsonObject schema = new JsonObject();
        schema.addProperty("type", "object");

        JsonObject props = new JsonObject();
        for (int i = 0; i < properties.length; i++) {
            JsonObject prop = new JsonObject();
            prop.addProperty("type", types[i]);
            prop.addProperty("description", descriptions[i]);
            props.add(properties[i], prop);
        }
        schema.add("properties", props);

        JsonArray requiredArray = new JsonArray();
        for (String r : required) {
            requiredArray.add(r);
        }
        schema.add("required", requiredArray);

        return schema;
    }

    private static String stripQueryParams(String uri) {
        int idx = uri.indexOf('?');
        return idx > 0 ? uri.substring(0, idx) : uri;
    }

    private String extractAppNameFromUri(String uriStr) {
        try {
            String cleanUri = stripQueryParams(uriStr);
            URI uri = com.zoho.deluge.langserver.document.DocumentStore.parseDocumentUri(cleanUri);
            String path = uri.getPath();
            if (path == null) {
                return null;
            }

            String[] segments = path.split("/");

            for (int i = 1; i < segments.length; i++) {
                if (CreatorApplicationDirectorySchema.COMPONENTS_DIR.equalsIgnoreCase(segments[i]) && i > 0) {
                    return segments[i - 1];
                }
            }

            Map<String, Set<String>> workspaceApps = fileContentsTracker.getWorkspaceApps();
            for (String appName : workspaceApps.keySet()) {

                String appPattern = "/" + appName + "/";
                if (path.toLowerCase().contains(appPattern.toLowerCase())) {
                    return appName;
                }
            }

            return null;
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to extract app name from URI: {0}", uriStr);
            return null;
        }
    }

    private static boolean isInsideRoot(java.nio.file.Path dir, java.nio.file.Path rootRealPath)
            throws java.io.IOException {
        java.nio.file.Path real = dir.toRealPath();
        return real.startsWith(rootRealPath) && !real.equals(rootRealPath);
    }

    private java.nio.file.Path getAppDirectoryFromUri(String uriStr) {
        try {
            String cleanUri = stripQueryParams(uriStr);
            URI uri = com.zoho.deluge.langserver.document.DocumentStore.parseDocumentUri(cleanUri);
            java.nio.file.Path filePath = java.nio.file.Paths.get(uri);

            // Only directories inside the initialized workspace may be scanned.
            String root = fileContentsTracker.getWorkspaceFileScanner().getWorkspaceRootPath();
            if (root == null || root.isEmpty()) {
                return null;
            }
            java.nio.file.Path rootPath = java.nio.file.Paths.get(root).toAbsolutePath().normalize();
            java.nio.file.Path rootRealPath = rootPath.toRealPath();
            java.nio.file.Path file = filePath.toAbsolutePath().normalize();
            if (!file.startsWith(rootPath) || file.equals(rootPath)) {
                return null;
            }

            java.nio.file.Path current = file;
            while (current != null && current.startsWith(rootPath) && !current.equals(rootPath)) {
                java.nio.file.Path componentsDir = current.resolve(CreatorApplicationDirectorySchema.COMPONENTS_DIR);
                if (java.nio.file.Files.isDirectory(componentsDir)
                        && CreatorApplicationDirectorySchema.COMPONENTS_DIR.equals(
                                componentsDir.toRealPath().getFileName().toString())) {
                    return isInsideRoot(current, rootRealPath) ? current : null;
                }
                current = current.getParent();
            }

            if (file.getNameCount() > rootPath.getNameCount() + 1) {
                java.nio.file.Path appDir = rootPath.resolve(file.getName(rootPath.getNameCount()));
                if (java.nio.file.Files.isDirectory(appDir) && isInsideRoot(appDir, rootRealPath)) {
                    return appDir;
                }
            }
            return null;
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to extract app directory from URI: {0}", uriStr);
            return null;
        }
    }
}
