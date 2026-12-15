package com.zoho.deluge.langserver.v1.compiler.form;

import com.zoho.deluge.langserver.v1.compiler.workflow.WorkflowScriptValidator;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomButtonContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldDisplayNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormActionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.NormalActionsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OnAddContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OnClickContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OnEditContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ResetAndCancelContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ResetAndCancelTypeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.StatelessActionsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.StatelessSubmitContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SubmitContext;

public final class FormActionValidator {

    private static final int MAX_NAME_LENGTH = 50;

    private static final Pattern VALID_IDENTIFIER =
            Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]*$");

    private FormActionValidator() {}

    public static void validateFormAction(FormActionContext ctx, List<Diagnostic> diagnostics,
                                          FormSymbol formSymbol, AppSymbolTable appSymbolTable,
                                          URI documentURI) {
        if (ctx.normalActions() != null) {
            validateNormalActions(ctx.normalActions(), diagnostics, formSymbol, appSymbolTable, documentURI);
        } else if (ctx.statelessActions() != null) {
            validateStatelessActions(ctx.statelessActions(), diagnostics, formSymbol, appSymbolTable, documentURI);
        }
    }

    private static void validateNormalActions(NormalActionsContext ctx, List<Diagnostic> diagnostics,
                                              FormSymbol formSymbol, AppSymbolTable appSymbolTable,
                                              URI documentURI) {

        Set<String> buttonNames = new HashSet<>();
        for (OnAddContext onAdd : ctx.onAdd()) {
            validateOnAdd(onAdd, buttonNames, diagnostics, formSymbol, appSymbolTable, documentURI);
        }
        for (OnEditContext onEdit : ctx.onEdit()) {
            validateOnEdit(onEdit, buttonNames, diagnostics, formSymbol, appSymbolTable, documentURI);
        }

    }

    private static void validateOnAdd(OnAddContext ctx, Set<String> buttonNames,
                                      List<Diagnostic> diagnostics,
                                      FormSymbol formSymbol, AppSymbolTable appSymbolTable,
                                      URI documentURI) {

        if (ctx.submit().size() > 1) {
            SubmitContext extra = ctx.submit().get(1);
            diagnostics.add(createDiagnostic(extra.getStart().getLine() - 1,
                    extra.getStart().getCharPositionInLine(),
                    extra.getStart().getCharPositionInLine() + extra.getStart().getText().length(),
                    "Duplicate 'Submit' button in onAdd block", DiagnosticsCodeRegistry.BUTTON_DUPLICATE.code()));
        }
        for (SubmitContext submit : ctx.submit()) {
            validateSubmitButton(submit, buttonNames, diagnostics);
        }

        boolean hasReset = false;
        for (ResetAndCancelContext rc : ctx.resetAndCancel()) {
            if (isCancelType(rc)) {

                diagnostics.add(createDiagnostic(rc.getStart().getLine() - 1,
                        rc.getStart().getCharPositionInLine(),
                        rc.getStart().getCharPositionInLine() + rc.getStart().getText().length(),
                        "'cancel' button is not allowed in onAdd block. Use 'reset' instead", DiagnosticsCodeRegistry.BUTTON_NOT_ALLOWED_IN_BLOCK.code()));
            } else if (isResetType(rc)) {

                if (hasReset) {
                    diagnostics.add(createDiagnostic(rc.getStart().getLine() - 1,
                            rc.getStart().getCharPositionInLine(),
                            rc.getStart().getCharPositionInLine() + rc.getStart().getText().length(),
                            "Duplicate 'Reset' button in onAdd block", DiagnosticsCodeRegistry.BUTTON_DUPLICATE.code()));
                }
                hasReset = true;
            }
            validateResetAndCancelButton(rc, buttonNames, diagnostics);
        }

        if (ctx.submit().isEmpty()) {
            int line  = ctx.getStart().getLine() - 1;
            int start = ctx.getStart().getCharPositionInLine();
            int end   = start + ctx.getStart().getText().length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "onAdd block must contain at least one submit button", DiagnosticsCodeRegistry.BUTTON_SUBMIT_REQUIRED.code()));
        }
    }

    private static void validateOnEdit(OnEditContext ctx, Set<String> buttonNames,
                                       List<Diagnostic> diagnostics,
                                       FormSymbol formSymbol, AppSymbolTable appSymbolTable,
                                       URI documentURI) {

        if (ctx.submit().size() > 1) {
            SubmitContext extra = ctx.submit().get(1);
            diagnostics.add(createDiagnostic(extra.getStart().getLine() - 1,
                    extra.getStart().getCharPositionInLine(),
                    extra.getStart().getCharPositionInLine() + extra.getStart().getText().length(),
                    "Duplicate 'Update' button in onEdit block", DiagnosticsCodeRegistry.BUTTON_DUPLICATE.code()));
        }
        for (SubmitContext submit : ctx.submit()) {
            validateSubmitButton(submit, buttonNames, diagnostics);
        }

        boolean hasCancel = false;
        for (ResetAndCancelContext rc : ctx.resetAndCancel()) {
            if (isResetType(rc)) {

                diagnostics.add(createDiagnostic(rc.getStart().getLine() - 1,
                        rc.getStart().getCharPositionInLine(),
                        rc.getStart().getCharPositionInLine() + rc.getStart().getText().length(),
                        "'reset' button is not allowed in onEdit block. Use 'cancel' instead", DiagnosticsCodeRegistry.BUTTON_NOT_ALLOWED_IN_BLOCK.code()));
            } else if (isCancelType(rc)) {

                if (hasCancel) {
                    diagnostics.add(createDiagnostic(rc.getStart().getLine() - 1,
                            rc.getStart().getCharPositionInLine(),
                            rc.getStart().getCharPositionInLine() + rc.getStart().getText().length(),
                            "Duplicate 'Cancel' button in onEdit block", DiagnosticsCodeRegistry.BUTTON_DUPLICATE.code()));
                }
                hasCancel = true;
            }
            validateResetAndCancelButton(rc, buttonNames, diagnostics);
        }

        if (ctx.submit().isEmpty()) {
            int line  = ctx.getStart().getLine() - 1;
            int start = ctx.getStart().getCharPositionInLine();
            int end   = start + ctx.getStart().getText().length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "onEdit block must contain at least one submit button", DiagnosticsCodeRegistry.BUTTON_SUBMIT_REQUIRED.code()));
        }
    }

    private static void validateStatelessActions(StatelessActionsContext ctx, List<Diagnostic> diagnostics,
                                                  FormSymbol formSymbol, AppSymbolTable appSymbolTable,
                                                  URI documentURI) {
        Set<String> buttonNames = new HashSet<>();
        for (StatelessSubmitContext ss : ctx.statelessSubmit()) {
            validateStatelessSubmitButton(ss, buttonNames, diagnostics, formSymbol, appSymbolTable, documentURI);
        }
        for (ResetAndCancelContext rc : ctx.resetAndCancel()) {

            if (isCancelType(rc)) {
                diagnostics.add(createDiagnostic(rc.getStart().getLine() - 1,
                        rc.getStart().getCharPositionInLine(),
                        rc.getStart().getCharPositionInLine() + rc.getStart().getText().length(),
                        "'cancel' button is not supported in stateless forms", DiagnosticsCodeRegistry.BUTTON_CANCEL_IN_STATELESS_FORM.code()));
            }
            validateResetAndCancelButton(rc, buttonNames, diagnostics);
        }
        for (CustomButtonContext cb : ctx.customButton()) {
            validateCustomButton(cb, buttonNames, diagnostics, formSymbol, appSymbolTable, documentURI);
        }
    }

    private static void validateSubmitButton(SubmitContext ctx, Set<String> buttonNames,
                                              List<Diagnostic> diagnostics) {
        IdentifierContext identCtx = ctx.identifier();
        if (identCtx != null) {
            validateButtonName(identCtx, buttonNames, diagnostics);
        }
        validateButtonTypePresent(identCtx, ctx.submitType().isEmpty(), diagnostics);
        List<FieldDisplayNameContext> displayNames = ctx.fieldDisplayName();
        if (!displayNames.isEmpty()) {
            validateButtonDisplayName(displayNames.get(0), diagnostics);
        }
    }

    private static void validateButtonTypePresent(IdentifierContext identCtx, boolean typeMissing,
                                                  List<Diagnostic> diagnostics) {
        if (!typeMissing || identCtx == null) {
            return;
        }
        int line  = identCtx.getStart().getLine() - 1;
        int start = identCtx.getStart().getCharPositionInLine();
        int end   = start + identCtx.getText().length();
        diagnostics.add(createDiagnostic(line, start, end,
                "Type is missing for button '" + identCtx.getText()
                + "'. Use type = submit, reset, cancel or button.",
                DiagnosticsCodeRegistry.BUTTON_TYPE_MISSING.code()));
    }

    private static void validateStatelessSubmitButton(StatelessSubmitContext ctx, Set<String> buttonNames,
                                                       List<Diagnostic> diagnostics,
                                                       FormSymbol formSymbol, AppSymbolTable appSymbolTable,
                                                       URI documentURI) {
        IdentifierContext identCtx = ctx.identifier();
        if (identCtx != null) {
            validateButtonName(identCtx, buttonNames, diagnostics);
        }
        validateButtonTypePresent(identCtx, ctx.submitType().isEmpty(), diagnostics);
        List<FieldDisplayNameContext> displayNames = ctx.fieldDisplayName();
        if (!displayNames.isEmpty()) {
            validateButtonDisplayName(displayNames.get(0), diagnostics);
        }
        validateOnClickScript(ctx.onClick(), formSymbol, appSymbolTable, diagnostics, documentURI);
    }

    private static void validateResetAndCancelButton(ResetAndCancelContext ctx, Set<String> buttonNames,
                                                      List<Diagnostic> diagnostics) {
        IdentifierContext identCtx = ctx.identifier();
        if (identCtx != null) {
            validateButtonName(identCtx, buttonNames, diagnostics);
        }
        List<FieldDisplayNameContext> displayNames = ctx.fieldDisplayName();
        if (!displayNames.isEmpty()) {
            validateButtonDisplayName(displayNames.get(0), diagnostics);
        }
    }

    private static void validateCustomButton(CustomButtonContext ctx, Set<String> buttonNames,
                                              List<Diagnostic> diagnostics,
                                              FormSymbol formSymbol, AppSymbolTable appSymbolTable,
                                              URI documentURI) {
        IdentifierContext identCtx = ctx.butName;
        if (identCtx != null) {
            validateButtonName(identCtx, buttonNames, diagnostics);
        }
        List<FieldDisplayNameContext> displayNames = ctx.fieldDisplayName();
        if (!displayNames.isEmpty()) {
            validateButtonDisplayName(displayNames.get(0), diagnostics);
        }
        validateOnClickScript(ctx.onClick(), formSymbol, appSymbolTable, diagnostics, documentURI);
    }

    private static void validateOnClickScript(OnClickContext onClickCtx,
                                               FormSymbol formSymbol, AppSymbolTable appSymbolTable,
                                               List<Diagnostic> diagnostics, URI documentURI) {
        if (onClickCtx == null || onClickCtx.workflow() == null) {
            return;
        }
        WorkflowScriptValidator.validateDelugeScript(onClickCtx.workflow(), formSymbol, appSymbolTable,
                WorkflowType.ON_CLICK, diagnostics, documentURI);
    }

    private static boolean isCancelType(ResetAndCancelContext rc) {
        for (ResetAndCancelTypeContext t : rc.resetAndCancelType()) {
            if (t.CANCEL() != null) {
                return true;
            }
        }
        return false;
    }

    private static boolean isResetType(ResetAndCancelContext rc) {
        for (ResetAndCancelTypeContext t : rc.resetAndCancelType()) {
            if (t.RESET() != null) {
                return true;
            }
        }
        return false;
    }

    private static void validateButtonName(IdentifierContext identCtx, Set<String> seenNames,
                                            List<Diagnostic> diagnostics) {
        String name     = identCtx.getText();
        int line        = identCtx.getStart().getLine() - 1;
        int startIndex  = identCtx.getStart().getCharPositionInLine();
        int endIndex    = startIndex + name.length();

        if (name.length() > MAX_NAME_LENGTH) {
            diagnostics.add(createDiagnostic(line, startIndex, endIndex,
                    "Button name must not exceed " + MAX_NAME_LENGTH + " characters", DiagnosticsCodeRegistry.BUTTON_NAME_INVALID.code()));
            return;
        }
        if (!VALID_IDENTIFIER.matcher(name).matches()) {
            diagnostics.add(createDiagnostic(line, startIndex, endIndex,
                    "Button name '" + name + "' must start with a letter and contain only letters, digits, or underscores", DiagnosticsCodeRegistry.BUTTON_NAME_INVALID.code()));
            return;
        }
        if (!seenNames.add(name.toLowerCase())) {
            diagnostics.add(createDiagnostic(line, startIndex, endIndex,
                    "Duplicate button name '" + name + "'", DiagnosticsCodeRegistry.BUTTON_NAME_DUPLICATE.code()));
        }
    }

    private static void validateButtonDisplayName(FieldDisplayNameContext ctx,
                                                   List<Diagnostic> diagnostics) {

        org.antlr.v4.runtime.tree.TerminalNode dn = ctx.DOUBLE_QOUTE_CONSTANT();
        if (dn == null) {
            return;
        }
        String raw     = dn.getText();
        String content = stripQuotes(raw);
        int line       = dn.getSymbol().getLine() - 1;
        int start      = dn.getSymbol().getCharPositionInLine();
        int end        = start + raw.length();

        if (content.trim().isEmpty()) {
            diagnostics.add(createDiagnostic(line, start, end,
                    "Button displayname must not be empty", DiagnosticsCodeRegistry.BUTTON_DISPLAY_NAME_EMPTY.code()));
        } else if (content.length() > MAX_NAME_LENGTH) {
            diagnostics.add(createDiagnostic(line, start, end,
                    "Button displayname must not exceed " + MAX_NAME_LENGTH + " characters", DiagnosticsCodeRegistry.BUTTON_DISPLAY_NAME_TOO_LONG.code()));
        }
    }

    private static String stripQuotes(String value) {
        if (value != null && value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2) {
            return value.substring(1, value.length() - 1);
        }
        return value == null ? "" : value;
    }

    private static Diagnostic createDiagnostic(int startLine, int startIndex, int endIndex,
                                                String message, String code) {
        Diagnostic diagnostic = new Diagnostic(
                new Range(new Position(startLine, startIndex), new Position(startLine, endIndex)),
                message);
        diagnostic.setSeverity(DiagnosticSeverity.Error);
        diagnostic.setCode(code);
        return diagnostic;
    }
}
