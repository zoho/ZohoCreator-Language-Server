package com.zoho.deluge.langserver;

import com.zoho.deluge.langserver.util.ContentSource;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable;

import java.net.URI;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

class ExternalFileEventHandler {

    private static final Logger LOGGER = Logger.getLogger(ExternalFileEventHandler.class.getName());

    private final WorkspaceSymbolTable          symbolTable;
    private final WorkspaceFileScanner          fileScanner;
    private final AppFileValidator              appFileValidator;
    private final CrossFileRevalidationTracker  revalidationTracker;
    private final AppDiagnosticsScanner         appDiagnosticsScanner;
    private final ValidationResultSink          sink;
    private final DependencyResolver            dependencyResolver;
    private final ValidationQueue               validationQueue;
    private final DelugeLanguageServer          langServer;

    ExternalFileEventHandler(WorkspaceSymbolTable symbolTable,
                              WorkspaceFileScanner fileScanner,
                              AppFileValidator appFileValidator,
                              CrossFileRevalidationTracker revalidationTracker,
                              AppDiagnosticsScanner appDiagnosticsScanner,
                              ValidationResultSink sink,
                              DependencyResolver dependencyResolver,
                              ValidationQueue validationQueue,
                              DelugeLanguageServer langServer) {
        this.symbolTable           = symbolTable;
        this.fileScanner           = fileScanner;
        this.appFileValidator      = appFileValidator;
        this.revalidationTracker   = revalidationTracker;
        this.appDiagnosticsScanner = appDiagnosticsScanner;
        this.sink                  = sink;
        this.dependencyResolver    = dependencyResolver;
        this.validationQueue       = validationQueue;
        this.langServer            = langServer;
    }

    private static final String ROLES_FILE_SUFFIX = "/" + CreatorApplicationDirectorySchema.PERMISSIONS_DIR
            + "/" + CreatorApplicationDirectorySchema.ROLES_DS_FILENAME;

    void handleExternalFileCreated(URI fileUri) {
        LOGGER.log(Level.INFO, "External file created: {0}", fileUri);
        try {
            fileScanner.registerExternalFile(fileUri);

            String path = fileUri.getPath();

            String pageName = WorkspaceFileScanner.pageNameOfMainFile(fileUri);
            if (pageName != null) {
                dispatch(new ChangeEvent.PageCreated(fileUri, pageName));
            }

            if (!langServer.getEditor().fileExists(fileUri)) {
                return;
            }

            if (path != null && path.endsWith(CreatorApplicationDirectorySchema.DSCRIPT_EXTENSION)
                    && path.toLowerCase(java.util.Locale.ROOT).contains(
                            CreatorApplicationDirectorySchema.segment(CreatorApplicationDirectorySchema.PAGES_DIR))) {

                var pageApp = symbolTable.isLoaded() ? symbolTable.getAppForDocument(fileUri) : null;
                Map<String, String> paramsBefore = pageApp != null
                        ? pageApp.symbolSignature(SymbolReferenceIndex.Kind.PAGE_PARAMETERS) : Map.of();
                appFileValidator.preParseDscriptPageFile(fileUri, ContentSource.EDITOR_THEN_DISK);
                if (pageApp != null) {
                    Set<String> changed = com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable
                            .changedKeys(paramsBefore, pageApp.symbolSignature(SymbolReferenceIndex.Kind.PAGE_PARAMETERS));
                    if (!changed.isEmpty()) {
                        dispatch(new ChangeEvent.SymbolsChanged(fileUri, SymbolReferenceIndex.Kind.PAGE_PARAMETERS, changed));
                    }
                }
            }

            if (isReportWorkflowFile(path)) {
                var appTable = symbolTable.isLoaded() ? symbolTable.getAppForDocument(fileUri) : null;
                if (appTable != null) {
                    String wf = fileStem(path);
                    appTable.addReportWorkflowName(wf);
                    dispatch(new ChangeEvent.SymbolsChanged(fileUri, SymbolReferenceIndex.Kind.REPORT_WORKFLOW,
                            Set.of(wf.toLowerCase())));
                }
            }
            dispatchDscriptPageChange(fileUri);

            if (isFunctionFile(path)) {

                appFileValidator.preParseFunctionFile(fileUri, ContentSource.EDITOR_THEN_DISK);
                var appTable = symbolTable.isLoaded() ? symbolTable.getAppForDocument(fileUri) : null;
                var fn = appTable != null ? appTable.getUserFunctionByUri(fileUri) : null;
                if (fn != null) {
                    dispatch(new ChangeEvent.FunctionChanged(fileUri, fn.getLinkName()));
                }
            }

            if (path != null && path.contains("/" + CreatorApplicationDirectorySchema.FORM_SUBDIR + "/")) {
                appFileValidator.preParseFormFile(fileUri, ContentSource.EDITOR_THEN_DISK);
                String formName = symbolTable.getFormName(fileUri);
                if (formName != null) {
                    dispatch(new ChangeEvent.FormCreated(fileUri, formName));
                }
            }

            String createdView = WorkspaceFileScanner.viewNameOfMainFile(fileUri);
            if (createdView != null) {
                appFileValidator.registerReportUsedLocation(fileUri);
                String viewName = createdView;
                {
                    dispatch(new ChangeEvent.ViewCreated(fileUri, viewName));
                }
            }

            if (path != null) {
                String lp = path.toLowerCase(java.util.Locale.ROOT);

                if ((lp.contains("/" + CreatorApplicationDirectorySchema.PERMISSIONS_DIR + "/") && lp.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION))
                        || lp.endsWith(ROLES_FILE_SUFFIX)) {
                    handlePermissionFileCreated(fileUri, lp.endsWith(ROLES_FILE_SUFFIX));
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Exception handling external file create: {0}", fileUri);
        }
    }

    private void handlePermissionFileCreated(URI fileUri, boolean isRolesFile) {
        try {
            var appTable = symbolTable.isLoaded() ? symbolTable.getAppForDocument(fileUri) : null;

            Set<String> oldRoles = (isRolesFile && appTable != null)
                    ? new HashSet<>(appTable.getRoleNames())
                    : Collections.emptySet();

            if (appDiagnosticsScanner.validateAndPublish(fileUri) == null) {
                return;
            }
            if (appTable == null) {
                return;
            }
            if (isRolesFile) {
                Set<String> newRoles = new HashSet<>(appTable.getRoleNames());
                Set<String> affectedRoles = new HashSet<>();
                for (String r : newRoles) { if (!oldRoles.contains(r)) { affectedRoles.add(r); } }
                for (String r : oldRoles) { if (!newRoles.contains(r)) { affectedRoles.add(r); } }
                dispatch(new ChangeEvent.PermissionsChanged(fileUri, affectedRoles, null));
            } else {
                String name = appTable.getProfileNameForUri(fileUri);
                if (name != null) {
                    dispatch(new ChangeEvent.PermissionsChanged(fileUri, null, Collections.singleton(name)));
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to handle permission file create: {0}", fileUri);
        }
    }

    void handleExternalFileDeleted(URI fileUri) {
        LOGGER.log(Level.INFO, "External file deleted: {0}", fileUri);
        try {
            String path = fileUri.getPath();
            String lowerPath = path != null ? path.toLowerCase(java.util.Locale.ROOT) : "";

            List<ChangeEvent> events = new ArrayList<>();
            String deletedView = WorkspaceFileScanner.viewNameOfMainFile(fileUri);
            if (deletedView != null) {

                events.add(new ChangeEvent.ViewDeleted(fileUri, null, deletedView));
                var viewApp = symbolTable.isLoaded() ? symbolTable.getAppForDocument(fileUri) : null;
                if (viewApp != null) {
                    for (Map.Entry<String, Set<String>> declared : viewApp.viewNamesByUri(fileUri).entrySet()) {
                        for (String name : declared.getValue()) {
                            if (!name.equalsIgnoreCase(deletedView)) {
                                events.add(new ChangeEvent.ViewDeleted(fileUri, declared.getKey(), name));
                            }
                        }
                    }
                }
            } else {

                String pageName = WorkspaceFileScanner.pageNameOfMainFile(fileUri);
                var pageApp = symbolTable.isLoaded() ? symbolTable.getAppForDocument(fileUri) : null;
                String declaredPage = pageApp != null ? pageApp.getPageNameForUri(fileUri) : null;
                if (pageName != null) {
                    events.add(new ChangeEvent.PageDeleted(fileUri, pageName));
                }
                if (declaredPage != null && !declaredPage.equalsIgnoreCase(pageName)) {
                    events.add(new ChangeEvent.PageDeleted(fileUri, declaredPage));
                }
            }

            boolean isRolesFile = lowerPath.endsWith(ROLES_FILE_SUFFIX);
            var deleteApp = symbolTable.isLoaded() ? symbolTable.getAppForDocument(fileUri) : null;

            Map<SymbolReferenceIndex.Kind, Map<String, String>> beforeDelete = new java.util.EnumMap<>(SymbolReferenceIndex.Kind.class);
            if (deleteApp != null) {
                for (SymbolReferenceIndex.Kind k : SymbolReferenceIndex.Kind.values()) {
                    beforeDelete.put(k, deleteApp.symbolSignature(k));
                }
                if (WorkspaceFileScanner.viewNameOfMainFile(fileUri) != null) {
                    deleteApp.setReferencedWorkflowsForReport(fileUri, Collections.emptySet());
                }
                if (lowerPath.endsWith("/" + CreatorApplicationDirectorySchema.UI_MENU_FILENAME)) {
                    deleteApp.removeDeviceUnusedForms(WorkspaceSymbolTable.deviceDirKey(fileUri));
                }

                WorkspaceFileScanner.refreshDeviceUiForFile(fileUri, deleteApp);
                deleteApp.removeWorkflowsByUri(fileUri);
            }
            if (symbolTable.isLoaded()) {
                var appTable = symbolTable.getAppForDocument(fileUri);
                if (appTable != null) {
                    var formSymbol = appTable.getFormByUri(fileUri);
                    if (formSymbol != null) {
                        String formName = formSymbol.getLinkName();

                        Set<URI> referrers = new HashSet<>(appTable.getAllUsedLocations(formName));
                        events.add(new ChangeEvent.FormDeleted(fileUri, formName, referrers));
                    }
                    Set<String> blueprints = appTable.removeBlueprintsByUri(fileUri);
                    if (!blueprints.isEmpty()) {
                        events.add(new ChangeEvent.SymbolsChanged(fileUri, SymbolReferenceIndex.Kind.BLUEPRINT, blueprints));
                    }
                    String datasource = appTable.removeDatasourceByUri(fileUri);
                    if (datasource != null) {
                        events.add(new ChangeEvent.SymbolsChanged(fileUri, SymbolReferenceIndex.Kind.DATASOURCE,
                                Set.of(datasource.toLowerCase())));
                    }
                    Set<String> customConnectors = appTable.removeCustomConnectorsByUri(fileUri);
                    if (!customConnectors.isEmpty()) {
                        events.add(new ChangeEvent.SymbolsChanged(fileUri, SymbolReferenceIndex.Kind.CUSTOM_CONNECTOR,
                                customConnectors));
                    }
                    Set<String> connections = appTable.removeConnectionsByUri(fileUri);
                    if (!connections.isEmpty()) {
                        events.add(new ChangeEvent.SymbolsChanged(fileUri, SymbolReferenceIndex.Kind.CONNECTION, connections));
                    }
                    String chat = appTable.removeChatByUri(fileUri);
                    if (chat != null) {
                        events.add(new ChangeEvent.SymbolsChanged(fileUri, SymbolReferenceIndex.Kind.CHAT, Set.of(chat)));
                    }
                    if (isReportWorkflowFile(path) && appTable.removeReportWorkflowName(fileStem(path))) {
                        events.add(new ChangeEvent.SymbolsChanged(fileUri, SymbolReferenceIndex.Kind.REPORT_WORKFLOW,
                                Set.of(fileStem(path).toLowerCase())));
                    }
                    if (lowerPath.endsWith("/" + CreatorApplicationDirectorySchema.LIBRARY_APP_VARIABLES_PATH.toLowerCase(java.util.Locale.ROOT))) {
                        var before = appTable.symbolSignature(SymbolReferenceIndex.Kind.APP_VARIABLE);
                        appTable.setAppVariables(null);
                        Set<String> gone = before.keySet();
                        if (!gone.isEmpty()) {
                            events.add(new ChangeEvent.SymbolsChanged(fileUri, SymbolReferenceIndex.Kind.APP_VARIABLE,
                                    new java.util.TreeSet<>(gone)));
                        }
                    }
                    if (isFunctionFile(path)) {
                        var fn = appTable.removeUserFunctionByUri(fileUri);
                        if (fn != null) {
                            events.add(new ChangeEvent.FunctionChanged(fileUri, fn.getLinkName()));
                        }
                    }
                    if (appTable.getProfileNameForUri(fileUri) != null) {
                        String profile = appTable.getProfileNameForUri(fileUri);
                        if (profile != null) {
                            events.add(new ChangeEvent.PermissionsChanged(fileUri, null, Collections.singleton(profile)));
                        }
                    } else if (isRolesFile) {
                        Set<String> roles = new HashSet<>(appTable.getRoleNames());
                        if (!roles.isEmpty()) {
                            events.add(new ChangeEvent.PermissionsChanged(fileUri, roles, null));
                        }
                    }

                    appTable.clearReferencesFrom(fileUri);
                }
            }

            fileScanner.removeExternalFile(fileUri);
            if (deleteApp != null) {
                for (var entry : beforeDelete.entrySet()) {
                    Set<String> changed = com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable
                            .changedKeys(entry.getValue(), deleteApp.symbolSignature(entry.getKey()));
                    if (!changed.isEmpty()) {
                        events.add(new ChangeEvent.SymbolsChanged(fileUri, entry.getKey(), changed));
                    }
                }
            }

            revalidationTracker.getCrossFileDirtyFiles().remove(fileUri);
            revalidationTracker.remove(fileUri);

            sink.publish(fileUri, Collections.emptyList(), false, DiagnosticChannel.ALL);
            sink.publish(fileUri, Collections.emptyList(), true, DiagnosticChannel.ALL);

            for (ChangeEvent event : events) {
                dispatch(event);
            }
            dispatchDscriptPageChange(fileUri);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Exception handling external file delete: {0}", fileUri);
        }
    }

    private final ThreadLocal<List<ChangeEvent>> collector = new ThreadLocal<>();

    private void dispatch(ChangeEvent event) {
        List<ChangeEvent> collected = collector.get();
        if (collected != null) {
            collected.add(event);
            return;
        }
        validationQueue.enqueue(dependencyResolver.resolve(event));
    }

    List<ChangeEvent> collecting(Runnable handler) {
        List<ChangeEvent> previous = collector.get();
        List<ChangeEvent> events = new ArrayList<>();
        collector.set(events);
        try {
            handler.run();
        } finally {
            collector.set(previous);
        }
        return events;
    }

    private void dispatchDscriptPageChange(URI fileUri) {
        String page = WorkspaceFileScanner.dscriptPageFolder(fileUri);
        if (page == null) {
            page = dscriptScriptPage(fileUri);
        }
        if (page != null) {
            dispatch(new ChangeEvent.SymbolsChanged(fileUri, SymbolReferenceIndex.Kind.DSCRIPT_PAGE, Set.of(page)));
        }
    }

    static String dscriptScriptPage(URI fileUri) {
        String path = fileUri.getPath();
        if (path == null) {
            return null;
        }
        String lower = path.toLowerCase(java.util.Locale.ROOT);
        String marker = "/" + CreatorApplicationDirectorySchema.PAGES_DIR + "/";
        int i = lower.lastIndexOf(marker);
        if (i < 0) {
            return null;
        }
        String[] rest = path.substring(i + marker.length()).split("/");
        return rest.length == 3 && rest[1].equalsIgnoreCase(CreatorApplicationDirectorySchema.DSCRIPT_SCRIPT_SUBDIR)
                && lower.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION) ? rest[0] : null;
    }

    private static boolean isReportWorkflowFile(String path) {
        return path != null && path.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)
                && path.toLowerCase(java.util.Locale.ROOT).contains("/" + CreatorApplicationDirectorySchema.REPORT_BUTTON_WORKFLOWS_DIR + "/");
    }

    private static String fileStem(String path) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        return name.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION) ? name.substring(0, name.length() - 3) : name;
    }

    private static boolean isFunctionFile(String path) {
        return path != null && path.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)
                && path.toLowerCase(java.util.Locale.ROOT).contains("/" + CreatorApplicationDirectorySchema.LIBRARY_FUNCTIONS_DIR + "/");
    }

    static String deriveFormNameFromViewPath(URI fileUri) {
        String path = fileUri.getPath();
        if (path == null) {
            return null;
        }
        String[] parts = path.replace('\\', '/').split("/");
        for (int i = 1; i < parts.length; i++) {
            if (CreatorApplicationDirectorySchema.REPORTS_DIR.equalsIgnoreCase(parts[i]) && i >= 2
                    && CreatorApplicationDirectorySchema.COMPONENTS_DIR.equalsIgnoreCase(parts[i - 2])) {
                return parts[i - 1];
            }
        }
        return null;
    }

    static String deriveComponentNameFromUri(URI fileUri, String markerPath) {
        String path = fileUri.getPath();
        if (path == null) {
            return null;
        }
        int idx = path.toLowerCase(java.util.Locale.ROOT)
                .lastIndexOf(markerPath.toLowerCase(java.util.Locale.ROOT));
        if (idx < 0) {
            return null;
        }
        String after = path.substring(idx + markerPath.length());
        int slash = after.indexOf('/');
        String name = slash >= 0 ? after.substring(0, slash) : after;
        if (name.toLowerCase(java.util.Locale.ROOT).endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
            name = name.substring(0, name.length() - 3);
        }
        return name.isEmpty() ? null : name;
    }
}
