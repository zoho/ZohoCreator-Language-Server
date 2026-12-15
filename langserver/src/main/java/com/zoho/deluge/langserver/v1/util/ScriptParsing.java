package com.zoho.deluge.langserver.v1.util;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;
import com.zoho.deluge.v1.generator.antlr4.grammar.ParserGeneratorUtil;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeErrorListener;
import java.util.function.Function;
import org.antlr.v4.runtime.BailErrorStrategy;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.atn.PredictionMode;
import org.antlr.v4.runtime.misc.ParseCancellationException;

public final class ScriptParsing {

    private ScriptParsing() {
    }

    public record Parsed<T extends ParserRuleContext>(DelugeV1Parser parser, T tree) {

        public DelugeErrorListener errors() {
            return (DelugeErrorListener) parser.getErrorListeners().get(0);
        }

        public CommonTokenStream tokens() {
            return (CommonTokenStream) parser.getTokenStream();
        }
    }

    public static <T extends ParserRuleContext> Parsed<T> parse(String script, Function<DelugeV1Parser, T> rule) {
        DelugeV1Parser sll = ParserGeneratorUtil.getParser(script);
        sll.getInterpreter().setPredictionMode(PredictionMode.SLL);
        sll.setErrorHandler(new BailErrorStrategy());
        try {
            return new Parsed<>(sll, rule.apply(sll));
        } catch (ParseCancellationException e) {
            DelugeV1Parser ll = ParserGeneratorUtil.getParser(script);
            return new Parsed<>(ll, rule.apply(ll));
        }
    }
}
