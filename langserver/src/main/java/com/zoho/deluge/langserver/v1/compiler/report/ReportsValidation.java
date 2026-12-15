package com.zoho.deluge.langserver.v1.compiler.report;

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

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable;
import com.zoho.deluge.langserver.v1.validator.ExpressionValidator;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ComponentNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormAttributeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.NewreportContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ReportBasedOnContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ReportContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ReportDisplayNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ReportPropertiesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewColNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewColumnDefContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewColumnNameContext;

public final class ReportsValidation {

    private static final int MAX_NAME_LENGTH        = 50;
    private static final int MAX_DISPLAY_NAME_LENGTH = 255;

    private static final Pattern VALID_LINK_NAME =
            Pattern.compile("^[a-zA-Z]([a-zA-Z0-9_]*[a-zA-Z0-9])?$");

    private static final Set<String> VALID_REPORT_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("pivotchart", "pivottable")));

    private static final Set<String> VALID_LEGEND_POSITIONS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("top", "bottom", "left", "right", "none")));

    private static final int LAYOUT_MIN = 1;
    private static final int LAYOUT_MAX = 7;

    private static final Set<String> VALID_REPORT_PROPERTY_KEYS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "type", "legend", "layout",
                    "recordsdisplayed",
                    "allowexport", "allowdrilldownandviewunderlyingdata", "showziainsights",
                    "zrreportid", "zrreportname"
            )));

    private static final Set<String> BOOLEAN_PROPERTY_KEYS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "allowexport", "allowdrilldownandviewunderlyingdata", "showziainsights")));

    private ReportsValidation() {}

    public static void validateReport(ReportContext ctx, List<Diagnostic> diagnostics,
                                      FileContentsTracker fileContentsTracker, URI documentURI) {
        validateReportLinkName(ctx.name, diagnostics);
        validateReportDisplayNames(ctx.reportDisplayName(), diagnostics);
        validateReportBasedOn(ctx.reportBasedOn(), fileContentsTracker, diagnostics, documentURI);
        for (ReportPropertiesContext props : ctx.reportProperties()) {
            validateReportProperties(props, diagnostics);
        }
        validateTopLevelAttributeRules(ctx.attributeRule(), diagnostics);
        ViewValidation.validateViewLinkNameDuplicate(ctx.name, fileContentsTracker, diagnostics, documentURI);
        ViewValidation.validateFileNameMatchesLinkName(ctx.name, diagnostics, documentURI);

        if (fileContentsTracker != null && ctx.name != null && !ctx.reportBasedOn().isEmpty()) {
            String reportName = stripQuotes(ctx.name.getText());
            String formName   = ctx.reportBasedOn().get(0).identifier().getText();
            fileContentsTracker.getSymbolTable().addViewNameForForm(formName, reportName, documentURI);
            ViewValidation.validateCustomLayout(ctx.reportCustomLayout, formName,
                    fileContentsTracker, diagnostics, documentURI);
        }
    }

    public static void validateNewReport(NewreportContext ctx, List<Diagnostic> diagnostics,
                                         FileContentsTracker fileContentsTracker, URI documentURI) {
        validateReportLinkName(ctx.reportname, diagnostics);
        validateSingleDisplayName(ctx.reportDisplayName(), diagnostics);
        validateNewReportBasedOnView(ctx.viewLinkname, fileContentsTracker, diagnostics, documentURI);
        validateNewReportFromForm(ctx.formnme, fileContentsTracker, diagnostics, documentURI);
        if (ctx.reportProperties() != null) {
            validateReportProperties(ctx.reportProperties(), diagnostics);
        }
        ViewValidation.validateViewLinkNameDuplicate(ctx.reportname, fileContentsTracker, diagnostics, documentURI);
        ViewValidation.validateFileNameMatchesLinkName(ctx.reportname, diagnostics, documentURI);

        if (fileContentsTracker != null && ctx.reportname != null && ctx.formnme != null) {
            String reportName = stripQuotes(ctx.reportname.getText());
            String formName   = stripQuotes(ctx.formnme.getText());
            fileContentsTracker.getSymbolTable().addViewNameForForm(formName, reportName, documentURI);
            validateNewReportColumns(ctx.coldef, formName, fileContentsTracker, diagnostics, documentURI);
        }
    }

    private static void validateNewReportColumns(List<ViewColumnDefContext> colDefs,
                                                  String formName,
                                                  FileContentsTracker fileContentsTracker,
                                                  List<Diagnostic> diagnostics,
                                                  URI documentURI) {
        if (colDefs == null || colDefs.isEmpty() || formName == null) {
            return;
        }
        Set<String> formFields = fileContentsTracker != null
                ? fileContentsTracker.getSymbolTable().getFormFieldsInApp(formName, documentURI)
                : null;
        if (formFields == null) {
            return;
        }
        for (ViewColumnDefContext colDef : colDefs) {
            if (colDef.colName == null) {
                continue;
            }
            List<ViewColNameContext> parts = colDef.colName.viewColName();
            if (parts == null || parts.isEmpty()) {
                continue;
            }

            ViewColNameContext firstPart = parts.get(0);
            String fieldName = null;
            if (firstPart.identifier() != null) {
                fieldName = firstPart.identifier().getText();
            } else if (firstPart.DOUBLE_QOUTE_CONSTANT() != null) {
                String raw = firstPart.DOUBLE_QOUTE_CONSTANT().getText();
                fieldName = raw.length() >= 2 ? raw.substring(1, raw.length() - 1) : raw;
            }
            if (fieldName == null || fieldName.isEmpty()) {
                continue;
            }
            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName, fieldName);
            if (!formFields.contains(fieldName)
                    && !ExpressionValidator.isCreatorSystemField(fieldName)) {
                int sl = firstPart.getStart().getLine() - 1;
                int si = firstPart.getStart().getCharPositionInLine();
                int ei = firstPart.getStop().getCharPositionInLine()
                        + firstPart.getStop().getText().length();
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Field '" + fieldName + "' does not exist in form '" + formName + "'",
                        DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code()));
            }
        }
    }

    private static void validateReportLinkName(ComponentNameContext nameCtx,
                                                List<Diagnostic> diagnostics) {
        if (nameCtx == null) {
            return;
        }
        String raw = nameCtx.getText();

        if (raw.length() >= 2 && raw.charAt(0) == '"' && raw.charAt(raw.length() - 1) == '"') {
            raw = raw.substring(1, raw.length() - 1);
        }
        raw = raw.trim();

        int startLine  = nameCtx.getStart().getLine() - 1;
        int startIndex = nameCtx.getStart().getCharPositionInLine();
        int endIndex   = startIndex + nameCtx.getText().length();

        if (raw.isEmpty()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Report link name must not be empty", DiagnosticsCodeRegistry.REPORT_LINK_NAME_EMPTY.code()));
            return;
        }
        if (!VALID_LINK_NAME.matcher(raw).matches()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Report link name '" + raw + "' is invalid. "
                            + "It must start with a letter and contain only letters, digits, or underscores.",
                    DiagnosticsCodeRegistry.REPORT_LINK_NAME_INVALID.code()));
        }
        if (raw.length() > MAX_NAME_LENGTH) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Report link name must not exceed " + MAX_NAME_LENGTH + " characters", DiagnosticsCodeRegistry.REPORT_LINK_NAME_TOO_LONG.code()));
        }
    }

    private static void validateReportDisplayNames(List<ReportDisplayNameContext> ctxList,
                                                    List<Diagnostic> diagnostics) {
        for (ReportDisplayNameContext ctx : ctxList) {
            validateSingleDisplayName(ctx, diagnostics);
        }
    }

    private static void validateSingleDisplayName(ReportDisplayNameContext ctx,
                                                   List<Diagnostic> diagnostics) {
        if (ctx == null || ctx.DOUBLE_QOUTE_CONSTANT() == null) {
            return;
        }
        String raw = ctx.DOUBLE_QOUTE_CONSTANT().getText();

        String value = raw.length() >= 2 ? raw.substring(1, raw.length() - 1) : raw;

        int startLine  = ctx.DOUBLE_QOUTE_CONSTANT().getSymbol().getLine() - 1;
        int startIndex = ctx.DOUBLE_QOUTE_CONSTANT().getSymbol().getCharPositionInLine();
        int endIndex   = startIndex + raw.length();

        if (value.trim().isEmpty()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Report display name must not be empty", DiagnosticsCodeRegistry.REPORT_DISPLAY_NAME_EMPTY.code()));
            return;
        }
        if (value.length() > MAX_DISPLAY_NAME_LENGTH) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Report display name must not exceed " + MAX_DISPLAY_NAME_LENGTH + " characters",
                    DiagnosticsCodeRegistry.REPORT_DISPLAY_NAME_TOO_LONG.code()));
        }
    }

    private static void validateReportBasedOn(List<ReportBasedOnContext> ctxList,
                                               FileContentsTracker fileContentsTracker,
                                               List<Diagnostic> diagnostics, URI documentURI) {
        for (ReportBasedOnContext ctx : ctxList) {
            if (ctx.identifier() == null) {
                continue;
            }
            IdentifierContext idCtx = ctx.identifier();
            String formName = idCtx.getText();
            int startLine  = idCtx.getStart().getLine() - 1;
            int startIndex = idCtx.getStart().getCharPositionInLine();
            int endIndex   = startIndex + formName.length();

            if (fileContentsTracker != null) {
                fileContentsTracker.getSymbolTable().recordFormReference(documentURI, formName);
            }
            if (fileContentsTracker != null && fileContentsTracker.isWorkspaceLoaded()) {
                WorkspaceSymbolTable st = fileContentsTracker.getSymbolTable();
                boolean formFound = st.formExists(null, formName)
                        || st.getURIForFormNameInApp(formName, documentURI) != null
                        || formExistsInSymbolTable(fileContentsTracker, formName, documentURI);
                if (!formFound) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "Form '" + formName + "' does not exist in the application", DiagnosticsCodeRegistry.REPORT_BASE_FORM_NOT_FOUND.code()));
                }
            }
        }
    }

    private static final String AUTOVIEW_PREFIX = "Autoview_";

    private static void validateNewReportBasedOnView(ComponentNameContext viewCtx,
                                                      FileContentsTracker fileContentsTracker,
                                                      List<Diagnostic> diagnostics, URI documentURI) {
        if (viewCtx == null) {
            return;
        }
        String viewName = stripQuotes(viewCtx.getText());

        if (viewName.startsWith(AUTOVIEW_PREFIX)) {
            return;
        }

        int startLine  = viewCtx.getStart().getLine() - 1;
        int startIndex = viewCtx.getStart().getCharPositionInLine();
        int endIndex   = startIndex + viewCtx.getText().length();

        if (fileContentsTracker != null) {

            fileContentsTracker.getSymbolTable().recordViewReference(documentURI, null, viewName);
            fileContentsTracker.getSymbolTable().recordFormReference(documentURI, viewName);
        }
        if (fileContentsTracker != null && fileContentsTracker.isWorkspaceLoaded()) {
            WorkspaceSymbolTable st = fileContentsTracker.getSymbolTable();
            boolean found = st.formExists(null, viewName)
                    || st.getURIForFormNameInApp(viewName, documentURI) != null;
            if (!found) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "View '" + viewName + "' does not exist in the application", DiagnosticsCodeRegistry.REPORT_VIEW_NOT_FOUND.code()));
            }
        }
    }

    private static void validateNewReportFromForm(ComponentNameContext formCtx,
                                                   FileContentsTracker fileContentsTracker,
                                                   List<Diagnostic> diagnostics, URI documentURI) {
        if (formCtx == null) {
            return;
        }
        String formName = stripQuotes(formCtx.getText());
        int startLine  = formCtx.getStart().getLine() - 1;
        int startIndex = formCtx.getStart().getCharPositionInLine();
        int endIndex   = startIndex + formCtx.getText().length();

        if (fileContentsTracker != null) {
            fileContentsTracker.getSymbolTable().recordFormReference(documentURI, formName);
        }
        if (fileContentsTracker != null && fileContentsTracker.isWorkspaceLoaded()) {
            WorkspaceSymbolTable st = fileContentsTracker.getSymbolTable();
            boolean found = st.formExists(null, formName)
                    || st.getURIForFormNameInApp(formName, documentURI) != null
                    || formExistsInSymbolTable(fileContentsTracker, formName, documentURI);
            if (!found) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Form '" + formName + "' does not exist in the application", DiagnosticsCodeRegistry.REPORT_SOURCE_FORM_NOT_FOUND.code()));
            }
        }
    }

    private static void validateReportProperties(ReportPropertiesContext ctx,
                                                  List<Diagnostic> diagnostics) {
        for (FormAttributeContext fa : ctx.formAttribute()) {
            for (AttributeRuleContext ar : fa.attributeRule()) {
                validateReportPropertyRule(ar, diagnostics);
            }
        }
    }

    private static void validateReportPropertyRule(AttributeRuleContext ar,
                                                    List<Diagnostic> diagnostics) {
        List<IdentifierContext> ids = ar.identifier();
        if (ids.isEmpty()) {
            return;
        }

        String key = buildReportPropertyKey(ids);
        int keyLine  = ar.getStart().getLine() - 1;
        int keyStart = ar.getStart().getCharPositionInLine();

        IdentifierContext lastId = ids.get(ids.size() - 1);
        int keyEnd   = lastId.getStop().getCharPositionInLine() + lastId.getText().length();

        if (!VALID_REPORT_PROPERTY_KEYS.contains(key)) {
            diagnostics.add(createDiagnostic(keyLine, keyStart, keyEnd,
                    "'" + key + "' is not a supported report property. Supported: "
                            + String.join(", ", VALID_REPORT_PROPERTY_KEYS.stream()
                                    .sorted().toArray(String[]::new)),
                    DiagnosticsCodeRegistry.REPORT_PROPERTY_UNSUPPORTED.code()));
            return;
        }

        if (ar.labCon == null) {
            return;
        }
        String value = ar.labCon.getText().trim();
        int valLine  = ar.labCon.getStart().getLine() - 1;
        int valStart = ar.labCon.getStart().getCharPositionInLine();
        int valEnd   = ar.labCon.getStop().getCharPositionInLine()
                + ar.labCon.getStop().getText().length();

        switch (key) {
            case "type":
                if (!VALID_REPORT_TYPES.contains(value.toLowerCase())) {
                    diagnostics.add(createDiagnostic(valLine, valStart, valEnd,
                            "Invalid report type '" + value + "'. Valid values: pivotchart, pivottable",
                            DiagnosticsCodeRegistry.REPORT_PROPERTY_VALUE_INVALID.code()));
                }
                break;

            case "legend":
                if (!VALID_LEGEND_POSITIONS.contains(value.toLowerCase())) {
                    diagnostics.add(createDiagnostic(valLine, valStart, valEnd,
                            "Invalid legend position '" + value + "'. Valid values: "
                                    + String.join(", ", VALID_LEGEND_POSITIONS.stream()
                                            .sorted().toArray(String[]::new)),
                            DiagnosticsCodeRegistry.REPORT_PROPERTY_VALUE_INVALID.code()));
                }
                break;

            case "layout":
                try {
                    int layout = Integer.parseInt(value);
                    if (layout < LAYOUT_MIN || layout > LAYOUT_MAX) {
                        diagnostics.add(createDiagnostic(valLine, valStart, valEnd,
                                "Invalid layout value '" + value + "'. Must be between "
                                        + LAYOUT_MIN + " and " + LAYOUT_MAX, DiagnosticsCodeRegistry.REPORT_PROPERTY_VALUE_INVALID.code()));
                    }
                } catch (NumberFormatException e) {
                    diagnostics.add(createDiagnostic(valLine, valStart, valEnd,
                            "Layout value must be an integer between " + LAYOUT_MIN + " and " + LAYOUT_MAX,
                            DiagnosticsCodeRegistry.REPORT_PROPERTY_VALUE_INVALID.code()));
                }
                break;

            case "recordsdisplayed":

                break;

            default:
                if (BOOLEAN_PROPERTY_KEYS.contains(key)) {
                    if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
                        diagnostics.add(createDiagnostic(valLine, valStart, valEnd,
                                "'" + key + "' expects a boolean value (true/false)", DiagnosticsCodeRegistry.REPORT_PROPERTY_VALUE_INVALID.code()));
                    }
                }

                break;
        }
    }

    private static void validateTopLevelAttributeRules(List<AttributeRuleContext> rules,
                                                        List<Diagnostic> diagnostics) {
        for (AttributeRuleContext ar : rules) {
            List<IdentifierContext> ids = ar.identifier();
            if (ids.isEmpty()) {
                continue;
            }
            String key = ids.get(0).getText().toLowerCase();

            if (!"displayname".equals(key)) {
                int startLine  = ar.getStart().getLine() - 1;
                int startIndex = ar.getStart().getCharPositionInLine();
                int endIndex   = startIndex + ids.get(0).getText().length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Attribute '" + key + "' is not supported at the report level", DiagnosticsCodeRegistry.REPORT_PROPERTY_UNSUPPORTED.code()));
            }
        }
    }

    private static String buildReportPropertyKey(List<IdentifierContext> ids) {
        StringBuilder sb = new StringBuilder();
        for (IdentifierContext id : ids) {
            sb.append(id.getText().toLowerCase());
        }
        return sb.toString();
    }

    private static String stripQuotes(String text) {
        if (text != null && text.length() >= 2
                && text.charAt(0) == '"' && text.charAt(text.length() - 1) == '"') {
            return text.substring(1, text.length() - 1);
        }
        return text != null ? text : "";
    }

    private static boolean formExistsInSymbolTable(FileContentsTracker fileContentsTracker,
                                                    String formName, URI documentURI) {
        var symbolTable = fileContentsTracker.getSymbolTable();
        if (symbolTable == null || !symbolTable.isLoaded()) {
            return false;
        }
        var appTable = symbolTable.getAppForDocument(documentURI);
        if (appTable != null && appTable.getForm(formName) != null) {
            return true;
        }
        return symbolTable.resolveForm(null, formName) != null;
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
