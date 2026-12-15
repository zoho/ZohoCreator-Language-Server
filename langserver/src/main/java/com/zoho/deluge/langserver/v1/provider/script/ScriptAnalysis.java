package com.zoho.deluge.langserver.v1.provider.script;

import com.zoho.deluge.langserver.v1.util.ScriptParsing;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.document.TextPositions;
import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.util.ProviderUtil;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;
import com.zoho.deluge.v1.generator.antlr4.grammar.ParserGeneratorUtil;

public final class ScriptAnalysis {

    private static final Logger LOGGER = Logger.getLogger(ScriptAnalysis.class.getName());

    private final ScriptBlock block;
    private final AppSymbolTable app;
    private final List<Token> tokens;
    private final TreeMap<String, DeclaredVariable> declaredVariables;
    private final Map<String, DeclaredVariable> functionParameters;

    private ScriptAnalysis(ScriptBlock block, AppSymbolTable app, List<Token> tokens,
                           TreeMap<String, DeclaredVariable> declaredVariables,
                           Map<String, DeclaredVariable> functionParameters) {
        this.block = block;
        this.app = app;
        this.tokens = tokens;
        this.declaredVariables = declaredVariables;
        this.functionParameters = functionParameters;
    }

    public static ScriptAnalysis of(ScriptBlock block, AppSymbolTable app) {
        DelugeScriptAnalyser analyser = new DelugeScriptAnalyser(new ArrayList<Diagnostic>());
        analyser.setAppSymbolTable(app);
        analyser.initFormSymbol(block.form());
        if (!block.pageParameters().isEmpty()) {
            analyser.setPageParameters(block.pageParameters());
        }
        Range dummyRange = new Range(new Position(0, 0), new Position(0, 0));
        for (Map.Entry<String, DataType> e : block.predeclared().entrySet()) {
            analyser.getDeclaredVariables().put(e.getKey(), new DeclaredVariable(dummyRange, e.getValue()));
        }
        DelugeV1Parser parser = null;
        try {
            ScriptParsing.Parsed<ParserRuleContext> parsed = ScriptParsing.parse(block.text(), p -> switch (block.rule()) {
                case FUNCTION -> p.delugefunction();
                case WORKFLOW -> p.workflow();
                case STATEMENTS -> p.statements();
            });
            parser = parsed.parser();
            analyser.visit(parsed.tree());
        } catch (RuntimeException e) {

            LOGGER.log(Level.FINE, "Script analysis stopped early", e);
        }
        if (parser == null) {

            parser = ParserGeneratorUtil.getParser(block.text());
        }
        CommonTokenStream stream = (CommonTokenStream) parser.getTokenStream();
        stream.fill();
        Map<String, DeclaredVariable> params = analyser.getFunctionParameters();
        return new ScriptAnalysis(block, app, stream.getTokens(), new TreeMap<>(analyser.getDeclaredVariables()),
                params != null ? params : Collections.emptyMap());
    }

    public ScriptBlock block() {
        return block;
    }

    public AppSymbolTable app() {
        return app;
    }

    public List<Token> tokens() {
        return tokens;
    }

    public TreeMap<String, DeclaredVariable> declaredVariables() {
        return declaredVariables;
    }

    public Map<String, DeclaredVariable> functionParameters() {
        return functionParameters;
    }

    public int offset(Position local) {
        return TextPositions.getOffset(block.text(), local);
    }

    public int tokenIndexAt(Position local) {
        return tokens.isEmpty() ? -1 : ProviderUtil.findTokenIndexAtOffset(tokens, offset(local));
    }

    public int tokenIndexUnder(Position local) {
        int idx = tokenIndexAt(local);
        int offset = offset(local);
        if (idx < 0 || idx + 1 >= tokens.size()) {
            return idx;
        }
        Token token = tokens.get(idx);
        boolean inOrAfterWord = token.getStopIndex() >= offset
                || (token.getStopIndex() == offset - 1 && token.getText().matches("\\w+"));
        return !inOrAfterWord && tokens.get(idx + 1).getStartIndex() == offset ? idx + 1 : idx;
    }

    public Token variableTokenAt(Position local) {
        int idx = tokenIndexUnder(local);
        if (idx < 0) {
            return null;
        }
        Token token = tokens.get(idx);
        if (!isVariableUse(idx)) {
            return null;
        }
        DeclaredVariable variable = variable(token.getText());
        Range declared = variable != null ? variable.getDeclaredRange() : null;
        return declared != null && !declared.getStart().equals(declared.getEnd()) ? token : null;
    }

    public java.util.List<Range> variableOccurrences(String name) {
        java.util.List<Range> out = new ArrayList<>();
        for (int i = 0; i < tokens.size(); i++) {
            Token t = tokens.get(i);
            if (t.getText().equals(name) && isVariableUse(i)) {
                int line = t.getLine() - 1;
                int col = t.getCharPositionInLine();
                out.add(new Range(new Position(line, col), new Position(line, col + name.length())));
            }
        }
        return out;
    }

    private boolean isVariableUse(int idx) {
        Token token = tokens.get(idx);
        if (ProviderUtil.DISABLE_TOKEN.contains(token.getType()) || !token.getText().matches("[A-Za-z_][A-Za-z0-9_]*")) {
            return false;
        }
        if (idx > 0 && tokens.get(idx - 1).getType() == DelugeV1Parser.DOT_SYMBOL) {
            return false;
        }
        int next = idx + 1;
        while (next < tokens.size() && tokens.get(next).getChannel() != Token.DEFAULT_CHANNEL) {
            next++;
        }
        return next >= tokens.size() || !"(".equals(tokens.get(next).getText());
    }

    public DeclaredVariable variable(String name) {
        return declaredVariables.get(name);
    }
}
