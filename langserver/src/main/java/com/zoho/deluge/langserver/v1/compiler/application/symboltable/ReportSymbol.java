package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import com.zoho.deluge.langserver.v1.compiler.report.ViewValidation;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ReportSymbol {

    private final String viewLinkName;
    private final String parentFormName;

    private final Set<String> columnNames = LinkNameMap.newSet();

    private final Map<String, Boolean> customActionProperties = new LinkNameMap<>();
    private Map<String, ViewValidation.CustomActionEntry> customActions  = new HashMap<>();

    public ReportSymbol(String viewLinkName, String parentFormName) {
        this.viewLinkName   = viewLinkName   != null ? viewLinkName   : "";
        this.parentFormName = parentFormName != null ? parentFormName : "";
    }

    private String viewType;

    public String getViewType()       { return viewType; }
    public void setViewType(String viewType) { this.viewType = viewType; }

    public String getViewLinkName()   { return viewLinkName; }
    public String getParentFormName() { return parentFormName; }

    public void addColumnName(String name) {
        if (name != null && !name.isEmpty()) {
            columnNames.add(name);
        }
    }

    public boolean hasColumn(String name) {
        return name != null && columnNames.contains(name);
    }

    public boolean isEmpty() {
        return columnNames.isEmpty();
    }

    public boolean hasCustomAction(String name) {
        return name != null && customActions.containsKey(name);
    }

    public ViewValidation.CustomActionEntry getCustomAction(String name)
    {
        return customActions.get(name);
    }

    public Boolean isCustomActionMenuAction(String name) {
        return name != null ? customActions.get(name).isMenu() : null;
    }

    public Set<String> getCustomActionNames() {
        return Collections.unmodifiableSet(customActions.keySet());
    }

    @Override
    public String toString() {
        return "ReportSymbol{view='" + viewLinkName + "', form='" + parentFormName
                + "', columns=" + columnNames.size() + '}';
    }

    public void addCustomAction(ViewValidation.CustomActionEntry action) {
        this.customActions.put(action.getName(), action);
    }

    private final Map<String, List<String>> customLayoutFields = new LinkedHashMap<>();

    public void putCustomLayoutFields(String displayName, List<String> fields) {
        if (displayName != null && !displayName.isEmpty() && !customLayoutFields.containsKey(displayName)) {
            customLayoutFields.put(displayName, fields);
        }
    }

    private boolean definitionLayouts;

    public boolean hasDefinitionLayouts() { return definitionLayouts; }
    public void setDefinitionLayouts(boolean definitionLayouts) { this.definitionLayouts = definitionLayouts; }

    public Map<String, List<String>> getCustomLayouts() {
        return Collections.unmodifiableMap(customLayoutFields);
    }

    public List<String> getCustomLayoutFields(String displayName) {
        return displayName != null ? customLayoutFields.get(displayName) : null;
    }

    public String getDeclaredColumn(String name) {
        if (name == null) {
            return null;
        }
        for (String column : columnNames) {
            if (column.equalsIgnoreCase(name)) {
                return column;
            }
        }
        return null;
    }
}
