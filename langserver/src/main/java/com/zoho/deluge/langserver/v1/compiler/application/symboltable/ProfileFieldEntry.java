package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

public class ProfileFieldEntry {

    private final String fieldLinkName;
    private final boolean visible;
    private final boolean readOnly;

    public ProfileFieldEntry(String fieldLinkName, boolean visible, boolean readOnly) {
        this.fieldLinkName = fieldLinkName != null ? fieldLinkName : "";
        this.visible = visible;
        this.readOnly = readOnly;
    }

    public String getFieldLinkName() {
        return fieldLinkName;
    }

    public boolean isVisible() {
        return visible;
    }

    public boolean isReadOnly() {
        return readOnly;
    }

    @Override
    public String toString() {
        return "ProfileFieldEntry{" +
                "field='" + fieldLinkName + '\'' +
                ", visible=" + visible +
                ", readOnly=" + readOnly +
                '}';
    }
}
