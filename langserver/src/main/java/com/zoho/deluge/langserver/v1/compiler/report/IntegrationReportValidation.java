package com.zoho.deluge.langserver.v1.compiler.report;

import java.net.URI;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewActionTypesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewPermissionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewTypeContext;

public final class IntegrationReportValidation {

    private static final Set<String> SUPPORTED_TYPES = Set.of("list", "summary", "custom");

    private IntegrationReportValidation() {
    }

    static FormSymbol integrationForm(String formName, FileContentsTracker tracker, URI documentURI) {
        if (formName == null || tracker == null || tracker.getSymbolTable() == null) {
            return null;
        }
        AppSymbolTable app = tracker.getSymbolTable().getAppForDocument(documentURI);
        if (app == null) {
            return null;
        }
        app.recordFormReference(documentURI, formName);
        FormSymbol form = app.getForm(formName);
        return form != null && form.isIntegration() ? form : null;
    }

    static void validateReport(ParserRuleContext nameCtx, String viewType, String formName,
                               DelugeV1ApplicationParser.ViewDisplaydetailsContext dispDet,
                               ParserRuleContext filter, ParserRuleContext sortBy, ParserRuleContext groupBy,
                               List<? extends ParserRuleContext> conditionalFormats, boolean hasCustomAction,
                               List<DeviceSpecificViewTypeContext> viewSettings, String displayName,
                               FileContentsTracker tracker, URI documentURI, List<Diagnostic> diagnostics) {
        FormSymbol form = integrationForm(formName, tracker, documentURI);
        if (form == null || nameCtx == null) {
            return;
        }
        String report = displayName != null ? displayName : stripQuotes(nameCtx.getText());
        Token nameTok = nameCtx.getStart();
        int nameLen = nameCtx.getText().length();
        String type = viewType != null ? viewType.toLowerCase() : null;
        if (type != null && !SUPPORTED_TYPES.contains(type)) {
            diagnostics.add(diagnostic(nameTok, nameLen,
                    "'" + type + "' view type not supported for third party report '" + report
                            + "'. A report on integration form '" + formName + "' is a list, summary or custom report",
                    DiagnosticsCodeRegistry.INTEG_REPORT_VIEW_TYPE.code()));
        }
        validateReportCount(form, nameTok, nameLen, tracker, documentURI, diagnostics);
        if ((dispDet != null && dispDet.nme != null && dispDet.nme.criteria() != null) || filter != null) {
            ParserRuleContext at = filter != null ? filter : dispDet.nme.criteria();
            diagnostics.add(diagnostic(at.getStart(), at.getStart().getText().length(),
                    "Filters / Criteria in third party report '" + report + "' is not supported.",
                    DiagnosticsCodeRegistry.INTEG_REPORT_FILTER.code()));
        }
        if (sortBy != null || groupBy != null) {
            ParserRuleContext at = sortBy != null ? sortBy : groupBy;
            diagnostics.add(diagnostic(at.getStart(), at.getStart().getText().length(),
                    "Grouping / Sorting in third party report '" + report + "' is not supported.",
                    DiagnosticsCodeRegistry.INTEG_REPORT_GROUP_SORT.code()));
        }
        if (conditionalFormats != null && !conditionalFormats.isEmpty()) {
            ParserRuleContext at = conditionalFormats.get(0);
            diagnostics.add(diagnostic(at.getStart(), at.getStart().getText().length(),
                    "Conditional formatting in third party report '" + report + "' is not supported.",
                    DiagnosticsCodeRegistry.INTEG_REPORT_CONDITIONAL_FORMATTING.code()));
        }
        if (hasCustomAction) {
            diagnostics.add(diagnostic(nameTok, nameLen,
                    "Custom action in third party report '" + report + "' is not supported.",
                    DiagnosticsCodeRegistry.INTEG_REPORT_CUSTOM_ACTION.code()));
        }
        validateActions(viewSettings, report, diagnostics);
    }

    public static void validateDeviceReport(String formName, String report, List<DeviceSpecificViewTypeContext> viewSettings,
                                            FileContentsTracker tracker, URI documentURI, List<Diagnostic> diagnostics) {
        if (integrationForm(formName, tracker, documentURI) != null) {
            validateActions(viewSettings, report, diagnostics);
        }
    }

    private static void validateReportCount(FormSymbol form, Token nameTok, int nameLen, FileContentsTracker tracker,
                                            URI documentURI, List<Diagnostic> diagnostics) {
        AppSymbolTable app = tracker.getSymbolTable().getAppForDocument(documentURI);
        app.recordViewReference(documentURI, null, SymbolReferenceIndex.ANY);
        Set<URI> reports = new HashSet<>();
        for (String view : form.getViewNames()) {
            URI uri = form.getViewUri(view);
            if (uri != null) {
                reports.add(uri);
            }
        }
        reports.add(documentURI);
        if (reports.size() > 1) {
            String display = form.getDisplayName() != null ? form.getDisplayName() : form.getLinkName();
            diagnostics.add(diagnostic(nameTok, nameLen,
                    "Third party form '" + display + "' can have only one report.",
                    DiagnosticsCodeRegistry.INTEG_REPORT_COUNT_EXCEEDED.code()));
        }
    }

    private static void validateActions(List<DeviceSpecificViewTypeContext> viewSettings, String report,
                                        List<Diagnostic> diagnostics) {
        if (viewSettings == null) {
            return;
        }
        for (DeviceSpecificViewTypeContext vs : viewSettings) {
            boolean quickView = vs.viewType == null || vs.viewType.getType() != DelugeV1ApplicationParser.DETAIL_VIEW_TEXT;
            if (vs.menu != null) {
                if (!quickView && vs.menu.deviceSpecificViewMenuHeader() != null) {
                    check(vs.menu.deviceSpecificViewMenuHeader().deviceSpecificViewPermission(), false, report, diagnostics);
                }
                if (quickView && vs.menu.deviceSpecificViewMenuRecord() != null) {
                    check(vs.menu.deviceSpecificViewMenuRecord().deviceSpecificViewPermission(), false, report, diagnostics);
                }
            }
            if (quickView && vs.actions != null) {
                for (DeviceSpecificViewActionTypesContext actionType : vs.actions.deviceSpecificViewActionTypes()) {
                    check(actionType.permissions, true, report, diagnostics);
                }
            }
        }
    }

    private static void check(List<DeviceSpecificViewPermissionContext> actions, boolean allowViewRecord, String report,
                              List<Diagnostic> diagnostics) {
        if (actions == null) {
            return;
        }
        for (DeviceSpecificViewPermissionContext action : actions) {
            String name = action.getText().replaceAll("\\s+", "");
            String lower = name.toLowerCase();
            if ("edit".equals(lower) || (allowViewRecord && "viewrecord".equals(lower))) {
                continue;
            }
            diagnostics.add(diagnostic(action.getStart(), action.getText().length(),
                    "'" + stripQuotes(name) + "' action in third party report '" + report + "' is not supported. "
                            + (allowViewRecord ? "Click actions of an integration report are Edit or View Record"
                                    : "Only Edit is supported here"),
                    DiagnosticsCodeRegistry.INTEG_REPORT_ACTION.code()));
        }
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
