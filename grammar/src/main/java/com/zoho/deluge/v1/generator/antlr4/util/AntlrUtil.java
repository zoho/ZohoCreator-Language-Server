package com.zoho.deluge.v1.generator.antlr4.util;

import java.io.IOException;

import org.antlr.v4.runtime.ANTLRInputStream;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.atn.ATN;
import org.antlr.v4.runtime.atn.LexerATNSimulator;
import org.antlr.v4.runtime.atn.ParserATNSimulator;
import org.antlr.v4.runtime.atn.PredictionContextCache;
import org.antlr.v4.runtime.dfa.DFA;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Lexer;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeLexerSyntaxErrorListener;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeParserSyntaxErrorListener;

public class AntlrUtil
{
    public static DelugeV1Parser getAntlrParser(String script) throws IOException
    {
        DelugeLexerSyntaxErrorListener lexerErrorListener=new DelugeLexerSyntaxErrorListener();
        DelugeParserSyntaxErrorListener parserErrorListener=new DelugeParserSyntaxErrorListener();
        ANTLRInputStream scriptStream=new ANTLRInputStream(script);
        DelugeV1Lexer DelugeV1Lexer=new DelugeV1Lexer(scriptStream);
        isolateLexerCaches(DelugeV1Lexer);
        DelugeV1Lexer.removeErrorListeners();
        DelugeV1Lexer.addErrorListener(lexerErrorListener);
        CommonTokenStream tokenStream=new CommonTokenStream(DelugeV1Lexer);
        DelugeV1Parser DelugeV1Parser=new DelugeV1Parser(tokenStream);
        isolateParserCaches(DelugeV1Parser);
        DelugeV1Parser.removeErrorListeners();
        DelugeV1Parser.addErrorListener(parserErrorListener);
        return DelugeV1Parser;
    }

    private static void isolateParserCaches(DelugeV1Parser parser)
    {
        ATN atn=parser.getATN();
        DFA[] decisionToDFA=new DFA[atn.getNumberOfDecisions()];
        for(int i=0;i<decisionToDFA.length;i++)
        {
            decisionToDFA[i]=new DFA(atn.getDecisionState(i),i);
        }
        parser.setInterpreter(new ParserATNSimulator(parser,atn,decisionToDFA,new PredictionContextCache()));
    }

    private static void isolateLexerCaches(DelugeV1Lexer lexer)
    {
        ATN atn=lexer.getATN();
        DFA[] decisionToDFA=new DFA[atn.getNumberOfDecisions()];
        for(int i=0;i<decisionToDFA.length;i++)
        {
            decisionToDFA[i]=new DFA(atn.getDecisionState(i),i);
        }
        lexer.setInterpreter(new LexerATNSimulator(lexer,atn,decisionToDFA,new PredictionContextCache()));
    }

    public static void main(String[] args) throws RecognitionException, IOException
    {
        String script="";
        AntlrUtil.getAntlrParser(script).delugefunction();
    }
}
