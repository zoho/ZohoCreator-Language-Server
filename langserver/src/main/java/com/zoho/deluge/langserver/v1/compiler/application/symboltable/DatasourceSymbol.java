package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import java.net.URI;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class DatasourceSymbol {

    public static final class Field {
        private final String linkName;
        private final String type;
        private final boolean mandatory;
        private final boolean primary;
        private final boolean reportOnly;

        public Field(String linkName, String type, boolean mandatory, boolean primary, boolean reportOnly) {
            this.linkName = linkName;
            this.type = type;
            this.mandatory = mandatory;
            this.primary = primary;
            this.reportOnly = reportOnly;
        }

        public String getLinkName() { return linkName; }

        public String getType() { return type; }

        public boolean isMandatory() { return mandatory; }

        public boolean isPrimary() { return primary; }

        public boolean isReportOnly() { return reportOnly; }

        @Override
        public String toString() {
            return linkName + ":" + type + (mandatory ? "!" : "") + (primary ? "#" : "") + (reportOnly ? "r" : "");
        }
    }

    private final URI sourceUri;
    private final String linkName;
    private final Map<String, Field> fields = new LinkedHashMap<>();

    public DatasourceSymbol(URI sourceUri, String linkName) {
        this.sourceUri = sourceUri;
        this.linkName = linkName;
    }

    public URI getSourceUri() { return sourceUri; }

    public String getLinkName() { return linkName; }

    public void addField(Field field) {
        fields.putIfAbsent(field.getLinkName(), field);
    }

    public Field getField(String name) {
        return name != null ? fields.get(name) : null;
    }

    public Map<String, Field> getFields() {
        return Collections.unmodifiableMap(fields);
    }

    public void addHiddenFieldsTo(Map<String, FieldSymbol> formFields) {
        java.util.Set<String> declared = new java.util.HashSet<>();
        for (String name : formFields.keySet()) {
            declared.add(name.toLowerCase());
        }
        for (Field f : fields.values()) {
            if (declared.add(f.getLinkName().toLowerCase())) {
                formFields.put(f.getLinkName(), new FieldSymbol(f.getLinkName(), f.getType(), null, null, null,
                        f.isMandatory(), null, false, false, false));
            }
        }
    }

    public String signature() {
        return fields.values().toString();
    }
}
