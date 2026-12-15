package com.zoho.deluge.v1.generator.antlr4.grammar.error;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Lexer;
import org.antlr.v4.runtime.ANTLRErrorListener;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.LexerNoViableAltException;
import org.antlr.v4.runtime.misc.Interval;

public class DelugeErrorHandlerListener extends DelugeV1Lexer {
    public DelugeErrorHandlerListener(CharStream input) {
        super(input);
    }

    @Override
    public void notifyListeners(LexerNoViableAltException e) {
        String text = this._input.getText(Interval.of(this._tokenStartCharIndex, this._input.index()));
        String msg = this.getErrorDisplay(text) + "is not supported in Deluge.";
        DelugeSyntaxError delugeSyntaxError = new DelugeSyntaxError(msg,this._tokenStartLine,this._tokenStartCharPositionInLine,this._tokenStartLine,this._tokenStartCharPositionInLine+text.length());
        ANTLRErrorListener listener = this.getErrorListenerDispatch();
        listener.syntaxError(this, delugeSyntaxError, this._tokenStartLine, this._tokenStartCharPositionInLine, msg, e);
    }

    @Override
    public String getErrorDisplay(int c) {
        String s = String.valueOf((char)c);
        switch (c) {
            case -1:
                s = "";
                break;
            case 9:
                s = "\\t";
                break;
            case 10:
                s = "\\n";
                break;
            case 13:
                s = "\\r";
        }

        return s;
    }
}
