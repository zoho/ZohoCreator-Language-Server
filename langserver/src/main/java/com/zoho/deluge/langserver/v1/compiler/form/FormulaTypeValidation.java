package com.zoho.deluge.langserver.v1.compiler.form;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.validator.FormulaFieldValidator;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldAttrContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldDefContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormFieldsContext;

public final class FormulaTypeValidation {

    private FormulaTypeValidation() {
        throw new IllegalStateException("Utility class");
    }

    private static final Set<DataType> NON_TEXT_TYPES = EnumSet.of(
            DataType.NUMBER, DataType.DECIMAL, DataType.BOOLEAN,
            DataType.TIMESTAMP, DataType.DATE, DataType.TIME);

    public static void validate(List<FormFieldsContext> cols, List<Diagnostic> diagnostics,
                                FileContentsTracker fileContentsTracker, URI documentURI) {
        if (cols == null || fileContentsTracker == null) {
            return;
        }
        for (FormFieldsContext col : cols) {
            for (FieldDefContext fieldDef : col.fld) {
                validateField(fieldDef, null, diagnostics, fileContentsTracker, documentURI);

                if ("grid".equals(FormFieldValidation.getFieldType(fieldDef))) {
                    String grid = fieldDef.fieldName != null ? stripQuotes(fieldDef.fieldName.getText()) : null;
                    for (FieldAttrContext fa : fieldDef.fieldAttr()) {
                        if (fa.fieldDef() != null && !isFormulaProperties(fa.fieldDef())) {
                            validateField(fa.fieldDef(), grid, diagnostics, fileContentsTracker, documentURI);
                        }
                    }
                }
            }
        }
    }

    private static void validateField(FieldDefContext ctx, String subformName, List<Diagnostic> diagnostics,
                                      FileContentsTracker fileContentsTracker, URI documentURI) {
        if (ctx == null || ctx.fieldName == null) {
            return;
        }
        String fieldType = FormFieldValidation.getFieldType(ctx);
        FieldDefContext formulaProps = null;
        for (FieldAttrContext fa : ctx.fieldAttr()) {
            if (fa.fieldDef() != null && isFormulaProperties(fa.fieldDef())) {
                formulaProps = fa.fieldDef();
                break;
            }
        }
        FieldDefContext exprHolder;
        boolean formulaTypeSet;
        if (formulaProps != null) {
            String dt = displayType(formulaProps);
            formulaTypeSet = "text".equals(fieldType) || "text".equals(dt) || "textarea".equals(dt);
            exprHolder = formulaProps;
        } else if ("formula".equals(fieldType) || "script".equals(fieldType)) {
            String dt = displayType(ctx);
            formulaTypeSet = "text".equals(dt) || "textarea".equals(dt);
            exprHolder = ctx;
        } else {
            return;
        }
        if (!formulaTypeSet) {
            return;
        }
        AttributeRuleContext valueRule = valueAttribute(exprHolder);
        if (valueRule == null) {
            return;
        }

        List<Diagnostic> scratch = new ArrayList<>();
        DataType type = FormulaFieldValidator.validateFormulaExpression(valueRule, null, subformName,
                fileContentsTracker, documentURI, scratch);
        if (type == null || !NON_TEXT_TYPES.contains(type)
                || scratch.stream().anyMatch(d -> d.getSeverity() == DiagnosticSeverity.Error)) {
            return;
        }
        int sl = ctx.fieldName.getStart().getLine() - 1;
        int si = ctx.fieldName.getStart().getCharPositionInLine();
        Diagnostic d = new Diagnostic(
                new Range(new Position(sl, si), new Position(sl, si + ctx.fieldName.getText().length())),
                "Invalid formula expression. '" + stripQuotes(ctx.fieldName.getText())
                        + "' is a text formula but its expression returns " + type.name().toLowerCase()
                        + "; convert the result with toString() or change the field type");
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.FORMULA_EXPRESSION_TYPE_MISMATCH.code());
        diagnostics.add(d);
    }

    private static boolean isFormulaProperties(FieldDefContext ctx) {
        return ctx.fieldName != null && "formula_properties".equalsIgnoreCase(ctx.fieldName.getText());
    }

    private static AttributeRuleContext valueAttribute(FieldDefContext ctx) {
        for (FieldAttrContext fa : ctx.fieldAttr()) {
            AttributeRuleContext ar = fa.attributeRule();
            if (ar != null && ar.identifier().size() == 1
                    && "value".equalsIgnoreCase(ar.identifier().get(0).getText())
                    && ar.labCon != null) {
                return ar;
            }
        }
        return null;
    }

    private static String displayType(FieldDefContext ctx) {
        for (FieldAttrContext fa : ctx.fieldAttr()) {
            AttributeRuleContext ar = fa.attributeRule();
            if (ar != null && ar.identifier().size() == 2
                    && "display".equalsIgnoreCase(ar.identifier().get(0).getText())
                    && "type".equalsIgnoreCase(ar.identifier().get(1).getText())
                    && ar.labCon != null) {
                return stripQuotes(ar.labCon.getText().trim()).toLowerCase();
            }
        }
        return null;
    }

    private static String stripQuotes(String s) {
        if (s != null && s.length() >= 2 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"') {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }
}
