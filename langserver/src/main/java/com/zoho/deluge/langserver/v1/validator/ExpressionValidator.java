package com.zoho.deluge.langserver.v1.validator;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.tree.ParseTree;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.DiagnosticTag;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.DelugeConstant;
import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.v1.compiler.DelugeFunction;
import com.zoho.deluge.langserver.v1.compiler.DelugeFunctionArg;
import com.zoho.deluge.langserver.v1.compiler.DelugePackagedFunctionNode;
import com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.CollectionExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.BracketExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.AddRecordTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.DeleteStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FetchDataContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FetchDataSimpleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FetchEndlessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FetchStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FtpAssignmentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FtpConnectionAssignmentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FtpTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FunctionCallContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FunctionCallStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InsertTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InsertTaskStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ConnectionExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InvokeapiAssignmentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InvokeapiStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InvokeapiTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ZiaAssignmentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ZiaTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InvokeurlAssignmentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InvokeurlConnectionAssignmentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InvokeurlStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InvokeurlTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.MemberIdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.CallOrAccessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.MyFetchEndlessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SftpAssignmentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SftpTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SortByExprContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.UpdateMultiColumnStatementContext;

public class ExpressionValidator {

    private ExpressionValidator() {
        throw new IllegalStateException("Utility class");
    }

    static MyFetchEndlessContext exprMfe(ExpressionContext expr) {
        if (expr == null){ return null;}
        CallOrAccessContext coa = expr.callOrAccess();
        return coa != null ? coa.myFetchEndless() : null;
    }

    static MyFetchEndlessContext childMfe(org.antlr.v4.runtime.tree.ParseTree child) {
        if (child instanceof CallOrAccessContext) {
            return ((CallOrAccessContext) child).myFetchEndless();
        }
        return null;
    }

    static com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.NfsFunctionCallContext exprNfsCall(ExpressionContext expr) {
        if (expr == null) {return null;}
        CallOrAccessContext coa = expr.callOrAccess();
        return coa != null ? coa.nfsFunctionCall() : null;
    }

    public static final List<String> CREATOR_SYSTEM_FIELD_NAMES = List.of(
            "ID", "Added_User", "Added_Time", "Modified_User", "Modified_Time",
            "Added_User_IP_Address", "Modified_User_IP_Address",
            "Added_Location", "Modified_Location",
            "Added_User_ID", "Modified_User_ID",
            "Record_Status"
    );

    static final Set<String> CREATOR_SYSTEM_FIELDS = CREATOR_SYSTEM_FIELD_NAMES.stream()
            .map(String::toLowerCase)
            .collect(java.util.stream.Collectors.toUnmodifiableSet());

    private static final Set<String> FETCH_AGGREGATE_FUNCTIONS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "sum", "avg", "average", "max", "min", "count",
                    "maximum", "minimum", "median", "distinct"
            )));

    private static final Map<String, DataType> ORG_FUNCTION_RETURN_TYPES;
    static {
        Map<String, DataType> m = new HashMap<>();
        m.put("THISAPP.PERMISSIONS.ADMINUSERNAMES",      DataType.LIST);
        m.put("THISAPP.PERMISSIONS.ADMINEMAILIDS",       DataType.LIST);
        m.put("THISAPP.PERMISSIONS.LOGINUSERNAME",       DataType.STRING);
        m.put("THISAPP.PERMISSIONS.LOGINUSEREMAILID",    DataType.STRING);
        m.put("THISAPP.PERMISSIONS.LOGINUSERROLE",       DataType.STRING);
        m.put("THISAPP.PERMISSIONS.LOGINUSERPROFILE",    DataType.STRING);
        m.put("THISAPP.PERMISSIONS.ISUSERINROLE",        DataType.BOOLEAN);
        m.put("THISAPP.PERMISSIONS.ISUSERINPROFILE",     DataType.BOOLEAN);
        m.put("THISAPP.PERMISSIONS.ROLEFORUSER",         DataType.STRING);
        m.put("THISAPP.PERMISSIONS.PROFILEFORUSER",      DataType.STRING);
        m.put("THISAPP.PERMISSIONS.USERS",               DataType.LIST);
        m.put("THISAPP.PERMISSIONS.ROLES",               DataType.LIST);
        m.put("THISAPP.PERMISSIONS.PROFILES",            DataType.LIST);
        m.put("THISAPP.PERMISSIONS.USEREMAILIDS",        DataType.LIST);
        m.put("THISAPP.PERMISSIONS.ASSIGNUSERINPROFILE", DataType.MAP);
        m.put("THISAPP.PERMISSIONS.DELETEUSER",          DataType.MAP);
        m.put("THISAPP.PERMISSIONS.CHANGEUSERSSTATUS",   DataType.MAP);

        m.put("THISAPP.PORTAL.ADMINEMAILIDS",            DataType.LIST);
        m.put("THISAPP.PORTAL.ADMINUSERNAMES",           DataType.LIST);
        m.put("THISAPP.PORTAL.ASSIGNUSERINPROFILE",      DataType.MAP);
        m.put("THISAPP.PORTAL.DELETEUSER",               DataType.MAP);
        m.put("THISAPP.PORTAL.DOMAIN",                   DataType.STRING);
        m.put("THISAPP.PORTAL.ISUSERINPROFILE",          DataType.BOOLEAN);
        m.put("THISAPP.PORTAL.LOGINUSEREMAILID",         DataType.STRING);
        m.put("THISAPP.PORTAL.LOGINUSERNAME",            DataType.STRING);
        m.put("THISAPP.PORTAL.LOGINUSERPROFILE",         DataType.STRING);
        m.put("THISAPP.PORTAL.PROFILEFORUSER",           DataType.STRING);
        m.put("THISAPP.PORTAL.PROFILES",                 DataType.LIST);
        m.put("THISAPP.PORTAL.STATUS",                   DataType.STRING);
        m.put("THISAPP.PORTAL.USEREMAILIDS",             DataType.LIST);
        m.put("THISAPP.PORTAL.USERS",                    DataType.LIST);

        m.put("THISAPP.BLUEPRINT.CHANGESTAGE",           DataType.MAP);
        m.put("THISAPP.BLUEPRINT.EXECUTETRANSITION",     DataType.MAP);
        ORG_FUNCTION_RETURN_TYPES = Collections.unmodifiableMap(m);
    }

    public static boolean isCreatorSystemField(String name) {
        return name != null && CREATOR_SYSTEM_FIELDS.contains(name.toLowerCase());
    }

    public static DataType getSystemFieldDataType(String name) {
        if (name == null) {
            return DataType.OBJECT;
        }
        switch (name.toLowerCase()) {
            case "id":
            case "added_user_id":
            case "modified_user_id":
                return DataType.NUMBER;
            case "added_time":
            case "modified_time":
                return DataType.TIMESTAMP;
            default:
                return DataType.STRING;
        }
    }

    public static DataType getFormFieldDataType(FieldSymbol fieldSym) {
        if (fieldSym == null) {
            return DataType.OBJECT;
        }

        if (fieldSym.isLookup()) {
            String ft = fieldSym.getFieldType();
            if (ft != null) {
                switch (ft.toLowerCase()) {
                    case "list":
                    case "checkboxes":
                    case "multiselect":
                        return DataType.LIST;
                    default:
                        break;
                }
            }
            return DataType.NVIEW;
        }

        if (fieldSym.isFormulaField()) {
            DataType resolved = fieldSym.getFormulaResolvedDataType();
            return (resolved != null) ? resolved : DataType.OBJECT;
        }
        String ft = fieldSym.getFieldType();
        if (ft == null) {
            return DataType.OBJECT;
        }
        String ftLower = ft.toLowerCase();

        if (com.zoho.deluge.langserver.v1.compiler.form.FormFieldValidation.isCurrencyFieldType(ftLower)) {
            return DataType.DECIMAL;
        }
        switch (ftLower) {

            case "number":
            case "integer":
            case "autonumber":
                return DataType.NUMBER;

            case "decimal":
            case "float":
            case "currency":
            case "percentage":
            case "fromto":
                return DataType.DECIMAL;

            case "date":
            case "datetime":
                return DataType.TIMESTAMP;

            case "time":
                return DataType.TIME;

            case "name":
            case "address":
                return DataType.COMPOSITE;

            case "checkbox":
            case "decisionbox":
                return DataType.BOOLEAN;

            case "list":
            case "checkboxes":
            case "multiselect":
                return DataType.LIST;

            case "grid":
                return DataType.NVIEW;

            default:
                return DataType.STRING;
        }
    }

    private static final Map<String, DataType> EXCEPTION_ATTRIBUTES = Map.of(
            "message", DataType.STRING, "lineNo", DataType.NUMBER,
            "type", DataType.STRING, "data", DataType.OBJECT);

    private static final String EXCEPTION_ATTRIBUTE_LIST = "[lineNo, data, message, type]";

    private static DataType validateExceptionMember(MyFetchEndlessContext mfe, DelugeScriptAnalyser scriptAnalyser)
    {
        MemberIdentifierContext attr = mfe.memberIdentifier(0);
        DataType type = EXCEPTION_ATTRIBUTES.get(attr.getText());
        if (type == null)
        {
            reportExceptionMember(attr, "The " + attr.getText()
                    + " attribute does not exist. The supported attributes are " + EXCEPTION_ATTRIBUTE_LIST,
                    scriptAnalyser);
            return DataType.OBJECT;
        }
        if (mfe.memberIdentifier().size() > 1)
        {
            reportExceptionMember(mfe.memberIdentifier(1),
                    "Incorrect syntax. No attribute can be applied on " + attr.getText(), scriptAnalyser);
            return DataType.OBJECT;
        }
        return type;
    }

    private static void reportExceptionMember(MemberIdentifierContext member, String message,
            DelugeScriptAnalyser scriptAnalyser)
    {
        int line = member.getStart().getLine() - 1;
        int col  = member.getStart().getCharPositionInLine();
        Diagnostic d = new Diagnostic(
                new Range(new Position(line, col), new Position(line, col + member.getText().length())), message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
        scriptAnalyser.addDiagnostic(d);
    }

    private static final Set<String> STRING_FALLBACK_FUNCTIONS = Set.of("get");

    private static boolean isStringFallbackFunction(String methodName) {
        return methodName != null && STRING_FALLBACK_FUNCTIONS.contains(methodName.toLowerCase());
    }

    private static boolean isFetchAggregateFunction(String name) {
        return name != null && FETCH_AGGREGATE_FUNCTIONS.contains(name.toLowerCase());
    }

    private static final Map<String, String> UNSUPPORTED_AGGREGATE_ALIASES = Map.of(
            "max", "maximum", "min", "minimum", "average", "avg");

    private static boolean reportUnsupportedAggregateAlias(FunctionCallContext fnCall,
            DelugeScriptAnalyser scriptAnalyser)
    {
        return reportUnsupportedAggregateAlias(fnCall.identifier().getStart(), scriptAnalyser);
    }

    private static boolean reportUnsupportedAggregateAlias(org.antlr.v4.runtime.Token nameTok,
            DelugeScriptAnalyser scriptAnalyser)
    {
        String name = nameTok.getText();
        String supported = UNSUPPORTED_AGGREGATE_ALIASES.get(name.toLowerCase());
        if (supported == null)
        {
            return false;
        }
        int sl = nameTok.getLine() - 1;
        int sc = nameTok.getCharPositionInLine();
        Diagnostic d = new Diagnostic(new Range(new Position(sl, sc), new Position(sl, sc + name.length())),
                "Not able to find '" + name + "' function on fetched records. Use " + supported + "(Field)");
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.INVALID_METHOD_OR_CONSTANT.code());
        scriptAnalyser.addDiagnostic(d);
        return true;
    }

    public static DataType validate(ExpressionContext ctx, DelugeScriptAnalyser scriptAnalyser)
    {
        if (ctx.children == null)
        {
            return DataType.OBJECT;
        }

        if (ctx.children.size() == 1)
        {
            return validateSingleChild(ctx, scriptAnalyser);
        }

        if (DelugeFunction.getDelugeConstants().containsKey(ctx.getText().toLowerCase()))
        {
            return DelugeFunction.getDelugeConstants().get(ctx.getText().toLowerCase()).getDataType();
        }

        String[] zohoPath = ctx.getText().split("\\.");
        if (ctx.DOT_SYMBOL() != null && ctx.functionCall() == null && zohoPath.length == 3
                && "zoho".equalsIgnoreCase(zohoPath[0])
                && DelugeFunction.hasSystemSubVariables(zohoPath[1]))
        {
            reportInvalidSystemSubVariable(ctx, scriptAnalyser);
            return DataType.OBJECT;
        }

        if (ctx.DOT_SYMBOL() != null)
        {
            return validateDotExpression(ctx, scriptAnalyser);
        }

        List<ExpressionContext> subs = ctx.expression();
        List<DataType> subTypes = new ArrayList<>(subs.size());
        for (ExpressionContext subExpr : subs)
        {
            subTypes.add(scriptAnalyser.visitExpression(subExpr));
        }
        return inferBinaryExpressionType(ctx, subs, subTypes, scriptAnalyser);
    }

    private static DataType inferBinaryExpressionType(ExpressionContext ctx,
            List<ExpressionContext> subs, List<DataType> subTypes,
            DelugeScriptAnalyser scriptAnalyser)
    {

        if (ctx.DOUBLE_AND_SYMBOL() != null
                || ctx.DOUBLE_OR_SYMBOL() != null
                || ctx.NOT_SYMBOL() != null)
        {
            return DataType.BOOLEAN;
        }

        if (ctx.DOUBLE_EQUALS_SYMBOL()        != null
                || ctx.NOT_EQUALS_SYMBOL()           != null
                || ctx.GREATER_THAN_SYMBOL()         != null
                || ctx.GREATER_THAN_EQUALS_SYMBOL()  != null
                || ctx.LESSER_THAN_SYMBOL()          != null
                || ctx.LESSER_THAN_EQUALS_SYMBOL()   != null
                || ctx.IS()                          != null
                || ctx.IS_NOT()                      != null
                || ctx.IN()                          != null
                || ctx.NOT_IN()                      != null)
        {
            validateComparisonTypes(ctx, subTypes, scriptAnalyser);
            return DataType.BOOLEAN;
        }

        boolean isAdd = ctx.ADDITION_SYMBOL()       != null;
        boolean isSub = ctx.SUBTRACTION_SYMBOL()    != null;
        boolean isMul = ctx.MULTIPLICATION_SYMBOL() != null;
        boolean isDiv = ctx.DIVISION_SYMBOL()       != null;
        boolean isMod = ctx.MODULO_SYMBOL()         != null;

        if (isAdd || isSub || isMul || isDiv || isMod)
        {

            if (isSub && subs.isEmpty())
            {
                return ctx.DECIMAL_NUMBER_CONSTANT() != null ? DataType.DECIMAL : DataType.NUMBER;
            }

            if (subs.size() == 1)
            {
                DataType t = subTypes.get(0);
                if (t == DataType.NUMBER || t == DataType.DECIMAL)
                {
                    return t;
                }
                return DataType.OBJECT;
            }

            if (subs.size() == 2)
            {
                return inferBinaryArithmeticType(ctx, subTypes, isAdd, isSub, isMul, isDiv, scriptAnalyser);
            }
        }

        return DataType.OBJECT;
    }

    private static DataType inferBinaryArithmeticType(ExpressionContext ctx,
            List<DataType> subTypes, boolean isAdd, boolean isSub, boolean isMul, boolean isDiv,
            DelugeScriptAnalyser scriptAnalyser)
    {
        DataType leftType  = subTypes.get(0);
        DataType rightType = subTypes.get(1);

        if (leftType  == DataType.OBJECT || leftType  == DataType.NULL || leftType  == DataType.NVIEW
                || rightType == DataType.OBJECT || rightType == DataType.NULL || rightType == DataType.NVIEW)
        {
            return DataType.OBJECT;
        }

        if (leftType == DataType.TIME || rightType == DataType.TIME)
        {
            emitArithmeticDiagnostic(ctx,
                    "Arithmetic operations are not supported on time fields",
                    scriptAnalyser);
            return DataType.OBJECT;
        }

        boolean leftTimestamp = leftType  == DataType.TIMESTAMP || leftType  == DataType.DATE;
        boolean rightTimestamp = rightType == DataType.TIMESTAMP || rightType == DataType.DATE;
        boolean leftNumeric   = leftType  == DataType.NUMBER    || leftType  == DataType.DECIMAL;
        boolean rightNumeric  = rightType == DataType.NUMBER    || rightType == DataType.DECIMAL;

        if (leftType == DataType.STRING || rightType == DataType.STRING)
        {
            if (isAdd) { return DataType.STRING; }
            String opr = isSub ? "-" : isMul ? "*" : isDiv ? "/" : "%";
            DataType other = (leftType == DataType.STRING) ? rightType : leftType;
            emitArithmeticDiagnostic(ctx,
                    "Operator '" + opr + "' cannot be applied between string and "
                            + dataTypeDisplayName(other, null),
                    scriptAnalyser);
            return DataType.OBJECT;
        }

        if (leftTimestamp && rightTimestamp)
        {

            return isSub ? DataType.NUMBER : DataType.TIMESTAMP;
        }
        if ((leftTimestamp && rightNumeric) || (leftNumeric && rightTimestamp))
        {

            if (isMul || isDiv) { return DataType.NUMBER; }

            String opr = isAdd ? "+" : isSub ? "-" : "%";
            String tsName = leftTimestamp ? dataTypeDisplayName(leftType, null) : dataTypeDisplayName(rightType, null);
            emitArithmeticDiagnostic(ctx,
                    "Operator '" + opr + "' cannot be applied between " + tsName
                            + " and number. Use date methods such as .subDays() or .addDays() instead.",
                    scriptAnalyser);
            return DataType.OBJECT;
        }

        if (leftNumeric && rightNumeric)
        {
            if (leftType == DataType.DECIMAL || rightType == DataType.DECIMAL || isDiv)
            {
                return DataType.DECIMAL;
            }
            return DataType.NUMBER;
        }

        String opr = isAdd ? "+" : isSub ? "-" : isMul ? "*" : isDiv ? "/" : "%";
        emitArithmeticDiagnostic(ctx,
                "Operator '" + opr + "' cannot be applied between "
                        + dataTypeDisplayName(leftType, null) + " and " + dataTypeDisplayName(rightType, null),
                scriptAnalyser);
        return DataType.OBJECT;
    }

    private static void emitArithmeticDiagnostic(ExpressionContext ctx, String message,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (ctx == null || ctx.getStart() == null) { return; }
        int startLine = ctx.getStart().getLine() - 1;
        int startCol  = ctx.getStart().getCharPositionInLine();
        int endLine   = ctx.getStop() != null ? ctx.getStop().getLine() - 1 : startLine;
        int endCol    = ctx.getStop() != null
                ? ctx.getStop().getCharPositionInLine() + ctx.getStop().getText().length()
                : startCol + ctx.getStart().getText().length();
        Diagnostic d  = new Diagnostic(
                new Range(new Position(startLine, startCol), new Position(endLine, endCol)),
                message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.ARITHMETIC_OPERAND_INVALID.code());
        scriptAnalyser.addDiagnostic(d);
    }

    private static void validateComparisonTypes(ExpressionContext ctx,
            List<DataType> subTypes, DelugeScriptAnalyser scriptAnalyser)
    {
        if (subTypes.size() < 2) { return; }
        if (endsWithLowPrecedenceChain(ctx.expression(0))) { return; }

        DataType leftType  = subTypes.get(0);
        DataType rightType = subTypes.get(1);

        boolean isRelational = ctx.GREATER_THAN_SYMBOL()         != null
                || ctx.GREATER_THAN_EQUALS_SYMBOL()              != null
                || ctx.LESSER_THAN_SYMBOL()                      != null
                || ctx.LESSER_THAN_EQUALS_SYMBOL()               != null;

        String oprText = ctx.DOUBLE_EQUALS_SYMBOL()      != null ? "=="
                : ctx.NOT_EQUALS_SYMBOL()                != null ? "!="
                : ctx.GREATER_THAN_SYMBOL()              != null ? ">"
                : ctx.GREATER_THAN_EQUALS_SYMBOL()       != null ? ">="
                : ctx.LESSER_THAN_SYMBOL()               != null ? "<"
                : ctx.LESSER_THAN_EQUALS_SYMBOL()        != null ? "<="
                : ctx.IS()                               != null ? "IS"
                : ctx.IS_NOT()                           != null ? "IS NOT"
                : ctx.IN()                               != null ? "IN"
                : ctx.NOT_IN()                           != null ? "NOT IN"
                : "?";

        if (isRelational
                && (leftType == DataType.STRING || leftType == DataType.BOOLEAN))
        {
            emitComparisonDiagnostic(ctx,
                    "Operator '" + oprText + "' cannot be applied to "
                            + leftType.name().toLowerCase() + " fields",
                    scriptAnalyser);
            return;
        }

        FieldSymbol leftField = resolveLeftOperandField(ctx.expression(0), scriptAnalyser);
        if (leftField != null)
        {

            if (leftField.isEncryptedField() && scriptAnalyser.isInCriteria())
            {
                boolean allowed = ctx.DOUBLE_EQUALS_SYMBOL() != null
                        || ctx.NOT_EQUALS_SYMBOL()           != null
                        || ctx.IS()                          != null
                        || ctx.IS_NOT()                      != null;
                if (!allowed)
                {
                    emitComparisonDiagnostic(ctx,
                            "Encrypted field '" + leftField.getLinkName()
                                    + "': only == and != operators are allowed",
                            scriptAnalyser);
                    return;
                }
            }

            if (isRelational && leftField.isARField())
            {
                emitComparisonDiagnostic(ctx,
                        "AR field '" + leftField.getLinkName()
                                + "': operator '" + oprText + "' is not allowed",
                        scriptAnalyser);
                return;
            }

            if (leftField.isBlueprintField())
            {
                boolean allowed = ctx.DOUBLE_EQUALS_SYMBOL() != null
                        || ctx.NOT_EQUALS_SYMBOL()           != null
                        || ctx.IN()                          != null
                        || ctx.NOT_IN()                      != null
                        || ctx.IS()                          != null
                        || ctx.IS_NOT()                      != null;
                if (!allowed)
                {
                    emitComparisonDiagnostic(ctx,
                            "Blueprint field '" + leftField.getLinkName()
                                    + "': only ==, !=, IN, NOT IN, IS, and IS NOT operators are allowed",
                            scriptAnalyser);
                    return;
                }
            }

            if(leftField.isMultiFileField() && scriptAnalyser.isInCriteria())
            {
                boolean allowed  =
                        ctx.IS()                          != null
                        || ctx.IS_NOT()                      != null;
                if (!allowed)
                {
                    emitComparisonDiagnostic(ctx,
                            "Multi File field '" + leftField.getLinkName()
                                    + "': isEmpty and Is and Is NOT operators are allowed",
                            scriptAnalyser);
                    return;
                }
            }

            if (leftField.isCompositeField()
                    && rightType != DataType.NULL && rightType != DataType.OBJECT
                    && leftType  != rightType)
            {
                emitComparisonDiagnostic(ctx,
                        "Composite field '" + leftField.getLinkName()
                                + "' (" + leftField.getFieldType() + ") cannot be compared to "
                                + dataTypeDisplayName(rightType, null)
                                + ". Use sub-fields (e.g. " + leftField.getLinkName() + ".first_name) instead.",
                        scriptAnalyser);
                return;
            }
        }

        if (ctx.IS() != null || ctx.IS_NOT() != null)
        {
            return;
        }

        boolean comparison = leftType == DataType.OBJECT || leftType == DataType.NULL
                || rightType == DataType.OBJECT || rightType == DataType.NULL;
        if (ctx.IN() != null || ctx.NOT_IN() != null)
        {
            if (comparison)
            {
                return;
            }
            if (leftType == DataType.LIST || rightType == DataType.LIST)
            {
                return;
            }

            if (leftType == DataType.NVIEW || rightType == DataType.NVIEW)
            {
                return;
            }
            String operatorText = ctx.IN() != null ? "in" : "not in";
            if (rightType == DataType.COLLECTION && leftType != DataType.MAP && leftType!= DataType.STRING)
            {
                emitComparisonDiagnostic(ctx,
                        "In Criteria left expression is of type " + leftType.name()
                                + " and right expression is of type COLLECTION and the operator "
                                + operatorText + " is not valid in criteria",
                        scriptAnalyser);
            }
            else if (leftType == DataType.COLLECTION && rightType != DataType.MAP)
            {
                emitComparisonDiagnostic(ctx,
                        "In Criteria left expression is of type COLLECTION"
                                + " and right expression is of type " + rightType.name()
                                + " and the operator " + operatorText + " is not valid in criteria",
                        scriptAnalyser);
            }
            return;
        }

        if (comparison)
        {
            return;
        }

        boolean leftNumeric  = leftType  == DataType.NUMBER || leftType  == DataType.DECIMAL;
        boolean rightNumeric = rightType == DataType.NUMBER || rightType == DataType.DECIMAL;
        if (leftNumeric && rightNumeric) { return; }

        boolean leftDate  = leftType  == DataType.DATE || leftType  == DataType.TIMESTAMP;
        boolean rightDate = rightType == DataType.DATE || rightType == DataType.TIMESTAMP;
        if (leftDate && rightType == DataType.STRING)
        {
            String constant = stringConstantValue(ctx.expression(1));
            if (constant != null && constant.isBlank())
            {
                emitComparisonDiagnostic(ctx,
                        "Please specify a valid date value in application date format",
                        scriptAnalyser);
            }
            return;
        }
        if (leftDate && rightDate)
        {
            return;
        }

        boolean leftTime  = leftType  == DataType.TIME;
        boolean rightTime = rightType == DataType.TIME;
        if ((leftTime || rightTime)
                && (leftTime  || leftType  == DataType.STRING || leftDate)
                && (rightTime || rightType == DataType.STRING || rightDate))
        {
            return;
        }

        if ((leftType == DataType.NVIEW && rightNumeric)
                || (rightType == DataType.NVIEW && leftNumeric))
        {
            return;
        }

        if ((ctx.DOUBLE_EQUALS_SYMBOL() != null || ctx.NOT_EQUALS_SYMBOL() != null)
                && (leftType == DataType.LIST || rightType == DataType.LIST
                        || leftType == DataType.COLLECTION || rightType == DataType.COLLECTION))
        {
            return;
        }
        if (leftType != rightType)
        {

            emitComparisonDiagnostic(ctx,
                    "In Criteria left expression is of type " + criteriaTypeText(leftType)
                            + " and right expression is of type " + criteriaTypeText(rightType)
                            + " and the operator " + oprText + " is not valid",
                    scriptAnalyser);
        }
    }

    private static String criteriaTypeText(DataType type)
    {
        switch (type)
        {
            case NUMBER:
            case NVIEW:
                return "NUMBER";
            case STRING:
                return "TEXT";
            case DATE:
            case TIMESTAMP:
                return "DATE-TIME";
            case BOOLEAN:
                return "TRUE/FALSE";
            case MAP:
                return "KEY-VALUE";
            default:
                return type.name();
        }
    }

    private static String stringConstantValue(ExpressionContext expr)
    {
        if (expr == null || expr.constantExpression() == null)
        {
            return null;
        }
        int tokenType = expr.constantExpression().getStart().getType();
        if (tokenType != com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.DOUBLE_QOUTE_CONSTANT
                && tokenType != com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SINGLE_QOUTE_CONSTANT)
        {
            return null;
        }
        String text = expr.constantExpression().getText();
        return text.length() >= 2 ? text.substring(1, text.length() - 1) : text;
    }

    private static FieldSymbol resolveLeftOperandField(ExpressionContext leftExpr,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (leftExpr == null) { return null; }

        if (exprMfe(leftExpr) != null)
        {
            MyFetchEndlessContext mfe = exprMfe(leftExpr);

            if (isInputFieldFetchEndless(mfe) && scriptAnalyser.getWorkflowFormSymbol() != null)
            {
                return scriptAnalyser.lookupField(scriptAnalyser.getWorkflowFormSymbol(),
                        mfe.memberIdentifier(0).getText());
            }

            if (mfe.identifier() != null && mfe.memberIdentifier().isEmpty()
                    && scriptAnalyser.getFormSymbol() != null)
            {
                return scriptAnalyser.lookupField(scriptAnalyser.getFormSymbol(), mfe.identifier().getText());
            }
        }

        if (leftExpr.children != null && leftExpr.children.size() == 1
                && leftExpr.children.get(0) instanceof IdentifierContext
                && scriptAnalyser.getFormSymbol() != null)
        {
            return scriptAnalyser.lookupField(scriptAnalyser.getFormSymbol(), leftExpr.children.get(0).getText());
        }

        return null;
    }

    private static void emitComparisonDiagnostic(ExpressionContext ctx, String message,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (ctx == null || ctx.getStart() == null) { return; }
        int startLine = ctx.getStart().getLine() - 1;
        int startCol  = ctx.getStart().getCharPositionInLine();
        int endLine   = ctx.getStop() != null ? ctx.getStop().getLine() - 1 : startLine;
        int endCol    = ctx.getStop() != null
                ? ctx.getStop().getCharPositionInLine() + ctx.getStop().getText().length()
                : startCol + ctx.getStart().getText().length();
        Diagnostic d  = new Diagnostic(
                new Range(new Position(startLine, startCol), new Position(endLine, endCol)),
                message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.COMPARISON_TYPE_MISMATCH.code());
        scriptAnalyser.addDiagnostic(d);
    }

    private static DataType validateSingleChild(ExpressionContext ctx,
            DelugeScriptAnalyser scriptAnalyser)
    {
        ParseTree child = ctx.children.get(0);
        String name     = child.getText();

        if (DelugeFunction.getDelugeConstants().containsKey(name.toLowerCase()))
        {
            return DelugeFunction.getDelugeConstants().get(name.toLowerCase()).getDataType();
        }

        if (exprMfe(ctx) != null)
        {
            MyFetchEndlessContext mfe = exprMfe(ctx);

            if (mfe.identifier() != null
                    && "zoho".equalsIgnoreCase(mfe.identifier().getText())
                    && mfe.memberIdentifier().size() > 1
                    && DelugeFunction.hasSystemSubVariables(mfe.memberIdentifier().getFirst().getText()))
            {
                reportInvalidSystemSubVariable(mfe, scriptAnalyser);
                return DataType.OBJECT;
            }
            if (mfe.identifier() != null
                    && "zoho".equalsIgnoreCase(mfe.identifier().getText())
                    && !mfe.memberIdentifier().isEmpty()
                    && ! DelugeFunction.getDelugeConstants()
                        .containsKey("zoho."+mfe.memberIdentifier().getFirst().getText()))
            {
                int startLine = mfe.getStart().getLine() - 1;
                int startCol  = mfe.getStart().getCharPositionInLine();
                int endCol    = startCol + mfe.getText().length();
                Diagnostic d  = new Diagnostic(
                        new Range(new Position(startLine, startCol),
                                  new Position(startLine, endCol)),
                        "'" + mfe.getText() + "' is not a valid Zoho system constant");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.INVALID_METHOD_OR_CONSTANT.code());
                scriptAnalyser.addDiagnostic(d);
                return DataType.OBJECT;
            }

            if (mfe.identifier() != null
                    && "thisapp".equalsIgnoreCase(mfe.identifier().getText()))
            {

                if (!mfe.memberIdentifier().isEmpty()
                        && "variables".equalsIgnoreCase(mfe.memberIdentifier(0).getText()))
                {
                    return resolveAppVariable(mfe, scriptAnalyser);
                }
                return DataType.OBJECT;
            }

            if (mfe.identifier() != null
                    && "row".equalsIgnoreCase(mfe.identifier().getText())
                     && !mfe.memberIdentifier().isEmpty()
                    && !scriptAnalyser.getDeclaredVariables().containsKey("row")
                    && scriptAnalyser.getWorkflowType().isSubFormAction())
            {

                if (resolveRowFormSymbol(scriptAnalyser) == null)
                {
                    return DataType.OBJECT;
                }
            }

            DataType result = validateInputFetchEndless(mfe, scriptAnalyser);
            if (result != null)
            {
                return result;
            }

            if (mfe.identifier() != null
                    && "input".equals(mfe.identifier().getText())
                    && mfe.memberIdentifier().size() >= 2
                    && scriptAnalyser.getWorkflowFormSymbol() != null)
            {
                return validateInputSubFormChain(mfe, scriptAnalyser);
            }

            if (mfe.identifier() != null && !mfe.memberIdentifier().isEmpty()
                    && scriptAnalyser.getDeclaredVariables().containsKey(
                            mfe.identifier().getText()))
            {
                DataType baseType = scriptAnalyser.visitIdentifier(mfe.identifier());

                DeclaredVariable var = scriptAnalyser.getDeclaredVariables()
                        .get(mfe.identifier().getText());
                FormSymbol fetchedForm = (var != null) ? var.getFetchedFormSymbol() : null;

                if (var != null && var.isExceptionVariable())
                {
                    return validateExceptionMember(mfe, scriptAnalyser);
                }

                if (fetchedForm != null && var.isLookupValue() && mfe.memberIdentifier().size() > 1)
                {
                    return reportRecordNotFetched(mfe, scriptAnalyser);
                }

                if (fetchedForm != null)
                {

                    AppSymbolTable appTable = scriptAnalyser.getAppSymbolTable();
                    FormSymbol currentForm = fetchedForm;

                    DataType currentType = baseType;
                    FieldSymbol customField = null;
                    for (MemberIdentifierContext member : mfe.memberIdentifier())
                    {
                        String fieldName = member.getText();

                        if (currentForm == null)
                        {

                            if (currentType == DataType.COMPOSITE) { currentType = DataType.STRING; }

                            if (customField != null)
                            {
                                currentType = CustomFieldValidator.validate(customField, member,
                                        CustomFieldValidator.Usage.READ, scriptAnalyser);
                            }
                            break;
                        }

                        if (isCreatorSystemField(fieldName))
                        {
                            currentType = getSystemFieldDataType(fieldName);
                            currentForm = null;
                        }
                        else
                        {
                            FieldSymbol fieldSym = scriptAnalyser.lookupField(currentForm, fieldName);

                            if (fieldSym == null)
                            {
                                int startLine = member.getStart().getLine() - 1;
                                int startCol  = member.getStart().getCharPositionInLine();
                                Diagnostic d = new Diagnostic(
                                        new Range(new Position(startLine, startCol),
                                                  new Position(startLine, startCol + fieldName.length())),
                                        "Field '" + fieldName + "' does not exist in form '"
                                                + currentForm.getLinkName() + "'");
                                d.setSeverity(DiagnosticSeverity.Error);
                                d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                                scriptAnalyser.addDiagnostic(d);
                                currentForm = null;
                                currentType = DataType.OBJECT;
                            }
                            else if (fieldSym.isLookup() && appTable != null)
                            {

                                DataType lookedUpType = getFormFieldDataType(fieldSym);
                                if (lookedUpType == DataType.LIST)
                                {
                                    currentType = DataType.LIST;
                                    currentForm = null;
                                }
                                else
                                {

                                    currentType = DataType.NVIEW;
                                    currentForm = scriptAnalyser.lookupForm(appTable, fieldSym.getLookupFormName());

                                    if (currentForm == null)
                                    {
                                        int startLine = member.getStart().getLine() - 1;
                                        int startCol  = member.getStart().getCharPositionInLine();
                                        Diagnostic d  = new Diagnostic(
                                                new Range(new Position(startLine, startCol),
                                                          new Position(startLine, startCol + fieldName.length())),
                                                "Form '" + fieldSym.getLookupFormName()
                                                        + "' referenced by field '" + fieldName
                                                        + "' does not exist in this application");
                                        d.setSeverity(DiagnosticSeverity.Error);
                                        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                                        scriptAnalyser.addDiagnostic(d);
                                        currentType = DataType.OBJECT;
                                    }
                                }
                            }
                            else if (fieldSym.isSubFormField())
                            {

                                currentType = DataType.NVIEW;
                                currentForm = resolveSubFormSymbol(fieldSym, appTable, scriptAnalyser);

                            }
                            else
                            {

                                currentType = getFormFieldDataType(fieldSym);
                                currentForm = null;
                                customField = CustomFieldValidator.isCustomField(fieldSym) ? fieldSym : null;
                            }
                        }
                    }

                    return currentType;
                }

                if (baseType == DataType.NVIEW)
                {
                    return reportRecordNotFetched(mfe, scriptAnalyser);
                }

                if (baseType == DataType.OBJECT || baseType == DataType.MAP || baseType == DataType.LIST
                        || baseType == DataType.STRING || baseType == DataType.NUMBER
                        || baseType == DataType.DECIMAL || baseType == DataType.BOOLEAN
                        || baseType == DataType.TIMESTAMP || baseType == DataType.DATE)
                {
                    MemberIdentifierContext firstMember = mfe.memberIdentifier(0);
                    int startLine = firstMember.getStart().getLine() - 1;
                    int startCol  = firstMember.getStart().getCharPositionInLine();
                    Diagnostic d  = new Diagnostic(
                            new Range(new Position(startLine, startCol),
                                      new Position(startLine,
                                                   startCol + firstMember.getText().length())),
                            "'" + mfe.identifier().getText()
                                    + "' is not a fetched record; field member access is not supported.");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.RECORD_NOT_FETCHED.code());
                    scriptAnalyser.addDiagnostic(d);
                    return DataType.OBJECT;
                }

                return baseType;
            }

            if (mfe.identifier() != null && !mfe.memberIdentifier().isEmpty()
                    && scriptAnalyser.getFormSymbol() != null)
            {
                String baseName = mfe.identifier().getText();
                FieldSymbol baseField = scriptAnalyser.lookupField(scriptAnalyser.getFormSymbol(), baseName);
                if (baseField != null && baseField.isCompositeField() && mfe.memberIdentifier().size() == 1)
                {

                    MemberIdentifierContext sub = mfe.memberIdentifier(0);
                    String subName = sub.getText();
                    if (baseField.getCompositeSubFields().stream().noneMatch(subName::equalsIgnoreCase))
                    {
                        int line = sub.getStart().getLine() - 1;
                        int col  = sub.getStart().getCharPositionInLine();
                        Diagnostic d = new Diagnostic(
                                new Range(new Position(line, col), new Position(line, col + subName.length())),
                                subName + " doesn't exist in " + baseName + " field");
                        d.setSeverity(DiagnosticSeverity.Error);
                        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                        scriptAnalyser.addDiagnostic(d);
                    }
                    return DataType.STRING;
                }
                if (CustomFieldValidator.isCustomField(baseField))
                {

                    return CustomFieldValidator.validate(baseField, mfe.memberIdentifier(0),
                            scriptAnalyser.isInCriteria() ? CustomFieldValidator.Usage.CRITERIA
                                    : CustomFieldValidator.Usage.READ, scriptAnalyser);
                }
                if (baseField != null && (baseField.isLookup() || baseField.isSubFormField()))
                {
                    AppSymbolTable appTable = scriptAnalyser.getAppSymbolTable();
                    FormSymbol currentForm;
                    DataType currentType;
                    if (baseField.isSubFormField())
                    {

                        currentType = DataType.LIST;
                        currentForm = resolveSubFormSymbol(baseField, appTable, scriptAnalyser);
                    }
                    else
                    {
                        currentType = DataType.NVIEW;
                        currentForm = (appTable != null)
                                ? scriptAnalyser.lookupForm(appTable, baseField.getLookupFormName()) : null;

                        if (currentForm == null && appTable != null)
                        {
                            IdentifierContext baseCtx = mfe.identifier();
                            int startLine = baseCtx.getStart().getLine() - 1;
                            int startCol  = baseCtx.getStart().getCharPositionInLine();
                            Diagnostic d  = new Diagnostic(
                                    new Range(new Position(startLine, startCol),
                                              new Position(startLine, startCol + baseName.length())),
                                    "Form '" + baseField.getLookupFormName()
                                            + "' referenced by field '" + baseName
                                            + "' does not exist in this application");
                            d.setSeverity(DiagnosticSeverity.Error);
                            d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                            scriptAnalyser.addDiagnostic(d);
                            return DataType.OBJECT;
                        }
                    }
                    FieldSymbol customField = null;
                    for (MemberIdentifierContext member : mfe.memberIdentifier())
                    {
                        String fieldName = member.getText();
                        if (currentForm == null)
                        {

                            if (currentType == DataType.COMPOSITE) { currentType = DataType.STRING; }
                            if (customField != null)
                            {
                                currentType = CustomFieldValidator.validate(customField, member,
                                        scriptAnalyser.isInCriteria() ? CustomFieldValidator.Usage.CRITERIA
                                                : CustomFieldValidator.Usage.READ, scriptAnalyser);
                            }
                            break;
                        }
                        if (isCreatorSystemField(fieldName))
                        {
                            currentType = getSystemFieldDataType(fieldName);
                            currentForm = null;
                        }
                        else
                        {
                            FieldSymbol fieldSym = scriptAnalyser.lookupField(currentForm, fieldName);
                            if (fieldSym == null)
                            {
                                int startLine = member.getStart().getLine() - 1;
                                int startCol  = member.getStart().getCharPositionInLine();
                                Diagnostic d  = new Diagnostic(
                                        new Range(new Position(startLine, startCol),
                                                  new Position(startLine, startCol + fieldName.length())),
                                        "Field '" + fieldName + "' does not exist in form '"
                                                + currentForm.getLinkName() + "'");
                                d.setSeverity(DiagnosticSeverity.Error);
                                d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                                scriptAnalyser.addDiagnostic(d);
                                currentForm = null;
                                currentType = DataType.OBJECT;
                            }
                            else if (fieldSym.isLookup() && appTable != null)
                            {

                                DataType lookedUpType = getFormFieldDataType(fieldSym);
                                if (lookedUpType == DataType.LIST)
                                {
                                    currentType = DataType.LIST;
                                    currentForm = null;
                                }
                                else
                                {
                                    currentType = DataType.NVIEW;
                                    currentForm = scriptAnalyser.lookupForm(appTable, fieldSym.getLookupFormName());

                                    if (currentForm == null)
                                    {
                                        int startLine = member.getStart().getLine() - 1;
                                        int startCol  = member.getStart().getCharPositionInLine();
                                        Diagnostic d  = new Diagnostic(
                                                new Range(new Position(startLine, startCol),
                                                          new Position(startLine, startCol + fieldName.length())),
                                                "Form '" + fieldSym.getLookupFormName()
                                                        + "' referenced by field '" + fieldName
                                                        + "' does not exist in this application");
                                        d.setSeverity(DiagnosticSeverity.Error);
                                        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                                        scriptAnalyser.addDiagnostic(d);
                                        currentType = DataType.OBJECT;
                                    }
                                }
                            }
                            else if (fieldSym.isSubFormField())
                            {

                                currentType = DataType.LIST;
                                currentForm = resolveSubFormSymbol(fieldSym, appTable, scriptAnalyser);
                            }
                            else
                            {
                                currentType = getFormFieldDataType(fieldSym);
                                currentForm = null;
                                customField = CustomFieldValidator.isCustomField(fieldSym) ? fieldSym : null;
                            }
                        }
                    }
                    return currentType;
                }
            }
        }

        IdentifierContext bareIdentifier = null;
        if (child instanceof IdentifierContext)
        {
            bareIdentifier = (IdentifierContext) child;
        }
        else if (childMfe(child) != null)
        {
            MyFetchEndlessContext mfeChild = childMfe(child);
            if (mfeChild.memberIdentifier().isEmpty() && mfeChild.identifier() != null)
            {
                bareIdentifier = mfeChild.identifier();
                name = bareIdentifier.getText();
            }
        }
        if (bareIdentifier != null
                && scriptAnalyser.getWorkflowType() == WorkflowType.FORMULA
                && scriptAnalyser.getFormSymbol() != null)
        {
            FieldSymbol fieldSym = scriptAnalyser.lookupField(scriptAnalyser.getFormSymbol(), name);
            if (fieldSym != null && isRestrictedInFormulaContext(fieldSym.getFieldType()))
            {
                int startLine = ctx.getStart().getLine() - 1;
                int startCol  = ctx.getStart().getCharPositionInLine();
                Diagnostic d  = new Diagnostic(
                        new Range(new Position(startLine, startCol),
                                  new Position(startLine, startCol + name.length())),
                        restrictedFieldMessage(fieldSym.getFieldType()));
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                scriptAnalyser.addDiagnostic(d);
            }

        }

        return scriptAnalyser.visit(child);
    }

    private static DataType resolveAppVariable(MyFetchEndlessContext mfe,
            DelugeScriptAnalyser scriptAnalyser)
    {
        AppSymbolTable appTable = scriptAnalyser.getAppSymbolTable();
        if (appTable == null)
        {
            return DataType.OBJECT;
        }

        List<MemberIdentifierContext> members = mfe.memberIdentifier();

        String groupName;
        String varName;
        MemberIdentifierContext varToken;

        if (members.size() == 3)
        {
            groupName = members.get(1).getText();
            varName   = members.get(2).getText();
            varToken  = members.get(2);
        }
        else if (members.size() == 2)
        {
            groupName = com.zoho.deluge.langserver.v1.compiler.application.symboltable
                    .AppVariableSymbol.DEFAULT_GROUP;
            varName  = members.get(1).getText();
            varToken = members.get(1);
        }
        else
        {

            return DataType.OBJECT;
        }

        boolean isDefaultGroup = com.zoho.deluge.langserver.v1.compiler.application.symboltable
                .AppVariableSymbol.DEFAULT_GROUP.equals(groupName);

        scriptAnalyser.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.APP_VARIABLE, groupName);
        scriptAnalyser.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.APP_VARIABLE, groupName + "." + varName);
        if (!appTable.hasAppVariable(groupName, varName))
        {

            String message;
            if (isDefaultGroup)
            {
                message = "Application variable '" + varName + "' does not exist";
            }
            else if (!appTable.hasAppVariableGroup(groupName))
            {
                message = "Application variable group '" + groupName + "' does not exist";
            }
            else
            {
                message = "Application variable '" + varName
                        + "' does not exist in group '" + groupName + "'";
            }
            emitAppVariableDiagnostic(varToken, message, scriptAnalyser);
            return DataType.OBJECT;
        }

        com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppVariableSymbol sym =
                appTable.getAppVariable(groupName, varName);
        DataType dt = sym.getDataType();

        if (sym.isCollection() && scriptAnalyser.getFormSymbol() != null)
        {
            emitAppVariableDiagnostic(varToken,
                    "Application variable '" + varName
                            + "' is a collection type and cannot be used in criteria",
                    scriptAnalyser);
        }

        return dt;
    }

    private static void emitAppVariableDiagnostic(MemberIdentifierContext token,
            String message, DelugeScriptAnalyser scriptAnalyser)
    {
        if (token == null || token.getStart() == null) { return; }
        int startLine = token.getStart().getLine() - 1;
        int startCol  = token.getStart().getCharPositionInLine();
        int endCol    = startCol + token.getText().length();
        Diagnostic d  = new Diagnostic(
                new Range(new Position(startLine, startCol),
                          new Position(startLine, endCol)),
                message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.ASSIGNMENT_ERROR.code());
        scriptAnalyser.addDiagnostic(d);
    }

    private static DataType validateDotExpression(ExpressionContext ctx,
            DelugeScriptAnalyser scriptAnalyser)
    {
        List<ExpressionContext> subExprs = ctx.expression();
        if (subExprs.isEmpty())
        {
            return DataType.OBJECT;
        }

        ExpressionContext lhsExpr = subExprs.get(0);
        String lhsText = lhsExpr.getText();

        if (ctx.functionCall() != null)
        {
            return validateMethodCall(ctx, lhsExpr, lhsText, scriptAnalyser);
        }

        scriptAnalyser.visitExpression(lhsExpr);
        return DataType.OBJECT;
    }

    private static String collectionLiteralReceiverKind(ExpressionContext receiver)
    {
        CollectionExpressionContext lit = receiver.collectionExpression();
        if (lit != null)
        {
            return lit.OPEN_CURLY_BRACE_SYMBOL() != null ? "{…}" : "[…]";
        }
        com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.NfsFunctionCallContext nfs = exprNfsCall(receiver);
        if (nfs != null)
        {
            return nfs.collectiveDatatypes().getText() + ":" + nfs.primitiveDatatypes().getText() + "()";
        }
        CallOrAccessContext coa = receiver.callOrAccess();
        FunctionCallContext call = coa != null ? coa.functionCall() : null;
        if (call != null && call.identifier() != null)
        {
            String name = call.identifier().getText();
            if (name.equalsIgnoreCase("list") || name.equalsIgnoreCase("map") || name.equalsIgnoreCase("collection"))
            {
                return name + "()";
            }
        }
        return null;
    }

    private static boolean isWholeParenthesizedChain(ExpressionContext call)
    {
        ParserRuleContext top = call;
        while (top.getParent() instanceof ExpressionContext
                && ((ExpressionContext) top.getParent()).DOT_SYMBOL() != null
                && ((ExpressionContext) top.getParent()).functionCall() != null
                && ((ExpressionContext) top.getParent()).expression(0) == top)
        {
            top = top.getParent();
        }
        ParserRuleContext parent = top.getParent();
        return parent instanceof BracketExpressionContext
                || parent instanceof com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.IfStatementContext;
    }

    private static DataType validateMethodCall(ExpressionContext ctx, ExpressionContext lhsExpr,
            String lhsText, DelugeScriptAnalyser scriptAnalyser)
    {
        FunctionCallContext fnCall = ctx.functionCall();

        String methodName = fnCall.identifier().getText();

        boolean negated = false;
        while (lhsExpr.NOT_SYMBOL() != null && !lhsExpr.expression().isEmpty())
        {
            lhsExpr = lhsExpr.expression(0);
            lhsText = lhsExpr.getText();
            negated = true;
        }

        String literalKind = collectionLiteralReceiverKind(lhsExpr);
        if (literalKind != null && (negated || !isWholeParenthesizedChain(ctx)))
        {
            ParserRuleContext lit = lhsExpr;
            int line = lit.getStart().getLine() - 1;
            int col  = lit.getStart().getCharPositionInLine();
            int endLine = lit.getStop().getLine() - 1;
            int endCol  = lit.getStop().getCharPositionInLine() + 1;
            Diagnostic d = new Diagnostic(
                    new Range(new Position(line, col), new Position(endLine, endCol)),
                    "'" + methodName + "' cannot be called directly on " + literalKind
                    + "; wrap it in parentheses: (" + literalKind + ")." + methodName + "(…)");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.INVALID_METHOD_OR_CONSTANT.code());
            scriptAnalyser.addDiagnostic(d);
            scriptAnalyser.visitExpression(lhsExpr);
            visitFunctionCallArgs(fnCall, scriptAnalyser);
            return DataType.OBJECT;
        }

        if (isFetchAggregateFunction(methodName)
                && resolveAggregateLhsForm(lhsExpr, scriptAnalyser) != null)
        {
            if (reportUnsupportedAggregateAlias(fnCall, scriptAnalyser))
            {
                return DataType.NUMBER;
            }
            return validateAggregateMethodCall(lhsExpr, methodName, fnCall, scriptAnalyser);
        }

        List<DataType> methodArgTypes = visitFunctionCallArgs(fnCall, scriptAnalyser);

        MyFetchEndlessContext lhsMfe = exprMfe(lhsExpr);
        if (lhsMfe != null && lhsMfe.memberIdentifier().isEmpty() && lhsMfe.identifier() != null)
        {
            DeclaredVariable lhsVar = scriptAnalyser.getDeclaredVariables().get(lhsMfe.identifier().getText());
            if (lhsVar != null && lhsVar.isUntypedLoopElement())
            {
                DataType definingType = DelugeFunction.getBuiltInFunctionRegisteredType(methodName);
                return definingType == null ? DataType.OBJECT
                        : resolveBuiltInMethod(methodName, definingType, fnCall, methodArgTypes, scriptAnalyser);
            }
        }

        if (exprMfe(lhsExpr) != null)
        {
            MyFetchEndlessContext mfe = exprMfe(lhsExpr);

            if (isPackagedFunctionPath(mfe))
            {

                DelugeConstant lhsConstant = DelugeFunction.getDelugeConstants().get(lhsText);
                if (lhsConstant != null)
                {
                    DataType constantType = (lhsConstant.getDataType() == DataType.DATE)
                            ? DataType.TIMESTAMP : lhsConstant.getDataType();
                    return resolveBuiltInMethod(methodName, constantType, fnCall, methodArgTypes, scriptAnalyser);
                }
                if (ZOHO_ENCRYPTION.equalsIgnoreCase(lhsText))
                {
                    return resolveCypherFunction(methodName, ctx, methodArgTypes, scriptAnalyser);
                }
                return resolvePackagedFunction(lhsText, methodName, ctx, methodArgTypes, scriptAnalyser);
            }

            if (mfe.identifier() != null
                    && "thisapp".equalsIgnoreCase(mfe.identifier().getText()))
            {
                if (!mfe.memberIdentifier().isEmpty())
                {

                    return resolveThisappFunctionCall(
                            mfe.memberIdentifier(), methodName, fnCall, methodArgTypes, false, scriptAnalyser);
                }

                if (scriptAnalyser.getAppSymbolTable() != null) {
                    if (scriptAnalyser.getDocumentURI() != null) {
                        scriptAnalyser.getAppSymbolTable()
                                .recordFunctionReference(scriptAnalyser.getDocumentURI(), methodName);
                    }
                    com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol userFn =
                            scriptAnalyser.getAppSymbolTable().getUserFunction(methodName);
                    if (userFn != null) {
                        return scriptAnalyser.validateUserFunctionCall(userFn, methodName,
                                fnCall.expression(), methodArgTypes, fnCall.identifier(), false);
                    }
                    emitUndefinedThisappUserFunctionDiagnostic(
                            fnCall != null ? fnCall.identifier() : null, methodName, scriptAnalyser);
                }
                return DataType.OBJECT;
            }

            if (isInputFieldFetchEndless(mfe) && scriptAnalyser.getWorkflowFormSymbol() != null)
            {
                validateInputFetchEndless(mfe, scriptAnalyser);
                String fieldName = mfe.memberIdentifier(0).getText();

                FieldSymbol fieldSym = scriptAnalyser.lookupField(scriptAnalyser.getWorkflowFormSymbol(), fieldName);
                DataType fieldType = (fieldSym != null)
                        ? FormulaFieldValidator.fieldSymbolToDataType(fieldSym)
                        : DataType.OBJECT;
                return resolveBuiltInMethod(methodName, fieldType, fnCall, methodArgTypes, scriptAnalyser);
            }

            if (mfe.identifier() != null && mfe.memberIdentifier().isEmpty()) {
                String ns = mfe.identifier().getText();
                AppSymbolTable nsAppTable = scriptAnalyser.getAppSymbolTable();
                if (nsAppTable != null) {
                    String qualifiedName = ns + "." + methodName;
                    com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol nsFn =
                            nsAppTable.getUserFunction(qualifiedName);

                    if (scriptAnalyser.getDocumentURI() != null
                            && isPossibleNamespaceCall(ns, nsFn, nsAppTable, scriptAnalyser)) {
                        nsAppTable.recordFunctionReference(scriptAnalyser.getDocumentURI(), qualifiedName);
                    }
                    if (nsFn != null) {
                        return scriptAnalyser.validateUserFunctionCall(nsFn, qualifiedName,
                                fnCall.expression(), methodArgTypes, fnCall.identifier(), false);
                    }

                    if (nsAppTable.hasNamespace(ns)
                            && !scriptAnalyser.getDeclaredVariables().containsKey(ns)) {
                        emitUndefinedThisappUserFunctionDiagnostic(
                                fnCall != null ? fnCall.identifier() : null, qualifiedName, scriptAnalyser);
                        return DataType.OBJECT;
                    }
                }
            }

            if (mfe.identifier() != null && mfe.memberIdentifier().isEmpty()
                    && !scriptAnalyser.getDeclaredVariables().containsKey(mfe.identifier().getText())) {
                AppSymbolTable appTable = scriptAnalyser.getAppSymbolTable();
                FormSymbol formSym = (appTable != null)
                        ? scriptAnalyser.lookupForm(appTable, mfe.identifier().getText()) : null;
                if (formSym != null) {
                    FieldSymbol subFormField = scriptAnalyser.lookupField(formSym, methodName);
                    if (subFormField != null && subFormField.isSubFormField()) {
                        return DataType.NVIEW;
                    }

                }
            }

            if ("getall".equalsIgnoreCase(methodName)
                    && mfe.identifier() != null && !mfe.memberIdentifier().isEmpty())
            {
                String baseVarName = mfe.identifier().getText();
                DeclaredVariable baseVar = scriptAnalyser.getDeclaredVariables().get(baseVarName);
                if (baseVar != null && baseVar.getDatatype() == DataType.NVIEW)
                {
                    return DataType.LIST;
                }
            }
        }

        DataType lhsType = scriptAnalyser.visitExpression(lhsExpr);

        if ("getall".equalsIgnoreCase(methodName) && lhsType == DataType.NVIEW)
        {
            return DataType.LIST;
        }

        if ("contains".equalsIgnoreCase(methodName) && lhsType == DataType.COLLECTION)
        {
            List<ExpressionContext> argExprs = fnCall.expression();
            if (!methodArgTypes.isEmpty() && !argExprs.isEmpty())
            {
                DataType argType = methodArgTypes.get(0);
                if (argType != DataType.STRING && argType != DataType.OBJECT)
                {
                    emitArgTypeMismatch(argExprs.get(0), methodName, 1, DataType.STRING, argType, scriptAnalyser);
                }
            }
            return DataType.BOOLEAN;
        }

        String lowerMethod = methodName.toLowerCase(java.util.Locale.ROOT);
        if ((lhsType == DataType.LIST && VALUELESS_LIST_TASKS.contains(lowerMethod))
                || (lhsType == DataType.MAP && VALUELESS_MAP_TASKS.contains(lowerMethod)))
        {
            scriptAnalyser.addDiagnostics(fnCall.identifier(),
                    "Given task '" + methodName + "' can not be assigned to a variable.");
        }

        return resolveBuiltInMethod(methodName, lhsType, fnCall, methodArgTypes, scriptAnalyser);
    }

    private static final Set<String> VALUELESS_LIST_TASKS = Set.of("add", "addall", "removeall", "clear");
    private static final Set<String> VALUELESS_MAP_TASKS = Set.of("put", "putall", "clear");

    private static DataType validateAggregateMethodCall(ExpressionContext lhsExpr,
            String methodName, FunctionCallContext fnCall,
            DelugeScriptAnalyser scriptAnalyser)
    {
        String aggUpper = methodName.toUpperCase();
        boolean isCount = "COUNT".equals(aggUpper);

        if ("MAX".equals(aggUpper) || "MIN".equals(aggUpper) || "AVERAGE".equals(aggUpper))
        {
            String suggested = "MAX".equals(aggUpper) ? "maximum" : "MIN".equals(aggUpper) ? "minimum" : "avg";
            int startLine = fnCall.identifier().getStart().getLine() - 1;
            int startCol  = fnCall.identifier().getStart().getCharPositionInLine();
            Diagnostic d  = new Diagnostic(
                    new Range(new Position(startLine, startCol),
                              new Position(startLine, startCol + methodName.length())),
                    "'" + methodName + "' is not supported as a fetch aggregate function; use '"
                            + suggested + "()' instead");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
            scriptAnalyser.addDiagnostic(d);
            aggUpper = suggested.toUpperCase();
        }

        FormSymbol lhsForm = resolveAggregateLhsForm(lhsExpr, scriptAnalyser);

        scriptAnalyser.visitExpression(lhsExpr);

        List<ExpressionContext> args = fnCall.expression();

        if (!isCount && args.isEmpty())
        {
            int startLine = fnCall.identifier().getStart().getLine() - 1;
            int startCol  = fnCall.identifier().getStart().getCharPositionInLine();
            Diagnostic d  = new Diagnostic(
                    new Range(new Position(startLine, startCol),
                              new Position(startLine, startCol + methodName.length())),
                    "Aggregate function '" + methodName
                            + "' requires a field name argument");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
            scriptAnalyser.addDiagnostic(d);
            return aggregateReturnType(aggUpper, DataType.OBJECT);
        }

        DataType fieldType = DataType.OBJECT;
        String fieldName = null;

        boolean objectFormula = false;
        if (!args.isEmpty())
        {
            ExpressionContext arg = args.get(0);
            fieldName = arg.getText();

            if (lhsForm != null)
            {
                FieldSymbol fieldSym = scriptAnalyser.lookupField(lhsForm, fieldName);
                if (fieldSym == null && !isCreatorSystemField(fieldName))
                {
                    int startLine = arg.getStart().getLine() - 1;
                    int startCol  = arg.getStart().getCharPositionInLine();
                    Diagnostic d  = new Diagnostic(
                            new Range(new Position(startLine, startCol),
                                      new Position(startLine, startCol + fieldName.length())),
                            "Field '" + fieldName + "' does not exist in form '"
                                    + lhsForm.getLinkName() + "'");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                    scriptAnalyser.addDiagnostic(d);
                }
                else if (fieldSym != null)
                {

                    if (fieldSym.isAutoNumberField())
                    {
                        fieldType = DataType.NUMBER;
                    }
                    else
                    {
                        fieldType = getFormFieldDataType(fieldSym);
                    }
                    objectFormula = fieldSym.isFormulaField()
                            && fieldSym.getFormulaResolvedDataType() == DataType.OBJECT;

                    if (fieldSym.isARField() && !isCount)
                    {
                        int startLine = fnCall.identifier().getStart().getLine() - 1;
                        int startCol  = fnCall.identifier().getStart().getCharPositionInLine();
                        Diagnostic d  = new Diagnostic(
                                new Range(new Position(startLine, startCol),
                                          new Position(startLine, startCol + methodName.length())),
                                "Only 'count' aggregate is supported on automated-report fields; '"
                                        + methodName + "' is not allowed");
                        d.setSeverity(DiagnosticSeverity.Error);
                        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                        scriptAnalyser.addDiagnostic(d);
                    }

                    else if (fieldSym.isBlueprintField()
                            && !isCount && !"DISTINCT".equals(aggUpper))
                    {
                        int startLine = fnCall.identifier().getStart().getLine() - 1;
                        int startCol  = fnCall.identifier().getStart().getCharPositionInLine();
                        Diagnostic d  = new Diagnostic(
                                new Range(new Position(startLine, startCol),
                                          new Position(startLine, startCol + methodName.length())),
                                "Only 'count' and 'distinct' aggregates are supported on link/blueprint fields; '"
                                        + methodName + "' is not allowed");
                        d.setSeverity(DiagnosticSeverity.Error);
                        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                        scriptAnalyser.addDiagnostic(d);
                    }
                }
                else
                {
                    fieldType = getSystemFieldDataType(fieldName);
                }
            }
        }

        if (!isCount && fieldName != null && lhsForm != null && objectFormula
                && !"DISTINCT".equals(aggUpper))
        {

            ExpressionContext arg = args.get(0);
            int startLine = arg.getStart().getLine() - 1;
            int startCol  = arg.getStart().getCharPositionInLine();
            Diagnostic d  = new Diagnostic(
                    new Range(new Position(startLine, startCol),
                              new Position(startLine, startCol + fieldName.length())),
                    "Field '" + fieldName + "' of data type OBJECT and is not applicable for '"
                            + methodName + "' function");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
            scriptAnalyser.addDiagnostic(d);
        }
        else if (!isCount && fieldName != null && lhsForm != null
                && !isValidAggregateFieldType(aggUpper, fieldType))
        {
            ExpressionContext arg = args.get(0);
            int startLine = arg.getStart().getLine() - 1;
            int startCol  = arg.getStart().getCharPositionInLine();
            Diagnostic d  = new Diagnostic(
                    new Range(new Position(startLine, startCol),
                              new Position(startLine, startCol + fieldName.length())),
                    "Aggregate function '" + methodName + "' cannot be applied to field '"
                            + fieldName + "' of type " + dataTypeDisplayName(fieldType, null));
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
            scriptAnalyser.addDiagnostic(d);
        }

        return aggregateReturnType(aggUpper, fieldType);
    }

    private static FormSymbol resolveAggregateLhsForm(ExpressionContext lhsExpr,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (exprMfe(lhsExpr) == null)
        {
            return null;
        }
        MyFetchEndlessContext mfe = exprMfe(lhsExpr);
        if (mfe.identifier() == null || !mfe.memberIdentifier().isEmpty())
        {
            return null;
        }
        String varName = mfe.identifier().getText();
        DeclaredVariable var = scriptAnalyser.getDeclaredVariables().get(varName);
        if (var != null)
        {
            return var.getFetchedFormSymbol();
        }

        AppSymbolTable appTable = scriptAnalyser.getAppSymbolTable();
        if (appTable != null)
        {
            return scriptAnalyser.lookupForm(appTable, varName);
        }
        return null;
    }

    private static DataType aggregateReturnType(String aggUpper, DataType fieldType)
    {
        switch (aggUpper)
        {
            case "COUNT":
                return DataType.NUMBER;
            case "AVG":
            case "AVERAGE":
            case "MEDIAN":
                return DataType.DECIMAL;
            case "SUM":
            case "MIN":
            case "MINIMUM":
            case "MAX":
            case "MAXIMUM":
                return (fieldType != null && fieldType != DataType.OBJECT)
                        ? fieldType : DataType.NUMBER;
            case "DISTINCT":

                return DataType.LIST;
            default:
                return DataType.NUMBER;
        }
    }

    private static boolean isValidAggregateFieldType(String aggUpper, DataType fieldType)
    {
        if (fieldType == null || fieldType == DataType.OBJECT)
        {

            return true;
        }
        boolean isNumeric = (fieldType == DataType.NUMBER || fieldType == DataType.DECIMAL);
        boolean isDate    = (fieldType == DataType.DATE || fieldType == DataType.TIMESTAMP);
        switch (aggUpper)
        {
            case "AVG":
            case "AVERAGE":
            case "SUM":
            case "MEDIAN":
                return isNumeric;
            case "MIN":
            case "MINIMUM":
            case "MAX":
            case "MAXIMUM":
                return isNumeric || isDate;
            default:
                return true;
        }
    }

    private static List<DataType> visitFunctionCallArgs(FunctionCallContext fnCall,
            DelugeScriptAnalyser scriptAnalyser)
    {
        List<ExpressionContext> args = fnCall.expression();
        List<DataType> argTypes = new ArrayList<>(args.size());
        for (ExpressionContext arg : args)
        {
            argTypes.add(scriptAnalyser.visitExpression(arg));
        }
        return argTypes;
    }

    public static DataType mapBuiltinArgDataType(String rawType)
    {
        if (rawType == null)
        {
            return DataType.OBJECT;
        }
        if ("TRUE/FALSE".equalsIgnoreCase(rawType))
        {
            return DataType.BOOLEAN;
        }
        return DataType.getDataType(rawType);
    }

    public static boolean isArgTypeCompatible(DataType expected, DataType given)
    {
        if (expected == null || expected == DataType.OBJECT)
        {
            return true;
        }
        if (given == null || given == DataType.OBJECT || given == DataType.NULL)
        {
            return true;
        }
        if (expected == given)
        {
            return true;
        }
        boolean expectedNumeric = expected == DataType.NUMBER || expected == DataType.DECIMAL;
        boolean givenNumeric    = given == DataType.NUMBER || given == DataType.DECIMAL;
        if (expectedNumeric && givenNumeric)
        {
            return true;
        }

        boolean expectedDate = expected == DataType.TIMESTAMP || expected == DataType.DATE;
        boolean givenDate    = given == DataType.TIMESTAMP || given == DataType.DATE || given == DataType.TIME;
        if (expectedDate && (givenDate || given == DataType.STRING))
        {
            return true;
        }
        boolean expectedList = expected == DataType.LIST || expected == DataType.COLLECTION;
        boolean givenList    = given == DataType.LIST || given == DataType.COLLECTION;
        if (expectedList && givenList)
        {
            return true;
        }

        if (expected == DataType.MAP && given == DataType.COLLECTION)
        {
            return true;
        }

        if (expected == DataType.STRING && given == DataType.COMPOSITE)
        {
            return true;
        }
        return false;
    }

    private static void reportInvalidSystemSubVariable(org.antlr.v4.runtime.ParserRuleContext ref,
            DelugeScriptAnalyser scriptAnalyser)
    {
        int startLine = ref.getStart().getLine() - 1;
        int startCol  = ref.getStart().getCharPositionInLine();
        Diagnostic d  = new Diagnostic(
                new Range(new Position(startLine, startCol),
                          new Position(startLine, startCol + ref.getText().length())),
                "'" + ref.getText() + "' is not a valid Zoho system variable");
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.INVALID_METHOD_OR_CONSTANT.code());
        scriptAnalyser.addDiagnostic(d);
    }

    public static void emitArgTypeMismatch(ExpressionContext argExpr, String functionName,
            int argIndexOneBased, DataType expected, DataType given,
            DelugeScriptAnalyser scriptAnalyser)
    {
        emitArgTypeMismatch(argExpr, functionName, argIndexOneBased, expected, given,
                null, null, scriptAnalyser);
    }

    public static void emitArgTypeMismatch(ExpressionContext argExpr, String functionName,
            int argIndexOneBased, DataType expected, DataType given,
            String expectedFormName, String givenFormName, DelugeScriptAnalyser scriptAnalyser)
    {
        if (argExpr == null || argExpr.getStart() == null)
        {
            return;
        }
        int startLine = argExpr.getStart().getLine() - 1;
        int startCol  = argExpr.getStart().getCharPositionInLine();
        int endLine   = argExpr.getStop() != null ? argExpr.getStop().getLine() - 1 : startLine;
        int endCol    = argExpr.getStop() != null
                ? argExpr.getStop().getCharPositionInLine() + argExpr.getStop().getText().length()
                : startCol + argExpr.getText().length();
        Diagnostic d = new Diagnostic(
                new Range(new Position(startLine, startCol), new Position(endLine, endCol)),
                "Argument " + argIndexOneBased + " of '" + functionName + "' expects "
                        + dataTypeDisplayName(expected, expectedFormName) + " but "
                        + dataTypeDisplayName(given, givenFormName)
                        + " was provided");
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.ARGUMENT_TYPE_MISMATCH.code());
        scriptAnalyser.addDiagnostic(d);
    }

    public static String dataTypeDisplayName(DataType type, String formName)
    {
        if (type == DataType.NVIEW)
        {
            return (formName != null) ? formName : "form";
        }
        return type.name().toLowerCase();
    }

    private static DataType resolveThisappFunctionCall(
            java.util.List<MemberIdentifierContext> memberIds, String funcName,
            FunctionCallContext fnCall, List<DataType> argTypes, boolean resultDiscarded,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (memberIds.isEmpty()) { return DataType.OBJECT; }

        StringBuilder key = new StringBuilder("THISAPP");
        for (MemberIdentifierContext mi : memberIds)
        {
            key.append('.').append(mi.getText());
        }
        key.append('.').append(funcName);

        DataType orgType = ORG_FUNCTION_RETURN_TYPES.get(key.toString().toUpperCase());
        if (orgType != null)
        {
            if ("blueprint".equalsIgnoreCase(memberIds.get(0).getText()) && fnCall != null)
            {
                validateBlueprintFuncCall(funcName, fnCall, scriptAnalyser);
            }
            return orgType;
        }

        DelugeFunction systemFn = DelugeFunction.getStaticBuiltInFunction(key.toString());
        if (systemFn != null)
        {
            return systemFn.getReturnType() != null ? systemFn.getReturnType() : DataType.OBJECT;
        }

        AppSymbolTable appTable = scriptAnalyser.getAppSymbolTable();
        String ns = memberIds.get(0).getText();
        if (memberIds.size() == 1 && appTable != null && !"permissions".equalsIgnoreCase(ns))
        {
            String qualifiedName = ns + "." + funcName;
            com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol nsFn =
                    appTable.getUserFunction(qualifiedName);

            if (scriptAnalyser.getDocumentURI() != null)
            {
                appTable.recordFunctionReference(scriptAnalyser.getDocumentURI(), qualifiedName);
            }

            boolean unknownAppNamespace = !appTable.getUserFunctions().isEmpty()
                    && !BUILT_IN_THISAPP_NAMESPACES.contains(ns.toLowerCase(java.util.Locale.ROOT));
            if (nsFn != null || appTable.hasNamespace(ns) || unknownAppNamespace)
            {
                if (nsFn != null)
                {
                    return fnCall == null ? nsFn.getReturnType()
                            : scriptAnalyser.validateUserFunctionCall(nsFn, qualifiedName,
                                    fnCall.expression(), argTypes, fnCall.identifier(), resultDiscarded);
                }
                emitUndefinedThisappUserFunctionDiagnostic(
                        fnCall != null ? fnCall.identifier() : null, qualifiedName, scriptAnalyser);
                return DataType.OBJECT;
            }
        }

        if ("permissions".equalsIgnoreCase(memberIds.get(0).getText()))
        {
            IdentifierContext nameCtx = fnCall != null ? fnCall.identifier() : null;
            if (nameCtx != null && nameCtx.getStart() != null)
            {
                int line = nameCtx.getStart().getLine() - 1;
                int col  = nameCtx.getStart().getCharPositionInLine();
                int end  = col + funcName.length();
                Diagnostic d = new Diagnostic(
                        new Range(new Position(line, col), new Position(line, end)),
                        "Function '" + funcName + "' does not exist in thisapp.permissions");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.PERMISSION_FUNCTION_NOT_FOUND.code());
                scriptAnalyser.addDiagnostic(d);
            }
            return DataType.OBJECT;
        }

        return DataType.OBJECT;
    }

    private static final Set<String> BUILT_IN_THISAPP_NAMESPACES = Set.of(
            "permissions", "portal", "blueprint", "localization", "variables");

    private static void validateBlueprintFuncCall(String funcName, FunctionCallContext fnCall,
            DelugeScriptAnalyser scriptAnalyser)
    {
        AppSymbolTable appTable = scriptAnalyser.getAppSymbolTable();
        if (appTable == null) { return; }

        List<ExpressionContext> args = fnCall.expression();
        if (args.size() < 3) { return; }

        ExpressionContext formExpr = args.get(0);
        ExpressionContext bpExpr   = args.get(1);
        ExpressionContext nameExpr = args.get(2);

        if (!isStringLiteralExpr(formExpr)) { return; }
        String formName = stripQuotes(formExpr.getText());
        scriptAnalyser.recordFormReference(formName);
        if (scriptAnalyser.lookupForm(appTable, formName) == null)
        {
            emitBlueprintFuncDiagnostic(formExpr, "Form '" + formName + "' does not exist", DiagnosticsCodeRegistry.BLUEPRINT_FUNCTION_FORM_NOT_FOUND.code(), scriptAnalyser);
            return;
        }

        if (!isStringLiteralExpr(bpExpr)) { return; }
        String blueprintName = stripQuotes(bpExpr.getText());
        scriptAnalyser.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.BLUEPRINT, formName + "." + blueprintName);
        com.zoho.deluge.langserver.v1.compiler.application.symboltable.BlueprintSymbol blueprint =
                appTable.getBlueprint(formName, blueprintName);
        if (blueprint == null)
        {
            emitBlueprintFuncDiagnostic(bpExpr,
                    "Blueprint '" + blueprintName + "' does not exist on form '" + formName + "'", DiagnosticsCodeRegistry.BLUEPRINT_FUNCTION_BLUEPRINT_NOT_FOUND.code(), scriptAnalyser);
            return;
        }

        if (!isStringLiteralExpr(nameExpr)) { return; }
        String targetName = stripQuotes(nameExpr.getText());
        boolean isStage = "changeStage".equalsIgnoreCase(funcName);
        boolean exists = isStage ? blueprint.hasStage(targetName) : blueprint.hasTransition(targetName);
        if (!exists)
        {
            String kind = isStage ? "Stage" : "Transition";
            emitBlueprintFuncDiagnostic(nameExpr,
                    kind + " '" + targetName + "' does not exist in blueprint '" + blueprintName + "'",
                    isStage ? DiagnosticsCodeRegistry.BLUEPRINT_FUNCTION_STAGE_NOT_FOUND.code() : DiagnosticsCodeRegistry.BLUEPRINT_FUNCTION_TRANSITION_NOT_FOUND.code(), scriptAnalyser);
        }
    }

    private static void emitBlueprintFuncDiagnostic(ExpressionContext anchor, String message, String code,
            DelugeScriptAnalyser scriptAnalyser)
    {
        int line     = anchor.getStart().getLine() - 1;
        int startCol = anchor.getStart().getCharPositionInLine();
        int endCol   = startCol + anchor.getText().length();
        Diagnostic d = new Diagnostic(
                new Range(new Position(line, startCol), new Position(line, endCol)), message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(code);
        scriptAnalyser.addDiagnostic(d);
    }

    private static boolean isPossibleNamespaceCall(String base,
                                                   com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol fn,
                                                   AppSymbolTable appTable,
                                                   DelugeScriptAnalyser scriptAnalyser)
    {
        if (fn != null || appTable.hasNamespace(base))
        {
            return true;
        }

        return !scriptAnalyser.getDeclaredVariables().containsKey(base) && appTable.getForm(base) == null;
    }

    private static void emitUndefinedThisappUserFunctionDiagnostic(
            IdentifierContext nameCtx, String fnName, DelugeScriptAnalyser scriptAnalyser)
    {
        if (nameCtx == null || nameCtx.getStart() == null) { return; }
        int line = nameCtx.getStart().getLine() - 1;
        int col  = nameCtx.getStart().getCharPositionInLine();
        int end  = col + fnName.length();
        Diagnostic d = new Diagnostic(
                new Range(new Position(line, col), new Position(line, end)),
                "Function '" + fnName + "' is not defined in current application");
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
        scriptAnalyser.addDiagnostic(d);
    }

    private static final Set<String> SELECT_FIELD_TYPES = Set.of(
            "picklist", "radiobuttons", "list", "multiselect", "checkboxes");

    private static final Set<String> MULTI_SELECT_FIELD_TYPES = Set.of(
            "list", "multiselect", "checkboxes");

    private static boolean validateSelectClientTask(FetchEndlessContext fetchEndless, FunctionCallContext fnCall,
            DelugeScriptAnalyser scriptAnalyser)
    {
        String task = fnCall.identifier().getText().toLowerCase();
        boolean isSelect = "select".equals(task);
        if (!isSelect && !"deselect".equals(task) && !"selectall".equals(task) && !"deselectall".equals(task))
        {
            return false;
        }
        FormSymbol form = scriptAnalyser.getWorkflowFormSymbol();
        if (form == null)
        {
            return false;
        }
        String baseId = fetchEndless.identifier().getText();
        String fieldName;
        if (fetchEndless.memberIdentifier().isEmpty() && !scriptAnalyser.getDeclaredVariables().containsKey(baseId))
        {
            fieldName = baseId;
        }
        else if ("input".equalsIgnoreCase(baseId) && fetchEndless.memberIdentifier().size() == 1)
        {
            fieldName = fetchEndless.memberIdentifier(0).getText();
        }
        else
        {
            return false;
        }
        FieldSymbol field = form.getField(fieldName);
        if (field == null)
        {
            return false;
        }
        visitFunctionCallArgs(fnCall, scriptAnalyser);
        String fieldType = field.getFieldType() == null ? "" : field.getFieldType().toLowerCase();
        String message = null;
        if (isSelect && !SELECT_FIELD_TYPES.contains(fieldType))
        {
            message = "'SELECT' task is applicable for DropDown/MultiSelect/Checkbox/Radio";
        }
        else if (!isSelect && !MULTI_SELECT_FIELD_TYPES.contains(fieldType))
        {
            message = "deselect/selectall/deselectall task is applicable for MultiSelect/Checkbox";
        }
        else if (fnCall.expression().size() > 1)
        {
            message = "Function '" + fnCall.identifier().getText() + "' expects 1 argument(s) but "
                    + fnCall.expression().size() + " were provided";
        }
        if (message != null)
        {
            int sl = fnCall.identifier().getStart().getLine() - 1;
            int sc = fnCall.identifier().getStart().getCharPositionInLine();
            Diagnostic d = new Diagnostic(new Range(new Position(sl, sc),
                    new Position(sl, sc + fnCall.identifier().getText().length())), message);
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.INVALID_METHOD_OR_CONSTANT.code());
            scriptAnalyser.addDiagnostic(d);
        }
        return true;
    }

    public static DataType validateFunctionCallStatement(FunctionCallStatementContext ctx,
            DelugeScriptAnalyser scriptAnalyser)
    {
        FetchEndlessContext fetchEndless = ctx.fetchEndless();
        FunctionCallContext fnCall       = ctx.functionCall();

        if (fetchEndless != null && fetchEndless.identifier() != null && fnCall != null
                && validateSelectClientTask(fetchEndless, fnCall, scriptAnalyser))
        {
            return DataType.NULL;
        }

        if (fetchEndless != null && fetchEndless.identifier() != null && fnCall != null)
        {
            String baseId = fetchEndless.identifier().getText();

            DelugePackagedFunctionNode root = DelugeFunction.getPackagedFunctionNode();
            if (root.getName().equalsIgnoreCase(baseId))
            {
                visitFunctionCallArgs(fnCall, scriptAnalyser);
                return DataType.OBJECT;
            }

            if ("thisapp".equalsIgnoreCase(baseId))
            {
                List<DataType> thisappArgTypes = visitFunctionCallArgs(fnCall, scriptAnalyser);
                String fnName = fnCall.identifier().getText();
                if (fetchEndless.memberIdentifier().isEmpty())
                {

                    if (scriptAnalyser.getAppSymbolTable() != null) {
                        if (scriptAnalyser.getDocumentURI() != null) {
                            scriptAnalyser.getAppSymbolTable()
                                    .recordFunctionReference(scriptAnalyser.getDocumentURI(), fnName);
                        }
                        com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol thisappFn =
                                scriptAnalyser.getAppSymbolTable().getUserFunction(fnName);
                        if (thisappFn == null) {
                            emitUndefinedThisappUserFunctionDiagnostic(
                                    fnCall.identifier(), fnName, scriptAnalyser);
                        } else {
                            scriptAnalyser.validateUserFunctionCall(thisappFn, fnName,
                                    fnCall.expression(), thisappArgTypes, fnCall.identifier(), true);
                        }
                    }
                }
                else
                {

                    resolveThisappFunctionCall(
                            fetchEndless.memberIdentifier(), fnName, fnCall, thisappArgTypes, true, scriptAnalyser);
                }
                return DataType.OBJECT;
            }

            if (fetchEndless.memberIdentifier().isEmpty() && fnCall != null
                    && scriptAnalyser.getAppSymbolTable() != null)
            {
                String qualifiedName = baseId + "." + fnCall.identifier().getText();
                AppSymbolTable stmtAppTable = scriptAnalyser.getAppSymbolTable();
                com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol nsFn =
                        stmtAppTable.getUserFunction(qualifiedName);
                if (scriptAnalyser.getDocumentURI() != null
                        && isPossibleNamespaceCall(baseId, nsFn, stmtAppTable, scriptAnalyser)) {
                    stmtAppTable.recordFunctionReference(scriptAnalyser.getDocumentURI(), qualifiedName);
                }
                if (nsFn != null) {
                    List<DataType> nsArgTypes = visitFunctionCallArgs(fnCall, scriptAnalyser);
                    return scriptAnalyser.validateUserFunctionCall(nsFn, qualifiedName,
                            fnCall.expression(), nsArgTypes, fnCall.identifier(), true);
                }

                boolean isLocalVariable = scriptAnalyser.getDeclaredVariables().containsKey(baseId);
                if (stmtAppTable.hasNamespace(baseId) && !isLocalVariable) {
                    visitFunctionCallArgs(fnCall, scriptAnalyser);
                    emitUndefinedThisappUserFunctionDiagnostic(
                            fnCall.identifier(), qualifiedName, scriptAnalyser);
                    return DataType.OBJECT;
                }
            }

            if (fetchEndless.memberIdentifier().isEmpty() && fnCall != null)
            {
                List<DataType> stmtArgTypes = visitFunctionCallArgs(fnCall, scriptAnalyser);
                DataType receiverType = scriptAnalyser.visit(fetchEndless.identifier());
                String methodName = fnCall.identifier().getText();

                if (DelugeFunction.hasTaskFunctions() && !DelugeFunction.isTaskFunction(methodName))
                {
                    IdentifierContext nameCtx = fnCall.identifier();
                    int line = nameCtx.getStart().getLine() - 1;
                    int col  = nameCtx.getStart().getCharPositionInLine();
                    Diagnostic d = new Diagnostic(
                            new Range(new Position(line, col), new Position(line, col + methodName.length())),
                            "Not able to find '" + methodName + "' function");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.INVALID_METHOD_OR_CONSTANT.code());
                    scriptAnalyser.addDiagnostic(d);
                    return DataType.OBJECT;
                }
                if ("getall".equalsIgnoreCase(methodName) && receiverType == DataType.NVIEW)
                {
                    return DataType.LIST;
                }
                return resolveBuiltInMethod(methodName, receiverType, fnCall, stmtArgTypes, scriptAnalyser);
            }
        }

        return scriptAnalyser.visitChildren(ctx);
    }

    private static boolean isPackagedFunctionPath(MyFetchEndlessContext mfe)
    {
        if (mfe == null || mfe.identifier() == null)
        {
            return false;
        }
        DelugePackagedFunctionNode root = DelugeFunction.getPackagedFunctionNode();

        return mfe.identifier().getText().equals(root.getName());
    }

    private static DataType resolveBuiltInMethod(String methodName, DataType lhsType,
            FunctionCallContext fnCall, List<DataType> argTypes, DelugeScriptAnalyser scriptAnalyser)
    {

        DataType lookupType = (lhsType == DataType.DECIMAL) ? DataType.NUMBER
                : (lhsType == DataType.DATE) ? DataType.TIMESTAMP
                : lhsType;
        DelugeFunction fn = DelugeFunction.getBuiltInFunction(methodName, lookupType);

        if (fn == null && lookupType != DataType.OBJECT)
        {
            fn = DelugeFunction.getBuiltInFunction(methodName, DataType.OBJECT);
        }

        if (fn == null && lookupType == DataType.COMPOSITE)
        {
            fn = DelugeFunction.getBuiltInFunction(methodName, DataType.MAP);
        }
        if (fn == null && (lookupType == DataType.OBJECT || lookupType == DataType.COLLECTION))
        {
            fn = DelugeFunction.getBuiltInFunction(methodName, DataType.MAP);
            if (fn == null)
            {
                fn = DelugeFunction.getBuiltInFunction(methodName, DataType.LIST);
            }
        }

        boolean usedLenientFallback = false;
        if (fn == null)
        {
            fn = DelugeFunction.getBuiltInFunctionAnyType(methodName);
            usedLenientFallback = (fn != null);
        }

        if (usedLenientFallback && lookupType != DataType.OBJECT && !isStringFallbackFunction(methodName))
        {
            DataType registeredUnder = DelugeFunction.getBuiltInFunctionRegisteredType(methodName);
            if (registeredUnder != null
                    && registeredUnder != DataType.STRING
                    && registeredUnder != DataType.OBJECT)
            {
                fn = null;
                usedLenientFallback = false;
            }
        }

        if (usedLenientFallback && lookupType == DataType.NVIEW)
        {
            DataType registeredUnder = DelugeFunction.getBuiltInFunctionRegisteredType(methodName);
            if (registeredUnder == DataType.STRING && !"length".equalsIgnoreCase(methodName))
            {
                fn = null;
                usedLenientFallback = false;
            }
        }
        if (fn == null)
        {
            IdentifierContext nameCtx = fnCall.identifier();
            int startLine = nameCtx.getStart().getLine() - 1;
            int startCol  = nameCtx.getStart().getCharPositionInLine();
            int endCol    = startCol + methodName.length();

            String message = lookupType == DataType.NVIEW && "size".equalsIgnoreCase(methodName)
                    ? "'" + methodName + "()' is not supported on a collection of fetched records; use '.count()' to get the number of records"
                    : "'" + methodName + "' is not a valid method";
            Diagnostic d  = new Diagnostic(
                    new Range(new Position(startLine, startCol), new Position(startLine, endCol)),
                    message);
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.INVALID_METHOD_OR_CONSTANT.code());
            scriptAnalyser.addDiagnostic(d);
            return DataType.OBJECT;
        }

        List<DelugeFunctionArg> argDefs = fn.getArguments();
        if (argDefs != null && !argDefs.isEmpty())
        {

            int minArgs = 0;
            for (DelugeFunctionArg argDef : argDefs)
            {
                if (Boolean.TRUE.equals(argDef.getMandatory()))
                {
                    minArgs++;
                }
            }
            int maxArgs = argDefs.size();
            int actualArgs = fnCall.expression().size();

            boolean skipArity = "count".equalsIgnoreCase(methodName) && actualArgs == 0;
            if (!skipArity && (actualArgs < minArgs || actualArgs > maxArgs))
            {
                IdentifierContext nameCtx = fnCall.identifier();
                int startLine = nameCtx.getStart().getLine() - 1;
                int startCol  = nameCtx.getStart().getCharPositionInLine();
                int endCol    = startCol + methodName.length();
                String expectedRange = (minArgs == maxArgs)
                        ? String.valueOf(minArgs)
                        : minArgs + " to " + maxArgs;
                Diagnostic arityDiag = new Diagnostic(
                        new Range(new Position(startLine, startCol), new Position(startLine, endCol)),
                        "Function '" + methodName + "' expects " + expectedRange
                                + " argument(s) but " + actualArgs + " were provided");
                arityDiag.setSeverity(DiagnosticSeverity.Error);
                arityDiag.setCode(DiagnosticsCodeRegistry.FUNCTION_ARGUMENT_COUNT.code());
                scriptAnalyser.addDiagnostic(arityDiag);
            }
        }
        if (argDefs != null && !argDefs.isEmpty() && argTypes != null)
        {
            List<ExpressionContext> argExprs = fnCall.expression();
            int n = Math.min(argDefs.size(), Math.min(argExprs.size(), argTypes.size()));
            for (int ai = 0; ai < n; ai++)
            {
                DataType expected = mapBuiltinArgDataType(argDefs.get(ai).getDataType());
                DataType given     = argTypes.get(ai);
                if (!isArgTypeCompatible(expected, given))
                {
                    emitArgTypeMismatch(argExprs.get(ai), methodName, ai + 1, expected, given, scriptAnalyser);
                }
            }
        }

        return fn.getReturnType() != null ? fn.getReturnType() : DataType.OBJECT;
    }

    private static final String ZOHO_ENCRYPTION = "zoho.encryption";

    private static final Set<String> CYPHER_FUNCTIONS = Set.of(
            "base64encode", "base64decode", "base32encode", "base32decode", "base64decodetofile",
            "urlencode", "urldecode", "sha512", "sha256", "sha1", "md5",
            "hmacsha256", "hmacsha512", "hmacsha1", "aesencode", "aesdecode",
            "aesencode128", "aesdecode128", "jweencrypt", "jwedecrypt", "jwsencode", "jwsdecode");

    private static final Set<String> AES_CYPHER_FUNCTIONS = Set.of(
            "aesencode", "aesdecode", "aesencode128", "aesdecode128",
            "hmacsha256", "hmacsha1", "hmacsha512", "base64decodetofile");

    private static final Set<String> HMAC_CYPHER_FUNCTIONS = Set.of("hmacsha256", "hmacsha1", "hmacsha512");

    private static final Set<String> AES_KEY_CYPHER_FUNCTIONS = Set.of(
            "aesencode", "aesdecode", "aesencode128", "aesdecode128");

    private static DataType resolveCypherFunction(String methodName, ExpressionContext ctx,
            List<DataType> argTypes, DelugeScriptAnalyser scriptAnalyser)
    {
        FunctionCallContext fnCall = ctx.functionCall();
        IdentifierContext nameCtx  = fnCall.identifier();
        String name = methodName.toLowerCase();
        int startLine = nameCtx.getStart().getLine() - 1;
        int startCol  = nameCtx.getStart().getCharPositionInLine();
        Range nameRange = new Range(new Position(startLine, startCol),
                new Position(startLine, startCol + methodName.length()));
        if (!CYPHER_FUNCTIONS.contains(name))
        {
            Diagnostic d = new Diagnostic(nameRange,
                    "'" + methodName + "' is not a valid function on '" + ZOHO_ENCRYPTION + "'");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.INVALID_METHOD_OR_CONSTANT.code());
            scriptAnalyser.addDiagnostic(d);
            return DataType.OBJECT;
        }
        if (AES_CYPHER_FUNCTIONS.contains(name))
        {
            int argCount = fnCall.expression().size();
            boolean validCount = argCount == 2
                    || (argCount == 3 && (HMAC_CYPHER_FUNCTIONS.contains(name) || AES_KEY_CYPHER_FUNCTIONS.contains(name)))
                    || (argCount == 4 && AES_KEY_CYPHER_FUNCTIONS.contains(name));
            if (!validCount)
            {
                Diagnostic d = new Diagnostic(nameRange, "Function '" + ZOHO_ENCRYPTION + "." + methodName
                        + "' expects 2 argument(s) but " + argCount + " were provided");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.INVALID_METHOD_OR_CONSTANT.code());
                scriptAnalyser.addDiagnostic(d);
            }
            else if (!AES_KEY_CYPHER_FUNCTIONS.contains(name))
            {
                for (int i = 0; i < argCount && i < argTypes.size(); i++)
                {
                    if (!isArgTypeCompatible(DataType.STRING, argTypes.get(i)))
                    {
                        emitArgTypeMismatch(fnCall.expression(i), ZOHO_ENCRYPTION + "." + methodName,
                                i + 1, DataType.STRING, argTypes.get(i), scriptAnalyser);
                    }
                }
            }
        }
        return "base64decodetofile".equals(name) ? DataType.OBJECT : DataType.STRING;
    }

    private static DataType resolvePackagedFunction(String lhsPath, String methodName,
            ExpressionContext ctx, List<DataType> argTypes, DelugeScriptAnalyser scriptAnalyser)
    {
        String[] pathSegments = lhsPath.split("\\.");
        DelugePackagedFunctionNode node = DelugeFunction.getPackagedFunctionNode();
        if (node == null || !node.getName().equals(pathSegments[0]))
        {
            return DataType.OBJECT;
        }

        for (int i = 1; i < pathSegments.length && node != null; i++)
        {
            node = node.getPackageFunctionNode(pathSegments[i]);
        }
        if (node == null)
        {
            return DataType.OBJECT;
        }

        DelugePackagedFunctionNode methodNode = node.getPackageFunctionNode(methodName);
        if (methodNode == null)
        {
            FunctionCallContext fnCall = ctx.functionCall();
            IdentifierContext nameCtx  = fnCall.identifier();
            int startLine = nameCtx.getStart().getLine() - 1;
            int startCol  = nameCtx.getStart().getCharPositionInLine();
            int endCol    = startCol + methodName.length();
            Diagnostic d  = new Diagnostic(
                    new Range(new Position(startLine, startCol), new Position(startLine, endCol)),
                    "'" + methodName + "' is not a valid function on '" + lhsPath + "'");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.INVALID_METHOD_OR_CONSTANT.code());
            scriptAnalyser.addDiagnostic(d);
            return DataType.OBJECT;
        }

        DelugeFunction packageFunction = methodNode.getDelugeFunction();
        if (packageFunction == null)
        {
            return DataType.OBJECT;
        }

        if (packageFunction.isDeprecatedFunction())
        {
            int startLine = ctx.getStart().getLine() - 1;
            int startCol  = ctx.getStart().getCharPositionInLine();
            int endCol    = startCol + packageFunction.getFunctionName().length();
            List<DiagnosticTag> deprecatedTag = new ArrayList<>();
            deprecatedTag.add(DiagnosticTag.Deprecated);
            Diagnostic diagnostic = new Diagnostic(
                    new Range(new Position(startLine, startCol), new Position(startLine, endCol)),
                    "@Deprecated");
            diagnostic.setSeverity(DiagnosticSeverity.Warning);
            diagnostic.setCode(DiagnosticsCodeRegistry.DEPRECATED_USAGE.code());
            diagnostic.setTags(deprecatedTag);
            scriptAnalyser.addDiagnostic(diagnostic);
        }

        List<DelugeFunctionArg> argDefs = packageFunction.getArguments();
        List<ExpressionContext> argExprs = ctx.functionCall().expression();
        if (argDefs != null && !argDefs.isEmpty())
        {

            int minArgs = 0;
            for (DelugeFunctionArg argDef : argDefs)
            {
                if (Boolean.TRUE.equals(argDef.getMandatory()))
                {
                    minArgs++;
                }
            }
            int maxArgs = argDefs.size();
            int actualArgs = argExprs.size();
            if (actualArgs < minArgs || actualArgs > maxArgs)
            {
                FunctionCallContext fnCall = ctx.functionCall();
                IdentifierContext nameCtx  = fnCall.identifier();
                int startLine = nameCtx.getStart().getLine() - 1;
                int startCol  = nameCtx.getStart().getCharPositionInLine();
                int endCol    = startCol + methodName.length();
                String expectedRange = (minArgs == maxArgs)
                        ? String.valueOf(minArgs)
                        : minArgs + " to " + maxArgs;
                Diagnostic countDiag = new Diagnostic(
                        new Range(new Position(startLine, startCol), new Position(startLine, endCol)),
                        "Function '" + lhsPath + "." + methodName + "' expects " + expectedRange
                                + " argument(s) but " + actualArgs + " were provided");
                countDiag.setSeverity(DiagnosticSeverity.Error);
                countDiag.setCode(DiagnosticsCodeRegistry.FUNCTION_ARGUMENT_COUNT.code());
                scriptAnalyser.addDiagnostic(countDiag);
            }
            else if (argTypes != null)
            {

                for (int i = 0; i < argDefs.size() && i < argExprs.size() && i < argTypes.size(); i++)
                {
                    DataType expected = mapBuiltinArgDataType(argDefs.get(i).getDataType());
                    DataType given     = argTypes.get(i);
                    if (!isArgTypeCompatible(expected, given))
                    {
                        emitArgTypeMismatch(argExprs.get(i), lhsPath + "." + methodName,
                                i + 1, expected, given, scriptAnalyser);
                    }
                }
            }

            for (int i = 0; i < argDefs.size() && i < argExprs.size(); i++)
            {
                if (isConnectionNameArg(argDefs.get(i).getName()))
                {
                    validateConnectionArgExpr(argDefs.get(i).getName(), argExprs.get(i), scriptAnalyser);
                }
            }
        }

        return packageFunction.getReturnType() != null ? packageFunction.getReturnType() : DataType.OBJECT;
    }

    private static DataType validateInputSubFormChain(MyFetchEndlessContext mfe,
            DelugeScriptAnalyser scriptAnalyser)
    {
        FormSymbol wfForm = scriptAnalyser.getWorkflowFormSymbol();
        MemberIdentifierContext baseMember = mfe.memberIdentifier(0);
        String baseFieldName = baseMember.getText();
        int sfLine  = baseMember.getStart().getLine() - 1;
        int sfStart = baseMember.getStart().getCharPositionInLine();
        int sfEnd   = sfStart + baseFieldName.length();

        if (isCreatorSystemField(baseFieldName))
        {
            return DataType.OBJECT;
        }

        FieldSymbol baseSym = scriptAnalyser.lookupField(wfForm, baseFieldName);
        if (baseSym == null)
        {
            Diagnostic d = new Diagnostic(
                    new Range(new Position(sfLine, sfStart), new Position(sfLine, sfEnd)),
                    "Field '" + baseFieldName + "' does not exist in this form");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
            scriptAnalyser.addDiagnostic(d);
            return DataType.OBJECT;
        }

        AppSymbolTable appTable = scriptAnalyser.getAppSymbolTable();
        FormSymbol refForm;
        if (baseSym.isSubFormField())
        {
            refForm = resolveSubFormSymbol(baseSym, appTable, scriptAnalyser);
        }
        else if (baseSym.isLookup() && appTable != null)
        {
            refForm = scriptAnalyser.lookupForm(appTable, baseSym.getLookupFormName());
            if (refForm == null)
            {

                Diagnostic d = new Diagnostic(
                        new Range(new Position(sfLine, sfStart), new Position(sfLine, sfEnd)),
                        "Form '" + baseSym.getLookupFormName()
                                + "' referenced by field '" + baseFieldName
                                + "' does not exist in this application");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                scriptAnalyser.addDiagnostic(d);
                return DataType.OBJECT;
            }
        }
        else if (CustomFieldValidator.isCustomField(baseSym))
        {

            return CustomFieldValidator.validate(baseSym, mfe.memberIdentifier(1),
                    CustomFieldValidator.Usage.READ, scriptAnalyser);
        }
        else
        {
            return DataType.OBJECT;
        }

        if (refForm == null)
        {
            return DataType.NVIEW;
        }

        DataType currentType = DataType.NVIEW;
        FormSymbol currentForm = refForm;
        FieldSymbol customField = null;
        for (int i = 1; i < mfe.memberIdentifier().size(); i++)
        {
            MemberIdentifierContext member = mfe.memberIdentifier(i);
            String fieldName = member.getText();
            if (currentForm == null)
            {

                if (currentType == DataType.COMPOSITE) { currentType = DataType.STRING; }
                if (customField != null)
                {
                    currentType = CustomFieldValidator.validate(customField, member,
                            CustomFieldValidator.Usage.READ, scriptAnalyser);
                }
                break;
            }
            if (isCreatorSystemField(fieldName))
            {
                currentType = getSystemFieldDataType(fieldName);
                currentForm = null;
            }
            else
            {
                FieldSymbol fieldSym = scriptAnalyser.lookupField(currentForm, fieldName);
                if (fieldSym == null)
                {
                    int startLine = member.getStart().getLine() - 1;
                    int startCol  = member.getStart().getCharPositionInLine();
                    Diagnostic d = new Diagnostic(
                            new Range(new Position(startLine, startCol),
                                      new Position(startLine, startCol + fieldName.length())),
                            "Field '" + fieldName + "' does not exist in form '"
                                    + currentForm.getLinkName() + "'");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                    scriptAnalyser.addDiagnostic(d);
                    currentForm = null;
                    currentType = DataType.OBJECT;
                }
                else if (fieldSym.isLookup() && appTable != null
                        && getFormFieldDataType(fieldSym) == DataType.LIST)
                {

                    currentType = DataType.LIST;
                    currentForm = null;
                }
                else if (fieldSym.isLookup() && appTable != null)
                {

                    currentType = DataType.NVIEW;
                    currentForm = scriptAnalyser.lookupForm(appTable, fieldSym.getLookupFormName());
                    if (currentForm == null)
                    {
                        int startLine = member.getStart().getLine() - 1;
                        int startCol  = member.getStart().getCharPositionInLine();
                        Diagnostic d = new Diagnostic(
                                new Range(new Position(startLine, startCol),
                                          new Position(startLine, startCol + fieldName.length())),
                                "Form '" + fieldSym.getLookupFormName()
                                        + "' referenced by field '" + fieldName
                                        + "' does not exist in this application");
                        d.setSeverity(DiagnosticSeverity.Error);
                        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                        scriptAnalyser.addDiagnostic(d);
                        currentType = DataType.OBJECT;
                    }
                }
                else
                {
                    currentType = getFormFieldDataType(fieldSym);
                    currentForm = null;
                    customField = CustomFieldValidator.isCustomField(fieldSym) ? fieldSym : null;
                }
            }
        }
        return currentType;
    }

    static FormSymbol resolveSubFormSymbol(FieldSymbol subFormSym, AppSymbolTable appTable,
                                           com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser scriptAnalyser)
    {
        if (scriptAnalyser != null && subFormSym != null && subFormSym.isSubFormField()
                && subFormSym.getLookupFormName() != null)
        {
            scriptAnalyser.recordFormReference(subFormSym.getLookupFormName());
        }
        return resolveSubFormSymbol(subFormSym, appTable);
    }

    public static FormSymbol resolveSubFormSymbol(FieldSymbol subFormSym, AppSymbolTable appTable)
    {
        if (subFormSym == null || !subFormSym.isSubFormField())
        {
            return null;
        }

        if (subFormSym.getLookupFormName() != null && appTable != null)
        {
            return appTable.getForm(subFormSym.getLookupFormName());
        }

        if (subFormSym.hasInlineSubFormFields())
        {
            FormSymbol synthetic = new FormSymbol(null, subFormSym.getLinkName());
            synthetic.setFields(new java.util.HashMap<>(subFormSym.getInlineSubFormFields()));
            return synthetic;
        }
        return null;
    }

    public static FormSymbol resolveRowFormSymbol(DelugeScriptAnalyser scriptAnalyser)
    {
        FormSymbol rowForm = scriptAnalyser.getRowFormSymbol();
        if (rowForm == null)
        {
            FormSymbol mainForm = scriptAnalyser.getWorkflowFormSymbol();
            String subformFieldName = scriptAnalyser.getRowSubformFieldName();
            if (mainForm != null && subformFieldName != null)
            {
                FieldSymbol subField = scriptAnalyser.lookupField(mainForm, subformFieldName);
                rowForm = resolveSubFormSymbol(subField, scriptAnalyser.getAppSymbolTable());
            }
            if (rowForm != null)
            {
                scriptAnalyser.setRowFormSymbol(rowForm);
            }
        }
        if (rowForm != null && !scriptAnalyser.getDeclaredVariables().containsKey("row"))
        {
            Range dummyRange = new Range(new Position(0, 0), new Position(0, 0));
            DeclaredVariable rowVar = new DeclaredVariable(dummyRange, DataType.NVIEW);
            rowVar.setFetchedFormSymbol(rowForm);
            scriptAnalyser.getDeclaredVariables().put("row", rowVar);
        }
        return rowForm;
    }

    static void validateInputFieldAccess(String fieldName, int startLine,
            int fieldStartCol, int fieldEndCol, DelugeScriptAnalyser scriptAnalyser)
    {

        if (isCreatorSystemField(fieldName))
        {
            return;
        }
        FormSymbol wfForm = scriptAnalyser.getWorkflowFormSymbol();
        if (wfForm == null)
        {
            return;
        }
        FieldSymbol fieldSym = scriptAnalyser.lookupField(wfForm, fieldName);
        if (fieldSym == null && !scriptAnalyser.getDeclaredVariables().containsKey(fieldName))
        {
            Diagnostic d = new Diagnostic(
                    new Range(new Position(startLine, fieldStartCol),
                              new Position(startLine, fieldEndCol)),
                    "Field '" + fieldName + "' does not exist in this form");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
            scriptAnalyser.addDiagnostic(d);
        }
        else if (scriptAnalyser.getWorkflowType() == WorkflowType.FORMULA
                && isRestrictedInFormulaContext(fieldSym.getFieldType()))
        {
            Diagnostic d = new Diagnostic(
                    new Range(new Position(startLine, fieldStartCol),
                              new Position(startLine, fieldEndCol)),
                    restrictedFieldMessage(fieldSym.getFieldType()));
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
            scriptAnalyser.addDiagnostic(d);
        }
    }

    private static boolean isInputFieldFetchEndless(MyFetchEndlessContext mfe)
    {
        return mfe != null
                && mfe.identifier() != null
                && "input".equals(mfe.identifier().getText())
                && mfe.memberIdentifier().size() == 1;
    }

    private static DataType validateInputFetchEndless(MyFetchEndlessContext mfe,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (!isInputFieldFetchEndless(mfe))
        {
            return null;
        }
        MemberIdentifierContext fieldMember = mfe.memberIdentifier(0);
        String fieldName  = fieldMember.getText();
        int startLine     = fieldMember.getStart().getLine() - 1;
        int fieldStartCol = fieldMember.getStart().getCharPositionInLine();
        int fieldEndCol   = fieldStartCol + fieldName.length();

        FormSymbol wfForm = scriptAnalyser.getWorkflowFormSymbol();

        if (wfForm != null)
        {

            validateInputFieldAccess(fieldName, startLine, fieldStartCol, fieldEndCol, scriptAnalyser);
            if (scriptAnalyser.getAppSymbolTable() != null && scriptAnalyser.getDocumentURI() != null)
            {
                scriptAnalyser.getAppSymbolTable().recordFieldReference(
                        scriptAnalyser.getDocumentURI(), wfForm.getLinkName(), fieldName);
            }
            FieldSymbol fieldSym = scriptAnalyser.lookupField(wfForm, fieldName);

            if (fieldSym == null && isCreatorSystemField(fieldName))
            {

                return getSystemFieldDataType(fieldName);
            }
            return (fieldSym != null)
                    ? getFormFieldDataType(fieldSym)
                    : (scriptAnalyser != null && scriptAnalyser.getDeclaredVariables().containsKey(fieldName))
                            ? scriptAnalyser.getDeclaredVariables().get(fieldName).getDatatype()
                            : DataType.OBJECT;
        }

        Map<String, DeclaredVariable> funcParams = scriptAnalyser.getFunctionParameters();
        if (!funcParams.isEmpty())
        {
            DeclaredVariable param = funcParams.get(fieldName);
            if (param == null)
            {
                Diagnostic d = new Diagnostic(
                        new Range(new Position(startLine, fieldStartCol),
                                  new Position(startLine, fieldEndCol)),
                        "Parameter '" + fieldName + "' is not defined in this function");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                scriptAnalyser.addDiagnostic(d);
                return DataType.OBJECT;
            }
            return param.getDatatype();
        }

        DeclaredVariable pageParam = scriptAnalyser.getDeclaredVariables().get(fieldName);
        if (pageParam != null)
        {
            return pageParam.getDatatype();
        }
        if (!scriptAnalyser.getDeclaredVariables().isEmpty())
        {
            Diagnostic d = new Diagnostic(
                    new Range(new Position(startLine, fieldStartCol),
                              new Position(startLine, fieldEndCol)),
                    "Variable '" + fieldName + "' is not defined");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
            scriptAnalyser.addDiagnostic(d);
            return DataType.OBJECT;
        }

        return DataType.OBJECT;
    }

    public static boolean isTypedListExpression(ExpressionContext expr, DelugeScriptAnalyser scriptAnalyser)
    {
        if (expr == null)
        {
            return false;
        }
        if (expr.bracketExpression() != null)
        {
            return isTypedListExpression(expr.bracketExpression().expression(), scriptAnalyser);
        }
        if (expr.DOT_SYMBOL() != null && expr.functionCall() != null && expr.functionCall().identifier() != null)
        {
            String name = expr.functionCall().identifier().getText();
            return "getAll".equalsIgnoreCase(name)
                    || ("distinct".equalsIgnoreCase(name) && !expr.functionCall().expression().isEmpty());
        }
        if (expr.callOrAccess() != null && expr.callOrAccess().fetchStatement() != null)
        {

            var fetch = expr.callOrAccess().fetchStatement();
            String name = null;
            boolean hasArgument = false;
            if (fetch.functionCall() != null && fetch.functionCall().identifier() != null)
            {
                name = fetch.functionCall().identifier().getText();
                hasArgument = !fetch.functionCall().expression().isEmpty();
            }
            else if (fetch.IDENTIFIER() != null)
            {
                name = fetch.IDENTIFIER().getText();
                hasArgument = fetch.myFetchEndless() != null;
            }
            return "getAll".equalsIgnoreCase(name) || ("distinct".equalsIgnoreCase(name) && hasArgument);
        }
        return false;
    }

    public static FormSymbol resolveFetchedFormFromExpression(ExpressionContext expr,
            DelugeScriptAnalyser scriptAnalyser)
    {

        FormSymbol subFormSym = resolveSubFormRowSymbol(expr, scriptAnalyser);
        if (subFormSym != null) { return subFormSym; }

        if (expr == null || expr.children == null || expr.children.size() != 1)
        {
            return null;
        }
        ParseTree child = expr.children.get(0);

        if (child instanceof CallOrAccessContext)
        {
            CallOrAccessContext coa = (CallOrAccessContext) child;
            if (coa.fetchStatement() != null)
            {
                return resolveFetchedFormFromFetchStatement(coa.fetchStatement(), scriptAnalyser);
            }
            if (coa.myFetchEndless() != null)
            {
                child = coa.myFetchEndless();
            }
            else
            {
                return null;
            }
        }
        if (child instanceof FetchStatementContext)
        {
            return resolveFetchedFormFromFetchStatement((FetchStatementContext) child, scriptAnalyser);
        }

        if (child instanceof MyFetchEndlessContext)
        {
            MyFetchEndlessContext mfe = (MyFetchEndlessContext) child;
            if (mfe.identifier() != null && !mfe.memberIdentifier().isEmpty()
                    && "input".equalsIgnoreCase(mfe.identifier().getText()))
            {
                FormSymbol wfForm = scriptAnalyser.getWorkflowFormSymbol();
                if (wfForm != null)
                {
                    AppSymbolTable appTable = scriptAnalyser.getAppSymbolTable();
                    FormSymbol currentForm = wfForm;
                    FormSymbol lastForm    = null;
                    for (MemberIdentifierContext member : mfe.memberIdentifier())
                    {
                        if (currentForm == null) { lastForm = null; break; }
                        FieldSymbol fieldSym = scriptAnalyser.lookupField(currentForm, member.getText());
                        if (fieldSym == null) { lastForm = null; break; }
                        if (fieldSym.isSubFormField())
                        {
                            lastForm    = resolveSubFormSymbol(fieldSym, appTable);
                            currentForm = lastForm;
                        }
                        else
                        {
                            lastForm = null;
                            break;
                        }
                    }
                    if (lastForm != null) { return lastForm; }
                }
            }

            if (mfe.identifier() != null && !mfe.memberIdentifier().isEmpty())
            {
                DeclaredVariable baseVar = scriptAnalyser.getDeclaredVariables()
                        .get(mfe.identifier().getText());
                if (baseVar != null && baseVar.getFetchedFormSymbol() != null)
                {
                    AppSymbolTable appTable = scriptAnalyser.getAppSymbolTable();
                    FormSymbol currentForm  = baseVar.getFetchedFormSymbol();
                    for (MemberIdentifierContext member : mfe.memberIdentifier())
                    {
                        if (currentForm == null) { return null; }
                        FieldSymbol fieldSym = scriptAnalyser.lookupField(currentForm, member.getText());
                        if (fieldSym == null || appTable == null)
                        {
                            return null;
                        }
                        if (fieldSym.isSubFormField())
                        {
                            return resolveSubFormSymbol(fieldSym, appTable, scriptAnalyser);
                        }
                        if (mfe.memberIdentifier().size() == 1 && isSingleLookupField(fieldSym))
                        {
                            return scriptAnalyser.lookupForm(appTable, fieldSym.getLookupFormName());
                        }
                        return null;
                    }
                    return null;
                }
            }

            if (mfe.identifier() != null && mfe.memberIdentifier().isEmpty())
            {
                DeclaredVariable srcVar = scriptAnalyser.getDeclaredVariables()
                        .get(mfe.identifier().getText());
                if (srcVar != null)
                {
                    return srcVar.getFetchedFormSymbol();
                }
            }
        }
        return null;
    }

    private static DataType reportRecordNotFetched(MyFetchEndlessContext mfe, DelugeScriptAnalyser scriptAnalyser)
    {
        MemberIdentifierContext firstMember = mfe.memberIdentifier(0);
        int startLine = firstMember.getStart().getLine() - 1;
        int startCol  = firstMember.getStart().getCharPositionInLine();
        Diagnostic d  = new Diagnostic(
                new Range(new Position(startLine, startCol),
                          new Position(startLine, startCol + firstMember.getText().length())),
                "Invalid collection object found: '" + mfe.identifier().getText()
                        + "' is not a fetched record. "
                        + "Use a fetch statement to load the linked record first.");
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.RECORD_NOT_FETCHED.code());
        scriptAnalyser.addDiagnostic(d);
        return DataType.OBJECT;
    }

    public static boolean isLookupIdArgument(ExpressionContext expr, DelugeScriptAnalyser scriptAnalyser)
    {
        if (expr == null || expr.getChildCount() != 1)
        {
            return false;
        }
        MyFetchEndlessContext mfe = exprMfe(expr);
        if (mfe == null || mfe.identifier() == null || mfe.memberIdentifier().size() > 1)
        {
            return false;
        }
        String base = mfe.identifier().getText();
        DeclaredVariable var = scriptAnalyser.getDeclaredVariables().get(base);
        FormSymbol form;
        String fieldName;
        if (mfe.memberIdentifier().isEmpty())
        {
            if (var != null)
            {
                return var.isLookupValue() || var.isLookupElement();
            }
            form = scriptAnalyser.getWorkflowFormSymbol();
            fieldName = base;
        }
        else
        {
            fieldName = mfe.memberIdentifier(0).getText();
            if ("input".equalsIgnoreCase(base) && var == null)
            {
                form = scriptAnalyser.getWorkflowFormSymbol();
            }
            else if ("row".equalsIgnoreCase(base) && var == null)
            {
                form = scriptAnalyser.getRowFormSymbol();
            }
            else
            {
                form = var != null ? var.getFetchedFormSymbol() : null;
            }
        }
        FieldSymbol field = form != null ? form.getField(fieldName) : null;
        return field != null && field.isLookup() && !field.isSubFormField();
    }

    private static boolean isSingleLookupField(FieldSymbol fieldSym)
    {
        return fieldSym.isLookup() && fieldSym.getLookupFormName() != null
                && getFormFieldDataType(fieldSym) != DataType.LIST;
    }

    public static boolean isRecordLookupValue(ExpressionContext expr, DelugeScriptAnalyser scriptAnalyser)
    {
        if (expr == null || expr.children == null || expr.children.size() != 1)
        {
            return false;
        }
        ParseTree child = expr.children.get(0);
        if (child instanceof CallOrAccessContext)
        {
            child = ((CallOrAccessContext) child).myFetchEndless();
        }
        if (!(child instanceof MyFetchEndlessContext))
        {
            return false;
        }
        MyFetchEndlessContext mfe = (MyFetchEndlessContext) child;
        if (mfe.identifier() == null)
        {
            return false;
        }
        DeclaredVariable baseVar = scriptAnalyser.getDeclaredVariables().get(mfe.identifier().getText());
        if (baseVar == null || baseVar.getFetchedFormSymbol() == null)
        {
            return false;
        }
        if (mfe.memberIdentifier().isEmpty())
        {
            return baseVar.isLookupValue();
        }
        if (mfe.memberIdentifier().size() != 1)
        {
            return false;
        }
        FieldSymbol fieldSym = baseVar.getFetchedFormSymbol().getField(mfe.memberIdentifier(0).getText());
        return fieldSym != null && !fieldSym.isSubFormField() && isSingleLookupField(fieldSym);
    }

    private static FormSymbol resolveFetchedFormFromFetchStatement(FetchStatementContext ctx,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (ctx == null)
        {
            return null;
        }

        if (ctx.fetchData() != null && ctx.functionCall() == null)
        {
            FetchDataSimpleContext fds = ctx.fetchData().fetchDataSimple();
            if (fds != null)
            {
                return resolveFetchedForm(fds.myFetchEndless(), scriptAnalyser);
            }
        }
        return null;
    }

    public static FormSymbol resolveSubFormRowSymbol(ExpressionContext expr,
            DelugeScriptAnalyser scriptAnalyser) {
        if (expr == null || expr.DOT_SYMBOL() == null || expr.functionCall() == null) {
            return null;
        }
        ExpressionContext lhsExpr = expr.expression(0);
        if (lhsExpr == null) { return null; }

        String formName = null;
        if (exprMfe(lhsExpr) != null) {
            MyFetchEndlessContext mfe = exprMfe(lhsExpr);
            if (mfe.identifier() != null && mfe.memberIdentifier().isEmpty()) {
                formName = mfe.identifier().getText();
            }
        }
        if (formName == null) { return null; }

        AppSymbolTable appTable = scriptAnalyser.getAppSymbolTable();
        if (appTable == null) { return null; }

        FormSymbol referencedForm = scriptAnalyser.lookupForm(appTable, formName);
        if (referencedForm == null) { return null; }

        String subFormFieldName = expr.functionCall().identifier().getText();
        FieldSymbol subFormField = scriptAnalyser.lookupField(referencedForm, subFormFieldName);
        if (subFormField == null || !subFormField.isSubFormField()) { return null; }

        return resolveSubFormSymbol(subFormField, appTable);
    }

    public static DataType validateFetchStatement(FetchStatementContext ctx,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (ctx == null)
        {
            return DataType.OBJECT;
        }

        if (scriptAnalyser.getWorkflowType() == WorkflowType.FORMULA)
        {
            emitFormulaRestrictionDiagnostic(ctx, "Fetch statements are not supported in formula field expressions", scriptAnalyser);
            return DataType.OBJECT;
        }

        if (ctx.fetchData() != null)
        {
            return validateFetchData(ctx, scriptAnalyser);
        }

        FetchDataSimpleContext fds = ctx.fetchDataSimple();
        if (fds != null)
        {
            FormSymbol fetchedForm = resolveFetchedFormAndVisitCriteria(fds, scriptAnalyser);

            if (ctx.IDENTIFIER() != null)
            {

                String fnName = ctx.IDENTIFIER().getText();
                if (ctx.myFetchEndless() != null)
                {

                    validateFetchedField(ctx.myFetchEndless(), fetchedForm, scriptAnalyser);
                }
                if (reportUnsupportedAggregateAlias(ctx.IDENTIFIER().getSymbol(), scriptAnalyser))
                {
                    return DataType.NUMBER;
                }

                return isFetchAggregateFunction(fnName) ? DataType.NUMBER : DataType.LIST;
            }

            if (ctx.myFetchEndless() != null)
            {
                validateFetchedField(ctx.myFetchEndless(), fetchedForm, scriptAnalyser);
                if (ctx.functionCall() != null)
                {
                    String fnName = ctx.functionCall().identifier().getText();
                    List<DataType> fieldFnArgTypes = visitFunctionCallArgs(ctx.functionCall(), scriptAnalyser);
                    if (isFetchAggregateFunction(fnName))
                    {
                        return DataType.NUMBER;
                    }

                    if ("getall".equalsIgnoreCase(fnName))
                    {
                        return DataType.LIST;
                    }
                    return resolveBuiltInMethod(fnName, DataType.LIST, ctx.functionCall(),
                            fieldFnArgTypes, scriptAnalyser);
                }
                return DataType.LIST;
            }
        }

        return DataType.OBJECT;
    }

    public static void validateDeleteStatement(DeleteStatementContext ctx,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (ctx == null)
        {
            return;
        }
        FetchDataSimpleContext fds = ctx.fetchDataSimple();
        if (fds == null)
        {
            return;
        }
        resolveFetchedFormAndVisitCriteria(fds, scriptAnalyser);
    }

    public static void validateInsertTaskStatement(InsertTaskStatementContext ctx,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (ctx == null)
        {
            return;
        }
        validateInsertTask(ctx.insertTask(), scriptAnalyser);
    }

    public static void validateInsertTask(InsertTaskContext task, DelugeScriptAnalyser scriptAnalyser)
    {
        if (task == null)
        {
            return;
        }

        FetchEndlessContext formFetchEndless = task.fetchEndless();
        FormSymbol targetForm = resolveFormFromFetchEndless(formFetchEndless, scriptAnalyser);
        if (targetForm != null && targetForm.isStateless() && formFetchEndless != null)
        {
            emitStatelessFormDiagnostic(formFetchEndless, "Insert Record is not applicable for stateless form",
                    scriptAnalyser);
        }

        for (AddRecordTaskContext art : task.addRecordTask())
        {
            validateAddRecordTask(art, targetForm, scriptAnalyser);
        }
    }

    public static void validateUpdateMultiColumnStatement(UpdateMultiColumnStatementContext ctx,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (ctx == null)
        {
            return;
        }

        FetchEndlessContext formFetchEndless = ctx.fetchEndless();
        FormSymbol targetForm = resolveFormFromFetchEndless(formFetchEndless, scriptAnalyser);
        if (targetForm != null && targetForm.isStateless() && formFetchEndless != null)
        {
            emitStatelessFormDiagnostic(formFetchEndless, "Update MultiColumn is not applicable for stateless form",
                    scriptAnalyser);
        }

        ExpressionContext criteria = ctx.expression();
        if (criteria != null)
        {
            visitCriteriaWithFormContext(criteria, targetForm, scriptAnalyser);
        }

        for (AddRecordTaskContext art : ctx.addRecordTask())
        {
            validateAddRecordTask(art, targetForm, true, scriptAnalyser);
        }
    }

    public static void validateFtpTask(FtpTaskContext ctx, DelugeScriptAnalyser scriptAnalyser)
    {
        if (ctx == null)
        {
            return;
        }
        for (FtpAssignmentContext assignment : ctx.ftpAssignment())
        {
            FtpConnectionAssignmentContext connectionCtx = assignment.ftpConnectionAssignment();
            if (connectionCtx != null)
            {
                validateConnectionReference(connectionCtx, scriptAnalyser);
            }
        }
    }

    public static void validateSftpTask(SftpTaskContext ctx, DelugeScriptAnalyser scriptAnalyser)
    {
        if (ctx == null)
        {
            return;
        }
        for (SftpAssignmentContext assignment : ctx.sftpAssignment())
        {
            FtpConnectionAssignmentContext connectionCtx = assignment.ftpConnectionAssignment();
            if (connectionCtx != null)
            {
                validateConnectionReference(connectionCtx, scriptAnalyser);
            }
        }
    }

    private static DataType visitInvokeUrlValue(ExpressionContext expr, DelugeScriptAnalyser scriptAnalyser)
    {
        DataType type = scriptAnalyser.visitExpression(expr);
        CollectionExpressionContext lit = expr.collectionExpression();
        if (type == DataType.COLLECTION && lit != null && lit.OPEN_CURLY_BRACE_SYMBOL() != null
                && !lit.expression().isEmpty()
                && lit.expression().stream().allMatch(e -> e.COLON_SYMBOL() != null))
        {
            return DataType.MAP;
        }
        return type;
    }

    public static void validateInvokeUrlTask(InvokeurlStatementContext ctx,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (ctx != null)
        {
            validateInvokeUrlTask(ctx.invokeurlTask(), scriptAnalyser);
        }
    }

    public static void validateInvokeUrlTask(InvokeurlTaskContext task,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (task == null)
        {
            return;
        }

        ExpressionContext urlExpr          = null;
        ExpressionContext parametersExpr   = null;
        ExpressionContext headersExpr      = null;
        ExpressionContext bodyExpr         = null;
        ExpressionContext filesExpr        = null;
        ExpressionContext contentTypeExpr  = null;
        ExpressionContext detailedExpr     = null;
        ExpressionContext respDecodingExpr = null;

        ParserRuleContext parametersCtx  = null;
        ParserRuleContext headersCtx     = null;
        ParserRuleContext bodyCtx        = null;
        ParserRuleContext filesCtx       = null;
        ParserRuleContext contentTypeCtx = null;
        InvokeurlConnectionAssignmentContext connectionCtx = null;

        for (InvokeurlAssignmentContext assignment : task.invokeurlAssignment())
        {
            if (assignment.urlContent() != null
                    && assignment.urlContent().invokeurlUrlAssignment() != null)
            {
                urlExpr = assignment.urlContent().invokeurlUrlAssignment().expression();
            }
            else if (assignment.invokeurlParametersAssignment() != null)
            {
                parametersExpr = assignment.invokeurlParametersAssignment().expression();
                parametersCtx  = assignment.invokeurlParametersAssignment();
            }
            else if (assignment.invokeurlHeaderAssignment() != null)
            {
                headersExpr = assignment.invokeurlHeaderAssignment().expression();
                headersCtx  = assignment.invokeurlHeaderAssignment();
            }
            else if (assignment.invokeurlBodyAssignment() != null)
            {
                bodyExpr = assignment.invokeurlBodyAssignment().expression();
                bodyCtx  = assignment.invokeurlBodyAssignment();
            }
            else if (assignment.invokeurlFilesAssignment() != null)
            {
                filesExpr = assignment.invokeurlFilesAssignment().expression();
                filesCtx  = assignment.invokeurlFilesAssignment();
            }
            else if (assignment.invokeurlContentTypeAssignment() != null)
            {
                contentTypeExpr = assignment.invokeurlContentTypeAssignment().expression();
                contentTypeCtx  = assignment.invokeurlContentTypeAssignment();
            }
            else if (assignment.invokeurlDetailedAssignment() != null)
            {
                detailedExpr = assignment.invokeurlDetailedAssignment().expression();
            }
            else if (assignment.invokeurlResponseDecodingAssignment() != null)
            {
                respDecodingExpr = assignment.invokeurlResponseDecodingAssignment().expression();
            }
            else if (assignment.invokeurlConnectionAssignment() != null)
            {
                connectionCtx = assignment.invokeurlConnectionAssignment();
            }
        }

        validateConnectionReference(connectionCtx, scriptAnalyser);

        if (bodyExpr != null && (contentTypeCtx != null || parametersCtx != null))
        {
            scriptAnalyser.addDiagnostics(bodyCtx,
                    "'body' cannot be used together with 'parameters' or 'content-type'");
        }
        else if (bodyExpr != null)
        {
            DataType bodyType = visitInvokeUrlValue(bodyExpr, scriptAnalyser);
            if (bodyType != DataType.MAP && bodyType != DataType.STRING
                    && bodyType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(bodyCtx,
                        "invokeurl 'body' must be MAP or TEXT, got " + bodyType.name());
            }
        }

        if (contentTypeCtx != null)
        {

            if (parametersCtx == null)
            {
                scriptAnalyser.addDiagnostics(contentTypeCtx,
                        "invokeurl 'parameters' is required when 'content-type' is specified");
            }

            if (filesCtx != null)
            {
                scriptAnalyser.addDiagnostics(filesCtx,
                        "invokeurl 'files' cannot be used with 'content-type'; pass files via 'parameters'");
            }

            String contentTypeLiteral = null;
            if (isStringLiteralExpr(contentTypeExpr))
            {
                contentTypeLiteral = stripQuotes(contentTypeExpr.getText());
            }
            else
            {
                DataType ctType = scriptAnalyser.visitExpression(contentTypeExpr);
                if (ctType != DataType.STRING && ctType != DataType.OBJECT)
                {
                    scriptAnalyser.addDiagnostics(contentTypeCtx,
                            "invokeurl 'content-type' must be TEXT, got " + ctType.name());
                }
            }

            if (parametersExpr != null)
            {
                DataType paramsType = visitInvokeUrlValue(parametersExpr, scriptAnalyser);
                if (!isValidParamsType(contentTypeLiteral, paramsType))
                {
                    String expected = expectedParamsType(contentTypeLiteral);
                    scriptAnalyser.addDiagnostics(parametersCtx,
                            "invokeurl 'parameters' must be " + expected + " for content-type '"
                            + (contentTypeLiteral != null ? contentTypeLiteral : "<dynamic>")
                            + "', got " + paramsType.name());
                }
            }
        }
        else
        {

            if (parametersExpr != null)
            {
                DataType paramsType = visitInvokeUrlValue(parametersExpr, scriptAnalyser);
                if (paramsType != DataType.MAP && paramsType != DataType.LIST
                        && paramsType != DataType.STRING && paramsType != DataType.OBJECT)
                {
                    scriptAnalyser.addDiagnostics(parametersCtx,
                            "invokeurl 'parameters' must be MAP or TEXT, got " + paramsType.name());
                }
            }

            if (filesExpr != null)
            {
                DataType filesType = scriptAnalyser.visitExpression(filesExpr);
                if (filesType != DataType.LIST && filesType != DataType.MAP
                        && filesType != DataType.STRING && filesType != DataType.OBJECT)
                {
                    scriptAnalyser.addDiagnostics(filesCtx,
                            "invokeurl 'files' must be LIST or MAP, got " + filesType.name());
                }
            }
        }

        if (headersExpr != null)
        {
            DataType headersType = visitInvokeUrlValue(headersExpr, scriptAnalyser);
            if (headersType != DataType.MAP && headersType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(headersCtx,
                        "invokeurl 'headers' must be MAP, got " + headersType.name());
            }
        }

        if (urlExpr != null)
        {
            DataType urlType = scriptAnalyser.visitExpression(urlExpr);
            if (urlType != DataType.STRING && urlType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(urlExpr,
                        "invokeurl 'url' must be TEXT, got " + urlType.name());
            }
        }

        if (detailedExpr != null)
        {
            DataType detailedType = scriptAnalyser.visitExpression(detailedExpr);
            if (detailedType != DataType.BOOLEAN && detailedType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(detailedExpr,
                        "invokeurl 'detailed' must be BOOLEAN, got " + detailedType.name());
            }
        }

        if (respDecodingExpr != null)
        {
            DataType respDecodingType = scriptAnalyser.visitExpression(respDecodingExpr);
            if (respDecodingType != DataType.STRING && respDecodingType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(respDecodingExpr,
                        "invokeurl 'response-decoding' must be TEXT, got " + respDecodingType.name());
            }
        }
    }

    private static void validateConnectionReference(
            ConnectionExpressionContext connExpr, DelugeScriptAnalyser scriptAnalyser)
    {
        if (connExpr == null || connExpr.DOUBLE_QOUTE_CONSTANT() == null)
        {
            return;
        }
        emitConnectionNotExistIfMissing(stripQuotes(connExpr.getText()), connExpr, scriptAnalyser);
    }

    private static void validateConnectionReference(
            InvokeurlConnectionAssignmentContext connectionCtx, DelugeScriptAnalyser scriptAnalyser)
    {
        if (connectionCtx != null)
        {
            ConnectionExpressionContext connExpr = connectionCtx.connectionExpression();

            if (connExpr != null && connExpr.DOUBLE_QOUTE_CONSTANT() == null)
            {
                scriptAnalyser.addDiagnostics(connExpr, "The 'connection' value '" + connExpr.getText()
                        + "' must be the connection link name as a string literal, e.g. connection: \"my_connection\"");
                return;
            }
            validateConnectionReference(connExpr, scriptAnalyser);
        }
    }

    private static void validateConnectionReference(
            FtpConnectionAssignmentContext connectionCtx, DelugeScriptAnalyser scriptAnalyser)
    {
        if (connectionCtx != null)
        {
            validateConnectionReference(connectionCtx.connectionExpression(), scriptAnalyser);
        }
    }

    private static void validateConnectionArgExpr(String argName, ExpressionContext expr,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (expr == null)
        {
            return;
        }
        if (!isStringLiteralExpr(expr))
        {

            if (CONNECTION_NAME_ARGS.contains(argName.toLowerCase()))
            {
                scriptAnalyser.addDiagnostics(expr, "The '" + argName + "' value '" + expr.getText()
                        + "' must be the connection link name as a string literal");
            }
            return;
        }
        emitConnectionNotExistIfMissing(stripQuotes(expr.getText()), expr, scriptAnalyser);
    }

    private static final java.util.Set<String> CONNECTION_NAME_ARGS = java.util.Set.of(
            "connection", "connections", "connectionname", "connection_linkname", "connectionlinkname");

    private static boolean isConnectionNameArg(String argName)
    {
        return argName != null && argName.toLowerCase().contains("connection");
    }

    private static void emitConnectionNotExistIfMissing(String connectionName,
            ParserRuleContext anchor, DelugeScriptAnalyser scriptAnalyser)
    {
        AppSymbolTable appTable = scriptAnalyser.getAppSymbolTable();
        scriptAnalyser.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.CONNECTION, connectionName);
        if (appTable != null && !appTable.hasConnection(connectionName))
        {
            int line     = anchor.getStart().getLine() - 1;
            int startCol = anchor.getStart().getCharPositionInLine();
            int endCol   = startCol + anchor.getText().length();
            Diagnostic d = new Diagnostic(
                    new Range(new Position(line, startCol), new Position(line, endCol)),
                    "Connection '" + connectionName + "' does not exist");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.CONNECTION_NOT_FOUND.code());
            scriptAnalyser.addDiagnostic(d);
        }
    }

    private static boolean isStringLiteralExpr(ExpressionContext expr)
    {
        return expr != null && expr.getText().startsWith("\"");
    }

    private static String stripQuotes(String text)
    {
        if (text != null && text.length() >= 2 && text.startsWith("\"") && text.endsWith("\""))
        {
            return text.substring(1, text.length() - 1);
        }
        return text;
    }

    private static boolean isValidParamsType(String contentTypeLiteral, DataType paramsType)
    {
        if (paramsType == DataType.OBJECT)
        {
            return true;
        }
        if (contentTypeLiteral == null)
        {

            return paramsType == DataType.MAP || paramsType == DataType.LIST
                    || paramsType == DataType.STRING;
        }
        String ct = contentTypeLiteral.toLowerCase();
        if ("multipart/form-data".equals(ct))
        {
            return paramsType == DataType.MAP || paramsType == DataType.LIST;
        }
        if ("application/x-www-form-urlencoded".equals(ct))
        {
            return paramsType == DataType.MAP || paramsType == DataType.LIST
                    || paramsType == DataType.STRING;
        }
        if ("application/octet-stream".equals(ct))
        {

            return false;
        }

        return paramsType == DataType.STRING || paramsType == DataType.MAP;
    }

    private static String expectedParamsType(String contentTypeLiteral)
    {
        if (contentTypeLiteral == null)
        {
            return "MAP, LIST, or TEXT";
        }
        String ct = contentTypeLiteral.toLowerCase();
        if ("multipart/form-data".equals(ct))
        {
            return "MAP or LIST";
        }
        if ("application/x-www-form-urlencoded".equals(ct))
        {
            return "MAP, LIST, or TEXT";
        }
        if ("application/octet-stream".equals(ct))
        {
            return "FILE";
        }
        return "TEXT or MAP";
    }

    public static void validateInvokeApiTask(InvokeapiStatementContext ctx,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (ctx != null)
        {
            validateInvokeApiTask(ctx.invokeapiTask(), scriptAnalyser);
        }
    }

    public static void validateInvokeApiTask(InvokeapiTaskContext task,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (task == null)
        {
            return;
        }

        ExpressionContext serviceExpr      = null;
        ExpressionContext pathExpr         = null;
        ExpressionContext parametersExpr   = null;
        ExpressionContext bodyExpr         = null;
        ExpressionContext headersExpr      = null;
        ExpressionContext respDecodingExpr = null;

        ParserRuleContext serviceCtx      = null;
        ParserRuleContext pathCtx         = null;
        ParserRuleContext parametersCtx   = null;
        ParserRuleContext bodyCtx         = null;
        ParserRuleContext headersCtx      = null;
        InvokeurlConnectionAssignmentContext connectionCtx = null;

        for (InvokeapiAssignmentContext assignment : task.invokeapiAssignment())
        {
            if (assignment.invokeapiServiceAssignment() != null)
            {
                serviceExpr = assignment.invokeapiServiceAssignment().expression();
                serviceCtx  = assignment.invokeapiServiceAssignment();
            }
            else if (assignment.invokeapiPathAssignment() != null)
            {
                pathExpr = assignment.invokeapiPathAssignment().expression();
                pathCtx  = assignment.invokeapiPathAssignment();
            }
            else if (assignment.invokeurlParametersAssignment() != null)
            {
                parametersExpr = assignment.invokeurlParametersAssignment().expression();
                parametersCtx  = assignment.invokeurlParametersAssignment();
            }
            else if (assignment.invokeapiBodyAssignment() != null)
            {
                bodyExpr = assignment.invokeapiBodyAssignment().expression();
                bodyCtx  = assignment.invokeapiBodyAssignment();
            }
            else if (assignment.invokeurlHeaderAssignment() != null)
            {
                headersExpr = assignment.invokeurlHeaderAssignment().expression();
                headersCtx  = assignment.invokeurlHeaderAssignment();
            }
            else if (assignment.invokeurlConnectionAssignment() != null)
            {
                connectionCtx = assignment.invokeurlConnectionAssignment();
            }
            else if (assignment.invokeurlResponseDecodingAssignment() != null)
            {
                respDecodingExpr = assignment.invokeurlResponseDecodingAssignment().expression();
            }
        }

        if (serviceExpr != null)
        {
            if (isStringLiteralExpr(serviceExpr))
            {
                scriptAnalyser.addDiagnostics(serviceCtx,
                        "invokeapi 'service' must be a service identifier, not a string constant");
            }
            else
            {
                scriptAnalyser.visitExpression(serviceExpr);
            }
        }

        if (pathExpr == null)
        {

            ParserRuleContext errorCtx = (serviceCtx != null) ? serviceCtx : task;
            scriptAnalyser.addDiagnostics(errorCtx,
                    "invokeapi 'path' is mandatory");
        }
        else
        {
            DataType pathType = scriptAnalyser.visitExpression(pathExpr);
            if (pathType != DataType.STRING && pathType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(pathCtx,
                        "invokeapi 'path' must be TEXT, got " + pathType.name());
            }
        }

        if (connectionCtx == null)
        {
            ParserRuleContext errorCtx = (pathCtx != null) ? pathCtx
                    : (serviceCtx != null) ? serviceCtx : task;
            scriptAnalyser.addDiagnostics(errorCtx,
                    "invokeapi 'connection' is mandatory");
        }
        else
        {
            validateConnectionReference(connectionCtx, scriptAnalyser);
        }

        if (headersExpr != null)
        {
            DataType headersType = scriptAnalyser.visitExpression(headersExpr);
            if (headersType != DataType.MAP && headersType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(headersCtx,
                        "invokeapi 'headers' must be MAP, got " + headersType.name());
            }
        }

        if (bodyExpr != null)
        {
            String contentTypeLiteral = extractContentTypeLiteralFromHeaders(headersExpr);
            DataType bodyType = scriptAnalyser.visitExpression(bodyExpr);
            if (!isValidBodyTypeForContentType(contentTypeLiteral, bodyType))
            {
                String expected = expectedBodyType(contentTypeLiteral);
                scriptAnalyser.addDiagnostics(bodyCtx,
                        "invokeapi 'body' must be " + expected
                        + (contentTypeLiteral != null ? " for content-type '" + contentTypeLiteral + "'" : "")
                        + ", got " + bodyType.name());
            }
        }

        if (parametersExpr != null)
        {
            DataType paramsType = scriptAnalyser.visitExpression(parametersExpr);
            if (paramsType != DataType.MAP && paramsType != DataType.LIST
                    && paramsType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(parametersCtx,
                        "invokeapi 'parameters' must be MAP or LIST, got " + paramsType.name());
            }
        }

        if (respDecodingExpr != null)
        {
            DataType respType = scriptAnalyser.visitExpression(respDecodingExpr);
            if (respType != DataType.STRING && respType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(respDecodingExpr,
                        "invokeapi 'response-decoding' must be TEXT, got " + respType.name());
            }
        }
    }

    private static String extractContentTypeLiteralFromHeaders(ExpressionContext headersExpr)
    {
        if (headersExpr == null)
        {
            return null;
        }

        return findContentTypeInParseTree(headersExpr);
    }

    private static String findContentTypeInParseTree(org.antlr.v4.runtime.tree.ParseTree node)
    {
        if (node == null)
        {
            return null;
        }
        int childCount = node.getChildCount();

        for (int i = 0; i < childCount; i++)
        {
            org.antlr.v4.runtime.tree.ParseTree child = node.getChild(i);
            String text = child.getText();

            if ("\"content-type\"".equals(text))
            {

                if (i + 2 < childCount)
                {
                    String valueText = node.getChild(i + 2).getText();
                    if (valueText.startsWith("\"") && valueText.endsWith("\"")
                            && valueText.length() >= 2)
                    {
                        return valueText.substring(1, valueText.length() - 1);
                    }
                }
                return null;
            }
            String result = findContentTypeInParseTree(child);
            if (result != null)
            {
                return result;
            }
        }
        return null;
    }

    private static boolean isValidBodyTypeForContentType(String contentTypeLiteral, DataType bodyType)
    {
        if (bodyType == DataType.OBJECT)
        {
            return true;
        }
        if (contentTypeLiteral == null)
        {
            return bodyType == DataType.MAP || bodyType == DataType.LIST || bodyType == DataType.STRING;
        }
        String ct = contentTypeLiteral.toLowerCase();
        if ("multipart/form-data".equals(ct))
        {
            return bodyType == DataType.MAP;
        }
        if ("application/x-www-form-urlencoded".equals(ct))
        {
            return bodyType == DataType.MAP || bodyType == DataType.STRING;
        }
        if ("application/octet-stream".equals(ct))
        {
            return false;
        }
        return bodyType == DataType.STRING;
    }

    private static String expectedBodyType(String contentTypeLiteral)
    {
        if (contentTypeLiteral == null)
        {
            return "MAP, LIST, or TEXT";
        }
        String ct = contentTypeLiteral.toLowerCase();
        if ("multipart/form-data".equals(ct))
        {
            return "MAP";
        }
        if ("application/x-www-form-urlencoded".equals(ct))
        {
            return "MAP or TEXT";
        }
        if ("application/octet-stream".equals(ct))
        {
            return "FILE";
        }
        return "TEXT";
    }

    public static void validateZiaTask(ZiaTaskContext task,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (task == null)
        {
            return;
        }

        ExpressionContext messageExpr    = null;
        ExpressionContext filesExpr      = null;
        ExpressionContext contextExpr    = null;
        ExpressionContext parametersExpr = null;
        ExpressionContext vendorExpr     = null;
        ExpressionContext modelExpr      = null;

        ParserRuleContext messageCtx    = null;
        ParserRuleContext filesCtx      = null;
        ParserRuleContext contextCtx    = null;
        ParserRuleContext parametersCtx = null;
        ParserRuleContext vendorCtx     = null;
        ParserRuleContext modelCtx      = null;

        for (ZiaAssignmentContext assignment : task.ziaAssignment())
        {
            if (assignment.ziaMessageAssignment() != null)
            {
                messageExpr = assignment.ziaMessageAssignment().expression();
                messageCtx  = assignment.ziaMessageAssignment();
            }
            else if (assignment.ziaFilesAssignment() != null)
            {
                filesExpr = assignment.ziaFilesAssignment().expression();
                filesCtx  = assignment.ziaFilesAssignment();
            }
            else if (assignment.ziaContextAssignment() != null)
            {
                contextExpr = assignment.ziaContextAssignment().expression();
                contextCtx  = assignment.ziaContextAssignment();
            }
            else if (assignment.ziaParametersAssignment() != null)
            {
                parametersExpr = assignment.ziaParametersAssignment().expression();
                parametersCtx  = assignment.ziaParametersAssignment();
            }
            else if (assignment.ziaVendorAssignment() != null)
            {
                vendorExpr = assignment.ziaVendorAssignment().expression();
                vendorCtx  = assignment.ziaVendorAssignment();
            }
            else if (assignment.ziaModelAssignment() != null)
            {
                modelExpr = assignment.ziaModelAssignment().expression();
                modelCtx  = assignment.ziaModelAssignment();
            }
        }

        if (messageExpr == null)
        {
            scriptAnalyser.addDiagnostics(task,
                    "zia 'message' is mandatory");
        }
        else
        {
            DataType messageType = scriptAnalyser.visitExpression(messageExpr);
            if (messageType != DataType.STRING && messageType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(messageCtx,
                        "zia 'message' must be TEXT, got " + messageType.name());
            }
        }

        if (filesExpr != null)
        {
            DataType filesType = scriptAnalyser.visitExpression(filesExpr);
            if (filesType != DataType.STRING && filesType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(filesCtx,
                        "zia 'files' must be TEXT or FILE, got " + filesType.name());
            }
        }

        if (contextExpr != null)
        {
            DataType contextType = scriptAnalyser.visitExpression(contextExpr);
            if (contextType != DataType.STRING && contextType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(contextCtx,
                        "zia 'context' must be TEXT, got " + contextType.name());
            }
        }

        if (parametersExpr != null)
        {
            DataType parametersType = scriptAnalyser.visitExpression(parametersExpr);
            if (parametersType != DataType.MAP && parametersType != DataType.LIST
                    && parametersType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(parametersCtx,
                        "zia 'parameters' must be MAP, got " + parametersType.name());
            }
        }

        if (vendorExpr != null)
        {
            DataType vendorType = scriptAnalyser.visitExpression(vendorExpr);
            if (vendorType != DataType.STRING && vendorType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(vendorCtx,
                        "zia 'vendor' must be TEXT, got " + vendorType.name());
            }
        }

        if (modelExpr != null)
        {
            DataType modelType = scriptAnalyser.visitExpression(modelExpr);
            if (modelType != DataType.STRING && modelType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(modelCtx,
                        "zia 'model' must be TEXT, got " + modelType.name());
            }
        }
    }

    private static void validateAddRecordTask(AddRecordTaskContext art,
            FormSymbol targetForm, DelugeScriptAnalyser scriptAnalyser)
    {
        validateAddRecordTask(art, targetForm, false, scriptAnalyser);
    }

    private static void validateAddRecordTask(AddRecordTaskContext art,
            FormSymbol targetForm, boolean checkValueType, DelugeScriptAnalyser scriptAnalyser)
    {
        if (art == null)
        {
            return;
        }

        FetchEndlessContext lhs = art.fetchEndless();
        if (lhs != null && lhs.identifier() != null)
        {
            String fieldName = lhs.identifier().getText();
            int startLine = lhs.getStart().getLine() - 1;
            int startCol  = lhs.getStart().getCharPositionInLine();
            int lhsEndCol = startCol + lhs.getText().length();

            FieldSymbol groupField = targetForm != null && lhs.memberIdentifier().size() == 1
                    ? targetForm.getField(fieldName) : null;
            if (groupField != null && groupField.isCompositeField())
            {
                MemberIdentifierContext subCtx = lhs.memberIdentifier().get(0);
                String subFieldName = subCtx.getText();
                if (!groupField.getCompositeSubFields().contains(subFieldName.toLowerCase()))
                {
                    int subLine = subCtx.getStart().getLine() - 1;
                    int subCol  = subCtx.getStart().getCharPositionInLine();
                    Diagnostic d = new Diagnostic(
                            new Range(new Position(subLine, subCol), new Position(subLine, subCol + subFieldName.length())),
                            "'" + subFieldName + "' is not a valid sub-field of '"
                                    + fieldName + "'. Valid sub-fields: "
                                    + groupField.getCompositeSubFields());
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                    scriptAnalyser.addDiagnostic(d);
                }
                if (art.expression() != null)
                {
                    scriptAnalyser.visitExpression(art.expression());
                }
                return;
            }

            if (!lhs.memberIdentifier().isEmpty())
            {
                String fullPath = fieldName + "." + lhs.memberIdentifier().get(0).getText();
                Diagnostic d = new Diagnostic(
                        new Range(new Position(startLine, startCol), new Position(startLine, lhsEndCol)),
                        "Indirect field update '" + fullPath + "' is not allowed in insert/update statements; use the top-level field name instead");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                scriptAnalyser.addDiagnostic(d);

                if (art.expression() != null)
                {
                    scriptAnalyser.visitExpression(art.expression());
                }
                return;
            }

            if (targetForm != null)
            {
                scriptAnalyser.recordFieldReference(targetForm.getLinkName(), fieldName);
                FieldSymbol fieldSym = scriptAnalyser.lookupField(targetForm, fieldName);

                if (!isCreatorSystemField(fieldName) && fieldSym == null)
                {

                    Diagnostic d = new Diagnostic(
                            new Range(new Position(startLine, startCol), new Position(startLine, startCol + fieldName.length())),
                            "Field '" + fieldName + "' does not exist in form '"
                                    + targetForm.getLinkName() + "'");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                    scriptAnalyser.addDiagnostic(d);
                }
                else if (fieldSym == null
                        && AssignmentValidator.UPDATE_RESTRICTED_SYSTEM_FIELDS.contains(
                                fieldName.toLowerCase(java.util.Locale.ROOT))
                        && !fieldName.equalsIgnoreCase("added_user"))
                {

                    Diagnostic d = new Diagnostic(
                            new Range(new Position(startLine, startCol), new Position(startLine, startCol + fieldName.length())),
                            "System field '" + fieldName + "' cannot be inserted or updated");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                    scriptAnalyser.addDiagnostic(d);
                }
                else if (fieldSym != null)
                {

                    String restrictMsg = null;
                    if (fieldSym.isNotesField())
                    {
                        restrictMsg = "Notes field '" + fieldName + "' cannot be inserted or updated";
                    }
                    else if (fieldSym.isAutoNumberField())
                    {
                        restrictMsg = "Auto-number field '" + fieldName + "' cannot be inserted or updated";
                    }
                    else if (fieldSym.isFormulaField())
                    {
                        restrictMsg = "Formula field '" + fieldName + "' cannot be inserted or updated";
                    }
                    else if (fieldSym.isZiaField())
                    {
                        restrictMsg = "ZIA field '" + fieldName + "' cannot be inserted or updated";
                    }
                    else if (fieldSym.isSignatureField())
                    {
                        restrictMsg = "Signature field '" + fieldName + "' cannot be inserted or updated";
                    }
                    else if (fieldSym.isBlueprintField())
                    {

                        restrictMsg = "Blueprint/stage field '" + fieldName + "' cannot be inserted or updated";
                    }
                    else if (isCreatorSystemField(fieldName)
                            && !fieldName.equalsIgnoreCase("added_user"))
                    {

                        restrictMsg = "System field '" + fieldName + "' cannot be inserted or updated";
                    }
                    if (restrictMsg != null)
                    {
                        Diagnostic d = new Diagnostic(
                                new Range(new Position(startLine, startCol), new Position(startLine, startCol + fieldName.length())),
                                restrictMsg);
                        d.setSeverity(DiagnosticSeverity.Error);
                        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                        scriptAnalyser.addDiagnostic(d);
                    }
                }
            }
        }

        if (art.expression() != null)
        {

            FetchEndlessContext lhsCheck = art.fetchEndless();
            if (lhsCheck != null && lhsCheck.identifier() != null
                    && lhsCheck.memberIdentifier().isEmpty()
                    && "added_user".equalsIgnoreCase(lhsCheck.identifier().getText()))
            {
                String exprText = art.expression().getText().trim().toLowerCase();
                if (!exprText.equals("zoho.loginuser") && !exprText.equals("zoho.adminuser"))
                {
                    int eLine = art.expression().getStart().getLine() - 1;
                    int eSi   = art.expression().getStart().getCharPositionInLine();
                    int eEi   = art.expression().getStop().getCharPositionInLine()
                            + art.expression().getStop().getText().length();
                    Diagnostic d = new Diagnostic(
                            new Range(new Position(eLine, eSi), new Position(eLine, eEi)),
                            "'Added_User' can only be set to 'zoho.loginuser' or 'zoho.adminuser'");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                    scriptAnalyser.addDiagnostic(d);
                }
            }
            DataType valueType = scriptAnalyser.visitExpression(art.expression());
            if (checkValueType && targetForm != null && lhsCheck != null && lhsCheck.identifier() != null
                    && lhsCheck.memberIdentifier().isEmpty())
            {
                FieldSymbol valueField = scriptAnalyser.lookupField(targetForm, lhsCheck.identifier().getText());
                String mismatch = valueField == null ? null
                        : AssignmentValidator.recordAssignedTypeMismatch(valueField,
                                lhsCheck.identifier().getText(), valueType);
                if (mismatch != null)
                {
                    scriptAnalyser.addDiagnostics(lhsCheck, mismatch);
                }
            }
        }
    }

    private static FormSymbol resolveFormFromFetchEndless(FetchEndlessContext fe,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (fe == null || fe.identifier() == null)
        {
            return null;
        }
        AppSymbolTable appSymbolTable = scriptAnalyser.getAppSymbolTable();
        if (appSymbolTable == null)
        {
            return null;
        }

        String baseName = fe.identifier().getText();
        URI docUri = scriptAnalyser.getDocumentURI();

        if (fe.memberIdentifier().isEmpty())
        {

            if (docUri != null) {
                appSymbolTable.recordFormReference(docUri, baseName);
            }
            FormSymbol form = scriptAnalyser.lookupForm(appSymbolTable, baseName);
            if (form == null)
            {
                emitFormNotFoundDiagnostic(baseName, fe.identifier(), scriptAnalyser);
            }
            return form;
        }
        else
        {

            String formName = fe.memberIdentifier().get(0).getText();
            if (baseName.equalsIgnoreCase(appSymbolTable.getAppName()))
            {
                if (docUri != null) {
                    appSymbolTable.recordFormReference(docUri, formName);
                }
                FormSymbol form = scriptAnalyser.lookupForm(appSymbolTable, formName);
                if (form == null)
                {
                    emitFormNotFoundDiagnostic(formName,
                            fe.memberIdentifier().get(0), scriptAnalyser);
                }
                return form;
            }
            return null;
        }
    }

    private static DataType validateFetchData(FetchStatementContext ctx,
            DelugeScriptAnalyser scriptAnalyser)
    {
        FetchDataContext fd = ctx.fetchData();
        FetchDataSimpleContext fds = fd.fetchDataSimple();

        FormSymbol fetchedForm = resolveFetchedFormAndVisitCriteria(fds, scriptAnalyser);

        for (SortByExprContext sortBy : fd.sortByExpr())
        {
            validateFetchedField(sortBy.myFetchEndless(), fetchedForm, scriptAnalyser);

            validateSortFieldRestrictions(sortBy.myFetchEndless(), fetchedForm, scriptAnalyser);
        }

        for (ExpressionContext rangeExpr : fd.expression())
        {
            scriptAnalyser.visitExpression(rangeExpr);
        }

        DataType fieldAccessType = DataType.OBJECT;
        if (fd.myFetchEndless() != null)
        {
            validateFetchedField(fd.myFetchEndless(), fetchedForm, scriptAnalyser);
            validateFetchedFieldChild(fd.myFetchEndless(), fetchedForm, scriptAnalyser);
            fieldAccessType = resolveFetchedFieldDataType(fd.myFetchEndless(), fetchedForm);
        }
        DataType receiverType = fd.myFetchEndless() != null ? fieldAccessType : DataType.NVIEW;

        if (ctx.functionCall() != null)
        {
            String fnName = ctx.functionCall().identifier().getText();
            if (fd.myFetchEndless() != null && isFetchAggregateFunction(fnName)
                    && !"count".equalsIgnoreCase(fnName) && !"distinct".equalsIgnoreCase(fnName))
            {

                IdentifierContext fnCtx = ctx.functionCall().identifier();
                int sl = fnCtx.getStart().getLine() - 1;
                int sc = fnCtx.getStart().getCharPositionInLine();
                Diagnostic d = new Diagnostic(
                        new Range(new Position(sl, sc), new Position(sl, sc + fnName.length())),
                        "Not able to find '" + fnName + "' function on a fetched field. Use "
                                + fds.myFetchEndless().getText() + "[criteria]." + fnName + "("
                                + fd.myFetchEndless().getText() + ")");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.INVALID_METHOD_OR_CONSTANT.code());
                scriptAnalyser.addDiagnostic(d);
                return DataType.NUMBER;
            }
            if (isFetchAggregateFunction(fnName))
            {
                if (reportUnsupportedAggregateAlias(ctx.functionCall(), scriptAnalyser))
                {
                    return DataType.NUMBER;
                }

                List<ExpressionContext> aggArgs = ctx.functionCall().expression();
                String aggUpperName = fnName.toUpperCase(java.util.Locale.ROOT);
                boolean aggIsCount = "COUNT".equals(aggUpperName);
                if (aggArgs.isEmpty() && !aggIsCount)
                {

                    IdentifierContext aggFn = ctx.functionCall().identifier();
                    int sl = aggFn.getStart().getLine() - 1;
                    int sc = aggFn.getStart().getCharPositionInLine();
                    Diagnostic d = new Diagnostic(
                            new Range(new Position(sl, sc), new Position(sl, sc + fnName.length())),
                            "Aggregate function '" + fnName + "' requires a field name argument");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                    scriptAnalyser.addDiagnostic(d);
                }
                if (!aggArgs.isEmpty() && fetchedForm != null)
                {
                    ExpressionContext fieldArg = aggArgs.get(0);
                    String fieldName = fieldArg.getText();
                    scriptAnalyser.recordFieldReference(fetchedForm.getLinkName(), fieldName);
                    FieldSymbol aggField = scriptAnalyser.lookupField(fetchedForm, fieldName);
                    if (aggField != null && !aggIsCount && !"DISTINCT".equals(aggUpperName)
                            && !aggField.isFormulaField())
                    {

                        DataType aggFieldType = aggField.isAutoNumberField()
                                ? DataType.NUMBER : getFormFieldDataType(aggField);
                        if (!isValidAggregateFieldType(aggUpperName, aggFieldType))
                        {
                            int sl = fieldArg.getStart().getLine() - 1;
                            int sc = fieldArg.getStart().getCharPositionInLine();
                            Diagnostic d = new Diagnostic(
                                    new Range(new Position(sl, sc), new Position(sl, sc + fieldName.length())),
                                    "Aggregate function '" + fnName + "' cannot be applied to field '"
                                            + fieldName + "' of type "
                                            + dataTypeDisplayName(aggFieldType, null));
                            d.setSeverity(DiagnosticSeverity.Error);
                            d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                            scriptAnalyser.addDiagnostic(d);
                        }
                    }
                    if (!isCreatorSystemField(fieldName) && aggField == null)
                    {
                        int sl = fieldArg.getStart().getLine() - 1;
                        int sc = fieldArg.getStart().getCharPositionInLine();
                        Diagnostic d = new Diagnostic(
                                new Range(new Position(sl, sc),
                                          new Position(sl, sc + fieldName.length())),
                                "Field '" + fieldName + "' does not exist in form '"
                                        + fetchedForm.getLinkName() + "'");
                        d.setSeverity(DiagnosticSeverity.Error);
                        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                        scriptAnalyser.addDiagnostic(d);
                    }
                }

                return "DISTINCT".equals(aggUpperName) ? DataType.LIST : DataType.NUMBER;
            }
            List<DataType> fetchDataFnArgTypes = visitFunctionCallArgs(ctx.functionCall(), scriptAnalyser);

            if ("getall".equalsIgnoreCase(fnName))
            {
                return DataType.LIST;
            }
            return resolveBuiltInMethod(fnName, receiverType, ctx.functionCall(),
                    fetchDataFnArgTypes, scriptAnalyser);
        }

        return receiverType;
    }

    private static DataType resolveFetchedFieldDataType(MyFetchEndlessContext mfe, FormSymbol fetchedForm)
    {
        if (mfe == null || mfe.identifier() == null)
        {
            return DataType.OBJECT;
        }
        String fieldName = mfe.identifier().getText();
        if (isCreatorSystemField(fieldName))
        {
            return getSystemFieldDataType(fieldName);
        }
        if (fetchedForm == null)
        {
            return DataType.OBJECT;
        }
        FieldSymbol fieldSym = fetchedForm.getField(fieldName);
        return fieldSym != null ? getFormFieldDataType(fieldSym) : DataType.OBJECT;
    }

    private static FormSymbol resolveFetchedFormAndVisitCriteria(FetchDataSimpleContext fds,
            DelugeScriptAnalyser scriptAnalyser)
    {
        MyFetchEndlessContext mfe = fds.myFetchEndless();
        if (mfe != null && mfe.identifier() != null && mfe.memberIdentifier().isEmpty())
        {
            String name = mfe.identifier().getText();
            AppSymbolTable appSymbolTable = scriptAnalyser.getAppSymbolTable();
            if (scriptAnalyser.getDeclaredVariables().containsKey(name)
                    && (appSymbolTable == null || appSymbolTable.getForm(name) == null))
            {
                int line = mfe.identifier().getStart().getLine() - 1;
                int col  = mfe.identifier().getStart().getCharPositionInLine();
                Diagnostic d = new Diagnostic(
                        new Range(new Position(line, col), new Position(line, col + name.length())),
                        "Criteria are not supported for collection variable '" + name + "'");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                scriptAnalyser.addDiagnostic(d);
                return null;
            }
        }
        FormSymbol fetchedForm = resolveFetchedForm(mfe, scriptAnalyser);

        if (fetchedForm != null && fetchedForm.isStateless() && mfe != null)
        {
            emitStatelessFormDiagnostic(mfe, "Data Access operations are not supported for stateless form",
                    scriptAnalyser);
        }
        visitCriteriaWithFormContext(fds.expression(), fetchedForm, scriptAnalyser);
        return fetchedForm;
    }

    private static void emitStatelessFormDiagnostic(ParserRuleContext at, String message,
            DelugeScriptAnalyser scriptAnalyser)
    {
        int line = at.getStart().getLine() - 1;
        int col  = at.getStart().getCharPositionInLine();
        Diagnostic d = new Diagnostic(
                new Range(new Position(line, col), new Position(line, col + at.getText().length())), message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
        scriptAnalyser.addDiagnostic(d);
    }

    private static FormSymbol resolveFetchedForm(MyFetchEndlessContext mfe,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (mfe == null || mfe.identifier() == null)
        {
            return null;
        }

        AppSymbolTable appSymbolTable = scriptAnalyser.getAppSymbolTable();
        if (appSymbolTable == null)
        {
            return null;
        }

        String baseName = mfe.identifier().getText();

        if ("thisapp".equalsIgnoreCase(baseName) && !mfe.memberIdentifier().isEmpty())
        {
            String formName = mfe.memberIdentifier(0).getText();
            scriptAnalyser.recordFormReference(formName);
            FormSymbol form = scriptAnalyser.lookupForm(appSymbolTable, formName);
            if (form == null)
            {
                emitFormNotFoundDiagnostic(formName, mfe.memberIdentifier(0), scriptAnalyser);
            }
            return form;
        }

        if (mfe.memberIdentifier().isEmpty())
        {

            scriptAnalyser.recordFormReference(baseName);
            FormSymbol form = scriptAnalyser.lookupForm(appSymbolTable, baseName);
            if (form == null)
            {
                emitFormNotFoundDiagnostic(baseName, mfe.identifier(), scriptAnalyser);
            }
            return form;
        }
        else
        {

            String appName  = baseName;
            String formName = mfe.memberIdentifier(0).getText();

            if (!appSymbolTable.getAppName().equalsIgnoreCase(appName))
            {
                return null;
            }

            scriptAnalyser.recordFormReference(formName);
            FormSymbol form = scriptAnalyser.lookupForm(appSymbolTable, formName);
            if (form == null)
            {
                emitFormNotFoundDiagnostic(appName + "." + formName, mfe, scriptAnalyser);
            }
            return form;
        }
    }

    private static void visitCriteriaWithFormContext(ExpressionContext criteriaExpr,
            FormSymbol fetchedForm, DelugeScriptAnalyser scriptAnalyser)
    {
        FormSymbol previous = scriptAnalyser.getFormSymbol();

        if (criteriaExpr == null)
        {
            return;
        }

        scriptAnalyser.enterCriteria();
        try
        {
            scriptAnalyser.setFormSymbol(fetchedForm);
            checkCriteriaStructure(criteriaExpr, scriptAnalyser);
            visitCriteriaExpression(criteriaExpr, fetchedForm, previous, scriptAnalyser);
        }
        finally
        {
            scriptAnalyser.setFormSymbol(previous);
            scriptAnalyser.exitCriteria();
        }
    }

     private static void visitCriteriaExpression(ExpressionContext expr, FormSymbol fetchedForm,
             FormSymbol previousForm, DelugeScriptAnalyser scriptAnalyser)
     {
         if (expr == null)
         {
             return;
         }

         if (expr.bracketExpression() != null)
         {
             visitCriteriaExpression(expr.bracketExpression().expression(), fetchedForm, previousForm, scriptAnalyser);
             return;
         }

         if (expr.DOUBLE_AND_SYMBOL() != null || expr.DOUBLE_OR_SYMBOL() != null
                 || expr.NOT_SYMBOL() != null)
         {
             for (ExpressionContext sub : expr.expression())
             {
                 visitCriteriaExpression(sub, fetchedForm, previousForm, scriptAnalyser);
             }
             return;
         }

         if (expr.EQUALS_SYMBOL() != null || expr.DOUBLE_EQUALS_SYMBOL() != null
                 || expr.NOT_EQUALS_SYMBOL() != null
                 || expr.GREATER_THAN_SYMBOL() != null || expr.GREATER_THAN_EQUALS_SYMBOL() != null
                 || expr.LESSER_THAN_SYMBOL() != null || expr.LESSER_THAN_EQUALS_SYMBOL() != null
                 || expr.IS() != null || expr.IS_NOT() != null
                 || expr.IN() != null || expr.NOT_IN() != null)
         {
             List<ExpressionContext> operands = expr.expression();
             List<ExpressionContext> swallowedCriteria = new ArrayList<>();
             List<DataType> operandTypes = new ArrayList<>();
             if (!operands.isEmpty())
             {
                 checkCriteriaTraversalLimit(operands.getFirst(), fetchedForm, scriptAnalyser);
                 scriptAnalyser.setFormSymbol(fetchedForm);
                 operandTypes.add(scriptAnalyser.visitExpression(operands.getFirst()));
             }
             for (int i = 1; i < operands.size(); i++)
             {
                 ExpressionContext value = operands.get(i);
                 if (i == operands.size() - 1)
                 {
                     value = splitLowPrecedenceOperand(expr, value, swallowedCriteria);
                 }

                 if (!isFetchedFormField(value, fetchedForm)
                         && reportFetchedFieldInRightExpression(value, fetchedForm, previousForm, scriptAnalyser))
                 {
                     continue;
                 }
                 scriptAnalyser.setFormSymbol(isFetchedFormField(value, fetchedForm) ? fetchedForm : previousForm);
                 operandTypes.add(scriptAnalyser.visitExpression(value));
             }

             boolean typedComparison = expr.DOUBLE_EQUALS_SYMBOL() != null || expr.NOT_EQUALS_SYMBOL() != null
                     || expr.GREATER_THAN_SYMBOL() != null || expr.GREATER_THAN_EQUALS_SYMBOL() != null
                     || expr.LESSER_THAN_SYMBOL() != null || expr.LESSER_THAN_EQUALS_SYMBOL() != null;
             if (typedComparison && operandTypes.size() == 2 && swallowedCriteria.isEmpty())
             {
                 scriptAnalyser.setFormSymbol(fetchedForm);
                 validateComparisonTypes(expr, operandTypes, scriptAnalyser);
             }
             for (ExpressionContext criterion : swallowedCriteria)
             {
                 visitCriteriaExpression(criterion, fetchedForm, previousForm, scriptAnalyser);
             }
             return;
         }

         scriptAnalyser.setFormSymbol(fetchedForm);
         DataType criteriaType = scriptAnalyser.visitExpression(expr);

         MyFetchEndlessContext bareRef = exprMfe(expr);
         if (bareRef != null && expr.getChildCount() == 1
                 && (criteriaType == DataType.STRING || criteriaType == DataType.NUMBER
                         || criteriaType == DataType.DECIMAL || criteriaType == DataType.TIMESTAMP
                         || criteriaType == DataType.DATE))
         {
             scriptAnalyser.addDiagnostics(expr, "In Criteria, expecting a BOOLEAN expression found "
                     + criteriaTypeText(criteriaType) + " expression");
         }
     }

    private static boolean reportFetchedFieldInRightExpression(ExpressionContext value, FormSymbol fetchedForm,
            FormSymbol previousForm, DelugeScriptAnalyser scriptAnalyser)
    {
        if (fetchedForm == null || value.expression().isEmpty() && value.callOrAccess() == null)
        {
            return false;
        }
        List<MyFetchEndlessContext> refs = new ArrayList<>();
        collectBareReferences(value, refs);
        for (MyFetchEndlessContext ref : refs)
        {
            String name = ref.identifier().getText();
            boolean isVariable = scriptAnalyser.getDeclaredVariables().containsKey(name);
            boolean isCurrentField = previousForm != null && scriptAnalyser.lookupField(previousForm, name) != null;
            if (!isVariable && !isCurrentField && fetchedForm.getField(name) != null)
            {
                scriptAnalyser.addDiagnostics(ref, "'" + name
                        + "' form field is used in right side expression of Criteria and expression is not applicable");
                return true;
            }
        }
        return false;
    }

    private static void collectBareReferences(ParseTree node, List<MyFetchEndlessContext> out)
    {
        if (node instanceof MyFetchEndlessContext)
        {
            MyFetchEndlessContext mfe = (MyFetchEndlessContext) node;
            if (mfe.identifier() != null && mfe.memberIdentifier().isEmpty() && mfe.getChildCount() == 1)
            {
                out.add(mfe);
            }
        }
        for (int i = 0; i < node.getChildCount(); i++)
        {
            collectBareReferences(node.getChild(i), out);
        }
    }

    private static boolean isFetchedFormField(ExpressionContext value, FormSymbol fetchedForm)
    {
        MyFetchEndlessContext mfe = exprMfe(value);
        return fetchedForm != null && mfe != null && mfe.getChildCount() == 1
                && mfe.identifier() != null && mfe.memberIdentifier().isEmpty()
                && fetchedForm.getField(mfe.identifier().getText()) != null;
    }

    private static void checkCriteriaTraversalLimit(ExpressionContext lhs, FormSymbol fetchedForm,
            DelugeScriptAnalyser scriptAnalyser)
    {
        MyFetchEndlessContext mfe = exprMfe(lhs);
        if (mfe == null || mfe.identifier() == null || fetchedForm == null
                || mfe.memberIdentifier().size() < 2)
        {
            return;
        }
        List<MemberIdentifierContext> segments = mfe.memberIdentifier();
        FieldSymbol head = scriptAnalyser.lookupField(fetchedForm, mfe.identifier().getText());
        if (head == null)
        {
            return;
        }
        MemberIdentifierContext beyondLimit = null;
        if (segments.size() > 2)
        {
            beyondLimit = segments.get(2);
        }
        else if (!head.isLookup() && !head.isSubFormField())
        {
            beyondLimit = segments.get(0);
        }
        else
        {
            AppSymbolTable appTable = scriptAnalyser.getAppSymbolTable();
            FormSymbol refForm = head.isSubFormField()
                    ? resolveSubFormSymbol(head, appTable, scriptAnalyser)
                    : scriptAnalyser.lookupForm(appTable, head.getLookupFormName());
            FieldSymbol middle = scriptAnalyser.lookupField(refForm, segments.get(0).getText());
            if (middle != null && !middle.isCompositeField() && !middle.isUsersField())
            {
                beyondLimit = segments.get(1);
            }
        }
        if (beyondLimit != null)
        {
            int line = beyondLimit.getStart().getLine() - 1;
            int col  = beyondLimit.getStart().getCharPositionInLine();
            Diagnostic d = new Diagnostic(
                    new Range(new Position(line, col), new Position(line, col + beyondLimit.getText().length())),
                    "Criteria expressions allow at most 2 dot-segments; deeper traversal is only "
                            + "permitted for composite (Name/Address) fields");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.CRITERIA_TOO_MANY_SEGMENTS.code());
            scriptAnalyser.addDiagnostic(d);
        }
    }

    private static boolean endsWithLowPrecedenceChain(ExpressionContext left)
    {
        ExpressionContext e = left;
        while (e != null && !e.expression().isEmpty())
        {
            if ((e.DOUBLE_AND_SYMBOL() != null || e.DOUBLE_OR_SYMBOL() != null) && e.expression().size() == 2)
            {
                return true;
            }
            if (e.IN() == null && e.NOT_IN() == null && e.IS_NOT() == null)
            {
                return false;
            }
            e = e.expression().getLast();
        }
        return false;
    }

    private static ExpressionContext splitLowPrecedenceOperand(ExpressionContext comparison,
            ExpressionContext rhs, List<ExpressionContext> swallowedCriteria)
    {
        if (comparison.IN() == null && comparison.NOT_IN() == null && comparison.IS_NOT() == null)
        {
            return rhs;
        }
        ExpressionContext value = rhs;
        while (value != null && (value.DOUBLE_AND_SYMBOL() != null || value.DOUBLE_OR_SYMBOL() != null)
                && value.expression().size() == 2)
        {
            swallowedCriteria.addFirst(value.expression(1));
            value = value.expression(0);
        }
        return value;
    }

    private static boolean isComparisonLeftOperand(ExpressionContext expr)
    {
        if (!(expr.getParent() instanceof ExpressionContext parent) || parent.expression().isEmpty()
                || parent.expression().getFirst() != expr)
        {
            return false;
        }
        return parent.EQUALS_SYMBOL() != null || parent.DOUBLE_EQUALS_SYMBOL() != null
                || parent.NOT_EQUALS_SYMBOL() != null
                || parent.GREATER_THAN_SYMBOL() != null || parent.GREATER_THAN_EQUALS_SYMBOL() != null
                || parent.LESSER_THAN_SYMBOL() != null || parent.LESSER_THAN_EQUALS_SYMBOL() != null
                || parent.IN() != null || parent.NOT_IN() != null;
    }

    private static ExpressionContext unwrapBrackets(ExpressionContext expr)
    {
        while (expr != null && expr.bracketExpression() != null)
        {
            expr = expr.bracketExpression().expression();
        }
        return expr;
    }

    private static boolean isArithmeticExpression(ExpressionContext expr)
    {
        return expr != null && expr.expression().size() == 2
                && (expr.ADDITION_SYMBOL() != null || expr.SUBTRACTION_SYMBOL() != null
                    || expr.MULTIPLICATION_SYMBOL() != null || expr.DIVISION_SYMBOL() != null
                    || expr.MODULO_SYMBOL() != null);
    }

    private static void addLhsExpressionError(ExpressionContext lhs, DelugeScriptAnalyser scriptAnalyser)
    {
        org.antlr.v4.runtime.Token start = lhs.getStart();
        org.antlr.v4.runtime.Token stop = lhs.getStop() != null ? lhs.getStop() : start;
        Position end = stop.getLine() == start.getLine()
                ? new Position(stop.getLine() - 1, stop.getCharPositionInLine() + stop.getText().length())
                : new Position(start.getLine() - 1, start.getCharPositionInLine() + start.getText().length());
        Diagnostic d = new Diagnostic(
                new Range(new Position(start.getLine() - 1, start.getCharPositionInLine()), end),
                "Expression is not allowed in left side of a Criteria");
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.CRITERIA_EXPRESSION_ON_LEFT.code());
        scriptAnalyser.addDiagnostic(d);
    }

    private static void checkCriteriaStructure(ExpressionContext expr,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (expr == null)
        {
            return;
        }

        if (expr.bracketExpression() != null)
        {
            checkCriteriaStructure(expr.bracketExpression().expression(), scriptAnalyser);
            return;
        }

        checkBooleanLiteralInCriteria(expr, scriptAnalyser);

        if (expr.DOUBLE_AND_SYMBOL() != null || expr.DOUBLE_OR_SYMBOL() != null)
        {
            for (ExpressionContext sub : expr.expression())
            {
                checkCriteriaStructure(sub, scriptAnalyser);
            }
            return;
        }

        if (expr.NOT_SYMBOL() != null)
        {
            for (ExpressionContext sub : expr.expression())
            {
                checkCriteriaStructure(sub, scriptAnalyser);
            }
            return;
        }

        if (expr.EQUALS_SYMBOL() != null || expr.DOUBLE_EQUALS_SYMBOL() != null
                || expr.NOT_EQUALS_SYMBOL() != null
                || expr.GREATER_THAN_SYMBOL() != null || expr.GREATER_THAN_EQUALS_SYMBOL() != null
                || expr.LESSER_THAN_SYMBOL() != null || expr.LESSER_THAN_EQUALS_SYMBOL() != null
                || expr.IS() != null || expr.IS_NOT() != null
                || expr.IN() != null || expr.NOT_IN() != null)
        {

            if (!expr.expression().isEmpty())
            {
                ExpressionContext lhs = expr.expression().getFirst();
                if (isArithmeticExpression(unwrapBrackets(lhs)))
                {

                    addLhsExpressionError(lhs, scriptAnalyser);
                }
                else
                {
                    checkBooleanLiteralInCriteria(lhs, scriptAnalyser);
                    checkCriteriaStructure(lhs, scriptAnalyser);
                }
            }
            if (expr.expression().size() > 1)
            {
                List<ExpressionContext> swallowedCriteria = new ArrayList<>();
                splitLowPrecedenceOperand(expr, expr.expression().getLast(), swallowedCriteria);
                for (ExpressionContext criterion : swallowedCriteria)
                {
                    checkCriteriaStructure(criterion, scriptAnalyser);
                }
            }
            return;
        }

        if (exprMfe(expr) != null && expr.DOT_SYMBOL() == null
                && expr.functionCall() == null)
        {
            return;
        }

        if (expr.DOT_SYMBOL() != null)
        {
            FunctionCallContext fnCall = expr.functionCall();
            if (fnCall != null && fnCall.identifier() != null
                    && ("contains".equalsIgnoreCase(fnCall.identifier().getText())
                    || "endsWith".equalsIgnoreCase(fnCall.identifier().getText())
                    || "containsignorecase".equalsIgnoreCase(fnCall.identifier().getText())
                    || "startswithignorecase".equalsIgnoreCase(fnCall.identifier().getText())
                    || "startswith".equalsIgnoreCase(fnCall.identifier().getText())
                    || "equalsignorecase".equalsIgnoreCase(fnCall.identifier().getText())
                    || "isempty".equalsIgnoreCase(fnCall.identifier().getText())))
            {
                var expression = expr.expression().getFirst();

                FormSymbol criteriaForm = scriptAnalyser.getFormSymbol();
                if (criteriaForm != null && expression.DOT_SYMBOL() != null && expression.functionCall() != null
                        && expression.functionCall().identifier() != null)
                {
                    IdentifierContext innerName = expression.functionCall().identifier();
                    org.antlr.v4.runtime.Token tok = innerName.getStart();
                    Diagnostic d = new Diagnostic(new Range(new Position(tok.getLine() - 1, tok.getCharPositionInLine()),
                            new Position(tok.getLine() - 1, tok.getCharPositionInLine() + innerName.getText().length())),
                            "Field '" + innerName.getText() + "' does not exist in form '"
                                    + criteriaForm.getLinkName() + "'");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.FIELD_NOT_IN_FORM.code());
                    scriptAnalyser.addDiagnostic(d);
                    return;
                }
                if(expression.callOrAccess()!=null && expression.callOrAccess().myFetchEndless()!=null)
                {
                    var identifier = expression.callOrAccess().myFetchEndless().identifier().getText();
                    var formSymbolTable = scriptAnalyser.getFormSymbol()!=null?scriptAnalyser.getFormSymbol():null;
                    if (formSymbolTable != null) { scriptAnalyser.recordFieldReference(formSymbolTable.getLinkName(), identifier); }
                    if(formSymbolTable!=null && !formSymbolTable.hasField(identifier) && !ExpressionValidator.isCreatorSystemField(identifier))
                    {
                        org.antlr.v4.runtime.Token startToken = expression.callOrAccess().myFetchEndless().identifier().getStart();
                        Diagnostic d = new Diagnostic(new Range(new Position(startToken.getLine() - 1, startToken.getCharPositionInLine()),
                                new Position(startToken.getLine() - 1, startToken.getCharPositionInLine() + identifier.length())),
                                "'" + identifier + "' field not exist in form '"+formSymbolTable.getLinkName()+"'");
                        d.setSeverity(DiagnosticSeverity.Error);
                        d.setCode(DiagnosticsCodeRegistry.FETCH_CRITERIA_INVALID.code());
                        scriptAnalyser.addDiagnostic(d);
                    }
                }
                return;
            }
            String callText = expr.getText();
            int startLine = expr.getStart().getLine() - 1;
            int startCol  = expr.getStart().getCharPositionInLine();
            int endCol    = expr.getStop() != null
                    ? expr.getStop().getCharPositionInLine() + expr.getStop().getText().length()
                    : startCol + callText.length();

            String message = isComparisonLeftOperand(expr)
                    ? "Expression is not allowed in left side of a Criteria"
                    : "Method call '" + callText + "' is not supported as fetch criteria. "
                            + "Use a comparison expression (e.g. Field == \"value\").";
            Diagnostic d = new Diagnostic(
                    new Range(new Position(startLine, startCol), new Position(startLine, endCol)), message);
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.FETCH_CRITERIA_METHOD_UNSUPPORTED.code());
            scriptAnalyser.addDiagnostic(d);
        }

    }

    private static void checkBooleanLiteralInCriteria(ExpressionContext expr,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (expr == null)
        {
            return;
        }

        if (expr.bracketExpression() != null)
        {
            checkBooleanLiteralInCriteria(expr.bracketExpression().expression(), scriptAnalyser);
            return;
        }
        com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ConstantExpressionContext ce =
                expr.constantExpression();
        if (ce != null && ce.BOOLEAN_CONSTANT() != null)
        {
            org.antlr.v4.runtime.Token tok = ce.BOOLEAN_CONSTANT().getSymbol();
            String val = tok.getText();
            Diagnostic d = new Diagnostic(
                    new Range(new Position(tok.getLine() - 1, tok.getCharPositionInLine()),
                              new Position(tok.getLine() - 1, tok.getCharPositionInLine() + val.length())),
                    "'" + val + "' cannot be used as a criteria value. "
                    + "Compare against the field's stored string value instead "
                    + "(e.g. Field == \"" + val + "\", or for checkbox fields Field == 1 / Field == 0).");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.FETCH_CRITERIA_INVALID.code());
            scriptAnalyser.addDiagnostic(d);
        }

        if(expr.callOrAccess()!=null && expr.callOrAccess().myFetchEndless()!=null)
        {
            var identifier = expr.callOrAccess().myFetchEndless().identifier().getText();
            var formSymbolTable = scriptAnalyser.getFormSymbol()!=null?scriptAnalyser.getFormSymbol():null;
            if (formSymbolTable != null) { scriptAnalyser.recordFieldReference(formSymbolTable.getLinkName(), identifier); }
            if(formSymbolTable!=null && !formSymbolTable.hasField(identifier) && !ExpressionValidator.isCreatorSystemField(identifier))
            {
                org.antlr.v4.runtime.Token startToken = expr.callOrAccess().myFetchEndless().identifier().getStart();
                Diagnostic d = new Diagnostic(new Range(new Position(startToken.getLine() - 1, startToken.getCharPositionInLine()),
                    new Position(startToken.getLine() - 1, startToken.getCharPositionInLine() + identifier.length())),
                        "'" + identifier + "' field not exist in form '"+formSymbolTable.getLinkName()+"'");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.FETCH_CRITERIA_INVALID.code());
                scriptAnalyser.addDiagnostic(d);
            }
        }

    }

    private static void validateFetchedField(MyFetchEndlessContext mfe,
            FormSymbol fetchedForm, DelugeScriptAnalyser scriptAnalyser)
    {
        if (mfe == null || fetchedForm == null || mfe.identifier() == null)
        {
            return;
        }

        String fieldName = mfe.identifier().getText();
        scriptAnalyser.recordFieldReference(fetchedForm.getLinkName(), fieldName);

        if (isCreatorSystemField(fieldName) || scriptAnalyser.lookupField(fetchedForm, fieldName) != null)
        {
            return;
        }
        {
            int startLine = mfe.getStart().getLine() - 1;
            int startCol  = mfe.getStart().getCharPositionInLine();
            int endCol    = startCol + fieldName.length();
            Diagnostic d  = new Diagnostic(
                    new Range(new Position(startLine, startCol), new Position(startLine, endCol)),
                    "Field '" + fieldName + "' does not exist in form '"
                            + fetchedForm.getLinkName() + "'");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
            scriptAnalyser.addDiagnostic(d);
        }
    }

    private static void validateFetchedFieldChild(MyFetchEndlessContext mfe, FormSymbol fetchedForm,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (mfe == null || fetchedForm == null || mfe.identifier() == null || mfe.memberIdentifier().isEmpty())
        {
            return;
        }
        String fieldName = mfe.identifier().getText();
        FieldSymbol fieldSym = scriptAnalyser.lookupField(fetchedForm, fieldName);
        if (fieldSym == null || fieldSym.isCompositeField() || CustomFieldValidator.isCustomField(fieldSym))
        {
            return;
        }
        MemberIdentifierContext child = mfe.memberIdentifier(0);
        String childName = child.getText();
        FormSymbol refForm = null;
        if (fieldSym.isSubFormField())
        {
            refForm = resolveSubFormSymbol(fieldSym, scriptAnalyser.getAppSymbolTable(), scriptAnalyser);
        }
        else if (isSingleLookupField(fieldSym))
        {
            refForm = scriptAnalyser.lookupForm(scriptAnalyser.getAppSymbolTable(), fieldSym.getLookupFormName());
        }
        else if (!fieldSym.isLookup())
        {
            scriptAnalyser.addDiagnostics(mfe.identifier(), "'" + fieldName
                    + "' is not of type Lookup and cannot access reference form fields");
            return;
        }
        if (refForm != null && !isCreatorSystemField(childName)
                && scriptAnalyser.lookupField(refForm, childName) == null)
        {
            scriptAnalyser.addDiagnostics(child, "'" + childName + "' doesn't exist in " + fieldName
                    + " fields dependency form " + refForm.getLinkName());
        }
    }

    private static void validateSortFieldRestrictions(MyFetchEndlessContext mfe,
            FormSymbol fetchedForm, DelugeScriptAnalyser scriptAnalyser)
    {
        if (mfe == null || fetchedForm == null || mfe.identifier() == null)
        {
            return;
        }
        String fieldName = mfe.identifier().getText();
        FieldSymbol fieldSym = scriptAnalyser.lookupField(fetchedForm, fieldName);
        if (fieldSym == null)
        {
            return;
        }

        String restriction = null;
        if (fieldSym.isARField())
        {
            restriction = "AR";
        }
        else if (fieldSym.isCompositeField())
        {
            restriction = "composite";
        }
        else if (fieldSym.isSubFormField())
        {
            restriction = "subform";
        }
        else if (fieldSym.isMultiSelectField())
        {
            restriction = "multi-select";
        }
        else if(fieldSym.isLookup())
        {
            restriction = "lookup";
        }

        if (restriction != null)
        {
            int startLine = mfe.getStart().getLine() - 1;
            int startCol  = mfe.getStart().getCharPositionInLine();
            int endCol    = startCol + fieldName.length();
            Diagnostic d  = new Diagnostic(
                    new Range(new Position(startLine, startCol), new Position(startLine, endCol)),
                    "'" + fieldName + "' is a " + restriction
                            + " field and cannot be used as a sort-by field");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
            scriptAnalyser.addDiagnostic(d);
        }
    }

    private static void emitFormNotFoundDiagnostic(String formName,
            ParserRuleContext ctx,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (ctx == null || ctx.getStart() == null)
        {
            return;
        }
        int startLine = ctx.getStart().getLine() - 1;
        int startCol  = ctx.getStart().getCharPositionInLine();
        int endCol    = startCol + formName.length();
        Diagnostic d  = new Diagnostic(
                new Range(new Position(startLine, startCol), new Position(startLine, endCol)),
                "Form '" + formName + "' does not exist in this application");
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
        scriptAnalyser.addDiagnostic(d);
    }

    static boolean isRestrictedInFormulaContext(String fieldType)
    {
        if (fieldType == null) { return false; }
        switch (fieldType.toLowerCase())
        {
            case "script":
            case "formula":
            case "barcode":
            case "qrcode":
            case "upload":
            case "uploadfile":
                return true;
            default:
                return false;
        }
    }

    static String restrictedFieldMessage(String fieldType)
    {
        if (fieldType == null) { return "This field type cannot be used in formula expressions"; }
        switch (fieldType.toLowerCase())
        {
            case "script":
            case "formula":
                return "Formula field type cannot be used in formula expressions";
            case "barcode":
            case "qrcode":
                return "Barcode field cannot be used in formula expressions";
            case "upload":
            case "uploadfile":
                return "Multi-file upload field cannot be used in formula expressions";
            default:
                return "This field type cannot be used in formula expressions";
        }
    }

    public static void emitFormulaRestrictionDiagnostic(ParserRuleContext ctx,
            String message,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (ctx == null || ctx.getStart() == null)
        {
            return;
        }
        int startLine = ctx.getStart().getLine() - 1;
        int startCol  = ctx.getStart().getCharPositionInLine();
        int endLine   = ctx.getStop() != null ? ctx.getStop().getLine() - 1 : startLine;
        int endCol    = ctx.getStop() != null
                ? ctx.getStop().getCharPositionInLine() + ctx.getStop().getText().length()
                : startCol + ctx.getStart().getText().length();
        Diagnostic d = new Diagnostic(
                new Range(new Position(startLine, startCol), new Position(endLine, endCol)),
                message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.INVALID_METHOD_OR_CONSTANT.code());
        scriptAnalyser.addDiagnostic(d);
    }
}
