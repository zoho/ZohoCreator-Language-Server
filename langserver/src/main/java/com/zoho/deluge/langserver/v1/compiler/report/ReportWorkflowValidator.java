package com.zoho.deluge.langserver.v1.compiler.report;

import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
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
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;

public final class ReportWorkflowValidator {

    private static final Pattern VALID_LINK_NAME =
            Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]*$");
    private static final int MAX_LINK_NAME_LENGTH = 50;

    private static final Set<String> VALID_STATUSES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("active", "inactive")));

    private ReportWorkflowValidator() {}

    public static void validate(AppWorkFlowContext ctx,
                                AppSymbolTable appSymbolTable,
                                List<Diagnostic> diagnostics,
                                URI documentURI) {
        validateLinkNameMatchesFileName(ctx, documentURI, diagnostics);
        validateIsReferenced(ctx, appSymbolTable, diagnostics, documentURI);
        if (!isFunctionsType(ctx)) {
            return;
        }
        validateFormAttribute(ctx, appSymbolTable, diagnostics, documentURI);
        validateButtonAttribute(ctx, diagnostics);
        validateStatusAttribute(ctx, diagnostics);
    }

    private static void validateLinkNameMatchesFileName(AppWorkFlowContext ctx,
                                                         URI documentURI,
                                                         List<Diagnostic> diagnostics) {
        if (ctx == null || ctx.linkName == null || documentURI == null) {
            return;
        }
        String path = documentURI.getPath();
        if (path == null || !path.toLowerCase(java.util.Locale.ROOT)
                .contains(CreatorApplicationDirectorySchema.segment(CreatorApplicationDirectorySchema.REPORT_BUTTON_WORKFLOWS_DIR))) {
            return;
        }
        int lastSlash = path.lastIndexOf('/');
        if (lastSlash < 0 || !path.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
            return;
        }
        String fileName = path.substring(lastSlash + 1, path.length() - 3);
        String linkName = ctx.linkName.getText().trim();
        if (!fileName.equalsIgnoreCase(linkName)) {
            int startLine  = ctx.linkName.getStart().getLine() - 1;
            int startIndex = ctx.linkName.getStart().getCharPositionInLine();
            int endIndex   = startIndex + linkName.length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Link name '" + linkName + "' must match the file name '" + fileName + "'",
                    DiagnosticsCodeRegistry.REPORT_WORKFLOW_LINK_NAME_MISMATCH.code()));
        }
    }

    private static void validateIsReferenced(AppWorkFlowContext ctx,
                                              AppSymbolTable appSymbolTable,
                                              List<Diagnostic> diagnostics,
                                              URI documentURI) {
        if (appSymbolTable == null || !appSymbolTable.isReportWorkflowScanDone()) {
            return;
        }
        if (ctx.linkName == null) {
            return;
        }
        String linkName = ctx.linkName.getText();

        if (!appSymbolTable.hasReportWorkflow(linkName)) {
            return;
        }

        appSymbolTable.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.REPORT_WORKFLOW, documentURI, linkName);
        if (!appSymbolTable.isReportWorkflowReferenced(linkName)) {
            int startLine  = ctx.linkName.getStart().getLine() - 1;
            int startIndex = ctx.linkName.getStart().getCharPositionInLine();
            int endIndex   = startIndex + linkName.length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Report workflow '" + linkName + "' is not referenced by any report. "
                            + "Use 'workflow = " + linkName + "' inside a custom action block of a report.",
                    DiagnosticsCodeRegistry.REPORT_WORKFLOW_UNREFERENCED.code()));
        }
    }

    private static boolean isFunctionsType(AppWorkFlowContext ctx) {
        AttributeRuleContext typeAttr = findAttribute(ctx, "type");
        if (typeAttr == null || typeAttr.labCon == null) {
            return false;
        }
        return "functions".equalsIgnoreCase(typeAttr.labCon.getText().trim());
    }

    private static void validateFormAttribute(AppWorkFlowContext ctx,
                                               AppSymbolTable appSymbolTable,
                                               List<Diagnostic> diagnostics,
                                               URI documentURI) {
        AttributeRuleContext formAttr = findAttribute(ctx, "form");

        if (formAttr == null || formAttr.labCon == null) {
            IdentifierContext anchor = ctx.linkName;
            if (anchor != null) {
                int startLine  = anchor.getStart().getLine() - 1;
                int startIndex = anchor.getStart().getCharPositionInLine();
                int endIndex   = startIndex + anchor.getText().length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Functions-type workflow must declare a 'form' attribute",
                        DiagnosticsCodeRegistry.REPORT_WORKFLOW_FORM_REQUIRED.code()));
            }
            return;
        }

        if (appSymbolTable == null) {
            return;
        }
        String formName = formAttr.labCon.getText().trim();
        if (documentURI != null) {
            appSymbolTable.recordFormReference(documentURI, formName);
        }
        FormSymbol formSymbol = appSymbolTable.getForm(formName);
        if (formSymbol == null) {
            int startLine  = formAttr.labCon.getStart().getLine() - 1;
            int startIndex = formAttr.labCon.getStart().getCharPositionInLine();
            int endIndex   = startIndex + formName.length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Form '" + formName + "' does not exist in this application",
                    DiagnosticsCodeRegistry.REPORT_WORKFLOW_FORM_NOT_FOUND.code()));
        }
    }

    private static void validateButtonAttribute(AppWorkFlowContext ctx,
                                                 List<Diagnostic> diagnostics) {
        AttributeRuleContext buttonAttr = findAttribute(ctx, "button");
        if (buttonAttr == null || buttonAttr.labCon == null) {
            return;
        }
        String raw = buttonAttr.labCon.getText().trim();
        int startLine  = buttonAttr.labCon.getStart().getLine() - 1;
        int startIndex = buttonAttr.labCon.getStart().getCharPositionInLine();
        int endIndex   = startIndex + raw.length();

        String linkName = stripQuotes(raw);
        if (linkName.isEmpty() || !VALID_LINK_NAME.matcher(linkName).matches()
                || linkName.length() > MAX_LINK_NAME_LENGTH) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Button link name '" + linkName + "' is invalid. "
                            + "It must start with a letter, contain only letters, digits, "
                            + "or underscores, and not exceed " + MAX_LINK_NAME_LENGTH + " characters.",
                    DiagnosticsCodeRegistry.REPORT_WORKFLOW_BUTTON_NAME_INVALID.code()));
        }
    }

    private static void validateStatusAttribute(AppWorkFlowContext ctx,
                                                 List<Diagnostic> diagnostics) {
        AttributeRuleContext statusAttr = findAttribute(ctx, "status");
        if (statusAttr == null || statusAttr.labCon == null) {
            return;
        }
        String value = statusAttr.labCon.getText().trim();
        if (!VALID_STATUSES.contains(value.toLowerCase(java.util.Locale.ROOT))) {
            int startLine  = statusAttr.labCon.getStart().getLine() - 1;
            int startIndex = statusAttr.labCon.getStart().getCharPositionInLine();
            int endIndex   = startIndex + value.length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Invalid status '" + value + "'. Expected 'active' or 'inactive'",
                    DiagnosticsCodeRegistry.REPORT_WORKFLOW_STATUS_INVALID.code()));
        }
    }

    private static AttributeRuleContext findAttribute(AppWorkFlowContext ctx, String keyName) {
        if (ctx == null || ctx.props == null) {
            return null;
        }
        for (AttributeRuleContext attr : ctx.props) {
            List<IdentifierContext> keys = attr.identifier();
            if (keys != null && !keys.isEmpty()
                    && keyName.equalsIgnoreCase(keys.get(0).getText())) {
                return attr;
            }
        }
        return null;
    }

    private static String stripQuotes(String text) {
        if (text != null && text.length() >= 2
                && text.charAt(0) == '"' && text.charAt(text.length() - 1) == '"') {
            return text.substring(1, text.length() - 1);
        }
        return text != null ? text : "";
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
