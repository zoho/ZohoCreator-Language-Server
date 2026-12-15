package com.zoho.deluge.langserver.v1.compiler.workflow;

import com.zoho.deluge.langserver.v1.compiler.CriteriaValidator;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.validator.ExpressionValidator;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfStartContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfStageContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfStagesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfTransitionBeforeConfExecutionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfTransitionBeforeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfTransitionCriteriaContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfTransitionNormalContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfTransitionOwnerContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfTransitionParallelContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfTransitionsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BlueprintWfDuringContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.LabelcontentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SetvalueattrContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SetvaluesContext;

public final class BlueprintValidator {

    private static final Set<String> NON_MAPPABLE_FIELD_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "subform", "systemlookup"
            )));

    private static final int MAX_STAGES              = 100;
    private static final int MAX_TRANSITIONS         = 100;
    private static final int MAX_COMMON_TRANSITIONS  = 5;
    private static final int MAX_PARALLEL_TRANSITIONS = 5;
    private static final int MAX_TRANSITIONS_IN_PARALLEL = 5;
    private static final int MAX_TRANSITION_LINK_NAME_LEN = 50;
    private static final int MAX_DISPLAY_NAME_LEN    = 255;

    private static final int MAX_FIELDS_PER_TRANSITION_DURING = 15;

    private static final int MAX_VISIBLE_FIELDS_PER_TRANSITION = 100;

    private static final String BLUEPRINT_TRANSITION_VARIABLE = "Blueprint.Transition";

    private static final Pattern VALID_LINK_NAME =
            Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]*$");

    private BlueprintValidator() {}

    public static void validate(AppWorkFlowContext wfCtx,
                                AppSymbolTable appSymbolTable,
                                FileContentsTracker fileContentsTracker,
                                List<Diagnostic> diagnostics,
                                URI documentURI)
    {
        if (wfCtx == null || !isBlueprintWorkflow(wfCtx))
        {
            return;
        }

        String formName = resolveFormName(wfCtx);
        AttributeRuleContext formAttr = findProp(wfCtx, "form");

        if (formAttr == null || formName == null || formName.isEmpty())
        {
            Token tok = wfCtx.getStart();
            diagnostics.add(createDiagnostic(tok.getLine() - 1, tok.getCharPositionInLine(),
                    tok.getCharPositionInLine() + Math.max(1, tok.getText().length()),
                    "Blueprint workflow requires a 'form' attribute referencing the target form",
                    DiagnosticsCodeRegistry.BLUEPRINT_FORM_REQUIRED.code()));
        }

        validateBlockPresent(wfCtx, !wfCtx.blueprintStage.isEmpty(), "stages", diagnostics);
        validateBlockPresent(wfCtx, !wfCtx.blueprintStart.isEmpty(), "start", diagnostics);
        validateBlockPresent(wfCtx, !wfCtx.blueprintTransations.isEmpty(), "transitions", diagnostics);

        Set<String> definedStages = collectDefinedStages(wfCtx);

        validateStageLiterals(wfCtx, diagnostics);

        validateStartStage(wfCtx, definedStages, diagnostics);
        validateStageLimits(wfCtx, definedStages, diagnostics);
        validateTransitions(wfCtx, definedStages, formName, appSymbolTable,
                fileContentsTracker, diagnostics, documentURI);

        if (appSymbolTable != null && wfCtx.linkName != null && formName != null && !formName.isEmpty()) {

            appSymbolTable.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.BLUEPRINT, documentURI,
                    formName + "." + wfCtx.linkName.getText());
            com.zoho.deluge.langserver.v1.compiler.application.symboltable.BlueprintSymbol existing =
                    appSymbolTable.getBlueprint(formName, wfCtx.linkName.getText());
            if (existing != null) {

                boolean isDifferentSource = documentURI == null || existing.getSourceUri() == null
                        || !documentURI.equals(existing.getSourceUri());
                if (isDifferentSource) {
                    Token tok = wfCtx.linkName.getStart();
                    String blueprintLinkName = wfCtx.linkName.getText();
                    diagnostics.add(createDiagnostic(tok.getLine() - 1, tok.getCharPositionInLine(),
                            tok.getCharPositionInLine() + blueprintLinkName.length(),
                            "Blueprint '" + blueprintLinkName + "' with the same name already exists on form '" + formName + "'",
                            DiagnosticsCodeRegistry.BLUEPRINT_DUPLICATE.code()));
                }
            }
        }

        if (appSymbolTable != null && wfCtx.linkName != null && formName != null && !formName.isEmpty())
        {
            Set<String> definedTransitions = collectDefinedTransitions(wfCtx);
            appSymbolTable.putBlueprint(new com.zoho.deluge.langserver.v1.compiler.application.symboltable.BlueprintSymbol(
                    wfCtx.linkName.getText(), formName, definedStages, definedTransitions, documentURI));
        }
    }

    private static Set<String> collectDefinedTransitions(AppWorkFlowContext wfCtx)
    {
        Set<String> transitions = new HashSet<>();
        for (BlueprintWfTransitionsContext transitionsCtx : wfCtx.blueprintTransations)
        {
            for (BlueprintWfTransitionNormalContext trans : transitionsCtx.blueprintWfTransitionNormal())
            {
                if (trans.linkName != null) { transitions.add(trans.linkName.getText()); }
            }
            for (BlueprintWfTransitionParallelContext parallel : transitionsCtx.blueprintWfTransitionParallel())
            {
                for (BlueprintWfTransitionNormalContext sub : parallel.transNormal)
                {
                    if (sub.linkName != null) { transitions.add(sub.linkName.getText()); }
                }
            }
        }
        return transitions;
    }

    private static void validateBlockPresent(AppWorkFlowContext wfCtx, boolean present, String block,
                                             List<Diagnostic> diagnostics)
    {
        if (present)
        {
            return;
        }
        Token tok = wfCtx.linkName != null ? wfCtx.linkName.getStart() : wfCtx.getStart();
        diagnostics.add(createDiagnostic(tok.getLine() - 1, tok.getCharPositionInLine(),
                tok.getCharPositionInLine() + Math.max(1, tok.getText().length()),
                "The blueprint's '" + block + "' definition is missing",
                DiagnosticsCodeRegistry.BLUEPRINT_BLOCK_MISSING.code()));
    }

    private static void validateStagesPresence(AppWorkFlowContext wfCtx,
                                               Set<String> definedStages,
                                               List<Diagnostic> diagnostics)
    {
        if (!definedStages.isEmpty())
        {
            return;
        }
        Token tok = wfCtx.getStart();
        diagnostics.add(createDiagnostic(tok.getLine() - 1, tok.getCharPositionInLine(),
                tok.getCharPositionInLine() + Math.max(1, tok.getText().length()),
                "Blueprint workflow must define at least one stage in the 'stages { … }' block",
                DiagnosticsCodeRegistry.BLUEPRINT_STAGE_REQUIRED.code()));
    }

    private static boolean isBlueprintWorkflow(AppWorkFlowContext wfCtx)
    {
        for (AttributeRuleContext attr : wfCtx.props)
        {
            List<IdentifierContext> keys = attr.identifier();
            if (!keys.isEmpty() && "type".equalsIgnoreCase(keys.get(0).getText())
                    && attr.labCon != null)
            {
                return "blueprint".equalsIgnoreCase(attr.labCon.getText().trim());
            }
        }
        return false;
    }

    private static String resolveFormName(AppWorkFlowContext wfCtx)
    {
        for (AttributeRuleContext attr : wfCtx.props)
        {
            List<IdentifierContext> keys = attr.identifier();
            if (!keys.isEmpty() && "form".equalsIgnoreCase(keys.get(0).getText())
                    && attr.labCon != null)
            {
                String raw = attr.labCon.getText().trim();
                int bracket = raw.indexOf('[');
                return bracket >= 0 ? raw.substring(0, bracket).trim() : raw;
            }
        }
        return null;
    }

    private static Set<String> collectDefinedStages(AppWorkFlowContext wfCtx)
    {
        Set<String> stages = new HashSet<>();
        for (BlueprintWfStagesContext stagesCtx : wfCtx.blueprintStage)
        {
            for (BlueprintWfStageContext stage : stagesCtx.blueprintWfStage())
            {
                Token stageToken = stage.stageName;
                if (stageToken != null)
                {
                    stages.add(stripQuotes(stageToken.getText()));
                }
            }
        }
        return stages;
    }

    private static void validateStageLiterals(AppWorkFlowContext wfCtx,
                                              List<Diagnostic> diagnostics)
    {
        Set<String> seenStageNames = com.zoho.deluge.langserver.v1.compiler.application.symboltable.LinkNameMap.newSet();
        for (BlueprintWfStagesContext stagesCtx : wfCtx.blueprintStage)
        {
            for (BlueprintWfStageContext stage : stagesCtx.blueprintWfStage())
            {
                Token stageToken = stage.stageName;
                if (stageToken == null)
                {
                    continue;
                }
                String raw  = stageToken.getText();
                String name = stripQuotes(raw);
                int line  = stageToken.getLine() - 1;
                int col   = stageToken.getCharPositionInLine();
                int endCol = col + raw.length();

                if (name.trim().isEmpty())
                {
                    diagnostics.add(createDiagnostic(line, col, endCol,
                            "Empty stage is not supported", DiagnosticsCodeRegistry.BLUEPRINT_STAGE_EMPTY.code()));
                    continue;
                }
                if (!seenStageNames.add(name))
                {
                    diagnostics.add(createDiagnostic(line, col, endCol,
                            "Duplicate stage '" + name + "' in blueprint stages block",
                            DiagnosticsCodeRegistry.BLUEPRINT_STAGE_DUPLICATE.code()));
                }
            }
        }
    }

    private static void validateStartStage(AppWorkFlowContext wfCtx,
                                           Set<String> definedStages,
                                           List<Diagnostic> diagnostics)
    {
        for (BlueprintWfStartContext startCtx : wfCtx.blueprintStart)
        {
            Token startStageToken = startCtx.startStage;
            if (startStageToken == null)
            {
                continue;
            }
            String startStageName = stripQuotes(startStageToken.getText());
            if (!definedStages.contains(startStageName))
            {
                int line = startStageToken.getLine() - 1;
                int col  = startStageToken.getCharPositionInLine();
                diagnostics.add(createDiagnostic(line, col, col + startStageToken.getText().length(),
                        "Start stage '" + startStageName + "' is not defined in the stages block",
                        DiagnosticsCodeRegistry.BLUEPRINT_START_STAGE_UNDEFINED.code()));
            }
        }
    }

    private static void validateStageLimits(AppWorkFlowContext wfCtx,
                                            Set<String> definedStages,
                                            List<Diagnostic> diagnostics)
    {
        if (definedStages.size() > MAX_STAGES)
        {

            for (BlueprintWfStagesContext stagesCtx : wfCtx.blueprintStage)
            {
                if (stagesCtx.getStart() != null)
                {
                    int line = stagesCtx.getStart().getLine() - 1;
                    int col  = stagesCtx.getStart().getCharPositionInLine();
                    diagnostics.add(createDiagnostic(line, col, col + 6,
                            "Blueprint exceeds the maximum of " + MAX_STAGES + " stages",
                            DiagnosticsCodeRegistry.BLUEPRINT_TOO_MANY_STAGES.code()));
                    break;
                }
            }
        }

        int totalNormal   = 0;
        int totalCommon   = 0;
        int totalParallel = 0;

        for (BlueprintWfTransitionsContext transitions : wfCtx.blueprintTransations)
        {
            for (BlueprintWfTransitionNormalContext trans : transitions.blueprintWfTransitionNormal())
            {
                totalNormal++;
                String typeVal = trans.wfType != null ? trans.wfType.getText().toLowerCase() : "normal";
                if ("common".equals(typeVal))
                {
                    totalCommon++;
                }
            }
            for (BlueprintWfTransitionParallelContext parallel : transitions.blueprintWfTransitionParallel())
            {
                totalParallel++;
                if (parallel.transNormal.size() > MAX_TRANSITIONS_IN_PARALLEL)
                {
                    Token anchor = parallel.linkName != null ? parallel.linkName.getStart() : null;
                    if (anchor != null)
                    {
                        int line = anchor.getLine() - 1;
                        int col  = anchor.getCharPositionInLine();
                        diagnostics.add(createDiagnostic(line, col, col + parallel.linkName.getText().length(),
                                "Parallel transition exceeds the maximum of "
                                        + MAX_TRANSITIONS_IN_PARALLEL + " sub-transitions",
                                DiagnosticsCodeRegistry.BLUEPRINT_TOO_MANY_SUB_TRANSITIONS.code()));
                    }
                }
            }
        }

        int totalTransitions = totalNormal + totalParallel;
        if (totalTransitions > MAX_TRANSITIONS && !wfCtx.blueprintTransations.isEmpty())
        {
            Token anchor = wfCtx.blueprintTransations.get(0).getStart();
            if (anchor != null)
            {
                int line = anchor.getLine() - 1;
                int col  = anchor.getCharPositionInLine();
                diagnostics.add(createDiagnostic(line, col, col + 11,
                        "Blueprint exceeds the maximum of " + MAX_TRANSITIONS + " transitions",
                        DiagnosticsCodeRegistry.BLUEPRINT_TOO_MANY_TRANSITIONS.code()));
            }
        }
        if (totalCommon > MAX_COMMON_TRANSITIONS && !wfCtx.blueprintTransations.isEmpty())
        {
            Token anchor = wfCtx.blueprintTransations.get(0).getStart();
            if (anchor != null)
            {
                int line = anchor.getLine() - 1;
                int col  = anchor.getCharPositionInLine();
                diagnostics.add(createDiagnostic(line, col, col + 11,
                        "Blueprint exceeds the maximum of " + MAX_COMMON_TRANSITIONS + " common transitions",
                        DiagnosticsCodeRegistry.BLUEPRINT_TOO_MANY_COMMON_TRANSITIONS.code()));
            }
        }
        if (totalParallel > MAX_PARALLEL_TRANSITIONS && !wfCtx.blueprintTransations.isEmpty())
        {
            Token anchor = wfCtx.blueprintTransations.get(0).getStart();
            if (anchor != null)
            {
                int line = anchor.getLine() - 1;
                int col  = anchor.getCharPositionInLine();
                diagnostics.add(createDiagnostic(line, col, col + 11,
                        "Blueprint exceeds the maximum of " + MAX_PARALLEL_TRANSITIONS + " parallel transitions",
                        DiagnosticsCodeRegistry.BLUEPRINT_TOO_MANY_PARALLEL_TRANSITIONS.code()));
            }
        }
    }

    private static void validateTransitions(AppWorkFlowContext wfCtx,
                                            Set<String> definedStages,
                                            String formName,
                                            AppSymbolTable appSymbolTable,
                                            FileContentsTracker fileContentsTracker,
                                            List<Diagnostic> diagnostics,
                                            URI documentURI)
    {
        Set<String> seenLinkNames = new HashSet<>();

        for (BlueprintWfTransitionsContext transitions : wfCtx.blueprintTransations)
        {
            for (BlueprintWfTransitionNormalContext trans : transitions.blueprintWfTransitionNormal())
            {
                validateTransitionNormal(trans, definedStages, formName, appSymbolTable,
                        fileContentsTracker, seenLinkNames, diagnostics, documentURI);
            }
            for (BlueprintWfTransitionParallelContext parallel : transitions.blueprintWfTransitionParallel())
            {
                validateTransitionLinkName(parallel.linkName, parallel.dispName, seenLinkNames, diagnostics);
                for (BlueprintWfTransitionNormalContext sub : parallel.transNormal)
                {
                    validateTransitionNormal(sub, definedStages, formName, appSymbolTable,
                            fileContentsTracker, seenLinkNames, diagnostics, documentURI);
                }
            }
        }
    }

    private static void validateTransitionNormal(BlueprintWfTransitionNormalContext trans,
                                                 Set<String> definedStages,
                                                 String formName,
                                                 AppSymbolTable appSymbolTable,
                                                 FileContentsTracker fileContentsTracker,
                                                 Set<String> seenLinkNames,
                                                 List<Diagnostic> diagnostics,
                                                 URI documentURI)
    {
        validateTransitionLinkName(trans.linkName, trans.dispName, seenLinkNames, diagnostics);
        validateTransitionStageRefs(trans, definedStages, diagnostics);
        validateFromToInequality(trans, diagnostics);
        validateTransitionBefore(trans.blueprintBefore, formName, appSymbolTable,
                fileContentsTracker, diagnostics, documentURI);
        validateTransitionDuringFieldLimit(trans.blueprintDuring, diagnostics);

        FormSymbol formSymbol = (appSymbolTable != null && formName != null)
                ? appSymbolTable.getForm(formName) : null;
        if (trans.blueprintBefore != null)
        {
            validateConfirmationBlocks(trans.blueprintBefore, diagnostics);
            validateOwnerUserfields(trans.blueprintBefore, formSymbol, formName,
                    fileContentsTracker, documentURI, diagnostics);
        }
        if (trans.blueprintDuring != null)
        {
            validateDuringAttributes(trans.blueprintDuring, formSymbol, formName,
                    appSymbolTable, fileContentsTracker, documentURI, diagnostics);
        }
    }

    private static void validateTransitionDuringFieldLimit(BlueprintWfDuringContext during,
                                                           List<Diagnostic> diagnostics)
    {
        if (during == null || during.setFields == null)
        {
            return;
        }
        List<SetvalueattrContext> fields = during.setFields.setvalueattr();
        if (fields == null || fields.size() <= MAX_FIELDS_PER_TRANSITION_DURING)
        {
            return;
        }
        Token anchor = during.getStart();
        if (anchor == null)
        {
            return;
        }
        int line  = anchor.getLine() - 1;
        int col   = anchor.getCharPositionInLine();
        int endCol = col + anchor.getText().length();
        diagnostics.add(createDiagnostic(line, col, endCol,
                "You can map only a maximum of " + MAX_FIELDS_PER_TRANSITION_DURING
                        + " fields in a transition's during block",
                DiagnosticsCodeRegistry.BLUEPRINT_TOO_MANY_MAPPED_FIELDS.code()));
    }

    private static void validateTransitionLinkName(IdentifierContext linkNameCtx,
                                                   Token dispNameToken,
                                                   Set<String> seenLinkNames,
                                                   List<Diagnostic> diagnostics)
    {

        if (linkNameCtx != null)
        {
            String raw = linkNameCtx.getText().trim();
            int line  = linkNameCtx.getStart().getLine() - 1;
            int col   = linkNameCtx.getStart().getCharPositionInLine();
            int endCol = col + raw.length();

            if (raw.isEmpty())
            {
                diagnostics.add(createDiagnostic(line, col, endCol,
                        "Transition link name must not be empty", DiagnosticsCodeRegistry.TRANSITION_LINK_NAME_EMPTY.code()));
            }
            else
            {
                if (!VALID_LINK_NAME.matcher(raw).matches())
                {
                    diagnostics.add(createDiagnostic(line, col, endCol,
                            "Transition link name '" + raw
                                    + "' is invalid. It must start with a letter and contain only letters, digits, or underscores.",
                            DiagnosticsCodeRegistry.TRANSITION_LINK_NAME_INVALID.code()));
                }
                if (raw.length() > MAX_TRANSITION_LINK_NAME_LEN)
                {
                    diagnostics.add(createDiagnostic(line, col, endCol,
                            "Transition link name must not exceed " + MAX_TRANSITION_LINK_NAME_LEN + " characters",
                            DiagnosticsCodeRegistry.TRANSITION_LINK_NAME_TOO_LONG.code()));
                }
                if (!seenLinkNames.add(raw.toLowerCase()))
                {
                    diagnostics.add(createDiagnostic(line, col, endCol,
                            "Duplicate transition link name '" + raw + "'", DiagnosticsCodeRegistry.TRANSITION_LINK_NAME_DUPLICATE.code()));
                }
            }
        }

        if (dispNameToken != null)
        {
            String raw   = dispNameToken.getText();
            String value = stripQuotes(raw);
            int line  = dispNameToken.getLine() - 1;
            int col   = dispNameToken.getCharPositionInLine();
            int endCol = col + raw.length();

            if (value.trim().isEmpty())
            {
                diagnostics.add(createDiagnostic(line, col, endCol,
                        "Transition display name must not be empty", DiagnosticsCodeRegistry.TRANSITION_DISPLAY_NAME_EMPTY.code()));
            }
            else if (value.length() > MAX_DISPLAY_NAME_LEN)
            {
                diagnostics.add(createDiagnostic(line, col, endCol,
                        "Transition display name must not exceed " + MAX_DISPLAY_NAME_LEN + " characters",
                        DiagnosticsCodeRegistry.TRANSITION_DISPLAY_NAME_TOO_LONG.code()));
            }
        }
    }

    private static void validateTransitionStageRefs(BlueprintWfTransitionNormalContext trans,
                                                    Set<String> definedStages,
                                                    List<Diagnostic> diagnostics)
    {
        boolean hasCommonStages = false;
        for (AttributeRuleContext attr : trans.prop)
        {
            List<IdentifierContext> keys = attr.identifier();
            if (keys.size() < 2 || attr.labCon == null)
            {
                continue;
            }
            String key0 = keys.get(0).getText().toLowerCase();
            String key1 = keys.get(1).getText().toLowerCase();

            if ("from".equals(key0) && "stage".equals(key1))
            {
                checkSingleStageRef(attr.labCon, definedStages, diagnostics);
            }
            else if ("to".equals(key0) && "stage".equals(key1))
            {
                checkSingleStageRef(attr.labCon, definedStages, diagnostics);
            }
            else if ("common".equals(key0) && "stages".equals(key1))
            {
                List<Token> stageTokens = new ArrayList<>();
                collectQuotedTokens(attr.labCon, stageTokens);
                hasCommonStages = !stageTokens.isEmpty();
                checkMultiStageRefs(attr.labCon, definedStages, diagnostics);
            }
        }

        if (trans.wfType != null && "common".equalsIgnoreCase(trans.wfType.getText()) && !hasCommonStages)
        {
            Token tok = trans.wfType.getStart();
            int line = tok.getLine() - 1;
            int col  = tok.getCharPositionInLine();
            String name = trans.linkName != null ? trans.linkName.getText() : "";
            diagnostics.add(createDiagnostic(line, col, col + trans.wfType.getText().length(),
                    "Common transition '" + name + "' must have a 'common stages' value, "
                    + "for example common stages = {\"Closed\"}",
                    DiagnosticsCodeRegistry.BLUEPRINT_COMMON_STAGES_REQUIRED.code()));
        }
    }

    private static void checkSingleStageRef(LabelcontentContext labCon,
                                            Set<String> definedStages,
                                            List<Diagnostic> diagnostics)
    {
        if (labCon == null)
        {
            return;
        }

        Token qt = findFirstQuotedToken(labCon);
        if (qt == null)
        {
            return;
        }
        String stageName = stripQuotes(qt.getText());
        if (!definedStages.contains(stageName))
        {
            int line = qt.getLine() - 1;
            int col  = qt.getCharPositionInLine();
            diagnostics.add(createDiagnostic(line, col, col + qt.getText().length(),
                    "Stage '" + stageName + "' is not defined in the stages block",
                    DiagnosticsCodeRegistry.BLUEPRINT_STAGE_UNDEFINED.code()));
        }
    }

    private static void checkMultiStageRefs(LabelcontentContext labCon,
                                            Set<String> definedStages,
                                            List<Diagnostic> diagnostics)
    {
        if (labCon == null)
        {
            return;
        }

        List<Token> qtTokens = new ArrayList<>();
        collectQuotedTokens(labCon, qtTokens);
        for (Token qt : qtTokens)
        {
            String stageName = stripQuotes(qt.getText());
            if (!definedStages.contains(stageName))
            {
                int line = qt.getLine() - 1;
                int col  = qt.getCharPositionInLine();
                diagnostics.add(createDiagnostic(line, col, col + qt.getText().length(),
                        "Stage '" + stageName + "' is not defined in the stages block",
                        DiagnosticsCodeRegistry.BLUEPRINT_STAGE_UNDEFINED.code()));
            }
        }
    }

    private static void validateTransitionBefore(BlueprintWfTransitionBeforeContext before,
                                                 String formName,
                                                 AppSymbolTable appSymbolTable,
                                                 FileContentsTracker fileContentsTracker,
                                                 List<Diagnostic> diagnostics,
                                                 URI documentURI)
    {
        if (before == null)
        {
            return;
        }

        for (BlueprintWfTransitionCriteriaContext criCtx : before.transCri)
        {
            if (criCtx.cri != null && formName != null)
            {
                CriteriaValidator.validateBooleanExpressionFields(
                        criCtx.cri, formName, fileContentsTracker, diagnostics, documentURI);

                CriteriaValidator.detectThisappCalls(criCtx.cri, diagnostics);
                CriteriaValidator.detectZohoVariables(criCtx.cri, diagnostics);
            }
        }

        for (BlueprintWfTransitionOwnerContext ownerCtx : before.blueOwner)
        {
            validateOwnerPermissions(ownerCtx, appSymbolTable, diagnostics, documentURI);
        }
    }

    private static void validateOwnerPermissions(BlueprintWfTransitionOwnerContext ownerCtx,
                                                 AppSymbolTable appSymbolTable,
                                                 List<Diagnostic> diagnostics)
    {
        validateOwnerPermissions(ownerCtx, appSymbolTable, diagnostics, null);
    }

    static void validateOwnerPermissions(BlueprintWfTransitionOwnerContext ownerCtx,
                                                 AppSymbolTable appSymbolTable,
                                                 List<Diagnostic> diagnostics,
                                                 URI documentURI)
    {
        if (appSymbolTable == null)
        {
            return;
        }

        for (AttributeRuleContext attr : ownerCtx.prop)
        {
            List<IdentifierContext> keys = attr.identifier();
            if (keys.isEmpty() || attr.labCon == null)
            {
                continue;
            }
            if (!"permissions".equalsIgnoreCase(keys.get(0).getText()))
            {
                continue;
            }

            List<Token> qtTokens = new ArrayList<>();
            collectQuotedTokens(attr.labCon, qtTokens);

            for (Token qt : qtTokens)
            {
                String permName = stripQuotes(qt.getText());
                if (permName.isEmpty())
                {
                    continue;
                }

                if (documentURI != null)
                {
                    appSymbolTable.recordRoleReference(documentURI, permName);
                    appSymbolTable.recordProfileReference(documentURI, permName);
                }

                boolean knownRole    = appSymbolTable.hasRole(permName);
                boolean knownProfile = appSymbolTable.getProfile(permName) != null;
                if (!knownRole && !knownProfile)
                {
                    int line = qt.getLine() - 1;
                    int col  = qt.getCharPositionInLine();
                    diagnostics.add(createDiagnostic(line, col, col + qt.getText().length(),
                            "Permission '" + permName + "' is not a defined role or profile in this application",
                            DiagnosticsCodeRegistry.BLUEPRINT_PERMISSION_NOT_ROLE_OR_PROFILE.code()));
                }
            }
        }
    }

    private static Token findFirstQuotedToken(ParseTree node)
    {
        if (node == null)
        {
            return null;
        }
        if (node instanceof TerminalNode)
        {
            Token t = ((TerminalNode) node).getSymbol();
            if (t != null && t.getType() == com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DOUBLE_QOUTE_CONSTANT)
            {
                return t;
            }
            return null;
        }
        for (int i = 0; i < node.getChildCount(); i++)
        {
            Token found = findFirstQuotedToken(node.getChild(i));
            if (found != null)
            {
                return found;
            }
        }
        return null;
    }

    private static void collectQuotedTokens(ParseTree node, List<Token> result)
    {
        if (node == null)
        {
            return;
        }
        if (node instanceof TerminalNode)
        {
            Token t = ((TerminalNode) node).getSymbol();
            if (t != null && t.getType() == com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DOUBLE_QOUTE_CONSTANT)
            {
                result.add(t);
            }
            return;
        }
        for (int i = 0; i < node.getChildCount(); i++)
        {
            collectQuotedTokens(node.getChild(i), result);
        }
    }

    private static String stripQuotes(String text)
    {
        if (text != null && text.length() >= 2
                && text.charAt(0) == '"' && text.charAt(text.length() - 1) == '"')
        {
            return text.substring(1, text.length() - 1);
        }
        return text != null ? text : "";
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

    private static void validateFromToInequality(BlueprintWfTransitionNormalContext trans,
                                                 List<Diagnostic> diagnostics)
    {
        String fromStage = null;
        String toStage   = null;
        Token  toToken   = null;
        for (AttributeRuleContext attr : trans.prop)
        {
            List<IdentifierContext> keys = attr.identifier();
            if (keys.size() < 2 || attr.labCon == null) { continue; }
            String key0 = keys.get(0).getText().toLowerCase();
            String key1 = keys.get(1).getText().toLowerCase();
            Token qt = findFirstQuotedToken(attr.labCon);
            if (qt == null) { continue; }
            String value = stripQuotes(qt.getText());
            if ("from".equals(key0) && "stage".equals(key1))
            {
                fromStage = value;
            }
            else if ("to".equals(key0) && "stage".equals(key1))
            {
                toStage = value;
                toToken = qt;
            }
        }
        if (fromStage != null && toStage != null && fromStage.equals(toStage) && toToken != null)
        {
            diagnostics.add(createDiagnostic(toToken.getLine() - 1,
                    toToken.getCharPositionInLine(),
                    toToken.getCharPositionInLine() + toToken.getText().length(),
                    "Transition 'toStage' must differ from 'fromStage' (both '"
                            + fromStage + "')",
                    DiagnosticsCodeRegistry.TRANSITION_SAME_STAGE.code()));
        }
    }

    private static void validateConfirmationBlocks(BlueprintWfTransitionBeforeContext before,
                                                   List<Diagnostic> diagnostics)
    {
        for (BlueprintWfTransitionBeforeConfExecutionContext conf : before.confExecution)
        {
            boolean hasMessage       = false;
            boolean hasConfirmButton = false;
            boolean hasCancelButton  = false;

            for (AttributeRuleContext attr : conf.prop)
            {
                String k = attrKey(attr);
                if (k == null) { continue; }
                switch (k.toLowerCase())
                {
                    case "message":           hasMessage       = true; break;
                    case "confirmbuttontext": hasConfirmButton = true; break;
                    case "cancelbuttontext":  hasCancelButton  = true; break;
                    default: break;
                }
            }

            boolean bothButtons = hasConfirmButton && hasCancelButton;
            if (!hasMessage && !bothButtons)
            {
                Token tok = conf.getStart();
                diagnostics.add(createDiagnostic(tok.getLine() - 1,
                        tok.getCharPositionInLine(),
                        tok.getCharPositionInLine() + Math.max(1, tok.getText().length()),
                        "Blueprint confirmation block must have a 'message' or both "
                                + "'confirm button text' and 'cancel button text'",
                        DiagnosticsCodeRegistry.BLUEPRINT_CONFIRMATION_INCOMPLETE.code()));
            }
        }
    }

    private static void validateOwnerUserfields(BlueprintWfTransitionBeforeContext before,
                                                FormSymbol formSymbol,
                                                String formName,
                                                FileContentsTracker fileContentsTracker,
                                                URI documentURI,
                                                List<Diagnostic> diagnostics)
    {
        if (formSymbol == null) { return; }
        for (BlueprintWfTransitionOwnerContext ownerCtx : before.blueOwner)
        {
            for (AttributeRuleContext attr : ownerCtx.prop)
            {
                String key = attrKey(attr);
                if (key == null || attr.labCon == null) { continue; }
                if (!"userfields".equalsIgnoreCase(key)) { continue; }

                List<Token> qts = new ArrayList<>();
                collectQuotedTokens(attr.labCon, qts);
                for (Token qt : qts)
                {
                    String fld = stripQuotes(qt.getText());
                    if (fld.isEmpty()) { continue; }
                    if (fileContentsTracker != null)
                    {
                        fileContentsTracker.getSymbolTable()
                                .recordFieldReference(documentURI, formName, fld);
                    }
                    if (formSymbol.getField(fld) == null
                            && !ExpressionValidator.isCreatorSystemField(fld))
                    {
                        diagnostics.add(createDiagnostic(qt.getLine() - 1,
                                qt.getCharPositionInLine(),
                                qt.getCharPositionInLine() + qt.getText().length(),
                                "Owner userfields entry '" + fld
                                        + "' does not exist on form '" + formName + "'",
                                DiagnosticsCodeRegistry.BLUEPRINT_OWNER_FIELD_NOT_IN_FORM.code()));
                    }
                }
            }
        }
    }

    private static void validateDuringAttributes(BlueprintWfDuringContext during,
                                                 FormSymbol blueprintForm,
                                                 String blueprintFormName,
                                                 AppSymbolTable appSymbolTable,
                                                 FileContentsTracker fileContentsTracker,
                                                 URI documentURI,
                                                 List<Diagnostic> diagnostics)
    {
        String action = null;
        String targetFormName = null;
        Token  targetFormToken = null;
        AttributeRuleContext visibleFieldsAttr = null;

        for (AttributeRuleContext attr : during.attributeRule())
        {
            String key = attrKey(attr);
            if (key == null || attr.labCon == null) { continue; }
            String k = key.toLowerCase();
            if ("action".equals(k))
            {
                action = stripQuotes(attr.labCon.getText().trim()).toLowerCase();
            }
            else if ("form".equals(k))
            {
                targetFormName = stripQuotes(attr.labCon.getText().trim());
                targetFormToken = attr.labCon.getStart();
            }
            else if ("visiblefields".equals(k))
            {
                visibleFieldsAttr = attr;
            }
        }

        List<Token> visibleFieldTokens = collectVisibleFieldTokens(during, visibleFieldsAttr, diagnostics);

        if (visibleFieldTokens.size() > MAX_VISIBLE_FIELDS_PER_TRANSITION && visibleFieldsAttr != null)
        {
            Token tk = visibleFieldsAttr.getStart();
            diagnostics.add(createDiagnostic(tk.getLine() - 1, tk.getCharPositionInLine(),
                    tk.getCharPositionInLine() + tk.getText().length(),
                    "You can add only a maximum of " + MAX_VISIBLE_FIELDS_PER_TRANSITION
                            + " visible fields in a transition (found " + visibleFieldTokens.size() + ")",
                    DiagnosticsCodeRegistry.BLUEPRINT_TOO_MANY_VISIBLE_FIELDS.code()));
        }

        FormSymbol targetForm = null;
        if ("open_form".equals(action) && targetFormName != null && !targetFormName.isEmpty())
        {
            if (appSymbolTable != null)
            {
                if (documentURI != null)
                {
                    appSymbolTable.recordFormReference(documentURI, targetFormName);
                }
                targetForm = appSymbolTable.getForm(targetFormName);
            }
            if (targetForm == null && targetFormToken != null)
            {
                diagnostics.add(createDiagnostic(targetFormToken.getLine() - 1,
                        targetFormToken.getCharPositionInLine(),
                        targetFormToken.getCharPositionInLine() + targetFormName.length(),
                        "Blueprint during target form '" + targetFormName
                                + "' does not exist",
                        DiagnosticsCodeRegistry.BLUEPRINT_DURING_FORM_NOT_FOUND.code()));
            }
        }

        if (during.setFields != null)
        {
            validateSetMappings(during.setFields,
                    targetForm != null ? targetForm : blueprintForm,
                    targetForm != null ? targetFormName : blueprintFormName,
                    blueprintForm, blueprintFormName,
                    fileContentsTracker, documentURI, diagnostics);
        }

        if (blueprintForm != null)
        {
            for (Token vf : visibleFieldTokens)
            {
                String raw = vf.getText();
                String clean = stripQuotes(raw);
                if (clean.isEmpty()) { continue; }
                if (fileContentsTracker != null)
                {
                    fileContentsTracker.getSymbolTable()
                            .recordFieldReference(documentURI, blueprintFormName, clean);
                }
                if (blueprintForm.getField(clean) == null
                        && !ExpressionValidator.isCreatorSystemField(clean))
                {
                    diagnostics.add(createDiagnostic(vf.getLine() - 1, vf.getCharPositionInLine(),
                            vf.getCharPositionInLine() + raw.length(),
                            "visiblefields entry '" + clean
                                    + "' does not exist on form '" + blueprintFormName + "'",
                            DiagnosticsCodeRegistry.BLUEPRINT_VISIBLE_FIELD_NOT_IN_FORM.code()));
                }
            }
        }
    }

    private static List<Token> collectVisibleFieldTokens(BlueprintWfDuringContext during,
                                                         AttributeRuleContext singleAttr,List<Diagnostic> diagnostics)
    {
        List<Token> out = new ArrayList<>();
        if (during.attributeContentListRule() != null)
        {
            for (var listRule : during.attributeContentListRule())
            {
                if (listRule.identifier() == null || listRule.identifier().isEmpty())
                {
                    continue;
                }
                String key = listRule.identifier().get(0).getText();
                if (!"visiblefields".equalsIgnoreCase(key)) { continue; }
                for (var lc : listRule.val)
                {
                    Token start = lc.getStart();
                    if (start.getType() != com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OPEN_SQUARE_BRACE_SYMBOL
                            && start.getType() != com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OPEN_CURLY_BRACE_SYMBOL)
                    {
                        diagnostics.add(createDiagnostic(start.getLine() - 1, start.getCharPositionInLine(),
                                start.getCharPositionInLine() + lc.getText().length(),

                                "visiblefields must be in format ["+ lc.getText()+",..]'",
                                DiagnosticsCodeRegistry.BLUEPRINT_VISIBLE_FIELDS_FORMAT.code()));
                        break;
                    }

                    collectBracketedFieldTokens(lc, out);
                }
            }
        }
        if (singleAttr != null && singleAttr.labCon != null)
        {
            Token start = singleAttr.labCon.getStart();
            if (start != null)
            {
                if (start.getType() == com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OPEN_SQUARE_BRACE_SYMBOL
                        || start.getType() == com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OPEN_CURLY_BRACE_SYMBOL)
                {

                    collectBracketedFieldTokens(singleAttr.labCon, out);
                }
                else
                {
                    diagnostics.add(createDiagnostic(start.getLine() - 1, start.getCharPositionInLine(),
                            start.getCharPositionInLine() + singleAttr.labCon.getText().length(),

                            "visiblefields must be in format ["+ singleAttr.labCon.getText()+"]'",
                            DiagnosticsCodeRegistry.BLUEPRINT_VISIBLE_FIELDS_FORMAT.code()));
                    out.add(start);
                }
            }
        }
        return out;
    }

    private static void collectBracketedFieldTokens(org.antlr.v4.runtime.ParserRuleContext ctx,
                                                     List<Token> out)
    {
        for (int i = 0; i < ctx.getChildCount(); i++)
        {
            org.antlr.v4.runtime.tree.ParseTree child = ctx.getChild(i);
            if (child instanceof org.antlr.v4.runtime.tree.TerminalNode)
            {
                Token tok = ((org.antlr.v4.runtime.tree.TerminalNode) child).getSymbol();
                int type = tok.getType();
                if (type != com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OPEN_SQUARE_BRACE_SYMBOL
                        && type != com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CLOSE_SQUARE_BRACE_SYMBOL
                        && type != com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OPEN_CURLY_BRACE_SYMBOL
                        && type != com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CLOSE_CURLY_BRACE_SYMBOL
                        && type != com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.COMMA_SYMBOL)
                {
                    out.add(tok);
                }
            }
            else if (child instanceof org.antlr.v4.runtime.ParserRuleContext)
            {
                collectBracketedFieldTokens((org.antlr.v4.runtime.ParserRuleContext) child, out);
            }
        }
    }

    private static void validateSetMappings(SetvaluesContext setCtx,
                                            FormSymbol targetForm,
                                            String targetFormName,
                                            FormSymbol blueprintForm,
                                            String blueprintFormName,
                                            FileContentsTracker fileContentsTracker,
                                            URI documentURI,
                                            List<Diagnostic> diagnostics)
    {

        Set<String> mappedFields = new HashSet<>();
        for (SetvalueattrContext sva : setCtx.setvalueattr())
        {

            List<IdentifierContext> allIdents = sva.identifier();
            int rhsCount = sva.value != null ? sva.value.size() : 0;
            List<IdentifierContext> idents = allIdents.subList(0, Math.max(0, allIdents.size() - rhsCount));
            if (idents.isEmpty()) { continue; }
            IdentifierContext lhsField = idents.get(idents.size() - 1);
            String lhsName = lhsField.getText();

            StringBuilder lhsPath = new StringBuilder();
            for (IdentifierContext id : idents)
            {
                if (lhsPath.length() > 0) { lhsPath.append('.'); }
                lhsPath.append(id.getText());
            }
            if (!mappedFields.add(lhsPath.toString()))
            {
                Token tk = idents.get(0).getStart();
                diagnostics.add(createDiagnostic(tk.getLine() - 1, tk.getCharPositionInLine(),
                        tk.getCharPositionInLine() + lhsPath.length(),
                        "Duplicate field mapping for '" + lhsPath + "' in transition during",
                        DiagnosticsCodeRegistry.BLUEPRINT_MAPPING_DUPLICATE.code()));
            }
            if (sva.value != null && !sva.value.isEmpty())
            {
                StringBuilder rhsPath = new StringBuilder();
                for (IdentifierContext id : sva.value)
                {
                    if (rhsPath.length() > 0) { rhsPath.append('.'); }
                    rhsPath.append(id.getText());
                }
                if (!"input".equals(sva.value.get(0).getText())
                        && !BLUEPRINT_TRANSITION_VARIABLE.equals(rhsPath.toString()))
                {
                    Token tk = sva.value.get(0).getStart();
                    diagnostics.add(createDiagnostic(tk.getLine() - 1, tk.getCharPositionInLine(),
                            tk.getCharPositionInLine() + rhsPath.length(),
                            "Invalid field mapping value '" + rhsPath + "' in transition during: use input.<field> or "
                                    + BLUEPRINT_TRANSITION_VARIABLE,
                            DiagnosticsCodeRegistry.BLUEPRINT_MAPPING_SOURCE_INVALID.code()));
                }
            }

            if (targetForm != null && !lhsName.isEmpty())
            {
                if (fileContentsTracker != null)
                {
                    fileContentsTracker.getSymbolTable()
                            .recordFieldReference(documentURI, targetFormName, lhsName);
                }
                FieldSymbol fs = targetForm.getField(lhsName);
                if (fs == null && !ExpressionValidator.isCreatorSystemField(lhsName))
                {
                    Token tk = ((TerminalNode) lhsField.getChild(0)).getSymbol();
                    diagnostics.add(createDiagnostic(tk.getLine() - 1, tk.getCharPositionInLine(),
                            tk.getCharPositionInLine() + lhsName.length(),
                            "Field-mapping target '" + lhsName
                                    + "' does not exist on form '" + targetFormName + "'",
                            DiagnosticsCodeRegistry.BLUEPRINT_MAPPING_TARGET_NOT_IN_FORM.code()));
                }
                else if (fs != null && !isMappable(fs))
                {
                    Token tk = ((TerminalNode) lhsField.getChild(0)).getSymbol();
                    diagnostics.add(createDiagnostic(tk.getLine() - 1, tk.getCharPositionInLine(),
                            tk.getCharPositionInLine() + lhsName.length(),
                            "Field '" + lhsName
                                    + "' is not supported for blueprint field mapping ("
                                    + fs.getFieldType() + ")",
                            DiagnosticsCodeRegistry.BLUEPRINT_MAPPING_FIELD_UNSUPPORTED.code()));
                }
            }

            List<IdentifierContext> rhs = sva.value;
            if (rhs == null || rhs.isEmpty()) { continue; }
            String head = rhs.get(0).getText();
            if ("input".equalsIgnoreCase(head) && rhs.size() >= 2
                    && blueprintForm != null)
            {
                IdentifierContext rhsField = rhs.get(1);
                String rhsName = rhsField.getText();
                if (fileContentsTracker != null)
                {
                    fileContentsTracker.getSymbolTable()
                            .recordFieldReference(documentURI, blueprintFormName, rhsName);
                }
                if (blueprintForm.getField(rhsName) == null
                        && !ExpressionValidator.isCreatorSystemField(rhsName))
                {
                    Token tk = ((TerminalNode) rhsField.getChild(0)).getSymbol();
                    diagnostics.add(createDiagnostic(tk.getLine() - 1, tk.getCharPositionInLine(),
                            tk.getCharPositionInLine() + rhsName.length(),
                            "Field-mapping source 'input." + rhsName
                                    + "' does not exist on blueprint form '"
                                    + blueprintFormName + "'",
                            DiagnosticsCodeRegistry.BLUEPRINT_MAPPING_SOURCE_NOT_IN_FORM.code()));
                }
            }
        }
    }

    private static boolean isMappable(FieldSymbol fs)
    {
        String ft = fs.getFieldType();
        if (ft != null && NON_MAPPABLE_FIELD_TYPES.contains(ft.toLowerCase()))
        {
            return false;
        }
        return !fs.isZiaField() && !fs.isBlueprintField();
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

    private static String attrKey(AttributeRuleContext attr)
    {
        if (attr == null || attr.identifier() == null || attr.identifier().isEmpty())
        {
            return null;
        }
        if (attr.identifier().size() == 1)
        {
            return attr.identifier().get(0).getText();
        }
        StringBuilder sb = new StringBuilder();
        for (IdentifierContext id : attr.identifier())
        {
            sb.append(id.getText());
        }
        return sb.toString();
    }
}
