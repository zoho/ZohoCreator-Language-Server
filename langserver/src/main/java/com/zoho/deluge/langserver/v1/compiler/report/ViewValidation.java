package com.zoho.deluge.langserver.v1.compiler.report;

import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import com.zoho.deluge.langserver.v1.compiler.CreatorApplicationAnalyzer;
import com.zoho.deluge.langserver.v1.compiler.CriteriaValidator;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.LinkNameMap;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.io.File;
import java.net.URI;
import java.util.ArrayList;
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
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.ReportSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable;
import com.zoho.deluge.langserver.v1.validator.ExpressionValidator;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AllowedViewsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CalendarViewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CharViewDisplayPropContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ChartViewColumnDefContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewActionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewActionTypesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewLayoutBlockMappingContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewLayoutContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewMenuContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewMenuHeaderContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewMenuRecordContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewPermissionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewTypeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ConFormatOptContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ConditionalFormatContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomFilterContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FilterContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.Report_fieldsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewColNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CompositeFieldsDisplayFormatsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ListGridSumViewTypeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewPrintTemplateNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomLayoutContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.LookupDisplayFormatContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.LookupDisplayOptSingleEleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CalendarViewDispPropContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomActionAppWorkflowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomActionConfirmMessageContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomActionFuncContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomlocationContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.EncryptDispFormatContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.EncryptDispTypesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.LabelcontentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ChartViewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ComponentNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.QuickviewTemplatesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DisplayFieldContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.EndDateCalContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FetchFieldContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormAttributeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormPathContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewTemplateNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ListGridSumViewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ReferenceViewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SortColumnContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.StartDateCalContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewColumnDefContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewColumnNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewColumnPropContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewSubMergeFieldsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewCustomActionCompContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewCustomActionsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewDispNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewDisplayNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewDisplaydetailsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewGroupByContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewPermissionsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewPermissionTypesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewSortByContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewSortColumnContext;

public final class ViewValidation {

    private static final int MAX_NAME_LENGTH         = 50;

    private static final int MAX_DISPLAY_NAME_LENGTH = 50;

    private static final Pattern VALID_LINK_NAME =
            Pattern.compile("^[a-zA-Z]([a-zA-Z0-9_]*[a-zA-Z0-9])?$");

    private static final Pattern DECIMAL_LITERAL =
            Pattern.compile("^-?\\d+(\\.\\d+)?$");

    private static final Pattern INTEGER_LITERAL =
            Pattern.compile("^-?\\d+$");

    private static final Set<String> LAYOUT_TYPE_KEYWORDS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("custom", "canvas")));

    private static final Set<String> PRINT_TEMPLATE_SUPPORTED_VIEW_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("list", "spreadsheet")));

    private static final Set<String> VALID_CALENDAR_VIEW_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("calendar", "timeline", "month", "week", "day")));

    private static final Set<String> VALID_ENABLE_VALUES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(

                    "show_as_text",
                    "show_as_decimal_coordinates",
                    "show_as_dms_coordinates",

                    "lastname_firstname",
                    "firstname_lastname",
                    "static_map_plot",
                    "link_to_map"
            )));

    private static final Set<String> VALID_COMPOSITE_SUBFIELDS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(

                    "prefix",
                    "first_name",
                    "last_name",
                    "suffix",

                    "address_line_1",
                    "address_line_2",
                    "district_city",
                    "state_province",
                    "postal_Code",
                    "country",
                    "latitude",
                    "longitude"
            )));

    private static final Set<String> VALID_CONFIRM_MSG_ATTRS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "messageforindividualrecord",
                    "messageformultiplerecords",
                    "confirmbuttontext",
                    "cancelbuttontext"
            )));

    private static final Set<String> CONFIRM_BUTTON_ATTRS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("confirmbuttontext", "cancelbuttontext")));

    private static final int MAX_CONFIRM_BUTTON_LENGTH = 200;

    private static final int MAX_DATABLOCK_TITLE_LENGTH = 200;

    private static final Set<String> VALID_DISPLAY_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("auto", "list", "card")));

    private static final Set<String> VALID_SYSTEM_ACTION_NAMES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "customaction", "add", "edit", "delete", "duplicate",
                    "search", "filter", "group", "export", "print", "import")));

    private static final Set<String> VALID_GESTURE_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "onclick", "ontap", "onlongpress",
                    "onleftswipe", "onrightswipe", "onrightclick")));

    private ViewValidation() {}

    public static final class CustomActionEntry {
        final String name;
        final boolean isMenu;

        public boolean isVisible() {
            return isVisible;
        }

        public String getName() {
            return name;
        }

        public boolean isMenu() {
            return isMenu;
        }

        final boolean isVisible;
        CustomActionEntry(String name, boolean isMenu, boolean isVisible) {
            this.name   = name;
            this.isMenu = isMenu;
            this.isVisible = isVisible;
        }

    }

    public static void validateListGridSumView(ListGridSumViewContext ctx,
                                               List<Diagnostic> diagnostics,
                                               FileContentsTracker fileContentsTracker,
                                               URI documentURI) {
        validateViewLinkName(ctx.name, diagnostics);
        validateViewDisplayName(ctx.viewDisplayName(), diagnostics);
        String formName = resolveFormName(ctx.dispDet);
        validateViewFromForm(ctx.dispDet, formName, fileContentsTracker, diagnostics, documentURI);
        Set<String> viewColNames = buildViewColumnNames(ctx.dispDet);
        validateViewColumns(ctx.dispDet, formName, fileContentsTracker, diagnostics, documentURI);
        validateSortColumns(ctx.srtBy, formName, viewColNames, fileContentsTracker, diagnostics, documentURI);
        validateGroupColumns(ctx.grpBy, formName, viewColNames, fileContentsTracker, diagnostics, documentURI);
        validateCustomOrderLimit(ctx.srtBy, ctx.grpBy, diagnostics);
        Set<String> workflowRefs = new java.util.HashSet<>();
        List<CustomActionEntry> customActions = collectCustomActionNames(ctx.cust, ctx.dispDet, diagnostics, fileContentsTracker, documentURI, workflowRefs);
        syncWorkflowRefs(workflowRefs, fileContentsTracker, documentURI);
        validateCustomLayout(ctx.reportCustomLayout, formName, fileContentsTracker, diagnostics, documentURI);
        java.util.Map<String, List<String>> customLayouts = validateCustomLayoutContent(ctx.reportCustomLayout,
                formName, fileContentsTracker, diagnostics, documentURI);
        validateFilter(ctx.fil, formName, fileContentsTracker, diagnostics, documentURI);
        validateCustomFilterDuplicates(ctx.fil, diagnostics);
        validateConditionalFormat(ctx.conf, formName, viewColNames, fileContentsTracker, diagnostics, documentURI);
        validateRelatedGroups(ctx.rela, formName, fileContentsTracker, diagnostics, documentURI);
        validateViewSettings(ctx.viewSettings, formName, viewColNames, customActions,
                fileContentsTracker, diagnostics, documentURI);
        validateCustomLayoutUsage(ctx.viewSettings, customLayouts, declaredColumnIn(viewColNames),
                formName, fileContentsTracker, diagnostics, documentURI);
        validateLayoutRecordsPerRow(ctx.viewSettings, ctx.viewType != null ? ctx.viewType.getText() : null, diagnostics);
        validateTemplate(ctx.viewTemplateName(), formName, fileContentsTracker, documentURI, diagnostics);
        validatePrintTemplate(ctx.viewPrintTemplateName(), ctx.viewType, formName,
                fileContentsTracker, documentURI, diagnostics);
        if (ctx.dispDet != null && ctx.dispDet.nme != null) {
            CriteriaValidator.validateCriteriaFields(ctx.dispDet.nme.criteria(), formName, fileContentsTracker, diagnostics, documentURI);
        }
        validateViewPermissions(ctx.perm, diagnostics);
        validateFileNameMatchesLinkName(ctx.name, diagnostics, documentURI);
        validateViewLinkNameDuplicate(ctx.name, fileContentsTracker, diagnostics, documentURI);
        cacheViewLinkName(ctx.name, formName, viewColNames, customActions, fileContentsTracker, documentURI);
        cacheCustomLayouts(ctx.name, customLayouts, ctx.viewSettings != null && !ctx.viewSettings.isEmpty(),
                fileContentsTracker, documentURI);
        if (fileContentsTracker != null && ctx.name != null && ctx.viewType != null) {
            ReportSymbol reportSymbol = fileContentsTracker.getSymbolTable()
                    .getReportSymbol(stripQuotes(ctx.name.getText()), documentURI);
            if (reportSymbol != null) {
                reportSymbol.setViewType(ctx.viewType.getText().toLowerCase());
            }
        }
        validateDeviceUiExists(ctx.name, formName, fileContentsTracker, diagnostics, documentURI);
        IntegrationReportValidation.validateReport(ctx.name, ctx.viewType != null ? ctx.viewType.getText() : null,
                formName, ctx.dispDet, ctx.fil, ctx.srtBy, ctx.grpBy, ctx.conf, !customActions.isEmpty(),
                ctx.viewSettings, viewDisplayName(ctx.viewDisplayName()), fileContentsTracker, documentURI, diagnostics);
    }

    private static String viewDisplayName(ViewDisplayNameContext ctx) {
        if (ctx == null || ctx.DOUBLE_QOUTE_CONSTANT() == null) {
            return null;
        }
        return stripQuotes(ctx.DOUBLE_QOUTE_CONSTANT().getText());
    }

    public static void validateCalendarView(CalendarViewContext ctx,
                                            List<Diagnostic> diagnostics,
                                            FileContentsTracker fileContentsTracker,
                                            URI documentURI) {
        validateViewLinkName(ctx.name, diagnostics);
        validateViewDisplayName(ctx.viewDisplayName(), diagnostics);
        String formName = resolveFormName(ctx.dispDet);
        validateViewFromForm(ctx.dispDet, formName, fileContentsTracker, diagnostics, documentURI);
        Set<String> viewColNames = buildViewColumnNames(ctx.dispDet);
        validateViewColumns(ctx.dispDet, formName, fileContentsTracker, diagnostics, documentURI);
        validateSortColumns(ctx.srtBy, formName, viewColNames, fileContentsTracker, diagnostics, documentURI);
        validateGroupColumns(ctx.grpBy, formName, viewColNames, fileContentsTracker, diagnostics, documentURI);
        validateCustomOrderLimit(ctx.srtBy, ctx.grpBy, diagnostics);
        Set<String> workflowRefs = new java.util.HashSet<>();
        List<CustomActionEntry> customActions = collectCustomActionNames(ctx.cust, ctx.dispDet, diagnostics, fileContentsTracker, documentURI, workflowRefs);
        syncWorkflowRefs(workflowRefs, fileContentsTracker, documentURI);
        validateCustomLayout(ctx.reportCustomLayout, formName, fileContentsTracker, diagnostics, documentURI);
        java.util.Map<String, List<String>> customLayouts = validateCustomLayoutContent(ctx.reportCustomLayout,
                formName, fileContentsTracker, diagnostics, documentURI);
        validateFilter(ctx.fil, formName, fileContentsTracker, diagnostics, documentURI);
        validateCustomFilterDuplicates(ctx.fil, diagnostics);
        validateConditionalFormat(ctx.conf, formName, viewColNames, fileContentsTracker, diagnostics, documentURI);
        validateRelatedGroups(ctx.rela, formName, fileContentsTracker, diagnostics, documentURI);
        validateViewSettings(ctx.viewSettings, formName, viewColNames, customActions,
                fileContentsTracker, diagnostics, documentURI);
        validateCustomLayoutUsage(ctx.viewSettings, customLayouts, declaredColumnIn(viewColNames),
                formName, fileContentsTracker, diagnostics, documentURI);
        validateTemplate(ctx.viewTemplateName(), formName, fileContentsTracker, documentURI, diagnostics);
        if (ctx.dispDet != null && ctx.dispDet.nme != null) {
            CriteriaValidator.validateCriteriaFields(ctx.dispDet.nme.criteria(), formName, fileContentsTracker, diagnostics, documentURI);
        }
        validateViewPermissions(ctx.perm, diagnostics);
        validateFileNameMatchesLinkName(ctx.name, diagnostics, documentURI);
        validateViewLinkNameDuplicate(ctx.name, fileContentsTracker, diagnostics, documentURI);
        cacheViewLinkName(ctx.name, formName, viewColNames, customActions, fileContentsTracker, documentURI);
        cacheCustomLayouts(ctx.name, customLayouts, ctx.viewSettings != null && !ctx.viewSettings.isEmpty(),
                fileContentsTracker, documentURI);

        boolean isCalendarViewType = ctx.viewType != null
                && (ctx.viewType.CALENDAR() != null || ctx.viewType.TIMELINE() != null);
        if (isCalendarViewType) {
            validateViewRequiresDateField(ctx.viewType.getStart(), formName,
                    fileContentsTracker, diagnostics, documentURI);
        }

        boolean isCalendarOrTimeline = ctx.viewType != null
                && (ctx.viewType.CALENDAR() != null || ctx.viewType.TIMELINE() != null);
        if (isCalendarOrTimeline && ctx.viewProp != null && ctx.viewProp.calOpt != null) {
            validateCalendarOptions(ctx.viewProp.calOpt, formName, viewColNames,
                    fileContentsTracker, diagnostics, documentURI);
        }

        if (ctx.viewType != null && ctx.name != null && (ctx.viewProp == null || ctx.viewProp.calOpt == null)) {
            String kind = ctx.viewType.getText().toLowerCase();
            String needs = ctx.viewType.KANBAN() != null ? "group by field (display field = …)"
                    : ctx.viewType.MAP_DATATYPE() != null ? "location field"
                    : "start date and display field";
            int sl = ctx.name.getStart().getLine() - 1;
            int si = ctx.name.getStart().getCharPositionInLine();
            diagnostics.add(createDiagnostic(sl, si, si + ctx.name.getText().length(),
                    "The " + kind + " report '" + stripQuotes(ctx.name.getText())
                            + "' does not define its options(...) block (" + needs + ")",
                    DiagnosticsCodeRegistry.VIEW_OPTIONS_MISSING.code()));
        }

        boolean isMap = ctx.viewType != null && ctx.viewType.MAP_DATATYPE() != null;
        if (isMap && ctx.viewProp != null && ctx.viewProp.calOpt != null) {
            validateMapLocation(ctx.viewProp.calOpt.customlocation(), diagnostics);
        }

        boolean isKanban = ctx.viewType != null && ctx.viewType.KANBAN() != null;
        if ((isKanban || isMap) && ctx.viewProp != null && ctx.viewProp.calOpt != null) {
            validateGroupingDisplayField(ctx.viewProp.calOpt, formName, viewColNames,
                    fileContentsTracker, diagnostics, documentURI, isKanban);
        }
        validateDeviceUiExists(ctx.name, formName, fileContentsTracker, diagnostics, documentURI);
        IntegrationReportValidation.validateReport(ctx.name, ctx.viewType != null ? ctx.viewType.getText() : null,
                formName, ctx.dispDet, ctx.fil, ctx.srtBy, ctx.grpBy, ctx.conf, false,
                ctx.viewSettings, viewDisplayName(ctx.viewDisplayName()), fileContentsTracker, documentURI, diagnostics);
    }

    private static void validateGroupingDisplayField(CalendarViewDispPropContext calOpt,
                                                     String formName,
                                                     Set<String> viewColNames,
                                                     FileContentsTracker fileContentsTracker,
                                                     List<Diagnostic> diagnostics,
                                                     URI documentURI,
                                                     boolean isKanban) {
        DisplayFieldContext displayCtx = firstOrNull(calOpt.displayField());
        if (displayCtx == null || displayCtx.identifier() == null) {
            return;
        }
        String displayField = displayCtx.identifier().getText();
        if (displayField == null || displayField.isEmpty()) {
            return;
        }
        int sl = displayCtx.identifier().getStart().getLine() - 1;
        int si = displayCtx.identifier().getStart().getCharPositionInLine();
        int ei = si + displayField.length();

        if (fileContentsTracker != null) {
            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName, displayField);
        }
        Set<String> formFields = fileContentsTracker != null && formName != null
                ? fileContentsTracker.getSymbolTable().getFormFieldsInApp(formName, documentURI)
                : null;
        if (formFields != null && !formFields.contains(displayField)
                && !ExpressionValidator.isCreatorSystemField(displayField)) {
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "Display field '" + displayField + "' does not exist in form '"
                            + formName + "'", DiagnosticsCodeRegistry.VIEW_DISPLAY_FIELD_NOT_IN_FORM.code()));
            return;
        }
        if (viewColNames != null && !viewColNames.isEmpty()
                && !viewColNames.contains(displayField)) {
            String role = isKanban ? "category" : "mapping";
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "Display field '" + displayField + "' used as the " + role
                            + " field must be included as a view column",
                    DiagnosticsCodeRegistry.VIEW_COLUMN_REFERENCE_INVALID.code()));
        }
    }

    private static void validateMapLocation(List<CustomlocationContext> locations,
                                            List<Diagnostic> diagnostics) {
        if (locations == null || locations.isEmpty()) {
            return;
        }
        for (CustomlocationContext loc : locations) {
            for (FormAttributeContext fa : loc.formAttribute()) {
                if (fa.frmatt == null) {
                    continue;
                }
                for (AttributeRuleContext rule : fa.frmatt) {
                    if (rule.identifier() == null || rule.identifier().isEmpty()) {
                        continue;
                    }
                    String label = rule.identifier(0).getText();
                    if (label == null) {
                        continue;
                    }
                    String lower = label.toLowerCase();
                    if (!"latitude".equals(lower) && !"longitude".equals(lower)) {
                        continue;
                    }
                    LabelcontentContext labCon = rule.labCon;
                    if (labCon == null) {
                        continue;
                    }
                    String text = labCon.getText();
                    if (text == null || text.isEmpty()) {
                        continue;
                    }
                    if (DECIMAL_LITERAL.matcher(text).matches()) {
                        continue;
                    }
                    int sl = labCon.getStart().getLine() - 1;
                    int si = labCon.getStart().getCharPositionInLine();
                    int ei = labCon.getStop() != null
                            ? labCon.getStop().getCharPositionInLine()
                                    + labCon.getStop().getText().length()
                            : si + text.length();
                    diagnostics.add(createDiagnostic(sl, si, ei,
                            "'" + label + "' must be a decimal value (e.g. 12.9716)",
                            DiagnosticsCodeRegistry.VIEW_DECIMAL_VALUE_INVALID.code()));
                }
            }
        }
    }

    public static void validateChartView(ChartViewContext ctx,
                                         List<Diagnostic> diagnostics,
                                         FileContentsTracker fileContentsTracker,
                                         URI documentURI) {
        validateViewLinkName(ctx.name, diagnostics);
        validateViewDisplayName(ctx.disp, diagnostics);
        String formName = resolveChartFormName(ctx.prop);
        validateChartColumns(ctx.prop, formName, fileContentsTracker, diagnostics, documentURI);
        validateSortColumns(ctx.srtBy, formName, java.util.Collections.emptySet(), fileContentsTracker, diagnostics, documentURI);
        validateGroupColumns(ctx.grpBy, formName, java.util.Collections.emptySet(), fileContentsTracker, diagnostics, documentURI);

        validateFilter(ctx.filt, formName, fileContentsTracker, diagnostics, documentURI);
        validateCustomFilterDuplicates(ctx.filt, diagnostics);
        if (ctx.prop != null && ctx.prop.nme != null) {
            CriteriaValidator.validateCriteriaFields(ctx.prop.nme.criteria(), formName, fileContentsTracker, diagnostics, documentURI);
        }
        validateViewPermissions(ctx.permi, diagnostics);
        validateFileNameMatchesLinkName(ctx.name, diagnostics, documentURI);
        validateViewLinkNameDuplicate(ctx.name, fileContentsTracker, diagnostics, documentURI);

        validateViewRequiresNumberField(ctx.getStart(), formName, fileContentsTracker, diagnostics, documentURI);
        IntegrationReportValidation.validateReport(ctx.name, "chart", formName, null, ctx.filt, ctx.srtBy, ctx.grpBy,
                null, false, null, null, fileContentsTracker, documentURI, diagnostics);
    }

    private static String resolveChartFormName(CharViewDisplayPropContext prop) {
        if (prop == null || prop.nme == null) {
            return null;
        }
        FormPathContext fp = prop.nme.formPath();
        if (fp == null) {
            return null;
        }
        List<IdentifierContext> ids = fp.identifier();
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        return ids.get(ids.size() - 1).getText();
    }

    private static void validateChartColumns(CharViewDisplayPropContext prop,
                                             String formName,
                                             FileContentsTracker fileContentsTracker,
                                             List<Diagnostic> diagnostics,
                                             URI documentURI) {
        if (prop == null || formName == null) {
            return;
        }
        Set<String> formFields = fileContentsTracker != null
                ? fileContentsTracker.getSymbolTable().getFormFieldsInApp(formName, documentURI)
                : null;
        if (formFields == null) {
            return;
        }
        for (ChartViewColumnDefContext colDef : prop.lst) {
            if (colDef.chartViewColumnField() == null) {
                continue;
            }
            for (IdentifierContext id : colDef.chartViewColumnField().identifier()) {
                String fieldName = id.getText();
                fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName, fieldName);
                if (!formFields.contains(fieldName)
                        && !ExpressionValidator.isCreatorSystemField(fieldName)) {
                    int sl = id.getStart().getLine() - 1;
                    int si = id.getStart().getCharPositionInLine();
                    int ei = si + fieldName.length();
                    diagnostics.add(createDiagnostic(sl, si, ei,
                            "Field '" + fieldName + "' does not exist in form '" + formName + "'",
                            DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code()));
                }
            }
        }
    }

    static void validateCustomLayout(CustomLayoutContext layout,
                                     String formName,
                                     FileContentsTracker fileContentsTracker,
                                     List<Diagnostic> diagnostics,
                                     URI documentURI) {
        if (layout == null) {
            return;
        }
        validateCustomLayoutTemplates(layout, diagnostics);
    }

    private static void validateCustomLayoutTemplates(CustomLayoutContext layout,
                                                      List<Diagnostic> diagnostics) {

        for (QuickviewTemplatesContext template : layout.quickviewTemplates()) {
            if (template.layoutconfig == null) {
                continue;
            }
            boolean hasDisplayName = false;
            boolean hasContent = false;
            for (AttributeRuleContext rule : template.layoutconfig.frmatt) {
                List<IdentifierContext> ids = rule.identifier();
                if (ids == null || ids.isEmpty()) {
                    continue;
                }
                StringBuilder key = new StringBuilder();
                for (IdentifierContext id : ids) {
                    key.append(id.getText().toLowerCase());
                }
                String value = rule.labCon != null ? stripQuotes(rule.labCon.getText().trim()) : "";
                if ("displayname".equals(key.toString())) {
                    if (!value.isEmpty()) { hasDisplayName = true; }
                } else if ("content".equals(key.toString())) {
                    if (!value.isEmpty()) { hasContent = true; }
                }
            }
            int sl = template.getStart().getLine() - 1;
            int si = template.getStart().getCharPositionInLine();
            int ei = template.getStop() != null
                    ? template.getStop().getCharPositionInLine()
                            + template.getStop().getText().length()
                    : si + template.getText().length();
            if (!hasDisplayName) {
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Custom layout is missing a 'display name' attribute",
                        DiagnosticsCodeRegistry.VIEW_CUSTOM_LAYOUT_DISPLAY_NAME_MISSING.code()));
            }
            if (!hasContent) {
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Custom layout is missing a 'content' attribute",
                        DiagnosticsCodeRegistry.VIEW_CUSTOM_LAYOUT_CONTENT_MISSING.code()));
            }
        }
    }

    static java.util.Map<String, List<String>> validateCustomLayoutContent(CustomLayoutContext layout,
                                                                          String formName,
                                                                          FileContentsTracker fileContentsTracker,
                                                                          List<Diagnostic> diagnostics,
                                                                          URI documentURI) {
        java.util.Map<String, List<String>> layouts = new java.util.LinkedHashMap<>();
        if (layout == null) {
            return layouts;
        }
        com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable appTable =
                fileContentsTracker != null && formName != null
                        ? fileContentsTracker.getAppSymbolTable(documentURI) : null;
        FormSymbol form = appTable != null ? appTable.getForm(formName) : null;
        for (QuickviewTemplatesContext template : layout.quickviewTemplates()) {
            if (template.layoutconfig == null || template.layoutconfig.frmatt == null) {
                continue;
            }
            String displayName = "";
            String content = "";
            boolean contentValid = false;
            for (AttributeRuleContext rule : template.layoutconfig.frmatt) {
                String key = attributeKey(rule);
                if (rule.labCon == null) {
                    continue;
                }
                int sl = rule.labCon.getStart().getLine() - 1;
                int si = rule.labCon.getStart().getCharPositionInLine();
                int ei = si + rule.labCon.getStart().getText().length();
                if ("displayname".equals(key)) {
                    String value = stripQuotes(rule.labCon.getText().trim());
                    if (layouts.containsKey(value)) {
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "Custom layout display names has to be unique in a report.",
                                DiagnosticsCodeRegistry.VIEW_CUSTOM_LAYOUT_DUPLICATE.code()));
                    } else {
                        displayName = value;
                    }
                } else if ("content".equals(key)) {
                    content = CustomLayoutZml.contentOf(rule.labCon.getText());
                    String error = CustomLayoutZml.validate(content);
                    contentValid = error == null;
                    if (error != null) {
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "The zml content of the custom layout '" + displayName
                                        + "' is found be invalid. Error: " + error,
                                DiagnosticsCodeRegistry.VIEW_CUSTOM_LAYOUT_ZML_INVALID.code()));
                    } else if (form != null) {
                        List<String> used = CustomLayoutZml.usedFields(content);
                        for (String field : used) {
                            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName,
                                    field.indexOf('.') != -1 ? field.substring(0, field.indexOf('.')) : field);
                        }
                        validateCustomLayoutFields(used, form, appTable, displayName, sl, si, ei, diagnostics);
                    }
                }
            }
            if (!displayName.isEmpty() && !content.isEmpty() && contentValid) {
                layouts.put(displayName, CustomLayoutZml.usedFields(content));
            }
        }
        return layouts;
    }

    public static void validateCustomLayoutUsage(List<DeviceSpecificViewTypeContext> viewSettings,
                                                 java.util.Map<String, List<String>> reportLayouts,
                                                 java.util.function.Function<String, String> declaredColumn,
                                                 String formName,
                                                 FileContentsTracker fileContentsTracker,
                                                 List<Diagnostic> diagnostics,
                                                 URI documentURI) {
        if (viewSettings == null) {
            return;
        }
        com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable appTable =
                fileContentsTracker != null && formName != null
                        ? fileContentsTracker.getAppSymbolTable(documentURI) : null;
        FormSymbol form = appTable != null ? appTable.getForm(formName) : null;
        for (DeviceSpecificViewTypeContext vs : viewSettings) {
            DeviceSpecificViewLayoutContext layout = vs.layout;
            if (layout == null) {
                continue;
            }
            boolean isDetailView = vs.viewType != null
                    && vs.viewType.getType() == DelugeV1ApplicationParser.DETAIL_VIEW_TEXT;
            java.util.Map<String, List<String>> layouts = new java.util.LinkedHashMap<>();
            if (layout.customLayout() != null && !isDetailView) {
                layouts.putAll(validateCustomLayoutContent(layout.customLayout(), formName,
                        fileContentsTracker, diagnostics, documentURI));
            }
            if (reportLayouts != null) {
                reportLayouts.forEach(layouts::putIfAbsent);
            }
            boolean typeIsCustom = false;
            boolean hasSource = false;
            AttributeRuleContext typeRule = null;
            AttributeRuleContext selected = null;
            for (FormAttributeContext fa : layout.formAttribute()) {
                if (fa.frmatt == null) {
                    continue;
                }
                for (AttributeRuleContext rule : fa.frmatt) {
                    String key = attributeKey(rule);
                    String value = rule.labCon != null ? stripQuotes(rule.labCon.getText().trim()) : "";
                    if ("type".equals(key)) {
                        typeIsCustom = value.equalsIgnoreCase("custom") || value.equalsIgnoreCase("canvas");
                        typeRule = rule;
                    } else if ("source".equals(key)) {
                        hasSource = true;
                    } else if ("selectedlayout".equals(key)) {
                        selected = rule;
                    } else if ("displaylayout".equals(key) && isDetailView) {
                        diagnostics.add(createDiagnostic(rule.getStart().getLine() - 1,
                                rule.getStart().getCharPositionInLine(),
                                rule.getStart().getCharPositionInLine() + rule.getStart().getText().length(),
                                "'displaylayout' is not supported in a detailview layout (displayLayoutDVNotSupported)",
                                DiagnosticsCodeRegistry.VIEW_DISPLAY_LAYOUT_IN_DETAIL_VIEW.code()));
                    }
                }
            }
            if (isDetailView && typeIsCustom && !hasSource && typeRule != null) {

                int sl = typeRule.getStart().getLine() - 1;
                int si = typeRule.getStart().getCharPositionInLine();
                int ei = typeRule.getStop() != null
                        ? typeRule.getStop().getCharPositionInLine() + typeRule.getStop().getText().length()
                        : si + typeRule.getText().length();
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "A detailview layout with 'type = custom' needs a canvas layout ('source = ...')",
                        DiagnosticsCodeRegistry.VIEW_DETAIL_VIEW_CUSTOM_NO_SOURCE.code()));
            }
            if (isDetailView || !typeIsCustom) {
                continue;
            }
            if (!layout.deviceSpecificViewLayoutBlockMapping().isEmpty()) {
                DeviceSpecificViewLayoutBlockMappingContext block = layout.deviceSpecificViewLayoutBlockMapping().get(0);
                int sl = block.getStart().getLine() - 1;
                int si = block.getStart().getCharPositionInLine();
                diagnostics.add(createDiagnostic(sl, si, si + block.getStart().getText().length(),
                        "Please remove datablock snippet when using custom layouts.",
                        DiagnosticsCodeRegistry.VIEW_DATABLOCK_IN_CUSTOM_LAYOUT.code()));
                continue;
            }
            if (selected == null) {
                org.antlr.v4.runtime.ParserRuleContext offending = null;
                if (vs.menu != null && vs.menu.deviceSpecificViewMenuRecord() != null) {
                    offending = vs.menu.deviceSpecificViewMenuRecord();
                } else if (vs.actions != null && !vs.actions.deviceSpecificViewActionTypes().isEmpty()) {
                    offending = vs.actions;
                }
                if (offending != null) {
                    int sl = offending.getStart().getLine() - 1;
                    int si = offending.getStart().getCharPositionInLine();
                    diagnostics.add(createDiagnostic(sl, si, si + offending.getStart().getText().length(),
                            "There should be atleast one datablock in layouts.",
                            DiagnosticsCodeRegistry.VIEW_CUSTOM_LAYOUT_NO_DATABLOCK.code()));
                }
                continue;
            }
            String selectedName = selected.labCon != null ? stripQuotes(selected.labCon.getText().trim()) : "";
            List<String> fields = layouts.get(selectedName);
            if (fields == null && reportLayouts != null && !selectedName.isEmpty()) {

                int sl = selected.getStart().getLine() - 1;
                int si = selected.getStart().getCharPositionInLine();
                int ei = selected.getStop() != null
                        ? selected.getStop().getCharPositionInLine() + selected.getStop().getText().length()
                        : si + selected.getText().length();
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Layout name '" + selectedName + "' is not declared in customlayouts(...)",
                        DiagnosticsCodeRegistry.VIEW_LAYOUT_NAME_UNDECLARED.code()));
                continue;
            }
            if (fields == null || declaredColumn == null) {
                continue;
            }
            for (String field : fields) {
                String column = declaredColumn.apply(field);
                boolean isColumn = column != null && (column.equals(field) || sameFieldSpelling(form, field));
                if (!isColumn) {
                    int sl = selected.getStart().getLine() - 1;
                    int si = selected.getStart().getCharPositionInLine();
                    int ei = selected.getStop() != null
                            ? selected.getStop().getCharPositionInLine() + selected.getStop().getText().length()
                            : si + selected.getText().length();
                    diagnostics.add(createDiagnostic(sl, si, ei,
                            "The field '" + field + "', used in the custom layout '" + selectedName
                                    + "' must be defined in the report's definition.",
                            DiagnosticsCodeRegistry.VIEW_CUSTOM_LAYOUT_FIELD_NOT_COLUMN.code()));
                }
            }
        }
    }

    private static boolean sameFieldSpelling(FormSymbol form, String field) {
        if (field.indexOf('.') != -1) {
            return true;
        }
        FieldSymbol fs = form != null ? form.getField(field) : null;
        return fs == null ? ExpressionValidator.isCreatorSystemField(field) : field.equals(fs.getLinkName());
    }

    private static java.util.function.Function<String, String> declaredColumnIn(Set<String> columns) {
        return name -> {
            for (String column : columns) {
                if (column.equalsIgnoreCase(name)) {
                    return column;
                }
            }
            return null;
        };
    }

    private static void validateCustomLayoutFields(List<String> fields, FormSymbol form,
                                                   com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable appTable,
                                                   String layoutName, int sl, int si, int ei,
                                                   List<Diagnostic> diagnostics) {
        for (String field : fields) {
            if (field.indexOf('.') != -1) {
                String[] parts = field.split("\\.");
                if (parts.length < 2 || parts[0].equals("zc_none") || parts[1].equals("zc_none")) {
                    continue;
                }
                FieldSymbol head = exactField(form, parts[0]);
                if (head == null) {
                    if (!ExpressionValidator.isCreatorSystemField(parts[0])) {
                        diagnostics.add(unknownCustomLayoutField(parts[0], form.getLinkName(), layoutName, sl, si, ei));
                    }
                    continue;
                }
                if (!head.isLookup() && !head.isSubFormField()) {
                    if (!isIntegrationFieldType(head.getFieldType())) {
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "The field '" + parts[0] + "' used in custom layout '" + layoutName
                                        + "' does not seem to be a valid lookup or subform or Integration field.",
                                DiagnosticsCodeRegistry.VIEW_CUSTOM_LAYOUT_FIELD_NOT_LOOKUP.code()));
                    }
                    continue;
                }
                FormSymbol refForm = head.isSubFormField()
                        ? ExpressionValidator.resolveSubFormSymbol(head, appTable)
                        : appTable.getForm(head.getLookupFormName());
                if (refForm != null && !refForm.getFieldNames().isEmpty() && exactField(refForm, parts[1]) == null
                        && !ExpressionValidator.isCreatorSystemField(parts[1])) {
                    String refName = refForm.getLinkName() != null ? refForm.getLinkName() : head.getLookupFormName();
                    diagnostics.add(unknownCustomLayoutField(parts[1], refName, layoutName, sl, si, ei));
                }
            } else if (exactField(form, field) == null && !ExpressionValidator.isCreatorSystemField(field)) {

                diagnostics.add(unknownCustomLayoutField(field, form.getLinkName(), layoutName, sl, si, ei));
            }
        }
    }

    private static FieldSymbol exactField(FormSymbol form, String name) {
        FieldSymbol fs = form.getField(name);
        return fs != null && name.equals(fs.getLinkName()) ? fs : null;
    }

    private static Diagnostic unknownCustomLayoutField(String field, String formName, String layoutName,
                                                       int sl, int si, int ei) {
        return createDiagnostic(sl, si, ei,
                "The field '" + field + "' used in custom layout '" + layoutName
                        + "' does not exist in form '" + formName + "'.",
                DiagnosticsCodeRegistry.VIEW_CUSTOM_LAYOUT_FIELD_UNKNOWN.code());
    }

    private static boolean isIntegrationFieldType(String fieldType) {
        if (fieldType == null) {
            return true;
        }
        String t = fieldType.toLowerCase();
        return t.contains("crm") || t.contains("sdp") || t.contains("integration")
                || t.contains("salesforce") || t.contains("books") || t.contains("external");
    }

    static void validateFilter(FilterContext filter,
                               String formName,
                               FileContentsTracker fileContentsTracker,
                               List<Diagnostic> diagnostics,
                               URI documentURI) {
        if (filter == null || formName == null) {
            return;
        }

        Set<String> seenFilterFields = LinkNameMap.newSet();
        for (IdentifierContext id : filter.identifier()) {
            if (!seenFilterFields.add(id.getText())) {
                int sl = id.getStart().getLine() - 1;
                int si = id.getStart().getCharPositionInLine();
                diagnostics.add(createDiagnostic(sl, si, si + id.getText().length(),
                        "Field '" + id.getText() + "' is listed more than once in the report filters",
                        DiagnosticsCodeRegistry.VIEW_FILTER_FIELD_DUPLICATE.code()));
            }
        }
        Set<String> formFields = fileContentsTracker != null
                ? fileContentsTracker.getSymbolTable().getFormFieldsInApp(formName, documentURI)
                : null;
        if (formFields == null) {
            return;
        }

        for (IdentifierContext id : filter.identifier()) {
            String fieldName = id.getText();
            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName, fieldName);
            if (!formFields.contains(fieldName)
                    && !ExpressionValidator.isCreatorSystemField(fieldName)) {
                int sl = id.getStart().getLine() - 1;
                int si = id.getStart().getCharPositionInLine();
                int ei = si + fieldName.length();
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Field '" + fieldName + "' does not exist in form '" + formName + "'",
                        DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code()));
            }
        }

        for (CustomFilterContext cf : filter.customFilter()) {
            if (cf.booleanExpression() != null) {
                CriteriaValidator.validateBooleanExpressionFields(
                        cf.booleanExpression(), formName, fileContentsTracker, diagnostics, documentURI);
            }
        }
    }

    static void validateConditionalFormat(List<ConditionalFormatContext> conf,
                                          String formName,
                                          Set<String> viewColNames,
                                          FileContentsTracker fileContentsTracker,
                                          List<Diagnostic> diagnostics,
                                          URI documentURI) {
        if (conf == null || conf.isEmpty() || formName == null) {
            return;
        }
        Set<String> formFields = fileContentsTracker != null
                ? fileContentsTracker.getSymbolTable().getFormFieldsInApp(formName, documentURI)
                : null;
        if (formFields == null) {
            return;
        }
        for (ConditionalFormatContext block : conf) {
            if (block == null) { continue; }
            for (ConFormatOptContext opt : block.conFormat) {
                if (opt == null) { continue; }
                String ruleName = opt.cname != null ? opt.cname.getText() : "";
                if (ruleName.length() >= 2) {
                    ruleName = ruleName.substring(1, ruleName.length() - 1);
                }

                if (opt.report_cond() != null && opt.report_cond().cond != null) {
                    CriteriaValidator.validateBooleanExpressionFields(
                            opt.report_cond().cond, formName,
                            fileContentsTracker, diagnostics, documentURI);
                }

                if (opt.report_fields() != null) {
                    validateConditionalFormatFields(opt.report_fields(), ruleName, formName,
                            formFields, viewColNames, fileContentsTracker, documentURI, diagnostics);
                }

                if (opt.report_format() != null && opt.report_format().conformat != null) {
                    String raw = opt.report_format().conformat.getText();
                    String formatValue = raw.length() >= 2 ? raw.substring(1, raw.length() - 1) : raw;
                    String formatError = formatValue.isEmpty() ? null : getFormatValueError(formatValue);
                    if (formatError != null) {
                        org.antlr.v4.runtime.Token fmtToken = opt.report_format().conformat;
                        int sl = fmtToken.getLine() - 1;
                        int si = fmtToken.getCharPositionInLine();
                        int ei = si + raw.length();
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                formatError + " in rule '" + ruleName + "'",
                                DiagnosticsCodeRegistry.VIEW_CONDITIONAL_FORMAT_VALUE_INVALID.code()));
                    }
                }
            }
        }
    }

    private static String getFormatValueError(String value) {
        if (value == null || value.indexOf(';') == -1) {
            return "Conditional formatting value must be semicolon-separated 'key:value' pairs";
        }

        for (String part : value.split(";")) {
            int colon = part.indexOf(':');

            if (colon == -1) {
                return "Conditional formatting entry '" + part.trim() + "' must be in 'key:value' form";
            }

            String key = part.substring(0, colon).trim();
            String val = part.substring(colon + 1).trim();
            if (key.equalsIgnoreCase("font-weight")) {
                if (!val.equalsIgnoreCase("bold")) {
                    return "font-weight has invalid value";
                }
            } else if (key.equalsIgnoreCase("font-style")) {
                if (!val.equalsIgnoreCase("italic")) {
                    return "font-style has invalid value";
                }
            } else if (key.equalsIgnoreCase("text-decoration")) {
                if (!val.equalsIgnoreCase("underline")
                        && !val.equalsIgnoreCase("line-through")
                        && !val.equalsIgnoreCase("underline line-through")) {
                    return "text-decoration has invalid value";
                }
            } else if (key.equalsIgnoreCase("color")
                    || key.equalsIgnoreCase("background-color")
                    || key.equalsIgnoreCase("map-icon")
                    || key.equalsIgnoreCase("map-icon-color")) {

            } else {
                return "'" + key + "' is not a valid conditional formatting property";
            }
        }

        return null;
    }

    private static void validateConditionalFormatFields(Report_fieldsContext fieldsCtx,
                                                        String ruleName,
                                                        String formName,
                                                        Set<String> formFields,
                                                        Set<String> viewColNames,
                                                        FileContentsTracker fileContentsTracker,
                                                        URI documentURI,
                                                        List<Diagnostic> diagnostics) {
        for (ViewColumnNameContext col : fieldsCtx.flds) {
            if (col == null || col.viewColName() == null || col.viewColName().isEmpty()) {
                continue;
            }
            ViewColNameContext first = col.viewColName().get(0);
            String fieldName;
            if (first.identifier() != null) {
                fieldName = first.identifier().getText();
            } else if (first.DOUBLE_QOUTE_CONSTANT() != null) {
                String raw = first.DOUBLE_QOUTE_CONSTANT().getText();
                fieldName = raw.length() >= 2 ? raw.substring(1, raw.length() - 1) : raw;
            } else {
                continue;
            }
            if (fieldName.isEmpty()) {
                continue;
            }
            if (fileContentsTracker != null) {
                fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName, fieldName);
            }
            if (col.viewColName().size() > 1) {
                validateConditionalFormatFieldFormat(col, fieldName, formName, fileContentsTracker, documentURI, diagnostics);
            }
            int sl = first.getStart().getLine() - 1;
            int si = first.getStart().getCharPositionInLine();
            int ei = si + first.getText().length();
            if (!formFields.contains(fieldName)
                    && !ExpressionValidator.isCreatorSystemField(fieldName)) {
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Field '" + fieldName + "' does not exist in form '" + formName + "'",
                        DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code()));
            } else if (viewColNames != null && !viewColNames.isEmpty()
                    && !ExpressionValidator.isCreatorSystemField(fieldName)) {

                String colKey = conditionalFormatColumnKey(col, fieldName, formName, fileContentsTracker, documentURI);
                boolean compositeSub = colKey != null && col.viewColName().size() == 2 && colKey.equals(fieldName);
                if (colKey != null && !viewColNames.contains(colKey)
                        && !(compositeSub && viewColNames.stream()
                                .anyMatch(c -> c.toLowerCase().startsWith(fieldName.toLowerCase() + ".")))) {
                    diagnostics.add(createDiagnostic(sl, si, sl == col.getStop().getLine() - 1
                                    ? col.getStop().getCharPositionInLine() + col.getStop().getText().length() : ei,
                            "Conditional formatting rule '" + ruleName + "' references field '"
                                    + colKey + "' which is not present in the report columns",
                            DiagnosticsCodeRegistry.VIEW_CONDITIONAL_FORMAT_FIELD_NOT_COLUMN.code()));
                }
            }
        }
    }

    private static String conditionalFormatColumnKey(ViewColumnNameContext col, String baseName, String formName,
                                                     FileContentsTracker fileContentsTracker, URI documentURI) {
        if (col.viewColName().size() == 1) {
            return baseName;
        }
        if (col.viewColName().size() != 2) {
            return null;
        }
        AppSymbolTable appTable = fileContentsTracker != null ? fileContentsTracker.getAppSymbolTable(documentURI) : null;
        FormSymbol form = appTable != null ? appTable.getForm(formName) : null;
        FieldSymbol base = form != null ? form.getField(baseName) : null;
        if (base == null) {
            return null;
        }
        if (base.isCompositeField()) {
            return baseName;
        }
        String sub = extractColName(col.viewColName(1));
        return (base.isLookup() || base.isSubFormField()) && sub != null ? baseName + "." + sub : null;
    }

    private static void validateConditionalFormatFieldFormat(ViewColumnNameContext col, String baseName, String formName,
                                                             FileContentsTracker fileContentsTracker, URI documentURI,
                                                             List<Diagnostic> diagnostics) {
        boolean invalid = col.viewColName().size() > 2;
        if (!invalid) {
            AppSymbolTable appTable = fileContentsTracker != null ? fileContentsTracker.getAppSymbolTable(documentURI) : null;
            FormSymbol form = appTable != null ? appTable.getForm(formName) : null;
            FieldSymbol base = form != null ? form.getField(baseName) : null;
            invalid = base != null && !base.isLookup() && !base.isCompositeField() && !base.isSubFormField()
                    && !base.isUsersField();
        }
        if (invalid) {
            int sl = col.getStart().getLine() - 1;
            int si = col.getStart().getCharPositionInLine();
            diagnostics.add(createDiagnostic(sl, si, si + col.getText().length(),
                    "'" + col.getText() + "' is not a valid field format; use Field or Lookup.Field",
                    DiagnosticsCodeRegistry.VIEW_CONDITIONAL_FORMAT_FIELD_FORMAT_INVALID.code()));
        }
    }

    private static void validateViewSettings(List<DeviceSpecificViewTypeContext> viewSettings,
                                             String formName,
                                             Set<String> viewColNames,
                                             List<CustomActionEntry> customActions,
                                             FileContentsTracker fileContentsTracker,
                                             List<Diagnostic> diagnostics,
                                             URI documentURI) {
        if (viewSettings == null || viewSettings.isEmpty()) {
            return;
        }
        Set<String> customActionNames = null;
        if (customActions != null && !customActions.isEmpty()) {
            customActionNames = com.zoho.deluge.langserver.v1.compiler.application.symboltable.LinkNameMap.newSet();
            for (CustomActionEntry entry : customActions) {
                customActionNames.add(entry.name);
            }
        }
        Set<String> formFields = (fileContentsTracker != null && formName != null)
                ? fileContentsTracker.getSymbolTable().getFormFieldsInApp(formName, documentURI)
                : null;
        for (DeviceSpecificViewTypeContext vs : viewSettings) {

            validateViewMenu(vs.menu, diagnostics);

            validateViewActions(vs.actions, diagnostics);

            if (vs.layout == null) {
                continue;
            }

            validateLayoutHasDataBlocks(vs.layout, diagnostics);

            validateLayoutAttributes(vs, diagnostics);
            Set<String> blockNames = new HashSet<>();
            Set<String> relatedFieldsSeen = new HashSet<>();
            for (DeviceSpecificViewLayoutBlockMappingContext block
                    : vs.layout.deviceSpecificViewLayoutBlockMapping()) {

                validateBlockDuplicate(block, blockNames, diagnostics);

                validateRelatedFieldDuplicate(block, relatedFieldsSeen, diagnostics);

                validateBlockAttributes(block, diagnostics);

                if (isRelatedBlock(block)) {
                    continue;
                }

                if (block.fieldMapping != null) {
                    for (ViewColumnDefContext colDef : block.fieldMapping.viewColumnDef()) {
                        if (colDef.colName == null) {
                            continue;
                        }
                        List<ViewColNameContext> parts = colDef.colName.viewColName();
                        if (parts == null || parts.isEmpty()) {
                            continue;
                        }
                        ViewColNameContext firstPart = parts.get(0);
                        boolean isConstant = firstPart.DOUBLE_QOUTE_CONSTANT() != null;

                        String formFieldName;
                        if (firstPart.identifier() != null) {
                            formFieldName = firstPart.identifier().getText();
                        } else if (isConstant) {
                            String raw = firstPart.DOUBLE_QOUTE_CONSTANT().getText();
                            formFieldName = raw.length() >= 2 ? raw.substring(1, raw.length() - 1) : raw;
                        } else {
                            continue;
                        }
                        if (formFieldName == null || formFieldName.isEmpty()) {
                            continue;
                        }
                        ViewColNameContext lastPart = parts.get(parts.size() - 1);
                        int sl = firstPart.getStart().getLine() - 1;
                        int si = firstPart.getStart().getCharPositionInLine();
                        int ei = lastPart.getStop().getCharPositionInLine()
                                + lastPart.getStop().getText().length();
                        if (isConstant) {

                            if (customActionNames != null
                                    && !customActionNames.contains(formFieldName)) {
                                diagnostics.add(createDiagnostic(sl, si, ei,
                                        "Custom action '" + formFieldName
                                                + "' is not declared in this view",
                                        DiagnosticsCodeRegistry.VIEW_CUSTOM_ACTION_UNDECLARED.code()));
                            }
                            continue;
                        }

                        String compoundName = buildCompoundColName(parts);
                        if (fileContentsTracker != null) {
                            fileContentsTracker.getSymbolTable()
                                    .recordFieldReference(documentURI, formName, formFieldName);
                        }
                        if (formFields != null && !formFields.contains(formFieldName)
                                && !ExpressionValidator.isCreatorSystemField(formFieldName)) {
                            diagnostics.add(createDiagnostic(sl, si, ei,
                                    "Field '" + formFieldName + "' does not exist in form '"
                                            + formName + "'", DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code()));
                        } else if (viewColNames != null && !viewColNames.isEmpty()
                                && compoundName != null
                                && !viewColNames.contains(compoundName)) {
                            diagnostics.add(createDiagnostic(sl, si, ei,
                                    "Field '" + compoundName
                                            + "' is used in the layout but is not declared as a view column",
                                    DiagnosticsCodeRegistry.VIEW_LAYOUT_FIELD_NOT_COLUMN.code()));
                        }
                    }
                }

                validateFilter(block.fil, formName, fileContentsTracker, diagnostics, documentURI);
            }
        }
    }

    private static void validateBlockDuplicate(DeviceSpecificViewLayoutBlockMappingContext block,
                                               Set<String> blockNames,
                                               List<Diagnostic> diagnostics) {
        if (block.blockname == null) { return; }
        String raw = stripQuotes(block.blockname.getText()).trim();
        if (raw.isEmpty()) { return; }
        if (!blockNames.add(raw.toLowerCase())) {
            int line = block.blockname.getStart().getLine() - 1;
            int col  = block.blockname.getStart().getCharPositionInLine();
            int end  = block.blockname.getStop() != null
                    ? block.blockname.getStop().getCharPositionInLine()
                            + block.blockname.getStop().getText().length()
                    : col + block.blockname.getText().length();
            diagnostics.add(createDiagnostic(line, col, end,
                    "Block '" + raw + "' is already defined in this view section", DiagnosticsCodeRegistry.VIEW_BLOCK_DUPLICATE.code()));
        }
    }

    private static void validateLayoutHasDataBlocks(DeviceSpecificViewLayoutContext layout,
                                                    List<Diagnostic> diagnostics) {
        if (layout.customLayout() != null) {
            return;
        }
        if (!layout.deviceSpecificViewLayoutBlockMapping().isEmpty()) {
            return;
        }
        int sl = layout.getStart().getLine() - 1;
        int si = layout.getStart().getCharPositionInLine();
        int ei = si + layout.getStart().getText().length();
        diagnostics.add(createDiagnostic(sl, si, ei,
                "Layout must contain at least one datablock or a custom layout",
                DiagnosticsCodeRegistry.VIEW_LAYOUT_EMPTY.code()));
    }

    private static void validateLayoutAttributes(DeviceSpecificViewTypeContext vs,
                                                 List<Diagnostic> diagnostics) {
        DeviceSpecificViewLayoutContext layout = vs.layout;
        boolean isDetailView = vs.viewType != null
                && vs.viewType.getType() == DelugeV1ApplicationParser.DETAIL_VIEW_TEXT;

        if (isDetailView && layout.customLayout() != null) {
            CustomLayoutContext cl = layout.customLayout();
            int sl = cl.getStart().getLine() - 1;
            int si = cl.getStart().getCharPositionInLine();
            int ei = si + cl.getStart().getText().length();
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "customlayouts(...) is not supported inside a detailview section",
                    DiagnosticsCodeRegistry.VIEW_CUSTOM_LAYOUTS_IN_DETAIL_VIEW.code()));
        }

        Set<String> declaredLayouts = collectDeclaredLayoutNames(layout.customLayout());

        boolean typeIsCustom = false;
        boolean typeWasResolved = false;

        for (FormAttributeContext fa : layout.formAttribute()) {
            if (fa.frmatt == null) {
                continue;
            }
            for (AttributeRuleContext rule : fa.frmatt) {
                List<IdentifierContext> ids = rule.identifier();
                if (ids == null || ids.isEmpty()) {
                    continue;
                }
                StringBuilder keyBuilder = new StringBuilder();
                for (IdentifierContext id : ids) {
                    keyBuilder.append(id.getText().toLowerCase());
                }
                String key = keyBuilder.toString();
                if ("type".equals(key)) {
                    String[] state = validateLayoutTypeAttribute(rule, diagnostics);
                    typeWasResolved = "yes".equals(state[0]);
                    typeIsCustom = "custom".equals(state[1]);
                }
            }
        }

        for (FormAttributeContext fa : layout.formAttribute()) {
            if (fa.frmatt == null) {
                continue;
            }
            for (AttributeRuleContext rule : fa.frmatt) {
                List<IdentifierContext> ids = rule.identifier();
                if (ids == null || ids.isEmpty()) {
                    continue;
                }
                StringBuilder keyBuilder = new StringBuilder();
                for (IdentifierContext id : ids) {
                    keyBuilder.append(id.getText().toLowerCase());
                }
                String key = keyBuilder.toString();
                if ("source".equals(key)) {
                    validateSourceAttribute(rule, isDetailView, typeWasResolved, typeIsCustom,
                            declaredLayouts, diagnostics);
                } else if ("selectedlayout".equals(key)) {
                    validateSelectedLayoutAttribute(rule, typeWasResolved, typeIsCustom,
                            declaredLayouts, diagnostics);
                }
            }
        }
    }

    private static Set<String> collectDeclaredLayoutNames(CustomLayoutContext customLayout) {
        Set<String> names = new HashSet<>();
        if (customLayout == null) {
            return names;
        }

        for (QuickviewTemplatesContext qv : customLayout.quickviewTemplates()) {
            if (qv.layoutconfig == null || qv.layoutconfig.frmatt == null) {
                continue;
            }
            for (AttributeRuleContext rule : qv.layoutconfig.frmatt) {
                if ("displayname".equals(attributeKey(rule)) && rule.labCon != null) {
                    String raw = stripQuotes(rule.labCon.getText().trim());
                    if (!raw.isEmpty()) {
                        names.add(raw);
                    }
                }
            }
        }
        return names;
    }

    private static String[] validateLayoutTypeAttribute(AttributeRuleContext rule,
                                                        List<Diagnostic> diagnostics) {
        String value = rule.labCon != null ? stripQuotes(rule.labCon.getText().trim()) : "";
        String lower = value.toLowerCase();
        if (INTEGER_LITERAL.matcher(value).matches()) {
            return new String[] {"yes", "number"};
        }
        if (LAYOUT_TYPE_KEYWORDS.contains(lower)) {
           return new String[] {"yes", lower};
        }
        int sl = rule.getStart().getLine() - 1;
        int si = rule.getStart().getCharPositionInLine();
        int ei = rule.getStop() != null
                ? rule.getStop().getCharPositionInLine() + rule.getStop().getText().length()
                : si + rule.getText().length();
        diagnostics.add(createDiagnostic(sl, si, ei,
                "Layout type '" + value + "' is not supported; expected a number, "
                        + "'custom', or 'canvas'", DiagnosticsCodeRegistry.VIEW_LAYOUT_TYPE_INVALID.code()));
        return new String[] {"no", ""};
    }

    private static void validateSourceAttribute(AttributeRuleContext rule,
                                                boolean isDetailView,
                                                boolean typeWasResolved,
                                                boolean typeIsCustom,
                                                Set<String> declaredLayouts,
                                                List<Diagnostic> diagnostics) {
        int sl = rule.getStart().getLine() - 1;
        int si = rule.getStart().getCharPositionInLine();
        int ei = rule.getStop() != null
                ? rule.getStop().getCharPositionInLine() + rule.getStop().getText().length()
                : si + rule.getText().length();
        if (!isDetailView) {
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "Canvas layout 'source = ...' is not supported inside a quickview section",
                    DiagnosticsCodeRegistry.VIEW_CANVAS_IN_QUICK_VIEW.code()));
            return;
        }
        if (typeWasResolved && !typeIsCustom) {
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "Canvas layout 'source = ...' requires layout 'type = custom'",
                    DiagnosticsCodeRegistry.VIEW_CANVAS_REQUIRES_CUSTOM.code()));
            return;
        }
        String value = rule.labCon != null ? stripQuotes(rule.labCon.getText().trim()) : "";
        if (!value.isEmpty() && !declaredLayouts.isEmpty()
                && declaredLayouts.stream().noneMatch(value::equalsIgnoreCase)) {
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "Layout name '" + value + "' is not declared in customlayouts(...)",
                    DiagnosticsCodeRegistry.VIEW_LAYOUT_NAME_UNDECLARED.code()));
        }
    }

    private static void validateSelectedLayoutAttribute(AttributeRuleContext rule,
                                                        boolean typeWasResolved,
                                                        boolean typeIsCustom,
                                                        Set<String> declaredLayouts,
                                                        List<Diagnostic> diagnostics) {
        int sl = rule.getStart().getLine() - 1;
        int si = rule.getStart().getCharPositionInLine();
        int ei = rule.getStop() != null
                ? rule.getStop().getCharPositionInLine() + rule.getStop().getText().length()
                : si + rule.getText().length();
        if (typeWasResolved && !typeIsCustom) {
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "'selected layout = ...' requires layout 'type = custom'",
                    DiagnosticsCodeRegistry.VIEW_SELECTED_LAYOUT_REQUIRES_CUSTOM.code()));
            return;
        }
        String value = rule.labCon != null ? stripQuotes(rule.labCon.getText().trim()) : "";
        if (!value.isEmpty() && !declaredLayouts.isEmpty()
                && !declaredLayouts.contains(value)) {
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "Layout name '" + value + "' is not declared in customlayouts(...)",
                    DiagnosticsCodeRegistry.VIEW_LAYOUT_NAME_UNDECLARED.code()));
        }
    }

    private static void validateRelatedFieldDuplicate(DeviceSpecificViewLayoutBlockMappingContext block,
                                                      Set<String> seen,
                                                      List<Diagnostic> diagnostics) {
        for (AttributeRuleContext rule : block.attributeRule()) {
            List<IdentifierContext> ids = rule.identifier();
            if (ids == null || ids.size() < 2) {
                continue;
            }
            StringBuilder key = new StringBuilder();
            for (IdentifierContext id : ids) {
                key.append(id.getText().toLowerCase());
            }
            if (!"relatedfield".equals(key.toString())) {
                continue;
            }
            if (rule.labCon == null) {
                continue;
            }
            String value = stripQuotes(rule.labCon.getText().trim());
            if (value.isEmpty()) {
                continue;
            }
            if (!seen.add(value.toLowerCase())) {
                int sl = rule.getStart().getLine() - 1;
                int si = rule.getStart().getCharPositionInLine();
                int ei = rule.getStop() != null
                        ? rule.getStop().getCharPositionInLine() + rule.getStop().getText().length()
                        : si + rule.getText().length();
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Related field '" + value + "' is already used by another datablock in this layout",
                        DiagnosticsCodeRegistry.VIEW_RELATED_FIELD_REUSED.code()));
            }
        }
    }

    private static void validateBlockAttributes(DeviceSpecificViewLayoutBlockMappingContext block,
                                                List<Diagnostic> diagnostics) {
        for (AttributeRuleContext rule : block.attributeRule()) {
            List<IdentifierContext> ids = rule.identifier();
            if (ids == null || ids.isEmpty()) { continue; }

            StringBuilder keyBuilder = new StringBuilder();
            for (IdentifierContext id : ids) { keyBuilder.append(id.getText().toLowerCase()); }
            String key = keyBuilder.toString();
            String val = rule.labCon != null ? stripQuotes(rule.labCon.getText().trim()) : "";

            int sl = rule.getStart().getLine() - 1;
            int sc = rule.getStart().getCharPositionInLine();
            int ec = rule.getStop() != null
                    ? rule.getStop().getCharPositionInLine() + rule.getStop().getText().length()
                    : sc + rule.getText().length();

            switch (key) {
                case "title":
                    if (val.isEmpty()) {
                        diagnostics.add(createDiagnostic(sl, sc, ec,
                                "Datablock title must not be empty", DiagnosticsCodeRegistry.VIEW_DATABLOCK_TITLE_EMPTY.code()));
                    } else if (val.length() > MAX_DATABLOCK_TITLE_LENGTH) {
                        diagnostics.add(createDiagnostic(sl, sc, ec,
                                "Datablock title must not exceed "
                                        + MAX_DATABLOCK_TITLE_LENGTH + " characters", DiagnosticsCodeRegistry.VIEW_DATABLOCK_TITLE_TOO_LONG.code()));
                    }
                    break;
                case "displaytype":
                    if (!VALID_DISPLAY_TYPES.contains(val.toLowerCase())) {
                        diagnostics.add(createDiagnostic(sl, sc, ec,
                                "Invalid display type '" + val
                                        + "'; expected one of: auto, list, card", DiagnosticsCodeRegistry.VIEW_DATABLOCK_DISPLAY_TYPE_INVALID.code()));
                    }
                    break;
                case "recordsperrow":
                    if (!"custom".equalsIgnoreCase(val)) {
                        try {
                            int n = Integer.parseInt(val);
                            if (n < 0 || n > 5) {
                                diagnostics.add(createDiagnostic(sl, sc, ec,
                                        "records_per_row must be between 0 and 5", DiagnosticsCodeRegistry.VIEW_RECORDS_PER_ROW_INVALID.code()));
                            }
                        } catch (NumberFormatException ignored) {  }
                    }
                    break;
                case "recordwidth":
                    try {
                        int n = Integer.parseInt(val);
                        if (n < 0 || n >= 1000) {
                            diagnostics.add(createDiagnostic(sl, sc, ec,
                                    "record_width must be between 0 and 999", DiagnosticsCodeRegistry.VIEW_RECORD_WIDTH_INVALID.code()));
                        }
                    } catch (NumberFormatException ignored) {  }
                    break;
                default:
                    break;
            }
        }
    }

    private static void validateViewMenu(DeviceSpecificViewMenuContext menu,
                                         List<Diagnostic> diagnostics) {
        if (menu == null) { return; }
        DeviceSpecificViewMenuHeaderContext header = menu.deviceSpecificViewMenuHeader();
        if (header != null) {
            for (DeviceSpecificViewPermissionContext perm : header.deviceSpecificViewPermission()) {
                validateMenuPermission(perm, diagnostics);
            }
        }
        DeviceSpecificViewMenuRecordContext record = menu.deviceSpecificViewMenuRecord();
        if (record != null) {
            for (DeviceSpecificViewPermissionContext perm : record.deviceSpecificViewPermission()) {
                validateMenuPermission(perm, diagnostics);
            }
        }
    }

    public static void validateMenuPermission(DeviceSpecificViewPermissionContext perm,
                                              List<Diagnostic> diagnostics) {
        if (perm == null || perm.customActionAttribute() != null) { return; }
        if (perm.per != null) {

            if (perm.per.LONG_TEXT() != null) {
                int line = perm.per.getStart().getLine() - 1;
                int col  = perm.per.getStart().getCharPositionInLine();
                int end  = perm.per.getStop() != null
                        ? perm.per.getStop().getCharPositionInLine()
                                + perm.per.getStop().getText().length()
                        : col + perm.per.getText().length();
                diagnostics.add(createDiagnostic(line, col, end,
                        "'" + perm.per.getText()
                                + "' is not a valid system action name", DiagnosticsCodeRegistry.VIEW_SYSTEM_ACTION_INVALID.code()));
            }
            return;
        }
        if (perm.perType != null) {
            String actionName = perm.perType.getText();
            if ("custom".equalsIgnoreCase(actionName)) { return; }
            if (!VALID_SYSTEM_ACTION_NAMES.contains(actionName.toLowerCase())) {
                int line = perm.perType.getStart().getLine() - 1;
                int col  = perm.perType.getStart().getCharPositionInLine();
                int end  = col + actionName.length();
                diagnostics.add(createDiagnostic(line, col, end,
                        "'" + actionName + "' is not a valid system action name; a custom action is named in quotes, e.g. \""
                                + actionName.replace('_', ' ') + "\"", DiagnosticsCodeRegistry.VIEW_SYSTEM_ACTION_INVALID.code()));
            }
        }
    }

    private static void validateViewActions(DeviceSpecificViewActionContext actions,
                                            List<Diagnostic> diagnostics) {
        if (actions == null) { return; }
        for (DeviceSpecificViewActionTypesContext actionType : actions.deviceSpecificViewActionTypes()) {
            validateGestureType(actionType, diagnostics);
        }
    }

    private static void validateGestureType(DeviceSpecificViewActionTypesContext actionType,
                                            List<Diagnostic> diagnostics) {
        if (actionType == null) { return; }
        String gestureName;
        if (actionType.action != null) {

            gestureName = actionType.action.LONG_TEXT() != null
                    ? "onlongpress"
                    : "on" + actionType.action.getText().toLowerCase();
        } else {
            StringBuilder g = new StringBuilder("on");
            if (actionType.position != null) {
                g.append(actionType.position.getText().toLowerCase());
            }
            if (actionType.act != null) {
                g.append(actionType.act.getText().toLowerCase());
            }
            gestureName = g.toString();
        }
        if (!VALID_GESTURE_TYPES.contains(gestureName)) {
            int line = actionType.getStart().getLine() - 1;
            int col  = actionType.getStart().getCharPositionInLine();
            int end  = actionType.getStop() != null
                    ? actionType.getStop().getCharPositionInLine()
                            + actionType.getStop().getText().length()
                    : col + actionType.getText().length();
            diagnostics.add(createDiagnostic(line, col, end,
                    "'" + gestureName + "' is not a supported gesture type", DiagnosticsCodeRegistry.VIEW_GESTURE_INVALID.code()));
        }
    }

    private static boolean isRelatedBlock(DeviceSpecificViewLayoutBlockMappingContext block) {
        if (!block.otherAppRelatedBockFieldWithCri().isEmpty()) {
            return true;
        }
        for (AttributeRuleContext rule : block.attributeRule()) {
            List<IdentifierContext> ids = rule.identifier();
            if (ids == null || ids.size() < 2) {
                continue;
            }

            StringBuilder key = new StringBuilder();
            for (IdentifierContext id : ids) {
                key.append(id.getText().toLowerCase());
            }
            if ("relatedfield".equals(key.toString())) {
                return true;
            }
        }
        return false;
    }

    private static void validateViewLinkName(ComponentNameContext nameCtx,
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
                    "View link name must not be empty", DiagnosticsCodeRegistry.VIEW_LINK_NAME_EMPTY.code()));
            return;
        }
        if (!VALID_LINK_NAME.matcher(raw).matches()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "View link name '" + raw + "' is invalid. "
                            + "It must start with a letter and contain only letters, digits, or underscores.",
                    DiagnosticsCodeRegistry.VIEW_LINK_NAME_INVALID.code()));
        }
        if (raw.length() > MAX_NAME_LENGTH) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "View link name must not exceed " + MAX_NAME_LENGTH + " characters", DiagnosticsCodeRegistry.VIEW_LINK_NAME_TOO_LONG.code()));
        }
    }

    private static void cacheViewLinkName(ComponentNameContext nameCtx, String formName,
                                          FileContentsTracker fileContentsTracker, URI documentURI) {
        cacheViewLinkName(nameCtx, formName, null, null, fileContentsTracker, documentURI);
    }

    private static void cacheViewLinkName(ComponentNameContext nameCtx, String formName,
                                          Set<String> columnNames,
                                          FileContentsTracker fileContentsTracker, URI documentURI) {
        cacheViewLinkName(nameCtx, formName, columnNames, null, fileContentsTracker, documentURI);
    }

    private static void cacheViewLinkName(ComponentNameContext nameCtx, String formName,
                                          Set<String> columnNames,
                                          List<CustomActionEntry> customActions,
                                          FileContentsTracker fileContentsTracker, URI documentURI) {
        if (nameCtx == null || formName == null || fileContentsTracker == null) {
            return;
        }
        String viewLinkName = stripQuotes(nameCtx.getText());
        if (viewLinkName.isEmpty()) {
            return;
        }
        WorkspaceSymbolTable st = fileContentsTracker.getSymbolTable();
        st.addViewNameForForm(formName, viewLinkName, documentURI);
        boolean hasColumns = columnNames != null && !columnNames.isEmpty();
        boolean hasActions = customActions != null && !customActions.isEmpty();
        if (hasColumns || hasActions) {
            ReportSymbol symbol = new ReportSymbol(viewLinkName, formName);
            if (hasColumns) {
                for (String col : columnNames) {
                    symbol.addColumnName(col);
                }
            }
            if (hasActions) {
                for (CustomActionEntry action : customActions) {
                    symbol.addCustomAction(action);
                }
            }
            st.putReportSymbol(formName, symbol, documentURI);
        }
    }

    private static void cacheCustomLayouts(ComponentNameContext nameCtx, java.util.Map<String, List<String>> layouts,
                                           boolean definitionLayouts,
                                           FileContentsTracker fileContentsTracker, URI documentURI) {
        if (nameCtx == null || fileContentsTracker == null) {
            return;
        }
        ReportSymbol symbol = fileContentsTracker.getSymbolTable().getReportSymbol(stripQuotes(nameCtx.getText()), documentURI);
        if (symbol != null) {
            layouts.forEach(symbol::putCustomLayoutFields);
            symbol.setDefinitionLayouts(definitionLayouts);
        }
    }

    private static void validateViewDisplayName(ViewDisplayNameContext ctx,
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
                    "View display name must not be empty", DiagnosticsCodeRegistry.VIEW_DISPLAY_NAME_EMPTY.code()));
            return;
        }
        if (value.length() > MAX_DISPLAY_NAME_LENGTH) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "View display name must not exceed " + MAX_DISPLAY_NAME_LENGTH + " characters",
                    DiagnosticsCodeRegistry.VIEW_DISPLAY_NAME_TOO_LONG.code()));
        }
    }

    private static String resolveFormName(ViewDisplaydetailsContext dispDet) {
        if (dispDet == null || dispDet.nme == null) {
            return null;
        }
        FormPathContext fp = dispDet.nme.formPath();
        if (fp == null) {
            return null;
        }
        List<IdentifierContext> ids = fp.identifier();
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        return ids.get(ids.size() - 1).getText();
    }

    private static void validateViewFromForm(ViewDisplaydetailsContext dispDet,
                                             String formName,
                                             FileContentsTracker fileContentsTracker,
                                             List<Diagnostic> diagnostics,
                                             URI documentURI) {
        if (dispDet == null || dispDet.nme == null || formName == null) {
            return;
        }
        FormPathContext fp = dispDet.nme.formPath();
        if (fp == null) {
            return;
        }
        List<IdentifierContext> ids = fp.identifier();
        if (ids == null || ids.isEmpty()) {
            return;
        }
        IdentifierContext formCtx = ids.get(ids.size() - 1);
        int startLine  = formCtx.getStart().getLine() - 1;
        int startIndex = formCtx.getStart().getCharPositionInLine();
        int endIndex   = startIndex + formName.length();

        if (fileContentsTracker != null && fileContentsTracker.isWorkspaceLoaded()) {
            WorkspaceSymbolTable st = fileContentsTracker.getSymbolTable();
            boolean found = st.formExists(null, formName)
                    || st.getURIForFormNameInApp(formName, documentURI) != null
                    || formExistsInSymbolTable(fileContentsTracker, formName, documentURI);
            if (!found) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Form '" + formName + "' does not exist in the application", DiagnosticsCodeRegistry.VIEW_FORM_NOT_FOUND.code()));
                return;
            }

            FormSymbol basedOnForm = ids.size() == 1
                    ? st.resolveFormSymbol(formName, documentURI) : null;
            if (basedOnForm != null && basedOnForm.getSourceUri() != null) {
                String docComponent = componentDirName(documentURI);
                String formComponent = componentDirName(basedOnForm.getSourceUri());
                if (docComponent != null && formComponent != null
                        && !docComponent.equalsIgnoreCase(formComponent)) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "Form '" + formName + "' belongs to the '" + formComponent
                                    + "' component directory, but this report is stored under '"
                                    + docComponent + "'. A report based on '" + formName
                                    + "' must be located under that form's own component directory.",
                            DiagnosticsCodeRegistry.VIEW_FORM_IN_OTHER_COMPONENT_DIR.code()));
                }
            }
        }
    }

    private static String componentDirName(URI uri) {
        if (uri == null || uri.getPath() == null) {
            return null;
        }
        String[] parts = uri.getPath().replace('\\', '/').split("/");
        for (int i = 0; i + 1 < parts.length; i++) {
            if (CreatorApplicationDirectorySchema.COMPONENTS_DIR.equalsIgnoreCase(parts[i]) && !parts[i + 1].isEmpty()) {
                return parts[i + 1];
            }
        }
        return null;
    }

    private static Set<String> buildViewColumnNames(ViewDisplaydetailsContext dispDet) {
        Set<String> names = com.zoho.deluge.langserver.v1.compiler.application.symboltable.LinkNameMap.newSet();
        if (dispDet == null) {
            return names;
        }
        for (ViewColumnDefContext colDef : dispDet.viewColumnDef()) {
            if (colDef.colName == null) {
                continue;
            }
            List<ViewColNameContext> parts = colDef.colName.viewColName();
            if (parts == null || parts.isEmpty()) {
                continue;
            }

            String colName = buildCompoundColName(parts);
            if (colName != null && !colName.isEmpty()) {
                names.add(colName);
            }

            if (colDef.attr != null) {
                for (ViewSubMergeFieldsContext smf : colDef.attr.viewSubMergeFields()) {
                    for (FetchFieldContext ff : smf.dispName) {
                        List<IdentifierContext> ids = ff.identifier();
                        if (ids != null && ids.size() == 2) {
                            String dotKey = ids.get(0).getText() + "." + ids.get(1).getText();
                            names.add(dotKey);
                        }
                    }
                }
            }
        }
        return names;
    }

    private static String buildCompoundColName(List<ViewColNameContext> parts) {
        if (parts == null || parts.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            String part = extractColName(parts.get(i));
            if (part == null || part.isEmpty()) {
                return null;
            }
            if (i > 0) {
                sb.append('.');
            }
            sb.append(part);
        }
        return sb.toString();
    }

    private static void validateViewColumns(ViewDisplaydetailsContext dispDet,
                                            String formName,
                                            FileContentsTracker fileContentsTracker,
                                            List<Diagnostic> diagnostics,
                                            URI documentURI) {
        if (dispDet == null || formName == null) {
            return;
        }
        Set<String> formFields = fileContentsTracker != null
                ? fileContentsTracker.getSymbolTable().getFormFieldsInApp(formName, documentURI)
                : null;

        Set<String> simpleColsSeen = new HashSet<>();

        java.util.Map<String, Set<String>> dotColsSeen = new java.util.HashMap<>();

        AppSymbolTable appTable = (fileContentsTracker != null && fileContentsTracker.getSymbolTable() != null)
                ? fileContentsTracker.getSymbolTable().getAppForDocument(documentURI) : null;

        for (ViewColumnDefContext colDef : dispDet.viewColumnDef()) {
            if (colDef.colName == null) {
                continue;
            }
            validateColumnName(colDef, formName, formFields, fileContentsTracker, documentURI, diagnostics);
            validateColumnDuplicate(colDef.colName, simpleColsSeen, dotColsSeen, diagnostics);
            validateColumnDisplayName(colDef.viewDispName(), diagnostics);
            validateColumnReferenceView(colDef.attr, fileContentsTracker, diagnostics, documentURI);
            validateColumnEnableValues(colDef.attr, diagnostics);
            validateColumnDisplayFormatSubfields(colDef.attr, diagnostics);
            validateColumnEncryptionFormat(colDef.attr, diagnostics);
            validateColumnFieldTypeProperties(colDef, formName, appTable, diagnostics);
            validateColumnPropertySet(colDef, formName, appTable, diagnostics);
            validateColumnFieldTypeSupported(colDef, formName, appTable, diagnostics);
            validateSubFormColumnFieldType(colDef, formName, appTable, diagnostics);
        }
    }

    private static void validateSubFormColumnFieldType(ViewColumnDefContext colDef, String formName,
                                                       AppSymbolTable appTable, List<Diagnostic> diagnostics) {
        if (appTable == null || formName == null || colDef.colName == null) {
            return;
        }
        List<ViewColNameContext> parts = colDef.colName.viewColName();
        if (parts == null || parts.size() != 2) {
            return;
        }
        FormSymbol formSym = appTable.getForm(formName);
        FieldSymbol grid = formSym != null ? formSym.getField(extractColName(parts.get(0))) : null;
        if (grid == null || !grid.isSubFormField()) {
            return;
        }
        String subName = extractColName(parts.get(1));
        FieldSymbol sub;
        if (grid.getInlineSubFormFields() != null) {
            sub = grid.getInlineSubFormFields().get(subName);
        } else {
            FormSymbol refForm = grid.getLookupFormName() != null ? appTable.getForm(grid.getLookupFormName()) : null;
            sub = refForm != null ? refForm.getField(subName) : null;
        }
        if (sub == null) {
            return;
        }
        String type = sub.getFieldType() != null ? sub.getFieldType().toLowerCase().replace(" ", "") : "";
        boolean multiFileUpload = sub.isMultiFileField() && type.startsWith("upload");
        if (!sub.isBarcodeField() && !sub.isMultiImageField() && !multiFileUpload) {
            return;
        }
        String dispName = colDef.viewDispName() != null && colDef.viewDispName().dispName != null
                ? stripQuotes(colDef.viewDispName().dispName.getText())
                : sub.getDisplayName() != null ? sub.getDisplayName() : subName;
        int sl = colDef.colName.getStart().getLine() - 1;
        int si = colDef.colName.getStart().getCharPositionInLine();
        diagnostics.add(createDiagnostic(sl, si, si + colDef.colName.getText().length(),
                "'" + dispName + "' field is not supported as a display field in the subform ("
                        + (sub.isBarcodeField() ? "barcode" : multiFileUpload ? "multi-file upload" : "multi-image")
                        + " field)",
                DiagnosticsCodeRegistry.VIEW_SUBFORM_COLUMN_FIELD_UNSUPPORTED.code()));
    }

    private static void validateColumnFieldTypeSupported(ViewColumnDefContext colDef, String formName,
                                                         AppSymbolTable appTable, List<Diagnostic> diagnostics) {
        if (appTable == null || formName == null || colDef.colName == null) {
            return;
        }
        List<ViewColNameContext> parts = colDef.colName.viewColName();
        if (parts == null || parts.isEmpty() || parts.size() > 2) {
            return;
        }
        FormSymbol formSym = appTable.getForm(formName);
        FieldSymbol fieldSym = formSym != null ? formSym.getField(extractColName(parts.get(0))) : null;
        if (fieldSym != null && parts.size() == 2) {
            FormSymbol refForm = fieldSym.isLookup() && fieldSym.getLookupFormName() != null
                    ? appTable.getForm(fieldSym.getLookupFormName()) : null;
            fieldSym = refForm != null ? refForm.getField(extractColName(parts.get(1))) : null;
        }
        if (fieldSym == null) {
            return;
        }
        if ("section".equalsIgnoreCase(fieldSym.getFieldType()) || fieldSym.isNotesField()) {
            int sl = colDef.colName.getStart().getLine() - 1;
            int si = colDef.colName.getStart().getCharPositionInLine();
            diagnostics.add(createDiagnostic(sl, si, si + colDef.colName.getText().length(),
                    "'" + colDef.colName.getText() + "' is a " + fieldSym.getFieldType()
                            + " field; this field type cannot be used in a report",
                    DiagnosticsCodeRegistry.VIEW_COLUMN_FIELD_TYPE_UNSUPPORTED.code()));
        }
    }

    private static final Set<String> VALID_DATE_DISPLAY_FORMATS = new HashSet<>(java.util.Arrays.asList(
            "fulldate", "dayofmonth", "month", "year", "weekday", "monthandyear", "dateonly", "timeonly"
    ));

    private static final Set<String> INVALID_DATE_ONLY_FORMATS = new HashSet<>(java.util.Arrays.asList(
            "dateonly", "timeonly"
    ));

    private static final Set<String> VALID_CHOICE_DELIMITERS = new HashSet<>(java.util.Arrays.asList(
            "newline", "comma"
    ));

    private static final Set<String> VALID_RICHTEXT_FORMATS = new HashSet<>(java.util.Arrays.asList(
            "html", "plaintext"
    ));

    private static void validateColumnFieldTypeProperties(ViewColumnDefContext colDef,
                                                          String formName,
                                                          AppSymbolTable appTable,
                                                          List<Diagnostic> diagnostics) {
        if (colDef == null || colDef.attr == null || appTable == null || formName == null) {
            return;
        }

        List<ViewColNameContext> parts = colDef.colName != null ? colDef.colName.viewColName() : null;
        if (parts == null || parts.isEmpty()) { return; }
        if (parts.size() > 1) { return; }
        String fieldName = extractColName(parts.get(0));
        if (fieldName == null || fieldName.isEmpty()) { return; }

        FormSymbol formSym = appTable.getForm(formName);
        if (formSym == null) { return; }
        FieldSymbol fieldSym = formSym.getField(fieldName);
        if (fieldSym == null) { return; }

        String fieldType = fieldSym.getFieldType();
        if (fieldType == null) { return; }
        String ft = fieldType.toLowerCase();

        for (AttributeRuleContext rule : colDef.attr.attributeRule()) {
            List<IdentifierContext> ids = rule.identifier();
            if (ids == null || ids.isEmpty() || rule.labCon == null) { continue; }
            String attrKey = ids.get(0).getText();
            if (attrKey == null) { continue; }
            String attrKeyLow = attrKey.toLowerCase();
            String rawVal = rule.labCon.getText();
            String val = stripQuotes(rawVal).toLowerCase();

            int sl = rule.labCon.getStart().getLine() - 1;
            int si = rule.labCon.getStart().getCharPositionInLine();
            int ei = si + rawVal.length();

            if ("displayformat".equals(attrKeyLow)) {
                if (ft.equals("date") || ft.equals("datetime")) {
                    if (!VALID_DATE_DISPLAY_FORMATS.contains(val)) {
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "Invalid date display format '" + val + "'. Valid values: "
                                        + "fulldate, dayofmonth, month, year, weekday, monthandyear, dateonly, timeonly",
                                DiagnosticsCodeRegistry.VIEW_DISPLAY_FORMAT_INVALID.code()));
                    } else if (ft.equals("date") && INVALID_DATE_ONLY_FORMATS.contains(val)) {
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "'" + val + "' is not valid for a date-only field. "
                                        + "Use fulldate, dayofmonth, month, year, weekday, or monthandyear",
                                DiagnosticsCodeRegistry.VIEW_DISPLAY_FORMAT_INVALID.code()));
                    }
                } else if (ft.equals("richtext")) {
                    if (!VALID_RICHTEXT_FORMATS.contains(val)) {
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "Invalid rich-text display format '" + val + "'. Valid values: html, plaintext",
                                DiagnosticsCodeRegistry.VIEW_DISPLAY_FORMAT_INVALID.code()));
                    }
                } else if (ft.equals("name") || ft.equals("address")) {

                    String subfieldVal = stripQuotes(rawVal);
                    if (!VALID_COMPOSITE_SUBFIELDS.contains(subfieldVal)) {
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "'" + subfieldVal + "' is not a valid composite sub-field. "
                                        + "Valid NAME sub-fields: prefix, first_name, last_name, suffix. "
                                        + "Valid ADDRESS sub-fields: address_line_1, address_line_2, "
                                        + "district_city, state_province, postal_Code, "
                                        + "country, latitude, longitude",
                                DiagnosticsCodeRegistry.VIEW_FIELD_TYPE_INVALID.code()));
                    }
                }
            } else if ("choicedelimiter".equals(attrKeyLow)) {
                if (ft.equals("multiselect") || ft.equals("checkboxes")) {
                    if (!VALID_CHOICE_DELIMITERS.contains(val)) {
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "Invalid choice delimiter '" + val + "'. Valid values: newline, comma",
                                DiagnosticsCodeRegistry.VIEW_DISPLAY_FORMAT_INVALID.code()));
                    }
                }
            } else if("encryption".equals(attrKeyLow) &&ids.get(1)!=null && "format".equals(ids.get(1).getText())) {
                   diagnostics.add(createDiagnostic(sl, si, ei,
                           "Invalid encryption format '" + val + "'. Valid values: show all, show first, show last, hide all, hide first and hide last",
                           DiagnosticsCodeRegistry.VIEW_DISPLAY_FORMAT_INVALID.code()));
            }

        }
    }

    private static void validateColumnEncryptionFormat(ViewColumnPropContext prop,
                                                       List<Diagnostic> diagnostics) {
        if (prop == null) {
            return;
        }
        for (EncryptDispFormatContext encCtx : prop.encryptDispFormat()) {
            EncryptDispTypesContext disptype = encCtx.disptype;
            if (disptype == null) {

                int sl = encCtx.getStart().getLine() - 1;
                int si = encCtx.getStart().getCharPositionInLine();
                int ei = encCtx.getStop().getCharPositionInLine() + encCtx.getStop().getText().length();
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Invalid encryption format. Use 'show all', 'hide all', "
                                + "'show first N characters' or 'show last N characters'",
                        DiagnosticsCodeRegistry.VIEW_ENCRYPTION_FORMAT_INVALID.code()));
                continue;
            }
            if (disptype.HIDE() == null
                    || (disptype.FIRST() == null && disptype.LAST() == null)) {
                continue;
            }

            int sl = disptype.getStart().getLine() - 1;
            int si = disptype.getStart().getCharPositionInLine();
            int ei = disptype.getStop().getCharPositionInLine()
                    + disptype.getStop().getText().length();
            String which = disptype.FIRST() != null ? "first" : "last";
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "'hide " + which + "' is not a valid encryption display format. "
                            + "Use 'hide all', 'show all', 'show first', or 'show last'",
                    DiagnosticsCodeRegistry.VIEW_ENCRYPTION_FORMAT_INVALID.code()));
        }
    }

    private static void validateColumnName(ViewColumnDefContext columnDefContext,
                                           String formName,
                                           Set<String> formFields,
                                           FileContentsTracker fileContentsTracker,
                                           URI documentURI,
                                           List<Diagnostic> diagnostics) {

        ViewColumnNameContext colName = columnDefContext.colName;
        List<ViewColNameContext> parts = colName.viewColName();
        if (parts == null || parts.isEmpty()) {
            return;
        }

        ViewColNameContext firstPart = parts.get(0);
        String firstName = extractColName(firstPart);
        if (firstName == null || firstName.isEmpty()) {
            return;
        }
        int startLine  = firstPart.getStart().getLine() - 1;
        int startIndex = firstPart.getStart().getCharPositionInLine();
        int endIndex   = firstPart.getStop().getCharPositionInLine()
                + firstPart.getStop().getText().length();

        if (fileContentsTracker != null) {
            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName, firstName);
        }

        boolean blueprintColumn = parts.size() >= 2 && "Blueprint".equals(firstName);
        if (formFields != null && !formFields.contains(firstName) && !blueprintColumn
                && !ExpressionValidator.isCreatorSystemField(firstName)) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Field '" + firstName + "' does not exist in form '" + formName + "'",
                    DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code()));
        }

        var linkEnabled = columnDefContext.attr != null
                ? columnDefContext.attr.isLinkEnabled() : null;
        var linkEnabledValue = linkEnabled != null && !linkEnabled.isEmpty()
                ? linkEnabled.getLast().BOOLEAN_CONSTANT() : null;
        AppSymbolTable linkAppTable = fileContentsTracker != null
                ? fileContentsTracker.getAppSymbolTable(documentURI) : null;
        if (linkEnabledValue != null && "true".equalsIgnoreCase(linkEnabledValue.getText())
                && linkAppTable != null)
        {
            FormSymbol formSymbol = linkAppTable.getForm(formName);
            if(formSymbol!=null)
            {
                FieldSymbol fieldSymbol = formSymbol.getField(firstName);

                if(fieldSymbol!=null && (parts.size() == 1 || !fieldSymbol.hasInlineSubFormFields())){
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "link enabled only supported for inline sub-form field",
                            DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code()));
                }
            }

        }
        if (parts.size() >= 2 && fileContentsTracker != null) {
            validateColumnSubField(firstName, parts.get(1), formName, fileContentsTracker, documentURI, diagnostics);
        }
    }

    private static void validateColumnSubField(String baseName, ViewColNameContext subPart, String formName,
                                               FileContentsTracker fileContentsTracker, URI documentURI,
                                               List<Diagnostic> diagnostics) {
        String subName = extractColName(subPart);
        var appTable = fileContentsTracker.getAppSymbolTable(documentURI);
        FormSymbol form = appTable != null ? appTable.getForm(formName) : null;
        FieldSymbol base = form != null ? form.getField(baseName) : null;
        if (subName == null || subName.isEmpty() || base == null) {
            return;
        }
        boolean exists;
        if (base.isCompositeField()) {
            exists = base.getCompositeSubFields().stream().anyMatch(subName::equalsIgnoreCase);
        } else if (base.isLookup()) {
            FormSymbol lookupForm = appTable.getForm(base.getLookupFormName());
            if (lookupForm == null) {
                return;
            }
            exists = lookupForm.getField(subName) != null || ExpressionValidator.isCreatorSystemField(subName);
        } else {
            return;
        }
        if (!exists) {
            int line = subPart.getStart().getLine() - 1;
            int start = subPart.getStart().getCharPositionInLine();
            int end = subPart.getStop().getCharPositionInLine() + subPart.getStop().getText().length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "Field '" + subName + "' does not exist in form '" + baseName + "'",
                    DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code()));
        }
    }

    private static void validateColumnReferenceView(ViewColumnPropContext prop,
                                                    FileContentsTracker fileContentsTracker,
                                                    List<Diagnostic> diagnostics,
                                                    URI documentURI) {
        if (prop == null) {
            return;
        }
        for (ReferenceViewContext refView : prop.referenceView()) {
            if (refView.viewLinkName == null) {
                continue;
            }
            String viewName = refView.viewLinkName.getText();
            int startLine  = refView.viewLinkName.getStart().getLine() - 1;
            int startIndex = refView.viewLinkName.getStart().getCharPositionInLine();
            int endIndex   = startIndex + viewName.length();

            if (fileContentsTracker != null) {

                fileContentsTracker.getSymbolTable().recordViewReference(documentURI, null, viewName);
                fileContentsTracker.getSymbolTable().recordFormReference(documentURI, viewName);
            }
            if (fileContentsTracker != null && fileContentsTracker.isWorkspaceLoaded()) {
                WorkspaceSymbolTable st = fileContentsTracker.getSymbolTable();
                boolean found = st.viewExistsInApp(viewName, documentURI)
                        || st.getURIForFormNameInApp(viewName, documentURI) != null;
                if (!found) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "View '" + viewName + "' does not exist in the application", DiagnosticsCodeRegistry.VIEW_REFERENCED_VIEW_NOT_FOUND.code()));
                }
            }
        }
    }

    private static void validateColumnEnableValues(ViewColumnPropContext prop,
                                                   List<Diagnostic> diagnostics) {
        if (prop == null) {
            return;
        }
        for (CompositeFieldsDisplayFormatsContext enableCtx : prop.compositeFieldsDisplayFormats()) {
            for (IdentifierContext valCtx : enableCtx.identifier()) {
                String value = valCtx.getText();
                if (!VALID_ENABLE_VALUES.contains(value.toLowerCase())) {
                    int sl = valCtx.getStart().getLine() - 1;
                    int si = valCtx.getStart().getCharPositionInLine();
                    int ei = si + value.length();
                    diagnostics.add(createDiagnostic(sl, si, ei,
                            "'" + value + "' is not a valid enable value for a view column. "
                                    + "Valid values: Link_to_Map, Show_As_Text, "
                                    + "Show_As_Decimal_Coordinates, Show_As_DMS_Coordinates, "
                                    + "LastName_FirstName, FirstName_LastName, Static_Map_plot",
                            DiagnosticsCodeRegistry.VIEW_COLUMN_OPTION_INVALID.code()));
                }
            }
        }
    }

    private static void validateColumnDisplayFormatSubfields(ViewColumnPropContext prop,
                                                             List<Diagnostic> diagnostics) {
        if (prop == null) {
            return;
        }
        for (LookupDisplayFormatContext fmtCtx : prop.lookupDisplayFormat()) {
            if (fmtCtx.dispOpt == null) {
                continue;
            }
            for (LookupDisplayOptSingleEleContext ele : fmtCtx.dispOpt.lookupDisplayOptSingleEle()) {

                if (ele.DOUBLE_QOUTE_CONSTANT() != null) {
                    continue;
                }

                List<IdentifierContext> ids = ele.identifier();
                if (ids == null || ids.isEmpty()) {
                    continue;
                }
                IdentifierContext subfieldCtx = ids.get(ids.size() - 1);
                String subfield = subfieldCtx.getText();
                if (!VALID_COMPOSITE_SUBFIELDS.contains(subfield)) {
                    int sl = subfieldCtx.getStart().getLine() - 1;
                    int si = subfieldCtx.getStart().getCharPositionInLine();
                    int ei = si + subfield.length();
                    diagnostics.add(createDiagnostic(sl, si, ei,
                            "'" + subfield + "' is not a valid composite sub-field. "
                                    + "Valid NAME sub-fields: prefix, first_name, last_name, suffix. "
                                    + "Valid ADDRESS sub-fields: address_line_1, address_line_2, "
                                    + "district_city, state_province, postal_Code, "
                                    + "country, latitude, longitude",
                            DiagnosticsCodeRegistry.VIEW_FIELD_TYPE_INVALID.code()));
                }
            }
        }
    }

    private static void validateSortColumns(ViewSortByContext sortBy,
                                            String formName,
                                            Set<String> viewColNames,
                                            FileContentsTracker fileContentsTracker,
                                            List<Diagnostic> diagnostics,
                                            URI documentURI) {
        if (sortBy == null || formName == null) {
            return;
        }
        Set<String> formFields = fileContentsTracker != null
                ? fileContentsTracker.getSymbolTable().getFormFieldsInApp(formName, documentURI)
                : null;
        Set<String> seenSortCols = new HashSet<>();
        for (ViewSortColumnContext sc : sortBy.viewSortColumn()) {
            validateSortGroupColumn(sc.col, formName, formFields, viewColNames, "sort", DiagnosticsCodeRegistry.VIEW_SORT_COLUMN_NOT_IN_VIEW.code(), fileContentsTracker, documentURI, diagnostics);
            validateSortGroupColumnDuplicate(sc.col, seenSortCols, "sort", DiagnosticsCodeRegistry.VIEW_SORT_COLUMN_INVALID.code(), diagnostics);
            validateSortGroupFieldType(sc.col, formName, true, fileContentsTracker, documentURI, diagnostics);
        }
    }

    private static void validateGroupColumns(ViewGroupByContext groupBy,
                                             String formName,
                                             Set<String> viewColNames,
                                             FileContentsTracker fileContentsTracker,
                                             List<Diagnostic> diagnostics,
                                             URI documentURI) {
        if (groupBy == null || formName == null) {
            return;
        }
        Set<String> formFields = fileContentsTracker != null
                ? fileContentsTracker.getSymbolTable().getFormFieldsInApp(formName, documentURI)
                : null;
        Set<String> seenGroupCols = new HashSet<>();
        for (ViewSortColumnContext sc : groupBy.viewSortColumn()) {
            validateSortGroupColumn(sc.col, formName, formFields, viewColNames, "group", DiagnosticsCodeRegistry.VIEW_GROUP_COLUMN_NOT_IN_VIEW.code(), fileContentsTracker, documentURI, diagnostics);
            validateSortGroupColumnDuplicate(sc.col, seenGroupCols, "group", DiagnosticsCodeRegistry.VIEW_GROUP_COLUMN_DUPLICATE.code(), diagnostics);
            validateSortGroupFieldType(sc.col, formName, false, fileContentsTracker, documentURI, diagnostics);
        }
    }

    private static void validateCustomOrderLimit(ViewSortByContext sortBy, ViewGroupByContext groupBy,
                                                 List<Diagnostic> diagnostics) {
        List<ViewSortColumnContext> cols = new ArrayList<>();
        if (sortBy != null) {
            cols.addAll(sortBy.viewSortColumn());
        }
        if (groupBy != null) {
            cols.addAll(groupBy.viewSortColumn());
        }
        Set<String> customFields = new HashSet<>();
        for (ViewSortColumnContext sc : cols) {
            if (sc.col == null || sc.ordType == null
                    || (sc.ordType.CUSTOM() == null && sc.ordType.customSortOderDef() == null)) {
                continue;
            }
            IdentifierContext id = sc.col.identifier() != null ? sc.col.identifier()
                    : sc.col.fetchField() != null && !sc.col.fetchField().identifier().isEmpty()
                    ? sc.col.fetchField().identifier(0) : null;
            if (id == null) {
                continue;
            }
            customFields.add(id.getText());
            if (customFields.size() > 2) {
                int line = sc.getStart().getLine() - 1;
                int start = sc.getStart().getCharPositionInLine();
                diagnostics.add(createDiagnostic(line, start, start + sc.col.getText().length(),
                        "More than two fields use a custom order in sort by / group by ('" + id.getText()
                                + "' is the third); at most two custom-order fields are allowed",
                        DiagnosticsCodeRegistry.VIEW_CUSTOM_ORDER_LIMIT_EXCEEDED.code()));
                return;
            }
        }
    }

    private static void validateSortGroupColumn(SortColumnContext col,
                                                String formName,
                                                Set<String> formFields,
                                                Set<String> viewColNames,
                                                String kind,
                                                String visibilityCode,
                                                FileContentsTracker fileContentsTracker,
                                                URI documentURI,
                                                List<Diagnostic> diagnostics) {
        if (col == null) {
            return;
        }
        String fieldName = null;
        int startLine, startIndex, endIndex;
        boolean isDotNotation = false;

        if (col.identifier() != null) {
            IdentifierContext id = col.identifier();
            fieldName  = id.getText();
            startLine  = id.getStart().getLine() - 1;
            startIndex = id.getStart().getCharPositionInLine();
            endIndex   = startIndex + fieldName.length();
        } else if (col.fetchField() != null) {
            FetchFieldContext ff = col.fetchField();
            List<IdentifierContext> ids = ff.identifier();
            if (ids == null || ids.isEmpty()) {
                return;
            }

            IdentifierContext id = ids.get(0);
            fieldName  = id.getText();
            startLine  = id.getStart().getLine() - 1;
            startIndex = id.getStart().getCharPositionInLine();
            endIndex   = startIndex + fieldName.length();
            isDotNotation = true;
        } else {
            return;
        }

        if (fileContentsTracker != null) {
            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName, fieldName);
        }
        if (formFields != null && !formFields.contains(fieldName)
                && !ExpressionValidator.isCreatorSystemField(fieldName)) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Field '" + fieldName + "' does not exist in form '" + formName + "'",
                    DiagnosticsCodeRegistry.VIEW_SORT_GROUP_FIELD_NOT_IN_FORM.code()));
            return;
        }

        if (!isDotNotation && !viewColNames.isEmpty()
                && !viewColNames.contains(fieldName)
                ) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "The " + kind + " column '" + fieldName + "' must be included as a view column",
                    visibilityCode));
        } else if (isDotNotation && !viewColNames.isEmpty() && col.fetchField().identifier().size() == 2) {
            validateDottedSortGroupColumn(col.fetchField(), formName, viewColNames, kind, visibilityCode,
                    fileContentsTracker, documentURI, diagnostics);
        }
    }

    private static void validateDottedSortGroupColumn(FetchFieldContext ff, String formName, Set<String> viewColNames,
                                                      String kind, String visibilityCode,
                                                      FileContentsTracker fileContentsTracker, URI documentURI,
                                                      List<Diagnostic> diagnostics) {
        AppSymbolTable appTable = fileContentsTracker != null ? fileContentsTracker.getAppSymbolTable(documentURI) : null;
        FormSymbol form = appTable != null ? appTable.getForm(formName) : null;
        String base = ff.identifier(0).getText();
        String sub = ff.identifier(1).getText();
        FieldSymbol baseField = form != null ? form.getField(base) : null;
        if (baseField == null) {
            return;
        }
        int line = ff.getStart().getLine() - 1;
        int start = ff.getStart().getCharPositionInLine();
        int end = start + ff.getText().length();
        if (baseField.isCompositeField()) {
            if (!viewColNames.contains(base)) {
                diagnostics.add(createDiagnostic(line, start, end,
                        "The " + kind + " column '" + base + "' must be included as a view column",
                        visibilityCode));
            } else if (baseField.getCompositeSubFields().stream().noneMatch(sub::equalsIgnoreCase)
                    && !"latitude".equalsIgnoreCase(sub) && !"longitude".equalsIgnoreCase(sub)) {
                diagnostics.add(createDiagnostic(line, start, end,
                        "Subfield '" + sub + "' of composite field '" + base + "' does not exist in this form",
                        DiagnosticsCodeRegistry.VIEW_SORT_GROUP_SUBFIELD_NOT_EXIST.code()));
            }
        } else if (!viewColNames.contains(base + "." + sub)) {
            diagnostics.add(createDiagnostic(line, start, end,
                    "The " + kind + " column '" + base + "." + sub + "' must be included as a view column",
                    visibilityCode));
        }
    }

    private static void validateSortGroupColumnDuplicate(SortColumnContext col,
                                                          Set<String> seen,
                                                          String kind,
                                                          String code,
                                                          List<Diagnostic> diagnostics) {
        if (col == null) {
            return;
        }
        String fieldName = null;
        int startLine, startIndex, endIndex;

        if (col.identifier() != null) {
            IdentifierContext id = col.identifier();
            fieldName  = id.getText();
            startLine  = id.getStart().getLine() - 1;
            startIndex = id.getStart().getCharPositionInLine();
            endIndex   = startIndex + fieldName.length();
        } else if (col.fetchField() != null) {
            FetchFieldContext ff = col.fetchField();
            List<IdentifierContext> ids = ff.identifier();
            if (ids == null || ids.isEmpty()) {
                return;
            }
            IdentifierContext id = ids.get(0);
            fieldName  = id.getText();
            startLine  = id.getStart().getLine() - 1;
            startIndex = id.getStart().getCharPositionInLine();
            endIndex   = startIndex + fieldName.length();
        } else {
            return;
        }

        if (!seen.add(fieldName.toLowerCase())) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Field '" + fieldName + "' is already specified in " + kind + " columns",
                    code));
        }
    }

    private static void validateCustomFilterDuplicates(FilterContext filter,
                                                        List<Diagnostic> diagnostics) {
        if (filter == null) {
            return;
        }

        Set<String> seenFields = new HashSet<>();
        for (IdentifierContext id : filter.identifier()) {
            String fieldName = id.getText();
            if (!seenFields.add(fieldName)) {
                int sl = id.getStart().getLine() - 1;
                int si = id.getStart().getCharPositionInLine();
                diagnostics.add(createDiagnostic(sl, si, si + fieldName.length(),
                        "Field '" + fieldName + "' is already listed in filters",
                        DiagnosticsCodeRegistry.VIEW_CUSTOM_FILTER_DUPLICATE.code()));
            }
        }
        Set<String> seen = new HashSet<>();
        for (CustomFilterContext cf : filter.customFilter()) {
            if (cf.DOUBLE_QOUTE_CONSTANT() == null) {
                continue;
            }
            String raw  = cf.DOUBLE_QOUTE_CONSTANT().getText();
            String name = raw.length() >= 2 ? raw.substring(1, raw.length() - 1) : raw;
            if (!seen.add(name.toLowerCase())) {
                int sl = cf.DOUBLE_QOUTE_CONSTANT().getSymbol().getLine() - 1;
                int si = cf.DOUBLE_QOUTE_CONSTANT().getSymbol().getCharPositionInLine();
                int ei = si + raw.length();
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Custom filter '" + name + "' is already defined in this view",
                        DiagnosticsCodeRegistry.VIEW_CUSTOM_FILTER_DUPLICATE.code()));
            }
        }
    }

    private static void validatePrintTemplate(ViewPrintTemplateNameContext printTemplate,
                                               ListGridSumViewTypeContext viewType,
                                               String formName,
                                               FileContentsTracker fileContentsTracker,
                                               URI documentURI,
                                               List<Diagnostic> diagnostics) {
        if (printTemplate == null || viewType == null) {
            return;
        }
        String viewTypeText = viewType.getText().toLowerCase();
        if (!PRINT_TEMPLATE_SUPPORTED_VIEW_TYPES.contains(viewTypeText)) {
            int sl = printTemplate.getStart().getLine() - 1;
            int si = printTemplate.getStart().getCharPositionInLine();
            int ei = printTemplate.getStop().getCharPositionInLine()
                    + printTemplate.getStop().getText().length();
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "Print template is not supported for '" + viewTypeText + "' views",
                    DiagnosticsCodeRegistry.VIEW_PRINT_TEMPLATE_UNSUPPORTED.code()));
            return;
        }
        validateTemplateNameExists(printTemplate.templateLinkName, "Print template",
                formName, fileContentsTracker, documentURI, diagnostics);
    }

    private static void validateTemplate(ViewTemplateNameContext template,
                                          String formName,
                                          FileContentsTracker fileContentsTracker,
                                          URI documentURI,
                                          List<Diagnostic> diagnostics) {
        if (template == null) {
            return;
        }
        validateTemplateNameExists(template.templateLinkName, "Template",
                formName, fileContentsTracker, documentURI, diagnostics);
    }

    private static void validateTemplateNameExists(IdentifierContext nameCtx,
                                                    String kind,
                                                    String formName,
                                                    FileContentsTracker fileContentsTracker,
                                                    URI documentURI,
                                                    List<Diagnostic> diagnostics) {
        if (nameCtx == null) {
            return;
        }
        if (fileContentsTracker != null && documentURI != null && formName != null) {
            fileContentsTracker.getSymbolTable().recordFormReference(documentURI, formName);
        }
        FormSymbol form = resolveFormForPrecondition(formName, fileContentsTracker, documentURI);
        if (form == null) {
            return;
        }
        String name = nameCtx.getText();
        if (name.length() >= 2 && name.charAt(0) == '"' && name.charAt(name.length() - 1) == '"') {
            name = name.substring(1, name.length() - 1);
        }
        if (name.isEmpty()) {
            return;
        }
        if (fileContentsTracker != null && documentURI != null) {
            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, form.getLinkName(),
                    CreatorApplicationAnalyzer.TEMPLATE_KEY_PREFIX + name.toLowerCase());
        }
        if (!form.hasTemplate(name)) {
            int sl = nameCtx.getStart().getLine() - 1;
            int si = nameCtx.getStart().getCharPositionInLine();
            int ei = si + nameCtx.getText().length();
            diagnostics.add(createDiagnostic(sl, si, ei,
                    kind + " '" + name + "' does not exist on form '" + formName + "'",
                    DiagnosticsCodeRegistry.VIEW_COLUMN_OPTION_INVALID.code()));
        }
    }

    static void validateViewLinkNameDuplicate(ComponentNameContext nameCtx,
                                              FileContentsTracker fileContentsTracker,
                                              List<Diagnostic> diagnostics,
                                              URI documentURI) {
        if (nameCtx == null || fileContentsTracker == null || !fileContentsTracker.isWorkspaceLoaded()) {
            return;
        }
        String viewName = stripQuotes(nameCtx.getText());
        if (viewName.isEmpty()) {
            return;
        }

        com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable dupApp =
                fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        if (dupApp != null) {
            dupApp.recordViewReference(documentURI, null, viewName);
        }

        URI existingUri = fileContentsTracker.getSymbolTable().getURIForViewNameInApp(viewName, documentURI);
        if (existingUri != null && !existingUri.equals(documentURI)) {
            int sl = nameCtx.getStart().getLine() - 1;
            int si = nameCtx.getStart().getCharPositionInLine();
            int ei = si + nameCtx.getText().length();
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "View or report '" + viewName + "' already exists in this application",
                    DiagnosticsCodeRegistry.VIEW_NAME_ALREADY_EXISTS.code()));
        }
    }

    public static void validateFileNameMatchesLinkName(ComponentNameContext nameCtx,
                                                        List<Diagnostic> diagnostics,
                                                        URI documentURI) {
        if (nameCtx == null || documentURI == null) {
            return;
        }
        String linkName = stripQuotes(nameCtx.getText());
        if (linkName.isEmpty()) {
            return;
        }

        String fileName = viewFileNameFromURI(documentURI);
        String folderName = com.zoho.deluge.langserver.WorkspaceFileScanner.viewNameOfMainFile(documentURI);
        boolean fileDiffers = !fileName.isEmpty() && !fileName.equalsIgnoreCase(linkName);
        boolean folderDiffers = folderName != null && !folderName.equalsIgnoreCase(linkName);
        int sl = nameCtx.getStart().getLine() - 1;
        int si = nameCtx.getStart().getCharPositionInLine();
        int ei = si + nameCtx.getText().length();
        if (fileDiffers && folderDiffers && fileName.equalsIgnoreCase(folderName)) {

            diagnostics.add(createDiagnostic(sl, si, ei,
                    "Folder and file name '" + fileName + "' and link name '" + linkName + "' are different",
                    DiagnosticsCodeRegistry.VIEW_FILE_NAME_MISMATCH.code()));
            return;
        }
        if (fileDiffers) {
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "File name '" + fileName + "' and link name '" + linkName + "' are different",
                    DiagnosticsCodeRegistry.VIEW_FILE_NAME_MISMATCH.code()));
        }
        if (folderDiffers) {
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "Folder name '" + folderName + "' and link name '" + linkName + "' are different",
                    DiagnosticsCodeRegistry.VIEW_FOLDER_NAME_MISMATCH.code()));
        }
    }

    private static String viewFileNameFromURI(URI documentURI) {
        if (documentURI == null || documentURI.getPath() == null) {
            return "";
        }
        String path = documentURI.getPath().replace('\\', '/');
        int lastSlash = path.lastIndexOf('/');
        String segment = lastSlash >= 0 ? path.substring(lastSlash + 1) : path;
        if (segment.toLowerCase(java.util.Locale.ROOT).endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
            segment = segment.substring(0, segment.length() - 3);
        }
        return segment;
    }

    private static void validateCalendarOptions(CalendarViewDispPropContext calOpt,
                                                String formName,
                                                Set<String> viewColNames,
                                                FileContentsTracker fileContentsTracker,
                                                List<Diagnostic> diagnostics,
                                                URI documentURI) {

        StartDateCalContext startDateCtx  = firstOrNull(calOpt.startDateCal());
        EndDateCalContext   endDateCtx    = firstOrNull(calOpt.endDateCal());
        DisplayFieldContext displayCtx    = firstOrNull(calOpt.displayField());

        String startField   = startDateCtx  != null && startDateCtx.startVal  != null
                ? startDateCtx.startVal.getText()  : null;
        String endField     = endDateCtx    != null && endDateCtx.endVal    != null
                ? endDateCtx.endVal.getText()    : null;
        String displayField = displayCtx    != null && displayCtx.identifier() != null
                ? displayCtx.identifier().getText() : null;

        org.antlr.v4.runtime.Token displayFieldToken =
                (displayCtx != null && displayCtx.identifier() != null)
                        ? displayCtx.identifier().getStart() : null;
        if (displayField == null) {
            for (AttributeRuleContext attrCtx : calOpt.attributeRule()) {
                List<IdentifierContext> ids = attrCtx.identifier();
                if (ids.size() >= 2
                        && ids.get(0).getText().equalsIgnoreCase("display")
                        && ids.get(1).getText().equalsIgnoreCase("field")
                        && attrCtx.labCon != null) {
                    displayField      = attrCtx.labCon.getText();
                    displayFieldToken = attrCtx.labCon.getStart();
                    break;
                }
            }
        }

        Set<String> formFields = fileContentsTracker != null
                ? fileContentsTracker.getSymbolTable().getFormFieldsInApp(formName, documentURI)
                : null;

        FormSymbol parentForm = resolveFormForPrecondition(formName, fileContentsTracker, documentURI);

        if (fileContentsTracker != null) {
            if (startField != null) {
                fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName, startField);
            }
            if (endField != null) {
                fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName, endField);
            }
            if (displayField != null) {
                fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName, displayField);
            }
        }

        if (startField != null && displayField != null
                && startField.equalsIgnoreCase(displayField)
                && !viewColNames.contains(startField)) {
            int startLine  = startDateCtx.startVal.getStart().getLine() - 1;
            int startIndex = startDateCtx.startVal.getStart().getCharPositionInLine();
            int endIndex   = startIndex + startField.length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Field '" + startField + "' is configured as both start date and display field "
                            + "but is not present among the view columns", DiagnosticsCodeRegistry.VIEW_CALENDAR_FIELD_NOT_COLUMN.code()));
            return;
        }

        if (startField == null) {
            int line = calOpt.getStart().getLine() - 1;
            int col  = calOpt.getStart().getCharPositionInLine();
            diagnostics.add(createDiagnostic(line, col, col,
                    "Start date field is mandatory for calendar/timeline views", DiagnosticsCodeRegistry.VIEW_START_DATE_REQUIRED.code()));
        } else {

            if (!viewColNames.isEmpty() && !viewColNames.contains(startField)) {
                int startLine  = startDateCtx.startVal.getStart().getLine() - 1;
                int startIndex = startDateCtx.startVal.getStart().getCharPositionInLine();
                int endIndex   = startIndex + startField.length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Start date field '" + startField + "' must be included as a view column",
                        DiagnosticsCodeRegistry.VIEW_START_DATE_NOT_COLUMN.code()));
            }

            if (formFields != null && !formFields.contains(startField)
                    && !ExpressionValidator.isCreatorSystemField(startField)) {
                int startLine  = startDateCtx.startVal.getStart().getLine() - 1;
                int startIndex = startDateCtx.startVal.getStart().getCharPositionInLine();
                int endIndex   = startIndex + startField.length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Start date field '" + startField + "' does not exist in form '"
                                + formName + "'", DiagnosticsCodeRegistry.VIEW_START_DATE_NOT_IN_FORM.code()));
            } else if (!ExpressionValidator.isCreatorSystemField(startField) && !isDateLikeField(parentForm, startField)) {

                int startLine  = startDateCtx.startVal.getStart().getLine() - 1;
                int startIndex = startDateCtx.startVal.getStart().getCharPositionInLine();
                int endIndex   = startIndex + startField.length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Start date field '" + startField + "' must be a date or datetime field on form '"
                                + formName + "'", DiagnosticsCodeRegistry.VIEW_FIELD_TYPE_INVALID.code()));
            }
        }

        if (endField != null && formFields != null) {
            if (!formFields.contains(endField)
                    && !ExpressionValidator.isCreatorSystemField(endField)) {
                int startLine  = endDateCtx.endVal.getStart().getLine() - 1;
                int startIndex = endDateCtx.endVal.getStart().getCharPositionInLine();
                int endIndex   = startIndex + endField.length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "End date field '" + endField + "' does not exist in form '"
                                + formName + "'", DiagnosticsCodeRegistry.VIEW_END_DATE_NOT_IN_FORM.code()));
            } else if (!ExpressionValidator.isCreatorSystemField(endField) && !isDateLikeField(parentForm, endField)) {
                int startLine  = endDateCtx.endVal.getStart().getLine() - 1;
                int startIndex = endDateCtx.endVal.getStart().getCharPositionInLine();
                int endIndex   = startIndex + endField.length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "End date field '" + endField + "' must be a date or datetime field on form '"
                                + formName + "'", DiagnosticsCodeRegistry.VIEW_SORT_COLUMN_INVALID.code()));
            }
        }

        if (displayField == null) {
            int line = calOpt.getStart().getLine() - 1;
            int col  = calOpt.getStart().getCharPositionInLine();
            diagnostics.add(createDiagnostic(line, col, col,
                    "Display field is mandatory for calendar/timeline views", DiagnosticsCodeRegistry.VIEW_DISPLAY_FIELD_REQUIRED.code()));
        } else {

            if (formFields != null && !formFields.contains(displayField)
                    && !ExpressionValidator.isCreatorSystemField(displayField)) {
                int startLine  = displayFieldToken != null ? displayFieldToken.getLine() - 1 : 0;
                int startIndex = displayFieldToken != null ? displayFieldToken.getCharPositionInLine() : 0;
                int endIndex   = startIndex + displayField.length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Display field '" + displayField + "' does not exist in form '"
                                + formName + "'", DiagnosticsCodeRegistry.VIEW_DISPLAY_FIELD_NOT_IN_FORM.code()));
            }

            if (!viewColNames.isEmpty() && !viewColNames.contains(displayField)) {
                int startLine  = displayFieldToken != null ? displayFieldToken.getLine() - 1 : 0;
                int startIndex = displayFieldToken != null ? displayFieldToken.getCharPositionInLine() : 0;
                int endIndex   = startIndex + displayField.length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Display field '" + displayField + "' must be included as a view column",
                        DiagnosticsCodeRegistry.VIEW_DISPLAY_FIELD_NOT_COLUMN.code()));
            }
        }

        for (AllowedViewsContext av : calOpt.allowedViews()) {
            for (ComponentNameContext typeCtx : av.componentName()) {
                String typeName = stripQuotes(typeCtx.getText()).toLowerCase();
                if (!VALID_CALENDAR_VIEW_TYPES.contains(typeName)) {
                    int startLine  = typeCtx.getStart().getLine() - 1;
                    int startIndex = typeCtx.getStart().getCharPositionInLine();
                    int endIndex   = typeCtx.getStop().getCharPositionInLine()
                            + typeCtx.getStop().getText().length();
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "'" + typeName + "' is not a valid calendar view type. "
                                    + "Valid types: calendar, timeline, month, week, day", DiagnosticsCodeRegistry.VIEW_CALENDAR_TYPE_INVALID.code()));
                }
            }
        }
    }

    private static void validateColumnDuplicate(ViewColumnNameContext colName,
                                                Set<String> simpleColsSeen,
                                                java.util.Map<String, Set<String>> dotColsSeen,
                                                List<Diagnostic> diagnostics) {
        List<ViewColNameContext> parts = colName.viewColName();
        if (parts == null || parts.isEmpty()) {
            return;
        }

        if (parts.size() == 1) {

            String name = extractColName(parts.get(0));
            if (name == null) {
                return;
            }
            String key = name.toLowerCase();
            if (!simpleColsSeen.add(key)) {
                ViewColNameContext ctx = parts.get(0);
                int sl = ctx.getStart().getLine() - 1;
                int si = ctx.getStart().getCharPositionInLine();
                int ei = ctx.getStop().getCharPositionInLine() + ctx.getStop().getText().length();
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Column '" + name + "' is already defined in this view", DiagnosticsCodeRegistry.VIEW_COLUMN_DUPLICATE.code()));
            }
        } else {

            String refName  = extractColName(parts.get(0));
            String subName  = extractColName(parts.get(parts.size() - 1));
            if (refName == null || subName == null) {
                return;
            }
            String refKey = refName.toLowerCase();
            String subKey = subName.toLowerCase();
            Set<String> subsSeen = dotColsSeen.computeIfAbsent(refKey, k -> new HashSet<>());
            if (!subsSeen.add(subKey)) {

                ViewColNameContext last = parts.get(parts.size() - 1);
                int sl = last.getStart().getLine() - 1;
                int si = last.getStart().getCharPositionInLine();
                int ei = last.getStop().getCharPositionInLine() + last.getStop().getText().length();
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Column '" + refName + "." + subName + "' is already defined in this view",
                        DiagnosticsCodeRegistry.VIEW_COLUMN_DUPLICATE.code()));
            }
        }
    }

    private static void validateColumnDisplayName(ViewDispNameContext dispName,
                                                   List<Diagnostic> diagnostics) {
        if (dispName == null || dispName.dispName == null) {
            return;
        }
        String raw = dispName.dispName.getText();
        String value = raw.length() >= 2 ? raw.substring(1, raw.length() - 1) : raw;

        if (value.trim().isEmpty()) {
            int sl = dispName.dispName.getLine() - 1;
            int si = dispName.dispName.getCharPositionInLine();
            int ei = si + raw.length();
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "Column display name must not be empty", DiagnosticsCodeRegistry.VIEW_COLUMN_OR_DATE_FIELD_MISSING.code()));
        }
    }

    private static List<CustomActionEntry> collectCustomActionNames(List<ViewCustomActionsContext> cust,
                                                                    ViewDisplaydetailsContext dispDet,
                                                                    List<Diagnostic> diagnostics,
                                                                    FileContentsTracker fileContentsTracker,
                                                                    URI documentURI,
                                                                    Set<String> workflowRefsOut) {
        String formName = resolveFormName(dispDet);
        Set<String> seenNames = new HashSet<>();
        List<CustomActionEntry> result = new ArrayList<>();

        if (cust != null) {
            for (ViewCustomActionsContext custActions : cust) {
                for (CustomActionFuncContext func : custActions.customFunc) {
                    collectCustomActionFunc(func, seenNames, result, formName, diagnostics, fileContentsTracker, documentURI, workflowRefsOut,false);
                }
            }
        }

        if (dispDet != null) {
            for (ViewCustomActionCompContext comp : dispDet.viewCustomActionComp()) {
                if (comp.custFunc != null) {
                    collectCustomActionFunc(comp.custFunc, seenNames, result, formName, diagnostics, fileContentsTracker, documentURI, workflowRefsOut,true);
                }
            }
        }
        return result;
    }

    private static void collectCustomActionFunc(CustomActionFuncContext func,
                                                Set<String> seenNames,
                                                List<CustomActionEntry> result,
                                                String formName,
                                                List<Diagnostic> diagnostics,
                                                FileContentsTracker fileContentsTracker,
                                                URI documentURI,
                                                Set<String> workflowRefsOut,boolean isVisible) {
        if (func == null || func.DOUBLE_QOUTE_CONSTANT() == null) {
            return;
        }
        String raw  = func.DOUBLE_QOUTE_CONSTANT().getText();
        String name = raw.length() >= 2 ? raw.substring(1, raw.length() - 1) : raw;
        if (!seenNames.add(name)) {
            int sl = func.DOUBLE_QOUTE_CONSTANT().getSymbol().getLine() - 1;
            int si = func.DOUBLE_QOUTE_CONSTANT().getSymbol().getCharPositionInLine();
            int ei = si + raw.length();
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "Custom action '" + name + "' is already defined in this view",
                    DiagnosticsCodeRegistry.VIEW_CUSTOM_ACTION_DUPLICATE.code()));
        } else {

            boolean isMenu = isCustomActionMenuAction(func);
            result.add(new CustomActionEntry(name, isMenu,isVisible));
        }

        validateCustomActionColumnHeader(func, diagnostics);
        validateCustomActionConfirmMessage(func.cnfMsg, diagnostics);
        validateConfirmMessageFields(func.cnfMsg, formName, fileContentsTracker, documentURI, diagnostics);
        validateCustomActionWorkflowRef(func, diagnostics, fileContentsTracker, documentURI, workflowRefsOut);
        validateCustomActionCondition(func, formName, diagnostics, fileContentsTracker, documentURI);
    }

    private static boolean isCustomActionMenuAction(CustomActionFuncContext func) {
        if (func == null || func.disp == null || func.disp.isEmpty()) {
            return false;
        }

        for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomActionDisplayOptionsContext dispOption : func.disp) {
            if (dispOption != null) {
                String text = dispOption.getText().toUpperCase();

                if ((text.contains("INEDITRECORDMENU") || (text.contains("IN") && text.contains("EDIT") && text.contains("RECORD") && text.contains("MENU"))) ||
                        (text.contains("SHOWACTIONINVIEWHEADER") || (text.contains("SHOW") && text.contains("ACTION") && text.contains("IN") && text.contains("VIEW") && text.contains("HEADER")))){
                    return true;
                }
            }
        }
        return false;
    }

    private static void validateDeviceUiExists(ComponentNameContext nameCtx,
                                                String formName,
                                                FileContentsTracker fileContentsTracker,
                                                List<Diagnostic> diagnostics,
                                                URI documentURI) {
        if (nameCtx == null || fileContentsTracker == null || documentURI == null) {
            return;
        }

        IdentifierContext idCtx = nameCtx.identifier();
        if (idCtx == null) {
            return;
        }
        com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable symTable =
                fileContentsTracker.getSymbolTable();
        if (symTable == null) {
            return;
        }
        com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable appTable =
                symTable.getAppForDocument(documentURI);
        if (appTable == null) {
            return;
        }
        FormSymbol formSymbol = formName != null ? appTable.getForm(formName) : null;
        if (formSymbol == null) {
            return;
        }

        if (!formSymbol.isDeviceUiScanDone()) {
            ensureDeviceUiScan(formSymbol, documentURI);
        }
        if (!formSymbol.isDeviceUiScanDone()) {
            return;
        }
        String viewLinkName = idCtx.getText();

        appTable.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.DEVICE_UI,
                documentURI, com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable
                        .deviceUiKey(formSymbol.getLinkName(), viewLinkName));
        if (!formSymbol.hasDeviceUiView(viewLinkName)) {
            int sl = idCtx.getStart().getLine() - 1;
            int si = idCtx.getStart().getCharPositionInLine();
            int ei = si + viewLinkName.length();

            Diagnostic d = createDiagnostic(sl, si, ei,
                    "Device config file 'reports/" + viewLinkName + "/devices/*.ds' does not exist for this report.",
                    DiagnosticsCodeRegistry.VIEW_DEVICE_CONFIG_MISSING.code());
            d.setSeverity(DiagnosticSeverity.Warning);
            diagnostics.add(d);
        }
    }

    private static void ensureDeviceUiScan(FormSymbol formSymbol, URI documentURI) {
        if (formSymbol == null || formSymbol.isDeviceUiScanDone() || documentURI == null) {
            return;
        }
        File reportsDir = findReportsAncestor(documentURI);
        if (reportsDir == null) {
            return;
        }

        File[] reportDirs = reportsDir.listFiles(File::isDirectory);
        if (reportDirs != null) {
            for (File reportDir : reportDirs) {
                File devicesDir = new File(reportDir, CreatorApplicationDirectorySchema.REPORT_DEVICES_SUBDIR);
                if (devicesDir.isDirectory()) {
                    File[] duiFiles = devicesDir.listFiles(f -> f.isFile() && f.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION));
                    if (duiFiles != null) {
                        for (File duiFile : duiFiles) {

                            formSymbol.addDeviceUiViewName(
                                    com.zoho.deluge.langserver.WorkspaceFileScanner.resolveDeviceUiViewName(duiFile));
                        }
                    }
                }
            }
        }

        formSymbol.markDeviceUiScanDone();
    }

    private static File findReportsAncestor(URI documentURI) {
        File file;
        try {
            file = new File(documentURI);
        } catch (Exception e) {
            return null;
        }
        for (File cur = file.getParentFile(); cur != null; cur = cur.getParentFile()) {
            if (CreatorApplicationDirectorySchema.REPORTS_DIR.equalsIgnoreCase(cur.getName())) {
                return cur;
            }
        }
        return null;
    }

    private static void syncWorkflowRefs(Set<String> workflowRefs,
                                          FileContentsTracker fileContentsTracker,
                                          URI documentURI) {
        if (fileContentsTracker == null || documentURI == null) {
            return;
        }
        com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable symTable =
                fileContentsTracker.getSymbolTable();
        com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable appTable =
                symTable != null ? symTable.getAppForDocument(documentURI) : null;
        if (appTable != null) {
            appTable.setReferencedWorkflowsForReport(documentURI, workflowRefs);
        }
    }

    private static void validateCustomActionWorkflowRef(CustomActionFuncContext func,
                                                        List<Diagnostic> diagnostics,
                                                        FileContentsTracker fileContentsTracker,
                                                        URI documentURI,
                                                        Set<String> workflowRefsOut) {
        if (func == null || func.fnc == null) {
            return;
        }
        CustomActionAppWorkflowContext wfCtx = func.fnc.customActionAppWorkflow();
        if (wfCtx == null || wfCtx.identifier() == null) {
            return;
        }
        if (fileContentsTracker == null || documentURI == null) {
            return;
        }
        WorkspaceSymbolTable symbolTable = fileContentsTracker.getSymbolTable();
        AppSymbolTable appTable = symbolTable != null ? symbolTable.getAppForDocument(documentURI) : null;
        if (appTable == null) {
            return;
        }
        String workflowName = wfCtx.identifier().getText();
        appTable.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.REPORT_WORKFLOW, documentURI, workflowName);
        Set<String> knownWorkflows = appTable.getReportWorkflowNames();
        if (!appTable.isReportWorkflowScanDone()) {
            return;
        }
        if (!knownWorkflows.contains(workflowName.toLowerCase())) {
            int sl = wfCtx.identifier().getStart().getLine() - 1;
            int si = wfCtx.identifier().getStart().getCharPositionInLine();
            int ei = si + workflowName.length();
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "Report workflow '" + workflowName + "' does not exist",
                    DiagnosticsCodeRegistry.VIEW_COLUMN_REFERENCE_INVALID.code()));
        } else {

            if (workflowRefsOut != null) {
                workflowRefsOut.add(workflowName);
            }
        }
    }

    private static void validateCustomActionCondition(CustomActionFuncContext func,
                                                      String formName,
                                                      List<Diagnostic> diagnostics,
                                                      FileContentsTracker fileContentsTracker,
                                                      URI documentURI) {
        if (func == null || func.con == null || func.con.cond == null) {
            return;
        }
        if (formName == null || fileContentsTracker == null || documentURI == null) {
            return;
        }
        CriteriaValidator.validateBooleanExpressionFields(
                func.con.cond, formName, fileContentsTracker, diagnostics, documentURI);
    }

    private static void validateCustomActionColumnHeader(CustomActionFuncContext func,
                                                         List<Diagnostic> diagnostics) {
        if (func == null || func.hed == null || func.hed.DOUBLE_QOUTE_CONSTANT() == null) {
            return;
        }
        String raw = func.hed.DOUBLE_QOUTE_CONSTANT().getText();
        String value = raw.length() >= 2 ? raw.substring(1, raw.length() - 1) : raw;
        if (!value.trim().isEmpty()) {
            return;
        }
        int sl = func.hed.getStart().getLine() - 1;
        int si = func.hed.getStart().getCharPositionInLine();
        int ei = func.hed.getStop() != null
                ? func.hed.getStop().getCharPositionInLine()
                        + func.hed.getStop().getText().length()
                : si + func.hed.getText().length();
        diagnostics.add(createDiagnostic(sl, si, ei,
                "Custom action 'column header' text must not be empty",
                DiagnosticsCodeRegistry.VIEW_COLUMN_HEADER_EMPTY.code()));
    }

    private static void validateCustomActionConfirmMessage(CustomActionConfirmMessageContext cnf,
                                                           List<Diagnostic> diagnostics) {
        if (cnf == null) {
            return;
        }
        List<FormAttributeContext> attrs = cnf.formAttribute();
        int sl = cnf.getStart().getLine() - 1;
        int si = cnf.getStart().getCharPositionInLine();
        int ei = cnf.getStop() != null
                ? cnf.getStop().getCharPositionInLine() + cnf.getStop().getText().length()
                : si + cnf.getText().length();
        if (attrs == null || attrs.isEmpty()) {
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "'confirmation before execution(...)' block has no attribute entries",
                    DiagnosticsCodeRegistry.VIEW_CONFIRMATION_EMPTY.code()));
            return;
        }
        boolean hasMessage = false;
        boolean hasConfirmButton = false;
        boolean hasCancelButton = false;
        for (FormAttributeContext fa : attrs) {
            if (fa == null || fa.frmatt == null) {
                continue;
            }
            for (AttributeRuleContext rule : fa.frmatt) {
                List<IdentifierContext> ids = rule.identifier();
                if (ids == null || ids.isEmpty()) {
                    continue;
                }
                StringBuilder key = new StringBuilder();
                for (IdentifierContext id : ids) {
                    key.append(id.getText().toLowerCase());
                }
                String value = rule.labCon != null ? stripQuotes(rule.labCon.getText().trim()) : "";
                if (value.isEmpty()) {
                    continue;
                }
                String k = key.toString();
                if ("messageforindividualrecord".equals(k) || "messageformultiplerecords".equals(k)) {
                    hasMessage = true;
                } else if ("confirmbuttontext".equals(k)) {
                    hasConfirmButton = true;
                } else if ("cancelbuttontext".equals(k)) {
                    hasCancelButton = true;
                }
            }
        }
        if (!hasMessage) {
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "'confirmation before execution(...)' must define a message "
                            + "for individual record or multiple records",
                    DiagnosticsCodeRegistry.VIEW_CONFIRMATION_MESSAGE_MISSING.code()));
        } else if (!hasConfirmButton || !hasCancelButton) {
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "'confirmation before execution(...)' must define both "
                            + "'confirm button text' and 'cancel button text'",
                    DiagnosticsCodeRegistry.VIEW_CONFIRMATION_BUTTONS_MISSING.code()));
        }
    }

    private static void validateConfirmMessageFields(CustomActionConfirmMessageContext cnf,
                                                     String formName,
                                                     FileContentsTracker fileContentsTracker,
                                                     URI documentURI,
                                                     List<Diagnostic> diagnostics) {
        if (cnf == null || cnf.formAttribute() == null || formName == null) {
            return;
        }
        FormSymbol form = resolveForm(formName, fileContentsTracker, documentURI);
        if (form == null) {
            return;
        }
        for (FormAttributeContext fa : cnf.formAttribute()) {
            if (fa == null || fa.frmatt == null) {
                continue;
            }
            for (AttributeRuleContext rule : fa.frmatt) {
                if (rule.labCon == null || !"messageforindividualrecord".equals(attributeKey(rule))) {
                    continue;
                }
                java.util.regex.Matcher m = CONFIRM_MSG_FIELD.matcher(rule.labCon.getText());
                Set<String> seen = new HashSet<>();
                while (m.find()) {
                    String name = m.group(1);
                    FieldSymbol field = seen.add(name) ? form.getField(name) : null;
                    if (field != null && field.isNewMultiLineFormula()) {
                        int sl = rule.getStart().getLine() - 1;
                        int si = rule.getStart().getCharPositionInLine();
                        diagnostics.add(createDiagnostic(sl, si, si + rule.getStart().getText().length(),
                                "'" + name + "' is a formula field of multi-line type and hence cannot be "
                                        + "configured in the confirmation message of an action item",
                                DiagnosticsCodeRegistry.VIEW_CUSTOM_ACTION_MULTILINE_FORMULA.code()));
                    }
                }
            }
        }
    }

    private static final Pattern CONFIRM_MSG_FIELD = Pattern.compile("\\$\\{([A-Za-z0-9._]+)\\}");

    private static void validateSortGroupFieldType(SortColumnContext col,
                                                   String formName,
                                                   boolean isSorting,
                                                   FileContentsTracker fileContentsTracker,
                                                   URI documentURI,
                                                   List<Diagnostic> diagnostics) {
        if (col == null) {
            return;
        }
        FormSymbol form = resolveForm(formName, fileContentsTracker, documentURI);
        if (form == null) {
            return;
        }
        int sl = col.getStart().getLine() - 1;
        int si = col.getStart().getCharPositionInLine();
        int ei = si + col.getText().length();
        if (col.identifier() != null) {
            String name = col.identifier().getText();
            FieldSymbol field = form.getField(name);
            if (field != null && field.isNewMultiLineFormula()) {
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "'" + name + "' is a formula field of multi-line type and hence cannot be used to "
                                + (isSorting ? "sort" : "group") + " records",
                        isSorting ? DiagnosticsCodeRegistry.VIEW_SORT_MULTILINE_FORMULA.code()
                                : DiagnosticsCodeRegistry.VIEW_GROUP_MULTILINE_FORMULA.code()));
            }
        } else if (col.fetchField() != null && col.fetchField().identifier().size() == 2) {
            FieldSymbol field = form.getField(col.fetchField().identifier().get(0).getText());
            String sub = col.fetchField().identifier().get(1).getText();
            if (field != null && "address".equals(field.getFieldType())
                    && ("latitude".equals(sub) || "longitude".equals(sub))) {
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Sorting by geo coordinates is not supported",
                        DiagnosticsCodeRegistry.VIEW_SORT_COORDINATE_UNSUPPORTED.code()));
            }
        }
    }

    private static FormSymbol resolveForm(String formName, FileContentsTracker fileContentsTracker, URI documentURI) {
        if (formName == null || fileContentsTracker == null || fileContentsTracker.getSymbolTable() == null) {
            return null;
        }
        AppSymbolTable appTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        return appTable != null ? appTable.getForm(formName) : null;
    }

    private static String attributeKey(AttributeRuleContext rule) {
        StringBuilder key = new StringBuilder();
        for (IdentifierContext id : rule.identifier()) {
            key.append(id.getText().toLowerCase());
        }
        return key.toString();
    }

    public static void validateLayoutRecordsPerRow(List<DeviceSpecificViewTypeContext> viewSettings,
                                                   String viewType,
                                                   List<Diagnostic> diagnostics) {
        if (viewSettings == null || viewType == null) {
            return;
        }
        boolean isSummary = "summary".equalsIgnoreCase(viewType);
        boolean isCustom = "custom".equalsIgnoreCase(viewType);
        if (!isSummary && !isCustom) {
            return;
        }
        for (DeviceSpecificViewTypeContext vs : viewSettings) {
            if (vs.layout == null || (vs.viewType != null
                    && vs.viewType.getType() == DelugeV1ApplicationParser.DETAIL_VIEW_TEXT)) {
                continue;
            }
            for (FormAttributeContext fa : vs.layout.formAttribute()) {
                if (fa.frmatt == null) {
                    continue;
                }
                for (AttributeRuleContext rule : fa.frmatt) {
                    if (rule.labCon == null || !"recordsperrow".equals(attributeKey(rule))) {
                        continue;
                    }
                    String value = stripQuotes(rule.labCon.getText().trim());
                    int n;
                    try {
                        n = "custom".equals(value) ? -1 : Integer.parseInt(value);
                    } catch (NumberFormatException e) {
                        continue;
                    }
                    boolean invalid = isSummary ? (n > 5 || n <= 0) : (n >= 5 || n < -1);
                    if (invalid) {
                        int sl = rule.getStart().getLine() - 1;
                        int si = rule.getStart().getCharPositionInLine();
                        diagnostics.add(createDiagnostic(sl, si, si + rule.getText().length(),
                                "Records per row value must be between " + (isSummary ? "1 and 5" : "0 and 4"),
                                DiagnosticsCodeRegistry.VIEW_LAYOUT_RECORDS_PER_ROW_INVALID.code()));
                    }
                }
            }
        }
    }

    private static final Set<String> NON_MAP_COLUMN_PROPS = new HashSet<>(Arrays.asList(
            "display", "islinkenabled", "view", "field", "select", "unselect", "enable",
            "width", "height", "encryptionformat", "showvalueonclick"
    ));

    private static final Pattern IMAGE_SIZE_UNQUOTED = Pattern.compile("(-?\\d+)\\s*(px)?");

    private static void validateColumnPropertySet(ViewColumnDefContext colDef,
                                                  String formName,
                                                  AppSymbolTable appTable,
                                                  List<Diagnostic> diagnostics) {
        if (colDef == null || colDef.attr == null || appTable == null || formName == null || colDef.colName == null) {
            return;
        }
        List<ViewColNameContext> parts = colDef.colName.viewColName();
        if (parts == null || parts.size() != 1) {
            return;
        }
        FormSymbol formSym = appTable.getForm(formName);
        FieldSymbol fieldSym = formSym != null ? formSym.getField(extractColName(parts.get(0))) : null;
        if (fieldSym == null || fieldSym.getFieldType() == null) {
            return;
        }

        for (EncryptDispFormatContext enc : colDef.attr.encryptDispFormat()) {
            if (enc.disptype == null) {
                return;
            }
        }
        String ft = fieldSym.getFieldType().toLowerCase();
        java.util.Map<String, AttributeRuleContext> props = new java.util.LinkedHashMap<>();
        List<AttributeRuleContext> allAttrs = new ArrayList<>();
        for (AttributeRuleContext rule : colDef.attr.attributeRule()) {
            if (rule.identifier() == null || rule.identifier().isEmpty() || rule.labCon == null) {
                continue;
            }
            String key = attributeKey(rule);
            if (key.startsWith("encryption")) {
                continue;
            }
            allAttrs.add(rule);
            if (!NON_MAP_COLUMN_PROPS.contains(key)) {
                props.put(key, rule);
            }
        }
        if (props.isEmpty()) {
            return;
        }
        int csl = colDef.colName.getStart().getLine() - 1;
        int csi = colDef.colName.getStart().getCharPositionInLine();
        int cei = csi + colDef.colName.getText().length();
        String colName = colDef.colName.getText();
        String code = DiagnosticsCodeRegistry.VIEW_COLUMN_PROPERTY_INVALID.code();
        switch (ft) {
            case "date": case "datetime": case "list": case "multiselect":
                if (props.size() > 1) {
                    diagnostics.add(createDiagnostic(csl, csi, cei, "Invalid field property: a " + ft
                            + " column '" + colName + "' supports a single property", code));
                }
                break;
            case "textarea": case "richtext":
                int max = "richtext".equals(ft) ? 2 : 1;
                if (props.size() > max) {
                    diagnostics.add(createDiagnostic(csl, csi, cei, "Invalid field property: a " + ft
                            + " column '" + colName + "' supports at most " + max + " propert"
                            + (max == 1 ? "y" : "ies"), code));
                    break;
                }
                AttributeRuleContext fold = props.get("foldcontent");
                if (fold != null) {
                    String v = fold.labCon.getText().trim();
                    if (!"enable".equals(v) && !"disable".equals(v)) {
                        diagnostics.add(attrDiagnostic(fold, "Invalid field property: foldcontent must be enable or disable", code));
                    }
                }
                break;
            case "phonenumber": case "phone":
                for (AttributeRuleContext rule : allAttrs) {
                    String key = attributeKey(rule);
                    String v = rule.labCon.getText().trim();
                    if ("displayformat".equals(key)) {
                        if (!"plainnumber".equalsIgnoreCase(v) && !"formattednumber".equalsIgnoreCase(v)) {
                            diagnostics.add(attrDiagnostic(rule, "Invalid display format specified: a phone column "
                                    + "supports plainnumber or formattednumber",
                                    DiagnosticsCodeRegistry.VIEW_PHONE_DISPLAY_FORMAT_INVALID.code()));
                        }
                    } else if ("linktodial".equals(key)) {
                        if (!"enable".equalsIgnoreCase(v) && !"disable".equalsIgnoreCase(v)) {
                            diagnostics.add(attrDiagnostic(rule, "Invalid field property: linktodial must be enable or disable", code));
                        }
                    } else if (!"showvalueonclick".equals(key) && props.containsKey(key)) {
                        diagnostics.add(attrDiagnostic(rule, "Invalid field property: a phone column supports "
                                + "displayformat and linktodial only", code));
                    }
                }
                break;
            case "checkbox": case "decisionbox":
                if (props.size() > 2) {
                    diagnostics.add(createDiagnostic(csl, csi, cei, "Invalid field property: a checkbox column '"
                            + colName + "' supports displaytrue and displayfalse only", code));
                    break;
                }
                for (AttributeRuleContext rule : allAttrs) {
                    String key = attributeKey(rule);
                    if (!"displaytrue".equals(key) && !"displayfalse".equals(key) && props.containsKey(key)) {
                        diagnostics.add(attrDiagnostic(rule, "Invalid field property: a checkbox column supports "
                                + "displaytrue and displayfalse only", code));
                    }
                }
                break;
            case "image":
                AttributeRuleContext w = props.get("imagewidth");
                AttributeRuleContext h = props.get("imageheight");
                AttributeRuleContext dim = props.get("dimension");
                if (w != null && h != null) {
                    Integer wv = imageSize(w.labCon.getText().trim());
                    Integer hv = imageSize(h.labCon.getText().trim());
                    if (wv == null || hv == null || wv >= 1000 || hv >= 1000 || wv < 0 || hv < 0) {
                        diagnostics.add(createDiagnostic(csl, csi, cei, "Invalid dimension value. Image width and "
                                + "height should be less than 1000 px",
                                DiagnosticsCodeRegistry.VIEW_IMAGE_DIMENSION_VALUE_INVALID.code()));
                    }
                } else if (dim != null) {
                    String v = dim.labCon.getText().trim();
                    if (!"thumbnail".equalsIgnoreCase(v) && !"actualsize".equalsIgnoreCase(v)) {
                        diagnostics.add(attrDiagnostic(dim, "Invalid dimension type: use thumbnail or actualsize, "
                                + "or imagewidth and imageheight for a custom size",
                                DiagnosticsCodeRegistry.VIEW_IMAGE_DIMENSION_TYPE_INVALID.code()));
                    }
                } else {
                    diagnostics.add(createDiagnostic(csl, csi, cei, "Invalid field property: an image column '"
                            + colName + "' needs dimension, or both imagewidth and imageheight", code));
                }
                break;
            default:
                break;
        }
    }

    private static Integer imageSize(String raw) {
        String text;
        if (raw.length() >= 2 && raw.charAt(0) == '"' && raw.charAt(raw.length() - 1) == '"') {
            text = raw.substring(1, raw.length() - 1).split(" ")[0];
        } else {
            java.util.regex.Matcher m = IMAGE_SIZE_UNQUOTED.matcher(raw);
            if (!m.matches()) {
                return null;
            }
            text = m.group(1);
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Diagnostic attrDiagnostic(AttributeRuleContext rule, String message, String code) {
        int sl = rule.getStart().getLine() - 1;
        int si = rule.getStart().getCharPositionInLine();
        int ei = rule.getStop() != null && rule.getStop().getLine() == rule.getStart().getLine()
                ? rule.getStop().getCharPositionInLine() + rule.getStop().getText().length()
                : si + rule.getStart().getText().length();
        return createDiagnostic(sl, si, ei, message, code);
    }

    private static <T> T firstOrNull(List<T> list) {
        return (list != null && !list.isEmpty()) ? list.get(0) : null;
    }

    private static String extractColName(ViewColNameContext ctx) {
        if (ctx == null) {
            return null;
        }
        if (ctx.identifier() != null) {
            return ctx.identifier().getText();
        }
        if (ctx.DOUBLE_QOUTE_CONSTANT() != null) {
            String raw = ctx.DOUBLE_QOUTE_CONSTANT().getText();
            return raw.length() >= 2 ? raw.substring(1, raw.length() - 1) : raw;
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

    static void validateViewPermissions(ViewPermissionsContext perm,
                                        List<Diagnostic> diagnostics) {
        if (perm == null || perm.name == null) {
            return;
        }
        Set<String> seenPermissions = new HashSet<>();
        for (ViewPermissionTypesContext permType : perm.name) {
            if (permType.perm == null) {
                continue;
            }
            String permName = permType.perm.getText().toLowerCase();
            if (!seenPermissions.add(permName)) {
                int line = permType.perm.getStart().getLine() - 1;
                int startCol = permType.perm.getStart().getCharPositionInLine();
                int endCol = permType.perm.getStop().getCharPositionInLine()
                        + permType.perm.getStop().getText().length();
                diagnostics.add(createDiagnostic(line, startCol, endCol,
                        "Duplicate permission type '" + permName + "' in permission block",
                        DiagnosticsCodeRegistry.VIEW_PERMISSION_DUPLICATE.code()));
            }
        }
    }

    private static void recordAllFields(FormSymbol form, FileContentsTracker fileContentsTracker, URI documentURI) {
        if (form == null || fileContentsTracker == null || documentURI == null) {
            return;
        }
        for (String field : form.getFieldNames()) {
            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, form.getLinkName(), field);
        }
    }

    private static void validateViewRequiresDateField(org.antlr.v4.runtime.Token anchor,
                                                       String formName,
                                                       FileContentsTracker fileContentsTracker,
                                                       List<Diagnostic> diagnostics,
                                                       URI documentURI) {
        FormSymbol form = resolveFormForPrecondition(formName, fileContentsTracker, documentURI);
        recordAllFields(form, fileContentsTracker, documentURI);
        if (form == null || form.hasDateField()) {
            return;
        }
        int line = anchor.getLine() - 1;
        int col  = anchor.getCharPositionInLine();
        diagnostics.add(createDiagnostic(line, col, col + anchor.getText().length(),
                "Calendar/timeline view requires form '" + formName
                        + "' to have at least one date or datetime field",
                DiagnosticsCodeRegistry.VIEW_COLUMN_OR_DATE_FIELD_MISSING.code()));
    }

    private static void validateViewRequiresNumberField(org.antlr.v4.runtime.Token anchor,
                                                         String formName,
                                                         FileContentsTracker fileContentsTracker,
                                                         List<Diagnostic> diagnostics,
                                                         URI documentURI) {
        FormSymbol form = resolveFormForPrecondition(formName, fileContentsTracker, documentURI);
        recordAllFields(form, fileContentsTracker, documentURI);
        if (form == null || form.hasNumberField()) {
            return;
        }
        int line = anchor.getLine() - 1;
        int col  = anchor.getCharPositionInLine();
        diagnostics.add(createDiagnostic(line, col, col + anchor.getText().length(),
                "Chart view requires form '" + formName
                        + "' to have at least one numeric field (number, decimal, currency, percentage)",
                DiagnosticsCodeRegistry.VIEW_CUSTOM_ACTION_DUPLICATE.code()));
    }

    private static boolean isDateLikeField(FormSymbol form, String fieldName) {
        if (form == null || fieldName == null) {
            return true;
        }
        com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol field =
                form.getField(fieldName);
        if (field == null) {
            return true;
        }
        String type = field.getFieldType();
        if (type == null) {
            return true;
        }
        String lower = type.toLowerCase();
        return "date".equals(lower) || "datetime".equals(lower);
    }

    private static FormSymbol resolveFormForPrecondition(String formName,
                                                          FileContentsTracker fileContentsTracker,
                                                          URI documentURI) {
        if (formName == null || formName.isEmpty()
                || fileContentsTracker == null || !fileContentsTracker.isWorkspaceLoaded()) {
            return null;
        }
        FormSymbol form = fileContentsTracker.getSymbolTable()
                .resolveFormSymbol(formName, documentURI);
        if (form == null) {
            return null;
        }
        if (form.getFields().isEmpty() && form.isFromWorkspaceScan()) {
            return null;
        }
        return form;
    }

    private static void validateRelatedGroups(
            List<com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.RelatedGroupsContext> rela,
            String parentFormName,
            FileContentsTracker fileContentsTracker,
            List<Diagnostic> diagnostics,
            URI documentURI) {
        if (rela == null || rela.isEmpty() || parentFormName == null || fileContentsTracker == null) {
            return;
        }
        Set<String> parentFields = fileContentsTracker.getSymbolTable()
                .getFormFieldsInApp(parentFormName, documentURI);
        for (var groups : rela) {
            if (groups == null || groups.relGroup == null) { continue; }
            for (var group : groups.relGroup) {
                if (group == null) { continue; }
                for (var rel : group.relatedList()) {
                    if (rel == null) { continue; }
                    validateRelatedListEntry(rel, parentFormName, parentFields,
                            fileContentsTracker, diagnostics, documentURI);
                }
            }
        }
    }

    private static void validateRelatedListEntry(
            com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.RelatedListContext rel,
            String parentFormName,
            Set<String> parentFields,
            FileContentsTracker fileContentsTracker,
            List<Diagnostic> diagnostics,
            URI documentURI) {

        if (rel.fieldLinkName != null && parentFields != null) {
            var parts = rel.fieldLinkName.viewColName();
            if (parts != null && !parts.isEmpty()) {
                var first = parts.get(0);
                String fieldName = first.identifier() != null
                        ? first.identifier().getText()
                        : (first.DOUBLE_QOUTE_CONSTANT() != null
                                ? stripQuotes(first.DOUBLE_QOUTE_CONSTANT().getText())
                                : null);
                if (fieldName != null && !fieldName.isEmpty()) {
                    fileContentsTracker.getSymbolTable()
                            .recordFieldReference(documentURI, parentFormName, fieldName);
                    if (!parentFields.contains(fieldName)) {
                        int sl = first.getStart().getLine() - 1;
                        int si = first.getStart().getCharPositionInLine();
                        int ei = si + first.getText().length();
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "Related-list 'based on' field '" + fieldName
                                        + "' does not exist in form '" + parentFormName + "'",
                                DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code()));
                    }
                }
            }
        }

        String relatedFormName = rel.formnme != null ? stripQuotes(rel.formnme.getText()) : null;
        if (relatedFormName != null && !relatedFormName.isEmpty()) {
            fileContentsTracker.getSymbolTable()
                    .recordFormReference(documentURI, relatedFormName);
            var st = fileContentsTracker.getSymbolTable();
            boolean found = st.formExists(null, relatedFormName)
                    || st.getURIForFormNameInApp(relatedFormName, documentURI) != null;
            if (!found) {
                int sl = rel.formnme.getStart().getLine() - 1;
                int si = rel.formnme.getStart().getCharPositionInLine();
                int ei = si + rel.formnme.getText().length();
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Form '" + relatedFormName + "' does not exist in the application",
                        DiagnosticsCodeRegistry.VIEW_FORM_NOT_FOUND.code()));
                return;
            }
        }

        Set<String> relatedFormFields = relatedFormName != null
                ? fileContentsTracker.getSymbolTable()
                        .getFormFieldsInApp(relatedFormName, documentURI)
                : null;
        if (relatedFormFields != null) {
            for (var colDef : rel.viewColumnDef()) {
                if (colDef == null) { continue; }
                validateColumnName(colDef, relatedFormName, relatedFormFields,
                        fileContentsTracker, documentURI, diagnostics);
            }
        }

        if (rel.fil != null && relatedFormName != null) {
            validateFilter(rel.fil, relatedFormName,
                    fileContentsTracker, diagnostics, documentURI);
            validateCustomFilterDuplicates(rel.fil, diagnostics);
        }
    }
}
