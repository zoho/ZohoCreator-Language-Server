package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;

public class FieldSymbol {

    private final String linkName;
    private final String fieldType;
    private final String displayName;

    private final String lookupFormName;

    private final String lookupFieldName;

    private final boolean required;

    private final Range declarationRange;

    private final boolean ziaField;

    private final boolean encrypted;

    private DataType formulaResolvedDataType;

    private Map<String, FieldSymbol> inlineSubFormFields;

    private boolean isMultiFile;
    private boolean usersModule;
    private boolean multiLineFormula;
    private boolean textDisplay;
    private boolean newMultiLineFormula;

    public FieldSymbol(String linkName, String fieldType, String displayName,
                       String lookupFormName, String lookupFieldName,
                       boolean required, Range declarationRange, boolean ziaField, boolean encrypted, boolean isMultiFile) {
        this.linkName = linkName;
        this.fieldType = fieldType;
        this.displayName = displayName;
        this.lookupFormName = lookupFormName;
        this.lookupFieldName = lookupFieldName;
        this.required = required;
        this.declarationRange = declarationRange;
        this.ziaField = ziaField;
        this.encrypted = encrypted;
        this.isMultiFile = isMultiFile;
    }

    public String getLinkName() {
        return linkName;
    }

    public String getFieldType() {
        return fieldType;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getLookupFormName() {
        return lookupFormName;
    }

    public String getLookupFieldName() {
        return lookupFieldName;
    }

    public Range getDeclarationRange() {
        return declarationRange;
    }

    public boolean isRequired() {
        return required;
    }

    public boolean isLookup() {
        return lookupFormName != null && !lookupFormName.isEmpty();
    }

    public DataType getFormulaResolvedDataType() {
        return formulaResolvedDataType;
    }

    public void setFormulaResolvedDataType(DataType formulaResolvedDataType) {
        this.formulaResolvedDataType = formulaResolvedDataType;
    }

    public Map<String, FieldSymbol> getInlineSubFormFields() {
        return inlineSubFormFields != null ? Collections.unmodifiableMap(inlineSubFormFields) : null;
    }

    public void setInlineSubFormFields(Map<String, FieldSymbol> fields) {
        if (fields == null) {
            this.inlineSubFormFields = null;
            return;
        }
        Map<String, FieldSymbol> byName = new LinkNameMap<>();
        byName.putAll(fields);
        this.inlineSubFormFields = byName;
    }

    public boolean hasInlineSubFormFields() {
        return inlineSubFormFields != null && !inlineSubFormFields.isEmpty();
    }

    public boolean isFormulaField() {
        if (fieldType == null) {
            return false;
        }
        String t = fieldType.toLowerCase();
        return t.equals("formula") || t.equals("script");
    }

    public boolean isAutoNumberField() {
        return "autonumber".equalsIgnoreCase(fieldType);
    }

    public boolean isSignatureField() {
        return "signature".equalsIgnoreCase(fieldType);
    }

    public boolean isBlueprintField() {
        if (fieldType == null) {
            return false;
        }
        String t = fieldType.toLowerCase();
        return t.equals("linkfield") || t.equals("blueprintstage") || t.equals("blueprint");
    }

    public boolean isZiaField() {
        return ziaField;
    }

    public boolean isEncryptedField() {
        return encrypted;
    }

    public boolean isARField() {
        return "ar".equalsIgnoreCase(fieldType);
    }

    public boolean isCompositeField() {
        return "name".equalsIgnoreCase(fieldType) || "address".equalsIgnoreCase(fieldType);
    }

    public boolean isUsersField() {
        return usersModule || "users".equalsIgnoreCase(fieldType) || "user".equalsIgnoreCase(fieldType);
    }

    public void setUsersModule(boolean usersModule) {
        this.usersModule = usersModule;
    }

    public boolean isMultiLineFormula() {
        return multiLineFormula;
    }

    public void setMultiLineFormula(boolean multiLineFormula) {
        this.multiLineFormula = multiLineFormula;
    }

    public boolean isNewMultiLineFormula() {
        return newMultiLineFormula;
    }

    public void setNewMultiLineFormula(boolean newMultiLineFormula) {
        this.newMultiLineFormula = newMultiLineFormula;
    }

    public boolean isTextDisplay() {
        return textDisplay;
    }

    public void setTextDisplay(boolean textDisplay) {
        this.textDisplay = textDisplay;
    }

    public boolean isBarcodeField() {
        return "barcode".equalsIgnoreCase(fieldType) || "qrcode".equalsIgnoreCase(fieldType);
    }

    public boolean isMultiImageField() {
        return isMultiFile && "image".equalsIgnoreCase(fieldType);
    }

    private static final Set<String> NAME_SUB_FIELDS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("prefix", "first_name", "last_name", "suffix")));

    private static final Set<String> ADDRESS_SUB_FIELDS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "address_line_1", "address_line_2", "district_city",
                    "state_province", "postal_code", "country")));

    public Set<String> getCompositeSubFields() {
        if ("name".equalsIgnoreCase(fieldType))    { return NAME_SUB_FIELDS; }
        if ("address".equalsIgnoreCase(fieldType)) { return ADDRESS_SUB_FIELDS; }
        return Collections.emptySet();
    }

    public void setMultiFile(boolean multiFile) {
        isMultiFile = multiFile;
    }

    public boolean isNotesField() {
        return "plaintext".equalsIgnoreCase(fieldType) || "notes".equalsIgnoreCase(fieldType);
    }

    public boolean isSubFormField() {
        return "grid".equalsIgnoreCase(fieldType);
    }

    public boolean isMultiSelectField() {
        if (fieldType == null) { return false; }
        String t = fieldType.toLowerCase();
        return t.equals("checkboxes") || t.equals("multiselect");
    }

    public boolean isMultiFileField(){
        return isMultiFile;
    }

    public boolean isDropDownField() {
        if (lookupFormName != null && !lookupFormName.isEmpty()) {
            return true;
        }
        if (fieldType == null) {
            return false;
        }
        String t = fieldType.toLowerCase();
        return t.equals("picklist") || t.equals("radiobuttons") || t.equals("checkboxes")
                || t.equals("dropdown") || t.equals("multiselect");
    }

    public boolean isClientActionRestricted() {
        if (isFormulaField() || isAutoNumberField()) {
            return true;
        }

        if (isBlueprintField() && (lookupFormName == null || lookupFormName.isEmpty())) {
            return true;
        }
        return false;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        FieldSymbol that = (FieldSymbol) o;
        return ziaField == that.ziaField
                && encrypted == that.encrypted
                && Objects.equals(linkName, that.linkName)
                && Objects.equals(fieldType, that.fieldType)
                && Objects.equals(lookupFormName, that.lookupFormName)
                && Objects.equals(lookupFieldName, that.lookupFieldName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(linkName, fieldType, lookupFormName, lookupFieldName, ziaField, encrypted);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("FieldSymbol{")
                .append("linkName='").append(linkName).append('\'')
                .append(", type='").append(fieldType).append('\'');
        if (lookupFormName != null) {
            sb.append(", lookup='").append(lookupFormName);
            if (lookupFieldName != null) {
                sb.append('.').append(lookupFieldName);
            }
            sb.append('\'');
        }
        if (ziaField) {
            sb.append(", zia=true");
        }
        if (encrypted) {
            sb.append(", encrypted=true");
        }
        return sb.append('}').toString();
    }
}
