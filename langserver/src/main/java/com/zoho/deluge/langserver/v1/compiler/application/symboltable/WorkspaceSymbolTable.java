package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import java.net.URI;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class WorkspaceSymbolTable {

    private final Map<String, AppSymbolTable> apps = new LinkNameMap<>();

    private final Map<URI, String> pendingPageRenames = new ConcurrentHashMap<>();

    public AppSymbolTable getOrCreateApp(String appName) {
        if (appName == null) {
            return null;
        }
        String key = appName.toLowerCase();
        return apps.computeIfAbsent(key, AppSymbolTable::new);
    }

    public AppSymbolTable getApp(String appName) {
        if (appName == null) {
            return null;
        }
        String key = appName.toLowerCase();
        AppSymbolTable table = apps.get(key);
        if (table == null) {

            table = apps.get(key.replace('_', '-'));
        }
        return table;
    }

    public Set<String> getAppNames() {
        return Collections.unmodifiableSet(apps.keySet());
    }

    public Map<String, AppSymbolTable> getApps() {
        return Collections.unmodifiableMap(apps);
    }

    public boolean isLoaded() {
        return !apps.isEmpty();
    }

    public void removeApp(String appName) {
        if (appName == null) {
            return;
        }
        String key = appName.toLowerCase();
        if (apps.remove(key) == null) {
            apps.remove(key.replace('_', '-'));
        }
    }

    public void clear() {
        apps.clear();
        pendingPageRenames.clear();
    }

    public FormSymbol resolveForm(String appName, String formName) {
        if (formName == null) {
            return null;
        }
        if (appName != null) {
            AppSymbolTable appTable = getApp(appName);
            return appTable != null ? appTable.getForm(formName) : null;
        }
        return null;
    }

    public boolean formExists(String appName, String formName) {
        return resolveForm(appName, formName) != null;
    }

    public String findAppForUri(URI uri) {

        return deriveAppNameFromPath(uri);
    }

    public FormSymbol getFormByUri(URI uri) {
        if (uri == null) {
            return null;
        }

        for (AppSymbolTable appTable : apps.values()) {
            FormSymbol form = appTable.getFormByUri(uri);
            if (form != null) {
                return form;
            }
        }
        return null;
    }

    public boolean appExists(String appName) {
        if (appName == null || apps.isEmpty()) {
            return false;
        }
        String lower = appName.toLowerCase();
        String normalized = lower.replace('_', '-');
        return apps.containsKey(lower) || apps.containsKey(normalized);
    }

    public Set<String> getFormNamesInApp(URI documentURI) {
        AppSymbolTable appTable = getAppForDocument(documentURI);
        return appTable != null ? appTable.getFormNames() : Collections.emptySet();
    }

    public Map<String, Set<String>> getAppFormNames() {
        Map<String, Set<String>> result = new HashMap<>();
        for (Map.Entry<String, AppSymbolTable> entry : apps.entrySet()) {
            result.put(entry.getKey(), entry.getValue().getFormNames());
        }
        return Collections.unmodifiableMap(result);
    }

    public Map<String, Map<String, URI>> getAppFormFiles() {
        Map<String, Map<String, URI>> result = new HashMap<>();
        for (Map.Entry<String, AppSymbolTable> entry : apps.entrySet()) {
            Map<String, URI> formFiles = new HashMap<>();
            for (Map.Entry<String, FormSymbol> formEntry : entry.getValue().getForms().entrySet()) {
                URI uri = formEntry.getValue().getSourceUri();
                if (uri != null) {
                    formFiles.put(formEntry.getKey(), uri);
                }
            }
            if (!formFiles.isEmpty()) {
                result.put(entry.getKey(), formFiles);
            }
        }
        return Collections.unmodifiableMap(result);
    }

    public Map<String, Map<String, URI>> getAppPageFiles() {
        Map<String, Map<String, URI>> result = new HashMap<>();
        for (Map.Entry<String, AppSymbolTable> entry : apps.entrySet()) {
            Map<String, URI> pageFiles = new HashMap<>(entry.getValue().getPageUris());
            if (!pageFiles.isEmpty()) {
                result.put(entry.getKey(), pageFiles);
            }
        }
        return Collections.unmodifiableMap(result);
    }

    public AppSymbolTable getAppForDocument(URI documentURI) {
        if (documentURI == null) {
            return null;
        }
        String appName = findAppForUri(documentURI);
        if (appName != null) {
            return getApp(appName);
        }
        return null;
    }

    public static String deriveAppNameFromPath(URI uri) {
        String path = uri.getPath();
        if (path == null) {
            return null;
        }
        String[] parts = path.replace('\\', '/').split("/");
        int appSubdirIndex = indexOfAppSubdir(parts);
        return appSubdirIndex > 0 ? parts[appSubdirIndex - 1].toLowerCase() : null;
    }

    public static String deriveAppRootPathFromPath(URI uri) {
        String path = uri.getPath();
        if (path == null) {
            return null;
        }
        String[] parts = path.replace('\\', '/').split("/");
        int appSubdirIndex = indexOfAppSubdir(parts);
        if (appSubdirIndex <= 0) {
            return null;
        }
        StringBuilder appRoot = new StringBuilder();
        for (int i = 1; i < appSubdirIndex; i++) {
            appRoot.append('/').append(parts[i]);
        }
        return appRoot.length() > 0 ? appRoot.toString() : null;
    }

    private static int indexOfAppSubdir(String[] parts) {
        for (int i = 1; i < parts.length; i++) {
            String seg = parts[i];
            if (CreatorApplicationDirectorySchema.isAppTopLevelDir(seg)) {
                return i;
            }
        }
        return -1;
    }

    public void recordFormReference(URI from, String formName) {
        AppSymbolTable appTable = getAppForDocument(from);
        if (appTable != null) { appTable.recordFormReference(from, formName); }
    }

    public void recordFieldReference(URI from, String formName, String fieldName) {
        AppSymbolTable appTable = getAppForDocument(from);
        if (appTable != null) { appTable.recordFieldReference(from, formName, fieldName); }
    }

    public void recordViewReference(URI from, String formName, String viewName) {
        AppSymbolTable appTable = getAppForDocument(from);
        if (appTable != null) { appTable.recordViewReference(from, formName, viewName); }
    }

    public void recordPageReference(URI from, String pageName) {
        AppSymbolTable appTable = getAppForDocument(from);
        if (appTable != null) { appTable.recordPageReference(from, pageName); }
    }

    public String getFormName(URI uri) {
        FormSymbol form = getFormByUri(uri);
        return form != null ? form.getLinkName() : null;
    }

    public URI getURIForFormName(String formName) {
        if (formName == null) {
            return null;
        }
        FormSymbol form = resolveForm(null, formName);
        return form != null ? form.getSourceUri() : null;
    }

    public URI getURIForFormNameInApp(String formName, URI documentURI) {
        if (formName == null || documentURI == null) {
            return null;
        }

        AppSymbolTable appTable = getAppForDocument(documentURI);
        if (appTable != null) {
            URI candidate = appTable.getFormUri(formName);
            return candidate;
        }

        FormSymbol form = resolveForm(null, formName);
        if (form == null) {
            return null;
        }
        URI candidate = form.getSourceUri();
        return areInDifferentParentDirs(documentURI, candidate) ? null : candidate;
    }

    public FormSymbol resolveFormSymbol(String formName, URI documentURI) {
        if (formName == null) {
            return null;
        }
        AppSymbolTable appTable = getAppForDocument(documentURI);
        if (appTable != null) {
            return appTable.getForm(formName);
        }
        return resolveForm(null, formName);
    }

    public Set<String> getFormFieldsInApp(String formName, URI documentURI) {
        if (formName == null || documentURI == null) {
            return null;
        }
        return getFormFieldNames(formName, documentURI);
    }

    public Set<String> getFormFieldNames(String formName, URI documentURI) {
        FormSymbol form = resolveFormSymbol(formName, documentURI);
        if (form == null) {
            return null;
        }

        Set<String> fieldNames = form.getFieldNames();
        if (fieldNames.isEmpty() && form.isFromWorkspaceScan()) {
            return null;
        }
        return fieldNames;
    }

    public Set<String> getViewNamesForForm(String formName, URI documentURI) {
        if (formName == null || formName.isEmpty()) {
            return null;
        }
        FormSymbol form = resolveFormSymbol(formName, documentURI);
        return form != null ? form.getViewNames() : null;
    }

    public ReportSymbol getReportSymbol(String viewName, URI documentURI) {
        if (viewName == null || viewName.isEmpty()) {
            return null;
        }
        AppSymbolTable appTable = getAppForDocument(documentURI);
        if (appTable == null) {
            return null;
        }
        for (FormSymbol form : appTable.getForms().values()) {
            ReportSymbol rs = form.getReportSymbol(viewName);
            if (rs != null) {
                return rs;
            }
        }
        return null;
    }

    public String getFormNameForView(String viewName, URI documentURI) {
        if (viewName == null || viewName.isEmpty()) {
            return null;
        }
        String lowerName = viewName.toLowerCase();
        AppSymbolTable appTable = getAppForDocument(documentURI);
        if (appTable == null) {
            return null;
        }
        for (FormSymbol form : appTable.getForms().values()) {
            if (form.hasView(lowerName)) {
                return form.getLinkName();
            }
        }
        return null;
    }

    public boolean viewExistsInApp(String viewName, URI documentURI) {
        if (viewName == null || viewName.isEmpty()) {
            return false;
        }
        String lowerName = viewName;
        AppSymbolTable appTable = getAppForDocument(documentURI);
        if (appTable == null) {
            return false;
        }
        for (FormSymbol form : appTable.getForms().values()) {
            if (form.hasView(lowerName)) {
                return true;
            }
        }
        return false;
    }

    public URI getURIForViewNameInApp(String viewName, URI documentURI) {
        if (viewName == null || viewName.isEmpty()) {
            return null;
        }
        String lowerName = viewName.toLowerCase();
        AppSymbolTable appTable = getAppForDocument(documentURI);
        if (appTable == null) {
            return null;
        }
        for (FormSymbol form : appTable.getForms().values()) {
            if (form.hasView(lowerName)) {

                URI registeredUri = form.getViewUri(lowerName);
                if (registeredUri != null && registeredUri.equals(documentURI)) {
                    continue;
                }

                if (registeredUri == null) {
                URI ownerFormUri = resolveOwnerFormUri(documentURI, appTable);
                URI formUri = form.getSourceUri();
                    if (formUri != null && formUri.equals(ownerFormUri)) {
                            continue;
                    }
                }
                return form.getSourceUri();
            }
        }
        return null;
    }

    public Set<String> getViewNamesInApp(URI documentURI) {
        AppSymbolTable appTable = getAppForDocument(documentURI);
        return appTable != null ? appTable.getAllViewNames() : Collections.emptySet();
    }

    public String getPageNameForUri(URI uri) {
        AppSymbolTable appTable = getAppForDocument(uri);
        return appTable != null ? appTable.getPageNameForUri(uri) : null;
    }

    public boolean pageExistsInApp(String pageName, URI documentURI) {
        if (pageName == null || documentURI == null) {
            return false;
        }
        AppSymbolTable appTable = getAppForDocument(documentURI);
        if (appTable != null) {
            return appTable.pageExists(pageName);
        }

        for (AppSymbolTable table : apps.values()) {
            if (table.pageExists(pageName)) {
                return true;
            }
        }
        return false;
    }

    public Set<String> getPageNamesInApp(URI documentURI) {
        AppSymbolTable appTable = getAppForDocument(documentURI);
        return appTable != null ? appTable.getPageNames() : Collections.emptySet();
    }

    public Set<String> getChatNamesInApp(URI documentURI) {
        AppSymbolTable appTable = getAppForDocument(documentURI);
        return appTable != null ? appTable.getChatNames() : Collections.emptySet();
    }

    public boolean chatExistsInApp(String chatName, URI documentURI) {
        if (chatName == null || documentURI == null) {
            return false;
        }
        AppSymbolTable appTable = getAppForDocument(documentURI);
        if (appTable != null) {
            return appTable.hasChatName(chatName);
        }
        for (AppSymbolTable table : apps.values()) {
            if (table.hasChatName(chatName)) {
                return true;
            }
        }
        return false;
    }

    public Set<String> getRoleNames(URI rolesUri) {
        if (rolesUri == null) {
            return null;
        }
        AppSymbolTable appTable = getAppForDocument(rolesUri);
        return appTable != null ? appTable.getRoleNames() : null;
    }

    public Set<String> getDeviceUnusedForms(URI fileInDeviceDir) {
        String deviceDir = getParentPath(fileInDeviceDir.getPath());
        if (deviceDir == null) {
            return null;
        }
        AppSymbolTable appTable = getAppForDocument(fileInDeviceDir);
        return appTable != null ? appTable.getDeviceUnusedForms(deviceDir) : null;
    }

    private static boolean areInDifferentParentDirs(URI uri1, URI uri2) {
        String path1 = uri1.getPath();
        String path2 = uri2.getPath();
        if (path1 == null || path2 == null) {
            return false;
        }
        String parent1 = getParentPath(path1);
        String parent2 = getParentPath(path2);
        if (parent1 == null || parent2 == null) {
            return false;
        }
        return !parent1.equals(parent2);
    }

    public static String deviceDirKey(URI fileInDeviceDir) {
        return fileInDeviceDir != null && fileInDeviceDir.getPath() != null
                ? getParentPath(fileInDeviceDir.getPath()) : null;
    }

    private static String getParentPath(String path) {
        String normalized = path.replace('\\', '/');
        int lastSlash = normalized.lastIndexOf('/');
        return lastSlash > 0 ? normalized.substring(0, lastSlash) : null;
    }

    private static URI resolveOwnerFormUri(URI documentURI,
                                           AppSymbolTable appTable) {
        String docPath = documentURI.getPath();
        if (docPath == null) {
            return null;
        }

        String normalized = docPath.replace('\\', '/');
        int reportsIdx = normalized.toLowerCase(java.util.Locale.ROOT)
                .lastIndexOf(CreatorApplicationDirectorySchema.segment(CreatorApplicationDirectorySchema.REPORTS_DIR));
        int formIdx = normalized.toLowerCase(java.util.Locale.ROOT)
                .lastIndexOf(CreatorApplicationDirectorySchema.segment(CreatorApplicationDirectorySchema.FORM_SUBDIR));
        String componentDir;
        if (reportsIdx >= 0) {
            componentDir = normalized.substring(0, reportsIdx);
        } else if (formIdx >= 0) {
            componentDir = normalized.substring(0, formIdx);
        } else {
            return null;
        }

        for (FormSymbol form : appTable.getForms().values()) {
            URI formUri = form.getSourceUri();
            if (formUri != null && formUri.getPath() != null
                    && formUri.getPath().replace('\\', '/').startsWith(componentDir + "/")) {
                return formUri;
            }
        }
        return null;
    }

    public boolean setFormName(URI uri, String formName) {
        if (uri == null || formName == null) {
            return false;
        }
        String newLower = formName.toLowerCase();
        String appName = findAppForUri(uri);
        if (appName == null) {
            return false;
        }

        AppSymbolTable appTable = getOrCreateApp(appName);

        FormSymbol existing = appTable.getFormByUri(uri);
        if (existing != null) {
            String oldLower = existing.getLinkName() != null ? existing.getLinkName().toLowerCase() : null;
            if (newLower.equals(oldLower)) {
                return false;
            }

            appTable.renameForm(uri, existing.getLinkName(), formName);
        } else {

            FormSymbol newSymbol = new FormSymbol(uri, formName);
            appTable.putForm(newSymbol);
        }
        return true;
    }

    public void setPageName(URI uri, String pageName) {
        if (uri == null || pageName == null || pageName.trim().isEmpty()) {
            return;
        }
        String appName = findAppForUri(uri);
        if (appName == null) {
            return;
        }

        AppSymbolTable appTable = getOrCreateApp(appName);

        String oldName = appTable.registerPage(uri, pageName.trim());
        if (oldName != null) {
            pendingPageRenames.put(uri, oldName);
        }
    }

    public String takePendingPageRename(URI uri) {
        return uri != null ? pendingPageRenames.remove(uri) : null;
    }

    public void setRoleNames(URI rolesUri, Set<String> roleNames) {
        if (rolesUri == null || roleNames == null) {
            return;
        }
        AppSymbolTable appTable = getAppForDocument(rolesUri);
        if (appTable != null) {
            appTable.setRoleNames(roleNames);
        }
    }

    public void addViewNameForForm(String formName, String viewName, URI documentURI) {
        if (formName == null || formName.isEmpty() || viewName == null || viewName.isEmpty()) {
            return;
        }
        FormSymbol form = resolveFormSymbol(formName, documentURI);
        if (form == null) {
            return;
        }

        AppSymbolTable appTable = documentURI != null ? getAppForDocument(documentURI) : null;
        if (appTable != null) {
            appTable.claimViewForUri(form, viewName, documentURI);
        } else {
            form.addViewName(viewName, documentURI);
        }
    }

    public void putReportSymbol(String formName, ReportSymbol symbol, URI documentURI) {
        if (formName == null || formName.isEmpty() || symbol == null) {
            return;
        }
        FormSymbol form = resolveFormSymbol(formName, documentURI);
        if (form != null) {
            form.putReportSymbol(symbol);
        }
    }

    public void setFormFieldsCacheTimestamp(URI uri, long lastModified) {
        FormSymbol form = getFormByUri(uri);
        if (form != null) {
            form.setLastModifiedTimestamp(lastModified);
        }
    }

    public long getFormFieldsCacheTimestamp(URI uri) {
        FormSymbol form = getFormByUri(uri);
        return form != null ? form.getLastModifiedTimestamp() : 0L;
    }

    public void setDeviceUnusedForms(URI menuDsUri, Set<String> formNames) {
        if (menuDsUri == null) {
            return;
        }
        String path = menuDsUri.getPath();
        if (path == null) {
            return;
        }
        String deviceDir = getParentPath(path);
        if (deviceDir == null) {
            return;
        }
        AppSymbolTable appTable = getAppForDocument(menuDsUri);
        if (appTable != null) {
            appTable.setDeviceUnusedForms(deviceDir, formNames);
        }
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("WorkspaceSymbolTable{apps=[");
        for (AppSymbolTable app : apps.values()) {
            sb.append(app).append(", ");
        }
        if (!apps.isEmpty()) {
            sb.setLength(sb.length() - 2);
        }
        return sb.append("]}").toString();
    }
}
