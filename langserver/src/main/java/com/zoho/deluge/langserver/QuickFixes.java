package com.zoho.deluge.langserver;

import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.lsp4j.CodeAction;
import org.eclipse.lsp4j.CodeActionKind;
import org.eclipse.lsp4j.CreateFile;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;
import org.eclipse.lsp4j.ResourceOperation;
import org.eclipse.lsp4j.TextDocumentEdit;
import org.eclipse.lsp4j.TextEdit;
import org.eclipse.lsp4j.VersionedTextDocumentIdentifier;
import org.eclipse.lsp4j.WorkspaceEdit;
import org.eclipse.lsp4j.jsonrpc.messages.Either;

import com.zoho.deluge.langserver.document.TextPositions;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable;
import com.zoho.deluge.langserver.v1.provider.script.ScriptAnalysis;

final class QuickFixes {

    private static final Pattern UNKNOWN = Pattern.compile(
            "^(Field|Form|Function|Variable|Parameter) '([^']+)' (?:does not exist|is not defined|not found)(?: in form '([^']+)')?");
    private static final String MISSING_SEMICOLON = "Expecting ';'";
    private static final int MAX_SUGGESTIONS = 3;

    private QuickFixes() {
    }

    static List<CodeAction> actions(URI uri, String content, List<Diagnostic> diagnostics, AppSymbolTable app,
                                    BiFunction<URI, Position, ScriptAnalysis> scriptAt, boolean createFile) {
        List<CodeAction> out = new ArrayList<>();
        if (content == null || diagnostics == null) {
            return out;
        }
        for (Diagnostic d : diagnostics) {
            String message = d.getMessage();
            if (message == null) {
                continue;
            }
            if (message.startsWith(MISSING_SEMICOLON)) {
                Position at = semicolonAt(content, d);
                out.add(fix("Add ';'", d, uri, new TextEdit(new Range(at, at), ";"), true));
                continue;
            }
            Matcher m = UNKNOWN.matcher(message);
            if (!m.find()) {
                continue;
            }
            String noun = m.group(1);
            String name = m.group(2);
            String leaf = name.substring(name.lastIndexOf('.') + 1);
            Range nameRange = nameIn(content, d.getRange(), leaf);
            Collection<String> candidates = candidates(noun, name, m.group(3), d, uri, app, scriptAt);
            boolean first = true;
            for (String suggestion : closest(leaf, candidates)) {
                if (nameRange != null) {
                    out.add(fix("Change to '" + suggestion + "'", d, uri, new TextEdit(nameRange, suggestion), first));
                    first = false;
                }
            }
            if ("Function".equals(noun) && createFile && app != null && app.getUserFunction(name) == null) {
                CodeAction create = createFunction(uri, name, d);
                if (create != null) {
                    out.add(create);
                }
            }
        }
        return out;
    }

    private static Collection<String> candidates(String noun, String name, String formName, Diagnostic d, URI uri,
                                                 AppSymbolTable app, BiFunction<URI, Position, ScriptAnalysis> scriptAt) {
        Set<String> out = new LinkedHashSet<>();
        switch (noun) {
            case "Field": {
                FormSymbol form = formName != null && app != null ? app.getForm(formName) : null;
                if (form == null) {
                    ScriptAnalysis script = scriptAt.apply(uri, d.getRange().getStart());
                    form = script != null ? script.block().form() : null;
                }
                if (form != null) {
                    form.getFields().values().forEach(f -> out.add(f.getLinkName()));
                }
                break;
            }
            case "Form":
                if (app != null) {
                    app.getForms().values().forEach(f -> out.add(f.getLinkName()));
                }
                break;
            case "Function": {
                if (app == null) {
                    break;
                }
                int dot = name.lastIndexOf('.');
                String ns = dot > 0 ? name.substring(0, dot) : null;
                for (UserFunctionSymbol fn : app.getUserFunctions().values()) {
                    String key = fn.getLinkName();
                    int kd = key.lastIndexOf('.');
                    String keyNs = kd > 0 ? key.substring(0, kd) : null;
                    if (ns == null ? keyNs == null : ns.equalsIgnoreCase(keyNs)) {
                        out.add(key.substring(kd + 1));
                    }
                }
                break;
            }
            default: {
                ScriptAnalysis script = scriptAt.apply(uri, d.getRange().getStart());
                if (script != null) {
                    out.addAll(script.declaredVariables().keySet());
                    out.addAll(script.functionParameters().keySet());
                }
                break;
            }
        }
        return out;
    }

    static List<String> closest(String name, Collection<String> candidates) {
        String lower = name.toLowerCase(Locale.ROOT);
        int limit = Math.max(1, name.length() / 3);
        List<Map.Entry<String, Integer>> scored = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String c : candidates) {
            String cl = c.toLowerCase(Locale.ROOT);
            if (cl.equals(lower) || !seen.add(cl)) {
                continue;
            }
            int distance = distance(lower, cl);
            if (distance <= limit) {
                scored.add(Map.entry(c, distance));
            }
        }
        scored.sort(Comparator.comparingInt((Map.Entry<String, Integer> e) -> e.getValue()).thenComparing(Map.Entry::getKey));
        List<String> out = new ArrayList<>();
        for (int i = 0; i < scored.size() && i < MAX_SUGGESTIONS; i++) {
            out.add(scored.get(i).getKey());
        }
        return out;
    }

    private static int distance(String a, String b) {
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            d[i][0] = i;
        }
        for (int j = 0; j <= b.length(); j++) {
            d[0][j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
                }
            }
        }
        return d[a.length()][b.length()];
    }

    private static Range nameIn(String content, Range range, String name) {
        int start = TextPositions.getOffset(content, range.getStart());
        int end = TextPositions.getOffset(content, range.getEnd());
        if (start < 0) {
            return null;
        }
        end = end < start ? Math.min(content.length(), start + name.length()) : Math.min(content.length(), Math.max(end, start + name.length()));
        String text = content.substring(start, end).toLowerCase(Locale.ROOT);
        String lower = name.toLowerCase(Locale.ROOT);
        for (int at = text.indexOf(lower); at >= 0; at = text.indexOf(lower, at + 1)) {
            int s = start + at;
            int e = s + name.length();
            boolean wordStart = s == 0 || !isIdent(content.charAt(s - 1));
            boolean wordEnd = e >= content.length() || !isIdent(content.charAt(e));
            if (wordStart && wordEnd) {
                return new Range(positionOf(content, s), positionOf(content, e));
            }
        }
        return null;
    }

    private static Position semicolonAt(String content, Diagnostic d) {
        String[] lines = content.split("\n", -1);
        int line = Math.min(d.getRange().getStart().getLine(), lines.length - 1);
        while (line > 0 && codeOf(lines[line]).isBlank()) {
            line--;
        }
        String code = codeOf(lines[line]);
        int end = code.length();
        while (end > 0 && Character.isWhitespace(code.charAt(end - 1))) {
            end--;
        }
        return new Position(line, end);
    }

    private static String codeOf(String line) {
        String l = line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;
        char literal = 0;
        for (int i = 0; i < l.length(); i++) {
            char c = l.charAt(i);
            if (literal != 0) {
                if (c == '\\') {
                    i++;
                } else if (c == literal) {
                    literal = 0;
                }
            } else if (c == '"' || c == '\'') {
                literal = c;
            } else if (c == '/' && i + 1 < l.length() && l.charAt(i + 1) == '/') {
                return l.substring(0, i);
            }
        }
        return l;
    }

    private static CodeAction createFunction(URI uri, String name, Diagnostic d) {
        String root = WorkspaceSymbolTable.deriveAppRootPathFromPath(uri);
        if (root == null || !name.matches("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?")) {
            return null;
        }
        String leaf = name.substring(name.lastIndexOf('.') + 1);
        File file = new File(new File(root, CreatorApplicationDirectorySchema.LIBRARY_FUNCTIONS_DIR), leaf + CreatorApplicationDirectorySchema.DS_EXTENSION);
        if (file.exists()) {
            return null;
        }
        String target = file.toPath().toUri().toString();
        List<Either<TextDocumentEdit, ResourceOperation>> changes = new ArrayList<>();
        changes.add(Either.forRight(new CreateFile(target)));
        changes.add(Either.forLeft(new TextDocumentEdit(new VersionedTextDocumentIdentifier(target, null),
                List.of(new TextEdit(new Range(new Position(0, 0), new Position(0, 0)), "void " + name + "()\n{\n}\n")))));
        CodeAction action = new CodeAction("Create function '" + name + "'");
        action.setKind(CodeActionKind.QuickFix);
        action.setDiagnostics(List.of(d));
        action.setEdit(new WorkspaceEdit(changes));
        return action;
    }

    private static CodeAction fix(String title, Diagnostic d, URI uri, TextEdit edit, boolean preferred) {
        CodeAction action = new CodeAction(title);
        action.setKind(CodeActionKind.QuickFix);
        action.setDiagnostics(List.of(d));
        action.setEdit(new WorkspaceEdit(Map.of(uri.toString(), List.of(edit))));
        action.setIsPreferred(preferred);
        return action;
    }

    private static boolean isIdent(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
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
