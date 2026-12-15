package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.eclipse.lsp4j.Range;

public class FormSymbol {

    private final URI sourceUri;
    private volatile String linkName;
    private volatile String displayName;

    private final Map<String, FieldSymbol> fields = new LinkNameMap<>();

    private final Set<String> viewNames = LinkNameMap.newSet();

    private final Set<String> templateNames = LinkNameMap.newSet();

    private final Set<String> deviceUiViewNames = LinkNameMap.newSet();

    private volatile boolean deviceUiScanDone = false;

    private final Map<String, URI> viewUris = new LinkNameMap<>();

    private final Map<String, ReportSymbol> reportSymbols = new LinkNameMap<>();

    private final Set<String> lookupTargets = LinkNameMap.newSet();

    private final List<WorkflowEntry> workflowEntries = new CopyOnWriteArrayList<>();

    private volatile Range declarationRange;

    private volatile long lastModifiedTimestamp;

    private volatile boolean fromWorkspaceScan;

    public FormSymbol(URI sourceUri, String linkName) {
        this.sourceUri = sourceUri;
        this.linkName = linkName;
    }

    private volatile boolean stateless;

    public boolean isStateless() {
        return stateless;
    }

    public void setStateless(boolean stateless) {
        this.stateless = stateless;
    }

    private volatile boolean integration;

    public boolean isIntegration() {
        return integration;
    }

    public void setIntegration(boolean integration) {
        this.integration = integration;
    }

    private volatile String datasourceName;

    public String getDatasourceName() {
        return datasourceName;
    }

    public void setDatasourceName(String datasourceName) {
        this.datasourceName = datasourceName;
    }

    public URI getSourceUri() {
        return sourceUri;
    }

    public String getLinkName() {
        return linkName;
    }

    public void setLinkName(String linkName) {
        this.linkName = linkName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public Range getDeclarationRange() {
        return declarationRange;
    }

    public void setDeclarationRange(Range declarationRange) {
        this.declarationRange = declarationRange;
    }

    public long getLastModifiedTimestamp() {
        return lastModifiedTimestamp;
    }

    public void setLastModifiedTimestamp(long lastModifiedTimestamp) {
        this.lastModifiedTimestamp = lastModifiedTimestamp;
    }

    public boolean isFromWorkspaceScan() {
        return fromWorkspaceScan;
    }

    public void setFromWorkspaceScan(boolean fromWorkspaceScan) {
        this.fromWorkspaceScan = fromWorkspaceScan;
    }

    public boolean setFields(Map<String, FieldSymbol> newFields) {
        boolean changed = !fields.keySet().equals(newFields.keySet());
        if (!changed) {

            for (Map.Entry<String, FieldSymbol> entry : newFields.entrySet()) {
                FieldSymbol existing = fields.get(entry.getKey());
                if (existing == null || !existing.equals(entry.getValue())) {
                    changed = true;
                    break;
                }
            }
        }
        fields.clear();
        fields.putAll(newFields);
        return changed;
    }

    public Set<String> getFieldNames() {
        return Collections.unmodifiableSet(fields.keySet());
    }

    public FieldSymbol getField(String fieldLinkName) {
        return fieldLinkName != null ? fields.get(fieldLinkName) : null;
    }

    public boolean hasField(String fieldLinkName) {
        return fieldLinkName != null && fields.containsKey(fieldLinkName);
    }

    public Map<String, FieldSymbol> getFields() {
        return Collections.unmodifiableMap(fields);
    }

    public boolean hasDateField() {
        for (FieldSymbol field : fields.values()) {
            String type = field.getFieldType();
            if (type != null) {
                String lower = type.toLowerCase();
                if ("date".equals(lower) || "datetime".equals(lower)) {
                    return true;
                }
            }
        }
        return false;
    }

    public void addTemplateName(String templateName) {
        if (templateName != null && !templateName.isEmpty()) {
            templateNames.add(templateName);
        }
    }

    public boolean hasTemplate(String templateName) {
        return templateName != null && templateNames.contains(templateName);
    }

    public Set<String> getTemplateNames() {
        return Collections.unmodifiableSet(templateNames);
    }

    public void setTemplateNames(Set<String> names) {
        templateNames.clear();
        if (names != null) {
            for (String n : names) {
                if (n != null && !n.isEmpty()) {
                    templateNames.add(n);
                }
            }
        }
    }

    public boolean hasNumberField() {
        for (FieldSymbol field : fields.values()) {
            String type = field.getFieldType();
            if (type != null) {
                String lower = type.toLowerCase();
                if ("number".equals(lower) || "decimal".equals(lower)
                        || "currency".equals(lower) || "percentage".equals(lower)
                        || "float".equals(lower)) {
                    return true;
                }
            }
        }
        return false;
    }

    public void setWorkflowEntriesForWorkflow(String workflowLinkName, List<WorkflowEntry> entries) {
        if (workflowLinkName == null) {
            return;
        }
        workflowEntries.removeIf(e -> workflowLinkName.equalsIgnoreCase(e.getWorkflowLinkName()));
        if (entries != null) {
            workflowEntries.addAll(entries);
        }
    }

    public List<WorkflowEntry> getWorkflowEntries() {
        return Collections.unmodifiableList(workflowEntries);
    }

    public Set<String> getViewNames() {
        return Collections.unmodifiableSet(viewNames);
    }

    public void addViewName(String viewName) {
        addViewName(viewName, null);
    }

    public void addViewName(String viewName, URI sourceUri) {
        if (viewName != null && !viewName.isEmpty()) {
            viewNames.add(viewName);
            if (sourceUri != null) {
                viewUris.put(viewName, sourceUri);
            }
        }
    }

    public void setViewNames(Set<String> names) {
        viewNames.clear();
        viewUris.clear();
        if (names != null) {
            viewNames.addAll(names);
        }
    }

    public void copyViewRegistrationsFrom(FormSymbol other) {
        if (other == null) {
            return;
        }
        viewNames.clear();
        viewUris.clear();
        viewNames.addAll(other.viewNames);
        viewUris.putAll(other.viewUris);

        reportSymbols.clear();
        reportSymbols.putAll(other.reportSymbols);
        deviceUiViewNames.clear();
        deviceUiViewNames.addAll(other.deviceUiViewNames);
        deviceUiScanDone = other.deviceUiScanDone;
        workflowEntries.clear();
        workflowEntries.addAll(other.workflowEntries);
    }

    public URI getViewUri(String viewName) {
        return viewName != null ? viewUris.get(viewName) : null;
    }

    public String getViewNameForUri(URI uri) {
        if (uri == null) {
            return null;
        }
        for (Map.Entry<String, URI> e : viewUris.entrySet()) {
            if (uri.equals(e.getValue())) {
                return e.getKey();
            }
        }
        return null;
    }

    public Set<String> getViewNamesForUri(URI uri) {
        Set<String> names = LinkNameMap.newSet();
        if (uri != null) {
            for (Map.Entry<String, URI> e : viewUris.entrySet()) {
                if (uri.equals(e.getValue())) {
                    names.add(e.getKey());
                }
            }
        }
        return names;
    }

    public boolean hasView(String viewName) {
        return viewName != null && viewNames.contains(viewName);
    }

    public void clearDeviceUiViewNames() {
        deviceUiViewNames.clear();
    }

    public void addDeviceUiViewName(String viewName) {
        if (viewName != null && !viewName.isEmpty()) {
            deviceUiViewNames.add(viewName);
        }
    }

    public void removeWorkflowEntriesFrom(URI uri) {
        workflowEntries.removeIf(e -> uri != null && uri.equals(e.getSourceUri()));
    }

    public Set<String> getDeviceUiViewNames() {
        return Collections.unmodifiableSet(deviceUiViewNames);
    }

    public boolean hasDeviceUiView(String viewName) {
        return viewName != null && deviceUiViewNames.contains(viewName);
    }

    public void markDeviceUiScanDone() {
        deviceUiScanDone = true;
    }

    public boolean isDeviceUiScanDone() {
        return deviceUiScanDone;
    }

    public boolean removeViewName(String viewName) {
        if (viewName == null) {
            return false;
        }
        viewUris.remove(viewName);
        reportSymbols.remove(viewName);
        return viewNames.remove(viewName);
    }

    public void putReportSymbol(ReportSymbol symbol) {
        if (symbol != null && !symbol.getViewLinkName().isEmpty()) {
            reportSymbols.put(symbol.getViewLinkName(), symbol);
        }
    }

    public ReportSymbol getReportSymbol(String viewName) {
        return viewName != null ? reportSymbols.get(viewName) : null;
    }

    public Set<String> getLookupTargets() {
        return Collections.unmodifiableSet(lookupTargets);
    }

    public void addLookupTarget(String formLinkName) {
        if (formLinkName != null && !formLinkName.isEmpty()) {
            lookupTargets.add(formLinkName);
        }
    }

    public void clearLookupTargets() {
        lookupTargets.clear();
    }

    public boolean referencesForm(String formLinkName) {
        return formLinkName != null && lookupTargets.contains(formLinkName);
    }

    @Override
    public String toString() {
        return "FormSymbol{" +
                "linkName='" + linkName + '\'' +
                ", fields=" + fields.size() +
                ", lookupTargets=" + lookupTargets +
                ", views=" + viewNames.size() +
                '}';
    }
}
