package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import java.util.Collections;
import java.util.Map;
import java.util.Set;

public class ProfileModuleEntry {

    private final String moduleLinkName;

    private final Set<String> enabledPermissions;

    private final boolean allFieldsVisible;

    private final Map<String, ProfileFieldEntry> fields;

    public ProfileModuleEntry(String moduleLinkName,
                              Set<String> enabledPermissions,
                              boolean allFieldsVisible,
                              Map<String, ProfileFieldEntry> fields) {
        this.moduleLinkName = moduleLinkName != null ? moduleLinkName : "";
        this.enabledPermissions = enabledPermissions != null
                ? Collections.unmodifiableSet(enabledPermissions)
                : Collections.emptySet();
        this.allFieldsVisible = allFieldsVisible;
        Map<String, ProfileFieldEntry> byName = new LinkNameMap<>();
        if (fields != null) {
            byName.putAll(fields);
        }
        this.fields = Collections.unmodifiableMap(byName);
    }

    public String getModuleLinkName() {
        return moduleLinkName;
    }

    public Set<String> getEnabledPermissions() {
        return enabledPermissions;
    }

    public boolean hasPermission(String permission) {
        return permission != null && enabledPermissions.contains(permission.toLowerCase());
    }

    public boolean isAllFieldsVisible() {
        return allFieldsVisible;
    }

    public ProfileFieldEntry getField(String fieldLinkName) {
        return fieldLinkName != null ? fields.get(fieldLinkName.toLowerCase()) : null;
    }

    public Map<String, ProfileFieldEntry> getFields() {
        return fields;
    }

    @Override
    public String toString() {
        return "ProfileModuleEntry{module='" + moduleLinkName +
                "', enabled=" + enabledPermissions +
                ", allFieldsVisible=" + allFieldsVisible +
                ", fields=" + fields.size() + '}';
    }
}
