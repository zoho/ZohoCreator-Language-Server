package com.zoho.deluge.v1.generator.antlr4.grammar.error;

import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.misc.IntervalSet;

import static com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeParserSyntaxErrorListener.EXPECTED_LEXER_TOKENS;

public class DelugeErrorStrategy extends  DefaultErrorStrategy{

    protected void reportInputMismatch(Parser recognizer, InputMismatchException e) {
        String msg = "The syntax is incorrect. Please check the format.";
        recognizer.notifyErrorListeners(e.getOffendingToken(), msg, e);
    }

    protected void reportUnwantedToken(Parser recognizer) {
        if (!this.inErrorRecoveryMode(recognizer)) {
            this.beginErrorCondition(recognizer);
            Token t = recognizer.getCurrentToken();
            String tokenName = this.getTokenErrorDisplay(t);
            String msg = "An extra character found. Remove" + tokenName;
            recognizer.notifyErrorListeners(t, msg, (RecognitionException)null);
        }
    }

    protected void reportNoViableAlternative(Parser recognizer, NoViableAltException e) {
        TokenStream tokens = recognizer.getInputStream();
        String input;
        if (tokens != null) {
            if (e.getStartToken().getType() == -1) {
                input = "";
            } else {
                input = tokens.getText(e.getStartToken(), e.getOffendingToken());
            }
        } else {
            input = "";
        }

        String msg = "The syntax is incorrect. Please check the format.";
        recognizer.notifyErrorListeners(e.getOffendingToken(), msg, e);
    }
    protected void reportMissingToken(Parser recognizer) {
        if (!this.inErrorRecoveryMode(recognizer)) {
            this.beginErrorCondition(recognizer);
            Token t = recognizer.getCurrentToken();
            String expecting = EXPECTED_LEXER_TOKENS.get(this.getExpectedTokens(recognizer).get(0));
            String msg = "Expecting "+ (expecting!=null?expecting:"")+ ", Found " + this.getTokenErrorDisplay(t);
            recognizer.notifyErrorListeners(t, msg, (RecognitionException)null);
        }
    }

        protected String getTokenErrorDisplay(Token t) {
        if (t == null || t.getType() == -1) {
            return "''";
        } else {
            String s = this.getSymbolText(t);
            if (s == null) {
                return "";
            }
            return this.escapeWSAndQuote(s);
        }
    }

}
