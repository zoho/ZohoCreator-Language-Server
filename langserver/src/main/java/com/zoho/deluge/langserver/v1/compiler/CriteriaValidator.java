package com.zoho.deluge.langserver.v1.compiler;

import com.zoho.deluge.langserver.v1.util.ScriptParsing;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import org.antlr.v4.runtime.tree.ParseTree;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BooleanExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ConditionalStateContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CriteriaContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CallOrAccessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.MemberIdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.MyFetchEndlessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.NotStateContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OrStateContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.RelationalStateContext;

public final class CriteriaValidator {

    private static final Logger LOGGER = Logger.getLogger(CriteriaValidator.class.getName());

    private static final java.util.regex.Pattern DOLLAR_BRACE_PATTERN =
            java.util.regex.Pattern.compile("\\$\\{([^}]+)\\}");

    private CriteriaValidator() {}

    public static void validateCriteriaFields(CriteriaContext criteria,
                                              String formName,
                                              FileContentsTracker fileContentsTracker,
                                              List<Diagnostic> diagnostics,
                                              URI documentURI) {
        validateCriteriaFields(criteria, formName, null, fileContentsTracker, diagnostics, documentURI);
    }

    public static void validateCriteriaFields(CriteriaContext criteria,
                                              String formName,
                                              String inputFormName,
                                              FileContentsTracker fileContentsTracker,
                                              List<Diagnostic> diagnostics,
                                              URI documentURI) {
        if (criteria == null || formName == null) {
            LOGGER.log(Level.INFO, "PageCriteriaValidation: criteria={0} formName={1} — skipping", new Object[]{criteria, formName});
            return;
        }
        validateBoolExpr(criteria.booleanExpression(), formName, inputFormName, fileContentsTracker, diagnostics, documentURI);
    }

    public static void validateExpressionFields(ExpressionContext expr,
                                                String formName,
                                                FileContentsTracker fileContentsTracker,
                                                List<Diagnostic> diagnostics,
                                                URI documentURI) {
        if (expr == null || formName == null) {
            return;
        }
        if (fileContentsTracker != null) {

            fileContentsTracker.getSymbolTable().recordFormReference(documentURI, formName);
        }
        Set<String> formFields = fileContentsTracker != null
                ? fileContentsTracker.getSymbolTable().getFormFieldsInApp(formName, documentURI)
                : null;
        if (formFields == null) {
            return;
        }
        walkForBareFieldRefs(expr, formName, formFields, fileContentsTracker, documentURI, diagnostics);
    }

    public static void validateBooleanExpressionFields(BooleanExpressionContext boolExpr,
                                                       String formName,
                                                       FileContentsTracker fileContentsTracker,
                                                       List<Diagnostic> diagnostics,
                                                       URI documentURI) {
        if (boolExpr == null || formName == null) {
            return;
        }
        validateBoolExpr(boolExpr, formName, null, fileContentsTracker, diagnostics, documentURI);
    }

    private static void validateBoolExpr(BooleanExpressionContext boolExpr,
                                         String formName,
                                         String inputFormName,
                                         FileContentsTracker fileContentsTracker,
                                         List<Diagnostic> diagnostics,
                                         URI documentURI) {
        if (boolExpr == null) {
            return;
        }
        detectLhsExpressions(boolExpr, diagnostics);
        if (fileContentsTracker != null && formName != null) {

            fileContentsTracker.getSymbolTable().recordFormReference(documentURI, formName);
        }
        Set<String> formFields = fileContentsTracker != null
                ? fileContentsTracker.getSymbolTable().getFormFieldsInApp(formName, documentURI)
                : null;
        if (formFields == null) {
            LOGGER.log(Level.INFO, "PageCriteriaValidation: no formFields found for form ''{0}'' uri={1}", new Object[]{formName, documentURI});
            return;
        }
        LOGGER.log(Level.INFO, "PageCriteriaValidation: validating criteria for form ''{0}'', fields={1}, text={2}", new Object[]{formName, formFields, boolExpr.getText()});
        if (boolExpr.conditionalState() != null) {
            walkConditionalState(boolExpr.conditionalState(), formName, formFields, inputFormName, null, fileContentsTracker, documentURI, diagnostics);
        } else {
            LOGGER.log(Level.INFO, "PageCriteriaValidation: boolExpr={0} conditionalState=null", boolExpr);
        }
    }

    public static void validatePageCriteriaString(
            String criteriaText, String formName, FormSymbol form, AppSymbolTable appST,
            java.util.Map<String, com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType> pageParams,
            List<Diagnostic> diagnostics, int line, int col, java.net.URI documentURI) {
        if (criteriaText == null || criteriaText.isEmpty()) {
            return;
        }
        if (appST != null && documentURI != null && formName != null && !formName.isEmpty()) {
            appST.recordFormReference(documentURI, formName);
        }

        java.util.regex.Matcher m = DOLLAR_BRACE_PATTERN.matcher(criteriaText);
        boolean hasPlaceholder = false;
        while (m.find()) {
            hasPlaceholder = true;
            String inner   = m.group(1).trim();
            String param   = inner.startsWith("input.") ? inner : "input." + inner;
            diagnostics.add(createDiagnostic(line, col, col + 1,
                    "Invalid page parameter reference '" + m.group(0) + "' in criteria. "
                    + "Use '" + param + "' to reference page parameters "
                    + "(e.g. criteria='Field == " + param + "')",
                    DiagnosticsCodeRegistry.CRITERIA_PAGE_PARAMETER_INVALID.code()));
        }

        if (form == null || hasPlaceholder) {
            return;
        }

        try {
            ScriptParsing.Parsed<com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.BooleanExpressionContext> parsedCriteria =
                    ScriptParsing.parse(criteriaText,
                            com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser::booleanExpression);
            com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser scriptParser = parsedCriteria.parser();
            com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.BooleanExpressionContext boolExpr =
                    parsedCriteria.tree();
            List<Diagnostic> critDiagnostics = new java.util.ArrayList<>();
            DelugeScriptAnalyser scriptAnalyser = new DelugeScriptAnalyser(critDiagnostics);
            scriptAnalyser.initFormSymbol(form);
            scriptAnalyser.setAppSymbolTable(appST);
            scriptAnalyser.setDocumentURI(documentURI);
            scriptAnalyser.setPageParameters(pageParams);
            scriptAnalyser.validatePageCriteriaBooleanExpression(boolExpr);
            for (Diagnostic d : critDiagnostics) {
                Position s = d.getRange().getStart();
                Position e = d.getRange().getEnd();
                d.getRange().setStart(new Position(line + s.getLine(), col + s.getCharacter()));
                d.getRange().setEnd(new Position(line + e.getLine(), col + e.getCharacter()));
                diagnostics.add(d);
            }
        } catch (Exception ex) {
            LOGGER.log(Level.INFO, "PageCriteriaValidation: page criteria parse failed for ''{0}'': {1}",
                    new Object[]{criteriaText, ex.getMessage()});
        }
    }

    public static void detectThisappCalls(ParseTree tree, List<Diagnostic> diagnostics) {
        if (tree == null) {
            return;
        }

        if (tree instanceof ExpressionContext) {
            ExpressionContext expr = (ExpressionContext) tree;
            if (expr.DOT_SYMBOL() != null && expr.functionCall() != null
                    && !expr.expression().isEmpty()) {
                ExpressionContext receiver = expr.expression(0);

                CallOrAccessContext coa = receiver.callOrAccess();
                if (coa != null && coa.myFetchEndless() != null
                        && coa.myFetchEndless().identifier() != null) {
                    String base = coa.myFetchEndless().identifier().getText();
                    if ("thisapp".equalsIgnoreCase(base)) {
                        Token tok = coa.myFetchEndless().identifier().getStart();
                        diagnostics.add(createDiagnostic(
                                tok.getLine() - 1,
                                tok.getCharPositionInLine(),
                                tok.getCharPositionInLine() + "thisapp".length(),
                                "'thisapp' function calls are not supported in blueprint transition criteria",
                                DiagnosticsCodeRegistry.CRITERIA_UNSUPPORTED_REFERENCE.code()));
                        return;
                    }
                }
            }
        }
        for (int i = 0; i < tree.getChildCount(); i++) {
            detectThisappCalls(tree.getChild(i), diagnostics);
        }
    }

    public static void detectZohoVariables(ParseTree tree, List<Diagnostic> diagnostics) {
        if (tree == null) {
            return;
        }
        if (tree instanceof MyFetchEndlessContext) {
            MyFetchEndlessContext mfe = (MyFetchEndlessContext) tree;
            if (mfe.identifier() != null && "zoho".equalsIgnoreCase(mfe.identifier().getText())) {
                Token tok = mfe.getStart();
                diagnostics.add(createDiagnostic(
                        tok.getLine() - 1,
                        tok.getCharPositionInLine(),
                        tok.getCharPositionInLine() + mfe.getText().length(),
                        "'" + mfe.getText() + "' is not supported in blueprint transition criteria; "
                                + "only form fields can be used",
                        DiagnosticsCodeRegistry.CRITERIA_UNSUPPORTED_REFERENCE.code()));
                return;
            }
        }
        for (int i = 0; i < tree.getChildCount(); i++) {
            detectZohoVariables(tree.getChild(i), diagnostics);
        }
    }

    static void detectLhsExpressions(ParseTree tree, List<Diagnostic> diagnostics) {
        if (tree == null) {
            return;
        }

        if (tree instanceof RelationalStateContext) {
            RelationalStateContext ctx = (RelationalStateContext) tree;
            if (ctx.relationalOpr() != null && !ctx.expression().isEmpty()) {
                ExpressionContext lhs = ctx.expression(0);
                if (isNonFieldExpression(lhs)) {
                    emitLhsError(lhs, diagnostics);
                }
            }

        }

        if (tree instanceof ExpressionContext) {
            ExpressionContext expr = (ExpressionContext) tree;
            if (isComparisonExpression(expr) && expr.expression().size() >= 2) {
                ExpressionContext lhs = expr.expression(0);
                if (isNonFieldExpression(lhs)) {
                    emitLhsError(lhs, diagnostics);

                    for (int i = 0; i < tree.getChildCount(); i++) {
                        if (tree.getChild(i) != lhs) {
                            detectLhsExpressions(tree.getChild(i), diagnostics);
                        }
                    }
                    return;
                }
            }
        }

        for (int i = 0; i < tree.getChildCount(); i++) {
            detectLhsExpressions(tree.getChild(i), diagnostics);
        }
    }

    private static boolean isComparisonExpression(ExpressionContext expr) {
        return expr.NOT_EQUALS_SYMBOL() != null
                || expr.EQUALS_SYMBOL() != null
                || expr.DOUBLE_EQUALS_SYMBOL() != null
                || expr.GREATER_THAN_SYMBOL() != null
                || expr.LESSER_THAN_SYMBOL() != null
                || expr.GREATER_THAN_EQUALS_SYMBOL() != null
                || expr.LESSER_THAN_EQUALS_SYMBOL() != null
                || expr.IS() != null
                || expr.IS_NOT() != null;
    }

    private static void emitLhsError(ExpressionContext lhs, List<Diagnostic> diagnostics) {
        Token tok = lhs.getStart();
        if (tok != null) {
            diagnostics.add(createDiagnostic(
                    tok.getLine() - 1,
                    tok.getCharPositionInLine(),
                    tok.getCharPositionInLine() + lhs.getText().length(),
                    "Expression is not allowed in left side of a Criteria",
                    DiagnosticsCodeRegistry.CRITERIA_EXPRESSION_ON_LEFT.code()));
        }
    }

    private static boolean isNonFieldExpression(ExpressionContext expr) {
        if (expr == null) {
            return false;
        }

        if (expr.DOT_SYMBOL() != null && expr.functionCall() != null) {
            return true;
        }
        CallOrAccessContext coa = expr.callOrAccess();
        if (coa == null) {

            return false;
        }

        return coa.myFetchEndless() == null;
    }

    private static void walkForBareFieldRefs(ParseTree node, String formName,
                                             Set<String> formFields,
                                             FileContentsTracker fileContentsTracker,
                                             URI documentURI,
                                             List<Diagnostic> diagnostics) {
        if (node == null) {
            return;
        }
        if (node instanceof MyFetchEndlessContext) {
            MyFetchEndlessContext mfe = (MyFetchEndlessContext) node;
            if (mfe.DOT_SYMBOL().isEmpty() && mfe.identifier() != null) {
                IdentifierContext fieldId = mfe.identifier();
                String fieldName = fieldId.getText();

                if (com.zoho.deluge.langserver.v1.compiler.DelugeFunction
                        .getDelugeConstants().containsKey(fieldName.toLowerCase())) {
                    return;
                }
                if (fileContentsTracker != null) {
                    fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName, fieldName);
                }
                if (!com.zoho.deluge.langserver.v1.validator.ExpressionValidator
                        .isCreatorSystemField(fieldName)
                        && !formFields.contains(fieldName)) {
                    int sl = fieldId.getStart().getLine() - 1;
                    int si = fieldId.getStart().getCharPositionInLine();
                    int ei = si + fieldName.length();
                    diagnostics.add(createDiagnostic(sl, si, ei,
                            "Field '" + fieldName + "' does not exist in form '"
                                    + formName + "'",
                            DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code()));
                }
            }
            return;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            walkForBareFieldRefs(node.getChild(i), formName, formFields, fileContentsTracker, documentURI, diagnostics);
        }
    }

    private static void walkConditionalState(ConditionalStateContext ctx,
                                             String formName, Set<String> formFields,
                                             String inputFormName,
                                             AppSymbolTable overrideAppST,
                                             FileContentsTracker fileContentsTracker,
                                             URI documentURI,
                                             List<Diagnostic> diagnostics) {
        if (ctx == null) {
            return;
        }
        for (OrStateContext or : ctx.orState()) {
            for (NotStateContext not : or.notState()) {
                if (not.relationalState() != null) {
                    walkRelationalState(not.relationalState(), formName, formFields, inputFormName, overrideAppST, fileContentsTracker, documentURI, diagnostics);
                }
            }
        }
    }

    private static void walkRelationalState(RelationalStateContext ctx,
                                            String formName, Set<String> formFields,
                                            String inputFormName,
                                            AppSymbolTable overrideAppST,
                                            FileContentsTracker fileContentsTracker,
                                            URI documentURI,
                                            List<Diagnostic> diagnostics) {
        if (ctx == null) {
            return;
        }
        LOGGER.log(Level.INFO, "walkRelationalState: text={0} conditionalState={1} relationalOpr={2} expressionCount={3}",
                new Object[]{ctx.getText(), ctx.conditionalState(), ctx.relationalOpr(), ctx.expression().size()});

        if (ctx.conditionalState() != null) {
            walkConditionalState(ctx.conditionalState(), formName, formFields, inputFormName, overrideAppST, fileContentsTracker, documentURI, diagnostics);
            return;
        }
        if (!ctx.expression().isEmpty()) {
            ExpressionContext lhs = null;
            ExpressionContext rhs = null;
            if (ctx.relationalOpr() != null) {

                String oprText = ctx.relationalOpr().getText().toLowerCase().replace(" ", "");
                if ("in".equals(oprText) || "notin".equals(oprText)) {
                    Token oprTok = ctx.relationalOpr().getStart();
                    if (oprTok != null) {
                        diagnostics.add(createDiagnostic(
                                oprTok.getLine() - 1,
                                oprTok.getCharPositionInLine(),
                                oprTok.getCharPositionInLine() + ctx.relationalOpr().getText().length(),
                                "'in' operator is not supported in criteria expressions",
                                DiagnosticsCodeRegistry.CRITERIA_IN_OPERATOR_UNSUPPORTED.code()));
                    }
                    return;
                }

                lhs = ctx.expression(0);
                if (ctx.expression().size() >= 2) {
                    rhs = ctx.expression(1);
                }
            } else {

                ExpressionContext fullExpr = ctx.expression(0);

                if (fullExpr.expression().isEmpty() && fullExpr.bracketExpression() != null) {
                    fullExpr = fullExpr.bracketExpression().expression();
                }
                LOGGER.log(Level.INFO, "walkRelationalState: relationalOpr=null, descending into expression text={0} subExprCount={1}",
                        new Object[]{fullExpr.getText(), fullExpr.expression().size()});
                if (fullExpr.expression().size() >= 2) {
                    lhs = fullExpr.expression(0);
                    rhs = fullExpr.expression(1);
                } else {
                    return;
                }
            }
            LOGGER.log(Level.INFO, "walkRelationalState: LHS text={0} myFetchEndless={1} functionCall={2} DOT={3} subExprCount={4}",
                    new Object[]{lhs.getText(), lhs.callOrAccess() != null ? lhs.callOrAccess().myFetchEndless() : null, lhs.functionCall(), lhs.DOT_SYMBOL(), lhs.expression().size()});
            checkFieldReference(lhs, formName, formFields, inputFormName, overrideAppST, fileContentsTracker, documentURI, diagnostics);
            if (rhs != null) {
                checkFieldReference(rhs, formName, formFields, inputFormName, overrideAppST, fileContentsTracker, documentURI, diagnostics);
            }
        }
    }

    private static void checkFieldReference(ExpressionContext expr,
                                            String formName, Set<String> formFields,
                                            String inputFormName,
                                            AppSymbolTable overrideAppST,
                                            FileContentsTracker fileContentsTracker,
                                            URI documentURI,
                                            List<Diagnostic> diagnostics) {
        if (expr == null) {
            return;
        }

        CallOrAccessContext coa = expr.callOrAccess();
        if (coa == null || coa.myFetchEndless() == null
                || !expr.expression().isEmpty()
                || expr.functionCall() != null
                || expr.DOT_SYMBOL() != null) {
            LOGGER.log(Level.INFO, "checkFieldReference: ''{0}'' is not a field reference — skipping", expr.getText());

            return;
        }
        MyFetchEndlessContext mfe = coa.myFetchEndless();
        if (mfe.identifier() == null) {
            return;
        }
        checkFieldChain(mfe, formName, formFields, inputFormName, overrideAppST, fileContentsTracker, documentURI, diagnostics);
    }

    private static void checkFieldChain(MyFetchEndlessContext mfe,
                                        String formName, Set<String> formFields,
                                        String inputFormName,
                                        AppSymbolTable overrideAppST,
                                        FileContentsTracker fileContentsTracker,
                                        URI documentURI,
                                        List<Diagnostic> diagnostics) {
        IdentifierContext headId = mfe.identifier();
        String headName = headId.getText();
        List<MemberIdentifierContext> segments = mfe.memberIdentifier();

        if (inputFormName != null && "input".equalsIgnoreCase(headName) && segments.size() == 1) {
            if (inputFormName.isEmpty() || fileContentsTracker == null) {
                return;
            }
            String inputField = segments.get(0).getText();
            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, inputFormName, inputField);
            Set<String> inputFields = fileContentsTracker.getSymbolTable().getFormFieldsInApp(inputFormName, documentURI);
            if (inputFields != null && !inputFields.contains(inputField)
                    && !com.zoho.deluge.langserver.v1.validator.ExpressionValidator.isCreatorSystemField(inputField)) {
                Token tok = segments.get(0).getStart();
                diagnostics.add(createDiagnostic(tok.getLine() - 1, tok.getCharPositionInLine(),
                        tok.getCharPositionInLine() + inputField.length(),
                        "Field '" + inputField + "' does not exist in form '" + inputFormName + "'",
                        DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code()));
            }
            return;
        }

        if ("zoho".equalsIgnoreCase(headName)) {
            if (segments.size() == 1) {
                return;
            }

            if (DelugeFunction.getDelugeConstants().containsKey(mfe.getText().toLowerCase())) {
                return;
            }
            if (!segments.isEmpty()) {

                Token tok = headId.getStart();
                String fullRef = mfe.getText();
                diagnostics.add(createDiagnostic(tok.getLine() - 1, tok.getCharPositionInLine(),
                        tok.getCharPositionInLine() + fullRef.length(),
                        "'" + fullRef + "' is not a valid Deluge system variable. "
                        + "Zoho system variables are single-level, e.g. 'zoho.loginuser', "
                        + "'zoho.currentdate', 'zoho.adminuser'.",
                        DiagnosticsCodeRegistry.CRITERIA_UNSUPPORTED_REFERENCE.code()));
                return;
            }
        }
        if (com.zoho.deluge.langserver.v1.compiler.DelugeFunction
                .getDelugeConstants().containsKey(headName.toLowerCase())) {
            return;
        }

        boolean headIsSystem =
                com.zoho.deluge.langserver.v1.validator.ExpressionValidator.isCreatorSystemField(headName);
        if (fileContentsTracker != null) {
            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName, headName);
        }
        if (!headIsSystem && !formFields.contains(headName)) {
            Token tok = headId.getStart();
            diagnostics.add(createDiagnostic(tok.getLine() - 1, tok.getCharPositionInLine(),
                    tok.getCharPositionInLine() + headName.length(),
                    "Field '" + headName + "' does not exist in form '" + formName + "'",
                    DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code()));
            return;
        }

        if (segments.isEmpty()) {
            return;
        }

        AppSymbolTable appST = overrideAppST != null ? overrideAppST
                : (fileContentsTracker != null ? fileContentsTracker.getAppSymbolTable(documentURI) : null);
        FormSymbol currentFormSym = (appST != null) ? appST.getForm(formName) : null;
        FieldSymbol headField = (currentFormSym != null) ? currentFormSym.getField(headName) : null;

        if (headField == null) {
            return;
        }

        MemberIdentifierContext seg1Ctx = segments.get(0);
        IdentifierContext seg1Id = (seg1Ctx != null) ? seg1Ctx.identifier() : null;
        if (seg1Id == null) {
            return;
        }
        String seg1Name = seg1Id.getText();

        if (headField.isCompositeField()) {

            validateCompositeSubField(seg1Id, seg1Name, headName, headField, diagnostics);
            if (segments.size() > 1) {

                reportTraversalLimit(segments.get(1), diagnostics);
            }
            return;
        }

        if (!headField.isLookup()) {

            reportTraversalLimit(seg1Ctx, diagnostics);
            return;
        }

        String refFormName = headField.getLookupFormName();

        if (fileContentsTracker != null) {
            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, refFormName, seg1Name);
        }
        FormSymbol refFormSym = (appST != null) ? appST.getForm(refFormName) : null;

        if (refFormSym != null) {
            FieldSymbol seg1Field = refFormSym.getField(seg1Name);
            boolean seg1IsSystem =
                    com.zoho.deluge.langserver.v1.validator.ExpressionValidator.isCreatorSystemField(seg1Name);
            if (seg1Field == null && !seg1IsSystem) {
                Token tok = seg1Id.getStart();
                diagnostics.add(createDiagnostic(tok.getLine() - 1, tok.getCharPositionInLine(),
                        tok.getCharPositionInLine() + seg1Name.length(),
                        "Field '" + seg1Name + "' does not exist in form '" + refFormName + "'",
                        DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code()));

                return;
            }

            if (segments.size() == 1) {
                return;
            }

            MemberIdentifierContext seg2Ctx = segments.get(1);
            IdentifierContext seg2Id = (seg2Ctx != null) ? seg2Ctx.identifier() : null;
            if (seg2Id == null) {
                return;
            }
            String seg2Name = seg2Id.getText();

            if (seg1Field.isCompositeField()) {

                validateCompositeSubField(seg2Id, seg2Name, seg1Name, seg1Field, diagnostics);
                if (segments.size() > 2) {
                    reportTraversalLimit(segments.get(2), diagnostics);
                }
                return;
            }

            if (seg1Field.isUsersField()) {

                if (segments.size() > 2) {
                    reportTraversalLimit(segments.get(2), diagnostics);
                }
                return;
            }

            reportTraversalLimit(seg2Ctx, diagnostics);
        }

    }

    private static void validateCompositeSubField(IdentifierContext subFieldId,
                                                  String subFieldName,
                                                  String parentFieldName,
                                                  FieldSymbol parentField,
                                                  List<Diagnostic> diagnostics) {
        Set<String> validSubFields = parentField.getCompositeSubFields();
        if (!validSubFields.contains(subFieldName.toLowerCase())) {
            Token tok = subFieldId.getStart();
            diagnostics.add(createDiagnostic(tok.getLine() - 1, tok.getCharPositionInLine(),
                    tok.getCharPositionInLine() + subFieldName.length(),
                    "'" + subFieldName + "' is not a valid sub-field of composite field '"
                            + parentFieldName + "'",
                    DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code()));
        }
    }

    private static void reportTraversalLimit(MemberIdentifierContext ctx,
                                             List<Diagnostic> diagnostics) {
        if (ctx == null) {
            return;
        }
        Token tok = ctx.getStart();
        if (tok == null) {
            return;
        }
        diagnostics.add(createDiagnostic(tok.getLine() - 1, tok.getCharPositionInLine(),
                tok.getCharPositionInLine() + ctx.getText().length(),
                "Criteria expressions allow at most 2 dot-segments; deeper traversal is only "
                        + "permitted for composite (Name/Address) fields",
                DiagnosticsCodeRegistry.CRITERIA_TOO_MANY_SEGMENTS.code()));
    }

    private static Diagnostic createDiagnostic(int startLine, int startChar, int endChar,
                                               String message, String code) {
        Range range = new Range(new Position(startLine, startChar), new Position(startLine, endChar));
        Diagnostic d = new Diagnostic(range, message, DiagnosticSeverity.Error, "deluge");
        d.setCode(code);
        return d;
    }
}
