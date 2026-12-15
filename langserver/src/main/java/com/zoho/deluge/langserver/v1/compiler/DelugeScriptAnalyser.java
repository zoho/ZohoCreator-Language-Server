package com.zoho.deluge.langserver.v1.compiler;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.util.*;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.tree.ParseTree;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.validator.AssignmentValidator;
import com.zoho.deluge.langserver.v1.validator.ExpressionValidator;
import com.zoho.deluge.langserver.v1.validator.IFStatementValidator;
import com.zoho.deluge.langserver.v1.validator.SendmailStatementValidator;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.AssignmentStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.BracketExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.BreakStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.CancelSubmitStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.CollectionExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.CollectiveDatatypesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ConstantExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ContinueStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.DelugefunctionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.DeleteStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FetchStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ForEachStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FunctionCallContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FunctionCallStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FunctionReturnDatatypeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.IfStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.NfsFunctionCallContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ParameterContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.AddPickListItemContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ClientTasksContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.DebuggerStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExecuteshellscriptStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.FtpTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InsertTaskStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InvokeapiStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InvokeIntegrationStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InvokeurlStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.JsArgTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.MessageTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.MyFetchEndlessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.PushnotificationStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.QueueStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ReloadTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ReturnStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendmailStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendsmsStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SftpTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ShareUnShareTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.StatementBlockContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.StatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ThrowsStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.TryCatchStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.UpdateMultiColumnStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.BooleanExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ConditionalStateContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.NotStateContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.OrStateContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.RelationalStateContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.WorkflowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ZiaTaskContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ParserBaseVisitor;

public class DelugeScriptAnalyser extends DelugeV1ParserBaseVisitor<DataType> {
	public static final String IDENTIFIER_FUNCTION_CALL_REGEX ="^[A-Za-z_0-9]+(\\.[A-Za-z_0-9.]+\\(.*\\))+$";
	public static final String FUNCTION_CALL_REGEX = "^[A-Za-z_0-9.]+\\(.*\\)$";

	private final List<Diagnostic> diagnostics;
	private final SortedMap<String,DeclaredVariable> declaredVariables = new TreeMap<>();
    private final Map<String,DeclaredVariable> functionParameters = new java.util.LinkedHashMap<>();

    private Range scopeRange = null;
    private boolean isLooping = false;

    private DataType currentFunctionReturnType = null;
    private boolean currentFunctionHasReturn = false;

    private FormSymbol formSymbol;

    private FormSymbol workflowFormSymbol;

    private FormSymbol rowFormSymbol;

    public FormSymbol getRowFormSymbol() { return rowFormSymbol; }
    public void setRowFormSymbol(FormSymbol rowFormSymbol) { this.rowFormSymbol = rowFormSymbol; }

    public void setPageParameters(java.util.Map<String, DataType> pageParameters) {
        if (pageParameters == null) {
            return;
        }
        org.eclipse.lsp4j.Range dummyRange = new org.eclipse.lsp4j.Range(
                new org.eclipse.lsp4j.Position(0, 0), new org.eclipse.lsp4j.Position(0, 0));
        for (java.util.Map.Entry<String, DataType> entry : pageParameters.entrySet()) {
            DataType fieldDataType = entry.getValue() != null ? entry.getValue() : DataType.OBJECT;
            declaredVariables.put(entry.getKey(), new DeclaredVariable(dummyRange, fieldDataType));
        }
    }

    private String rowSubformFieldName;

    public String getRowSubformFieldName() { return rowSubformFieldName; }
    public void setRowSubformFieldName(String name) { this.rowSubformFieldName = name; }

    private int criteriaDepth;

    private String alertNotAllowedMessage() {
        if (workflowType.isStandalone()) {
            return "'alert' task cannot be used in standalone functions or 'type = functions' workflows. "
                    + "It can be used only in on load, on validate, on change, on delete actions.";
        }
        if (workflowType == WorkflowType.CUSTOM_ACTION) {
            return "'alert' task can be used only in on load, on validate and on change actions; "
                    + "not in report custom actions (type = functions)";
        }
        return "'alert' is only valid in on-load, on-submit (on-validate), on-delete form workflows";
    }

    public void enterCriteria() { criteriaDepth++; }
    public void exitCriteria() { criteriaDepth--; }
    public boolean isInCriteria() { return criteriaDepth > 0; }

    private WorkflowType workflowType = WorkflowType.DEFAULT;

    private AppSymbolTable appSymbolTable;

	public DelugeScriptAnalyser(List<Diagnostic> diagnostics)
	{
		this.diagnostics = diagnostics;
	}

	@Override
	public DataType visit(ParseTree tree)
	{
		DataType type = super.visit(tree);
		if (tree instanceof org.antlr.v4.runtime.ParserRuleContext root && root.getParent() == null)
		{
			com.zoho.deluge.langserver.v1.validator.DelugeRestrictionsValidator.validate(root, this);
		}
		return type;
	}

    public Range getScopeRange() {
        return scopeRange;
    }

    public FormSymbol getFormSymbol() {
        return formSymbol;
    }

    public void setFormSymbol(FormSymbol formSymbol) {
        this.formSymbol = formSymbol;
    }

    public FormSymbol getWorkflowFormSymbol() {
        return workflowFormSymbol;
    }

    public void initFormSymbol(FormSymbol formSymbol) {
        this.formSymbol = formSymbol;
        this.workflowFormSymbol = formSymbol;
    }

    public WorkflowType getWorkflowType() {
        return workflowType;
    }

    public void setWorkflowType(WorkflowType workflowType) {
        this.workflowType = workflowType;
    }

    public AppSymbolTable getAppSymbolTable() {
        return appSymbolTable;
    }

    public void setAppSymbolTable(AppSymbolTable appSymbolTable) {
        this.appSymbolTable = appSymbolTable;
    }

    private java.net.URI documentURI;

    public java.net.URI getDocumentURI() { return documentURI; }

    public void setDocumentURI(java.net.URI documentURI) { this.documentURI = documentURI; }

    public void recordFormReference(String formName) {
        if (appSymbolTable != null && documentURI != null && formName != null) {
            appSymbolTable.recordFormReference(documentURI, formName);
        }
    }

    public FieldSymbol lookupField(FormSymbol form, String fieldName) {
        if (form == null) {
            return null;
        }
        recordFieldReference(form.getLinkName(), fieldName);
        return form.getField(fieldName);
    }

    public FormSymbol lookupForm(AppSymbolTable table, String formName) {
        if (table == null) {
            return null;
        }
        if (documentURI != null && formName != null) {
            table.recordFormReference(documentURI, formName);
        }
        return table.getForm(formName);
    }

    public void recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind kind,
                                String key) {
        if (appSymbolTable != null && documentURI != null && key != null) {
            appSymbolTable.recordReference(kind, documentURI, key);
        }
    }

    public void recordFieldReference(String formName, String fieldName) {
        if (appSymbolTable != null && documentURI != null && formName != null && fieldName != null
                && !ExpressionValidator.isCreatorSystemField(fieldName)) {
            appSymbolTable.recordFormReference(documentURI, formName);
            appSymbolTable.recordFieldReference(documentURI, formName, fieldName);
        }
    }

	private java.util.Map<String, com.zoho.deluge.langserver.dscript.model.PageComponentBean> pageElements;

	public void setPageElements(java.util.Map<String, com.zoho.deluge.langserver.dscript.model.PageComponentBean> pageElements)
	{
		this.pageElements = pageElements;
	}

	private boolean pageClientScript;

	public void setPageClientScript(boolean pageClientScript)
	{
		this.pageClientScript = pageClientScript;
	}

	public boolean isPageClientScript()
	{
		return pageClientScript;
	}

	public Map<String,DeclaredVariable> getDeclaredVariables()
	{
		return declaredVariables;
	}

    public Map<String,DeclaredVariable> getFunctionParameters()
    {
        return functionParameters;
    }

	@Override
	public DataType visitWorkflow(WorkflowContext ctx)
	{
		for (StatementContext stmt : ctx.statement())
		{
			visit(stmt);
		}

		if (ctx.cancelSubmitStatement() != null)
		{
			visit(ctx.cancelSubmitStatement());
		}
		return DataType.NULL;
	}

	@Override
	public DataType visitAssignmentStatement(AssignmentStatementContext ctx) {
		return AssignmentValidator.validate(ctx, this);

	}

	@Override
	public DataType visitExpression(ExpressionContext ctx) {
		return ExpressionValidator.validate(ctx, this);
	}

	@Override
	public DataType visitFunctionCall(FunctionCallContext ctx) {
		DataType datatype;
		IdentifierContext functionName = ctx.identifier();
		int functionType = functionName.getStart().getType();
		switch(functionType)
		{
			case DelugeV1Parser.MAP_DATATYPE:
				datatype=DataType.MAP;
			    break;

			case DelugeV1Parser.LIST_DATATYPE: {
				for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext argCtx : ctx.expression()) {
					visitExpression(argCtx);
				}

				if (workflowType == WorkflowType.FORMULA) {
					com.zoho.deluge.langserver.v1.validator.ExpressionValidator.emitFormulaRestrictionDiagnostic(
							ctx, "List declarations are not supported in formula field expressions", this);
				}
				datatype = DataType.LIST;
			    break;
			}

			case DelugeV1Parser.COLLECTION_DATATYPE: {
				for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext argCtx : ctx.expression()) {
					visitExpression(argCtx);
				}

				if (workflowType == WorkflowType.FORMULA) {
					com.zoho.deluge.langserver.v1.validator.ExpressionValidator.emitFormulaRestrictionDiagnostic(
							ctx, "Collection expressions are not supported in formula field expressions", this);
				}
				datatype = DataType.COLLECTION;
				break;
			}

			default :

				String fnRawName = functionName.getText();

				if ("isEmpty".equalsIgnoreCase(fnRawName)) {
					for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext argCtx : ctx.expression()) {
						visitExpression(argCtx);
					}
					int isEmptyLine = functionName.getStart().getLine() - 1;
					int isEmptyCol  = functionName.getStart().getCharPositionInLine();
					Diagnostic isEmptyDiag = new Diagnostic(
							new Range(new Position(isEmptyLine, isEmptyCol),
									  new Position(isEmptyLine, isEmptyCol + fnRawName.length())),
							"'.isEmpty()' is not supported; use '.count() == 0' instead");
					isEmptyDiag.setSeverity(DiagnosticSeverity.Error);
					isEmptyDiag.setCode(DiagnosticsCodeRegistry.UNSUPPORTED_SYNTAX.code());
					addDiagnostic(isEmptyDiag);
					datatype = DataType.BOOLEAN;
					break;
				}

				if ("if".equalsIgnoreCase(fnRawName)) {
					List<com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext> ifArgs = ctx.expression();

					DataType trueType = null, falseType = null;
					for (int i = 0; i < ifArgs.size(); i++) {
						DataType t = visitExpression(ifArgs.get(i));
						if (i == 1) { trueType = t; }
						if (i == 2) { falseType = t; }
					}
					if (ifArgs.size() != 3) {
						int ifLine = functionName.getStart().getLine() - 1;
						int ifCol  = functionName.getStart().getCharPositionInLine();
						Diagnostic ifDiag = new Diagnostic(
								new Range(new Position(ifLine, ifCol),
										new Position(ifLine, ifCol + fnRawName.length())),
								"if() requires exactly 3 arguments (condition, trueValue, falseValue) but "
										+ ifArgs.size() + " were provided");
						ifDiag.setSeverity(DiagnosticSeverity.Error);
						ifDiag.setCode(DiagnosticsCodeRegistry.FUNCTION_ARGUMENT_COUNT.code());
						addDiagnostic(ifDiag);
					}

					datatype = (trueType != null && trueType == falseType) ? trueType : DataType.OBJECT;
					break;
				}

				if ("ifnull".equalsIgnoreCase(fnRawName)) {
					List<com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext> nullArgs = ctx.expression();

					DataType exprType = null, defaultType = null;
					for (int i = 0; i < nullArgs.size(); i++) {
						DataType t = visitExpression(nullArgs.get(i));
						if (i == 0) { exprType    = t; }
						if (i == 1) { defaultType = t; }
					}
					if (nullArgs.size() != 2) {
						int inLine = functionName.getStart().getLine() - 1;
						int inCol  = functionName.getStart().getCharPositionInLine();
						Diagnostic inDiag = new Diagnostic(
								new Range(new Position(inLine, inCol),
										new Position(inLine, inCol + fnRawName.length())),
								"ifnull() requires exactly 2 arguments (expr, defaultValue) but "
										+ nullArgs.size() + " were provided");
						inDiag.setSeverity(DiagnosticSeverity.Error);
						inDiag.setCode(DiagnosticsCodeRegistry.FUNCTION_ARGUMENT_COUNT.code());
						addDiagnostic(inDiag);
					}

					datatype = (exprType != null && exprType == defaultType) ? exprType : DataType.OBJECT;
					break;
				}

				if ("openUrl".equalsIgnoreCase(fnRawName)) {
					List<com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext> openUrlArgs = ctx.expression();

					for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext arg : openUrlArgs) {
						visitExpression(arg);
					}
					if (openUrlArgs.size() < 2 || openUrlArgs.size() > 3) {
						int ouLine = functionName.getStart().getLine() - 1;
						int ouCol  = functionName.getStart().getCharPositionInLine();
						Diagnostic ouDiag = new Diagnostic(
								new Range(new Position(ouLine, ouCol),
										new Position(ouLine, ouCol + fnRawName.length())),
								"openUrl requires 2 or 3 arguments (url, windowType [, windowArg]) but "
										+ openUrlArgs.size() + " were provided");
						ouDiag.setSeverity(DiagnosticSeverity.Error);
						ouDiag.setCode(DiagnosticsCodeRegistry.FUNCTION_ARGUMENT_COUNT.code());
						addDiagnostic(ouDiag);
					}
					datatype = DataType.OBJECT;
					break;
				}

				if ("alert".equalsIgnoreCase(fnRawName)) {
					List<com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext> alertArgs = ctx.expression();
					if (workflowType != null && !workflowType.isAlertWorkflow()) {
						int startLine = functionName.getStart().getLine() - 1;
						int startCol  = functionName.getStart().getCharPositionInLine();
						String alertMsg = alertNotAllowedMessage();
						Diagnostic alertDiag = new Diagnostic(
								new Range(new Position(startLine, startCol),
										new Position(startLine, startCol + fnRawName.length())),
								alertMsg);
						alertDiag.setSeverity(DiagnosticSeverity.Error);
						alertDiag.setCode(DiagnosticsCodeRegistry.FUNCTION_ARGUMENT_COUNT.code());
						addDiagnostic(alertDiag);
					}
					if (alertArgs.size() != 2) {
						int alLine = functionName.getStart().getLine() - 1;
						int alCol  = functionName.getStart().getCharPositionInLine();
						Diagnostic alDiag = new Diagnostic(
								new Range(new Position(alLine, alCol),
										new Position(alLine, alCol + fnRawName.length())),
								"alert() requires exactly 2 arguments (fieldName, message) but "
										+ alertArgs.size() + " were provided");
						alDiag.setSeverity(DiagnosticSeverity.Error);
						alDiag.setCode(DiagnosticsCodeRegistry.FUNCTION_ARGUMENT_COUNT.code());
						addDiagnostic(alDiag);
					}
					for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext arg : alertArgs) {
						visitExpression(arg);
					}
					datatype = DataType.OBJECT;
					break;
				}

				if ("getUrl".equalsIgnoreCase(fnRawName)
						|| "postUrl".equalsIgnoreCase(fnRawName)
						|| "putUrl".equalsIgnoreCase(fnRawName)
						|| "deleteUrl".equalsIgnoreCase(fnRawName)) {
					List<com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext> urlArgs = ctx.expression();
					List<DataType> urlArgTypes = new ArrayList<>(urlArgs.size());
					for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext arg : urlArgs) {
						urlArgTypes.add(visitExpression(arg));
					}
					boolean isGetUrl = "getUrl".equalsIgnoreCase(fnRawName);

					for (int ui = 0; ui < urlArgs.size(); ui++) {
						DataType given = urlArgTypes.get(ui);
						boolean scalarOrList = given == DataType.NUMBER || given == DataType.DECIMAL
								|| given == DataType.TIMESTAMP || given == DataType.DATE || given == DataType.LIST;
						DataType expected = null;
						if (ui == 0 && (scalarOrList || given == DataType.BOOLEAN || given == DataType.MAP)) {
							expected = DataType.STRING;
						} else if (isGetUrl && ui == 1 && (scalarOrList || given == DataType.STRING)) {
							expected = DataType.MAP;
						} else if (isGetUrl && ui == 2 && (scalarOrList || given == DataType.STRING || given == DataType.MAP)) {
							expected = DataType.BOOLEAN;
						}
						if (expected != null) {
							ExpressionValidator.emitArgTypeMismatch(urlArgs.get(ui), fnRawName, ui + 1, expected, given, this);
						}
					}
					int urlMinArgs = isGetUrl ? 1 : 2;
					int urlMaxArgs = isGetUrl ? 3 : 4;
					if (urlArgs.size() < urlMinArgs || urlArgs.size() > urlMaxArgs) {
						int urlLine = functionName.getStart().getLine() - 1;
						int urlCol  = functionName.getStart().getCharPositionInLine();
						String urlSig = isGetUrl
								? "url [, headers [, isDetailed]]"
								: "url, body [, headers [, isDetailed]]";
						Diagnostic urlDiag = new Diagnostic(
								new Range(new Position(urlLine, urlCol),
										new Position(urlLine, urlCol + fnRawName.length())),
								fnRawName + " requires " + urlMinArgs + " to " + urlMaxArgs
										+ " arguments (" + urlSig + ") but " + urlArgs.size() + " were provided");
						urlDiag.setSeverity(DiagnosticSeverity.Error);
						urlDiag.setCode(DiagnosticsCodeRegistry.FUNCTION_ARGUMENT_COUNT.code());
						addDiagnostic(urlDiag);
					}
					datatype = resolveUrlFunctionReturnType(urlArgs);
					break;
				}

				if ("invokeUrl".equalsIgnoreCase(fnRawName)) {
					List<com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext> invokeArgs = ctx.expression();
					for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext arg : invokeArgs) {
						visitExpression(arg);
					}
					if (invokeArgs.size() < 2 || invokeArgs.size() > 5) {
						int ivLine = functionName.getStart().getLine() - 1;
						int ivCol  = functionName.getStart().getCharPositionInLine();
						Diagnostic ivDiag = new Diagnostic(
								new Range(new Position(ivLine, ivCol),
										new Position(ivLine, ivCol + fnRawName.length())),
								"invokeUrl requires 2 to 5 arguments (url, httpMethod [, body [, headers [, isDetailed]]]) but "
										+ invokeArgs.size() + " were provided");
						ivDiag.setSeverity(DiagnosticSeverity.Error);
						ivDiag.setCode(DiagnosticsCodeRegistry.FUNCTION_ARGUMENT_COUNT.code());
						addDiagnostic(ivDiag);
					}
					datatype = resolveInvokeUrlReturnType(invokeArgs);
					break;
				}

				if ("encodeUrl".equalsIgnoreCase(fnRawName)) {
					List<com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext> encArgs = ctx.expression();
					for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext arg : encArgs) {
						visitExpression(arg);
					}
					if (encArgs.size() != 1) {
						int enLine = functionName.getStart().getLine() - 1;
						int enCol  = functionName.getStart().getCharPositionInLine();
						Diagnostic enDiag = new Diagnostic(
								new Range(new Position(enLine, enCol),
										new Position(enLine, enCol + fnRawName.length())),
								"encodeUrl requires exactly 1 argument (text) but "
										+ encArgs.size() + " were provided");
						enDiag.setSeverity(DiagnosticSeverity.Error);
						enDiag.setCode(DiagnosticsCodeRegistry.FUNCTION_ARGUMENT_COUNT.code());
						addDiagnostic(enDiag);
					}
					datatype = DataType.STRING;
					break;
				}

				if (appSymbolTable != null) {
					com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol userFn =
							appSymbolTable.getUserFunction(fnRawName);

					if (documentURI != null
							&& (userFn != null || DelugeFunction.getStaticBuiltInFunction(fnRawName) == null)) {
						appSymbolTable.recordFunctionReference(documentURI, fnRawName);
					}
					if (userFn != null) {
						List<DataType> userFnArgTypes = new ArrayList<>(ctx.expression().size());
						for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext arg : ctx.expression()) {
							userFnArgTypes.add(visitExpression(arg));
						}
						datatype = validateUserFunctionCall(userFn, fnRawName, ctx.expression(), userFnArgTypes,
								functionName, ctx.getParent() instanceof FunctionCallStatementContext);
						break;
					}
				}

				DelugeFunction staticFn = DelugeFunction.getStaticBuiltInFunction(fnRawName);
				if (staticFn != null && staticFn.getReturnType() != null) {
					List<com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext> staticArgs = ctx.expression();
					List<DataType> staticArgTypes = new ArrayList<>(staticArgs.size());
					for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext arg : staticArgs) {
						staticArgTypes.add(visitExpression(arg));
					}
					List<DelugeFunctionArg> argDefs = staticFn.getArguments();
					if (argDefs != null && !argDefs.isEmpty()) {
						int minArgs = 0;
						for (DelugeFunctionArg argDef : argDefs) {
							if (Boolean.TRUE.equals(argDef.getMandatory())) {
								minArgs++;
							}
						}
						int maxArgs = argDefs.size();
						int actualArgs = staticArgs.size();

						if (actualArgs < minArgs || actualArgs > maxArgs + 1) {
							int sfLine = functionName.getStart().getLine() - 1;
							int sfCol  = functionName.getStart().getCharPositionInLine();
							String expectedRange = (minArgs == maxArgs)
									? minArgs + " or " + (minArgs + 1)
									: minArgs + " to " + (maxArgs + 1);
							Diagnostic sfDiag = new Diagnostic(
									new Range(new Position(sfLine, sfCol),
											new Position(sfLine, sfCol + fnRawName.length())),
									"Function '" + fnRawName + "' expects " + expectedRange
											+ " argument(s) but " + actualArgs + " were provided");
							sfDiag.setSeverity(DiagnosticSeverity.Error);
							sfDiag.setCode(DiagnosticsCodeRegistry.FUNCTION_ARGUMENT_COUNT.code());
							addDiagnostic(sfDiag);
						} else {

							int offset = (actualArgs == maxArgs + 1) ? 1 : 0;
							for (int ai = 0; ai < argDefs.size(); ai++) {
								int actualIndex = ai + offset;
								if (actualIndex >= staticArgs.size()) {
									break;
								}
								DataType expected = ExpressionValidator.mapBuiltinArgDataType(
										argDefs.get(ai).getDataType());
								DataType given = staticArgTypes.get(actualIndex);
								if (!ExpressionValidator.isArgTypeCompatible(expected, given)) {
									ExpressionValidator.emitArgTypeMismatch(staticArgs.get(actualIndex),
											fnRawName, actualIndex + 1, expected, given, this);
								}
							}
						}
					}
					datatype = staticFn.getReturnType();
					break;
				}

				int fnStartLine  = functionName.getStart().getLine() - 1;
				int fnStartIndex = functionName.getStart().getCharPositionInLine();
				int fnEndIndex   = fnStartIndex + fnRawName.length();
				Diagnostic fnDiagnostic = new Diagnostic(
						new Range(new Position(fnStartLine, fnStartIndex),
								new Position(fnStartLine, fnEndIndex)),
						"Function '" + fnRawName + "' is not defined");
				fnDiagnostic.setSeverity(DiagnosticSeverity.Error);
				fnDiagnostic.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
				addDiagnostic(fnDiagnostic);
				for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext arg : ctx.expression()) {
					visitExpression(arg);
				}
				datatype = DataType.OBJECT;
				break;

		}
		return datatype;
	}

	public DataType validateUserFunctionCall(
			com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol userFn,
			String fnName,
			List<com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext> args,
			List<DataType> argTypes, ParserRuleContext nameNode, boolean resultDiscarded) {
		int line = nameNode.getStart().getLine() - 1;
		int col  = nameNode.getStart().getCharPositionInLine();
		Range nameRange = new Range(new Position(line, col),
				new Position(line, col + nameNode.getText().length()));
		int expectedParams = userFn.getParams().size();
		int actualParams   = args.size();
		if (actualParams != expectedParams) {
			Diagnostic d = new Diagnostic(nameRange,
					"Function '" + fnName + "' expects " + expectedParams
							+ " argument(s) but " + actualParams + " were provided");
			d.setSeverity(DiagnosticSeverity.Error);
			d.setCode(DiagnosticsCodeRegistry.FUNCTION_ARGUMENT_COUNT.code());
			addDiagnostic(d);
		} else {
			List<com.zoho.deluge.langserver.v1.compiler.application.symboltable
					.UserFunctionSymbol.FunctionParam> params = userFn.getParams();
			for (int pi = 0; pi < params.size(); pi++) {
				DataType expected = params.get(pi).getType();
				DataType given    = argTypes.get(pi);

				boolean lookupId = given == DataType.NVIEW
						&& (expected == DataType.NUMBER || expected == DataType.DECIMAL)
						&& ExpressionValidator.isLookupIdArgument(args.get(pi), this);
				if (!lookupId && !ExpressionValidator.isArgTypeCompatible(expected, given)) {
					String expectedFormName = params.get(pi).getFormName();
					String givenFormName = (given == DataType.NVIEW)
							? resolveArgFormName(args.get(pi))
							: null;
					ExpressionValidator.emitArgTypeMismatch(args.get(pi),
							fnName, pi + 1, expected, given,
							expectedFormName, givenFormName, this);
				}
			}
		}
		DataType returnType = userFn.getReturnType();

		if (returnType == DataType.NULL && !resultDiscarded) {
			Diagnostic d = new Diagnostic(nameRange,
					"Void function '" + fnName + "' cannot be used in expression");
			d.setSeverity(DiagnosticSeverity.Error);
			d.setCode(DiagnosticsCodeRegistry.VOID_FUNCTION_IN_EXPRESSION.code());
			addDiagnostic(d);
		}
		return returnType;
	}

	private String resolveArgFormName(
			com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext argExpr) {
		com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol formSym =
				ExpressionValidator.resolveFetchedFormFromExpression(argExpr, this);
		if (formSym == null && argExpr != null && argExpr.children != null
				&& argExpr.children.size() == 1
				&& argExpr.children.get(0) instanceof com.zoho.deluge.v1.generator.antlr4.grammar
						.DelugeV1Parser.MyFetchEndlessContext) {
			com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.MyFetchEndlessContext mfe =
					(com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.MyFetchEndlessContext)
							argExpr.children.get(0);
			if (mfe.identifier() != null && mfe.memberIdentifier().isEmpty()) {
				DeclaredVariable var = declaredVariables.get(mfe.identifier().getText());
				if (var != null && var.getFetchedFormSymbol() != null) {
					formSym = var.getFetchedFormSymbol();
				}
			}
		}
		return formSym != null ? formSym.getLinkName() : null;
	}

    private static DataType resolveUrlFunctionReturnType(
            List<com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext> args)
    {
        if (args.isEmpty()) {
            return DataType.STRING;
        }
        com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext lastArg =
                args.get(args.size() - 1);

        if (args.size() < 3) {
            return DataType.STRING;
        }

        if (lastArg.getChildCount() == 1) {
            org.antlr.v4.runtime.tree.ParseTree child = lastArg.getChild(0);
            if (child instanceof com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext) {
                child = ((com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext) child).getChild(0);
            }
            if (child instanceof org.antlr.v4.runtime.tree.TerminalNode) {
                org.antlr.v4.runtime.Token token = ((org.antlr.v4.runtime.tree.TerminalNode) child).getSymbol();
                if (token.getType() == DelugeV1Parser.BOOLEAN_CONSTANT) {
                    return "true".equalsIgnoreCase(token.getText()) ? DataType.MAP : DataType.STRING;
                }
            }
        }
        return DataType.OBJECT;
    }

    private static DataType resolveInvokeUrlReturnType(
            List<com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext> args)
    {
        if (args.size() < 2) {
            return DataType.MAP;
        }
        com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext lastArg =
                args.get(args.size() - 1);
        if (lastArg.getChildCount() == 1) {
            org.antlr.v4.runtime.tree.ParseTree child = lastArg.getChild(0);
            if (child instanceof com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext) {
                child = ((com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext) child).getChild(0);
            }
            if (child instanceof org.antlr.v4.runtime.tree.TerminalNode) {
                org.antlr.v4.runtime.Token token = ((org.antlr.v4.runtime.tree.TerminalNode) child).getSymbol();
                if (token.getType() == DelugeV1Parser.BOOLEAN_CONSTANT && "true".equalsIgnoreCase(token.getText())) {
                    return DataType.STRING;
                }
            }
        }
        return DataType.MAP;
    }

	@Override
	public DataType visitNfsFunctionCall(NfsFunctionCallContext ctx) {
		DataType datatype;
		 CollectiveDatatypesContext collectiveContext =  ctx.collectiveDatatypes();
		 int collectiveType = collectiveContext.getStart().getType();
        if (collectiveType == DelugeV1Parser.MAP_DATATYPE) {
            datatype = DataType.MAP;
        } else {
            datatype = DataType.LIST;
        }

        if (workflowType == WorkflowType.FORMULA)
        {
            ExpressionValidator.emitFormulaRestrictionDiagnostic(ctx,
                    (datatype == DataType.MAP
                            ? "Map declarations are not supported in formula field expressions"
                            : "List declarations are not supported in formula field expressions"),
                    this);
        }
		 return datatype;
	}

	@Override
	public DataType visitBracketExpression(BracketExpressionContext ctx) {
		return visit(ctx.expression());
	}

	@Override
	public DataType visitConstantExpression(ConstantExpressionContext ctx) {
		DataType datatype;
		int constantType= ctx.getStart().getType();
		switch(constantType)
		{
			case DelugeV1Parser.DOUBLE_QOUTE_CONSTANT:
				datatype=DataType.STRING;
				break;
			case DelugeV1Parser.SINGLE_QOUTE_CONSTANT:
				datatype=DataType.TIMESTAMP;
				break;
			case DelugeV1Parser.WHOLE_NUMBER_CONSTANT:
				datatype=DataType.NUMBER;
				break;
			case DelugeV1Parser.BOOLEAN_CONSTANT:
				datatype=DataType.BOOLEAN;
				break;
			case DelugeV1Parser.NULL_CONSTANT:
				datatype=DataType.NULL;
				break;
			case DelugeV1Parser.DECIMAL_NUMBER_CONSTANT:
				datatype=DataType.DECIMAL;
				break;
			default:
				datatype=DataType.OBJECT;
				break;

		}
		return datatype;
	}

	@Override
	public DataType visitIdentifier(IdentifierContext ctx) {
		String variableName = ctx.getText();

		if(declaredVariables.containsKey(variableName))
		{
			return declaredVariables.get(variableName).getDatatype();
		}

        if ("thisapp".equalsIgnoreCase(variableName)
                || "zoho".equalsIgnoreCase(variableName)
				|| "input".equalsIgnoreCase(variableName))
        {
            return DataType.OBJECT;
        }

        if ("old".equalsIgnoreCase(variableName)) {
            if (workflowType != null && !workflowType.isOldVariableAllowed()) {
                int startLine = ctx.getStart().getLine() - 1;
                int startCol  = ctx.getStart().getCharPositionInLine();
                Diagnostic d  = new Diagnostic(
                        new Range(new Position(startLine, startCol),
                                  new Position(startLine, startCol + variableName.length())),
                        "'old' is only valid in on-edit workflows; use input.ID != null to guard edit-specific logic");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
                addDiagnostic(d);
            }
            return DataType.OBJECT;
        }

        DelugeConstant sysConst = DelugeFunction.getDelugeConstants().get(variableName.toLowerCase());
        if (sysConst != null) {
            return sysConst.getDataType();
        }

        if (formSymbol != null && (lookupField(formSymbol, variableName) != null
                || ExpressionValidator.isCreatorSystemField(variableName)))
        {

            if (appSymbolTable != null && documentURI != null
                    && !ExpressionValidator.isCreatorSystemField(variableName)) {
                appSymbolTable.recordFieldReference(documentURI, formSymbol.getLinkName(), variableName);
            }

            if (ExpressionValidator.isCreatorSystemField(variableName))
            {
                return ExpressionValidator.getSystemFieldDataType(variableName);
            }
            FieldSymbol fieldSym = lookupField(formSymbol, variableName);
            if (fieldSym != null)
            {
                return ExpressionValidator.getFormFieldDataType(fieldSym);
            }
            return DataType.OBJECT;
        }

        if (lookupForm(appSymbolTable, variableName) != null) {
            return DataType.OBJECT;
        }

		int startLine = ctx.getStart().getLine()-1;
		int startIndex = ctx.getStart().getCharPositionInLine();
		int endIndex = startIndex + variableName.length();
		Position startPosition = new Position(startLine,startIndex);
		Position endPosition = new Position(startLine,endIndex);

        String message;
        if (formSymbol != null)
        {
            message = "Field '" + variableName + "' does not exist in this form";
        }
        else
        {
            message = "Variable '" + variableName + "' not defined";
        }

		Diagnostic diagnostic = new Diagnostic(new Range(startPosition,endPosition), message);
		diagnostic.setSeverity(DiagnosticSeverity.Error);
		diagnostic.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
		addDiagnostic(diagnostic);
		return DataType.OBJECT;
	}
	@Override
	public DataType visitCollectionExpression(CollectionExpressionContext ctx) {

		if (workflowType == WorkflowType.FORMULA)
		{
			ExpressionValidator.emitFormulaRestrictionDiagnostic(ctx,
					"Collection expressions are not supported in formula field expressions",
					this);
		}
		return DataType.COLLECTION;
	}
	@Override
	public DataType visitParameter(ParameterContext ctx) {

		DataType datatype;
		int constantType = ctx.parameterDatatype().getStart().getType();
		switch(constantType)
		{
		case DelugeV1Parser.COLLECTION_DATATYPE:
			datatype=DataType.COLLECTION;
			break;
		case DelugeV1Parser.MAP_DATATYPE:
			datatype=DataType.MAP;
			break;
		case DelugeV1Parser.LIST_DATATYPE:
			datatype=DataType.LIST;
			break;
		case DelugeV1Parser.INT_DATATYPE:
			datatype=DataType.NUMBER;
			break;
		case DelugeV1Parser.FLOAT_DATATYPE:
			datatype=DataType.DECIMAL;
			break;
		case DelugeV1Parser.STRING_DATATYPE:
			datatype=DataType.STRING;
			break;
		case DelugeV1Parser.BOOLEAN_DATATYPE:
			datatype=DataType.BOOLEAN;
			break;
		case DelugeV1Parser.DATE_DATATYPE:
			datatype=DataType.DATE;
			break;
		case DelugeV1Parser.DATETIME_DATATYPE:
			datatype=DataType.TIMESTAMP;
			break;
        case DelugeV1Parser.IDENTIFIER:
            datatype=DataType.NVIEW;
            break;
		default:
			datatype=DataType.OBJECT;
			break;
		}

		IdentifierContext identifier = ctx.identifier();
		String variableName = identifier.getText();

		int startLine = identifier.getStart().getLine()-1;
		int startIndex = identifier.getStart().getCharPositionInLine();
		int endIndex = startIndex + variableName.length();
		Position startPosition = new Position(startLine,startIndex);
		Position endPosition = new Position(startLine,endIndex);

		FormSymbol paramFormSymbol = null;
		if (datatype == DataType.NVIEW) {
			String formName = ctx.parameterDatatype().getStart().getText();
			paramFormSymbol = lookupForm(appSymbolTable, formName);
			if (paramFormSymbol == null) {
				int typeStartLine  = ctx.parameterDatatype().getStart().getLine() - 1;
				int typeStartIndex = ctx.parameterDatatype().getStart().getCharPositionInLine();
				int typeEndIndex   = typeStartIndex + formName.length();
				Diagnostic diagnostic = new Diagnostic(
						new Range(new Position(typeStartLine, typeStartIndex),
								new Position(typeStartLine, typeEndIndex)),
						"Form '" + formName + "' does not exist in this application");
				diagnostic.setSeverity(DiagnosticSeverity.Error);
				diagnostic.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
				addDiagnostic(diagnostic);
			}
		}

        DeclaredVariable paramVariable = declaredVariables.computeIfAbsent(variableName,
				k ->new DeclaredVariable(new Range(startPosition,endPosition), datatype));
        functionParameters.putIfAbsent(variableName, new DeclaredVariable(new Range(startPosition,endPosition), datatype));
		if (paramFormSymbol != null) {
			paramVariable.setFetchedFormSymbol(paramFormSymbol);
			DeclaredVariable fnParam = functionParameters.get(variableName);
			if (fnParam != null) {
				fnParam.setFetchedFormSymbol(paramFormSymbol);
			}
		}
		return datatype;
	}

    @Override
	public DataType visitStatementBlock(StatementBlockContext ctx) {
		int startLine = ctx.getStart().getLine()-1;
		int startIndex = ctx.getStart().getCharPositionInLine();
		int endLine = ctx.getStop().getLine()-1;
		int endIndex = ctx.getStop().getCharPositionInLine();
		Position startPosition = new Position(startLine,startIndex);
		Position endPosition = new Position(endLine,endIndex);
		scopeRange = new Range(startPosition,endPosition);
		DataType datatype =  this.visitChildren(ctx);
		scopeRange =null;
		return datatype;
	}

	@Override
	public DataType visitForEachStatement(ForEachStatementContext ctx) {
		IdentifierContext variableContext = ctx.identifier();
		String variableName = variableContext.getText();

		int startLine = variableContext.getStart().getLine()-1;
		int startIndex = variableContext.getStart().getCharPositionInLine();
		int endIndex = startIndex + variableName.length();
		Position startPosition = new Position(startLine,startIndex);
		Position endPosition = new Position(startLine,endIndex);

		StatementBlockContext statementBlock = ctx.statementBlock();
		int startStatementBlockLine = statementBlock.getStart().getLine()-1;
		int startStatementBlockIndex = statementBlock.getStart().getCharPositionInLine();
		int endStatementBlockLine = statementBlock.getStop().getLine()-1;
		int endStatementBlockIndex = statementBlock.getStop().getCharPositionInLine();
		Position startStatementBlockPosition = new Position(startStatementBlockLine,startStatementBlockIndex);
		Position endStatementBlockPosition = new Position(endStatementBlockLine,endStatementBlockIndex);

		if(!declaredVariables.containsKey(variableName))
		{

			if ("input".equalsIgnoreCase(variableName) || "this".equalsIgnoreCase(variableName)
					|| "old".equalsIgnoreCase(variableName)
					|| ("row".equalsIgnoreCase(variableName) && workflowType != null && workflowType.isSubFormAction()))
			{
				Diagnostic d = new Diagnostic(
						new Range(startPosition, endPosition),
						"'" + variableName + "' is a reserved variable and cannot be used as a loop variable");
				d.setSeverity(DiagnosticSeverity.Error);
				d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
				addDiagnostic(d);
			}
			else
			{
				FormSymbol iterableForm = resolveIterableFormSymbol(ctx.expression());
				DataType loopVarType = (iterableForm != null) ? DataType.NVIEW : DataType.OBJECT;
				DeclaredVariable variable = new DeclaredVariable(new Range(startPosition, endPosition), loopVarType);
				variable.setScopeRange(new Range(startStatementBlockPosition, endStatementBlockPosition));
				if (iterableForm != null)
				{
					variable.setFetchedFormSymbol(iterableForm);
				}
				else
				{
					variable.setUntypedLoopElement(true);
				}
				variable.setLookupElement(ExpressionValidator.isLookupIdArgument(ctx.expression(), this));
				declaredVariables.put(variableName, variable);
			}
		}

		if (ctx.expression() != null)
		{

			if (ctx.expression().getStart().getType() == DelugeV1Parser.DOUBLE_QOUTE_CONSTANT)
			{
				org.antlr.v4.runtime.Token exprStart = ctx.expression().getStart();
				org.antlr.v4.runtime.Token exprStop  = ctx.expression().getStop();
				int iterStartLine = exprStart.getLine() - 1;
				int iterStartCol  = exprStart.getCharPositionInLine();
				int iterEndLine   = exprStop != null ? exprStop.getLine() - 1 : iterStartLine;
				int iterEndCol    = exprStop != null
						? exprStop.getCharPositionInLine() + exprStop.getText().length()
						: iterStartCol + exprStart.getText().length();
				Diagnostic d = new Diagnostic(
						new Range(new Position(iterStartLine, iterStartCol), new Position(iterEndLine, iterEndCol)),
						"A string value cannot be used in a 'for each' loop.");
				d.setSeverity(DiagnosticSeverity.Error);
				d.setCode(DiagnosticsCodeRegistry.UNSUPPORTED_SYNTAX.code());
				addDiagnostic(d);
			}
			else
			{
				validateIterableCallChain(ctx.expression());
				String bareFormName = resolveBareFormName(ctx.expression());
				if (bareFormName != null)
				{
					if (appSymbolTable != null && documentURI != null)
					{
						appSymbolTable.recordFormReference(documentURI, bareFormName);
					}
				}
				else
				{
					validateIterableType(ctx, visitExpression(ctx.expression()));
				}
			}
		}

		boolean previousLooping = isLooping;
		isLooping = true;
		visitStatementBlock(statementBlock);
		isLooping = previousLooping;
		return DataType.NULL;
	}

	private void validateIterableCallChain(ExpressionContext expr)
	{
		int calls = 0;
		ExpressionContext e = expr;
		ExpressionContext firstCall = null;
		while (e != null)
		{
			if (e.DOT_SYMBOL() != null && e.functionCall() != null && e.expression().size() == 1)
			{
				calls++;
				e = e.expression(0);
				if (firstCall == null && (e.functionCall() != null || (e.callOrAccess() != null
						&& (e.callOrAccess().functionCall() != null || e.callOrAccess().nfsFunctionCall() != null))))
				{
					firstCall = e;
				}
			}
			else
			{
				if (e.callOrAccess() != null
						&& (e.callOrAccess().functionCall() != null || e.callOrAccess().nfsFunctionCall() != null))
				{
					calls++;
				}
				break;
			}
		}
		if (calls < 2)
		{
			return;
		}
		org.antlr.v4.runtime.Token start = expr.getStart();
		org.antlr.v4.runtime.Token stop = expr.getStop() != null ? expr.getStop() : start;
		String inner = firstCall != null ? firstCall.getText() : expr.getText();
		Diagnostic d = new Diagnostic(
				new Range(new Position(start.getLine() - 1, start.getCharPositionInLine()),
						new Position(stop.getLine() - 1, stop.getCharPositionInLine() + stop.getText().length())),
				"Chained function calls are not allowed in a 'for each' expression: assign '" + inner
						+ "' to a variable on a separate line and iterate over that variable");
		d.setSeverity(DiagnosticSeverity.Error);
		d.setCode(DiagnosticsCodeRegistry.FOR_EACH_CHAINED_CALL.code());
		addDiagnostic(d);
	}

	private void validateIterableType(ForEachStatementContext ctx, DataType iterType)
	{
		boolean scalar = iterType == DataType.NUMBER || iterType == DataType.DECIMAL
				|| iterType == DataType.BOOLEAN || iterType == DataType.TIMESTAMP
				|| iterType == DataType.DATE || iterType == DataType.STRING;
		if (!scalar)
		{
			return;
		}
		ExpressionContext expr = ctx.expression();
		boolean reference = expr.callOrAccess() != null && expr.callOrAccess().myFetchEndless() != null
				&& expr.getChildCount() == 1;
		if (ctx.INDEX() == null && !reference)
		{
			return;
		}
		org.antlr.v4.runtime.Token start = expr.getStart();
		org.antlr.v4.runtime.Token stop = expr.getStop() != null ? expr.getStop() : start;
		Diagnostic d = new Diagnostic(
				new Range(new Position(start.getLine() - 1, start.getCharPositionInLine()),
						new Position(stop.getLine() - 1, stop.getCharPositionInLine() + stop.getText().length())),
				"Only List Expressions are allowed to iterate, but " + expr.getText()
						+ " is of type " + iterType.name().toLowerCase(java.util.Locale.ROOT));
		d.setSeverity(DiagnosticSeverity.Error);
		d.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
		addDiagnostic(d);
	}

	private FormSymbol resolveIterableFormSymbol(ExpressionContext expr)
	{
		if (expr == null)
		{
			return null;
		}
		FormSymbol fromFetch = ExpressionValidator.resolveFetchedFormFromExpression(expr, this);
		if (fromFetch != null)
		{
			return fromFetch;
		}

		MyFetchEndlessContext mfe = expr.callOrAccess() != null ? expr.callOrAccess().myFetchEndless() : null;
		if (mfe != null)
		{
			if (mfe.identifier() != null && mfe.memberIdentifier().isEmpty())
			{
				String name = mfe.identifier().getText();
				DeclaredVariable var = declaredVariables.get(name);
				if (var != null)
				{
					return var.getFetchedFormSymbol();
				}

				if (formSymbol != null)
				{
					FieldSymbol fieldSym = lookupField(formSymbol, name);
					if (fieldSym != null && fieldSym.isSubFormField())
					{
						return ExpressionValidator.resolveSubFormSymbol(fieldSym, appSymbolTable);
					}
				}

				if (appSymbolTable != null)
				{
					return lookupForm(appSymbolTable, name);
				}
			}
		}

		MyFetchEndlessContext fieldRef = expr.callOrAccess() != null ? expr.callOrAccess().myFetchEndless() : null;
		if (fieldRef != null && fieldRef.identifier() != null && fieldRef.memberIdentifier().size() == 1
				&& appSymbolTable != null)
		{
			String base = fieldRef.identifier().getText();
			FormSymbol baseForm;
			if ("input".equalsIgnoreCase(base))
			{
				baseForm = getWorkflowFormSymbol();
			}
			else
			{
				DeclaredVariable var = declaredVariables.get(base);
				baseForm = var != null ? var.getFetchedFormSymbol() : null;
			}
			FieldSymbol field = baseForm != null ? baseForm.getField(fieldRef.memberIdentifier(0).getText()) : null;
			if (field != null && field.isLookup())
			{
				return appSymbolTable.getForm(field.getLookupFormName());
			}
		}
		return null;
	}

	private String resolveBareFormName(ExpressionContext expr)
	{
		if (expr == null || expr.callOrAccess() == null)
		{
			return null;
		}
		MyFetchEndlessContext mfe = expr.callOrAccess().myFetchEndless();
		if (mfe == null || mfe.identifier() == null || !mfe.memberIdentifier().isEmpty())
		{
			return null;
		}
		String name = mfe.identifier().getText();
		if (appSymbolTable != null && appSymbolTable.getForm(name) != null)
		{
			return name;
		}
		return null;
	}

	@Override
	public DataType visitIfStatement(IfStatementContext ctx) {
		return IFStatementValidator.validate(ctx, this);
	}

	@Override
	public DataType visitFunctionReturnDatatype(FunctionReturnDatatypeContext ctx) {
		return DataType.NULL;
	}

	@Override
	public DataType visitSendmailStatement(SendmailStatementContext ctx) {
		return SendmailStatementValidator.validate(ctx, this);
	}

	@Override
	public DataType visitDelugefunction(DelugefunctionContext ctx)
	{
		visitFunctionReturnDatatype(ctx.functionReturnDatatype());
		validateFunctionSignature(ctx);

		DataType previousReturnType = currentFunctionReturnType;
		boolean previousHasReturn = currentFunctionHasReturn;
		currentFunctionReturnType = resolveFunctionReturnType(ctx.functionReturnDatatype());
		currentFunctionHasReturn = false;

		if(ctx.parameters()!=null)
		{
			visitParameters(ctx.parameters());
		}
		if(ctx.statementBlock()!=null)
		{
			visitStatementBlock(ctx.statementBlock());
		}

		if (currentFunctionReturnType != null && currentFunctionReturnType != DataType.OBJECT
				&& currentFunctionReturnType != DataType.NULL
				&& !currentFunctionHasReturn)
		{

			org.antlr.v4.runtime.ParserRuleContext anchor =
					ctx.functionName() != null ? ctx.functionName() : ctx;
			addDiagnostics(anchor, "Missing return statement: Provide "
					+ displayName(currentFunctionReturnType) + " expression to return");
		}

		currentFunctionReturnType = previousReturnType;
		currentFunctionHasReturn = previousHasReturn;
		return DataType.NULL;

	}

	private static final java.util.Set<String> EXTRA_RETURN_TYPES = java.util.Set.of(
			"object", "file", "number", "text", "timestamp", "time", "keyvalue", "stream", "boolean");

	private void validateFunctionSignature(DelugefunctionContext ctx)
	{
		if (ctx.functionName() != null && appSymbolTable != null && documentURI != null)
		{
			String linkName = ctx.functionName().getText();
			if (ctx.functionNamespace() != null && ctx.functionNamespace().fetchEndless() != null)
			{
				linkName = ctx.functionNamespace().fetchEndless().getText() + "." + linkName;
			}

			appSymbolTable.recordFunctionReference(documentURI, linkName);
			com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol registered =
					appSymbolTable.getUserFunction(linkName);
			if (registered != null && registered.getDuplicateOf() != null
					&& sameFile(registered.getSourceUri(), documentURI))
			{
				addDiagnostics(ctx.functionName(), "UserDefined function with same name already exist");
			}
		}
		FunctionReturnDatatypeContext rt = ctx.functionReturnDatatype();
		if (rt != null && rt.identifier() != null
				&& resolveFunctionReturnType(rt) == DataType.OBJECT)
		{
			String name = rt.identifier().getText();
			boolean known = EXTRA_RETURN_TYPES.contains(name.toLowerCase(java.util.Locale.ROOT))
					|| rt.identifier().getStart().getType() == DelugeV1Parser.STREAM_DATATYPE
					|| (appSymbolTable != null && lookupForm(appSymbolTable, name) != null);
			if (!known)
			{
				addDiagnostics(rt, "Invalid return type '" + name + "'");
			}
		}
	}

	private static boolean sameFile(java.net.URI a, java.net.URI b)
	{
		try
		{
			return java.nio.file.Paths.get(a).equals(java.nio.file.Paths.get(b));
		}
		catch (Exception e)
		{
			return a.equals(b);
		}
	}

	private static DataType resolveFunctionReturnType(FunctionReturnDatatypeContext ctx)
	{
		if (ctx == null || ctx.identifier() == null)
		{
			return DataType.OBJECT;
		}
		int tokenType = ctx.identifier().getStart().getType();
		if (tokenType == DelugeV1Parser.VOID_DATATYPE)
		{
			return DataType.NULL;
		}
		switch (tokenType)
		{
			case DelugeV1Parser.INT_DATATYPE:
			case DelugeV1Parser.FLOAT_DATATYPE:    return DataType.NUMBER;
			case DelugeV1Parser.STRING_DATATYPE:   return DataType.STRING;
			case DelugeV1Parser.BOOLEAN_DATATYPE:  return DataType.BOOLEAN;
			case DelugeV1Parser.MAP_DATATYPE:      return DataType.MAP;
			case DelugeV1Parser.LIST_DATATYPE:     return DataType.LIST;
			case DelugeV1Parser.DATE_DATATYPE:
			case DelugeV1Parser.DATETIME_DATATYPE: return DataType.TIMESTAMP;
			case DelugeV1Parser.COLLECTION_DATATYPE: return DataType.COLLECTION;
			default:                                return DataType.OBJECT;
		}
	}

	@Override
	public DataType visitFetchStatement(FetchStatementContext ctx) {
		return ExpressionValidator.validateFetchStatement(ctx, this);
	}

	@Override
	public DataType visitBreakStatement(BreakStatementContext ctx)
	{
		if(Boolean.FALSE.equals(isLooping))
		{
			addDiagnostics(ctx,"break statement cannot be used without loop");
		}
		return DataType.NULL;
	}

	@Override
	public DataType visitContinueStatement(ContinueStatementContext ctx)
	{

		if (!isLooping)
		{
			addDiagnostics(ctx, "continue statement cannot be used without loop");
		}
		return DataType.NULL;
	}

	@Override
	public DataType visitCancelSubmitStatement(CancelSubmitStatementContext ctx)
	{
		if (ctx.SUBMIT() != null && !workflowType.isSubmitWorkflow())
		{
			addDiagnostics(ctx, "'cancel submit' can only be used in on-submit workflows");
		}
		else if (ctx.DELETE() != null && !workflowType.isDeleteWorkflow())
		{
			addDiagnostics(ctx, "'cancel delete' can only be used in on-delete workflows");
		}
		return DataType.NULL;
	}

	@Override
	public DataType visitThrowsStatement(ThrowsStatementContext ctx)
	{
		if (ctx.expression() != null)
		{
			visitExpression(ctx.expression());
		}
		return DataType.NULL;
	}

	@Override
	public DataType visitReturnStatement(ReturnStatementContext ctx)
	{
		currentFunctionHasReturn = true;
		if (ctx.expression() != null)
		{
			visitExpression(ctx.expression());
		}
		if (currentFunctionReturnType == DataType.NULL)
		{
			if (ctx.expression() != null)
			{
				addDiagnostics(ctx, "VOID function can not return any value");
			}
		}
		else if (currentFunctionReturnType != null && currentFunctionReturnType != DataType.OBJECT)
		{

			if (ctx.expression() == null)
			{
				addDiagnostics(ctx, "Return statement must be "
						+ displayName(currentFunctionReturnType) + " expression");
			}
		}
		return DataType.NULL;
	}

	private static String displayName(DataType type)
	{
		switch (type)
		{
			case STRING:    return "TEXT";
			case TIMESTAMP:
			case DATE:      return "DATE";
			case NVIEW:     return "form";
			default:        return type.name();
		}
	}

	@Override
	public DataType visitTryCatchStatement(TryCatchStatementContext ctx)
	{
		List<StatementBlockContext> blocks = ctx.statementBlock();

		if (!blocks.isEmpty())
		{
			visitStatementBlock(blocks.get(0));
		}

		IdentifierContext catchVar = ctx.identifier();
		if (catchVar != null)
		{
			String varName    = catchVar.getText();
			int    startLine  = catchVar.getStart().getLine() - 1;
			int    startIndex = catchVar.getStart().getCharPositionInLine();
			int    endIndex   = startIndex + varName.length();
			declaredVariables.computeIfAbsent(varName, k -> {
				DeclaredVariable exceptionVar = new DeclaredVariable(new Range(new Position(startLine, startIndex),
						new Position(startLine, endIndex)), DataType.OBJECT);

				exceptionVar.setExceptionVariable(true);
				return exceptionVar;
			});

			if (blocks.size() > 1)
			{
				visitStatementBlock(blocks.get(1));
			}
		}
		return DataType.NULL;
	}

	@Override
	public DataType visitFunctionCallStatement(FunctionCallStatementContext ctx)
	{
		return ExpressionValidator.validateFunctionCallStatement(ctx, this);
	}

	@Override
	public DataType visitDeleteStatement(DeleteStatementContext ctx)
	{
		ExpressionValidator.validateDeleteStatement(ctx, this);
		return DataType.NULL;
	}

	@Override
	public DataType visitInvokeurlStatement(InvokeurlStatementContext ctx)
	{
		ExpressionValidator.validateInvokeUrlTask(ctx, this);
		return DataType.NULL;
	}

	@Override
	public DataType visitInsertTaskStatement(InsertTaskStatementContext ctx)
	{
		ExpressionValidator.validateInsertTaskStatement(ctx, this);
		return DataType.NULL;
	}

	@Override
	public DataType visitUpdateMultiColumnStatement(UpdateMultiColumnStatementContext ctx)
	{
		ExpressionValidator.validateUpdateMultiColumnStatement(ctx, this);
		return DataType.NULL;
	}

	@Override
	public DataType visitDebuggerStatement(DebuggerStatementContext ctx)
	{
		if (workflowType != null && ctx.ALERT() != null && !workflowType.isAlertWorkflow())
		{
			addDiagnostics(ctx, alertNotAllowedMessage());
		}
		return visitChildren(ctx);
	}

	@Override
	public DataType visitClientTasks(ClientTasksContext ctx)
	{

		if (ctx.jsArgTask() != null || ctx.addPickListItem() != null)
		{
			if (workflowType != null && !workflowType.isClientActionWorkflow() && pageElements ==null)
			{
				JsArgTaskContext jtCtx = ctx.jsArgTask();
				if (jtCtx != null && jtCtx.FOCUS() != null)
				{
					addDiagnostics(ctx, "'focus' is only valid in on-load, on-change (on-user-input), or subform row actions");
				}
				else
				{
					String task = ctx.jsArgTask() != null ? ctx.jsArgTask().getText() : "picklist.add";

					if (jtCtx != null)
					{
						task = jtCtx.SHOW() != null ? "show"
								: jtCtx.HIDE() != null ? "hide"
								: jtCtx.CLEAR() != null ? "clear"
								: jtCtx.ENABLE() != null ? "enable"
								: "disable";
					}
					addDiagnostics(ctx, "'" + task + "' is only valid inside on-load form workflows");
				}
			}
		}

		ReloadTaskContext reloadCtx = ctx.reloadTask();
		if (reloadCtx != null && workflowType != null && !workflowType.isReloadWorkflow() && pageElements==null)
		{
			addDiagnostics(reloadCtx, "'reload' is only valid in on-load, on-commit, on-submit, on-click, or on-update workflows");
		}

		MessageTaskContext messageCtx = ctx.messageTask();
		if (messageCtx != null && workflowType != null && !workflowType.isSuccessMessageWorkflow())
		{
			addDiagnostics(messageCtx, "'success message' is only valid in on-commit, on-success, or on-click workflows");
		}

		return visitChildren(ctx);
	}

	@Override
	public DataType visitJsArgTask(JsArgTaskContext ctx)
	{
		String task = ctx.SHOW() != null ? "show"
				: ctx.HIDE() != null ? "hide"
				: ctx.CLEAR() != null ? "clear"
				: ctx.ENABLE() != null ? "enable"
				: ctx.FOCUS() != null ? "focus"
				: "disable";

		if (ctx.FOCUS() != null && ctx.myFetchEndless().size() > 1)
		{
			addDiagnostics(ctx, "'focus' can only target a single field");
		}

		for (MyFetchEndlessContext fieldCtx : ctx.myFetchEndless())
		{
			if (fieldCtx.identifier() == null)
			{
				visit(fieldCtx);
				continue;
			}
			String fieldName = fieldCtx.identifier().getText();

			if (pageElements != null)
			{
				com.zoho.deluge.langserver.dscript.model.PageComponentBean bean = pageElements.get(fieldName);
				if (bean == null)
				{
					addDiagnostics(fieldCtx, "\"" + fieldName + "\" is not a named element in this page");
				}
				continue;
			}

			boolean isDotNotation = !fieldCtx.memberIdentifier().isEmpty();
			if (isDotNotation)
			{

				boolean isRowTarget = "row".equalsIgnoreCase(fieldName)
						&& workflowType != null && workflowType.isSubFormAction()
						&& !declaredVariables.containsKey(fieldName);
				if (!isRowTarget)
				{

					visit(fieldCtx.identifier());
				}
				FieldSymbol baseFieldSym = !isRowTarget ? lookupField(formSymbol, fieldName) : null;
				if (isRowTarget || (baseFieldSym != null && baseFieldSym.isSubFormField()))
				{
					{

						com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol subFormSym = isRowTarget
								? getRowFormSymbol()
								: ExpressionValidator.resolveSubFormSymbol(baseFieldSym, appSymbolTable);
						String terminalFieldName = fieldCtx.memberIdentifier(
								fieldCtx.memberIdentifier().size() - 1).getText();
						if (subFormSym != null)
						{
							FieldSymbol terminalSym = lookupField(subFormSym, terminalFieldName);
							if (terminalSym == null)
							{
								addDiagnostics(fieldCtx, "Field '" + terminalFieldName
										+ "' does not exist in form '" + subFormSym.getLinkName() + "'");
							}
							else if (terminalSym.isClientActionRestricted())
							{
								addDiagnostics(fieldCtx, "'" + task + "' is not applicable to field '" + terminalFieldName + "'");
							}
							else if ((ctx.DISABLE() != null || ctx.ENABLE() != null)
									&& (terminalSym.isSubFormField() || terminalSym.isNotesField() || terminalSym.isZiaField()))
							{
								addDiagnostics(fieldCtx, "'" + task + "' is not applicable to field '" + terminalFieldName + "'");
							}
							else if (ctx.CLEAR() != null && !terminalSym.isDropDownField())
							{
								addDiagnostics(fieldCtx, "'clear' can only be used on dropdown or picklist fields; '" + terminalFieldName + "' is not a dropdown field");
							}
						}
					}
				}
				continue;
			}

			visit(fieldCtx);

			if (ExpressionValidator.isCreatorSystemField(fieldName))
			{
				addDiagnostics(fieldCtx, "'" + task + "' is not applicable to system field '" + fieldName + "'");
				continue;
			}

			if (formSymbol != null)
			{
				FieldSymbol fieldSym = lookupField(formSymbol, fieldName);
				if (fieldSym != null)
				{

					if (fieldSym.isClientActionRestricted())
					{
						addDiagnostics(fieldCtx, "'" + task + "' is not applicable to field '" + fieldName + "'");
						continue;
					}

					if (ctx.FOCUS() != null && (fieldSym.isNotesField() || fieldSym.isZiaField()
							|| "section".equalsIgnoreCase(fieldSym.getFieldType())))
					{
						addDiagnostics(fieldCtx, "focus task cannot be applied to '" + fieldName
								+ "' as it is an unsupported field type");
						continue;
					}

					if (ctx.DISABLE() != null || ctx.ENABLE() != null)
					{
						if (fieldSym.isSubFormField() || fieldSym.isNotesField() || fieldSym.isZiaField())
						{
							addDiagnostics(fieldCtx, "'" + task + "' is not applicable to field '" + fieldName + "'");
							continue;
						}
					}

					if (ctx.CLEAR() != null && !fieldSym.isDropDownField())
					{
						addDiagnostics(fieldCtx, "'clear' can only be used on dropdown or picklist fields; '" + fieldName + "' is not a dropdown field");
					}
				}
			}
		}
		return DataType.NULL;
	}

	@Override
	public DataType visitAddPickListItem(AddPickListItemContext ctx)
	{

		MyFetchEndlessContext fieldCtx = ctx.myFetchEndless();
		if (fieldCtx != null)
		{
			String fieldName = fieldCtx.identifier() != null ? fieldCtx.identifier().getText() : null;

			if (pageElements != null)
			{
				if (fieldName != null && pageElements.get(fieldName) == null)
				{
					addDiagnostics(fieldCtx, "\"" + fieldName + "\" is not a named element in this page");
				}
			}
			else if (fieldName != null && !fieldCtx.memberIdentifier().isEmpty())
			{

				if ("row".equalsIgnoreCase(fieldName)
						&& !declaredVariables.containsKey("row")
						&& workflowType != null && workflowType.isSubFormAction())
				{
					ExpressionValidator.resolveRowFormSymbol(this);
				}

				visit(fieldCtx.identifier());

				String terminalFieldName = fieldCtx.memberIdentifier(
						fieldCtx.memberIdentifier().size() - 1).getText();
				FormSymbol resolvedForm = null;

				DeclaredVariable var = declaredVariables.get(fieldName);
				if (var != null && var.getFetchedFormSymbol() != null)
				{
					resolvedForm = var.getFetchedFormSymbol();
				}
				else if (formSymbol != null)
				{
					FieldSymbol baseFieldSym = lookupField(formSymbol, fieldName);
					if (baseFieldSym != null && baseFieldSym.isSubFormField())
					{
						resolvedForm = ExpressionValidator.resolveSubFormSymbol(baseFieldSym, appSymbolTable);
					}
				}

				if (resolvedForm != null)
				{
					FieldSymbol terminalSym = lookupField(resolvedForm, terminalFieldName);
					if (terminalSym == null)
					{
						addDiagnostics(fieldCtx, "Field '" + terminalFieldName
								+ "' does not exist in form '" + resolvedForm.getLinkName() + "'");
					}
					else if (!terminalSym.isDropDownField())
					{

						addDiagnostics(fieldCtx, "'picklist.add' / 'picklist.append' can only be used on dropdown or picklist fields; '" + terminalFieldName + "' is not a dropdown field");
					}
				}
			}
			else
			{
				visit(fieldCtx);

				if (formSymbol != null && fieldName != null)
				{
					FieldSymbol fieldSym = lookupField(formSymbol, fieldName);
					if (fieldSym != null && !fieldSym.isDropDownField())
					{

						addDiagnostics(fieldCtx, "'picklist.add' / 'picklist.append' can only be used on dropdown or picklist fields; '" + fieldName + "' is not a dropdown field");
					}
				}
			}
		}
		if (ctx.expression() != null)
		{
			DataType itemType = visitExpression(ctx.expression());

			if (pageElements == null)
			{
				if (itemType == DataType.NVIEW)
				{
					addDiagnostics(ctx.expression(), "Argument Mismatch Error");
				}
				else if (itemType == DataType.MAP)
				{
					addDiagnostics(ctx.expression(),
							"'" + (ctx.ADD_TEXT() != null ? "add" : "append")
									+ "' items task is applicable for DropDown/MultiSelect/Radio/Checkbox");
				}
			}
		}
		return DataType.NULL;
	}

	@Override
	public DataType visitSetValueItem(DelugeV1Parser.SetValueItemContext ctx)
	{
		if (ctx.myFetchEndless() != null && pageElements != null)
		{
			String elemName = ctx.myFetchEndless().identifier() != null
					? ctx.myFetchEndless().identifier().getText() : null;
			if (elemName != null && pageElements.get(elemName) == null)
			{
				addDiagnostics(ctx.myFetchEndless(), "\"" + elemName + "\" is not a named element in this page");
			}
		}
		if (ctx.expression() != null) { visitExpression(ctx.expression()); }
		return DataType.NULL;
	}

	@Override
	public DataType visitApplyStyleItem(DelugeV1Parser.ApplyStyleItemContext ctx)
	{
		if (ctx.myFetchEndless() != null && pageElements != null)
		{
			String elemName = ctx.myFetchEndless().identifier() != null
					? ctx.myFetchEndless().identifier().getText() : null;
			if (elemName != null && pageElements.get(elemName) == null)
			{
				addDiagnostics(ctx.myFetchEndless(), "\"" + elemName + "\" is not a named element in this page");
			}
		}
		if (ctx.expression() != null) { visitExpression(ctx.expression()); }
		return DataType.NULL;
	}

	@Override
	public DataType visitOpenUrlTask(DelugeV1Parser.OpenUrlTaskContext ctx)
	{
		if (ctx.expression() != null)
		{
			for (DelugeV1Parser.ExpressionContext expr : ctx.expression())
			{
				visitExpression(expr);
			}
		}
		return DataType.NULL;
	}

	@Override
	public DataType visitReloadTask(DelugeV1Parser.ReloadTaskContext ctx)
	{
		if (ctx.myFetchEndless() != null && pageElements != null)
		{
			String elemName = ctx.myFetchEndless().identifier() != null
					? ctx.myFetchEndless().identifier().getText() : null;
			if (elemName != null && pageElements.get(elemName) == null)
			{
				addDiagnostics(ctx.myFetchEndless(), "\"" + elemName + "\" is not a named element in this page");
			}
		}
		return DataType.NULL;
	}

	@Override
	public DataType visitThrowStatement(com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ThrowStatementContext ctx)
	{
		DataType thrown = visitExpression(ctx.expression());
		if (thrown == DataType.NUMBER || thrown == DataType.DECIMAL || thrown == DataType.BOOLEAN
				|| thrown == DataType.TIMESTAMP || thrown == DataType.DATE || thrown == DataType.LIST)
		{
			addDiagnostics(ctx.expression(), "Throw statement can only accept text or key value datatypes.");
		}
		return DataType.NULL;
	}

	@Override
	public DataType visitSendsmsStatement(SendsmsStatementContext ctx)
	{

		boolean hasTo = false;
		boolean hasMessage = false;
		for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendsmsAssignmentContext a : ctx.sendsmsAssignment()) {
			hasTo |= a.sendsmsToAssignment() != null;
			hasMessage |= a.sendsmsMessageAssignment() != null;
		}
		if (!hasTo) {
			addDiagnostics(ctx, "'TO' message is missing for sendsms task");
		}
		if (!hasMessage) {
			addDiagnostics(ctx, "'MESSAGE' is missing for sendsms task");
		}
		return visitChildren(ctx);
	}

	@Override
	public DataType visitPushnotificationStatement(PushnotificationStatementContext ctx)
	{

		boolean hasTo = false;
		boolean hasTitle = false;
		boolean hasMessage = false;
		for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.PushnotificationAssignmentContext a : ctx.pushnotificationAssignment()) {
			hasTo |= a.pushnotificationToAssignment() != null;
			hasTitle |= a.pushnotificationTitleAssingment() != null;
			hasMessage |= a.pushnotificationMessageAssignment() != null;
		}
		if (!hasTo) {
			addDiagnostics(ctx, "'TO' message is missing for pushnotification task");
		}
		if (!hasTitle) {
			addDiagnostics(ctx, "'TITLE' is missing for pushnotification task");
		}
		if (!hasMessage) {
			addDiagnostics(ctx, "'MESSAGE' is missing for pushnotification task");
		}
		return visitChildren(ctx);
	}

	@Override
	public DataType visitInvokeIntegrationStatement(InvokeIntegrationStatementContext ctx)
	{

		com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InvokeIntegrationTaskContext task =
				ctx.invokeIntegrationTask();
		if (task != null) {
			boolean hasUrl = false, hasServiceOrPath = false, hasType = false, hasBody = false, hasBodyType = false;
			for (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.InvokeIntegrationAssignmentContext a
					: task.invokeIntegrationAssignment()) {
				if (a.urlContent() != null) {
					hasUrl |= a.urlContent().invokeurlUrlAssignment() != null;
					hasServiceOrPath |= a.urlContent().serviceAndPathAssignment() != null;
				}
				hasType |= a.invokeurlTypeAssignment() != null;
				if (a.invokeIntegrationBodyDetails() != null) {
					hasBody |= a.invokeIntegrationBodyDetails().invokeIntegrationBodyAssignment() != null;
					hasBodyType |= a.invokeIntegrationBodyDetails().invokeIntegrationBodyTypeAssignment() != null;
				}
			}
			if (hasUrl && hasServiceOrPath) {
				addDiagnostics(task, "url can not be used along with service and path.");
			}
			if (!hasType) {
				addDiagnostics(task, "Request type is mandatory for invokeIntegration task.");
			}
			if (hasBody != hasBodyType) {
				addDiagnostics(task, "body and body-type should coexist in invokeintegration statement.");
			}
		}
		return visitChildren(ctx);
	}

	@Override
	public DataType visitExecuteshellscriptStatement(ExecuteshellscriptStatementContext ctx)
	{
		return visitChildren(ctx);
	}

	@Override
	public DataType visitInvokeapiStatement(InvokeapiStatementContext ctx)
	{
		ExpressionValidator.validateInvokeApiTask(ctx, this);
		return DataType.NULL;
	}

	@Override
	public DataType visitZiaTask(ZiaTaskContext ctx)
	{
		ExpressionValidator.validateZiaTask(ctx, this);
		return DataType.NULL;
	}

	@Override
	public DataType visitQueueStatement(QueueStatementContext ctx)
	{

		if (workflowType != null && workflowType.isAsyncRestricted())
		{
			addDiagnostics(ctx, "The async task isn't supported in '" + workflowType.displayName()
					+ "' workflows; it is allowed only in On Success workflows and functions");
		}
		return visitChildren(ctx);
	}

	@Override
	public DataType visitFtpTask(FtpTaskContext ctx)
	{
		ExpressionValidator.validateFtpTask(ctx, this);
		return visitChildren(ctx);
	}

	@Override
	public DataType visitSftpTask(SftpTaskContext ctx)
	{
		ExpressionValidator.validateSftpTask(ctx, this);
		return visitChildren(ctx);
	}

	@Override
	public DataType visitShareUnShareTask(ShareUnShareTaskContext ctx)
	{

		com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ComponentShareContext share = ctx.componentShare();
		if (share != null && share.shareComp() != null && appSymbolTable != null
				&& share.shareComp().constantExpression() != null)
		{
			String kind = share.getStart().getText().toLowerCase(java.util.Locale.ROOT);
			String name = share.shareComp().getText();
			if (name.length() >= 2 && name.startsWith("\"") && name.endsWith("\"")) {
				name = name.substring(1, name.length() - 1);
			}
			if ("form".equals(kind) && !appSymbolTable.hasForm(name)) {
				addDiagnostics(share.shareComp(), "Form '" + name + "' does not exist in this application");
			}
			else if (("view".equals(kind) || "report".equals(kind))
					&& !appSymbolTable.getAllViewNames().isEmpty()
					&& !appSymbolTable.getAllViewNames().contains(name)
					&& !appSymbolTable.getPageNames().contains(name)) {
				addDiagnostics(share.shareComp(), "Report '" + name + "' does not exist in this application");
			}
		}
		return visitChildren(ctx);
	}

	public void addDiagnostics(ParserRuleContext ctx, String message) {
		int startLine = ctx.getStart().getLine() - 1;
		int startIndex = ctx.getStart().getCharPositionInLine();
		int endLine = ctx.getStop().getLine() - 1;
		int endIndex = ctx.getStop().getCharPositionInLine() + ctx.getStop().getText().length();
		Position startPosition = new Position(startLine, startIndex);
		Position endPosition = new Position(endLine, endIndex);
		Diagnostic diagnostic = new Diagnostic(new Range(startPosition, endPosition), message);
		diagnostic.setCode(DiagnosticsCodeRegistry.SEMANTIC_ERROR.code());
		diagnostic.setSeverity(DiagnosticSeverity.Error);
		diagnostics.add(diagnostic);
	}

	public void addDiagnostic(Diagnostic diagnostic) {
		diagnostics.add(diagnostic);
	}

    public void validatePageCriteriaBooleanExpression(BooleanExpressionContext boolExpr) {
      		visit(boolExpr);
    }

}
