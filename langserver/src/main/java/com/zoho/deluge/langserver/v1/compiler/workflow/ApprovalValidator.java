package com.zoho.deluge.langserver.v1.compiler.workflow;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.zoho.deluge.langserver.v1.validator.ExpressionValidator;
import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowGroupLevelContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowGroupNewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ApproversContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormAttributeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;

public final class ApprovalValidator {

    private static final String USER_FIELD_TYPE = "users";

    private static final Set<String> VALID_STATUSES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("active", "inactive")));

    private static final Set<String> FIELD_APPROVER_KEYS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("field")));
    private static final Set<String> USERS_APPROVER_KEYS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("user", "users")));
    private static final Set<String> ROLE_APPROVER_KEYS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("role", "roles")));

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final Pattern QUOTED_STRING = Pattern.compile("\"([^\"]*)\"");

    private ApprovalValidator() {}

    public static void validate(AppWorkFlowContext wfCtx,
                                AppSymbolTable appSymbolTable,
                                FileContentsTracker fileContentsTracker,
                                List<Diagnostic> diagnostics,
                                URI documentURI)
    {
        if (wfCtx == null || !isApprovalWorkflow(wfCtx))
        {
            return;
        }

        AttributeRuleContext formAttrRule = findProp(wfCtx, "form");
        String formName = resolveFormName(wfCtx);
        if (formAttrRule == null || formName == null || formName.isEmpty())
        {
            Token tok = wfCtx.getStart();
            diagnostics.add(createDiagnostic(tok.getLine() - 1,
                    tok.getCharPositionInLine(),
                    tok.getCharPositionInLine() + Math.max(1, tok.getText().length()),
                    "Approval workflow requires a 'form' attribute referencing the target form",
                    DiagnosticsCodeRegistry.APPROVAL_FORM_REQUIRED.code()));
        }

        validateTopLevelScalars(wfCtx, appSymbolTable, formName, diagnostics, documentURI);

        validateOnStartPresent(wfCtx, diagnostics);

        validateLevels(wfCtx, diagnostics);

        FormSymbol formSymbol = (appSymbolTable != null && formName != null)
                ? appSymbolTable.getForm(formName) : null;

        for (AppWorkFlowGroupLevelContext level : wfCtx.wflevels)
        {
            if (level.LEVEL_TEXT() == null)
            {
                continue;
            }

            validateApproveRejectButtonAttrs(level, diagnostics);

            ApproversContext approversCtx = level.approvers();
            if (approversCtx == null)
            {
                continue;
            }

            if (formSymbol != null)
            {
                validateApprovers(approversCtx, formName, formSymbol, fileContentsTracker,
                        diagnostics, documentURI);
            }

            validateUsersAndRoleApprovers(approversCtx, appSymbolTable,
                    fileContentsTracker, documentURI, diagnostics);
        }
    }

    private static void validateApprovers(ApproversContext approversCtx,
                                          String formName,
                                          FormSymbol formSymbol,
                                          FileContentsTracker fileContentsTracker,
                                          List<Diagnostic> diagnostics,
                                          URI documentURI)
    {
        FormAttributeContext formAttr = approversCtx.formAttribute();
        if (formAttr == null)
        {
            return;
        }

        for (AttributeRuleContext attr : formAttr.frmatt)
        {
            List<IdentifierContext> keys = attr.identifier();
            if (keys.isEmpty() || attr.labCon == null)
            {
                continue;
            }
            String key = keys.get(0).getText().toLowerCase();

            if (!"field".equals(key))
            {
                continue;
            }

            String fieldName = attr.labCon.getText().trim();
            if (fieldName.isEmpty())
            {
                continue;
            }

            int startLine = attr.labCon.getStart().getLine() - 1;
            int startCol  = attr.labCon.getStart().getCharPositionInLine();
            int endCol    = startCol + fieldName.length();

            if (fileContentsTracker != null)
            {
                fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName, fieldName);
            }

            FieldSymbol fieldSymbol = formSymbol.getField(fieldName);
            if (fieldSymbol == null)
            {
                diagnostics.add(createDiagnostic(startLine, startCol, endCol,
                        "Approver field '" + fieldName + "' does not exist in form '" + formName + "'",
                        DiagnosticsCodeRegistry.APPROVAL_APPROVER_FIELD_NOT_IN_FORM.code()));
                continue;
            }

            if (!USER_FIELD_TYPE.equalsIgnoreCase(fieldSymbol.getFieldType()))
            {
                diagnostics.add(createDiagnostic(startLine, startCol, endCol,
                        "Approver field '" + fieldName + "' must be a Users field (currently '"
                                + fieldSymbol.getFieldType() + "')",
                        DiagnosticsCodeRegistry.APPROVAL_APPROVER_FIELD_NOT_USERS.code()));
            }
        }
    }

    private static void validateTopLevelScalars(AppWorkFlowContext wfCtx,
                                                AppSymbolTable appSymbolTable,
                                                String formName,
                                                List<Diagnostic> diagnostics,
                                                java.net.URI documentURI)
    {
        for (AttributeRuleContext attr : wfCtx.props)
        {
            String key = attrKey(attr);
            if (key == null || attr.labCon == null)
            {
                continue;
            }
            switch (key.toLowerCase())
            {
                case "status":
                    validateStatus(attr, diagnostics);
                    break;
                case "recall":
                    validateRecall(attr, diagnostics);
                    break;
                case "displayfields":
                case "display_fields":
                    validateDisplayFields(attr, appSymbolTable, formName, diagnostics, documentURI);
                    break;
                default:

            }
        }
    }

    private static void validateStatus(AttributeRuleContext attr, List<Diagnostic> diagnostics)
    {
        String raw   = attr.labCon.getText().trim();
        String value = stripQuotes(raw).toLowerCase();
        if (value.isEmpty() || VALID_STATUSES.contains(value))
        {
            return;
        }
        Token t = attr.labCon.getStart();
        diagnostics.add(createDiagnostic(t.getLine() - 1, t.getCharPositionInLine(),
                t.getCharPositionInLine() + raw.length(),
                "Invalid approval status '" + value
                        + "'. Expected one of: active, inactive",
                DiagnosticsCodeRegistry.APPROVAL_STATUS_INVALID.code()));
    }

    private static void validateRecall(AttributeRuleContext attr, List<Diagnostic> diagnostics)
    {
        String value = stripQuotes(attr.labCon.getText().trim()).toLowerCase();
        if ("true".equals(value) || "false".equals(value))
        {
            return;
        }
        Token t = attr.labCon.getStart();
        diagnostics.add(createDiagnostic(t.getLine() - 1, t.getCharPositionInLine(),
                t.getCharPositionInLine() + attr.labCon.getText().length(),
                "Approval 'recall' must be a boolean (true or false)",
                DiagnosticsCodeRegistry.APPROVAL_RECALL_NOT_BOOLEAN.code()));
    }

    private static void validateDisplayFields(AttributeRuleContext attr,
                                              AppSymbolTable appSymbolTable,
                                              String formName,
                                              List<Diagnostic> diagnostics,
                                              java.net.URI documentURI)
    {
        if (appSymbolTable == null || formName == null)
        {
            return;
        }
        FormSymbol form = appSymbolTable.getForm(formName);
        if (form == null)
        {
            return;
        }
        String raw = attr.labCon.getText();

        String inner = raw;
        if (inner.startsWith("[") && inner.endsWith("]"))
        {
            inner = inner.substring(1, inner.length() - 1);
        }
        Token t = attr.labCon.getStart();
        int baseLine = t.getLine() - 1;
        int baseCol  = t.getCharPositionInLine();

        for (String part : inner.split(","))
        {
            String fieldName = part.trim();
            if (fieldName.isEmpty())
            {
                continue;
            }

            int idx = raw.indexOf(fieldName);
            int startCol = baseCol + (idx >= 0 ? idx : 0);
            int endCol   = startCol + fieldName.length();
            if (documentURI != null && !ExpressionValidator.isCreatorSystemField(fieldName))
            {
                appSymbolTable.recordFieldReference(documentURI, formName, fieldName);
            }
            if (form.getField(fieldName) == null
                    && !ExpressionValidator.isCreatorSystemField(fieldName))
            {
                diagnostics.add(createDiagnostic(baseLine, startCol, endCol,
                        "displayFields entry '" + fieldName
                                + "' does not exist in form '" + formName + "'",
                        DiagnosticsCodeRegistry.APPROVAL_DISPLAY_FIELD_NOT_IN_FORM.code()));
            }
        }
    }

    private static void validateLevels(AppWorkFlowContext wfCtx, List<Diagnostic> diagnostics)
    {
        List<AppWorkFlowGroupLevelContext> levels = wfCtx.wflevels;

        List<AppWorkFlowGroupLevelContext> levelBlocks = new ArrayList<>();
        for (AppWorkFlowGroupLevelContext l : levels)
        {
            if (l.LEVEL_TEXT() != null)
            {
                levelBlocks.add(l);
            }
        }
        if (levelBlocks.isEmpty())
        {
            Token tok = wfCtx.getStart();
            diagnostics.add(createDiagnostic(tok.getLine() - 1,
                    tok.getCharPositionInLine(),
                    tok.getCharPositionInLine() + Math.max(1, tok.getText().length()),
                    "Approval workflow must contain at least one 'on Level N { … }' block",
                    DiagnosticsCodeRegistry.APPROVAL_LEVEL_REQUIRED.code()));
            return;
        }

        Set<Integer> seen = new LinkedHashSet<>();
        List<Integer> ordered = new ArrayList<>();
        for (AppWorkFlowGroupLevelContext lvl : levelBlocks)
        {

            Token numberTok = findFirstWholeNumber(lvl);
            if (numberTok == null)
            {
                continue;
            }
            int n;
            try
            {
                n = Integer.parseInt(numberTok.getText());
            }
            catch (NumberFormatException ex)
            {
                continue;
            }
            if (!seen.add(n))
            {
                diagnostics.add(createDiagnostic(numberTok.getLine() - 1,
                        numberTok.getCharPositionInLine(),
                        numberTok.getCharPositionInLine() + numberTok.getText().length(),
                        "Duplicate approval level '" + n + "'",
                        DiagnosticsCodeRegistry.APPROVAL_LEVEL_DUPLICATE.code()));
            }
            ordered.add(n);
        }

        if (!ordered.isEmpty())
        {
            List<Integer> sorted = new ArrayList<>(seen);
            Collections.sort(sorted);
            for (int i = 0; i < sorted.size(); i++)
            {
                if (sorted.get(i) != i + 1)
                {
                    AppWorkFlowGroupLevelContext firstLvl = levelBlocks.get(0);
                    Token tok = firstLvl.getStart();
                    diagnostics.add(createDiagnostic(tok.getLine() - 1,
                            tok.getCharPositionInLine(),
                            tok.getCharPositionInLine() + Math.max(1, tok.getText().length()),
                            "Approval level numbers must be contiguous starting from 1 (found "
                                    + sorted + ")",
                            DiagnosticsCodeRegistry.APPROVAL_LEVELS_NOT_CONTIGUOUS.code()));
                    break;
                }
            }
        }
    }

    private static Token findFirstWholeNumber(AppWorkFlowGroupLevelContext lvl)
    {

        for (int i = 0; i < lvl.getChildCount(); i++)
        {
            org.antlr.v4.runtime.tree.ParseTree child = lvl.getChild(i);
            if (child instanceof org.antlr.v4.runtime.tree.TerminalNode)
            {
                Token sym = ((org.antlr.v4.runtime.tree.TerminalNode) child).getSymbol();
                if (sym.getType() == com.zoho.deluge.v1.generator.antlr4.grammar
                        .DelugeV1ApplicationParser.WHOLE_NUMBER_CONSTANT)
                {
                    return sym;
                }
            }
        }
        return null;
    }

    private static void validateUsersAndRoleApprovers(ApproversContext approversCtx,
                                                     AppSymbolTable appSymbolTable,
                                                     FileContentsTracker fileContentsTracker,
                                                     URI documentURI,
                                                     List<Diagnostic> diagnostics)
    {
        FormAttributeContext fa = approversCtx.formAttribute();
        if (fa == null)
        {
            return;
        }

        Set<String> kindsSeen = new LinkedHashSet<>();
        AttributeRuleContext firstKindAttr = null;

        for (AttributeRuleContext attr : fa.frmatt)
        {
            String key = attrKey(attr);
            if (key == null || attr.labCon == null)
            {
                continue;
            }
            String k = key.toLowerCase();

            String kind = null;
            if (FIELD_APPROVER_KEYS.contains(k))      { kind = "field"; }
            else if (USERS_APPROVER_KEYS.contains(k)) { kind = "users"; }
            else if (ROLE_APPROVER_KEYS.contains(k))  { kind = "role"; }

            if (kind == null)
            {
                continue;
            }
            if (firstKindAttr == null) { firstKindAttr = attr; }

            if (kindsSeen.add(kind) && kindsSeen.size() > 1)
            {
                Token t = attr.labCon.getStart();
                diagnostics.add(createDiagnostic(t.getLine() - 1, t.getCharPositionInLine(),
                        t.getCharPositionInLine() + attr.labCon.getText().length(),
                        "Approval level declares multiple approver kinds ("
                                + kindsSeen + "); pick exactly one of field / users / role",
                        DiagnosticsCodeRegistry.APPROVAL_MULTIPLE_APPROVER_KINDS.code()));
            }

            if ("users".equals(kind))
            {
                validateUserEmails(attr, diagnostics);
            }
            else if ("role".equals(kind))
            {
                validateRoleReference(attr, appSymbolTable, fileContentsTracker,
                        documentURI, diagnostics);
            }
        }
    }

    private static void validateUserEmails(AttributeRuleContext attr, List<Diagnostic> diagnostics)
    {
        String raw = attr.labCon.getText();
        Token t = attr.labCon.getStart();
        int baseLine = t.getLine() - 1;
        int baseCol  = t.getCharPositionInLine();

        Matcher m = QUOTED_STRING.matcher(raw);
        boolean foundAny = false;
        while (m.find())
        {
            foundAny = true;
            String email = m.group(1);
            if (email.isEmpty() || EMAIL_PATTERN.matcher(email).matches())
            {
                continue;
            }
            int startCol = baseCol + m.start();
            int endCol   = baseCol + m.end();
            diagnostics.add(createDiagnostic(baseLine, startCol, endCol,
                    "Approver user '" + email + "' is not a valid email address",
                    DiagnosticsCodeRegistry.APPROVAL_USER_EMAIL_INVALID.code()));
        }

        if (!foundAny)
        {
            String value = stripQuotes(raw.trim());
            if (!value.isEmpty() && !EMAIL_PATTERN.matcher(value).matches())
            {
                diagnostics.add(createDiagnostic(baseLine, baseCol,
                        baseCol + raw.length(),
                        "Approver user '" + value + "' is not a valid email address",
                        DiagnosticsCodeRegistry.APPROVAL_USER_EMAIL_INVALID.code()));
            }
        }
    }

    private static void validateRoleReference(AttributeRuleContext attr,
                                              AppSymbolTable appSymbolTable,
                                              FileContentsTracker fileContentsTracker,
                                              URI documentURI,
                                              List<Diagnostic> diagnostics)
    {
        String raw   = attr.labCon.getText().trim();
        String value = stripQuotes(raw);
        if (value.isEmpty())
        {
            return;
        }
        if (appSymbolTable == null)
        {
            return;
        }
        if (documentURI != null)
        {

            appSymbolTable.recordRoleReference(documentURI, value);
        }
        if (appSymbolTable.hasRole(value))
        {
            return;
        }
        Token t = attr.labCon.getStart();
        diagnostics.add(createDiagnostic(t.getLine() - 1, t.getCharPositionInLine(),
                t.getCharPositionInLine() + raw.length(),
                "Approver role '" + value
                        + "' does not exist in permissions/roles.ds",
                DiagnosticsCodeRegistry.APPROVAL_ROLE_NOT_FOUND.code()));
    }

    private static void validateApproveRejectButtonAttrs(AppWorkFlowGroupLevelContext level,
                                                         List<Diagnostic> diagnostics)
    {
        if (level.appWorkFlowGroupNew() == null)
        {
            return;
        }
        for (var groupCtx : level.appWorkFlowGroupNew())
        {
            if (groupCtx.appWorkFlowActionsType() == null)
            {
                continue;
            }
            String actionText = groupCtx.appWorkFlowActionsType().getText().toLowerCase();

            if (!actionText.contains("approve") && !actionText.contains("reject"))
            {
                continue;
            }
            if (groupCtx.formAttribute() == null)
            {
                continue;
            }
            for (AttributeRuleContext attr : groupCtx.formAttribute().frmatt)
            {
                String key = attrKey(attr);
                if (key == null || attr.labCon == null)
                {
                    continue;
                }
                String k = key.toLowerCase();
                if (!"display_name".equals(k) && !"description".equals(k))
                {
                    continue;
                }
                String raw = attr.labCon.getText().trim();
                if (raw.length() < 2 || raw.charAt(0) != '"' || raw.charAt(raw.length() - 1) != '"')
                {
                    Token t = attr.labCon.getStart();
                    diagnostics.add(createDiagnostic(t.getLine() - 1, t.getCharPositionInLine(),
                            t.getCharPositionInLine() + raw.length(),
                            "Approval '" + key + "' must be a quoted string literal",
                            DiagnosticsCodeRegistry.APPROVAL_VALUE_NOT_QUOTED.code()));
                }
            }
        }
    }

    private static void validateOnStartPresent(AppWorkFlowContext wfCtx, List<Diagnostic> diagnostics)
    {
        for (AppWorkFlowGroupNewContext group : wfCtx.wfgroups)
        {
            if (group.appWorkFlowActionsType() != null
                    && group.appWorkFlowActionsType().getText().toLowerCase().contains("start"))
            {
                return;
            }
        }
        Token tok = wfCtx.getStart();
        diagnostics.add(createDiagnostic(tok.getLine() - 1,
                tok.getCharPositionInLine(),
                tok.getCharPositionInLine() + Math.max(1, tok.getText().length()),
                "Approval workflow requires an 'on start { actions { … } }' block",
                DiagnosticsCodeRegistry.APPROVAL_ON_START_REQUIRED.code()));
    }

    private static AttributeRuleContext findProp(AppWorkFlowContext wfCtx, String name)
    {
        for (AttributeRuleContext attr : wfCtx.props)
        {
            String key = attrKey(attr);
            if (key != null && key.equalsIgnoreCase(name))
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
        IdentifierContext id = attr.identifier().get(0);
        return id != null ? id.getText() : null;
    }

    private static String stripQuotes(String s)
    {
        if (s == null) { return ""; }
        if (s.length() >= 2 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"')
        {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    static boolean isApprovalWorkflow(AppWorkFlowContext wfCtx)
    {
        for (AttributeRuleContext attr : wfCtx.props)
        {
            List<IdentifierContext> keys = attr.identifier();
            if (!keys.isEmpty() && "type".equalsIgnoreCase(keys.get(0).getText())
                    && attr.labCon != null)
            {
                return "approval".equalsIgnoreCase(attr.labCon.getText().trim());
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
}
