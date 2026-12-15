package com.zoho.deluge.langserver.v1.compiler;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.eclipse.lsp4j.Diagnostic;

import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeSyntaxError;

public final class PartialParse {

    private static final Logger LOGGER = Logger.getLogger(PartialParse.class.getName());

    private PartialParse() {
    }

    public static int firstErrorLine(List<DelugeSyntaxError> errors) {
        int first = -1;
        for (DelugeSyntaxError e : errors) {
            int line = e.getStartLine() - 1;
            if (first < 0 || line < first) {
                first = line;
            }
        }
        return first;
    }

    public static void analyse(List<DelugeSyntaxError> errors, List<Diagnostic> sink, Runnable analysis) {
        int firstError = firstErrorLine(errors);
        if (firstError < 0) {
            analysis.run();
            return;
        }
        try {
            analysis.run();
        } catch (RuntimeException e) {
            LOGGER.log(Level.FINE, "Analysis of a script with syntax errors stopped early", e);
        }
        sink.removeIf(d -> d.getRange() == null || d.getRange().getEnd().getLine() >= firstError);
    }
}
