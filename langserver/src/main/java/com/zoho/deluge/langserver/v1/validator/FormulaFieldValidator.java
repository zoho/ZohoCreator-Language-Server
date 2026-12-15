package com.zoho.deluge.langserver.v1.validator;

import com.zoho.deluge.langserver.v1.util.ScriptParsing;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.antlr.v4.runtime.misc.Interval;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeErrorListener;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeSyntaxError;

public final class FormulaFieldValidator {

    private FormulaFieldValidator() {
        throw new IllegalStateException("Utility class");
    }

    public static void validateFormulaExpression(AttributeRuleContext attrRule,
                                                  FileContentsTracker fileContentsTracker,
                                                  URI documentURI,
                                                  List<Diagnostic> diagnostics) {
        validateFormulaExpression(attrRule, null, fileContentsTracker, documentURI, diagnostics);
    }

    public static void validateFormulaExpression(AttributeRuleContext attrRule,
                                                  String fieldLinkName,
                                                  FileContentsTracker fileContentsTracker,
                                                  URI documentURI,
                                                  List<Diagnostic> diagnostics) {
        validateFormulaExpression(attrRule, fieldLinkName, null, fileContentsTracker, documentURI, diagnostics);
    }

    public static DataType validateFormulaExpression(AttributeRuleContext attrRule,
                                                  String fieldLinkName,
                                                  String subformFieldName,
                                                  FileContentsTracker fileContentsTracker,
                                                  URI documentURI,
                                                  List<Diagnostic> diagnostics) {
        if (attrRule.labCon == null || attrRule.labCon.getStart() == null
                || attrRule.labCon.getStop() == null) {
            return null;
        }

        int startIdx = attrRule.labCon.getStart().getStartIndex();
        int stopIdx  = attrRule.labCon.getStop().getStopIndex();
        if (startIdx < 0 || stopIdx < startIdx) {
            return null;
        }
        String expression = attrRule.labCon.getStart().getInputStream()
                .getText(Interval.of(startIdx, stopIdx));
        if (expression.trim().isEmpty()) {
            return null;
        }

        int valueStartLine = attrRule.labCon.getStart().getLine() - 1;
        int valueStartCol  = attrRule.labCon.getStart().getCharPositionInLine();

        ScriptParsing.Parsed<DelugeV1Parser.ExpressionContext> parsed =
                ScriptParsing.parse(expression, DelugeV1Parser::expression);
        DelugeV1Parser parser = parsed.parser();
        DelugeV1Parser.ExpressionContext exprCtx = parsed.tree();
        DelugeErrorListener errListener = (DelugeErrorListener) parser.getErrorListeners().get(0);

        for (DelugeSyntaxError syntaxError : errListener.getSyntaxError()) {
            int errStartLine = syntaxError.getStartLine() - 1;
            int errStartCol  = syntaxError.getStartPositionInLine();
            int errEndLine   = syntaxError.getEndLine() - 1;
            int errEndCol    = syntaxError.getEndPositionInLine();

            int fileStartLine = valueStartLine + errStartLine;
            int fileStartCol  = (errStartLine == 0) ? valueStartCol + errStartCol : errStartCol;
            int fileEndLine   = valueStartLine + errEndLine;
            int fileEndCol    = (errEndLine == 0) ? valueStartCol + errEndCol : errEndCol;

            Diagnostic d = new Diagnostic(
                    new Range(new Position(fileStartLine, fileStartCol),
                              new Position(fileEndLine, fileEndCol)),
                    syntaxError.getMessage());
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.SYNTAX_ERROR.code());
            diagnostics.add(d);
        }

        if (!errListener.getSyntaxError().isEmpty()) {
            return null;
        }

        if (fieldLinkName != null && !fieldLinkName.isEmpty()) {

            String exprNoStrings = expression.replaceAll("\"[^\"]*\"", "\"\"");
            Pattern selfRef = Pattern.compile(
                    "(?i)\\b" + Pattern.quote(fieldLinkName) + "\\b");
            Matcher m = selfRef.matcher(exprNoStrings);
            boolean isSelfRef = false;
            while (m.find()) {
                int matchStart = m.start();
                if (matchStart > 0 && exprNoStrings.charAt(matchStart - 1) == '.') {

                    int dotPos = matchStart - 1;
                    int tokenEnd = dotPos;
                    int tokenStart = tokenEnd - 1;
                    while (tokenStart > 0 && (Character.isLetterOrDigit(exprNoStrings.charAt(tokenStart - 1))
                            || exprNoStrings.charAt(tokenStart - 1) == '_')) {
                        tokenStart--;
                    }
                    String preceding = exprNoStrings.substring(tokenStart, tokenEnd);
                    if (!"input".equalsIgnoreCase(preceding)) {
                        continue;
                    }
                }
                isSelfRef = true;
                break;
            }
            if (isSelfRef) {

                int sl = valueStartLine;
                int si = valueStartCol;
                int ei = si + expression.length();
                Diagnostic d = new Diagnostic(
                        new Range(new Position(sl, si), new Position(sl, ei)),
                        "Formula field '" + fieldLinkName + "' cannot reference itself (circular reference)");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.FORMULA_CIRCULAR_REFERENCE.code());
                diagnostics.add(d);
                return null;
            }
        }

        List<Diagnostic> exprDiagnostics = new ArrayList<>();
        DelugeScriptAnalyser scriptAnalyser = new DelugeScriptAnalyser(exprDiagnostics);
        scriptAnalyser.setDocumentURI(documentURI);

        FormSymbol formSymbol = fileContentsTracker.getSymbolTable().getFormByUri(documentURI);
        if (formSymbol != null && subformFieldName != null) {
            FormSymbol subformSymbol = ExpressionValidator.resolveSubFormSymbol(formSymbol.getField(subformFieldName),
                    fileContentsTracker.getSymbolTable().getAppForDocument(documentURI));
            if (subformSymbol != null) {
                formSymbol = subformSymbol;
            }
        }

        scriptAnalyser.initFormSymbol(formSymbol);

        scriptAnalyser.setWorkflowType(WorkflowType.FORMULA);

        scriptAnalyser.setAppSymbolTable(
                fileContentsTracker.getSymbolTable().getAppForDocument(documentURI));

        DataType resolvedType = ExpressionValidator.validate(exprCtx, scriptAnalyser);

        if (formSymbol != null && fieldLinkName != null && resolvedType != null) {
            FieldSymbol fieldSym = formSymbol.getField(fieldLinkName);
            if (fieldSym != null && fieldSym.isFormulaField()) {
                fieldSym.setFormulaResolvedDataType(resolvedType);
            }
        }

        for (Diagnostic d : exprDiagnostics) {
            Range r = d.getRange();
            int startL = r.getStart().getLine();
            int startC = r.getStart().getCharacter();
            int endL   = r.getEnd().getLine();
            int endC   = r.getEnd().getCharacter();

            int newStartL = valueStartLine + startL;
            int newStartC = (startL == 0) ? valueStartCol + startC : startC;
            int newEndL   = valueStartLine + endL;
            int newEndC   = (endL == 0) ? valueStartCol + endC : endC;

            Diagnostic offsetDiag = new Diagnostic(
                    new Range(new Position(newStartL, newStartC), new Position(newEndL, newEndC)),
                    d.getMessage());
            offsetDiag.setSeverity(d.getSeverity());
            if (d.getCode() != null) { offsetDiag.setCode(d.getCode()); }
            if (d.getTags() != null)  { offsetDiag.setTags(d.getTags()); }
            diagnostics.add(offsetDiag);
        }
        return resolvedType;
    }

    public static DataType fieldSymbolToDataType(FieldSymbol fieldSym) {
        if (fieldSym == null) {
            return DataType.OBJECT;
        }
        if (fieldSym.isFormulaField() && fieldSym.getFormulaResolvedDataType() != null) {
            return fieldSym.getFormulaResolvedDataType();
        }
        return fieldTypeToDataType(fieldSym.getFieldType());
    }

    public static DataType fieldTypeToDataType(String fieldType) {
        if (fieldType == null) {
            return DataType.OBJECT;
        }

        if (com.zoho.deluge.langserver.v1.compiler.form.FormFieldValidation.isCurrencyFieldType(fieldType)) {
            return DataType.DECIMAL;
        }
        switch (fieldType.toLowerCase()) {
            case "number": case "autonumber":
                return DataType.NUMBER;
            case "decimal": case "float": case "percentage": case "currency":
                return DataType.DECIMAL;
            case "singleline": case "text": case "multiline": case "textarea":
            case "email": case "url": case "phonenumber": case "phone": case "richtext":
                return DataType.STRING;

            case "upload": case "uploadfile": case "upload file":
                return DataType.STRING;
            case "date": case "datetime":
                return DataType.TIMESTAMP;
            case "checkbox": case "decisionbox":
                return DataType.BOOLEAN;

            case "grid":
                return DataType.NVIEW;

            case "list": case "checkboxes": case "multiselect":
                return DataType.LIST;
            default:
                return DataType.OBJECT;
        }
    }
}
