package com.zoho.deluge.langserver.v1.compiler.workflow;

import com.zoho.deluge.langserver.v1.util.ScriptParsing;
import com.zoho.deluge.langserver.v1.compiler.CriteriaValidator;
import com.zoho.deluge.langserver.document.TextPositions;
import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.v1.compiler.PartialParse;
import com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.antlr.v4.runtime.misc.Interval;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BooleanExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FetchDataSimpleContext;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.validator.ExpressionValidator;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowActionsNewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowActionsTypeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowCustomProcessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowCustomProcessNewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowCustomProcessTypesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowGroupNewVersionTypesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SortColumnContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowGroupNewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowGroupLevelContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowGroupNewVersionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowScriptTypeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfTransitionAfterContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfTransitionNormalContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfTransitionParallelContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfTransitionsContext;
import com.zoho.deluge.langserver.v1.validator.SendmailStatementValidator;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ClientTasksContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeleteStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.InsertTaskStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SubFormClientTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DefineVarContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SendmailStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.JsArgTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.MyFetchEndlessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SetValueTaskNewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SupportedActionTypesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.UpdateMultiColumnStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.WorkflowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendMailBCCAssignemntContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendMailCCAssignemntContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendMailReplyToAssignemntContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendMailToAssignemntContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendsmsAssignmentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendsmsConnectionAssignmentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendsmsStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeErrorListener;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeSyntaxError;

public final class WorkflowScriptValidator {

    private WorkflowScriptValidator() {
        throw new IllegalStateException("Utility class");
    }

    public static void validateWorkflowScripts(AppWorkFlowContext wfCtx,
                                               AppSymbolTable appSymbolTable,
                                               List<Diagnostic> diagnostics,
                                               FileContentsTracker fileContentsTracker,
                                               URI documentURI)
    {
        if (wfCtx == null)
        {
            return;
        }

        FormSymbol formSymbol = resolveFormSymbol(wfCtx, appSymbolTable, diagnostics,
                fileContentsTracker, documentURI);

        boolean isDeleteRecordEvent = isDeleteRecordEvent(wfCtx);

        boolean isEditOnlyRecordEvent = isEditOnlyRecordEvent(wfCtx);

        boolean isCustomActionWorkflow = isCustomActionWorkflow(wfCtx);

        for (AppWorkFlowGroupNewVersionContext group : wfCtx.wfgroupsNew)
        {
            WorkflowType wfType = resolveWorkflowType(group.feType);
            if (wfType == WorkflowType.ON_VALIDATE && isDeleteRecordEvent) {
                wfType = WorkflowType.ON_DELETE_VALIDATE;
            } else if (wfType == WorkflowType.ON_VALIDATE && isEditOnlyRecordEvent) {
                wfType = WorkflowType.ON_EDIT_VALIDATE;
            }
            if (isCustomActionWorkflow) {
                wfType = WorkflowType.CUSTOM_ACTION;
            }

            FormSymbol rowFormSymbol = resolveRowFormSymbol(group.feType, formSymbol, appSymbolTable, documentURI);

            String rowSubformFieldName = extractRowSubformFieldName(group.feType);

            validateRowSubformFieldName(group.feType, rowSubformFieldName, formSymbol, appSymbolTable, diagnostics, documentURI);
            for (AppWorkFlowActionsNewContext actions : group.appWorkFlowActionsNew())
            {
                validateActionsScripts(actions, formSymbol, appSymbolTable, fileContentsTracker,
                        wfType, rowFormSymbol, rowSubformFieldName, diagnostics, documentURI);
            }
        }

        for (AppWorkFlowGroupNewContext group : wfCtx.wfgroups)
        {
            WorkflowType wfType = resolveWorkflowType(group.appWorkFlowActionsType());
            if (wfType == WorkflowType.ON_VALIDATE && isDeleteRecordEvent) {
                wfType = WorkflowType.ON_DELETE_VALIDATE;
            } else if (wfType == WorkflowType.ON_VALIDATE && isEditOnlyRecordEvent) {
                wfType = WorkflowType.ON_EDIT_VALIDATE;
            }
            if (isCustomActionWorkflow) {
                wfType = WorkflowType.CUSTOM_ACTION;
            }
            for (AppWorkFlowActionsNewContext actions : group.appWorkFlowActionsNew())
            {
                validateActionsScripts(actions, formSymbol, appSymbolTable, fileContentsTracker, wfType, diagnostics, documentURI);
            }
        }

        boolean isApprovalWorkflow = ApprovalValidator.isApprovalWorkflow(wfCtx);
        for (AppWorkFlowGroupLevelContext level : wfCtx.wflevels)
        {
            for (AppWorkFlowGroupNewContext group : level.appWorkFlowGroupNew())
            {
                WorkflowType wfType = resolveWorkflowType(group.appWorkFlowActionsType());
                for (AppWorkFlowActionsNewContext actions : group.appWorkFlowActionsNew())
                {
                    validateActionsScripts(actions, formSymbol, appSymbolTable, fileContentsTracker,
                            wfType, isApprovalWorkflow, diagnostics, documentURI);
                }
            }
        }

        for (BlueprintWfTransitionsContext transitions : wfCtx.blueprintTransations)
        {
            for (BlueprintWfTransitionNormalContext trans : transitions.blueprintWfTransitionNormal())
            {
                validateBlueprintTransitionAfter(trans.blueprintAfter, formSymbol, appSymbolTable,
                        fileContentsTracker, diagnostics, documentURI);
            }
            for (BlueprintWfTransitionParallelContext parallel : transitions.blueprintWfTransitionParallel())
            {
                for (BlueprintWfTransitionNormalContext trans : parallel.transNormal)
                {
                    validateBlueprintTransitionAfter(trans.blueprintAfter, formSymbol, appSymbolTable,
                            fileContentsTracker, diagnostics, documentURI);
                }
            }
        }
    }

    private static void validateBlueprintTransitionAfter(BlueprintWfTransitionAfterContext afterCtx,
                                                         FormSymbol formSymbol,
                                                         AppSymbolTable appSymbolTable,
                                                         FileContentsTracker fileContentsTracker,
                                                         List<Diagnostic> diagnostics,
                                                         URI documentURI)
    {
        if (afterCtx == null)
        {
            return;
        }

        for (AppWorkFlowActionsNewContext actions : afterCtx.blueprintAction)
        {
            validateActionsScripts(actions, formSymbol, appSymbolTable, fileContentsTracker,
                    WorkflowType.ON_SUCCESS, diagnostics, documentURI);
        }
    }

    private static void validateActionsCriteria(BooleanExpressionContext cri,
                                                 List<Diagnostic> diagnostics) {
        findInputTokensInCriteria(cri, diagnostics);
    }

    private static void findInputTokensInCriteria(ParseTree tree,
                                                   List<Diagnostic> diagnostics) {
        if (tree instanceof TerminalNode) {
            TerminalNode tn = (TerminalNode) tree;
            if (tn.getSymbol().getType() == DelugeV1ApplicationParser.INPUT) {
                int line = tn.getSymbol().getLine() - 1;
                int si   = tn.getSymbol().getCharPositionInLine();
                int ei   = si + "input".length();
                Diagnostic d = new Diagnostic(
                        new Range(new Position(line, si), new Position(line, ei)),
                        "'input' variable is not supported in workflow actions criteria; use the bare field name instead");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.WORKFLOW_CRITERIA_INPUT_UNSUPPORTED.code());
                diagnostics.add(d);
            }
            return;
        }
        for (int i = 0; i < tree.getChildCount(); i++) {
            findInputTokensInCriteria(tree.getChild(i), diagnostics);
        }
    }

    static void validateActionsScripts(AppWorkFlowActionsNewContext actions,
                                               FormSymbol formSymbol,
                                               AppSymbolTable appSymbolTable,
                                               FileContentsTracker fileContentsTracker,
                                               WorkflowType wfType,
                                               List<Diagnostic> diagnostics,
                                               URI documentURI)
    {
        validateActionsScripts(actions, formSymbol, appSymbolTable, fileContentsTracker,
                wfType, false, diagnostics, documentURI);
    }

    static void validateActionsScripts(AppWorkFlowActionsNewContext actions,
                                               FormSymbol formSymbol,
                                               AppSymbolTable appSymbolTable,
                                               FileContentsTracker fileContentsTracker,
                                               WorkflowType wfType,
                                               boolean isApprovalWorkflow,
                                               List<Diagnostic> diagnostics,
                                               URI documentURI)
    {
        validateActionsScripts(actions, formSymbol, appSymbolTable, fileContentsTracker,
                wfType, null, null, isApprovalWorkflow, diagnostics, documentURI);
    }

    static void validateActionsScripts(AppWorkFlowActionsNewContext actions,
                                               FormSymbol formSymbol,
                                               AppSymbolTable appSymbolTable,
                                               FileContentsTracker fileContentsTracker,
                                               WorkflowType wfType,
                                               FormSymbol rowFormSymbol,
                                               List<Diagnostic> diagnostics,
                                               URI documentURI)
    {
        validateActionsScripts(actions, formSymbol, appSymbolTable, fileContentsTracker,
                wfType, rowFormSymbol, null, diagnostics, documentURI);
    }

    static void validateActionsScripts(AppWorkFlowActionsNewContext actions,
                                               FormSymbol formSymbol,
                                               AppSymbolTable appSymbolTable,
                                               FileContentsTracker fileContentsTracker,
                                               WorkflowType wfType,
                                               FormSymbol rowFormSymbol,
                                               String rowSubformFieldName,
                                               List<Diagnostic> diagnostics,
                                               URI documentURI)
    {
        validateActionsScripts(actions, formSymbol, appSymbolTable, fileContentsTracker,
                wfType, rowFormSymbol, rowSubformFieldName, false, diagnostics, documentURI);
    }

    static void validateActionsScripts(AppWorkFlowActionsNewContext actions,
                                               FormSymbol formSymbol,
                                               AppSymbolTable appSymbolTable,
                                               FileContentsTracker fileContentsTracker,
                                               WorkflowType wfType,
                                               FormSymbol rowFormSymbol,
                                               String rowSubformFieldName,
                                               boolean isApprovalWorkflow,
                                               List<Diagnostic> diagnostics,
                                               URI documentURI)
    {

        if (actions.cri != null) {
            validateActionsCriteria(actions.cri, diagnostics);
        }

        for (AppWorkFlowScriptTypeContext scriptCtx : actions.appWorkFlowScriptType())
        {

            if (wfType == WorkflowType.ON_APPROVE || wfType == WorkflowType.ON_REJECT)
            {
                if (scriptCtx.getStart() != null)
                {
                    emitDiagnostic(diagnostics,
                            scriptCtx.getStart().getLine() - 1,
                            scriptCtx.getStart().getCharPositionInLine(),
                            scriptCtx.getStart().getCharPositionInLine() + "custom".length(),
                            "\"custom deluge script\" syntax is not supported in approval workflow actions. Use \"custom\" syntax instead",
                            DiagnosticsCodeRegistry.APPROVAL_CUSTOM_SCRIPT_UNSUPPORTED.code());
                }
                continue;
            }
            validateDelugeScript(scriptCtx.wfScript, formSymbol, appSymbolTable, wfType, rowFormSymbol, rowSubformFieldName, diagnostics, documentURI);
        }

        for (AppWorkFlowCustomProcessContext procCtx : actions.appWorkFlowCustomProcess())
        {
            WorkflowType procWfType = resolveWorkflowType(procCtx.appWorkFlowCustomProcessTypes());

            WorkflowType effectiveType = (wfType != WorkflowType.CUSTOM_ACTION && wfType != WorkflowType.BATCH
                    && procWfType != WorkflowType.DEFAULT)
                    ? procWfType : wfType;
            validateDelugeScript(procCtx.workflow(), formSymbol, appSymbolTable, effectiveType, rowFormSymbol, rowSubformFieldName, diagnostics, documentURI);
        }

        for (AppWorkFlowCustomProcessNewContext procNewCtx : actions.appWorkFlowCustomProcessNew())
        {
            validateDelugeScript(procNewCtx.workflow(), formSymbol, appSymbolTable, wfType, rowFormSymbol, rowSubformFieldName, diagnostics, documentURI);
        }

        if (formSymbol != null)
        {
            for (SupportedActionTypesContext actionCtx : actions.supportedActionTypes())
            {
                validateSupportedActionType(actionCtx, formSymbol, appSymbolTable,
                        fileContentsTracker, wfType, diagnostics, documentURI);
            }
        }
    }

    public static void validateDelugeScript(WorkflowContext wfScript,
                                             FormSymbol formSymbol,
                                             AppSymbolTable appSymbolTable,
                                             WorkflowType wfType,
                                             List<Diagnostic> diagnostics,
                                             URI documentURI)
    {
        validateDelugeScript(wfScript, formSymbol, appSymbolTable, wfType, null, null, diagnostics, documentURI);
    }

    public static void validateDelugeScript(WorkflowContext wfScript,
                                             FormSymbol formSymbol,
                                             AppSymbolTable appSymbolTable,
                                             WorkflowType wfType,
                                             FormSymbol rowFormSymbol,
                                             List<Diagnostic> diagnostics,
                                             URI documentURI)
    {
        validateDelugeScript(wfScript, formSymbol, appSymbolTable, wfType, rowFormSymbol, null, diagnostics, documentURI);
    }

    public static void validateDelugeScript(WorkflowContext wfScript,
                                             FormSymbol formSymbol,
                                             AppSymbolTable appSymbolTable,
                                             WorkflowType wfType,
                                             FormSymbol rowFormSymbol,
                                             String rowSubformFieldName,
                                             List<Diagnostic> diagnostics,
                                             URI documentURI)
    {
        validateDelugeScript(wfScript, formSymbol, appSymbolTable, wfType, rowFormSymbol,
                rowSubformFieldName, diagnostics, documentURI, null);
    }

    public static void validateDelugeScript(WorkflowContext wfScript,
                                             FormSymbol formSymbol,
                                             AppSymbolTable appSymbolTable,
                                             WorkflowType wfType,
                                             FormSymbol rowFormSymbol,
                                             String rowSubformFieldName,
                                             List<Diagnostic> diagnostics,
                                             URI documentURI,
                                             Map<String, DataType> pageParameters)
    {
        if (wfScript == null || wfScript.getStart() == null || wfScript.getStop() == null)
        {
            return;
        }

        int startIdx = wfScript.getStart().getStartIndex();
        int stopIdx  = wfScript.getStop().getStopIndex();
        if (startIdx < 0 || stopIdx < startIdx)
        {
            return;
        }

        String scriptText = wfScript.getStart().getInputStream()
                .getText(Interval.of(startIdx, stopIdx));
        if (scriptText.trim().isEmpty())
        {
            return;
        }

        int scriptStartLine = wfScript.getStart().getLine() - 1;
        int scriptStartCol  = wfScript.getStart().getCharPositionInLine();

        ScriptParsing.Parsed<DelugeV1Parser.WorkflowContext> parsed =
                ScriptParsing.parse(scriptText, DelugeV1Parser::workflow);
        DelugeV1Parser parser = parsed.parser();
        DelugeV1Parser.WorkflowContext workflowCtx = parsed.tree();
        DelugeErrorListener errListener = (DelugeErrorListener) parser.getErrorListeners().get(0);

        for (DelugeSyntaxError syntaxError : errListener.getSyntaxError())
        {
            diagnostics.add(syntaxDiagnostic(syntaxError, scriptStartLine, scriptStartCol));
        }

        List<Diagnostic> scriptDiagnostics = new ArrayList<>();
        DelugeScriptAnalyser scriptAnalyser = new DelugeScriptAnalyser(scriptDiagnostics);

        if (formSymbol != null)
        {
            Range dummyRange = new Range(new Position(0, 0), new Position(0, 0));

            if (wfType != null && wfType.isApprovalWorkflow())
            {
                scriptAnalyser.getDeclaredVariables().put(
                        "approver", new DeclaredVariable(dummyRange, DataType.OBJECT));
            }
        }

        if (rowFormSymbol != null) {
            scriptAnalyser.setRowFormSymbol(rowFormSymbol);
        }
        if (rowSubformFieldName != null) {
            scriptAnalyser.setRowSubformFieldName(rowSubformFieldName);
        }

        scriptAnalyser.initFormSymbol(formSymbol);
        scriptAnalyser.setWorkflowType(wfType);
        scriptAnalyser.setAppSymbolTable(appSymbolTable);

        scriptAnalyser.setDocumentURI(documentURI);
        if (pageParameters != null)
        {
            scriptAnalyser.setPageParameters(pageParameters);
        }

        PartialParse.analyse(errListener.getSyntaxError(), scriptDiagnostics, () -> {
            scriptAnalyser.visit(workflowCtx);
            validateSendsmsConnections(workflowCtx, scriptDiagnostics);
        });

        for (Diagnostic d : scriptDiagnostics)
        {
            diagnostics.add(shifted(d, scriptStartLine, scriptStartCol));
        }
    }

    private static Diagnostic syntaxDiagnostic(DelugeSyntaxError e, int startLine, int startCol)
    {
        Range local = new Range(new Position(e.getStartLine() - 1, e.getStartPositionInLine()),
                new Position(e.getEndLine() - 1, e.getEndPositionInLine()));
        Diagnostic d = new Diagnostic(TextPositions.shift(local, startLine, startCol), e.getMessage());
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.SYNTAX_ERROR.code());
        return d;
    }

    private static Diagnostic shifted(Diagnostic d, int startLine, int startCol)
    {
        Diagnostic out = new Diagnostic(TextPositions.shift(d.getRange(), startLine, startCol), d.getMessage());
        out.setSeverity(d.getSeverity());
        if (d.getCode() != null) { out.setCode(d.getCode()); }
        if (d.getTags() != null) { out.setTags(d.getTags()); }
        return out;
    }

    private static void validateSupportedActionType(SupportedActionTypesContext ctx,
                                                     FormSymbol formSymbol,
                                                     AppSymbolTable appSymbolTable,
                                                     FileContentsTracker fileContentsTracker,
                                                     WorkflowType wfType,
                                                     List<Diagnostic> diagnostics,
                                                     URI documentURI)
    {
        SetValueTaskNewContext setVal = ctx.setValueTaskNew();
        if (setVal != null)
        {
            validateSetValueTaskFields(setVal, formSymbol, diagnostics, appSymbolTable, documentURI);
            return;
        }

        ClientTasksContext clientTasks = ctx.clientTasks();
        if (clientTasks != null)
        {
            JsArgTaskContext jsArgTask = clientTasks.jsArgTask();
            if (jsArgTask != null)
            {
                validateJsArgTaskFields(jsArgTask, formSymbol, diagnostics, appSymbolTable, documentURI);
            }
            return;
        }

        SendmailStatementContext sendmail = ctx.sendmailStatement();
        if (sendmail != null)
        {
            validateSendmailAction(sendmail, formSymbol, appSymbolTable, wfType, diagnostics, documentURI);
            return;
        }

        UpdateMultiColumnStatementContext update = ctx.updateMultiColumnStatement();
        if (update != null)
        {
            validateUpdateMultiColumnAction(update, formSymbol, appSymbolTable, wfType, diagnostics, documentURI);
            return;
        }

        InsertTaskStatementContext insert = ctx.insertTaskStatement();
        if (insert != null)
        {
            validateInsertAction(insert, formSymbol, appSymbolTable, wfType, diagnostics, documentURI);
            return;
        }

        DeleteStatementContext delete = ctx.deleteStatement();
        if (delete != null)
        {
            validateDeleteAction(delete, formSymbol, appSymbolTable, wfType, diagnostics, documentURI);
            return;
        }

        com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SendsmsStatementContext sms
                = ctx.sendsmsStatement();
        if (sms != null)
        {
            validateSendsmsDirectAction(sms, formSymbol, appSymbolTable, wfType, diagnostics, documentURI);
            return;
        }

        SubFormClientTaskContext subForm = ctx.subFormClientTask();
        if (subForm != null)
        {
            validateSubFormClientTask(subForm, formSymbol, diagnostics, appSymbolTable, documentURI);
        }
    }

    @FunctionalInterface
    private interface ScriptParserRule {
        org.antlr.v4.runtime.ParserRuleContext parse(DelugeV1Parser parser);
    }

    @FunctionalInterface
    private interface PostVisitCheck {
        void apply(org.antlr.v4.runtime.tree.ParseTree reparsedTree, List<Diagnostic> localDiagnostics);
    }

    private static void reparseThenValidate(
            org.antlr.v4.runtime.ParserRuleContext appCtx,
            FormSymbol formSymbol,
            AppSymbolTable appSymbolTable,
            WorkflowType wfType,
            List<Diagnostic> diagnostics,
            URI documentURI,
            ScriptParserRule ruleGetter,
            PostVisitCheck postVisit)
    {
        if (appCtx == null || appCtx.getStart() == null || appCtx.getStop() == null)
        {
            return;
        }

        int startIdx = appCtx.getStart().getStartIndex();
        int stopIdx  = appCtx.getStop().getStopIndex();
        if (startIdx < 0 || stopIdx < startIdx)
        {
            return;
        }

        String stmtText = appCtx.getStart().getInputStream()
                .getText(Interval.of(startIdx, stopIdx));
        if (stmtText.trim().isEmpty())
        {
            return;
        }

        int blockStartLine = appCtx.getStart().getLine() - 1;
        int blockStartCol  = appCtx.getStart().getCharPositionInLine();

        ScriptParsing.Parsed<org.antlr.v4.runtime.ParserRuleContext> parsed =
                ScriptParsing.parse(stmtText, ruleGetter::parse);
        DelugeV1Parser parser = parsed.parser();
        DelugeErrorListener errListener = parsed.errors();
        org.antlr.v4.runtime.ParserRuleContext reparsedCtx = parsed.tree();

        for (DelugeSyntaxError syntaxError : errListener.getSyntaxError())
        {
            diagnostics.add(syntaxDiagnostic(syntaxError, blockStartLine, blockStartCol));
        }

        List<Diagnostic> localDiags = new ArrayList<>();
        DelugeScriptAnalyser scriptAnalyser = new DelugeScriptAnalyser(localDiags);

        if (formSymbol != null)
        {
            Range dummyRange = new Range(new Position(0, 0), new Position(0, 0));
            if (wfType != null && wfType.isApprovalWorkflow())
            {
                scriptAnalyser.getDeclaredVariables().put(
                        "approver", new DeclaredVariable(dummyRange, DataType.OBJECT));
            }
            scriptAnalyser.initFormSymbol(formSymbol);
        }
        scriptAnalyser.setWorkflowType(wfType != null ? wfType : WorkflowType.DEFAULT);
        scriptAnalyser.setAppSymbolTable(appSymbolTable);
        scriptAnalyser.setDocumentURI(documentURI);

        PartialParse.analyse(errListener.getSyntaxError(), localDiags, () -> {
            scriptAnalyser.visit(reparsedCtx);
            if (postVisit != null)
            {
                postVisit.apply(reparsedCtx, localDiags);
            }
        });

        for (Diagnostic d : localDiags)
        {
            diagnostics.add(shifted(d, blockStartLine, blockStartCol));
        }
    }

    static void validateUpdateMultiColumnAction(UpdateMultiColumnStatementContext ctx,
                                                         FormSymbol formSymbol,
                                                         AppSymbolTable appSymbolTable,
                                                         WorkflowType wfType,
                                                         List<Diagnostic> diagnostics,
                                                         URI documentURI)
    {
        reparseThenValidate(ctx, formSymbol, appSymbolTable, wfType, diagnostics, documentURI,
                DelugeV1Parser::updateMultiColumnStatement, null);
    }

    private static void validateInsertAction(InsertTaskStatementContext ctx,
                                              FormSymbol formSymbol,
                                              AppSymbolTable appSymbolTable,
                                              WorkflowType wfType,
                                              List<Diagnostic> diagnostics,
                                              URI documentURI)
    {
        reparseThenValidate(ctx, formSymbol, appSymbolTable, wfType, diagnostics, documentURI,
                DelugeV1Parser::insertTaskStatement, null);
    }

    private static void validateDeleteAction(DeleteStatementContext ctx,
                                              FormSymbol formSymbol,
                                              AppSymbolTable appSymbolTable,
                                              WorkflowType wfType,
                                              List<Diagnostic> diagnostics,
                                              URI documentURI)
    {
        reparseThenValidate(ctx, formSymbol, appSymbolTable, wfType, diagnostics, documentURI,
                DelugeV1Parser::deleteStatement, null);
    }

    private static void validateSendsmsDirectAction(
            com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SendsmsStatementContext ctx,
            FormSymbol formSymbol,
            AppSymbolTable appSymbolTable,
            WorkflowType wfType,
            List<Diagnostic> diagnostics,
            URI documentURI)
    {
        reparseThenValidate(ctx, formSymbol, appSymbolTable, wfType, diagnostics, documentURI,
                DelugeV1Parser::sendsmsStatement,
                (tree, localDiags) -> validateSendsmsConnections(tree, localDiags));
    }

    private static void validateSubFormClientTask(SubFormClientTaskContext ctx,
                                                   FormSymbol formSymbol,
                                                   List<Diagnostic> diagnostics,
                                                   AppSymbolTable appSymbolTable,
                                                   URI documentURI)
    {
        if (ctx == null || formSymbol == null)
        {
            return;
        }
        for (IdentifierContext idCtx : ctx.comp)
        {
            String fieldName = idCtx.getText();
            if (fieldName == null || fieldName.isEmpty())
            {
                continue;
            }
            int line  = idCtx.getStart().getLine() - 1;
            int start = idCtx.getStart().getCharPositionInLine();
            int end   = start + fieldName.length();

            recordField(appSymbolTable, documentURI, formSymbol.getLinkName(), fieldName);
            FieldSymbol fieldSym = formSymbol.getField(fieldName);
            if (fieldSym == null)
            {
                Diagnostic d = new Diagnostic(
                        new Range(new Position(line, start), new Position(line, end)),
                        "Field '" + fieldName + "' does not exist in form '"
                                + formSymbol.getLinkName() + "'");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.WORKFLOW_TASK_FIELD_INVALID.code());
                diagnostics.add(d);
            }
            else if (!fieldSym.isSubFormField())
            {
                Diagnostic d = new Diagnostic(
                        new Range(new Position(line, start), new Position(line, end)),
                        "Field '" + fieldName + "' is not a subform field");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.WORKFLOW_TASK_FIELD_INVALID.code());
                diagnostics.add(d);
            }
        }
    }

    private static void validateSendmailAction(SendmailStatementContext ctx,
                                                FormSymbol formSymbol,
                                                AppSymbolTable appSymbolTable,
                                                WorkflowType wfType,
                                                List<Diagnostic> diagnostics,
                                                URI documentURI)
    {
        if (ctx == null || ctx.getStart() == null || ctx.getStop() == null)
        {
            return;
        }

        int startIdx = ctx.getStart().getStartIndex();
        int stopIdx  = ctx.getStop().getStopIndex();
        if (startIdx < 0 || stopIdx < startIdx)
        {
            return;
        }

        String sendmailText = ctx.getStart().getInputStream()
                .getText(Interval.of(startIdx, stopIdx));
        if (sendmailText.trim().isEmpty())
        {
            return;
        }

        int blockStartLine = ctx.getStart().getLine() - 1;
        int blockStartCol  = ctx.getStart().getCharPositionInLine();

        ScriptParsing.Parsed<DelugeV1Parser.SendmailStatementContext> parsedSendmail =
                ScriptParsing.parse(sendmailText, DelugeV1Parser::sendmailStatement);
        DelugeV1Parser parser = parsedSendmail.parser();
        DelugeV1Parser.SendmailStatementContext smCtx = parsedSendmail.tree();
        DelugeErrorListener errListener = (DelugeErrorListener) parser.getErrorListeners().get(0);

        for (DelugeSyntaxError syntaxError : errListener.getSyntaxError())
        {
            diagnostics.add(syntaxDiagnostic(syntaxError, blockStartLine, blockStartCol));
        }

        List<Diagnostic> smDiagnostics = new ArrayList<>();
        DelugeScriptAnalyser scriptAnalyser = new DelugeScriptAnalyser(smDiagnostics);

        Range dummyRange = new Range(new Position(0, 0), new Position(0, 0));
        if (wfType != null && wfType.isApprovalWorkflow())
        {

            scriptAnalyser.getDeclaredVariables().put(
                    "approver", new DeclaredVariable(dummyRange, DataType.OBJECT));
        }

        scriptAnalyser.initFormSymbol(formSymbol);
        scriptAnalyser.setWorkflowType(wfType != null ? wfType : WorkflowType.ON_SUCCESS);
        scriptAnalyser.setAppSymbolTable(appSymbolTable);
        scriptAnalyser.setDocumentURI(documentURI);

        PartialParse.analyse(errListener.getSyntaxError(), smDiagnostics, () -> {
            SendmailStatementValidator.validate(smCtx, scriptAnalyser);
            if (wfType != null && wfType.isApprovalWorkflow())
            {
                validateApproverEmailSubFields(smCtx, smDiagnostics);
            }
        });

        for (Diagnostic d : smDiagnostics)
        {
            diagnostics.add(shifted(d, blockStartLine, blockStartCol));
        }
    }

    private static final Set<String> VALID_APPROVER_SUBFIELDS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("submitter", "all", "current", "next")));

    private static void validateApproverEmailSubFields(
            DelugeV1Parser.SendmailStatementContext smCtx,
            List<Diagnostic> localDiags)
    {
        for (DelugeV1Parser.SendmailAssignmentContext assign : smCtx.sendmailAssignment())
        {
            List<DelugeV1Parser.ExpressionContext> exprs = null;
            SendMailToAssignemntContext to = assign.sendMailToAssignemnt();
            if (to != null)                            { exprs = to.expression(); }
            else
            {
                SendMailCCAssignemntContext cc = assign.sendMailCCAssignemnt();
                if (cc != null)                        { exprs = cc.expression(); }
                else
                {
                    SendMailBCCAssignemntContext bcc = assign.sendMailBCCAssignemnt();
                    if (bcc != null)                   { exprs = bcc.expression(); }
                    else
                    {
                        SendMailReplyToAssignemntContext reply = assign.sendMailReplyToAssignemnt();
                        if (reply != null)             { exprs = reply.expression(); }
                    }
                }
            }

            if (exprs == null)
            {
                continue;
            }

            for (DelugeV1Parser.ExpressionContext expr : exprs)
            {
                walkForApproverSubFieldErrors(expr, localDiags);
            }
        }
    }

    private static void walkForApproverSubFieldErrors(ParseTree node, List<Diagnostic> localDiags)
    {
        if (node == null)
        {
            return;
        }
        if (node instanceof DelugeV1Parser.FetchEndlessContext)
        {
            DelugeV1Parser.FetchEndlessContext fe = (DelugeV1Parser.FetchEndlessContext) node;
            if (fe.identifier() != null
                    && "approver".equalsIgnoreCase(fe.identifier().getText())
                    && !fe.memberIdentifier().isEmpty())
            {
                DelugeV1Parser.MemberIdentifierContext memberCtx = fe.memberIdentifier().get(0);
                String subField = memberCtx.getText();
                if (!VALID_APPROVER_SUBFIELDS.contains(subField.toLowerCase()))
                {
                    int line  = memberCtx.getStart().getLine() - 1;
                    int start = memberCtx.getStart().getCharPositionInLine();
                    int end   = start + subField.length();
                    Diagnostic d = new Diagnostic(
                            new Range(new Position(line, start), new Position(line, end)),
                            "'" + subField + "' is not a valid approver field."
                                    + " Valid fields: approver.submitter, approver.all,"
                                    + " approver.current, approver.next");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                    localDiags.add(d);
                }
            }
            return;
        }
        for (int i = 0; i < node.getChildCount(); i++)
        {
            walkForApproverSubFieldErrors(node.getChild(i), localDiags);
        }
    }

    private static void validateSetValueTaskFields(SetValueTaskNewContext ctx,
                                                    FormSymbol formSymbol,
                                                    List<Diagnostic> diagnostics,
                                                    AppSymbolTable appSymbolTable,
                                                    URI documentURI)
    {
        for (DefineVarContext dv : ctx.defineVar())
        {
            IdentifierContext idCtx = dv.identifier();
            if (idCtx == null)
            {
                continue;
            }
            String fieldName = idCtx.getText();
            if (fieldName == null || fieldName.isEmpty())
            {
                continue;
            }
            recordField(appSymbolTable, documentURI, formSymbol.getLinkName(), fieldName);
            if (formSymbol.getField(fieldName) == null
                    && !ExpressionValidator.isCreatorSystemField(fieldName))
            {
                int sl  = idCtx.getStart().getLine() - 1;
                int si  = idCtx.getStart().getCharPositionInLine();
                int ei  = si + fieldName.length();
                Diagnostic d = new Diagnostic(
                        new Range(new Position(sl, si), new Position(sl, ei)),
                        "Field '" + fieldName + "' does not exist in form '"
                                + formSymbol.getLinkName() + "'");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.WORKFLOW_SET_VALUE_FIELD_NOT_IN_FORM.code());
                diagnostics.add(d);
            }
        }
    }

    private static void validateJsArgTaskFields(JsArgTaskContext ctx,
                                                 FormSymbol formSymbol,
                                                 List<Diagnostic> diagnostics,
                                                 AppSymbolTable appSymbolTable,
                                                 URI documentURI)
    {
        for (MyFetchEndlessContext mfe : ctx.myFetchEndless())
        {

            if (!mfe.memberIdentifier().isEmpty())
            {
                continue;
            }
            IdentifierContext idCtx = mfe.identifier();
            if (idCtx == null)
            {
                continue;
            }
            String fieldName = idCtx.getText();
            if (fieldName == null || fieldName.isEmpty())
            {
                continue;
            }
            recordField(appSymbolTable, documentURI, formSymbol.getLinkName(), fieldName);
            if (formSymbol.getField(fieldName) == null
                    && !ExpressionValidator.isCreatorSystemField(fieldName))
            {
                int sl  = idCtx.getStart().getLine() - 1;
                int si  = idCtx.getStart().getCharPositionInLine();
                int ei  = si + fieldName.length();
                Diagnostic d = new Diagnostic(
                        new Range(new Position(sl, si), new Position(sl, ei)),
                        "Field '" + fieldName + "' does not exist in form '"
                                + formSymbol.getLinkName() + "'");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.WORKFLOW_TASK_FIELD_INVALID.code());
                diagnostics.add(d);
            }
        }
    }

    private static void validateSendsmsConnections(ParseTree root, List<Diagnostic> diagnostics)
    {
        List<SendsmsStatementContext> stmts = new ArrayList<>();
        collectSendsms(root, stmts);
        for (SendsmsStatementContext stmt : stmts)
        {
            int connCount = 0;
            SendsmsConnectionAssignmentContext duplicate = null;
            for (SendsmsAssignmentContext assign : stmt.sendsmsAssignment())
            {
                SendsmsConnectionAssignmentContext conn = assign.sendsmsConnectionAssignment();
                if (conn != null)
                {
                    connCount++;
                    if (connCount > 1 && duplicate == null)
                    {
                        duplicate = conn;
                    }
                }
            }
            if (connCount == 0)
            {
                addSendsmsDiagnostic(stmt, diagnostics,
                        "sendsms task is missing a 'connection:' attribute", DiagnosticsCodeRegistry.SENDSMS_CONNECTION_MISSING.code());
            }
            else if (duplicate != null)
            {
                addSendsmsDiagnostic(duplicate, diagnostics,
                        "sendsms task declares more than one 'connection:' attribute",
                        DiagnosticsCodeRegistry.SENDSMS_CONNECTION_DUPLICATE.code());
            }
        }
    }

    private static void collectSendsms(ParseTree node, List<SendsmsStatementContext> out)
    {
        if (node == null)
        {
            return;
        }
        if (node instanceof SendsmsStatementContext)
        {
            out.add((SendsmsStatementContext) node);
        }
        for (int i = 0; i < node.getChildCount(); i++)
        {
            collectSendsms(node.getChild(i), out);
        }
    }

    private static void addSendsmsDiagnostic(org.antlr.v4.runtime.ParserRuleContext anchor,
                                             List<Diagnostic> diagnostics,
                                             String message, String code)
    {
        if (anchor == null || anchor.getStart() == null)
        {
            return;
        }
        int line  = anchor.getStart().getLine() - 1;
        int col   = anchor.getStart().getCharPositionInLine();
        int endCol = col + anchor.getStart().getText().length();
        Diagnostic d = new Diagnostic(
                new Range(new Position(line, col), new Position(line, endCol)),
                message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(code);
        diagnostics.add(d);
    }

    private static FormSymbol resolveFormSymbol(AppWorkFlowContext wfCtx,
                                                AppSymbolTable appSymbolTable,
                                                List<Diagnostic> diagnostics,
                                                FileContentsTracker fileContentsTracker,
                                                URI documentURI)
    {
        if (appSymbolTable == null)
        {
            return null;
        }

        for (AttributeRuleContext attr : wfCtx.props)
        {

            List<IdentifierContext> keys = attr.identifier();
            if (keys.isEmpty())
            {
                continue;
            }
            String key = keys.get(0).getText();
            if (!"form".equalsIgnoreCase(key))
            {
                continue;
            }
            if (attr.labCon == null || attr.labCon.getStart() == null)
            {
                continue;
            }
            String formLinkName = attr.labCon.getText().trim();

            int bracketIdx = formLinkName.indexOf('[');
            if (bracketIdx >= 0)
            {
                formLinkName = formLinkName.substring(0, bracketIdx).trim();
            }
            if (formLinkName.isEmpty())
            {
                continue;
            }

            if (fileContentsTracker != null) {
                fileContentsTracker.getSymbolTable().recordFormReference(documentURI, formLinkName);
            }
            FormSymbol formSymbol = appSymbolTable.getForm(formLinkName);
            if (formSymbol == null)
            {
                int startLine = attr.labCon.getStart().getLine() - 1;
                int startCol  = attr.labCon.getStart().getCharPositionInLine();
                int endCol    = startCol + formLinkName.length();
                Diagnostic d = new Diagnostic(
                        new Range(new Position(startLine, startCol),
                                  new Position(startLine, endCol)),
                        "Form '" + formLinkName + "' does not exist in this application");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.WORKFLOW_FORM_NOT_FOUND.code());
                diagnostics.add(d);
            }

            if (formSymbol != null)
            {
                FetchDataSimpleContext fetch = findFetchDataSimple(attr.labCon);
                if (fetch != null && fetch.expression() != null)
                {
                    CriteriaValidator.validateExpressionFields(fetch.expression(),
                            formLinkName, fileContentsTracker, diagnostics, documentURI);
                }
            }
            return formSymbol;
        }
        return null;
    }

    private static FetchDataSimpleContext findFetchDataSimple(ParseTree node)
    {
        if (node == null)
        {
            return null;
        }
        if (node instanceof FetchDataSimpleContext)
        {
            return (FetchDataSimpleContext) node;
        }
        for (int i = 0; i < node.getChildCount(); i++)
        {
            FetchDataSimpleContext found = findFetchDataSimple(node.getChild(i));
            if (found != null)
            {
                return found;
            }
        }
        return null;
    }

    private static String extractRowSubformFieldName(AppWorkFlowGroupNewVersionTypesContext feType)
    {
        if (feType == null) { return null; }

        if (!feType.USER().isEmpty()) {
            SortColumnContext trigger = feType.sortColumn();
            if (trigger == null || trigger.fetchField() == null
                    || trigger.fetchField().identifier().size() < 2) { return null; }
            return trigger.fetchField().identifier().get(0).getText();
        }

        if (!feType.ADD_TEXT().isEmpty() && !feType.ROW().isEmpty()
                || !feType.DELETE().isEmpty() && !feType.ROW().isEmpty()) {
            SortColumnContext fieldCtx = feType.field;
            if (fieldCtx == null) { return null; }

            if (fieldCtx.identifier() != null) {
                return fieldCtx.identifier().getText();
            }
            if (fieldCtx.fetchField() != null
                    && !fieldCtx.fetchField().identifier().isEmpty()) {
                return fieldCtx.fetchField().identifier().get(0).getText();
            }
        }
        return null;
    }

    private static void validateRowSubformFieldName(AppWorkFlowGroupNewVersionTypesContext feType,
                                                     String subformFieldName,
                                                     FormSymbol formSymbol,
                                                     AppSymbolTable appSymbolTable,
                                                     List<Diagnostic> diagnostics,
                                                     URI documentURI)
    {
        if (formSymbol == null) {
            return;
        }
        SortColumnContext trigger = feType != null ? feType.sortColumn() : null;
        if (trigger == null) {
            return;
        }

        if (subformFieldName == null)
        {
            if (trigger.identifier() == null) {
                return;
            }
            com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext fieldId
                    = trigger.identifier();
            String fieldName = fieldId.getText();
            int sl = fieldId.getStart().getLine() - 1;
            int si = fieldId.getStart().getCharPositionInLine();
            int ei = fieldId.getStop().getCharPositionInLine()
                     + fieldId.getStop().getText().length();
            recordField(appSymbolTable, documentURI, formSymbol.getLinkName(), fieldName);
            if (formSymbol.getField(fieldName) == null) {
                emitDiagnostic(diagnostics, sl, si, ei,
                        "Field '" + fieldName + "' does not exist in form '"
                        + formSymbol.getLinkName() + "'", DiagnosticsCodeRegistry.WORKFLOW_TRIGGER_FIELD_NOT_IN_FORM.code());
            }
            return;
        }

        if (trigger.fetchField() == null
                || trigger.fetchField().identifier().isEmpty()) {
            return;
        }
        com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext subFieldId
                = trigger.fetchField().identifier().get(0);
        int sl = subFieldId.getStart().getLine() - 1;
        int si = subFieldId.getStart().getCharPositionInLine();
        int ei = subFieldId.getStop().getCharPositionInLine()
                 + subFieldId.getStop().getText().length();

        recordField(appSymbolTable, documentURI, formSymbol.getLinkName(), subformFieldName);
        FieldSymbol field = formSymbol.getField(subformFieldName);
        if (field == null) {
            emitDiagnostic(diagnostics, sl, si, ei,
                    "Field '" + subformFieldName + "' does not exist in form '"
                    + formSymbol.getLinkName() + "'", DiagnosticsCodeRegistry.WORKFLOW_TRIGGER_FIELD_NOT_IN_FORM.code());
            return;
        }
        if (!field.isSubFormField()) {
            emitDiagnostic(diagnostics, sl, si, ei,
                    "Field '" + subformFieldName + "' is not a subform (grid) field; "
                    + "'on user input of SubForm.Field' requires a grid field as the trigger",
                    DiagnosticsCodeRegistry.WORKFLOW_TRIGGER_FIELD_NOT_SUBFORM.code());
            return;
        }

        if (trigger.fetchField().identifier().size() < 2) {
            return;
        }
        com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext triggerFieldId
                = trigger.fetchField().identifier().get(1);
        String triggerFieldName = triggerFieldId.getText();
        int tsl = triggerFieldId.getStart().getLine() - 1;
        int tsi = triggerFieldId.getStart().getCharPositionInLine();
        int tei = triggerFieldId.getStop().getCharPositionInLine()
                  + triggerFieldId.getStop().getText().length();

        java.util.Map<String, FieldSymbol> subformFields = null;
        String refFormName = field.getLookupFormName();
        if (refFormName == null && field.hasInlineSubFormFields()) {
            subformFields = field.getInlineSubFormFields();
        } else if (refFormName != null && appSymbolTable != null) {
            recordField(appSymbolTable, documentURI, refFormName, triggerFieldName);
            FormSymbol refForm = appSymbolTable.getForm(refFormName);
            if (refForm != null) {
                subformFields = refForm.getFields();
            }
        }

        if (subformFields != null && !subformFields.containsKey(triggerFieldName)) {
            emitDiagnostic(diagnostics, tsl, tsi, tei,
                    "Field '" + triggerFieldName + "' does not exist in subform '"
                    + subformFieldName + "'", DiagnosticsCodeRegistry.WORKFLOW_TRIGGER_FIELD_NOT_IN_FORM.code());
        }
    }

    private static void recordField(AppSymbolTable appSymbolTable, URI documentURI,
                                    String formName, String fieldName) {
        if (appSymbolTable != null && documentURI != null && formName != null && fieldName != null
                && !ExpressionValidator.isCreatorSystemField(fieldName)) {
            appSymbolTable.recordFormReference(documentURI, formName);
            appSymbolTable.recordFieldReference(documentURI, formName, fieldName);
        }
    }

    private static void emitDiagnostic(List<Diagnostic> diagnostics,
                                        int startLine, int startCol, int endCol,
                                        String message, String code)
    {
        Diagnostic d = new Diagnostic(
                new Range(new Position(startLine, startCol), new Position(startLine, endCol)),
                message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(code);
        diagnostics.add(d);
    }

    private static FormSymbol resolveRowFormSymbol(AppWorkFlowGroupNewVersionTypesContext feType,
                                                    FormSymbol mainFormSymbol,
                                                    AppSymbolTable appSymbolTable,
                                                    URI documentURI)
    {
        String subformFieldName = extractRowSubformFieldName(feType);
        if (subformFieldName == null || subformFieldName.isEmpty()) {
            return null;
        }
        if (mainFormSymbol == null) {
            return null;
        }
        FieldSymbol subformField = mainFormSymbol.getField(subformFieldName);
        if (subformField == null || !subformField.isSubFormField()) {
            return null;
        }
        String refFormName = subformField.getLookupFormName();
        if (refFormName != null && !refFormName.isEmpty())
        {

            if (appSymbolTable != null && documentURI != null) {
                appSymbolTable.recordFormReference(documentURI, refFormName);
            }
            return appSymbolTable != null ? appSymbolTable.getForm(refFormName) : null;
        }

        if (!subformField.hasInlineSubFormFields()) {
            return null;
        }
        FormSymbol synthetic = new FormSymbol(null, subformFieldName);
        synthetic.setFields(new java.util.HashMap<>(subformField.getInlineSubFormFields()));
        return synthetic;
    }

    private static boolean isCustomActionWorkflow(AppWorkFlowContext wfCtx)
    {
        if (wfCtx == null || wfCtx.props == null) {
            return false;
        }
        for (AttributeRuleContext attr : wfCtx.props) {
            if (!attr.identifier().isEmpty()
                    && "type".equalsIgnoreCase(attr.identifier().get(0).getText())
                    && attr.labCon != null) {
                return "functions".equalsIgnoreCase(attr.labCon.getText().trim());
            }
        }
        return false;
    }

    private static boolean isDeleteRecordEvent(AppWorkFlowContext wfCtx)
    {
        if (wfCtx == null || wfCtx.recordEvent().isEmpty()) {
            return false;
        }
        com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.RecordEventContext re =
                wfCtx.recordEvent().get(0);
        if (re.wfScriptAction == null) {
            return false;
        }
        return resolveWorkflowType(re.wfScriptAction) == WorkflowType.ON_DELETE;
    }

    private static boolean isEditOnlyRecordEvent(AppWorkFlowContext wfCtx)
    {
        if (wfCtx == null || wfCtx.recordEvent().isEmpty()) {
            return false;
        }
        com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.RecordEventContext re =
                wfCtx.recordEvent().get(0);
        if (re.wfScriptAction == null) {
            return false;
        }
        return resolveWorkflowType(re.wfScriptAction) == WorkflowType.ON_EDIT;
    }

    static WorkflowType resolveWorkflowType(AppWorkFlowGroupNewVersionTypesContext feType)
    {
        if (feType == null)
        {
            return WorkflowType.DEFAULT;
        }
        if (!feType.LOAD_TEXT().isEmpty())     { return WorkflowType.ON_LOAD; }
        if (!feType.VALIDATE_TEXT().isEmpty()) { return WorkflowType.ON_VALIDATE; }

        if (!feType.ADD_TEXT().isEmpty() && !feType.ROW().isEmpty()) { return WorkflowType.ON_ADD_ROW; }
        if (!feType.ADD_TEXT().isEmpty())      { return WorkflowType.ON_ADD; }

        if (!feType.DELETE().isEmpty() && !feType.ROW().isEmpty()) { return WorkflowType.ON_DELETE_ROW; }
        if (!feType.DELETE().isEmpty())        { return WorkflowType.ON_DELETE; }
        if (!feType.CLICK_TEXT().isEmpty())    { return WorkflowType.ON_CLICK; }
        if (!feType.SUCCESS().isEmpty())       { return WorkflowType.ON_SUCCESS; }
        if (!feType.UPDATE().isEmpty())        { return WorkflowType.ON_UPDATE; }

        if (!feType.USER().isEmpty()) {
            SortColumnContext trigger = feType.sortColumn();
            if (trigger != null && trigger.fetchField() != null
                    && trigger.fetchField().identifier().size() >= 2) {
                return WorkflowType.ON_ROW_CHANGE;
            }
            return WorkflowType.ON_CHANGE;
        }
        return WorkflowType.DEFAULT;
    }

    static WorkflowType resolveWorkflowType(AppWorkFlowCustomProcessTypesContext procType)
    {
        if (procType == null)
        {
            return WorkflowType.DEFAULT;
        }
        if (!procType.LOAD_TEXT().isEmpty())     { return WorkflowType.ON_LOAD; }
        if (!procType.VALIDATE_TEXT().isEmpty()) { return WorkflowType.ON_VALIDATE; }
        if (!procType.ADD_TEXT().isEmpty() && !procType.ROW().isEmpty()) { return WorkflowType.ON_ADD_ROW; }
        if (!procType.ADD_TEXT().isEmpty())      { return WorkflowType.ON_ADD; }
        if (!procType.DELETE().isEmpty() && !procType.ROW().isEmpty()) { return WorkflowType.ON_DELETE_ROW; }
        if (!procType.DELETE().isEmpty())        { return WorkflowType.ON_DELETE; }
        if (!procType.CLICK_TEXT().isEmpty())    { return WorkflowType.ON_CLICK; }
        if (!procType.SUCCESS().isEmpty())       { return WorkflowType.ON_SUCCESS; }
        if (!procType.UPDATE().isEmpty())        { return WorkflowType.ON_UPDATE; }
        if (!procType.USER().isEmpty())          { return WorkflowType.ON_CHANGE; }
        return WorkflowType.DEFAULT;
    }

    static WorkflowType resolveWorkflowType(AppWorkFlowActionsTypeContext actType)
    {
        if (actType == null)
        {
            return WorkflowType.DEFAULT;
        }

        String text = actType.getText().toLowerCase();
        if (text.contains("load"))    { return WorkflowType.ON_LOAD; }
        if (text.contains("add"))     { return WorkflowType.ON_ADD; }
        if (text.contains("edit"))    { return WorkflowType.ON_EDIT; }
        if (text.contains("delete"))  { return WorkflowType.ON_DELETE; }
        if (text.contains("click"))   { return WorkflowType.ON_CLICK; }
        if (text.contains("success")) { return WorkflowType.ON_SUCCESS; }

        if (text.contains("approve")) { return WorkflowType.ON_APPROVE; }
        if (text.contains("reject"))  { return WorkflowType.ON_REJECT; }
        if (text.contains("failure")) { return WorkflowType.ON_SUCCESS; }
        if (text.contains("payment")) { return WorkflowType.ON_SUCCESS; }
        return WorkflowType.DEFAULT;
    }
}
