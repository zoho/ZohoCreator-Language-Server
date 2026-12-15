package com.zoho.deluge.langserver.v1.compiler.workflow;

import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import com.zoho.deluge.langserver.v1.compiler.CriteriaValidator;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.langserver.v1.compiler.report.ReportWorkflowValidator;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.antlr.v4.runtime.Token;
import com.zoho.deluge.langserver.util.FileContentsTracker;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.validator.ExpressionValidator;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkflowEntry;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.LabelcontentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowActionsNewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowActionsTypeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowGroupNewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowGroupNewVersionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowsByGroupsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BatchWorkflowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.RecordEventContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowCustomProcessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowCustomProcessNewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowCustomProcessTypesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowScriptTypeContext;

public final class WorkflowValidator {

    private static final int MAX_LINK_NAME_LENGTH    = 50;
    private static final int MAX_DISPLAY_NAME_LENGTH = 255;

    private static final Pattern VALID_LINK_NAME =
            Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]*$");

    private static final Set<String> VALID_WORKFLOW_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "form",
                    "approval",
                    "schedule",
                    "presuccess",
                    "payment",
                    "functions",
                    "blueprint",
                    "batchworkflow"
            )));

    private static final String VALID_WORKFLOW_TYPES_MSG =
            "form, approval, schedule, presuccess, payment, functions, Blueprint, batchworkflow";

    private WorkflowValidator() {}

    public static void validateAppWorkFlows(AppWorkFlowsContext ctx, List<Diagnostic> diagnostics,
                                            AppSymbolTable appSymbolTable,
                                            FileContentsTracker fileContentsTracker,
                                            URI documentURI) {
        Set<String> seenLinkNames = new HashSet<>();

        for (AppWorkFlowContext wf : ctx.wfs) {
            validateAppWorkFlow(wf, diagnostics, seenLinkNames, appSymbolTable,
                    fileContentsTracker, documentURI);
        }

        Set<String> batchSeenLinkNames = new HashSet<>();
        for (AppWorkFlowsByGroupsContext group : ctx.gWfs) {
            for (AppWorkFlowContext wf : group.appWorkFlow()) {
                validateAppWorkFlow(wf, diagnostics, seenLinkNames, appSymbolTable,
                        fileContentsTracker, documentURI);
            }
            for (BatchWorkflowContext bw : group.batchWorkflow()) {
                BatchWorkflowValidator.validate(bw, batchSeenLinkNames, appSymbolTable,
                        fileContentsTracker, diagnostics, documentURI);
            }
        }
    }

    public static void validateAppWorkFlow(AppWorkFlowContext ctx, List<Diagnostic> diagnostics,
                                           Set<String> seenLinkNames,
                                           AppSymbolTable appSymbolTable,
                                           FileContentsTracker fileContentsTracker,
                                           URI documentURI) {
        validateWorkflowLinkName(ctx, diagnostics, seenLinkNames);
        validateWorkflowDisplayName(ctx, diagnostics);
        validateWorkflowType(ctx, diagnostics);
        validateButtonAttributeValue(ctx, diagnostics);

        validateDuplicateWorkflowNameAcrossSources(ctx, appSymbolTable, diagnostics, documentURI);

        BlueprintValidator.validate(ctx, appSymbolTable, fileContentsTracker, diagnostics, documentURI);
        ApprovalValidator.validate(ctx, appSymbolTable, fileContentsTracker, diagnostics, documentURI);
        PaymentValidator.validate(ctx, appSymbolTable, fileContentsTracker, diagnostics, documentURI);
        ReportWorkflowValidator.validate(ctx, appSymbolTable, diagnostics, documentURI);
        WorkflowScriptValidator.validateWorkflowScripts(ctx, appSymbolTable, diagnostics,
                fileContentsTracker, documentURI);
        ScheduleAttributeValidator.validate(ctx, appSymbolTable, diagnostics, fileContentsTracker, documentURI);
        validateScheduleStartDateTime(ctx, diagnostics);

        validateScheduleDelayField(ctx, appSymbolTable, diagnostics, documentURI);
        validateScheduleWorkflowActions(ctx, diagnostics);

        String workflowFormName = resolveFormName(ctx);
        FormSymbol workflowForm = appSymbolTable != null && workflowFormName != null
                ? appSymbolTable.getForm(workflowFormName) : null;
        if (workflowForm == null || !workflowForm.isStateless()) {
            validateReportWorkflowAttributesNotInFormWorkflow(ctx, diagnostics, documentURI);
        }
        validateActionsGroupCriteria(ctx, fileContentsTracker, diagnostics, documentURI);
        if (isFunctionsWorkflow(ctx)) {
            validateFunctionMappingArguments(ctx, workflowFormName, workflowForm, diagnostics);
        }
        if (isFormTypeWorkflow(ctx) && workflowFormName == null && ctx.linkName != null) {

            Token tok = ctx.linkName.getStart();
            diagnostics.add(createDiagnostic(tok.getLine() - 1, tok.getCharPositionInLine(),
                    tok.getCharPositionInLine() + ctx.linkName.getText().length(),
                    "In WorkFlow '" + ctx.linkName.getText() + "' form name expected.",
                    DiagnosticsCodeRegistry.WORKFLOW_FORM_REQUIRED.code()));
        }
        if (isFormTypeWorkflow(ctx)) {
            validateSendmailTemplates(ctx, workflowFormName, workflowForm, fileContentsTracker, diagnostics, documentURI);
        }
        populateFormWorkflowLifecycle(ctx, appSymbolTable, documentURI);
    }

    private static final Pattern FIELD_PATH = Pattern.compile("[A-Za-z_]\\w*(\\.[A-Za-z_]\\w*)*");

    private static void validateFunctionMappingArguments(AppWorkFlowContext ctx, String formName, FormSymbol form,
                                                         List<Diagnostic> diagnostics) {
        if (form == null) {
            return;
        }
        List<AppWorkFlowActionsNewContext> actionsBlocks = new ArrayList<>();
        for (AppWorkFlowGroupNewContext group : ctx.wfgroups) {
            actionsBlocks.addAll(group.appWorkFlowActionsNew());
        }
        for (AppWorkFlowGroupNewVersionContext group : ctx.wfgroupsNew) {
            actionsBlocks.addAll(group.appWorkFlowActionsNew());
        }
        for (AppWorkFlowActionsNewContext actions : actionsBlocks) {
            for (var action : actions.supportedActionTypes()) {
                var call = action.functionCallStatement();
                if (call == null || call.functionCall() == null) {
                    continue;
                }
                for (var arg : call.functionCall().expression()) {
                    String text = arg.getText();
                    if (FIELD_PATH.matcher(text).matches() && !isMappableField(text, formName, form)) {
                        int line = arg.getStart().getLine() - 1;
                        int start = arg.getStart().getCharPositionInLine();
                        diagnostics.add(createDiagnostic(line, start, start + text.length(),
                                "Field '" + text + "' does not exist in form '" + formName + "'",
                                DiagnosticsCodeRegistry.FUNCTION_MAPPING_FIELD_NOT_IN_FORM.code()));
                    }
                }
            }
        }
    }

    private static boolean isMappableField(String name, String formName, FormSymbol form) {
        if (name.equals(formName) || ExpressionValidator.isCreatorSystemField(name)
                || Set.of("true", "false", "null").contains(name.toLowerCase())) {
            return true;
        }
        int dot = name.indexOf('.');
        if (dot < 0) {
            if (form.getField(name) != null) {
                return true;
            }

            for (FieldSymbol field : form.getFields().values()) {
                if (field.getCompositeSubFields().stream().anyMatch(name::equalsIgnoreCase)) {
                    return true;
                }
            }
            return false;
        }
        FieldSymbol parent = form.getField(name.substring(0, dot));
        if (parent == null) {
            return false;
        }
        if (parent.isSubFormField()) {
            return true;
        }
        String child = name.substring(dot + 1);
        return parent.getCompositeSubFields().stream().anyMatch(child::equalsIgnoreCase);
    }

    private static void validateSendmailTemplates(AppWorkFlowContext ctx, String formName, FormSymbol form,
                                                  FileContentsTracker fileContentsTracker,
                                                  List<Diagnostic> diagnostics, URI documentURI) {
        if (form == null || (form.getFields().isEmpty() && form.isFromWorkspaceScan())) {
            return;
        }
        List<AppWorkFlowActionsNewContext> actionsBlocks = new ArrayList<>();
        for (AppWorkFlowGroupNewContext group : ctx.wfgroups) {
            actionsBlocks.addAll(group.appWorkFlowActionsNew());
        }
        for (AppWorkFlowGroupNewVersionContext group : ctx.wfgroupsNew) {
            actionsBlocks.addAll(group.appWorkFlowActionsNew());
        }
        for (AppWorkFlowActionsNewContext actions : actionsBlocks) {
            for (var action : actions.supportedActionTypes()) {
                var sendmail = action.sendmailStatement();
                if (sendmail == null) {
                    continue;
                }
                for (var assignment : sendmail.sendmailAssignment()) {
                    var attachments = assignment.sendMailAttachementAssignemnt();
                    if (attachments == null || attachments.children == null) {
                        continue;
                    }
                    List<org.antlr.v4.runtime.tree.ParseTree> children = attachments.children;
                    for (int i = 0; i + 2 < children.size(); i++) {
                        if (!(children.get(i) instanceof org.antlr.v4.runtime.tree.TerminalNode)
                                || ((org.antlr.v4.runtime.tree.TerminalNode) children.get(i)).getSymbol().getType()
                                        != com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.TEMPLATE
                                || !(children.get(i + 2) instanceof IdentifierContext)) {
                            continue;
                        }
                        IdentifierContext nameCtx = (IdentifierContext) children.get(i + 2);
                        String name = nameCtx.getText();
                        if (fileContentsTracker != null && documentURI != null) {
                            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, form.getLinkName(),
                                    com.zoho.deluge.langserver.v1.compiler.CreatorApplicationAnalyzer.TEMPLATE_KEY_PREFIX
                                            + name.toLowerCase());
                        }
                        if (!form.hasTemplate(name) && !"_default".equals(name) && !"_default1".equals(name)) {
                            int line = nameCtx.getStart().getLine() - 1;
                            int start = nameCtx.getStart().getCharPositionInLine();
                            diagnostics.add(createDiagnostic(line, start, start + name.length(),
                                    "Template '" + name + "' does not exist in the form '" + formName + "'.",
                                    DiagnosticsCodeRegistry.WORKFLOW_SENDMAIL_TEMPLATE_NOT_IN_FORM.code()));
                        }
                    }
                }
            }
        }
    }

    private static void validateActionsGroupCriteria(AppWorkFlowContext ctx,
                                                      FileContentsTracker fileContentsTracker,
                                                      List<Diagnostic> diagnostics,
                                                      URI documentURI) {
        if (fileContentsTracker == null) {
            return;
        }
        String formName = resolveFormName(ctx);
        if (formName == null || formName.isEmpty()) {
            return;
        }

        for (AppWorkFlowGroupNewContext group : ctx.wfgroups) {
            for (AppWorkFlowActionsNewContext actions : group.appWorkFlowActionsNew()) {
                if (actions.cri != null) {
                    CriteriaValidator.validateBooleanExpressionFields(
                            actions.cri, formName, fileContentsTracker, diagnostics, documentURI);
                }
            }
        }

        for (AppWorkFlowGroupNewVersionContext group : ctx.wfgroupsNew) {
            for (AppWorkFlowActionsNewContext actions : group.appWorkFlowActionsNew()) {
                if (actions.cri != null) {
                    CriteriaValidator.validateBooleanExpressionFields(
                            actions.cri, formName, fileContentsTracker, diagnostics, documentURI);
                }
            }
        }
    }

    private static String resolveFormName(AppWorkFlowContext ctx) {
        if (ctx == null || ctx.props == null) {
            return null;
        }
        for (AttributeRuleContext attr : ctx.props) {
            if (!attr.identifier().isEmpty()
                    && "form".equalsIgnoreCase(attr.identifier().get(0).getText())
                    && attr.labCon != null) {
                String name = attr.labCon.getText().trim();
                int bracket = name.indexOf('[');
                if (bracket >= 0) {
                    name = name.substring(0, bracket).trim();
                }
                return name;
            }
        }
        return null;
    }

    static void populateFormWorkflowLifecycle(AppWorkFlowContext ctx, AppSymbolTable appSymbolTable, URI documentURI) {
        if (ctx == null || appSymbolTable == null) {
            return;
        }

        String wfLinkName = ctx.linkName != null ? ctx.linkName.getText().trim() : "";
        String wfDisplayName = ctx.dispName != null ? stripQuotes(ctx.dispName.getText()) : "";

        String formName = resolveFormName(ctx);
        if (formName == null || formName.isEmpty()) {
            return;
        }

        FormSymbol formSymbol = appSymbolTable.getForm(formName);
        if (formSymbol == null) {
            return;
        }

        String recordEvent = null;
        if (!ctx.recordEvent().isEmpty()) {
            RecordEventContext re = ctx.recordEvent().get(0);
            if (re.wfScriptAction != null) {
                recordEvent = re.wfScriptAction.getText().trim().toLowerCase();
            }
        }

        List<WorkflowEntry> entries = new ArrayList<>();

        for (AppWorkFlowGroupNewVersionContext group : ctx.wfgroupsNew) {
            WorkflowType eventType = WorkflowScriptValidator.resolveWorkflowType(group.feType);
            boolean hasScript = hasAnyScript(group.appWorkFlowActionsNew());
            entries.add(new WorkflowEntry(wfLinkName, wfDisplayName, eventType, hasScript, recordEvent, documentURI));
        }

        for (AppWorkFlowGroupNewContext group : ctx.wfgroups) {
            WorkflowType eventType = WorkflowScriptValidator.resolveWorkflowType(group.appWorkFlowActionsType());
            boolean hasScript = hasAnyScript(group.appWorkFlowActionsNew());
            entries.add(new WorkflowEntry(wfLinkName, wfDisplayName, eventType, hasScript, recordEvent, documentURI));
        }

        formSymbol.setWorkflowEntriesForWorkflow(wfLinkName, entries);

        if (!entries.isEmpty() && !wfLinkName.isEmpty() && !isApprovalWorkflow(ctx)) {
            appSymbolTable.putWorkflow(entries.get(0));
        }
    }

    private static boolean hasAnyScript(List<AppWorkFlowActionsNewContext> actionsList) {
        for (AppWorkFlowActionsNewContext actions : actionsList) {
            if (!actions.appWorkFlowScriptType().isEmpty()
                    || !actions.appWorkFlowCustomProcess().isEmpty()
                    || !actions.appWorkFlowCustomProcessNew().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static void validateWorkflowLinkName(AppWorkFlowContext ctx,
                                                  List<Diagnostic> diagnostics,
                                                  Set<String> seenLinkNames) {
        IdentifierContext linkNameCtx = ctx.linkName;
        if (linkNameCtx == null) {
            return;
        }
        String raw = linkNameCtx.getText().trim();

        int startLine  = linkNameCtx.getStart().getLine() - 1;
        int startIndex = linkNameCtx.getStart().getCharPositionInLine();
        int endIndex   = startIndex + raw.length();

        if (raw.isEmpty()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Workflow link name must not be empty", DiagnosticsCodeRegistry.WORKFLOW_LINK_NAME_EMPTY.code()));
            return;
        }
        if (!VALID_LINK_NAME.matcher(raw).matches()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Workflow link name '" + raw + "' is invalid. "
                            + "It must start with a letter and contain only letters, digits, or underscores.",
                    DiagnosticsCodeRegistry.WORKFLOW_LINK_NAME_INVALID.code()));
        }
        if (raw.length() > MAX_LINK_NAME_LENGTH) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Workflow link name must not exceed " + MAX_LINK_NAME_LENGTH + " characters",
                    DiagnosticsCodeRegistry.WORKFLOW_LINK_NAME_TOO_LONG.code()));
        }
        if (!seenLinkNames.add(raw.toLowerCase())) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Duplicate workflow link name '" + raw + "'", DiagnosticsCodeRegistry.WORKFLOW_NAME_DUPLICATE.code()));
        }
    }

    private static void validateWorkflowDisplayName(AppWorkFlowContext ctx,
                                                     List<Diagnostic> diagnostics) {
        if (ctx.dispName == null) {
            return;
        }
        String raw   = ctx.dispName.getText();
        String value = stripQuotes(raw);

        int startLine  = ctx.dispName.getLine() - 1;
        int startIndex = ctx.dispName.getCharPositionInLine();
        int endIndex   = startIndex + raw.length();

        if (value.trim().isEmpty()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Workflow display name must not be empty", DiagnosticsCodeRegistry.WORKFLOW_DISPLAY_NAME_EMPTY.code()));
        } else if (value.length() > MAX_DISPLAY_NAME_LENGTH) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Workflow display name must not exceed " + MAX_DISPLAY_NAME_LENGTH + " characters",
                    DiagnosticsCodeRegistry.WORKFLOW_DISPLAY_NAME_TOO_LONG.code()));
        }
    }

    private static void validateWorkflowType(AppWorkFlowContext ctx, List<Diagnostic> diagnostics) {
        AttributeRuleContext typeAttr = findAttribute(ctx, "type");
        if (typeAttr == null || typeAttr.labCon == null) {

            IdentifierContext anchor = ctx.linkName;
            if (anchor != null) {
                int startLine  = anchor.getStart().getLine() - 1;
                int startIndex = anchor.getStart().getCharPositionInLine();
                int endIndex   = startIndex + anchor.getText().length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Workflow must declare a 'type' attribute (e.g. type = form)", DiagnosticsCodeRegistry.WORKFLOW_TYPE_REQUIRED.code()));
            }
            return;
        }

        String typeValue = typeAttr.labCon.getText().trim();
        int startLine  = typeAttr.labCon.getStart().getLine() - 1;
        int startIndex = typeAttr.labCon.getStart().getCharPositionInLine();
        int endIndex   = startIndex + typeValue.length();

        if (!VALID_WORKFLOW_TYPES.contains(typeValue.toLowerCase())) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Invalid workflow type '" + typeValue + "'. Expected one of: "
                            + VALID_WORKFLOW_TYPES_MSG,
                    DiagnosticsCodeRegistry.WORKFLOW_TYPE_INVALID.code()));
        }
    }

    private static void validateDuplicateWorkflowNameAcrossSources(AppWorkFlowContext ctx,
                                                                   AppSymbolTable appSymbolTable,
                                                                   List<Diagnostic> diagnostics,
                                                                   URI documentURI) {
        if (appSymbolTable == null || ctx.linkName == null || isApprovalWorkflow(ctx)) {

            return;
        }
        String workflowName = ctx.linkName.getText();

        appSymbolTable.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.WORKFLOW,
                documentURI, workflowName);
        WorkflowEntry existing = appSymbolTable.getWorkflow(workflowName);
        if (existing != null) {

            boolean isDifferentSource = documentURI == null || existing.getSourceUri() == null
                    || !documentURI.equals(existing.getSourceUri());
            if (isDifferentSource) {
                Token tok = ctx.linkName.getStart();
                diagnostics.add(createDiagnostic(tok.getLine() - 1, tok.getCharPositionInLine(),
                        tok.getCharPositionInLine() + workflowName.length(),
                        "Workflow '" + workflowName + "' with the same name already exists",
                        DiagnosticsCodeRegistry.WORKFLOW_NAME_DUPLICATE.code()));
            }
        }
    }

    private static void validateButtonAttributeValue(AppWorkFlowContext ctx,
                                                      List<Diagnostic> diagnostics) {
        AttributeRuleContext buttonAttr = findAttribute(ctx, "button");
        if (buttonAttr == null || buttonAttr.labCon == null) {
            return;
        }
        if (isQuotedLiteral(buttonAttr.labCon)) {
            int startLine  = buttonAttr.labCon.getStart().getLine() - 1;
            int startIndex = buttonAttr.labCon.getStart().getCharPositionInLine();
            int endIndex   = buttonAttr.labCon.getStop().getCharPositionInLine()
                             + buttonAttr.labCon.getStop().getText().length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'button' value must be an identifier (link name), not a quoted string",
                    DiagnosticsCodeRegistry.WORKFLOW_BUTTON_NOT_IDENTIFIER.code()));
        }
    }

    private static AttributeRuleContext findAttribute(AppWorkFlowContext ctx, String keyName) {
        if (ctx == null || ctx.props == null) {
            return null;
        }
        for (AttributeRuleContext attr : ctx.props) {
            List<IdentifierContext> keys = attr.identifier();
            if (keys == null || keys.isEmpty()) {
                continue;
            }
            if (keyName.equalsIgnoreCase(keys.get(0).getText())) {
                return attr;
            }
        }
        return null;
    }

    private static boolean isApprovalWorkflow(AppWorkFlowContext ctx) {
        AttributeRuleContext typeAttr = findAttribute(ctx, "type");
        return typeAttr != null && typeAttr.labCon != null
                && "approval".equalsIgnoreCase(typeAttr.labCon.getText().trim());
    }

    private static boolean isFormTypeWorkflow(AppWorkFlowContext ctx) {
        AttributeRuleContext typeAttr = findAttribute(ctx, "type");
        return typeAttr != null && typeAttr.labCon != null
                && "form".equalsIgnoreCase(typeAttr.labCon.getText().trim());
    }

    private static boolean isFunctionsWorkflow(AppWorkFlowContext ctx) {
        AttributeRuleContext typeAttr = findAttribute(ctx, "type");
        return typeAttr != null && typeAttr.labCon != null
                && "functions".equalsIgnoreCase(typeAttr.labCon.getText().trim());
    }

    private static final String[] SCHEDULE_DATETIME_FORMATS = {
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "dd-MMM-yyyy HH:mm:ss"
    };

    private static boolean isScheduleType(AppWorkFlowContext ctx) {
        AttributeRuleContext typeAttr = findAttribute(ctx, "type");
        if (typeAttr == null || typeAttr.labCon == null) {
            return false;
        }
        return "schedule".equalsIgnoreCase(typeAttr.labCon.getText().trim());
    }

    private static boolean isQuotedLiteral(LabelcontentContext labCon) {
        if (labCon == null) {
            return false;
        }
        String text = labCon.getText();
        return text != null && text.length() >= 2
                && text.charAt(0) == '"' && text.charAt(text.length() - 1) == '"';
    }

    private static void validateScheduleStartDateTime(AppWorkFlowContext ctx,
                                                       List<Diagnostic> diagnostics) {
        if (!isScheduleType(ctx)) {
            return;
        }
        AttributeRuleContext startAttr = findAttribute(ctx, "start");
        if (startAttr == null || startAttr.labCon == null || !isQuotedLiteral(startAttr.labCon)) {
            return;
        }
        String raw = startAttr.labCon.getText();
        String value = stripQuotes(raw);

        boolean parsed = false;
        for (String pattern : SCHEDULE_DATETIME_FORMATS) {
            SimpleDateFormat df = new SimpleDateFormat(pattern);
            df.setLenient(false);
            try {
                df.parse(value);
                parsed = true;
                break;
            } catch (ParseException ignored) {

            }
        }
        if (!parsed) {
            int startLine  = startAttr.labCon.getStart().getLine() - 1;
            int startIndex = startAttr.labCon.getStart().getCharPositionInLine();
            int endIndex   = startIndex + raw.length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Schedule start '" + value + "' is not a valid datetime literal. "
                            + "Expected format yyyy-MM-dd HH:mm:ss",
                    DiagnosticsCodeRegistry.SCHEDULE_START_INVALID.code()));
        }
    }

    private static void validateScheduleDelayField(AppWorkFlowContext ctx,
                                                   AppSymbolTable appSymbolTable,
                                                   List<Diagnostic> diagnostics,
                                                   URI documentURI) {
        if (!isScheduleType(ctx) || appSymbolTable == null) {
            return;
        }
        String formName = resolveFormName(ctx);
        if (formName == null || formName.isEmpty()) {
            return;
        }
        if (documentURI != null) {
            appSymbolTable.recordFormReference(documentURI, formName);
        }
        FormSymbol formSymbol = appSymbolTable.getForm(formName);
        if (formSymbol == null) {
            return;
        }

        AttributeRuleContext delayAttr = findAttribute(ctx, "delay");
        if (delayAttr == null || delayAttr.labCon == null) {
            return;
        }
        String rawField = delayAttr.labCon.getText().trim();
        if (rawField.isEmpty() || rawField.startsWith("\"")) {
            return;
        }
        if (documentURI != null && !ExpressionValidator.isCreatorSystemField(rawField)) {
            appSymbolTable.recordFieldReference(documentURI, formName, rawField);
        }
        FieldSymbol field = formSymbol.getField(rawField);
        if (field == null && !ExpressionValidator.isCreatorSystemField(rawField)) {
            int startLine  = delayAttr.labCon.getStart().getLine() - 1;
            int startIndex = delayAttr.labCon.getStart().getCharPositionInLine();
            int endIndex   = startIndex + rawField.length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Schedule delay field '" + rawField
                            + "' does not exist in form '" + formName + "'",
                    DiagnosticsCodeRegistry.SCHEDULE_DELAY_FIELD_NOT_IN_FORM.code()));
        }
    }

    private static void validateScheduleWorkflowActions(AppWorkFlowContext ctx,
                                                         List<Diagnostic> diagnostics) {
        if (!isScheduleType(ctx)) {
            return;
        }

        for (AppWorkFlowGroupNewVersionContext group : ctx.wfgroupsNew) {
            Token tok = group.getStart();
            String triggerText = group.feType != null ? group.feType.getText() : group.getText();
            diagnostics.add(createDiagnostic(tok.getLine() - 1,
                    tok.getCharPositionInLine(),
                    tok.getCharPositionInLine() + triggerText.length(),
                    "'" + triggerText + "' is not supported for workflow type 'schedule'. "
                            + "Schedule workflows must use 'on start' with an 'on load(...)' body",
                    DiagnosticsCodeRegistry.SCHEDULE_TRIGGER_UNSUPPORTED.code()));
        }

        for (AppWorkFlowGroupNewContext group : ctx.wfgroups) {
            AppWorkFlowActionsTypeContext actType = group.appWorkFlowActionsType();
            if (actType == null || actType.START() == null) {
                Token tok = group.getStart();
                String triggerText = actType != null ? actType.getText() : group.getText();
                diagnostics.add(createDiagnostic(tok.getLine() - 1,
                        tok.getCharPositionInLine(),
                        tok.getCharPositionInLine() + triggerText.length(),
                        "'" + triggerText + "' is not supported for workflow type 'schedule'. "
                                + "Schedule workflows must use 'on start' with an 'on load(...)' body",
                        DiagnosticsCodeRegistry.SCHEDULE_TRIGGER_UNSUPPORTED.code()));
                continue;
            }

            for (AppWorkFlowActionsNewContext actions : group.appWorkFlowActionsNew()) {
                for (AppWorkFlowScriptTypeContext scriptType : actions.appWorkFlowScriptType()) {
                    Token tok = scriptType.getStart();
                    String bodyText = "custom deluge script";
                    diagnostics.add(createDiagnostic(tok.getLine() - 1,
                            tok.getCharPositionInLine(),
                            tok.getCharPositionInLine() + bodyText.length(),
                            "'custom deluge script(...)' is not supported inside a schedule "
                                    + "workflow's 'on start' actions. Use 'on load(...)' instead",
                            DiagnosticsCodeRegistry.SCHEDULE_ACTION_UNSUPPORTED.code()));
                }
                for (AppWorkFlowCustomProcessContext nested : actions.appWorkFlowCustomProcess()) {
                    reportIfNotOnLoad(nested.appWorkFlowCustomProcessTypes(), diagnostics);
                }
                for (AppWorkFlowCustomProcessNewContext nested : actions.appWorkFlowCustomProcessNew()) {
                    reportIfNotOnLoad(nested.appWorkFlowCustomProcessTypes(), diagnostics);
                }
            }
        }
    }

    private static void reportIfNotOnLoad(AppWorkFlowCustomProcessTypesContext types,
                                          List<Diagnostic> diagnostics) {
        if (types == null || !types.LOAD_TEXT().isEmpty()) {
            return;
        }
        String triggerText = types.getText();
        Token tok = types.getStart();
        diagnostics.add(createDiagnostic(tok.getLine() - 1,
                tok.getCharPositionInLine(),
                tok.getCharPositionInLine() + triggerText.length(),
                "'" + triggerText + "(...)' is not supported inside a schedule workflow's "
                        + "'on start' actions. Only 'on load(...)' is supported",
                DiagnosticsCodeRegistry.SCHEDULE_ACTION_UNSUPPORTED.code()));
    }

    private static void validateReportWorkflowAttributesNotInFormWorkflow(AppWorkFlowContext ctx,
                                                                          List<Diagnostic> diagnostics,
                                                                          URI documentURI) {
        if (ctx == null || documentURI == null) {
            return;
        }

        if (!isFormWorkflowFile(documentURI)) {
            return;
        }

        if (!isFunctionsWorkflow(ctx)) {
            validateOnClickNotInFormWorkflow(ctx, diagnostics);
        }

        validateButtonAttributeNotInFormWorkflow(ctx, diagnostics);
    }

    private static boolean isFormWorkflowFile(URI documentURI) {
        if (documentURI == null || documentURI.getPath() == null) {
            return false;
        }
        String path = documentURI.getPath().toLowerCase(java.util.Locale.ROOT);
        return path.contains(CreatorApplicationDirectorySchema.segment(CreatorApplicationDirectorySchema.COMPONENTS_DIR))
                && path.contains(CreatorApplicationDirectorySchema.segment(CreatorApplicationDirectorySchema.WORKFLOWS_DIR));
    }

    private static void validateOnClickNotInFormWorkflow(AppWorkFlowContext ctx,
                                                         List<Diagnostic> diagnostics) {
        if (ctx == null) {
            return;
        }

        for (AppWorkFlowGroupNewContext group : ctx.wfgroups) {
            for (AppWorkFlowActionsNewContext actions : group.appWorkFlowActionsNew()) {

                for (AppWorkFlowCustomProcessContext procCtx : actions.appWorkFlowCustomProcess()) {
                    if (containsOnClick(procCtx.appWorkFlowCustomProcessTypes())) {
                        Token tok = procCtx.getStart();
                        diagnostics.add(createDiagnostic(tok.getLine() - 1,
                                tok.getCharPositionInLine(),
                                tok.getCharPositionInLine() + "on".length(),
                                "'on click' event is not supported in FormWorkflow; only supported in ReportWorkflow",
                                DiagnosticsCodeRegistry.FORM_WORKFLOW_ON_CLICK_UNSUPPORTED.code()));
                    }
                }

                for (AppWorkFlowCustomProcessNewContext procNewCtx : actions.appWorkFlowCustomProcessNew()) {
                    if (containsOnClick(procNewCtx.appWorkFlowCustomProcessTypes())) {
                        Token tok = procNewCtx.getStart();
                        diagnostics.add(createDiagnostic(tok.getLine() - 1,
                                tok.getCharPositionInLine(),
                                tok.getCharPositionInLine() + "on".length(),
                                "'on click' event is not supported in FormWorkflow; only supported in ReportWorkflow",
                                DiagnosticsCodeRegistry.FORM_WORKFLOW_ON_CLICK_UNSUPPORTED.code()));
                    }
                }
            }
        }

        for (AppWorkFlowGroupNewVersionContext group : ctx.wfgroupsNew) {
            for (AppWorkFlowActionsNewContext actions : group.appWorkFlowActionsNew()) {

                for (AppWorkFlowCustomProcessContext procCtx : actions.appWorkFlowCustomProcess()) {
                    if (containsOnClick(procCtx.appWorkFlowCustomProcessTypes())) {
                        Token tok = procCtx.getStart();
                        diagnostics.add(createDiagnostic(tok.getLine() - 1,
                                tok.getCharPositionInLine(),
                                tok.getCharPositionInLine() + "on".length(),
                                "'on click' event is not supported in FormWorkflow; only supported in ReportWorkflow",
                                DiagnosticsCodeRegistry.FORM_WORKFLOW_ON_CLICK_UNSUPPORTED.code()));
                    }
                }

                for (AppWorkFlowCustomProcessNewContext procNewCtx : actions.appWorkFlowCustomProcessNew()) {
                    if (containsOnClick(procNewCtx.appWorkFlowCustomProcessTypes())) {
                        Token tok = procNewCtx.getStart();
                        diagnostics.add(createDiagnostic(tok.getLine() - 1,
                                tok.getCharPositionInLine(),
                                tok.getCharPositionInLine() + "on".length(),
                                "'on click' event is not supported in FormWorkflow; only supported in ReportWorkflow",
                                DiagnosticsCodeRegistry.FORM_WORKFLOW_ON_CLICK_UNSUPPORTED.code()));
                    }
                }
            }
        }
    }

    private static boolean containsOnClick(AppWorkFlowCustomProcessTypesContext procTypes) {
        if (procTypes == null) {
            return false;
        }
        String text = procTypes.getText().toLowerCase();
        return text.contains("click");
    }

    private static void validateButtonAttributeNotInFormWorkflow(AppWorkFlowContext ctx,
                                                                 List<Diagnostic> diagnostics) {
        if (ctx == null) {
            return;
        }

        AttributeRuleContext buttonAttr = findAttribute(ctx, "button");
        if (buttonAttr == null || buttonAttr.labCon == null) {
            return;
        }

        int startLine  = buttonAttr.getStart().getLine() - 1;
        int startIndex = buttonAttr.getStart().getCharPositionInLine();
        int endIndex   = startIndex + "button".length();
        diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                "'button' attribute is not supported in FormWorkflow; only supported in ReportWorkflow",
                DiagnosticsCodeRegistry.FORM_WORKFLOW_BUTTON_UNSUPPORTED.code()));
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
