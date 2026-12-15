package com.zoho.deluge.v1.generator.antlr4.grammar.error;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.LexerNoViableAltException;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.misc.Interval;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Lexer;

public class DelugeLexerSyntaxErrorListener extends BaseErrorListener {

	@Override
	public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line, int charPositionInLine, String msg, RecognitionException e) {
		DelugeV1Lexer lexer = ((DelugeV1Lexer) recognizer);
		if(e instanceof LexerNoViableAltException)
		{
			String foundToken=lexer.getInputStream().getText(Interval.of(((LexerNoViableAltException) e).getStartIndex(),((LexerNoViableAltException) e).getStartIndex()));
			throw new DelugeSyntaxError(String.format("Unexpected token found '%s'",foundToken), line, charPositionInLine,line,charPositionInLine);
		}
		throw new DelugeSyntaxError("Syntax error", line, charPositionInLine,line,charPositionInLine);
	}
}
