package com.zoho.deluge.langserver;

import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.lsp4j.DocumentSymbol;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;
import org.eclipse.lsp4j.SymbolKind;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol;
import com.zoho.deluge.langserver.v1.provider.script.ScriptAnalysis;
import com.zoho.deluge.langserver.v1.provider.script.ScriptBlock;

final class DocumentOutline {

    private static final Pattern FIRST_WORD = Pattern.compile("\\A\\s*([A-Za-z_][A-Za-z0-9_]*)");

    private static final Pattern EVENT_LINE = Pattern.compile("^\\s*(on\\s+[A-Za-z ]+?)\\s*$", Pattern.CASE_INSENSITIVE);

    private final ScriptBlockLocator scriptBlocks;
    private final FileContentsTracker tracker;

    DocumentOutline(ScriptBlockLocator scriptBlocks, FileContentsTracker tracker) {
        this.scriptBlocks = scriptBlocks;
        this.tracker = tracker;
    }

    List<DocumentSymbol> symbols(DelugeFileType type, URI uri, String content) {
        if (content == null) {
            return List.of();
        }
        AppSymbolTable app = tracker.getAppSymbolTable(uri);
        Range whole = new Range(new Position(0, 0), endOf(content));
        List<ScriptBlock> blocks = scriptBlocks.blocks(type, uri, content);
        switch (type) {
            case FORM: {
                FormSymbol form = app != null ? formOf(app, uri) : null;
                if (form == null) {
                    return List.of();
                }
                List<DocumentSymbol> fields = new ArrayList<>();
                for (FieldSymbol field : form.getFields().values()) {
                    if (field.getDeclarationRange() != null) {
                        fields.add(symbol(field.getLinkName(), SymbolKind.Field, field.getDeclarationRange(),
                                field.getDeclarationRange(), field.getFieldType(), null));
                    }
                }
                fields.sort((a, b) -> compare(a.getRange().getStart(), b.getRange().getStart()));
                Range name = form.getDeclarationRange() != null ? form.getDeclarationRange() : new Range(new Position(0, 0), new Position(0, 0));
                return List.of(symbol(form.getLinkName(), SymbolKind.Class, whole, name, "form", fields));
            }
            case STANDALONE_FUNCTION: {
                UserFunctionSymbol fn = app != null ? functionOf(app, uri) : null;
                List<DocumentSymbol> variables = blocks.isEmpty() ? List.of() : variables(blocks.get(0), app);
                if (fn == null) {
                    return variables;
                }
                Range name = fn.getDeclarationRange() != null ? fn.getDeclarationRange() : new Range(new Position(0, 0), new Position(0, 0));
                return List.of(symbol(fn.getLinkName(), SymbolKind.Function, whole, name, "function", variables));
            }
            case WORKFLOW, CUSTOM_SCHEDULE, REPORT_WORKFLOW, BLUEPRINT_WORKFLOW, BATCH_WORKFLOW, CUSTOM_API: {
                List<DocumentSymbol> scripts = new ArrayList<>();
                String[] lines = content.split("\r?\n", -1);
                for (ScriptBlock block : blocks) {
                    Range range = new Range(new Position(block.startLine(), block.startCol()), block.end());
                    scripts.add(symbol(eventBefore(lines, block.startLine()), SymbolKind.Method, range,
                            new Range(range.getStart(), range.getStart()), "script", variables(block, app)));
                }
                Matcher m = FIRST_WORD.matcher(content);
                if (!m.find()) {
                    return scripts;
                }
                Position start = positionOf(content, m.start(1));
                Range name = new Range(start, new Position(start.getLine(), start.getCharacter() + m.group(1).length()));
                return List.of(symbol(m.group(1), SymbolKind.Event, whole, name, "workflow", scripts));
            }
            default: {
                List<DocumentSymbol> out = new ArrayList<>();
                for (ScriptBlock block : blocks) {
                    out.addAll(variables(block, app));
                }
                return out;
            }
        }
    }

    private static List<DocumentSymbol> variables(ScriptBlock block, AppSymbolTable app) {
        ScriptAnalysis analysis = ScriptAnalysis.of(block, app);
        List<DocumentSymbol> out = new ArrayList<>();
        for (Map.Entry<String, DeclaredVariable> e : analysis.declaredVariables().entrySet()) {
            Range declared = e.getValue().getDeclaredRange();
            if (declared == null || declared.getStart().equals(declared.getEnd())) {
                continue;
            }
            Range range = block.toFile(declared);
            String type = e.getValue().getDatatype() != null ? e.getValue().getDatatype().getValue() : null;
            out.add(symbol(e.getKey(), SymbolKind.Variable, range, range, type, null));
        }
        out.sort((a, b) -> compare(a.getRange().getStart(), b.getRange().getStart()));
        return out;
    }

    private static String eventBefore(String[] lines, int line) {
        for (int i = Math.min(line, lines.length - 1); i >= 0; i--) {
            Matcher m = EVENT_LINE.matcher(lines[i]);
            if (m.find()) {
                return m.group(1).replaceAll("\\s+", " ");
            }
        }
        return "script";
    }

    private static FormSymbol formOf(AppSymbolTable app, URI uri) {
        FormSymbol byUri = app.getFormByUri(uri);
        if (byUri != null) {
            return byUri;
        }
        for (FormSymbol form : app.getForms().values()) {
            if (sameFile(form.getSourceUri(), uri)) {
                return form;
            }
        }
        return null;
    }

    private static UserFunctionSymbol functionOf(AppSymbolTable app, URI uri) {
        for (UserFunctionSymbol fn : app.getUserFunctions().values()) {
            if (sameFile(fn.getSourceUri(), uri)) {
                return fn;
            }
        }
        return null;
    }

    private static boolean sameFile(URI a, URI b) {
        try {
            return a != null && b != null && new File(a).getAbsoluteFile().equals(new File(b).getAbsoluteFile());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static DocumentSymbol symbol(String name, SymbolKind kind, Range range, Range selection, String detail,
                                         List<DocumentSymbol> children) {
        DocumentSymbol symbol = new DocumentSymbol(name, kind, range, selection, detail);
        if (children != null) {
            symbol.setChildren(children);
        }
        return symbol;
    }

    private static int compare(Position a, Position b) {
        return a.getLine() != b.getLine() ? Integer.compare(a.getLine(), b.getLine()) : Integer.compare(a.getCharacter(), b.getCharacter());
    }

    private static Position endOf(String content) {
        return positionOf(content, content.length());
    }

    private static Position positionOf(String text, int offset) {
        int line = 0;
        int lineStart = 0;
        for (int i = 0; i < offset; i++) {
            if (text.charAt(i) == '\n') {
                line++;
                lineStart = i + 1;
            }
        }
        return new Position(line, offset - lineStart);
    }
}
