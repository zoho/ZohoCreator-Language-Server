package com.zoho.deluge.langserver.v1.validator;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.AddRecordTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.AssignmentStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.CallOrAccessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.DeleteStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FetchDataContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FetchDataSimpleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FetchEndlessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FetchStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ForEachStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FunctionCallContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FunctionCallStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InsertTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.MemberIdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.MyFetchEndlessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendmailStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SortByExprContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.UpdateMultiColumnStatementContext;

public final class DelugeRestrictionsValidator
{
    private enum Task { AGGREGATE, SORTBY, CRITERIA, GETALL, ASSIGNMENT, INSERT, UPDATE }

    private static final Set<String> AGGREGATES = Set.of("count", "sum", "avg", "max", "min", "distinct", "median");
    private static final Set<String> DEPRECATED_URL_FUNCTIONS = Set.of("geturl", "posturl", "puturl", "deleteurl");
    private static final Pattern ATTACHED_VIEW = Pattern.compile("view\\s*:\\s*([A-Za-z_][A-Za-z0-9_]*)");

    private static final String PAGE_SCRIPT = "page script";
    private static final String PAGE_CLIENT_SCRIPT = "page client script";
    private static final String BATCH_WORKFLOW = "batch workflow";
    private static final String INTEGRATION_FORMS = "integration forms";

    private record RecordVar(FormSymbol form, boolean subformRow) { }

    private final DelugeScriptAnalyser analyser;
    private final AppSymbolTable appTable;
    private final WorkflowType context;
    private final Map<String, RecordVar> vars = new HashMap<>();

    private DelugeRestrictionsValidator(DelugeScriptAnalyser analyser)
    {
        this.analyser = analyser;
        this.appTable = analyser.getAppSymbolTable();
        this.context = analyser.getWorkflowType();
    }

    public static void validate(ParserRuleContext root, DelugeScriptAnalyser analyser)
    {
        if (root != null && analyser != null)
        {
            new DelugeRestrictionsValidator(analyser).walk(root);
        }
    }

    private void walk(ParseTree node)
    {
        if (node instanceof ForEachStatementContext forEach)
        {
            registerLoopVariable(forEach);
        }
        else if (node instanceof AssignmentStatementContext assignment)
        {
            checkAssignment(assignment);
        }
        else if (node instanceof InsertTaskContext insert)
        {
            checkInsert(insert);
        }
        else if (node instanceof UpdateMultiColumnStatementContext update)
        {
            checkUpdateStatement(update);
        }
        else if (node instanceof DeleteStatementContext delete)
        {
            checkDelete(delete);
        }
        else if (node instanceof SendmailStatementContext sendmail)
        {
            checkSendmail(sendmail);
        }
        else if (node instanceof FetchStatementContext fetch)
        {
            checkFetch(fetch);
        }
        else if (node instanceof ExpressionContext expr && expr.functionCall() != null && !expr.expression().isEmpty())
        {
            checkMethodCall(expr.expression(0), expr.functionCall());
        }
        else if (node instanceof FunctionCallStatementContext stmt)
        {
            checkFunctionCallStatement(stmt);
        }
        else if (node instanceof FunctionCallContext call && isPlainCall(call))
        {
            checkPlainFunctionCall(call);
        }
        else if (node instanceof MyFetchEndlessContext mfe)
        {
            checkIntegrationSubField(mfe.identifier() == null ? null : mfe.identifier().getText(), mfe.memberIdentifier());
        }
        for (int i = 0; i < node.getChildCount(); i++)
        {
            walk(node.getChild(i));
        }
    }

    private void registerLoopVariable(ForEachStatementContext ctx)
    {
        if (ctx.identifier() == null || ctx.expression() == null)
        {
            return;
        }
        String name = ctx.identifier().getText();
        FetchDataSimpleContext fetch = plainFetch(ctx.expression());
        if (fetch != null)
        {
            FormSymbol form = fetchedForm(fetch);
            if (form != null)
            {
                vars.put(name, new RecordVar(form, false));
                checkIntegrationAccess(form, "For each record", ctx.getStart());
            }
            return;
        }

        MyFetchEndlessContext mfe = myFetchEndless(ctx.expression());
        if (mfe != null && mfe.identifier() != null && mfe.memberIdentifier().size() == 1)
        {
            FormSymbol baseForm = formOfBase(mfe.identifier().getText());
            FieldSymbol subform = baseForm == null ? null : baseForm.getField(mfe.memberIdentifier(0).getText());
            if (subform != null && subform.isSubFormField())
            {
                FormSymbol rowForm = ExpressionValidator.resolveSubFormSymbol(subform, appTable);
                if (rowForm != null)
                {
                    vars.put(name, new RecordVar(rowForm, true));
                }
            }
        }
    }

    private FormSymbol formOfBase(String base)
    {
        if ("input".equalsIgnoreCase(base))
        {
            return analyser.getWorkflowFormSymbol();
        }
        if ("row".equalsIgnoreCase(base) && isSubFormAction())
        {
            return analyser.getRowFormSymbol();
        }
        RecordVar var = vars.get(base);
        return var == null ? null : var.form();
    }

    private void checkAssignment(AssignmentStatementContext ctx)
    {
        FetchEndlessContext lhs = ctx.fetchEndless();
        if (lhs == null || lhs.identifier() == null)
        {
            return;
        }
        String base = lhs.identifier().getText();
        List<MemberIdentifierContext> members = lhs.memberIdentifier();

        if (members.isEmpty() && ctx.expression() != null)
        {
            FetchDataSimpleContext fetch = plainFetch(ctx.expression());
            FormSymbol form = fetch == null ? null : fetchedForm(fetch);
            if (form != null)
            {
                vars.put(base, new RecordVar(form, false));
            }
            else
            {
                vars.remove(base);
            }
        }
        if (members.size() != 1)
        {
            return;
        }
        MemberIdentifierContext fieldCtx = members.get(0);
        if ("input".equalsIgnoreCase(base))
        {
            checkField(field(analyser.getWorkflowFormSymbol(), fieldCtx.getText()), Task.ASSIGNMENT, null, false, fieldCtx.getStart());
        }
        else if ("row".equalsIgnoreCase(base) && isSubFormAction())
        {
            checkField(field(analyser.getRowFormSymbol(), fieldCtx.getText()), Task.ASSIGNMENT, null, true, fieldCtx.getStart());
        }
        else if (vars.containsKey(base))
        {
            RecordVar var = vars.get(base);
            checkField(field(var.form(), fieldCtx.getText()), Task.UPDATE, null, var.subformRow(), fieldCtx.getStart());
            checkPageDataAccess("Update record", lhs.getStart());
            if (!var.subformRow())
            {
                checkIntegrationAccess(var.form(), "Update record", lhs.getStart());
            }
        }
    }

    private void checkInsert(InsertTaskContext ctx)
    {
        FormSymbol form = formNamed(ctx.fetchEndless());
        checkPageDataAccess("Add record", ctx.getStart());
        checkIntegrationAccess(form, "Add record", ctx.getStart());
        for (AddRecordTaskContext add : ctx.addRecordTask())
        {
            if (add.fetchEndless() != null && add.fetchEndless().memberIdentifier().isEmpty())
            {
                checkField(field(form, add.fetchEndless().getText()), Task.INSERT, null, false, add.getStart());
            }
        }
    }

    private void checkUpdateStatement(UpdateMultiColumnStatementContext ctx)
    {
        FormSymbol form = formNamed(ctx.fetchEndless());
        checkPageDataAccess("Update record", ctx.getStart());
        checkIntegrationAccess(form, "Update record", ctx.getStart());
        for (AddRecordTaskContext add : ctx.addRecordTask())
        {
            if (add.fetchEndless() != null && add.fetchEndless().memberIdentifier().isEmpty())
            {
                checkField(field(form, add.fetchEndless().getText()), Task.UPDATE, null, false, add.getStart());
            }
        }
    }

    private void checkDelete(DeleteStatementContext ctx)
    {
        checkPageDataAccess("Delete record", ctx.getStart());
        if (ctx.fetchDataSimple() != null)
        {
            checkIntegrationAccess(fetchedForm(ctx.fetchDataSimple()), "Delete record", ctx.getStart());
        }
    }

    private void checkSendmail(SendmailStatementContext ctx)
    {
        if (context == WorkflowType.PAGE_SCRIPT)
        {
            report(ctx.getStart(), "'Send mail' is not supported in " + PAGE_SCRIPT + ".");
        }

        if (appTable == null)
        {
            return;
        }
        Matcher m = ATTACHED_VIEW.matcher(ctx.getText());
        while (m.find())
        {
            FormSymbol form = appTable.getFormForView(m.group(1));
            if (form != null && form.isIntegration())
            {
                report(ctx.getStart(), "'" + m.group(1) + "' is an integration report, so attaching it in the "
                        + "'Send Mail' task isn't supported.");
            }
        }
    }

    private void checkFetch(FetchStatementContext ctx)
    {
        FetchDataContext fd = ctx.fetchData();
        FetchDataSimpleContext fds = fd != null ? fd.fetchDataSimple() : ctx.fetchDataSimple();
        if (fds == null)
        {
            return;
        }
        FormSymbol form = fetchedForm(fds);
        checkIntegrationAccess(form, "Fetch record", fds.getStart());
        if (fds.expression() != null)
        {
            checkCriteria(fds.expression(), form);
        }
        if (fd != null)
        {
            for (SortByExprContext sort : fd.sortByExpr())
            {
                if (sort.myFetchEndless() != null && sort.myFetchEndless().memberIdentifier().isEmpty())
                {
                    checkField(field(form, sort.myFetchEndless().getText()), Task.SORTBY, null, false, sort.getStart());
                }
            }
            if (ctx.functionCall() != null)
            {
                applyFetchFunction(form, fd.myFetchEndless(), ctx.functionCall().identifier().getText(),
                        ctx.functionCall().expression().isEmpty() ? null : ctx.functionCall().expression(0).getText(),
                        ctx.functionCall().getStart());
            }
        }
        else if (ctx.IDENTIFIER() != null)
        {

            applyFetchFunction(form, null, ctx.IDENTIFIER().getText(),
                    ctx.myFetchEndless() == null ? null : ctx.myFetchEndless().getText(), ctx.IDENTIFIER().getSymbol());
        }
    }

    private void applyFetchFunction(FormSymbol form, MyFetchEndlessContext fieldPart, String fnName,
            String firstArg, Token anchor)
    {
        String fn = fnName.toLowerCase(Locale.ROOT);
        if ("getall".equals(fn))
        {
            if (context == WorkflowType.BATCH)
            {
                report(anchor, "Fetching all values of a field is not supported in " + BATCH_WORKFLOW + ".");
            }
            if (fieldPart != null && fieldPart.memberIdentifier().isEmpty())
            {
                checkField(field(form, fieldPart.getText()), Task.GETALL, null, false, anchor);
            }
        }
        else if (fieldPart == null && AGGREGATES.contains(fn))
        {
            if (context == WorkflowType.BATCH && "distinct".equals(fn))
            {
                report(anchor, "Using aggregate functions on fetched records is not supported in " + BATCH_WORKFLOW + ".");
            }
            if (firstArg != null)
            {
                checkField(field(form, firstArg), Task.AGGREGATE, fn, false, anchor);
            }
        }
    }

    private void checkCriteria(ExpressionContext expr, FormSymbol form)
    {
        if (expr == null || form == null)
        {
            return;
        }
        if (expr.bracketExpression() != null)
        {
            checkCriteria(expr.bracketExpression().expression(), form);
            return;
        }
        if (expr.DOUBLE_AND_SYMBOL() != null || expr.DOUBLE_OR_SYMBOL() != null || expr.NOT_SYMBOL() != null)
        {
            for (ExpressionContext sub : expr.expression())
            {
                checkCriteria(sub, form);
            }
            return;
        }
        if (expr.expression().size() == 2 && expr.functionCall() == null)
        {
            MyFetchEndlessContext left = myFetchEndless(expr.expression(0));
            if (left != null && left.memberIdentifier().isEmpty())
            {
                checkField(field(form, left.getText()), Task.CRITERIA, null, false, left.getStart());
            }

            if (left != null && !left.memberIdentifier().isEmpty() && left.identifier() != null)
            {
                FieldSymbol base = field(form, left.identifier().getText());
                checkIntegrationSubFieldOf(base, left.memberIdentifier());
            }
        }
    }

    private void checkMethodCall(ExpressionContext receiver, FunctionCallContext call)
    {
        String fn = call.identifier().getText();

        FetchStatementContext fetch = fetchStatement(receiver);
        if (fetch != null && fetch.functionCall() == null && fetch.fetchData() != null)
        {
            applyFetchFunction(fetchedForm(fetch.fetchData().fetchDataSimple()), fetch.fetchData().myFetchEndless(), fn,
                    call.expression().isEmpty() ? null : call.expression(0).getText(), call.getStart());
            return;
        }
        if (context == WorkflowType.BATCH && "getall".equalsIgnoreCase(fn))
        {
            report(call.getStart(), "Fetching all values of a field is not supported in " + BATCH_WORKFLOW + ".");
        }
        MyFetchEndlessContext mfe = myFetchEndless(receiver);
        if (mfe != null && mfe.identifier() != null)
        {
            checkNamespacedUserFunction(mfe.identifier().getText(), mfe.memberIdentifier(), fn, call.getStart());
        }
    }

    private void checkFunctionCallStatement(FunctionCallStatementContext stmt)
    {
        if (stmt.fetchEndless() == null || stmt.functionCall() == null || stmt.fetchEndless().identifier() == null)
        {
            return;
        }
        checkNamespacedUserFunction(stmt.fetchEndless().identifier().getText(), stmt.fetchEndless().memberIdentifier(),
                stmt.functionCall().identifier().getText(), stmt.functionCall().getStart());
    }

    private void checkNamespacedUserFunction(String base, List<MemberIdentifierContext> members, String fn, Token anchor)
    {
        if (context != WorkflowType.PAGE_SCRIPT || appTable == null)
        {
            return;
        }
        String qualified;
        if ("thisapp".equalsIgnoreCase(base))
        {
            qualified = members.isEmpty() ? fn : members.get(members.size() - 1).getText() + "." + fn;
        }
        else
        {
            qualified = members.isEmpty() ? base + "." + fn : null;
        }
        if (qualified != null && appTable.getUserFunction(qualified) != null)
        {
            report(anchor, "Calling a custom function is not supported in " + PAGE_SCRIPT + ".");
        }
    }

    private void checkPlainFunctionCall(FunctionCallContext call)
    {
        String fn = call.identifier().getText();
        if (DEPRECATED_URL_FUNCTIONS.contains(fn.toLowerCase(Locale.ROOT)))
        {
            if (context == WorkflowType.PAGE_SCRIPT)
            {
                report(call.getStart(), "'" + fn + "' is not supported in " + PAGE_SCRIPT + ".");
            }
            else if (context == WorkflowType.BATCH)
            {
                report(call.getStart(), "'" + fn + "' is not supported in " + BATCH_WORKFLOW + ".");
            }
            return;
        }
        if (context == WorkflowType.PAGE_SCRIPT && appTable != null && appTable.getUserFunction(fn) != null)
        {
            report(call.getStart(), "Calling a custom function is not supported in " + PAGE_SCRIPT + ".");
        }
    }

    private static boolean isPlainCall(FunctionCallContext call)
    {
        ParseTree parent = call.getParent();
        if (parent instanceof ExpressionContext expr && !expr.expression().isEmpty())
        {
            return false;
        }
        if (parent instanceof FetchStatementContext)
        {
            return false;
        }
        return !(parent instanceof FunctionCallStatementContext stmt && stmt.fetchEndless() != null);
    }

    private void checkIntegrationAccess(FormSymbol form, String task, Token anchor)
    {
        if (form != null && form.isIntegration())
        {
            report(anchor, "Data access tasks like '" + task + "' aren't supported for '" + INTEGRATION_FORMS + "'.");
        }
    }

    private void checkIntegrationSubField(String base, List<MemberIdentifierContext> members)
    {
        if (base == null || members.size() < 2)
        {
            return;
        }
        FormSymbol form = formOfBase(base);
        checkIntegrationSubFieldOf(field(form, members.get(0).getText()), members.subList(1, members.size()));
    }

    private void checkIntegrationSubFieldOf(FieldSymbol integrationField, List<MemberIdentifierContext> subFields)
    {
        if (integrationField == null || subFields.isEmpty()
                || !"integration".equalsIgnoreCase(integrationField.getFieldType()))
        {
            return;
        }
        MemberIdentifierContext sub = subFields.get(0);
        String name = sub.getText();
        if (ExpressionValidator.isCreatorSystemField(name) && !"ID".equalsIgnoreCase(name))
        {
            report(sub.getStart(), "System fields like '" + name
                    + "' are not supported as subfields of an integration field.");
        }
    }

    private void checkPageDataAccess(String task, Token anchor)
    {
        if (context == WorkflowType.PAGE_SCRIPT)
        {
            report(anchor, "'" + task + "' is not supported in " + PAGE_SCRIPT + ".");
        }
        else if (analyser.isPageClientScript())
        {
            report(anchor, "'" + task + "' is not supported in " + PAGE_CLIENT_SCRIPT + ".");
        }
    }

    private void checkField(FieldSymbol field, Task task, String aggregate, boolean isSubForm, Token anchor)
    {
        if (field == null || anchor == null)
        {
            return;
        }
        String name = field.getLinkName();
        if (field.isMultiLineFormula())
        {
            switch (task)
            {
                case AGGREGATE:
                    report(anchor, "You cannot fetch data from this formula field in an aggregate function.");
                    return;
                case SORTBY:
                    report(anchor, "You cannot use '" + name + "' as sorting field in fetch record task.");
                    return;
                case CRITERIA:
                    report(anchor, "You cannot fetch data from this formula field in an all filter criteria.");
                    return;
                case GETALL:
                    report(anchor, "You cannot fetch data from this formula field in a getall function.");
                    return;
                default:
                    break;
            }
        }
        if (field.isBarcodeField())
        {
            switch (task)
            {
                case AGGREGATE:
                    if (!("count".equals(aggregate) && !field.isTextDisplay()))
                    {
                        report(anchor, "'" + aggregate.toUpperCase(Locale.ROOT)
                                + "' function cannot be applied on a QR/Barcode field. Supported aggregate function: count.");
                    }
                    return;
                case SORTBY:
                    if (field.isTextDisplay())
                    {
                        report(anchor, "fetched records cannot be sorted based on a " + name + " field");
                    }
                    return;
                case CRITERIA:
                    if (field.isTextDisplay())
                    {
                        report(anchor, name + " field cannot be used in data access criteria");
                    }
                    return;
                case GETALL:
                    report(anchor, "'GETALL' function cannot be applied on a QR/Barcode field. Supported aggregate function: count.");
                    return;
                case ASSIGNMENT:
                case INSERT:
                case UPDATE:
                    report(anchor, "QR/Barcode field '" + name + "' cannot be updated");
                    return;
                default:
                    return;
            }
        }
        if (field.isMultiFileField())
        {
            String kind = field.isMultiImageField() ? "multi-image" : "multi-file";
            String kindTitle = field.isMultiImageField() ? "Multi Image" : "Multi File";
            switch (task)
            {
                case AGGREGATE:
                    if (!"count".equals(aggregate))
                    {
                        report(anchor, "Aggregate functions like " + aggregate.toUpperCase(Locale.ROOT)
                                + ", except 'count,' cannot be used for " + kind + " upload field.");
                    }
                    return;
                case GETALL:
                    report(anchor, "Aggregate functions like GETALL, except 'count,' cannot be used for " + kind + " upload field.");
                    return;
                case SORTBY:
                    report(anchor, "fetched records cannot be sorted based on a " + name + " field");
                    return;
                case ASSIGNMENT:
                    if (isClientWorkflow())
                    {
                        report(anchor, isSubForm
                                ? subformFileMessage(kindTitle, name)
                                : "Assignment statements cannot be used for " + kind + " upload field '" + name
                                        + "' in on load, on user input and subform row workflows.");
                    }
                    return;
                case UPDATE:
                    if (isSubForm)
                    {
                        report(anchor, subformFileMessage(kindTitle, name));
                    }
                    return;
                default:
                    return;
            }
        }
    }

    private static String subformFileMessage(String kindTitle, String name)
    {
        return "Adding or updating files in the " + kindTitle + " upload field " + name
                + " within a subform using workflows is not supported.";
    }

    private boolean isClientWorkflow()
    {
        WorkflowType type = analyser.getWorkflowType();
        return type == WorkflowType.ON_LOAD || type == WorkflowType.ON_CHANGE || isSubFormAction();
    }

    private boolean isSubFormAction()
    {
        WorkflowType type = analyser.getWorkflowType();
        return type != null && type.isSubFormAction();
    }

    private static FieldSymbol field(FormSymbol form, String name)
    {
        return form == null || name == null ? null : form.getField(name);
    }

    private FormSymbol formNamed(FetchEndlessContext ctx)
    {
        if (ctx == null || appTable == null || !ctx.memberIdentifier().isEmpty())
        {
            return null;
        }
        return appTable.getForm(ctx.getText());
    }

    private FormSymbol fetchedForm(FetchDataSimpleContext fds)
    {
        if (fds == null || fds.myFetchEndless() == null || appTable == null
                || !fds.myFetchEndless().memberIdentifier().isEmpty())
        {
            return null;
        }
        return appTable.getForm(fds.myFetchEndless().getText());
    }

    private static FetchDataSimpleContext plainFetch(ExpressionContext expr)
    {
        FetchStatementContext fetch = fetchStatement(expr);
        if (fetch == null || fetch.functionCall() != null || fetch.fetchData() == null)
        {
            return null;
        }
        FetchDataContext fd = fetch.fetchData();
        return fd.myFetchEndless() == null ? fd.fetchDataSimple() : null;
    }

    private static FetchStatementContext fetchStatement(ExpressionContext expr)
    {
        CallOrAccessContext ca = expr == null ? null : expr.callOrAccess();
        return ca == null ? null : ca.fetchStatement();
    }

    private static MyFetchEndlessContext myFetchEndless(ExpressionContext expr)
    {
        CallOrAccessContext ca = expr == null ? null : expr.callOrAccess();
        return ca == null ? null : ca.myFetchEndless();
    }

    private void report(Token anchor, String message)
    {
        int line = anchor.getLine() - 1;
        int col  = anchor.getCharPositionInLine();
        Diagnostic d = new Diagnostic(
                new Range(new Position(line, col), new Position(line, col + Math.max(1, anchor.getText().length()))),
                message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
        analyser.addDiagnostic(d);
    }
}
