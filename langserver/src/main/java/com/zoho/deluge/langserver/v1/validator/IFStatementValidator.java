package com.zoho.deluge.langserver.v1.validator;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser;

import java.util.List;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.IfStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.StatementBlockContext;

public class IFStatementValidator {

    private IFStatementValidator() {
        throw new IllegalStateException("Utility class");
    }

	public static DataType validate(IfStatementContext ctx, DelugeScriptAnalyser scriptAnalyser) {
		return validate(ctx, false, scriptAnalyser);
	}

	private static DataType validate(IfStatementContext ctx, boolean isElseIf, DelugeScriptAnalyser scriptAnalyser) {
		ExpressionContext expressionContext = ctx.expression();

		DataType conditionType = validateCriteria(expressionContext, scriptAnalyser);
		boolean notBoolean = conditionType == DataType.NUMBER || conditionType == DataType.DECIMAL
				|| conditionType == DataType.TIMESTAMP || conditionType == DataType.DATE
				|| conditionType == DataType.MAP || conditionType == DataType.LIST
				|| conditionType == DataType.FILE || (isElseIf && conditionType == DataType.STRING);
		if (notBoolean) {
			Diagnostic d = new Diagnostic(
					new Range(
							new Position(expressionContext.getStart().getLine() - 1,
									expressionContext.getStart().getCharPositionInLine()),
							new Position(
									expressionContext.getStop() != null
											? expressionContext.getStop().getLine() - 1
											: expressionContext.getStart().getLine() - 1,
									expressionContext.getStop() != null
											? expressionContext.getStop().getCharPositionInLine() + expressionContext.getStop().getText().length()
											: expressionContext.getStart().getCharPositionInLine())),
					"If condition must evaluate to a boolean expression");
			d.setSeverity(DiagnosticSeverity.Error);
			d.setCode(DiagnosticsCodeRegistry.IF_CONDITION_NOT_BOOLEAN.code());
			scriptAnalyser.addDiagnostic(d);
		}

		List<StatementBlockContext> statementBlocks = ctx.statementBlock();

		for (StatementBlockContext statementBlockContext : statementBlocks) {
			scriptAnalyser.visitStatementBlock(statementBlockContext);
		}
		IfStatementContext elseifStatementContext = ctx.ifStatement();
		if(elseifStatementContext!=null)
		{
			validate(elseifStatementContext, true, scriptAnalyser);
		}
		return DataType.OBJECT;
	}

	private static DataType validateCriteria(ExpressionContext ctx, DelugeScriptAnalyser scriptAnalyser) {
		int childCount = ctx.getChildCount();
		if (childCount <= 2 && !ctx.expression().isEmpty()) {
			return scriptAnalyser.visit(ctx);
		} else if(ctx.expression().size()>1){
			ExpressionContext lExpression = ctx.expression().get(0);
			ExpressionContext rExpression = ctx.expression().get(1);
			String operator = ctx.getChild(1).getText();

			if (operator.equals("||") || operator.equals("&&")) {
				validateCriteria(lExpression, scriptAnalyser);
				validateCriteria(rExpression, scriptAnalyser);
			} else {
                validateNonLogicalExpression(ctx, scriptAnalyser, lExpression, rExpression, operator);
            }
		}
		else
		{
			return scriptAnalyser.visit(ctx);
		}

		return DataType.BOOLEAN;
	}

    private static void validateNonLogicalExpression(ExpressionContext ctx, DelugeScriptAnalyser scriptAnalyser,
                                                     ExpressionContext lExpression, ExpressionContext rExpression,
                                                     String operator) {

        ExpressionValidator.validate(ctx, scriptAnalyser);
    }

    private static boolean isValidCollectionCriteria(DataType lDataType, DataType rDataType) {
		return lDataType == DataType.COLLECTION && (rDataType == DataType.MAP || rDataType == DataType.LIST)
				|| rDataType == DataType.COLLECTION && (lDataType == DataType.MAP || lDataType == DataType.LIST);
	}

	private static boolean isValidListCriteria(DataType lDataType, DataType rDataType) {
		return lDataType == DataType.LIST && rDataType == DataType.LIST;
	}

}
