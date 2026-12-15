package com.zoho.deluge.v1.generator.antlr4.grammar;

import java.io.IOException;
import java.util.BitSet;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.zoho.deluge.v1.generator.antlr4.grammar.error.*;
import org.antlr.v4.runtime.ANTLRErrorListener;
import org.antlr.v4.runtime.ANTLRInputStream;
import org.antlr.v4.runtime.BailErrorStrategy;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.Parser;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.atn.*;
import org.antlr.v4.runtime.dfa.DFA;
import org.antlr.v4.runtime.misc.ParseCancellationException;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.DelugefunctionContext;

public class ParserGeneratorUtil {

    public static final Logger LOGGER = Logger.getLogger(ParserGeneratorUtil.class.getName());

    private static final int DFA_MAX_STATES =
            Integer.getInteger("deluge.dfa.maxStates", 50000);

    private static final boolean AMBIGUITY_LOGGING =
            Boolean.getBoolean("deluge.dfa.ambiguityLogging");

    private static final ParserCache APP_CACHE    = new ParserCache("AppParser",
            () -> new DelugeV1ApplicationParser(null).getATN());
    private static final ParserCache SCRIPT_CACHE = new ParserCache("ScriptParser",
            () -> new DelugeV1Parser(null).getATN());

    private static final class ParserCache {
        private final String name;
        private final Supplier<ATN> atnSupplier;
        private volatile DFA[]                  dfa;
        private volatile PredictionContextCache ctxCache;

        ParserCache(String name, Supplier<ATN> atnSupplier) {
            this.name        = name;
            this.atnSupplier = atnSupplier;
            this.dfa         = buildDFA(atnSupplier.get());
            this.ctxCache    = new PredictionContextCache();
        }

        synchronized DFA[] getDFA() {
            int size = totalDFAStates(dfa);
            if (size > DFA_MAX_STATES) {
                LOGGER.log(Level.WARNING,
                        "{0} DFA cache evicted: {1} states exceeded threshold {2}",
                        new Object[]{name, size, DFA_MAX_STATES});
                dfa      = buildDFA(atnSupplier.get());
                ctxCache = new PredictionContextCache();
            }
            return dfa;
        }

        PredictionContextCache getCtxCache() { return ctxCache; }
    }

    private static DFA[] buildDFA(ATN atn) {
        DFA[] dfa = new DFA[atn.getNumberOfDecisions()];
        for (int i = 0; i < dfa.length; i++) {
            dfa[i] = new DFA(atn.getDecisionState(i), i);
        }
        return dfa;
    }

    private static int totalDFAStates(DFA[] dfa) {
        int total = 0;
        for (DFA d : dfa) {
            if (d != null && d.states != null) {
                total += d.states.size();
            }
        }
        return total;
    }

    private static void applyCache(Parser parser, ParserCache cache) {
        parser.setInterpreter(
                new ParserATNSimulator(parser, parser.getATN(), cache.getDFA(), cache.getCtxCache()));
    }

    private static CommonTokenStream buildTokenStream(String script,
            ANTLRErrorListener errorListener, boolean isolateLexer) {
        ANTLRInputStream inputStream = new ANTLRInputStream(script);
        DelugeV1Lexer lexer = new DelugeErrorHandlerListener(inputStream);
        if (isolateLexer) {
            ATN atn = lexer.getATN();
            DFA[] dfa = buildDFA(atn);
            lexer.setInterpreter(new LexerATNSimulator(lexer, atn, dfa, new PredictionContextCache()));
        }
        lexer.removeErrorListeners();
        lexer.addErrorListener(errorListener);
        return new CommonTokenStream(lexer);
    }

    private static final class AmbiguityLoggingListener extends org.antlr.v4.runtime.BaseErrorListener {
        static final AmbiguityLoggingListener INSTANCE = new AmbiguityLoggingListener();

        @Override
        public void reportAmbiguity(Parser recognizer, DFA dfa, int startIndex, int stopIndex,
                boolean exact, BitSet ambigAlts, ATNConfigSet configs) {
            LOGGER.log(Level.WARNING,
                    "Grammar ambiguity: rule={0} tokens=[{1},{2}] exact={3} alts={4}",
                    new Object[]{recognizer.getRuleNames()[dfa.atnStartState.ruleIndex],
                            startIndex, stopIndex, exact, ambigAlts});
        }

        @Override
        public void reportAttemptingFullContext(Parser recognizer, DFA dfa, int startIndex,
                int stopIndex, BitSet conflictingAlts, ATNConfigSet configs) {
            LOGGER.log(Level.WARNING,
                    "Full-context (LL) fallback: rule={0} decision={1} tokens=[{2},{3}]",
                    new Object[]{recognizer.getRuleNames()[dfa.atnStartState.ruleIndex],
                            dfa.decision, startIndex, stopIndex});
        }

        @Override
        public void reportContextSensitivity(Parser recognizer, DFA dfa, int startIndex,
                int stopIndex, int prediction, ATNConfigSet configs) {
            LOGGER.log(Level.INFO,
                    "Context-sensitive prediction: rule={0} tokens=[{1},{2}] prediction={3}",
                    new Object[]{recognizer.getRuleNames()[dfa.atnStartState.ruleIndex],
                            startIndex, stopIndex, prediction});
        }
    }

    private static void addAmbiguityListenerIfEnabled(Parser parser) {
        if (AMBIGUITY_LOGGING) {
            parser.addErrorListener(AmbiguityLoggingListener.INSTANCE);
        }
    }

    public static final class ParsedApplication {
        public final ParserRuleContext          tree;
        public final DelugeV1ApplicationParser parser;

        private ParsedApplication(ParserRuleContext tree, DelugeV1ApplicationParser parser) {
            this.tree   = tree;
            this.parser = parser;
        }
    }

    public static DelugeV1Parser getParser(String script) {
        DelugeErrorListener errorListener = new DelugeErrorListener();
        CommonTokenStream tokenStream = buildTokenStream(script, errorListener, true);
        DelugeV1Parser parser = new DelugeV1Parser(tokenStream);
        applyCache(parser, SCRIPT_CACHE);
        parser.setErrorHandler(new DelugeErrorStrategy());
        parser.removeErrorListeners();
        parser.addErrorListener(errorListener);
        addAmbiguityListenerIfEnabled(parser);
        return parser;
    }

    public static DelugeV1Parser getFunctionParser(String script) {
        DelugeSyntaxErrorListener errorListener = new DelugeSyntaxErrorListener();
        CommonTokenStream tokenStream = buildTokenStream(script, errorListener, false);
        DelugeV1Parser parser = new DelugeV1Parser(tokenStream);
        applyCache(parser, SCRIPT_CACHE);
        parser.setErrorHandler(new DelugeErrorStrategy());
        parser.removeErrorListeners();
        parser.addErrorListener(errorListener);
        addAmbiguityListenerIfEnabled(parser);
        return parser;
    }

    public static DelugeV1ApplicationParser getApplicationParser(String script) {
        DelugeErrorListener errorListener = new DelugeErrorListener();
        CommonTokenStream tokenStream = buildTokenStream(script, errorListener, true);
        DelugeV1ApplicationParser parser = new DelugeV1ApplicationParser(tokenStream);
        applyCache(parser, APP_CACHE);
        parser.setErrorHandler(new DelugeErrorStrategy());
        parser.removeErrorListeners();
        parser.addErrorListener(errorListener);
        addAmbiguityListenerIfEnabled(parser);
        return parser;
    }

    public static ParsedApplication parseApplication(
            String script,
            Function<DelugeV1ApplicationParser, ParserRuleContext> rule) {
        DelugeErrorListener errorListener = new DelugeErrorListener();
        CommonTokenStream tokenStream = buildTokenStream(script, errorListener, true);

        DelugeV1ApplicationParser parser = new DelugeV1ApplicationParser(tokenStream);
        applyCache(parser, APP_CACHE);
        parser.removeErrorListeners();
        parser.addErrorListener(errorListener);
        addAmbiguityListenerIfEnabled(parser);
        parser.getInterpreter().setPredictionMode(PredictionMode.SLL);
        parser.setErrorHandler(new BailErrorStrategy());

        ParserRuleContext tree;
        try {
            tree = rule.apply(parser);
        } catch (ParseCancellationException e) {
            tokenStream.reset();
            parser.reset();
            applyCache(parser, APP_CACHE);
            parser.getInterpreter().setPredictionMode(PredictionMode.LL);
            parser.setErrorHandler(new DelugeErrorStrategy());
            LOGGER.log(Level.WARNING, "LL Prediction fallback triggered");
            tree = rule.apply(parser);
        }

        return new ParsedApplication(tree, parser);
    }

    public static DelugefunctionContext getFunctionContext(String script) {
        DelugeSyntaxErrorListener errorListener = new DelugeSyntaxErrorListener();
        CommonTokenStream tokenStream = buildTokenStream(script, errorListener, true);
        DelugeV1Parser parser = new DelugeV1Parser(tokenStream);
        applyCache(parser, SCRIPT_CACHE);
        parser.removeErrorListeners();
        parser.addErrorListener(errorListener);
        parser.getInterpreter().setPredictionMode(PredictionMode.SLL);
        parser.setErrorHandler(new BailErrorStrategy());

        try {
            return parser.delugefunction();
        } catch (ParseCancellationException e) {
            LOGGER.log(Level.WARNING, "LL Prediction fallback triggered for function");
            tokenStream.reset();
            parser.reset();
            applyCache(parser, SCRIPT_CACHE);
            parser.getInterpreter().setPredictionMode(PredictionMode.LL);
            parser.setErrorHandler(new DelugeErrorStrategy());
            try {
                return parser.delugefunction();
            } catch (DelugeSyntaxError er) {
                throw er;
            } catch (Exception ex) {
                LOGGER.log(Level.SEVERE, "Unexpected error while parsing script", ex);
                return null;
            }
        } catch (DelugeSyntaxError er) {
            throw er;
        } catch (Exception ex) {
            LOGGER.log(Level.SEVERE, "Unexpected error while parsing script", ex);
            return null;
        }
    }
    public static void main(String[] args) throws RecognitionException, IOException
    {
        String a="void test()\n" + "{\n" + " cancel delete; \n" + "}\n" + "ssd\n" + "fdsfdsssssfdadfasssssddd\n" + "dsfadfadfsafdafdsafd\n" + "fadsfadfsa\n" + "sfas\n" + "ofdsafdsa";
        getFunctionContext(a);
    }
}
