package com.zoho.deluge.langserver.v1.validator;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.util.List;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppVariableSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.AssignmentStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FetchEndlessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.MemberIdentifierContext;

public class AssignmentValidator {

    private AssignmentValidator() {
        throw new IllegalStateException("Utility class");
    }

    public static DataType validate(AssignmentStatementContext ctx, DelugeScriptAnalyser scriptAnalyser)
    {
        DataType datatype = DataType.OBJECT;
        ExpressionContext expressionContext = ctx.expression();
        if (expressionContext != null)
        {
            datatype = scriptAnalyser.visit(expressionContext);
        }
        else if (ctx.assignableTask() != null && ctx.assignableTask().insertTask() != null)
        {

            ExpressionValidator.validateInsertTask(ctx.assignableTask().insertTask(), scriptAnalyser);
        }
        else if (ctx.assignableTask() != null && ctx.assignableTask().invokeurlTask() != null)
        {

            ExpressionValidator.validateInvokeUrlTask(ctx.assignableTask().invokeurlTask(), scriptAnalyser);
        }
        else if (ctx.assignableTask() != null && ctx.assignableTask().invokeapiTask() != null)
        {

            ExpressionValidator.validateInvokeApiTask(ctx.assignableTask().invokeapiTask(), scriptAnalyser);
        }
        else if (ctx.assignableTask() != null && ctx.assignableTask().deleteStatement() == null
                && ctx.assignableTask().clientTasks() == null)
        {

            scriptAnalyser.visit(ctx.assignableTask());
        }

        FetchEndlessContext fetchEndlessTree = ctx.fetchEndless();

        DataType assignedType = ctx.shortHandOperations() == null ? datatype : null;

        if (fetchEndlessTree != null)
        {
            List<MemberIdentifierContext> members = fetchEndlessTree.memberIdentifier();
            if (!members.isEmpty())
            {

                validateLhsMemberAccess(fetchEndlessTree, members, assignedType, scriptAnalyser);
            }
            else
            {

                String variableName = fetchEndlessTree.getText();
                int startLine  = fetchEndlessTree.getStart().getLine() - 1;
                int startIndex = fetchEndlessTree.getStart().getCharPositionInLine();
                int endIndex   = startIndex + variableName.length();

                WorkflowType assignType = scriptAnalyser.getWorkflowType();
                if ("input".equalsIgnoreCase(variableName) || "this".equalsIgnoreCase(variableName)
                        || ("old".equalsIgnoreCase(variableName) && assignType != null && assignType.isOldVariableAllowed())
                        || ("row".equalsIgnoreCase(variableName) && assignType != null && assignType.isSubFormAction())) {
                    Diagnostic d = new Diagnostic(
                            new Range(new Position(startLine, startIndex), new Position(startLine, endIndex)),
                            "Cannot update reserved variable '" + variableName + "'");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                    scriptAnalyser.addDiagnostic(d);
                    return datatype;
                }

                if (scriptAnalyser.getFormSymbol() != null
                        && !scriptAnalyser.getWorkflowType().isCustomWorkflow()
                        && ExpressionValidator.isCreatorSystemField(variableName)
                        && !"id".equalsIgnoreCase(variableName)) {
                    Diagnostic d = new Diagnostic(
                            new Range(new Position(startLine, startIndex), new Position(startLine, endIndex)),
                            "System field '" + variableName + "' cannot be updated");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                    scriptAnalyser.addDiagnostic(d);
                    return datatype;
                }

                if (scriptAnalyser.getFormSymbol() != null
                        && !scriptAnalyser.getWorkflowType().isFormulaContext()) {
                    FieldSymbol fieldSym = scriptAnalyser.lookupField(scriptAnalyser.getFormSymbol(), variableName);
                    if (fieldSym != null) {
                        validateLhsFieldWriteAccess(fieldSym, variableName, startLine, startIndex, endIndex, scriptAnalyser);
                        validateAssignedType(fieldSym, variableName, assignedType, startLine, startIndex, endIndex,
                                scriptAnalyser);
                    }
                }

                if (scriptAnalyser.getFormSymbol() != null
                        && scriptAnalyser.getWorkflowType().isDeleteWorkflow()
                        && scriptAnalyser.lookupField(scriptAnalyser.getFormSymbol(), variableName) != null) {
                    Diagnostic d = new Diagnostic(
                            new Range(new Position(startLine, startIndex), new Position(startLine, endIndex)),
                            "Cannot update field '" + variableName + "' in a delete workflow");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                    scriptAnalyser.addDiagnostic(d);
                    return datatype;
                }

                if (scriptAnalyser.getFormSymbol() != null
                        && scriptAnalyser.getWorkflowType().isCommitOrSubmitWorkflow()) {
                    FieldSymbol fieldSym = scriptAnalyser.lookupField(scriptAnalyser.getFormSymbol(), variableName);
                    if (fieldSym != null && fieldSym.isNotesField()) {
                        Diagnostic d = new Diagnostic(
                                new Range(new Position(startLine, startIndex), new Position(startLine, endIndex)),
                                "Notes field '" + variableName + "' cannot be updated in commit/submit workflows");
                        d.setSeverity(DiagnosticSeverity.Error);
                        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                        scriptAnalyser.addDiagnostic(d);
                        return datatype;
                    }
                }

                boolean containsKey = scriptAnalyser.getDeclaredVariables().containsKey(variableName);
                if (!containsKey)
                {
                    DeclaredVariable variable = new DeclaredVariable(
                            new Range(new Position(startLine, startIndex),
                                      new Position(startLine, endIndex)),
                            datatype);
                    variable.setScopeRange(scriptAnalyser.getScopeRange());

                    if (datatype == DataType.NVIEW && expressionContext != null)
                    {
                        FormSymbol fetchedForm = ExpressionValidator
                                .resolveFetchedFormFromExpression(expressionContext, scriptAnalyser);
                        variable.setFetchedFormSymbol(fetchedForm);
                        variable.setLookupValue(ExpressionValidator.isRecordLookupValue(expressionContext, scriptAnalyser));
                        variable.setLookupElement(ExpressionValidator.isLookupIdArgument(expressionContext, scriptAnalyser));
                    }

                    scriptAnalyser.getDeclaredVariables().put(variableName, variable);
                }
                else
                {
                    DeclaredVariable existing = scriptAnalyser.getDeclaredVariables().get(variableName);

                    if (existing != null
                            && existing.getDatatype() == DataType.COLLECTION
                            && datatype == DataType.NVIEW)
                    {
                        Diagnostic d = new Diagnostic(
                                new Range(new Position(startLine, startIndex),
                                          new Position(startLine, endIndex)),
                                "Type mismatch: cannot reassign collection variable '"
                                        + variableName + "' to a form record");
                        d.setSeverity(DiagnosticSeverity.Error);
                        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                        scriptAnalyser.addDiagnostic(d);
                        return datatype;
                    }

                    if (datatype == DataType.NVIEW && existing != null)
                    {
                        FormSymbol fetchedForm = ExpressionValidator
                                .resolveFetchedFormFromExpression(expressionContext, scriptAnalyser);

                        if(existing.getDatatype()==DataType.NVIEW)
                        {
                            if(existing.getFetchedFormSymbol()!=fetchedForm) {
                                Diagnostic d = new Diagnostic(
                                        new Range(new Position(startLine, startIndex),
                                                new Position(startLine, endIndex)),
                                        "'" + variableName + "' already assigned to another form. can't reassign");
                                d.setSeverity(DiagnosticSeverity.Error);
                                d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                                scriptAnalyser.addDiagnostic(d);
                            }
                        }
                        if (fetchedForm != null)
                        {
                            existing.setLookupValue(ExpressionValidator.isRecordLookupValue(expressionContext, scriptAnalyser));
                            existing.setLookupElement(ExpressionValidator.isLookupIdArgument(expressionContext, scriptAnalyser));
                            existing.setFetchedFormSymbol(fetchedForm);
                        }
                    }

                }
            }
        }
        return datatype;
    }

    private static void validateLhsMemberAccess(FetchEndlessContext ctx,
            List<MemberIdentifierContext> members, DataType assignedType, DelugeScriptAnalyser scriptAnalyser)
    {
        String baseVar    = ctx.identifier().getText();
        int    baseLine   = ctx.identifier().getStart().getLine() - 1;
        int    baseStart  = ctx.identifier().getStart().getCharPositionInLine();
        int    baseEnd    = baseStart + baseVar.length();

        if (!scriptAnalyser.getDeclaredVariables().containsKey(baseVar))
        {

            boolean rowWritable = "row".equalsIgnoreCase(baseVar)
                    && scriptAnalyser.getWorkflowType().isSubFormAction();
            if ("old".equalsIgnoreCase(baseVar) || ("row".equalsIgnoreCase(baseVar) && !rowWritable))
            {
                Diagnostic d = new Diagnostic(
                        new Range(new Position(baseLine, baseStart),
                                  new Position(baseLine, baseEnd)),
                        "'" + baseVar + "' is read-only and cannot be used as an assignment target");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                scriptAnalyser.addDiagnostic(d);
                return;
            }

            String rowSubform = scriptAnalyser.getRowSubformFieldName();
            if (rowSubform != null && rowSubform.equalsIgnoreCase(baseVar))
            {
                return;
            }

            if ("thisapp".equalsIgnoreCase(baseVar))
            {
                validateThisappVariableAssignment(members, scriptAnalyser);
                return;
            }

            if ("input".equalsIgnoreCase(baseVar))
            {
                if (!members.isEmpty())
                {
                    String paramName = members.get(0).getText();

                    boolean declared = scriptAnalyser.getDeclaredVariables().keySet().stream()
                            .anyMatch(paramName::equalsIgnoreCase);
                    if (!declared
                            && (scriptAnalyser.getWorkflowFormSymbol()==null || scriptAnalyser.lookupField(scriptAnalyser.getWorkflowFormSymbol(), paramName) == null))
                    {
                        MemberIdentifierContext tok = members.get(0);
                        int sl  = tok.getStart().getLine() - 1;
                        int sc  = tok.getStart().getCharPositionInLine();
                        int ec  = sc + paramName.length();
                        Diagnostic d = new Diagnostic(
                                new Range(new Position(sl, sc), new Position(sl, ec)),
                                "Field '" + paramName + "' not exist");
                        d.setSeverity(DiagnosticSeverity.Error);
                        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                        scriptAnalyser.addDiagnostic(d);
                    }
                    validateInputFieldWriteAccess(members, assignedType, scriptAnalyser);
                    validateCustomFieldWrite(members, scriptAnalyser);
                    validateInputChildFieldWrite(members, scriptAnalyser);
                }

                return;
            }

            if (rowWritable)
            {
                com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol rowForm
                        = scriptAnalyser.getRowFormSymbol();
                if (rowForm != null)
                {
                    org.eclipse.lsp4j.Range dummyRange = new org.eclipse.lsp4j.Range(
                            new org.eclipse.lsp4j.Position(0, 0), new org.eclipse.lsp4j.Position(0, 0));
                    com.zoho.deluge.langserver.v1.compiler.DeclaredVariable rowVar =
                            new com.zoho.deluge.langserver.v1.compiler.DeclaredVariable(
                                    dummyRange,
                                    com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType.NVIEW);
                    rowVar.setFetchedFormSymbol(rowForm);
                    scriptAnalyser.getDeclaredVariables().put("row", rowVar);

                }
                else
                {
                    return;
                }
            }
            else
            {
                Diagnostic d = new Diagnostic(
                        new Range(new Position(baseLine, baseStart),
                                  new Position(baseLine, baseEnd)),
                        "'" + baseVar + "' is not declared");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                scriptAnalyser.addDiagnostic(d);
                return;
            }
        }

        if ("input".equalsIgnoreCase(baseVar) && scriptAnalyser.getWorkflowFormSymbol() != null
                && members.size() == 1)
        {
            MemberIdentifierContext fieldCtx = members.get(0);
            String fieldName  = fieldCtx.getText();
            int    startLine  = fieldCtx.getStart().getLine() - 1;
            int    startCol   = fieldCtx.getStart().getCharPositionInLine();
            int    endCol     = startCol + fieldName.length();
            ExpressionValidator.validateInputFieldAccess(fieldName, startLine, startCol, endCol, scriptAnalyser);
            validateInputFieldWriteAccess(members, assignedType, scriptAnalyser);
        }

        DeclaredVariable baseVarSym = scriptAnalyser.getDeclaredVariables().get(baseVar);
        if (baseVarSym != null
                && baseVarSym.getDatatype() == DataType.NVIEW
                && baseVarSym.getFetchedFormSymbol() != null)
        {
            FormSymbol formSym = baseVarSym.getFetchedFormSymbol();

            if (members.size() == 1) {
                MemberIdentifierContext fieldCtx = members.get(0);
                String fieldName = fieldCtx.getText();
                if (scriptAnalyser.lookupField(formSym, fieldName) == null
                        && !ExpressionValidator.isCreatorSystemField(fieldName))
                {
                    int startLine = fieldCtx.getStart().getLine() - 1;
                    int startCol  = fieldCtx.getStart().getCharPositionInLine();
                    int endCol    = startCol + fieldName.length();
                    Diagnostic d  = new Diagnostic(
                            new Range(new Position(startLine, startCol),
                                      new Position(startLine, endCol)),
                            "Field '" + fieldName + "' does not exist in '"
                            + formSym.getLinkName() + "'");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                    scriptAnalyser.addDiagnostic(d);
                } else if (!("row".equalsIgnoreCase(baseVar)
                        && scriptAnalyser.getWorkflowType() != null
                        && scriptAnalyser.getWorkflowType().isSubFormAction())) {

                    validateFetchedRecordFieldWrite(formSym, fieldCtx, assignedType, scriptAnalyser);
                }
            } else if (members.size() == 2) {

                MemberIdentifierContext parentCtx = members.get(0);
                String parentName = parentCtx.getText();
                FieldSymbol parentField = scriptAnalyser.lookupField(formSym, parentName);
                if (parentField == null && !ExpressionValidator.isCreatorSystemField(parentName)) {
                    int startLine = parentCtx.getStart().getLine() - 1;
                    int startCol  = parentCtx.getStart().getCharPositionInLine();
                    int endCol    = startCol + parentName.length();
                    Diagnostic d  = new Diagnostic(
                            new Range(new Position(startLine, startCol),
                                      new Position(startLine, endCol)),
                            "Field '" + parentName + "' does not exist in '"
                            + formSym.getLinkName() + "'");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                    scriptAnalyser.addDiagnostic(d);
                } else if (CustomFieldValidator.isCustomField(parentField)) {

                    CustomFieldValidator.validate(parentField, members.get(1),
                            CustomFieldValidator.Usage.ASSIGNMENT, scriptAnalyser);
                } else if (parentField != null && parentField.isCompositeField()) {

                    MemberIdentifierContext subCtx = members.get(1);
                    String subFieldName = subCtx.getText();
                    if (!parentField.getCompositeSubFields().contains(subFieldName.toLowerCase())) {
                        int startLine = subCtx.getStart().getLine() - 1;
                        int startCol  = subCtx.getStart().getCharPositionInLine();
                        int endCol    = startCol + subFieldName.length();
                        Diagnostic d  = new Diagnostic(
                                new Range(new Position(startLine, startCol),
                                          new Position(startLine, endCol)),
                                "'" + subFieldName + "' is not a valid sub-field of '"
                                + parentName + "'. Valid sub-fields: "
                                + parentField.getCompositeSubFields());
                        d.setSeverity(DiagnosticSeverity.Error);
                        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                        scriptAnalyser.addDiagnostic(d);
                    }
                } else if (parentField != null) {

                    scriptAnalyser.addDiagnostics(members.get(1), baseVar + "." + parentName + "."
                            + members.get(1).getText() + " this type of updation is not supported.");
                }
            }
        }
    }

    private static void validateCustomFieldWrite(List<MemberIdentifierContext> members,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (members.size() != 2 || scriptAnalyser.getWorkflowFormSymbol() == null)
        {
            return;
        }
        FieldSymbol fieldSym = scriptAnalyser.getWorkflowFormSymbol().getField(members.get(0).getText());
        if (CustomFieldValidator.isCustomField(fieldSym))
        {
            CustomFieldValidator.validate(fieldSym, members.get(1),
                    CustomFieldValidator.Usage.ASSIGNMENT, scriptAnalyser);
        }
    }

    private static void validateInputChildFieldWrite(List<MemberIdentifierContext> members,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (members.size() != 2 || scriptAnalyser.getWorkflowFormSymbol() == null)
        {
            return;
        }
        FieldSymbol parent = scriptAnalyser.getWorkflowFormSymbol().getField(members.get(0).getText());
        if (parent == null)
        {
            return;
        }
        String childName = members.get(1).getText();
        boolean missing = false;
        if (parent.isCompositeField())
        {
            missing = !parent.getCompositeSubFields().contains(childName.toLowerCase(java.util.Locale.ROOT));
        }
        else if (parent.isSubFormField())
        {
            FormSymbol rowForm = ExpressionValidator.resolveSubFormSymbol(parent, scriptAnalyser.getAppSymbolTable());
            missing = rowForm != null && scriptAnalyser.lookupField(rowForm, childName) == null
                    && !ExpressionValidator.isCreatorSystemField(childName);
        }
        if (missing)
        {
            scriptAnalyser.addDiagnostics(members.get(1), childName + " doesn't exist in "
                    + members.get(0).getText() + " field");
        }
    }

    private static void validateInputFieldWriteAccess(List<MemberIdentifierContext> members,
            DataType assignedType, DelugeScriptAnalyser scriptAnalyser)
    {
        if (members.size() != 1 || scriptAnalyser.getWorkflowFormSymbol() == null
                || scriptAnalyser.getWorkflowType().isFormulaContext())
        {
            return;
        }
        MemberIdentifierContext fieldCtx = members.get(0);
        String fieldName = fieldCtx.getText();
        FieldSymbol fieldSym = scriptAnalyser.getWorkflowFormSymbol().getField(fieldName);
        if (fieldSym == null)
        {
            return;
        }
        int startLine = fieldCtx.getStart().getLine() - 1;
        int startCol  = fieldCtx.getStart().getCharPositionInLine();
        validateLhsFieldWriteAccess(fieldSym, fieldName, startLine, startCol, startCol + fieldName.length(),
                scriptAnalyser);
        validateAssignedType(fieldSym, fieldName, assignedType, startLine, startCol, startCol + fieldName.length(),
                scriptAnalyser);
    }

    private static DataType normalizeDateType(DataType type)
    {
        return type == DataType.DATE ? DataType.TIMESTAMP : type;
    }

    static String recordAssignedTypeMismatch(FieldSymbol fieldSym, String fieldName, DataType assignedType)
    {
        if (assignedType == null || fieldSym.isFormulaField())
        {
            return null;
        }
        DataType expected = normalizeDateType(FormulaFieldValidator.fieldSymbolToDataType(fieldSym));
        DataType given = normalizeDateType(assignedType);
        if (expected != DataType.NUMBER && expected != DataType.STRING && expected != DataType.BOOLEAN
                && expected != DataType.TIMESTAMP)
        {
            return null;
        }
        if (given != DataType.BOOLEAN && given != DataType.MAP && given != DataType.TIMESTAMP)
        {
            return null;
        }
        if (expected == given)
        {
            return null;
        }
        return "Expecting " + expected.name().toLowerCase(java.util.Locale.ROOT) + " expression found "
                + given.name().toLowerCase(java.util.Locale.ROOT) + " expression";
    }

    private static void validateAssignedType(FieldSymbol fieldSym, String fieldName, DataType assignedType,
            int startLine, int startCol, int endCol, DelugeScriptAnalyser scriptAnalyser)
    {
        if (assignedType == null || fieldSym.isFormulaField())
        {
            return;
        }
        DataType given = normalizeDateType(assignedType);
        if (given == DataType.NULL || given == DataType.OBJECT || given == DataType.LIST
                || given == DataType.COLLECTION || given == DataType.FILE || given == DataType.NVIEW
                || given == DataType.COMPOSITE)
        {
            return;
        }
        String fieldType = fieldSym.getFieldType() == null ? ""
                : fieldSym.getFieldType().toLowerCase(java.util.Locale.ROOT);
        boolean accepted;
        switch (fieldType)
        {
            case "email": case "url": case "image": case "upload": case "uploadfile": case "upload file":
            case "signature":
                accepted = given == DataType.STRING;
                break;
            case "number": case "decimal": case "float": case "percentage": case "currency":
                accepted = given == DataType.STRING || given == DataType.NUMBER || given == DataType.DECIMAL;
                break;
            case "date": case "datetime":
                accepted = given == DataType.STRING || given == DataType.TIMESTAMP;
                break;
            case "checkbox": case "decisionbox":
                accepted = given == DataType.STRING || given == DataType.BOOLEAN || given == DataType.NUMBER;
                break;
            default:
                accepted = true;
        }
        if (accepted)
        {
            return;
        }
        Diagnostic d = new Diagnostic(
                new Range(new Position(startLine, startCol), new Position(startLine, endCol)),
                given.name().toLowerCase(java.util.Locale.ROOT) + " value cannot be assigned to '"
                        + fieldName + "'");
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
        scriptAnalyser.addDiagnostic(d);
    }

    static final java.util.Set<String> UPDATE_RESTRICTED_SYSTEM_FIELDS = java.util.Set.of(
            "id", "added_user", "modified_user", "added_time", "modified_time",
            "added_user_ip_address", "modified_user_ip_address");

    private static void validateFetchedRecordFieldWrite(FormSymbol formSym, MemberIdentifierContext fieldCtx,
            DataType assignedType, DelugeScriptAnalyser scriptAnalyser)
    {
        String fieldName = fieldCtx.getText();
        int startLine = fieldCtx.getStart().getLine() - 1;
        int startCol  = fieldCtx.getStart().getCharPositionInLine();
        int endCol    = startCol + fieldName.length();
        FieldSymbol fieldSym = scriptAnalyser.lookupField(formSym, fieldName);
        String message = null;
        if (fieldSym != null) {
            if (fieldSym.isNotesField()) {
                message = "Notes field '" + fieldName + "' cannot be updated";
            } else {
                validateLhsFieldWriteAccess(fieldSym, fieldName, startLine, startCol, endCol, scriptAnalyser);
                message = recordAssignedTypeMismatch(fieldSym, fieldName, assignedType);
            }
        } else if (UPDATE_RESTRICTED_SYSTEM_FIELDS.contains(fieldName.toLowerCase(java.util.Locale.ROOT))) {
            message = "System field '" + fieldName + "' cannot be updated";
        }
        if (message != null) {
            Diagnostic d = new Diagnostic(
                    new Range(new Position(startLine, startCol), new Position(startLine, endCol)), message);
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
            scriptAnalyser.addDiagnostic(d);
        }
    }

    private static void validateLhsFieldWriteAccess(FieldSymbol fieldSym, String variableName,
            int startLine, int startIndex, int endIndex,
            DelugeScriptAnalyser scriptAnalyser)
    {
        String message = null;
        if (fieldSym.isFormulaField()) {
            message = "Formula field '" + variableName + "' cannot be updated";
        } else if (fieldSym.isAutoNumberField()) {
            message = "Auto-number field '" + variableName + "' cannot be updated";
        } else if (fieldSym.isSignatureField()) {
            message = "Signature field '" + variableName + "' cannot be updated";
        } else if (fieldSym.isBlueprintField()) {
            message = "Blueprint/stage field '" + variableName + "' cannot be updated";
        } else if (fieldSym.isZiaField()) {
            message = "ZIA field '" + variableName + "' cannot be updated";
        }
        if (message != null) {
            Diagnostic d = new Diagnostic(
                    new Range(new Position(startLine, startIndex), new Position(startLine, endIndex)),
                    message);
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
            scriptAnalyser.addDiagnostic(d);
        }
    }

    private static void validateThisappVariableAssignment(List<MemberIdentifierContext> members,
            DelugeScriptAnalyser scriptAnalyser)
    {
        if (members.isEmpty()
                || !"variables".equalsIgnoreCase(members.get(0).getText()))
        {

            return;
        }

        AppSymbolTable appTable = scriptAnalyser.getAppSymbolTable();
        if (appTable == null)
        {
            return;
        }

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
            groupName = AppVariableSymbol.DEFAULT_GROUP;
            varName   = members.get(1).getText();
            varToken  = members.get(1);
        }
        else
        {
            return;
        }

        scriptAnalyser.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.APP_VARIABLE, groupName);
        scriptAnalyser.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.APP_VARIABLE, groupName + "." + varName);
        if (appTable.hasAppVariable(groupName, varName))
        {
            return;
        }

        boolean isDefaultGroup = AppVariableSymbol.DEFAULT_GROUP.equals(groupName);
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

        if (varToken == null || varToken.getStart() == null) { return; }
        int startLine = varToken.getStart().getLine() - 1;
        int startCol  = varToken.getStart().getCharPositionInLine();
        int endCol    = startCol + varToken.getText().length();
        Diagnostic d  = new Diagnostic(
                new Range(new Position(startLine, startCol), new Position(startLine, endCol)),
                message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.ASSIGNMENT_ERROR.code());
        scriptAnalyser.addDiagnostic(d);
    }
}
