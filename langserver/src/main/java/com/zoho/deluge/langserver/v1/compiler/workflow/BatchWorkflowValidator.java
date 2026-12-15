package com.zoho.deluge.langserver.v1.compiler.workflow;

import com.zoho.deluge.langserver.v1.compiler.CriteriaValidator;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.antlr.v4.runtime.Token;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowActionsNewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowGroupNewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BatchVariablesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BatchWorkflowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FuncParamsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;

public final class BatchWorkflowValidator {

    private static final int MAX_LINK_NAME_LENGTH    = 50;
    private static final int MAX_DISPLAY_NAME_LENGTH = 255;

    private static final int MAX_VARIABLES           = 5;

    private static final Pattern VALID_LINK_NAME =
            Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]*$");

    private static final Set<String> VALID_EVENTS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("on schedule", "on import")));

    private static final Set<String> VALID_STATUSES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("active", "inactive")));

    private static final Set<String> VALID_FREQUENCIES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("once", "daily", "weekly", "monthly", "yearly")));

    private static final Set<Integer> VALID_BATCH_SIZES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(1, 2, 5, 10, 50, 100, 200, 300, 400, 500, 1000)));

    private static final Set<String> VALID_VARIABLE_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("number", "decimal", "boolean", "date", "text")));

    private static final String[] START_DATETIME_FORMATS = {
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "dd-MMM-yyyy HH:mm:ss",
            "MM/dd/yyyy HH:mm:ss"
    };

    private BatchWorkflowValidator() {}

    public static void validate(BatchWorkflowContext bwCtx,
                                Set<String> seenLinkNames,
                                AppSymbolTable appSymbolTable,
                                FileContentsTracker fileContentsTracker,
                                List<Diagnostic> diagnostics,
                                URI documentURI)
    {
        if (bwCtx == null)
        {
            return;
        }

        validateLinkName(bwCtx, seenLinkNames, diagnostics);
        validateDisplayName(bwCtx, diagnostics);
        validateRequiredAttributes(bwCtx, diagnostics);

        String formName = resolveFormName(bwCtx);
        FormSymbol formSymbol = validateFormRef(bwCtx, formName, appSymbolTable,
                fileContentsTracker, diagnostics, documentURI);

        validateCriteria(bwCtx, formName, fileContentsTracker, diagnostics, documentURI);
        validateVariables(bwCtx, diagnostics);
        validateScalarAttributes(bwCtx, diagnostics);
        validateScripts(bwCtx, formSymbol, appSymbolTable, fileContentsTracker, diagnostics, documentURI);
    }

    private static void validateLinkName(BatchWorkflowContext bwCtx,
                                         Set<String> seenLinkNames,
                                         List<Diagnostic> diagnostics)
    {
        IdentifierContext idCtx = bwCtx.wfId;
        if (idCtx == null)
        {
            return;
        }
        String raw = idCtx.getText().trim();
        int line  = idCtx.getStart().getLine() - 1;
        int col   = idCtx.getStart().getCharPositionInLine();
        int endCol = col + raw.length();

        if (raw.isEmpty())
        {
            diagnostics.add(createDiagnostic(line, col, endCol,
                    "Batch workflow link name must not be empty", DiagnosticsCodeRegistry.BATCH_LINK_NAME_EMPTY.code()));
            return;
        }
        if (!VALID_LINK_NAME.matcher(raw).matches())
        {
            diagnostics.add(createDiagnostic(line, col, endCol,
                    "Batch workflow link name '" + raw
                            + "' is invalid. It must start with a letter and contain only letters, digits, or underscores.",
                    DiagnosticsCodeRegistry.BATCH_LINK_NAME_INVALID.code()));
        }
        if (raw.length() > MAX_LINK_NAME_LENGTH)
        {
            diagnostics.add(createDiagnostic(line, col, endCol,
                    "Batch workflow link name must not exceed " + MAX_LINK_NAME_LENGTH + " characters",
                    DiagnosticsCodeRegistry.BATCH_LINK_NAME_TOO_LONG.code()));
        }
        if (!seenLinkNames.add(raw.toLowerCase()))
        {
            diagnostics.add(createDiagnostic(line, col, endCol,
                    "Duplicate batch workflow link name '" + raw + "'", DiagnosticsCodeRegistry.BATCH_LINK_NAME_DUPLICATE.code()));
        }
    }

    private static void validateDisplayName(BatchWorkflowContext bwCtx,
                                            List<Diagnostic> diagnostics)
    {
        for (AttributeRuleContext attr : bwCtx.formAtt)
        {
            List<IdentifierContext> keys = attr.identifier();
            if (keys.isEmpty() || attr.labCon == null)
            {
                continue;
            }
            if (!"display".equalsIgnoreCase(keys.get(0).getText()))
            {
                continue;
            }
            String raw = attr.labCon.getText().trim();

            String value = raw.length() >= 2 && raw.startsWith("\"") && raw.endsWith("\"")
                    ? raw.substring(1, raw.length() - 1) : raw;

            int line  = attr.labCon.getStart().getLine() - 1;
            int col   = attr.labCon.getStart().getCharPositionInLine();
            int endCol = col + raw.length();

            if (value.trim().isEmpty())
            {
                diagnostics.add(createDiagnostic(line, col, endCol,
                        "Batch workflow display name must not be empty", DiagnosticsCodeRegistry.BATCH_DISPLAY_NAME_EMPTY.code()));
            }
            else if (value.length() > MAX_DISPLAY_NAME_LENGTH)
            {
                diagnostics.add(createDiagnostic(line, col, endCol,
                        "Batch workflow display name must not exceed "
                                + MAX_DISPLAY_NAME_LENGTH + " characters",
                        DiagnosticsCodeRegistry.BATCH_DISPLAY_NAME_TOO_LONG.code()));
            }
            break;
        }
    }

    private static String resolveFormName(BatchWorkflowContext bwCtx)
    {
        for (AttributeRuleContext attr : bwCtx.formAtt)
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

    private static FormSymbol validateFormRef(BatchWorkflowContext bwCtx,
                                              String formName,
                                              AppSymbolTable appSymbolTable,
                                              FileContentsTracker fileContentsTracker,
                                              List<Diagnostic> diagnostics,
                                              URI documentURI)
    {
        if (formName == null || formName.isEmpty() || appSymbolTable == null)
        {
            return null;
        }
        if (fileContentsTracker != null)
        {
            fileContentsTracker.getSymbolTable().recordFormReference(documentURI, formName);
        }
        FormSymbol formSymbol = appSymbolTable.getForm(formName);
        if (formSymbol == null)
        {

            for (AttributeRuleContext attr : bwCtx.formAtt)
            {
                List<IdentifierContext> keys = attr.identifier();
                if (!keys.isEmpty() && "form".equalsIgnoreCase(keys.get(0).getText())
                        && attr.labCon != null)
                {
                    int line  = attr.labCon.getStart().getLine() - 1;
                    int col   = attr.labCon.getStart().getCharPositionInLine();
                    int endCol = col + formName.length();
                    diagnostics.add(createDiagnostic(line, col, endCol,
                            "Form '" + formName + "' does not exist in this application",
                            DiagnosticsCodeRegistry.BATCH_FORM_NOT_FOUND.code()));
                    break;
                }
            }
        }
        return formSymbol;
    }

    private static void validateCriteria(BatchWorkflowContext bwCtx,
                                         String formName,
                                         FileContentsTracker fileContentsTracker,
                                         List<Diagnostic> diagnostics,
                                         URI documentURI)
    {
        if (formName == null)
        {
            return;
        }
        for (AttributeRuleContext attr : bwCtx.formAtt)
        {
            List<IdentifierContext> keys = attr.identifier();
            if (keys.isEmpty() || attr.labCon == null)
            {
                continue;
            }
            if (!"form".equalsIgnoreCase(keys.get(0).getText()))
            {
                continue;
            }

            com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FetchDataSimpleContext fetch =
                    findFetchDataSimple(attr.labCon);
            if (fetch != null && fetch.expression() != null)
            {
                CriteriaValidator.validateExpressionFields(fetch.expression(), formName,
                        fileContentsTracker, diagnostics, documentURI);
            }
            break;
        }
    }

    private static com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FetchDataSimpleContext
    findFetchDataSimple(org.antlr.v4.runtime.tree.ParseTree node)
    {
        if (node == null)
        {
            return null;
        }
        if (node instanceof com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FetchDataSimpleContext)
        {
            return (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FetchDataSimpleContext) node;
        }
        for (int i = 0; i < node.getChildCount(); i++)
        {
            com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FetchDataSimpleContext found =
                    findFetchDataSimple(node.getChild(i));
            if (found != null)
            {
                return found;
            }
        }
        return null;
    }

    private static void validateVariables(BatchWorkflowContext bwCtx,
                                          List<Diagnostic> diagnostics)
    {
        if (bwCtx.batVar.isEmpty())
        {
            return;
        }

        BatchVariablesContext varBlock = bwCtx.batVar.get(0);
        List<FuncParamsContext> params = varBlock.funcParams();

        if (params.size() > MAX_VARIABLES)
        {
            if (varBlock.VARIABLES_TEXT() != null)
            {
                int line  = varBlock.getStart().getLine() - 1;
                int col   = varBlock.getStart().getCharPositionInLine();
                diagnostics.add(createDiagnostic(line, col, col + 9,
                        "Batch workflow variables block exceeds the maximum of "
                                + MAX_VARIABLES + " variables",
                        DiagnosticsCodeRegistry.BATCH_TOO_MANY_VARIABLES.code()));
            }
        }

        Set<String> seenNames = new HashSet<>();
        for (FuncParamsContext param : params)
        {

            if (param.identifier().size() < 2)
            {
                continue;
            }
            IdentifierContext typeCtx = param.identifier(0);
            IdentifierContext nameCtx = param.identifier(1);
            String varName = nameCtx.getText().trim();
            if (!seenNames.add(varName.toLowerCase()))
            {
                int line  = nameCtx.getStart().getLine() - 1;
                int col   = nameCtx.getStart().getCharPositionInLine();
                diagnostics.add(createDiagnostic(line, col, col + varName.length(),
                        "Duplicate batch variable name '" + varName + "'", DiagnosticsCodeRegistry.BATCH_VARIABLE_DUPLICATE.code()));
            }

            String typeName = typeCtx.getText().trim();
            if (!typeName.isEmpty()
                    && !VALID_VARIABLE_TYPES.contains(typeName.toLowerCase()))
            {
                int tline = typeCtx.getStart().getLine() - 1;
                int tcol  = typeCtx.getStart().getCharPositionInLine();
                diagnostics.add(createDiagnostic(tline, tcol, tcol + typeName.length(),
                        "Invalid batch variable datatype '" + typeName
                                + "'. Expected one of: Number, Decimal, Boolean, Date, Text",
                        DiagnosticsCodeRegistry.BATCH_VARIABLE_DATATYPE_INVALID.code()));
            }
        }
    }

    private static void validateScripts(BatchWorkflowContext bwCtx,
                                        FormSymbol formSymbol,
                                        AppSymbolTable appSymbolTable,
                                        FileContentsTracker fileContentsTracker,
                                        List<Diagnostic> diagnostics,
                                        URI documentURI)
    {
        for (AppWorkFlowGroupNewContext group : bwCtx.appWf)
        {

            boolean isExecute = isExecuteGroup(group);
            FormSymbol effectiveForm = isExecute ? formSymbol : null;

            for (AppWorkFlowActionsNewContext actions : group.appWorkFlowActionsNew())
            {

                WorkflowScriptValidator.validateActionsScripts(
                        actions, effectiveForm, appSymbolTable, fileContentsTracker,
                        WorkflowType.BATCH, diagnostics, documentURI);
            }
        }
    }

    private static boolean isExecuteGroup(AppWorkFlowGroupNewContext group)
    {
        if (group.appWorkFlowActionsType() == null)
        {
            return false;
        }
        return group.appWorkFlowActionsType().getText().toLowerCase().contains("execute");
    }

    private static void validateRequiredAttributes(BatchWorkflowContext bwCtx,
                                                   List<Diagnostic> diagnostics)
    {
        if (findAttr(bwCtx, "form") == null)
        {
            addAnchorDiag(bwCtx, diagnostics,
                    "Batch workflow requires a 'form' attribute referencing the target form",
                    DiagnosticsCodeRegistry.BATCH_FORM_REQUIRED.code());
        }
        if (findAttr(bwCtx, "display") == null)
        {
            addAnchorDiag(bwCtx, diagnostics,
                    "Batch workflow requires a 'display name' attribute",
                    DiagnosticsCodeRegistry.BATCH_DISPLAY_NAME_REQUIRED.code());
        }
        if (findAttr(bwCtx, "event") == null)
        {
            addAnchorDiag(bwCtx, diagnostics,
                    "Batch workflow requires an 'event' attribute (\"On Schedule\" or \"On Import\")",
                    DiagnosticsCodeRegistry.BATCH_EVENT_INVALID.code());
        }
    }

    private static void validateScalarAttributes(BatchWorkflowContext bwCtx,
                                                 List<Diagnostic> diagnostics)
    {
        AttributeRuleContext eventAttr     = findAttr(bwCtx, "event");
        AttributeRuleContext batchSizeAttr = findAttr(bwCtx, "batch");
        AttributeRuleContext statusAttr    = findAttr(bwCtx, "status");
        AttributeRuleContext frequencyAttr = findAttr(bwCtx, "frequency");
        AttributeRuleContext startAttr     = findAttr(bwCtx, "start");

        String event = readScalar(eventAttr);
        boolean isSchedule = "on schedule".equalsIgnoreCase(event);
        boolean isImport   = "on import".equalsIgnoreCase(event);

        if (eventAttr != null && event != null && !event.isEmpty()
                && !VALID_EVENTS.contains(event.toLowerCase()))
        {
            addValueDiag(eventAttr, diagnostics,
                    "Invalid batch workflow event '" + event
                            + "'. Expected: \"On Schedule\" or \"On Import\"",
                    DiagnosticsCodeRegistry.BATCH_EVENT_INVALID.code());
        }

        if (batchSizeAttr != null)
        {
            String raw = batchSizeAttr.labCon != null
                    ? batchSizeAttr.labCon.getText().trim() : "";
            String value = stripQuotes(raw);
            try
            {
                int n = Integer.parseInt(value);
                if (!VALID_BATCH_SIZES.contains(n))
                {
                    addValueDiag(batchSizeAttr, diagnostics,
                            "Invalid batch size '" + n
                                    + "'. Allowed: 1, 2, 5, 10, 50, 100, 200, 300, 400, 500, 1000",
                            DiagnosticsCodeRegistry.BATCH_SIZE_INVALID.code());
                }
            }
            catch (NumberFormatException ex)
            {
                if (!value.isEmpty())
                {
                    addValueDiag(batchSizeAttr, diagnostics,
                            "Batch size must be an integer; got '" + value + "'",
                            DiagnosticsCodeRegistry.BATCH_SIZE_INVALID.code());
                }
            }
        }

        if (statusAttr != null)
        {
            String value = stripQuotes(readScalar(statusAttr)).toLowerCase();
            if (!value.isEmpty() && !VALID_STATUSES.contains(value))
            {
                addValueDiag(statusAttr, diagnostics,
                        "Invalid batch workflow status '" + value
                                + "'. Expected: active, inactive",
                        DiagnosticsCodeRegistry.BATCH_STATUS_INVALID.code());
            }
        }

        if (isSchedule && frequencyAttr == null)
        {
            addAnchorDiag(bwCtx, diagnostics,
                    "Batch workflow with event = \"On Schedule\" must declare 'frequency'",
                    DiagnosticsCodeRegistry.BATCH_FREQUENCY_INVALID.code());
        }
        if (frequencyAttr != null)
        {

            String value = readScalar(frequencyAttr);
            if (!value.isEmpty() && !VALID_FREQUENCIES.contains(value))
            {
                addValueDiag(frequencyAttr, diagnostics,
                        "Invalid frequency '" + value
                                + "'. Expected one of: once, daily, weekly, monthly, yearly",
                        DiagnosticsCodeRegistry.BATCH_FREQUENCY_INVALID.code());
            }
        }

        if (isSchedule && startAttr == null)
        {
            addAnchorDiag(bwCtx, diagnostics,
                    "Batch workflow with event = \"On Schedule\" must declare 'start' datetime",
                    DiagnosticsCodeRegistry.BATCH_START_INVALID.code());
        }
        if (startAttr != null)
        {
            String raw   = startAttr.labCon != null
                    ? startAttr.labCon.getText().trim() : "";
            String value = stripQuotes(raw);
            if (!value.isEmpty())
            {
                boolean parsed = false;
                for (String pattern : START_DATETIME_FORMATS)
                {
                    SimpleDateFormat fmt = new SimpleDateFormat(pattern);
                    fmt.setLenient(false);
                    try
                    {
                        fmt.parse(value);
                        parsed = true;
                        break;
                    }
                    catch (ParseException ignored)
                    {

                    }
                }
                if (!parsed)
                {
                    addValueDiag(startAttr, diagnostics,
                            "Batch workflow 'start' value '" + value
                                    + "' is not a valid datetime literal",
                            DiagnosticsCodeRegistry.BATCH_START_INVALID.code());
                }
            }
        }

        if (isImport && (frequencyAttr != null || startAttr != null))
        {
            AttributeRuleContext anchor = frequencyAttr != null ? frequencyAttr : startAttr;
            Diagnostic d = anchor != null && anchor.labCon != null
                    ? buildDiagAt(anchor.labCon.getStart(), anchor.labCon.getText().length(),
                          "'frequency' / 'start' have no effect when event = \"On Import\"",
                          DiagnosticsCodeRegistry.BATCH_SCHEDULE_IGNORED_ON_IMPORT.code())
                    : null;
            if (d != null)
            {
                d.setSeverity(DiagnosticSeverity.Warning);
                diagnostics.add(d);
            }
        }
    }

    private static AttributeRuleContext findAttr(BatchWorkflowContext bwCtx, String name)
    {
        for (AttributeRuleContext attr : bwCtx.formAtt)
        {
            List<IdentifierContext> keys = attr.identifier();
            if (keys.isEmpty()) { continue; }
            if (name.equalsIgnoreCase(keys.get(0).getText()))
            {
                return attr;
            }
        }
        return null;
    }

    private static String readScalar(AttributeRuleContext attr)
    {
        if (attr == null || attr.labCon == null) { return ""; }
        return stripQuotes(attr.labCon.getText().trim());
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

    private static void addAnchorDiag(BatchWorkflowContext bwCtx,
                                      List<Diagnostic> diagnostics,
                                      String message, String code)
    {
        Token anchor = bwCtx.wfId != null ? bwCtx.wfId.getStart() : bwCtx.getStart();
        if (anchor == null) { return; }
        diagnostics.add(buildDiagAt(anchor,
                Math.max(1, anchor.getText().length()), message, code));
    }

    private static void addValueDiag(AttributeRuleContext attr,
                                     List<Diagnostic> diagnostics,
                                     String message, String code)
    {
        if (attr.labCon == null) { return; }
        Token t = attr.labCon.getStart();
        diagnostics.add(buildDiagAt(t, attr.labCon.getText().length(), message, code));
    }

    private static Diagnostic buildDiagAt(Token tok, int length, String message, String code)
    {
        int line  = tok.getLine() - 1;
        int col   = tok.getCharPositionInLine();
        int endCol = col + length;
        return createDiagnostic(line, col, endCol, message, code);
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
