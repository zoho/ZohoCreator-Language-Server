package com.zoho.deluge.langserver.v1.compiler.form;

import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldDefContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormFieldsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AllowedCountContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.EntriesPerIPDefinitionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.EntriesPerUserDefinitionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormAttributeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormCustomizeDefContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormPropertiesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.GeoFencingContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IconPathContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.EndTimeDefinitionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.StartTimeDefinitionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormActionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.NormalActionsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OnAddContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OnEditContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.TitleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.TotalEntriesDefinitionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ValidationTimeContext;

public final class FormValidation {

    private static final int MAX_NAME_LENGTH = 50;

    private static final int FORM_ERROR_MSG_MAX_LENGTH = 255;

    private static final int MAX_FORM_COLUMNS = 2;

    private static final List<DateTimeFormatter> DATE_TIME_FORMATS = Arrays.asList(
            DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss"),
            DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")
    );

    private FormValidation() {}

    public static boolean validateForm(FormContext ctx, List<Diagnostic> diagnostics,
                                    FileContentsTracker fileContentsTracker, URI documentURI) {
        boolean formNameChanged = validateFormName(ctx, diagnostics, fileContentsTracker, documentURI);

        boolean formFieldsChanged = cacheFormFields(ctx, fileContentsTracker, documentURI);

        if (ctx.frmAttr != null) {
            validateFormAttributeKeys(ctx.frmAttr, diagnostics);
        }

        if (ctx.formTitle != null && !isStatelessForm(ctx.frmAttr)) {
            validateFormTitle(ctx.formTitle, diagnostics);
        }

        if (ctx.formCust != null) {
            validateFormCustomize(ctx.formCust, diagnostics);
        }

        if (ctx.formProps != null) {
            validateFormProperties(ctx.formProps, diagnostics);
        }

        if (ctx.geoProps != null) {
            validateGeoFencing(ctx.geoProps, diagnostics);
        }

        validateColumnCount(ctx, diagnostics);

        FormFieldValidation.validateFormFields(ctx.col, diagnostics, fileContentsTracker, documentURI);
        FormulaTypeValidation.validate(ctx.col, diagnostics, fileContentsTracker, documentURI);

        validateRecordOwner(ctx, diagnostics);

        validateActionSubmit(ctx, diagnostics);

        validateLegacyPayment(ctx, diagnostics);

        validateAutomationTasks(ctx, diagnostics);

        if (isStatelessForm(ctx.frmAttr) && ctx.frmAct != null) {
            validateNormalActionsNotAllowedInStatelessForm(ctx.frmAct, diagnostics);
        }

        return formNameChanged || formFieldsChanged;
    }

    private static void validateLegacyPayment(FormContext ctx, List<Diagnostic> diagnostics) {
        for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.PaymentsContext pay : ctx.payments()) {
            org.antlr.v4.runtime.Token start = pay.getStart();
            org.antlr.v4.runtime.Token kw = pay.PAYMENT_TEXT() != null ? pay.PAYMENT_TEXT().getSymbol() : start;
            int endIndex = start.getLine() == kw.getLine()
                    ? kw.getCharPositionInLine() + kw.getText().length()
                    : start.getCharPositionInLine() + start.getText().length();
            diagnostics.add(createDiagnostic(start.getLine() - 1, start.getCharPositionInLine(), endIndex,
                    "This app uses a deprecated payment component from Creator version 4. "
                            + "Remove the component and its references before proceeding.",
                    DiagnosticsCodeRegistry.FORM_PAYMENT_COMPONENT_DEPRECATED.code()));
        }
    }

    private static void validateAutomationTasks(FormContext ctx, List<Diagnostic> diagnostics) {
        for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AutomationContext auto : ctx.automation()) {
            if (auto.tasks() == null) {
                continue;
            }
            for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.TaskContext task : auto.tasks().task()) {
                if (task.tasktype() == null || task.tasktype().CUSTOM() == null) {
                    continue;
                }
                org.antlr.v4.runtime.Token t = task.tasktype().getStart();
                diagnostics.add(createDiagnostic(t.getLine() - 1, t.getCharPositionInLine(),
                        t.getCharPositionInLine() + t.getText().length(),
                        "Custom process task '" + (task.tName != null ? task.tName.getText() : "")
                                + "' is not supported in form automation: Creator fails to import the application. "
                                + "Write the script as a form workflow instead.",
                        DiagnosticsCodeRegistry.FORM_AUTOMATION_CUSTOM_TASK_UNSUPPORTED.code()));
            }
        }
    }

    public static boolean isFormNameChanged(FormContext ctx, FileContentsTracker fileContentsTracker, URI documentURI) {
        if (ctx == null || ctx.componentName() == null || fileContentsTracker == null) {
            return false;
        }
        String newName = ctx.componentName().getText();
        String oldName = fileContentsTracker.getSymbolTable().getFormName(documentURI);
        if (newName == null || oldName == null) {
            return false;
        }
        return !newName.equalsIgnoreCase(oldName);
    }

    private static boolean cacheFormFields(FormContext ctx, FileContentsTracker fileContentsTracker, URI documentURI) {
        if (fileContentsTracker == null || ctx.col == null) {
            return false;
        }
        String formName = fileContentsTracker.getSymbolTable().getFormName(documentURI);
        if (formName == null) {
            return false;
        }
        Set<String> fieldNames = new HashSet<>();
        for (FormFieldsContext col : ctx.col) {
            for (FieldDefContext fieldDef : col.fld) {
                if (fieldDef.fieldName != null) {
                    String raw = fieldDef.fieldName.getText();

                    if (raw.length() >= 2 && raw.charAt(0) == '"' && raw.charAt(raw.length() - 1) == '"') {
                        raw = raw.substring(1, raw.length() - 1);
                    }
                    raw = raw.trim().toLowerCase();
                    if (!raw.isEmpty()) {
                        fieldNames.add(raw);
                    }
                }
            }
        }

        FormSymbol form =
                fileContentsTracker.getSymbolTable().resolveFormSymbol(formName, documentURI);
        if (form == null) {

            return true;
        }
        Set<String> existingNames = form.getFieldNames();
        if (existingNames.isEmpty() && form.isFromWorkspaceScan()) {

            return true;
        }
        return !existingNames.equals(fieldNames);
    }

    private static boolean validateFormName(FormContext ctx, List<Diagnostic> diagnostics,
                                         FileContentsTracker fileContentsTracker, URI documentURI) {
        if (ctx.componentName() == null) {
            return false;
        }
        String formName = ctx.componentName().getText();
        int startLine = ctx.componentName().getStart().getLine() - 1;
        int startIndex = ctx.componentName().getStart().getCharPositionInLine();
        int endIndex = startIndex + formName.length();

        String formNameContent = stripQuotes(formName);
        if (formNameContent.isEmpty()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "formName must not be empty", DiagnosticsCodeRegistry.FORM_NAME_INVALID.code()));
        } else if (formNameContent.length() > MAX_NAME_LENGTH) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "formName must not exceed " + MAX_NAME_LENGTH + " characters", DiagnosticsCodeRegistry.FORM_NAME_INVALID.code()));
        } else {
            String dirName = formDirNameFromURI(documentURI);
            if (!dirName.isEmpty() && !dirName.equalsIgnoreCase(formNameContent)) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "File name '" + dirName + "' and link name '" + formNameContent + "' are different",
                        DiagnosticsCodeRegistry.FORM_FILE_NAME_MISMATCH.code()));
            }
        }

        var dupApp = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        if (dupApp != null && !formNameContent.isEmpty()) {
            dupApp.recordFormReference(documentURI, formNameContent);
        }
        URI existingURI = fileContentsTracker.getSymbolTable().getURIForFormNameInApp(formName, documentURI);
        if (existingURI != null && !existingURI.equals(documentURI)) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Form '" + formNameContent + "' already exists in this application", DiagnosticsCodeRegistry.FORM_NAME_INVALID.code()));
        }

        if (formNameContent.isEmpty()) {
            return false;
        }
        return fileContentsTracker.getSymbolTable().setFormName(documentURI, formNameContent);
    }

    private static void validateFormCustomize(FormCustomizeDefContext ctx, List<Diagnostic> diagnostics) {
        for (IconPathContext iconPath : ctx.iconPath()) {
            org.antlr.v4.runtime.tree.TerminalNode iconVal = iconPath.DOUBLE_QOUTE_CONSTANT();
            if (iconVal != null) {
                String icon = iconVal.getText();
                String iconContent = stripQuotes(icon);
                int line  = iconVal.getSymbol().getLine() - 1;
                int start = iconVal.getSymbol().getCharPositionInLine();
                int end   = start + icon.length();
                if (iconContent.trim().isEmpty()) {
                    diagnostics.add(createDiagnostic(line, start, end,
                            "customize 'icon' value must not be empty", DiagnosticsCodeRegistry.FORM_ICON_EMPTY.code()));
                }
            }
        }

        for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormCustomizeWidthContext widthCtx
                : ctx.formCustomizeWidth()) {
            org.antlr.v4.runtime.tree.TerminalNode numToken = widthCtx.WHOLE_NUMBER_CONSTANT();
            if (numToken != null) {
                int widthVal = Integer.parseInt(numToken.getText());
                if (widthVal <= 0) {
                    int line  = numToken.getSymbol().getLine() - 1;
                    int start = numToken.getSymbol().getCharPositionInLine();
                    int end   = start + numToken.getText().length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "customize 'label width' must be a positive value", DiagnosticsCodeRegistry.FORM_LABEL_WIDTH_INVALID.code()));
                }
            }
        }
    }

    private static void validateFormProperties(FormPropertiesContext ctx, List<Diagnostic> diagnostics) {
        if (ctx.formPropertiesAttr() == null) {
            return;
        }
        for (TotalEntriesDefinitionContext totalCtx : ctx.formPropertiesAttr().totalEntriesDefinition()) {
            AllowedCountContext countCtx = totalCtx.allowedCount();
            if (countCtx != null && countCtx.WHOLE_NUMBER_CONSTANT() != null) {
                String countStr = countCtx.WHOLE_NUMBER_CONSTANT().getText();
                long count = Long.parseLong(countStr);
                if (count <= 0) {
                    int line  = countCtx.WHOLE_NUMBER_CONSTANT().getSymbol().getLine() - 1;
                    int start = countCtx.WHOLE_NUMBER_CONSTANT().getSymbol().getCharPositionInLine();
                    int end   = start + countStr.length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "total entries 'allowed count' must be greater than 0", DiagnosticsCodeRegistry.FORM_TOTAL_ENTRIES_INVALID.code()));
                }
            }
            if (totalCtx.exceedMessage() != null) {
                validateMessageMaxLength(totalCtx.exceedMessage().DOUBLE_QOUTE_CONSTANT(),
                        "total entries exceed", diagnostics);
            }
        }
        for (EntriesPerUserDefinitionContext epuCtx : ctx.formPropertiesAttr().entriesPerUserDefinition()) {
            AllowedCountContext countCtx = epuCtx.allowedCount();
            if (countCtx != null && countCtx.WHOLE_NUMBER_CONSTANT() != null) {
                String countStr = countCtx.WHOLE_NUMBER_CONSTANT().getText();
                if (!"1".equals(countStr)) {
                    int line  = countCtx.WHOLE_NUMBER_CONSTANT().getSymbol().getLine() - 1;
                    int start = countCtx.WHOLE_NUMBER_CONSTANT().getSymbol().getCharPositionInLine();
                    int end   = start + countStr.length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "entries per user 'allowed count' must be 1", DiagnosticsCodeRegistry.FORM_ENTRIES_PER_USER_INVALID.code()));
                }
            }
            if (epuCtx.exceedMessage() != null) {
                validateMessageMaxLength(epuCtx.exceedMessage().DOUBLE_QOUTE_CONSTANT(),
                        "entries per user exceed", diagnostics);
            }
        }
        for (EntriesPerIPDefinitionContext epiCtx : ctx.formPropertiesAttr().entriesPerIPDefinition()) {
            AllowedCountContext countCtx = epiCtx.allowedCount();
            if (countCtx != null && countCtx.WHOLE_NUMBER_CONSTANT() != null) {
                String countStr = countCtx.WHOLE_NUMBER_CONSTANT().getText();
                if (!"1".equals(countStr)) {
                    int line  = countCtx.WHOLE_NUMBER_CONSTANT().getSymbol().getLine() - 1;
                    int start = countCtx.WHOLE_NUMBER_CONSTANT().getSymbol().getCharPositionInLine();
                    int end   = start + countStr.length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "entries per IP 'allowed count' must be 1", DiagnosticsCodeRegistry.FORM_FILE_NAME_MISMATCH.code()));
                }
            }
            if (epiCtx.exceedMessage() != null) {
                validateMessageMaxLength(epiCtx.exceedMessage().DOUBLE_QOUTE_CONSTANT(),
                        "entries per IP exceed", diagnostics);
            }
        }
        for (StartTimeDefinitionContext stCtx : ctx.formPropertiesAttr().startTimeDefinition()) {
            if (stCtx.startMessage() != null) {
                validateMessageMaxLength(stCtx.startMessage().DOUBLE_QOUTE_CONSTANT(),
                        "start time", diagnostics);
            }
        }
        for (EndTimeDefinitionContext etCtx : ctx.formPropertiesAttr().endTimeDefinition()) {
            if (etCtx.endMessage() != null) {
                validateMessageMaxLength(etCtx.endMessage().DOUBLE_QOUTE_CONSTANT(),
                        "end time", diagnostics);
            }
        }
        validateFormAvailability(ctx, diagnostics);
    }

    private static void validateFormAvailability(FormPropertiesContext ctx, List<Diagnostic> diagnostics) {
        List<StartTimeDefinitionContext> startTimes = ctx.formPropertiesAttr().startTimeDefinition();
        List<EndTimeDefinitionContext>   endTimes   = ctx.formPropertiesAttr().endTimeDefinition();

        if (startTimes.isEmpty() && endTimes.isEmpty()) {
            return;
        }

        for (StartTimeDefinitionContext stCtx : startTimes) {
            validateTimeValueNotEmpty(stCtx.validationTime(), "start time", diagnostics);
        }
        for (EndTimeDefinitionContext etCtx : endTimes) {
            validateTimeValueNotEmpty(etCtx.validationTime(), "end time", diagnostics);
        }

        if (startTimes.size() == 1 && endTimes.size() == 1) {
            String startVal = extractTimeValue(startTimes.get(0).validationTime());
            String endVal   = extractTimeValue(endTimes.get(0).validationTime());
            if (startVal != null && endVal != null && !startVal.isEmpty() && !endVal.isEmpty()) {
                LocalDateTime startDt = tryParseDateTime(startVal);
                LocalDateTime endDt   = tryParseDateTime(endVal);
                if (startDt != null && endDt != null && !startDt.isBefore(endDt)) {
                    ValidationTimeContext etTimeCtx = endTimes.get(0).validationTime();
                    int line  = etTimeCtx.getStart().getLine() - 1;
                    int start = etTimeCtx.getStart().getCharPositionInLine();
                    int end   = etTimeCtx.getStop().getCharPositionInLine()
                              + etTimeCtx.getStop().getText().length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "Form 'end time' must be after 'start time'", DiagnosticsCodeRegistry.FORM_TIME_VALUE_INVALID.code()));
                }
            }
        }
    }

    private static void validateTimeValueNotEmpty(ValidationTimeContext ctx, String label,
                                                   List<Diagnostic> diagnostics) {
        if (ctx == null) {
            return;
        }
        org.antlr.v4.runtime.tree.TerminalNode valToken = ctx.DOUBLE_QOUTE_CONSTANT() != null
                ? ctx.DOUBLE_QOUTE_CONSTANT() : ctx.SINGLE_QOUTE_CONSTANT();
        if (valToken == null) {
            return;
        }
        String raw     = valToken.getText();
        String content = stripQuotes(raw);
        if (content.trim().isEmpty()) {
            int line  = valToken.getSymbol().getLine() - 1;
            int start = valToken.getSymbol().getCharPositionInLine();
            int end   = start + raw.length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "Form '" + label + "' value must not be empty", DiagnosticsCodeRegistry.FORM_TIME_VALUE_INVALID.code()));
        }
    }

    private static String extractTimeValue(ValidationTimeContext ctx) {
        if (ctx == null) {
            return null;
        }
        org.antlr.v4.runtime.tree.TerminalNode valToken = ctx.DOUBLE_QOUTE_CONSTANT() != null
                ? ctx.DOUBLE_QOUTE_CONSTANT() : ctx.SINGLE_QOUTE_CONSTANT();
        if (valToken == null) {
            return null;
        }
        return stripQuotes(valToken.getText()).trim();
    }

    private static LocalDateTime tryParseDateTime(String value) {
        for (DateTimeFormatter fmt : DATE_TIME_FORMATS) {
            try {
                return LocalDateTime.parse(value, fmt);
            } catch (DateTimeParseException ignored) {

            }
        }
        return null;
    }

    private static void validateGeoFencing(GeoFencingContext ctx, List<Diagnostic> diagnostics) {
        if (ctx.props == null) {
            return;
        }
        for (AttributeRuleContext attrRule : ctx.props.frmatt) {
            List<IdentifierContext> identifiers = attrRule.identifier();
            if (identifiers.isEmpty() || attrRule.labCon == null) {
                continue;
            }
            String key   = buildAttributeKey(identifiers);

            String value = stripQuotes(attrRule.labCon.getText().trim());
            int startLine  = attrRule.getStart().getLine() - 1;
            int startIndex = attrRule.labCon.getStart().getCharPositionInLine();
            int endIndex   = attrRule.labCon.getStop().getCharPositionInLine()
                    + attrRule.labCon.getStop().getText().length();

            switch (key) {
                case "latitude":
                    try {
                        float lat = Float.parseFloat(value);
                        if (lat < -90 || lat > 90) {
                            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                                    "geofencing 'latitude' must be between -90 and 90", DiagnosticsCodeRegistry.GEOFENCE_LATITUDE_INVALID.code()));
                        }
                    } catch (NumberFormatException e) {
                        diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                                "geofencing 'latitude' expects a numeric value", DiagnosticsCodeRegistry.GEOFENCE_LATITUDE_INVALID.code()));
                    }
                    break;
                case "longitude":
                    try {
                        float lon = Float.parseFloat(value);
                        if (lon < -180 || lon > 180) {
                            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                                    "geofencing 'longitude' must be between -180 and 180", DiagnosticsCodeRegistry.GEOFENCE_LONGITUDE_INVALID.code()));
                        }
                    } catch (NumberFormatException e) {
                        diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                                "geofencing 'longitude' expects a numeric value", DiagnosticsCodeRegistry.GEOFENCE_LONGITUDE_INVALID.code()));
                    }
                    break;
                case "radius":
                    try {
                        double radius = Double.parseDouble(value.replace(",", ""));
                        if (radius < 0) {
                            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                                    "geofencing 'radius' must be a non-negative value", DiagnosticsCodeRegistry.GEOFENCE_RADIUS_INVALID.code()));
                        }
                    } catch (NumberFormatException e) {
                        diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                                "geofencing 'radius' expects a numeric value", DiagnosticsCodeRegistry.GEOFENCE_RADIUS_INVALID.code()));
                    }
                    break;
                case "unit":

                    char unit = value.isEmpty() ? 0 : value.charAt(0);
                    if (unit != 'M' && unit != 'K' && unit != 'N') {
                        diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                                "Geo Fencing unit can only have M or K or N (M = miles, K = kilometers, N = nautical miles)", DiagnosticsCodeRegistry.GEOFENCE_UNIT_INVALID.code()));
                    }
                    break;
                case "message":
                    String msgContent = stripQuotes(value);
                    if (msgContent.length() > FORM_ERROR_MSG_MAX_LENGTH) {
                        diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                                "geofencing 'message' must not exceed "
                                        + FORM_ERROR_MSG_MAX_LENGTH + " characters", DiagnosticsCodeRegistry.FORM_MESSAGE_TOO_LONG.code()));
                    }
                    break;
            }
        }
    }

    private static void validateColumnCount(FormContext ctx, List<Diagnostic> diagnostics) {
        if (ctx.col == null || ctx.col.size() <= MAX_FORM_COLUMNS) {
            return;
        }
        FormFieldsContext extra = ctx.col.get(MAX_FORM_COLUMNS);
        int sl = extra.getStart().getLine() - 1;
        int si = extra.getStart().getCharPositionInLine();
        int ei = si + extra.getStart().getText().length();
        diagnostics.add(createDiagnostic(sl, si, ei,
                "A form may declare at most " + MAX_FORM_COLUMNS + " 'Columns(...)' blocks",
                DiagnosticsCodeRegistry.FORM_TOO_MANY_COLUMNS_BLOCKS.code()));
    }

    private static void validateMessageMaxLength(org.antlr.v4.runtime.tree.TerminalNode messageToken,
                                                 String label,
                                                 List<Diagnostic> diagnostics) {
        if (messageToken == null) {
            return;
        }
        String raw     = messageToken.getText();
        String content = stripQuotes(raw);
        if (content.length() <= FORM_ERROR_MSG_MAX_LENGTH) {
            return;
        }
        int line  = messageToken.getSymbol().getLine() - 1;
        int start = messageToken.getSymbol().getCharPositionInLine();
        int end   = start + raw.length();
        diagnostics.add(createDiagnostic(line, start, end,
                "Form '" + label + "' message must not exceed "
                        + FORM_ERROR_MSG_MAX_LENGTH + " characters", DiagnosticsCodeRegistry.FORM_MESSAGE_TOO_LONG.code()));
    }

    private static void validateFormTitle(TitleContext titleCtx, List<Diagnostic> diagnostics) {
        if (titleCtx.props == null) {
            return;
        }
        boolean hasOnAdd = false;
        boolean hasOnEdit = false;
        int titleStartLine = titleCtx.getStart().getLine() - 1;
        int titleStartIndex = titleCtx.getStart().getCharPositionInLine();
        int titleEndIndex = titleStartIndex + titleCtx.getStart().getText().length();

        for (AttributeRuleContext attrRule : titleCtx.props.frmatt) {
            List<IdentifierContext> identifiers = attrRule.identifier();
            if (identifiers.isEmpty()) {
                continue;
            }
            String keyStr = buildAttributeKey(identifiers);

            if (!keyStr.equals("displayname") && !keyStr.equals("onadd") && !keyStr.equals("onedit")) {
                diagnostics.add(createDiagnostic(attrRule.getStart().getLine() - 1,
                        attrRule.getStart().getCharPositionInLine(), getAttributeKeyEndIndex(identifiers),
                        "Invalid title attribute '" + keyStr + "'. Supported: displayname, onadd, onedit", DiagnosticsCodeRegistry.FORM_TITLE_ATTRIBUTE_INVALID.code()));
                continue;
            }

            if (keyStr.equals("onadd")) {
                hasOnAdd = true;
            } else if (keyStr.equals("onedit")) {
                hasOnEdit = true;
            }

            if (attrRule.labCon == null) {
                continue;
            }
            String content = stripQuotes(attrRule.labCon.getText().trim());
            int startLine = attrRule.getStart().getLine() - 1;
            int startIndex = attrRule.labCon.getStart().getCharPositionInLine();
            int endIndex = attrRule.labCon.getStop().getCharPositionInLine()
                    + attrRule.labCon.getStop().getText().length();

            if (content.trim().isEmpty()) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "title '" + keyStr + "' must not be empty", DiagnosticsCodeRegistry.FORM_TITLE_EMPTY.code()));
            } else if (content.length() > MAX_NAME_LENGTH) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "title '" + keyStr + "' must not exceed " + MAX_NAME_LENGTH + " characters", DiagnosticsCodeRegistry.FORM_TITLE_TOO_LONG.code()));
            }
        }

        if ((hasOnAdd || hasOnEdit) && !(hasOnAdd && hasOnEdit)) {
            diagnostics.add(createDiagnostic(titleStartLine, titleStartIndex, titleEndIndex,
                    "Form title requires both 'onadd' and 'onedit' to be configured together", DiagnosticsCodeRegistry.FORM_TITLE_INCOMPLETE.code()));
        }
    }

    private static void validateFormAttributeKeys(FormAttributeContext formAttributeCtx,
                                                   List<Diagnostic> diagnostics) {
        for (AttributeRuleContext attributeRule : formAttributeCtx.frmatt) {
            List<IdentifierContext> identifiers = attributeRule.identifier();
            if (identifiers.isEmpty()) {
                continue;
            }
            String keyStr = buildAttributeKey(identifiers);
            FormAttributeKey formAttributeKey = FormAttributeKey.fromKey(keyStr);
            if (formAttributeKey == null) {
                diagnostics.add(createDiagnostic(attributeRule.getStart().getLine() - 1,
                        attributeRule.getStart().getCharPositionInLine(), getAttributeKeyEndIndex(identifiers),
                        "Form attribute value invalid: '" + keyStr + "'. Supported attributes: " + FormAttributeKey.supportedKeys(), DiagnosticsCodeRegistry.FORM_ATTRIBUTE_UNKNOWN.code()));
            } else {
                validateAttributeValue(attributeRule, formAttributeKey, diagnostics);
            }
        }
    }

    private static void validateAttributeValue(AttributeRuleContext attributeRule,
                                                FormAttributeKey formAttributeKey,
                                                List<Diagnostic> diagnostics) {
        if (attributeRule.labCon == null) {
            return;
        }
        String value = attributeRule.labCon.getText().trim();
        int startLine = attributeRule.getStart().getLine() - 1;
        int startIndex = attributeRule.labCon.getStart().getCharPositionInLine();
        int endIndex = attributeRule.labCon.getStop().getCharPositionInLine()
                + attributeRule.labCon.getStop().getText().length();

        if (formAttributeKey == FormAttributeKey.DISPLAY_NAME) {
            String content = stripQuotes(value);
            if (content.isEmpty()) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "displayname must not be empty", DiagnosticsCodeRegistry.FORM_DISPLAY_NAME_EMPTY.code()));
                return;
            }
            if (content.length() > MAX_NAME_LENGTH) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "displayname must not exceed " + MAX_NAME_LENGTH + " characters", DiagnosticsCodeRegistry.FORM_DISPLAY_NAME_TOO_LONG.code()));
                return;
            }
        }

        FormAttributeKey.ValueType valueType = formAttributeKey.getValueType();
        if (valueType != null) {
            validateDataType(value, valueType, formAttributeKey, startLine, startIndex, endIndex, diagnostics);
        }

        String regexPattern = formAttributeKey.getRegexPattern();
        if (regexPattern != null && !regexPattern.isEmpty()) {
            validateRegex(value, regexPattern, formAttributeKey, startLine, startIndex, endIndex, diagnostics);
        }
    }

    private static void validateDataType(String value, FormAttributeKey.ValueType valueType,
                                          FormAttributeKey formAttributeKey,
                                          int startLine, int startIndex, int endIndex,
                                          List<Diagnostic> diagnostics) {
        switch (valueType) {
            case STRING:
                if (!(value.startsWith("\"") && value.endsWith("\""))) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "'" + formAttributeKey.getKey() + "' expects a string value (e.g., \"text\")", DiagnosticsCodeRegistry.FORM_ATTRIBUTE_NOT_STRING.code()));
                }
                break;
            case BOOLEAN:
                if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "'" + formAttributeKey.getKey() + "' expects a boolean value (true/false)", DiagnosticsCodeRegistry.FORM_ATTRIBUTE_NOT_BOOLEAN.code()));
                }
                break;
            case INTEGER:
            case LONG:
                if (!value.matches("\\d+")) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "'" + formAttributeKey.getKey() + "' expects a numeric value", DiagnosticsCodeRegistry.FORM_ATTRIBUTE_NOT_NUMERIC.code()));
                }
                break;
        }
    }

    private static void validateRegex(String value, String regexPattern, FormAttributeKey formAttributeKey,
                                       int startLine, int startIndex, int endIndex,
                                       List<Diagnostic> diagnostics) {
        if (!stripQuotes(value).matches("(?i)" + regexPattern)) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + formAttributeKey.getKey() + "' expects one of: " + regexPattern.replace("|", ", "), DiagnosticsCodeRegistry.FORM_ATTRIBUTE_OPTION_INVALID.code()));
        }
    }

    private static void validateActionSubmit(FormContext ctx, List<Diagnostic> diagnostics) {
        if (ctx.frmAct != null || isStatelessForm(ctx.frmAttr)) {
            return;
        }
        int line  = ctx.getStart().getLine() - 1;
        int start = ctx.getStart().getCharPositionInLine();
        int end   = start + ctx.getStart().getText().length();
        diagnostics.add(createDiagnostic(line, start, end,
                "Form must have an action block with at least one submit button", DiagnosticsCodeRegistry.FORM_SUBMIT_BUTTON_REQUIRED.code()));
    }

    private static boolean isStatelessForm(FormAttributeContext frmAttr) {
        if (frmAttr == null) {
            return false;
        }
        for (AttributeRuleContext attrRule : frmAttr.frmatt) {
            List<IdentifierContext> identifiers = attrRule.identifier();
            if (!identifiers.isEmpty() && "storedatainzc".equals(buildAttributeKey(identifiers))) {

                return attrRule.labCon != null
                        && "false".equalsIgnoreCase(attrRule.labCon.getText().trim());
            }
        }
        return false;
    }

    private static void validateNormalActionsNotAllowedInStatelessForm(FormActionContext ctx,
                                                                        List<Diagnostic> diagnostics) {
        NormalActionsContext normalActions = ctx.normalActions();
        if (normalActions == null) {
            return;
        }
        for (OnAddContext onAdd : normalActions.onAdd()) {
            org.antlr.v4.runtime.Token tok = onAdd.getStart();
            diagnostics.add(createDiagnostic(tok.getLine() - 1, tok.getCharPositionInLine(),
                    tok.getCharPositionInLine() + tok.getText().length(),
                    "'on add' block is not allowed when 'store data in zc = false'", DiagnosticsCodeRegistry.FORM_ACTION_BLOCK_WITHOUT_STORAGE.code()));
        }
        for (OnEditContext onEdit : normalActions.onEdit()) {
            org.antlr.v4.runtime.Token tok = onEdit.getStart();
            diagnostics.add(createDiagnostic(tok.getLine() - 1, tok.getCharPositionInLine(),
                    tok.getCharPositionInLine() + tok.getText().length(),
                    "'on edit' block is not allowed when 'store data in zc = false'", DiagnosticsCodeRegistry.FORM_ACTION_BLOCK_WITHOUT_STORAGE.code()));
        }
    }

    private static void validateRecordOwner(FormContext ctx, List<Diagnostic> diagnostics) {
        if (ctx.frmAttr == null) {
            return;
        }
        for (AttributeRuleContext attrRule : ctx.frmAttr.frmatt) {
            List<IdentifierContext> identifiers = attrRule.identifier();
            if (identifiers.isEmpty() || !"recordowner".equals(buildAttributeKey(identifiers))
                    || attrRule.labCon == null) {
                continue;
            }
            String value = stripQuotes(attrRule.labCon.getText().trim());
            int startLine = attrRule.getStart().getLine() - 1;
            int startIndex = attrRule.labCon.getStart().getCharPositionInLine();
            int endIndex = attrRule.labCon.getStop().getCharPositionInLine()
                    + attrRule.labCon.getStop().getText().length();

            if (isStatelessForm(ctx.frmAttr)) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "'recordowner' is not applicable to stateless forms", DiagnosticsCodeRegistry.FORM_RECORD_OWNER_ON_STATELESS.code()));
                return;
            }

            if (value.isEmpty() || "Added_User".equals(value)) {
                return;
            }
            if ("Modified_User".equals(value)) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        invalidRecordOwnerMessage(ctx), DiagnosticsCodeRegistry.FORM_RECORD_OWNER_INVALID.code()));
                return;
            }

            String fieldType = findFieldTypeByLinkName(ctx, value);
            if (fieldType == null) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "'" + value + "' does not exist in this form. " + supportedRecordOwnerValuesMessage(ctx), DiagnosticsCodeRegistry.FORM_RECORD_OWNER_FIELD_NOT_FOUND.code()));
            } else if (!"users".equals(fieldType)) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        invalidRecordOwnerMessage(ctx), DiagnosticsCodeRegistry.FORM_RECORD_OWNER_INVALID.code()));
            }
            return;
        }
    }

    private static String invalidRecordOwnerMessage(FormContext ctx) {
        return "You can use only Single Select user field or Added User as record owner. "
                + supportedRecordOwnerValuesMessage(ctx);
    }

    private static String supportedRecordOwnerValuesMessage(FormContext ctx) {
        return "Supported values: " + String.join(", ", collectValidRecordOwnerValues(ctx));
    }

    private static List<String> collectValidRecordOwnerValues(FormContext ctx) {
        List<String> values = new ArrayList<>();
        values.add("Added_User");
        if (ctx.col != null) {
            for (FormFieldsContext col : ctx.col) {
                for (FieldDefContext fieldDef : col.fld) {
                    if (fieldDef.fieldName == null) {
                        continue;
                    }
                    if ("users".equals(FormFieldValidation.getFieldType(fieldDef))) {
                        values.add(stripQuotes(fieldDef.fieldName.getText().trim()));
                    }
                }
            }
        }
        return values;
    }

    private static String findFieldTypeByLinkName(FormContext ctx, String linkName) {
        if (ctx.col == null) {
            return null;
        }
        for (FormFieldsContext col : ctx.col) {
            for (FieldDefContext fieldDef : col.fld) {
                if (fieldDef.fieldName == null) {
                    continue;
                }
                String name = stripQuotes(fieldDef.fieldName.getText().trim());
                if (name.equalsIgnoreCase(linkName)) {
                    return FormFieldValidation.getFieldType(fieldDef);
                }
            }
        }
        return null;
    }

    private static String buildAttributeKey(List<IdentifierContext> identifiers) {
        StringBuilder key = new StringBuilder();
        for (IdentifierContext keyCtx : identifiers) {
            key.append(keyCtx.getText().toLowerCase());
        }
        return key.toString();
    }

    private static int getAttributeKeyEndIndex(List<IdentifierContext> identifiers) {
        IdentifierContext last = identifiers.get(identifiers.size() - 1);
        return last.getStop().getCharPositionInLine() + last.getText().length();
    }

    private static String formDirNameFromURI(URI documentURI) {
        if (documentURI == null || documentURI.getPath() == null) {
            return "";
        }
        String[] parts = documentURI.getPath().replace('\\', '/').split("/");
        for (int i = 0; i + 1 < parts.length; i++) {
            if (CreatorApplicationDirectorySchema.COMPONENTS_DIR.equalsIgnoreCase(parts[i]) && !parts[i + 1].isEmpty()) {
                return parts[i + 1];
            }
        }
        return "";
    }

    private static String stripQuotes(String value) {
        if (value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2) {
            return value.substring(1, value.length() - 1);
        }
        return value;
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
