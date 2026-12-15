package com.zoho.deluge.langserver.v1.provider.navigation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.document.TextPositions;

public final class NameOccurrenceScanner {

    private NameOccurrenceScanner() {
    }

    public record Word(String name, List<String> qualifiers, Range range) {

        public String qualifier() {
            return qualifiers.isEmpty() ? null : qualifiers.get(qualifiers.size() - 1);
        }
    }

    public static Word wordAt(String text, Position position) {
        if (text == null || position == null) {
            return null;
        }
        int offset = TextPositions.getOffset(text, position);
        if (offset < 0 || offset > text.length()) {
            return null;
        }
        int at = offset < text.length() && isIdent(text.charAt(offset)) ? offset
                : (offset > 0 && isIdent(text.charAt(offset - 1)) ? offset - 1 : -1);
        if (at < 0) {
            return null;
        }
        int start = at;
        while (start > 0 && isIdent(text.charAt(start - 1))) {
            start--;
        }
        int end = at;
        while (end < text.length() && isIdent(text.charAt(end))) {
            end++;
        }
        if (!isIdentStart(text.charAt(start))) {
            return null;
        }
        return new Word(text.substring(start, end), Collections.unmodifiableList(qualifiersBefore(text, start)),
                new Range(positionOf(text, start), positionOf(text, end)));
    }

    private static List<String> qualifiersBefore(String text, int start) {
        List<String> qualifiers = new ArrayList<>();
        int cursor = start;
        while (cursor > 1 && text.charAt(cursor - 1) == '.' && isIdent(text.charAt(cursor - 2))) {
            int qEnd = cursor - 1;
            int qStart = qEnd;
            while (qStart > 0 && isIdent(text.charAt(qStart - 1))) {
                qStart--;
            }
            qualifiers.add(0, text.substring(qStart, qEnd));
            cursor = qStart;
        }
        return qualifiers;
    }

    public static List<Range> find(String text, String name) {
        if (text == null || name == null || name.isEmpty()) {
            return Collections.emptyList();
        }
        List<Range> outside = scan(text, name, false, (s, e) -> true);
        return outside.isEmpty() ? scan(text, name, true, (s, e) -> true) : outside;
    }

    public static List<Range> findFunction(String text, String key) {
        if (text == null || key == null || key.isEmpty()) {
            return Collections.emptyList();
        }
        int dot = key.lastIndexOf('.');
        String name = key.substring(dot + 1);
        List<String> namespace = dot > 0 ? List.of(key.substring(0, dot).split("\\.")) : List.of();
        java.util.function.BiPredicate<Integer, Integer> qualified = (s, e) -> sameNamespace(qualifiersBefore(text, s), namespace);
        List<Range> calls = scan(text, name, false, (s, e) -> qualified.test(s, e) && isCall(text, e));
        if (!calls.isEmpty()) {
            return calls;
        }
        List<Range> outside = scan(text, name, false, qualified);
        return outside.isEmpty() ? scan(text, name, true, qualified) : outside;
    }

    private static boolean sameNamespace(List<String> qualifiers, List<String> namespace) {
        int from = !qualifiers.isEmpty() && "thisapp".equalsIgnoreCase(qualifiers.get(0)) ? 1 : 0;
        if (qualifiers.size() - from != namespace.size()) {
            return false;
        }
        for (int i = 0; i < namespace.size(); i++) {
            if (!qualifiers.get(from + i).equalsIgnoreCase(namespace.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isCall(String text, int end) {
        int i = end;
        while (i < text.length() && (text.charAt(i) == ' ' || text.charAt(i) == '\t')) {
            i++;
        }
        return i < text.length() && text.charAt(i) == '(';
    }

    private static List<Range> scan(String text, String name, boolean inLiterals,
                                    java.util.function.BiPredicate<Integer, Integer> accept) {
        List<Range> hits = new ArrayList<>();
        int n = text.length();
        int line = 0;
        int col = 0;
        char literal = 0;
        boolean lineComment = false;
        boolean blockComment = false;
        int i = 0;
        while (i < n) {
            char c = text.charAt(i);
            if (c == '\n') {
                line++;
                col = 0;
                lineComment = false;
                literal = 0;
                i++;
                continue;
            }
            if (lineComment) {
                i++;
                col++;
                continue;
            }
            if (blockComment) {
                if (c == '*' && i + 1 < n && text.charAt(i + 1) == '/') {
                    blockComment = false;
                    i += 2;
                    col += 2;
                } else {
                    i++;
                    col++;
                }
                continue;
            }
            if (literal == 0 && c == '/' && i + 1 < n && text.charAt(i + 1) == '/') {
                lineComment = true;
                i += 2;
                col += 2;
                continue;
            }
            if (literal == 0 && c == '/' && i + 1 < n && text.charAt(i + 1) == '*') {
                blockComment = true;
                i += 2;
                col += 2;
                continue;
            }
            if (literal != 0) {
                if (c == '\\' && i + 1 < n && text.charAt(i + 1) != '\n') {
                    i += 2;
                    col += 2;
                    continue;
                }
                if (c == literal) {
                    literal = 0;
                    i++;
                    col++;
                    continue;
                }
                if (!inLiterals || !isIdentStart(c) || (i > 0 && isIdent(text.charAt(i - 1)))) {
                    i++;
                    col++;
                    continue;
                }
            } else if (c == '"' || c == '\'') {
                literal = c;
                i++;
                col++;
                continue;
            }
            if (isIdentStart(c) && (i == 0 || !isIdent(text.charAt(i - 1)))) {
                int j = i;
                while (j < n && isIdent(text.charAt(j))) {
                    j++;
                }
                if (j - i == name.length() && text.regionMatches(true, i, name, 0, name.length()) && accept.test(i, j)) {
                    hits.add(new Range(new Position(line, col), new Position(line, col + (j - i))));
                }
                col += j - i;
                i = j;
                continue;
            }
            i++;
            col++;
        }
        return hits;
    }

    private static Position positionOf(String text, int offset) {
        int line = 0;
        int lineStart = 0;
        for (int i = 0; i < offset && i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                line++;
                lineStart = i + 1;
            }
        }
        return new Position(line, offset - lineStart);
    }

    private static boolean isIdent(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    private static boolean isIdentStart(char c) {
        return Character.isLetter(c) || c == '_';
    }
}
