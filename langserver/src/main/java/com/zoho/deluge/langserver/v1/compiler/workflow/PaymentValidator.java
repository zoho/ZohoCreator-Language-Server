package com.zoho.deluge.langserver.v1.compiler.workflow;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.validator.ExpressionValidator;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowGroupLevelContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowGroupNewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;

public final class PaymentValidator {

    private static final Set<String> VALID_STATUSES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("active", "inactive")));

    private static final Set<String> NUMERIC_FIELD_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "number", "integer", "decimal", "currency",
                    "percent", "bigint"
            )));

    private PaymentValidator() {}

    public static void validate(AppWorkFlowContext wfCtx,
                                AppSymbolTable appSymbolTable,
                                FileContentsTracker fileContentsTracker,
                                List<Diagnostic> diagnostics,
                                URI documentURI)
    {
        if (wfCtx == null || !isPaymentWorkflow(wfCtx))
        {
            return;
        }

        AttributeRuleContext formAttr   = findProp(wfCtx, "form");
        AttributeRuleContext amountAttr = findProp(wfCtx, "amount");
        String formName = resolveFormName(wfCtx);

        if (formAttr == null || formName == null || formName.isEmpty())
        {
            Token tok = wfCtx.getStart();
            diagnostics.add(createDiagnostic(tok.getLine() - 1,
                    tok.getCharPositionInLine(),
                    tok.getCharPositionInLine() + Math.max(1, tok.getText().length()),
                    "Payment workflow requires a 'form' attribute referencing the target form",
                    DiagnosticsCodeRegistry.PAYMENT_FORM_REQUIRED.code()));
        }

        if (amountAttr == null)
        {
            Token tok = wfCtx.getStart();
            diagnostics.add(createDiagnostic(tok.getLine() - 1,
                    tok.getCharPositionInLine(),
                    tok.getCharPositionInLine() + Math.max(1, tok.getText().length()),
                    "Payment workflow requires an 'amount' attribute referencing a numeric form field",
                    DiagnosticsCodeRegistry.PAYMENT_AMOUNT_REQUIRED.code()));
        }

        AttributeRuleContext statusAttr = findProp(wfCtx, "status");
        if (statusAttr != null)
        {
            validateStatus(statusAttr, diagnostics);
        }

        if (appSymbolTable != null && formName != null && documentURI != null)
        {

            appSymbolTable.recordFormReference(documentURI, formName);
        }
        FormSymbol formSymbol = (appSymbolTable != null && formName != null)
                ? appSymbolTable.getForm(formName) : null;
        if (formSymbol != null && amountAttr != null)
        {
            validateAmountField(amountAttr, formName, formSymbol,
                    fileContentsTracker, diagnostics, documentURI);
        }

        validateSuccessFailurePresence(wfCtx, diagnostics);
    }

    private static void validateAmountField(AttributeRuleContext attr,
                                            String formName,
                                            FormSymbol formSymbol,
                                            FileContentsTracker fileContentsTracker,
                                            List<Diagnostic> diagnostics,
                                            URI documentURI)
    {
        String fieldName = attr.labCon.getText().trim();
        if (fieldName.isEmpty())
        {
            return;
        }
        int startLine = attr.labCon.getStart().getLine() - 1;
        int startCol  = attr.labCon.getStart().getCharPositionInLine();
        int endCol    = startCol + fieldName.length();

        if (fileContentsTracker != null)
        {
            fileContentsTracker.getSymbolTable()
                    .recordFieldReference(documentURI, formName, fieldName);
        }
        FieldSymbol field = formSymbol.getField(fieldName);
        if (field == null)
        {
            if (!ExpressionValidator.isCreatorSystemField(fieldName))
            {
                diagnostics.add(createDiagnostic(startLine, startCol, endCol,
                        "Amount field '" + fieldName
                                + "' does not exist in form '" + formName + "'",
                        DiagnosticsCodeRegistry.PAYMENT_AMOUNT_FIELD_NOT_IN_FORM.code()));
            }
            return;
        }
        String ft = field.getFieldType();

        if (ft != null && !NUMERIC_FIELD_TYPES.contains(ft.toLowerCase())
                && !com.zoho.deluge.langserver.v1.compiler.form.FormFieldValidation.isCurrencyFieldType(ft))
        {
            diagnostics.add(createDiagnostic(startLine, startCol, endCol,
                    "Amount field '" + fieldName
                            + "' must be a numeric field (got " + ft + ")",
                    DiagnosticsCodeRegistry.PAYMENT_AMOUNT_FIELD_NOT_NUMERIC.code()));
        }
    }

    private static void validateStatus(AttributeRuleContext attr, List<Diagnostic> diagnostics)
    {
        String raw   = attr.labCon.getText().trim();
        String value = stripQuotes(raw).toLowerCase();
        if (value.isEmpty() || VALID_STATUSES.contains(value))
        {
            return;
        }
        Token t = attr.labCon.getStart();
        diagnostics.add(createDiagnostic(t.getLine() - 1, t.getCharPositionInLine(),
                t.getCharPositionInLine() + raw.length(),
                "Invalid payment status '" + value
                        + "'. Expected one of: active, inactive",
                DiagnosticsCodeRegistry.PAYMENT_STATUS_INVALID.code()));
    }

    private static void validateSuccessFailurePresence(AppWorkFlowContext wfCtx,
                                                       List<Diagnostic> diagnostics)
    {
        AppWorkFlowGroupLevelContext paymentLevel = null;
        for (AppWorkFlowGroupLevelContext lvl : wfCtx.wflevels)
        {
            if (lvl.PAYMENT_TEXT() != null)
            {
                paymentLevel = lvl;
                break;
            }
        }
        if (paymentLevel == null)
        {

            if (hasTopLevelSuccessOrFailure(wfCtx))
            {
                return;
            }
            Token tok = wfCtx.getStart();
            Diagnostic d = createDiagnostic(tok.getLine() - 1,
                    tok.getCharPositionInLine(),
                    tok.getCharPositionInLine() + Math.max(1, tok.getText().length()),
                    "Payment workflow has no 'on success' or 'on failure' handler — it will do nothing",
                    DiagnosticsCodeRegistry.PAYMENT_NO_HANDLER.code());
            d.setSeverity(DiagnosticSeverity.Warning);
            diagnostics.add(d);
            return;
        }
        boolean hasHandler = false;
        for (AppWorkFlowGroupNewContext g : paymentLevel.appWorkFlowGroupNew())
        {
            if (g.appWorkFlowActionsType() == null) { continue; }
            String t = g.appWorkFlowActionsType().getText().toLowerCase();
            if (t.contains("success") || t.contains("failure"))
            {
                hasHandler = true;
                break;
            }
        }
        if (!hasHandler)
        {
            Token tok = paymentLevel.getStart();
            Diagnostic d = createDiagnostic(tok.getLine() - 1,
                    tok.getCharPositionInLine(),
                    tok.getCharPositionInLine() + Math.max(1, tok.getText().length()),
                    "Payment workflow has no 'on success' or 'on failure' handler — it will do nothing",
                    DiagnosticsCodeRegistry.PAYMENT_NO_HANDLER.code());
            d.setSeverity(DiagnosticSeverity.Warning);
            diagnostics.add(d);
        }
    }

    private static boolean hasTopLevelSuccessOrFailure(AppWorkFlowContext wfCtx)
    {
        if (wfCtx.wfgroups == null) { return false; }
        for (AppWorkFlowGroupNewContext g : wfCtx.wfgroups)
        {
            if (g.appWorkFlowActionsType() == null) { continue; }
            int firstType = firstTokenTypeAfterOn(g);
            if (firstType == DelugeV1ApplicationParser.SUCCESS
                    || firstType == DelugeV1ApplicationParser.FAILURE)
            {
                return true;
            }
        }
        return false;
    }

    private static int firstTokenTypeAfterOn(AppWorkFlowGroupNewContext g)
    {

        var actType = g.appWorkFlowActionsType();
        if (actType == null) { return -1; }
        boolean seenOn = false;
        for (int i = 0; i < actType.getChildCount(); i++)
        {
            var child = actType.getChild(i);
            if (child instanceof org.antlr.v4.runtime.tree.TerminalNode)
            {
                Token sym = ((org.antlr.v4.runtime.tree.TerminalNode) child).getSymbol();
                if (!seenOn && sym.getType() == DelugeV1ApplicationParser.ON)
                {
                    seenOn = true;
                    continue;
                }
                if (seenOn) { return sym.getType(); }
            }
        }
        return -1;
    }

    private static boolean isPaymentWorkflow(AppWorkFlowContext wfCtx)
    {
        for (AttributeRuleContext attr : wfCtx.props)
        {
            List<IdentifierContext> keys = attr.identifier();
            if (!keys.isEmpty() && "type".equalsIgnoreCase(keys.get(0).getText())
                    && attr.labCon != null)
            {
                String v = attr.labCon.getText().trim();
                return "payment".equalsIgnoreCase(v) || "payments".equalsIgnoreCase(v);
            }
        }
        return false;
    }

    private static AttributeRuleContext findProp(AppWorkFlowContext wfCtx, String name)
    {
        for (AttributeRuleContext attr : wfCtx.props)
        {
            List<IdentifierContext> keys = attr.identifier();
            if (!keys.isEmpty() && name.equalsIgnoreCase(keys.get(0).getText())
                    && attr.labCon != null)
            {
                return attr;
            }
        }
        return null;
    }

    private static String resolveFormName(AppWorkFlowContext wfCtx)
    {
        AttributeRuleContext formAttr = findProp(wfCtx, "form");
        if (formAttr == null) { return null; }
        String raw = formAttr.labCon.getText().trim();
        int bracket = raw.indexOf('[');
        return bracket >= 0 ? raw.substring(0, bracket).trim() : raw;
    }

    private static String stripQuotes(String s)
    {
        if (s == null) { return ""; }
        if (s.length() >= 2 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"')
        {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private static Diagnostic createDiagnostic(int startLine, int startCol, int endCol,
                                               String message, String code)
    {
        Diagnostic d = new Diagnostic(
                new Range(new Position(startLine, startCol), new Position(startLine, endCol)),
                message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(code);
        return d;
    }
}
