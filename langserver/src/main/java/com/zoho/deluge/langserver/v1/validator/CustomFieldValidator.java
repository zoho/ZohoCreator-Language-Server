package com.zoho.deluge.langserver.v1.validator;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.MemberIdentifierContext;

public final class CustomFieldValidator
{

    public enum Usage
    {

        READ,

        ASSIGNMENT,

        CRITERIA
    }

    private enum Kind { FILE, AUDIO, VIDEO, IMAGE, URL, USERS, BARCODE }

    private static final Map<Kind, Map<String, DataType>> ATTRIBUTES = new LinkedHashMap<>();

    static
    {
        ATTRIBUTES.put(Kind.FILE, attrs("name", "actualname", "content", "type", "_file"));
        ATTRIBUTES.put(Kind.AUDIO, attrs("name", "actualname", "content", "duration", "type"));
        ATTRIBUTES.put(Kind.VIDEO, attrs("name", "actualname", "content", "duration", "type"));
        ATTRIBUTES.put(Kind.IMAGE, attrs("source", "alttext", "title", "link", "target"));
        ATTRIBUTES.put(Kind.URL, attrs("url", "linkname", "title", "target"));
        ATTRIBUTES.put(Kind.USERS, attrs("display_name", "user_name", "first_name", "last_name",
                "email", "mobilenumber", "name"));
        ATTRIBUTES.put(Kind.BARCODE, attrs("file"));
        ATTRIBUTES.get(Kind.FILE).put("_file", DataType.FILE);
        ATTRIBUTES.get(Kind.BARCODE).put("file", DataType.FILE);
        ATTRIBUTES.get(Kind.AUDIO).put("duration", DataType.NUMBER);
        ATTRIBUTES.get(Kind.VIDEO).put("duration", DataType.NUMBER);
    }

    private static final Set<String> USERS_READ_ONLY = Set.of("first_name", "last_name", "display_name", "name");

    private static final Set<WorkflowType> BARCODE_RESTRICTED_WORKFLOWS = EnumSet.of(
            WorkflowType.ON_LOAD, WorkflowType.ON_CHANGE, WorkflowType.ON_SUBMIT,
            WorkflowType.ON_VALIDATE, WorkflowType.ON_EDIT_VALIDATE, WorkflowType.ON_DELETE_VALIDATE,
            WorkflowType.FORMULA, WorkflowType.ON_ADD_ROW, WorkflowType.ON_DELETE_ROW,
            WorkflowType.ON_ROW_CHANGE, WorkflowType.PAGE_SCRIPT, WorkflowType.PAGE_SNIPPET, WorkflowType.BATCH);

    private CustomFieldValidator()
    {
    }

    private static Map<String, DataType> attrs(String... names)
    {
        Map<String, DataType> m = new LinkedHashMap<>();
        for (String n : names)
        {
            m.put(n, DataType.STRING);
        }
        return m;
    }

    private static Kind kindOf(FieldSymbol field)
    {
        if (field == null || field.getFieldType() == null)
        {
            return null;
        }
        if (field.isUsersField())
        {
            return Kind.USERS;
        }
        switch (field.getFieldType().toLowerCase())
        {
            case "upload":
            case "upload file":

                return field.isMultiFileField() ? null : Kind.FILE;
            case "audio":
                return Kind.AUDIO;
            case "video":
                return Kind.VIDEO;
            case "image":
                return Kind.IMAGE;
            case "url":
                return Kind.URL;
            case "users":
            case "user":
                return Kind.USERS;
            case "barcode":
            case "qrcode":
                return Kind.BARCODE;
            default:
                return null;
        }
    }

    public static boolean isCustomField(FieldSymbol field)
    {
        return kindOf(field) != null;
    }

    public static DataType validate(FieldSymbol field, MemberIdentifierContext attr, Usage usage,
            DelugeScriptAnalyser scriptAnalyser)
    {
        Kind kind = kindOf(field);
        if (kind == null || attr == null)
        {
            return DataType.OBJECT;
        }
        String attrName = attr.getText();
        String key = attrName.toLowerCase();
        DataType type = ATTRIBUTES.get(kind).get(key);
        if (type == null)
        {
            report(attr, "The field '" + field.getLinkName() + "' does not contain an attribute named '"
                    + attrName + "'.", scriptAnalyser);
            return DataType.OBJECT;
        }
        switch (kind)
        {
            case BARCODE:
                WorkflowType workflow = scriptAnalyser.getWorkflowType();
                if (workflow != null && BARCODE_RESTRICTED_WORKFLOWS.contains(workflow))
                {
                    report(attr, "Accessing file field isn't supported for action "
                            + "'On Load/On Validate/On User input Of the Field/Subform on add row/Subform on delete row'.",
                            scriptAnalyser);
                    return type;
                }

            case FILE:
            case AUDIO:
            case VIDEO:
                if (usage == Usage.ASSIGNMENT)
                {
                    reportUnupdatable(attr, key, scriptAnalyser);
                }
                break;
            case IMAGE:
            case URL:
                if (usage == Usage.ASSIGNMENT && "target".equals(key))
                {
                    reportUnupdatable(attr, key, scriptAnalyser);
                }
                break;
            case USERS:
                if (usage == Usage.ASSIGNMENT && USERS_READ_ONLY.contains(key))
                {
                    reportUnupdatable(attr, key, scriptAnalyser);
                }
                else if (usage == Usage.CRITERIA && "name".equals(key))
                {
                    report(attr, "The '" + key + "' attribute of the " + field.getLinkName()
                            + " field is read-only. Other actions like update, fetch and delete can not be performed.",
                            scriptAnalyser);
                }
                break;
            default:
                break;
        }
        return type;
    }

    private static void reportUnupdatable(MemberIdentifierContext attr, String key,
            DelugeScriptAnalyser scriptAnalyser)
    {
        report(attr, key + " custom field cannot be updated", scriptAnalyser);
    }

    private static void report(MemberIdentifierContext attr, String message, DelugeScriptAnalyser scriptAnalyser)
    {
        int line = attr.getStart().getLine() - 1;
        int col  = attr.getStart().getCharPositionInLine();
        Diagnostic d = new Diagnostic(
                new Range(new Position(line, col), new Position(line, col + attr.getText().length())),
                message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
        scriptAnalyser.addDiagnostic(d);
    }
}
