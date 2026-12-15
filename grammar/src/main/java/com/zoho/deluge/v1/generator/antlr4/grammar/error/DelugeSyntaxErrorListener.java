package com.zoho.deluge.v1.generator.antlr4.grammar.error;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;

public class DelugeSyntaxErrorListener extends BaseErrorListener
{
    @Override
    public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line, int charPositionInLine, String msg, RecognitionException e) {
        if(offendingSymbol instanceof Token)
        {
            Token offendingToken = ((Token) offendingSymbol);
            msg = msg.replace("{0}", offendingToken.getText());
            throw new DelugeSyntaxError(msg, offendingToken.getLine(), offendingToken.getCharPositionInLine(), offendingToken.getLine(), offendingToken.getCharPositionInLine() + offendingToken.getText().length());
        }
        else if(offendingSymbol instanceof DelugeSyntaxError)
        {
            throw (DelugeSyntaxError) offendingSymbol;
        }
    }

}
