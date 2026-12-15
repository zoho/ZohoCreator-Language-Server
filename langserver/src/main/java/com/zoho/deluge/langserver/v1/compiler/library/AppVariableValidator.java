package com.zoho.deluge.langserver.v1.compiler.library;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppVariableSymbol;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppVariablesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AssignmentStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FetchEndlessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.MemberIdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.StatementContext;

public class AppVariableValidator {

    private AppVariableValidator() {
        throw new IllegalStateException("Utility class");
    }

    public static void validateAppVariables(AppVariablesContext ctx,
            AppSymbolTable appSymbolTable,
            List<Diagnostic> diagnostics)
    {
        if (ctx == null || appSymbolTable == null || ctx.workflow() == null) { return; }

        Map<String, Map<String, AppVariableSymbol>> byGroup = new HashMap<>();

        for (StatementContext stmt : ctx.workflow().statement())
        {
            AssignmentStatementContext assign = stmt.assignmentStatement();
            if (assign == null) { continue; }

            FetchEndlessContext lhs = assign.fetchEndless();
            ExpressionContext   rhs = assign.expression();
            if (lhs == null || rhs == null) { continue; }

            if (lhs.identifier() == null) { continue; }
            if (!"thisapp".equalsIgnoreCase(lhs.identifier().getText())) { continue; }

            List<MemberIdentifierContext> members = lhs.memberIdentifier();
            if (members.isEmpty()
                    || !"variables".equalsIgnoreCase(members.get(0).getText())) { continue; }

            String groupName;
            String varName;
            if (members.size() == 3)
            {
                groupName = members.get(1).getText();
                varName   = members.get(2).getText();
            }
            else if (members.size() == 2)
            {
                groupName = AppVariableSymbol.DEFAULT_GROUP;
                varName   = members.get(1).getText();
            }
            else
            {

                if (diagnostics != null)
                {
                    emitError(lhs,
                            "App variable declaration must specify a variable name "
                                    + "(e.g. thisapp.variables.VarName = ...)",
                            diagnostics);
                }
                continue;
            }

            if (!isValidName(varName))
            {
                if (diagnostics != null)
                {
                    emitError(members.get(members.size() - 1),
                            "Variable name '" + varName
                                    + "' must start with a letter or digit",
                            diagnostics);
                }
                continue;
            }
            if (!AppVariableSymbol.DEFAULT_GROUP.equals(groupName) && !isValidName(groupName))
            {
                if (diagnostics != null)
                {
                    emitError(members.get(1),
                            "Group name '" + groupName
                                    + "' must start with a letter or digit",
                            diagnostics);
                }
                continue;
            }

            DataType dataType = inferDataType(rhs.getText());

            int startLine = lhs.getStart().getLine() - 1;
            int startCol  = lhs.getStart().getCharPositionInLine();
            int endLine   = lhs.getStop() != null ? lhs.getStop().getLine() - 1 : startLine;
            int endCol    = lhs.getStop() != null
                    ? lhs.getStop().getCharPositionInLine() + lhs.getStop().getText().length()
                    : startCol + lhs.getText().length();
            Range declRange = new Range(
                    new Position(startLine, startCol), new Position(endLine, endCol));

            AppVariableSymbol symbol = new AppVariableSymbol(varName, groupName, dataType, declRange);

            String groupKey = groupName.toLowerCase();
            String varKey   = varName.toLowerCase();
            byGroup.computeIfAbsent(groupKey, k -> new HashMap<>()).put(varKey, symbol);
        }

        appSymbolTable.setAppVariables(byGroup);
    }

    static DataType inferDataType(String text)
    {
        if (text == null || text.isEmpty()) { return DataType.OBJECT; }
        text = text.trim();

        if (text.startsWith("\""))  { return DataType.STRING; }

        if ("true".equalsIgnoreCase(text) || "false".equalsIgnoreCase(text))
        {
            return DataType.BOOLEAN;
        }

        if (text.startsWith("[")) { return DataType.LIST; }
        if (text.startsWith("{")) { return DataType.MAP; }

        if (text.startsWith("'") && text.endsWith("'") && text.length() > 2)
        {
            return DataType.TIMESTAMP;
        }

        if (text.matches("-?\\d+"))        { return DataType.NUMBER; }
        if (text.matches("-?\\d+\\.\\d+")) { return DataType.DECIMAL; }

        return DataType.OBJECT;
    }

    private static boolean isValidName(String name)
    {
        if (name == null || name.isEmpty()) { return false; }
        char first = name.charAt(0);
        return Character.isLetter(first) || Character.isDigit(first);
    }

    private static void emitError(org.antlr.v4.runtime.ParserRuleContext node,
            String message, List<Diagnostic> diagnostics)
    {
        if (node == null || node.getStart() == null) { return; }
        int line = node.getStart().getLine() - 1;
        int col  = node.getStart().getCharPositionInLine();
        int end  = node.getStop() != null
                ? node.getStop().getCharPositionInLine() + node.getStop().getText().length()
                : col + node.getText().length();
        Diagnostic d = new Diagnostic(
                new Range(new Position(line, col), new Position(line, end)),
                message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.APP_VARIABLE_DECLARATION_INVALID.code());
        diagnostics.add(d);
    }
}
