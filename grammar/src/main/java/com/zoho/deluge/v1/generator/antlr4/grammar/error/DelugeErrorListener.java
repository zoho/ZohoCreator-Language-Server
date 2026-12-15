package com.zoho.deluge.v1.generator.antlr4.grammar.error;

import org.antlr.v4.runtime.*;

import java.util.ArrayList;
import java.util.List;

public class DelugeErrorListener extends BaseErrorListener{

    public List<DelugeSyntaxError> getSyntaxError() {
        return syntaxError;
    }

    private List<DelugeSyntaxError> syntaxError;
    public DelugeErrorListener()
    {
       this.syntaxError = new ArrayList<>();
    }
    @Override
    public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line, int charPositionInLine, String msg, RecognitionException e) {
        if(offendingSymbol instanceof Token) {
            Token offendingToken = ((Token) offendingSymbol);
            msg = msg.replace("{0}", offendingToken.getText());
            DelugeSyntaxError delugeSyntaxError = new DelugeSyntaxError(msg, offendingToken.getLine(), offendingToken.getCharPositionInLine(), offendingToken.getLine(), offendingToken.getCharPositionInLine() + offendingToken.getText().length());
            if(e instanceof DelugeRecognitionException)
            {
                delugeSyntaxError.setErrorReference(((DelugeRecognitionException)e).getErrorReference());
            }
            this.syntaxError.add(delugeSyntaxError);
        }
        else if(offendingSymbol instanceof DelugeSyntaxError){
            this.syntaxError.add((DelugeSyntaxError) offendingSymbol);
        }
    }

}
