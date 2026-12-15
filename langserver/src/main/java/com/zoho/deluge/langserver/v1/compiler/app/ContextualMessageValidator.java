package com.zoho.deluge.langserver.v1.compiler.app;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.util.List;

import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.EachContextualMessageContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.EachFormContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;

public final class ContextualMessageValidator {

    private ContextualMessageValidator() {}

    public static void validate(EachFormContext ctx, List<Diagnostic> diagnostics) {
        if (ctx == null) {
            return;
        }
        for (EachContextualMessageContext message : ctx.eachContextualMessage()) {
            if (message.formAttribute() == null || message.formAttribute().frmatt == null) {
                continue;
            }
            for (AttributeRuleContext attr : message.formAttribute().frmatt) {
                if (!"report".equals(key(attr)) || attr.labCon == null) {
                    continue;
                }
                String value = attr.labCon.getText().trim();
                boolean isList = (value.startsWith("{") && value.endsWith("}"))
                        || (value.startsWith("[") && value.endsWith("]"));
                if (!isList) {
                    Token start = attr.labCon.getStart();
                    Token stop = attr.labCon.getStop();
                    int endIndex = stop.getLine() == start.getLine()
                            ? stop.getCharPositionInLine() + stop.getText().length()
                            : start.getCharPositionInLine() + start.getText().length();
                    Diagnostic d = new Diagnostic(new Range(
                            new Position(start.getLine() - 1, start.getCharPositionInLine()),
                            new Position(start.getLine() - 1, endIndex)),
                            "Contextual message 'report' must be a list of report link names, e.g. report = {"
                                    + value.replace("\"", "") + "}");
                    d.setSeverity(DiagnosticSeverity.Error);
                    d.setCode(DiagnosticsCodeRegistry.CONTEXTUAL_MESSAGE_REPORT_NOT_LIST.code());
                    diagnostics.add(d);
                }
            }
        }
    }

    private static String key(AttributeRuleContext attr) {
        List<IdentifierContext> ids = attr.identifier();
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (IdentifierContext id : ids) {
            sb.append(id.getText().toLowerCase());
        }
        return sb.toString();
    }
}
