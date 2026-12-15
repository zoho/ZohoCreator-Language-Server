package com.zoho.deluge.langserver.v1.compiler.form;

import java.net.URI;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.DatasourceSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldAttrContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldDefContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormFieldsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;

public final class IntegrationFormValidator {

    private static final Set<String> TYPE_COMPARED_SKIP = Set.of(
            "picklist", "list", "externalselectfield", "upload", "radiobuttons", "checkboxes");

    private static final Pattern QUOTED = Pattern.compile("\"(?:[^\"\\\\]|\\\\.)*\"");
    private static final Pattern IDENT = Pattern.compile("[A-Za-z_][A-Za-z0-9_.]*");

    private IntegrationFormValidator() {
    }

    public static void validate(FormContext ctx, AppSymbolTable appTable, URI documentURI, List<Diagnostic> diagnostics) {
        if (ctx == null || appTable == null) {
            return;
        }
        String formName = ctx.componentName() != null ? stripQuotes(ctx.componentName().getText()) : null;
        AttributeRuleContext dsAttr = formAttribute(ctx, "datasource");
        if (dsAttr == null) {
            validateNormalFormFields(ctx, appTable, documentURI, diagnostics);
            return;
        }
        String dsName = dsAttr.labCon != null ? dsAttr.labCon.getText().trim() : "";
        appTable.recordReference(SymbolReferenceIndex.Kind.DATASOURCE, documentURI, dsName);
        DatasourceSymbol ds = appTable.getDatasource(dsName);
        Token tok = dsAttr.labCon != null ? dsAttr.labCon.getStart() : dsAttr.getStart();
        if (ds == null) {
            diagnostics.add(diagnostic(tok, dsName.length(),
                    "Datasource '" + dsName + "' used by the integration form '" + formName
                            + "' is not defined in this application",
                    DiagnosticsCodeRegistry.INTEG_FORM_DATASOURCE_NOT_FOUND.code()));
            return;
        }
        if (appTable.getIntegrationFormsOf(dsName).size() > 1) {
            diagnostics.add(diagnostic(tok, dsName.length(),
                    "More than one integration form found for datasource '" + dsName + "'. Other forms: "
                            + String.join(", ", others(appTable.getIntegrationFormsOf(dsName), formName)),
                    DiagnosticsCodeRegistry.INTEG_FORM_MULTIPLE.code()));
        }
        String formDisplay = formDisplayName(ctx, formName);
        Set<String> mapped = new HashSet<>();
        for (FieldDefContext field : fields(ctx)) {
            validateIntegrationField(field, ds, dsName, formName, formDisplay, mapped, diagnostics);
        }
    }

    private static void validateIntegrationField(FieldDefContext field, DatasourceSymbol ds, String dsName,
                                                 String formName, String formDisplay, Set<String> mapped,
                                                 List<Diagnostic> diagnostics) {
        if (field.fieldName == null) {
            return;
        }
        String type = FormFieldValidation.getFieldType(field);
        if ("section".equals(type)) {
            return;
        }
        String linkName = stripQuotes(field.fieldName.getText());
        Token nameTok = field.fieldName.getStart();
        int nameLen = field.fieldName.getText().length();

        for (FieldAttrContext fa : field.fieldAttr()) {
            AttributeRuleContext ar = fa.attributeRule();
            if (ar == null || ar.identifier().isEmpty()) {
                continue;
            }
            String key = key(ar.identifier());
            String value = ar.labCon != null ? ar.labCon.getText().trim() : "";
            boolean unsupported = "allowotherchoice".equals(key)
                    || (("personaldata".equals(key) || "ephi".equals(key) || "noduplicatevalues".equals(key))
                        && Boolean.parseBoolean(value));
            if (unsupported) {
                diagnostics.add(diagnostic(ar.getStart(), ar.getStart().getText().length(),
                        "The '" + key.toUpperCase() + "' property is not supported for field named '" + linkName
                                + "' (integration form field)",
                        DiagnosticsCodeRegistry.INTEG_FORM_FIELD_PROPERTY_UNSUPPORTED.code()));
            }
        }

        AttributeRuleContext dsFieldAttr = fieldAttribute(field, "datasourcefield");
        String dsField = dsFieldAttr != null && dsFieldAttr.labCon != null
                ? stripQuotes(dsFieldAttr.labCon.getText().trim()) : null;
        if (dsField == null) {
            diagnostics.add(diagnostic(nameTok, nameLen,
                    "Field '" + linkName + "' of integration form '" + formName
                            + "' has no 'datasource field' property (integform.invalidfield): every field of an "
                            + "integration form maps a field of datasource '" + dsName + "'",
                    DiagnosticsCodeRegistry.INTEG_FORM_FIELD_INVALID.code()));
            return;
        }
        Token dsTok = dsFieldAttr.labCon.getStart();
        int dsLen = dsFieldAttr.labCon.getText().trim().length();
        DatasourceSymbol.Field target = ds.getField(dsField);
        if (target == null || !mapped.add(dsField)) {
            diagnostics.add(diagnostic(dsTok, dsLen,
                    "Invalid field '" + dsField + "' found in form '" + dsName + "'"
                            + (target == null ? ": datasource '" + dsName + "' has no field '" + dsField + "' (names are case-sensitive)"
                                    : ": the datasource field is already mapped by another field of this form"),
                    DiagnosticsCodeRegistry.INTEG_FORM_FIELD_INVALID.code()));
            return;
        }
        if (target.isReportOnly()) {
            diagnostics.add(diagnostic(dsTok, dsLen,
                    "Default field '" + dsField + "' cannot be added in form '" + formDisplay + "'. It is a report only datasource field",
                    DiagnosticsCodeRegistry.INTEG_FORM_FIELD_REPORT_ONLY.code()));
            return;
        }
        if (type != null && target.getType() != null && !type.equals(target.getType())
                && !TYPE_COMPARED_SKIP.contains(type) && !TYPE_COMPARED_SKIP.contains(target.getType())) {
            diagnostics.add(diagnostic(nameTok, nameLen,
                    "Invalid field type '" + type + "' found in form '" + formName + "': datasource field '"
                            + dsField + "' is of type " + target.getType() + " (leave out 'type' to take the datasource's)",
                    DiagnosticsCodeRegistry.INTEG_FORM_FIELD_TYPE_MISMATCH.code()));
            return;
        }
        if (target.isMandatory() && field.MUST() == null) {
            diagnostics.add(diagnostic(nameTok, nameLen,
                    "'" + linkName + "' is a mandatory field in '" + dsName
                            + "' datasource and cannot be made non-mandatory. Declare it as 'must have " + linkName + "'",
                    DiagnosticsCodeRegistry.INTEG_FORM_FIELD_MANDATORY.code()));
        }
    }

    private static void validateNormalFormFields(FormContext ctx, AppSymbolTable appTable, URI documentURI,
                                                 List<Diagnostic> diagnostics) {
        for (FieldDefContext field : fields(ctx)) {
            if (field.fieldName == null) {
                continue;
            }
            String linkName = stripQuotes(field.fieldName.getText());
            AttributeRuleContext dsField = fieldAttribute(field, "datasourcefield");
            if (dsField != null) {
                diagnostics.add(diagnostic(dsField.getStart(), dsField.getStart().getText().length(),
                        "The 'DATASOURCEFIELD' property is not supported for field named '" + linkName
                                + "': only fields of an integration form (datasource = X) map a datasource field",
                        DiagnosticsCodeRegistry.DATASOURCE_FIELD_ON_NORMAL_FORM.code()));
            }
            AttributeRuleContext dsAttr = fieldAttribute(field, "datasource");
            if (dsAttr == null || dsAttr.labCon == null) {
                continue;
            }
            String rawType = rawType(field);
            if ("list".equals(rawType)) {
                diagnostics.add(diagnostic(dsAttr.getStart(), dsAttr.getStart().getText().length(),
                        "The 'DATASOURCE' property is not supported for field named '" + linkName
                                + "': an integration field is a single-select picklist",
                        DiagnosticsCodeRegistry.INTEG_FIELD_DATASOURCE_UNSUPPORTED.code()));
                continue;
            }
            if (!"picklist".equals(rawType)) {
                continue;
            }
            String dsName = stripQuotes(dsAttr.labCon.getText().trim());
            appTable.recordReference(SymbolReferenceIndex.Kind.DATASOURCE, documentURI, dsName);
            DatasourceSymbol ds = appTable.getDatasource(dsName);
            if (ds == null) {
                diagnostics.add(diagnostic(dsAttr.labCon.getStart(), dsAttr.labCon.getText().trim().length(),
                        "Datasource '" + dsName + "' associated with '" + linkName + "' field not available.",
                        DiagnosticsCodeRegistry.INTEG_FIELD_DATASOURCE_NOT_FOUND.code()));
                continue;
            }
            for (FieldAttrContext fa : field.fieldAttr()) {
                if (fa.lookupDisplayFormat() == null || fa.lookupDisplayFormat().dispOpt == null) {
                    continue;
                }
                Token t = fa.lookupDisplayFormat().dispOpt.getStart();
                String text = QUOTED.matcher(fa.lookupDisplayFormat().dispOpt.getText()).replaceAll(" ");
                Matcher m = IDENT.matcher(text);
                while (m.find()) {
                    String name = m.group();
                    if (ds.getField(name) == null) {
                        diagnostics.add(diagnostic(t, fa.lookupDisplayFormat().dispOpt.getText().length(),
                                "Invalid display field '" + name + "' found for datasource '" + dsName + "'.",
                                DiagnosticsCodeRegistry.INTEG_FIELD_DISPLAY_FIELD_INVALID.code()));
                    }
                }
            }
        }
    }

    private static List<String> others(List<String> forms, String self) {
        List<String> out = new java.util.ArrayList<>(forms);
        out.removeIf(f -> f.equalsIgnoreCase(self));
        return out;
    }

    private static List<FieldDefContext> fields(FormContext ctx) {
        List<FieldDefContext> out = new java.util.ArrayList<>();
        if (ctx.col != null) {
            for (FormFieldsContext col : ctx.col) {
                out.addAll(col.fld);
            }
        }
        return out;
    }

    private static String rawType(FieldDefContext field) {
        for (FieldAttrContext fa : field.fieldAttr()) {
            if (fa.fieldTypeDef() != null && fa.fieldTypeDef().t != null) {
                return fa.fieldTypeDef().t.getText().trim().toLowerCase();
            }
        }
        return null;
    }

    private static AttributeRuleContext formAttribute(FormContext ctx, String key) {
        if (ctx.frmAttr == null || ctx.frmAttr.frmatt == null) {
            return null;
        }
        for (AttributeRuleContext ar : ctx.frmAttr.frmatt) {
            if (key.equals(key(ar.identifier()))) {
                return ar;
            }
        }
        return null;
    }

    private static AttributeRuleContext fieldAttribute(FieldDefContext field, String key) {
        for (FieldAttrContext fa : field.fieldAttr()) {
            AttributeRuleContext ar = fa.attributeRule();
            if (ar != null && key.equals(key(ar.identifier()))) {
                return ar;
            }
        }
        return null;
    }

    private static String formDisplayName(FormContext ctx, String formName) {
        AttributeRuleContext dn = formAttribute(ctx, "displayname");
        return dn != null && dn.labCon != null ? stripQuotes(dn.labCon.getText().trim()) : formName;
    }

    private static String key(List<IdentifierContext> identifiers) {
        StringBuilder sb = new StringBuilder();
        for (IdentifierContext id : identifiers) {
            sb.append(id.getText());
        }
        return sb.toString().toLowerCase();
    }

    private static String stripQuotes(String s) {
        return s != null && s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"") ? s.substring(1, s.length() - 1) : s;
    }

    private static Diagnostic diagnostic(Token tok, int length, String message, String code) {
        int line = tok.getLine() - 1;
        int start = tok.getCharPositionInLine();
        Diagnostic d = new Diagnostic(new Range(new Position(line, start), new Position(line, start + length)), message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(code);
        return d;
    }
}
