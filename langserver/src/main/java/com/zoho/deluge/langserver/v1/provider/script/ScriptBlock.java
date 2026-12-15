package com.zoho.deluge.langserver.v1.provider.script;

import java.util.Collections;
import java.util.Map;

import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.document.TextPositions;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;

public record ScriptBlock(String text, int startLine, int startCol, Rule rule, FormSymbol form,
                          Map<String, DataType> pageParameters, Map<String, DataType> predeclared) {

    public enum Rule { FUNCTION, WORKFLOW, STATEMENTS }

    public ScriptBlock {
        pageParameters = pageParameters != null ? pageParameters : Collections.emptyMap();
        predeclared = predeclared != null ? predeclared : Collections.emptyMap();
    }

    public static ScriptBlock whole(String text, Rule rule) {
        return new ScriptBlock(text, 0, 0, rule, null, null, null);
    }

    public ScriptBlock withForm(FormSymbol value) {
        return new ScriptBlock(text, startLine, startCol, rule, value, pageParameters, predeclared);
    }

    public ScriptBlock withPageParameters(Map<String, DataType> value) {
        return new ScriptBlock(text, startLine, startCol, rule, form, value, predeclared);
    }

    public ScriptBlock withPredeclared(Map<String, DataType> value) {
        return new ScriptBlock(text, startLine, startCol, rule, form, pageParameters, value);
    }

    public Position toLocal(Position p) {
        int line = p.getLine() - startLine;
        int character = line == 0 ? p.getCharacter() - startCol : p.getCharacter();
        return line < 0 || character < 0 ? null : new Position(line, character);
    }

    public Position end() {
        int line = 0;
        int lineStart = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                line++;
                lineStart = i + 1;
            }
        }
        Range local = new Range(new Position(line, text.length() - lineStart), new Position(line, text.length() - lineStart));
        return toFile(local).getEnd();
    }

    public boolean contains(Position p) {
        Position end = end();
        boolean afterStart = p.getLine() > startLine || (p.getLine() == startLine && p.getCharacter() >= startCol);
        boolean beforeEnd = p.getLine() < end.getLine() || (p.getLine() == end.getLine() && p.getCharacter() <= end.getCharacter());
        return afterStart && beforeEnd;
    }

    public Range toFile(Range r) {
        return TextPositions.shift(r, startLine, startCol);
    }
}
