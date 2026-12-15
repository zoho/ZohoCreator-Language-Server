package com.zoho.deluge.langserver.v1.provider.script;

import java.util.ArrayDeque;
import java.util.Deque;

public final class ScriptText {

    private ScriptText() {
    }

    public static String criteriaOwner(String text, int offset) {
        Deque<int[]> open = new ArrayDeque<>();
        char literal = 0;
        int limit = Math.min(offset, text.length());
        for (int i = 0; i < limit; i++) {
            char c = text.charAt(i);
            char next = i + 1 < text.length() ? text.charAt(i + 1) : 0;
            if (literal != 0) {
                if (c == '\\') {
                    i++;
                } else if (c == literal || c == '\n') {
                    literal = 0;
                }
            } else if (c == '"' || c == '\'') {
                literal = c;
            } else if (c == '/' && next == '/') {
                int eol = text.indexOf('\n', i);
                i = eol < 0 || eol >= limit ? limit : eol;
            } else if (c == '/' && next == '*') {
                int end = text.indexOf("*/", i + 2);
                i = end < 0 || end >= limit ? limit : end + 1;
            } else if (c == '(' || c == '[' || c == '{') {
                open.push(new int[]{i, c});
            } else if ((c == ')' || c == ']' || c == '}') && !open.isEmpty()) {
                open.pop();
            } else if (c == ';') {
                open.clear();
            }
        }

        for (int[] bracket : open) {
            if (bracket[1] == '[') {
                return identifierBefore(text, bracket[0]);
            }
            if (bracket[1] == '{') {
                return null;
            }
        }
        return null;
    }

    private static final java.util.regex.Pattern CLIENT_TASK = java.util.regex.Pattern.compile(
            "(?is)^\\s*(?:show|hide|clear|enable|disable|focus)\\s+(?:[A-Za-z_][\\w.]*\\s*,\\s*)*[\\w.]*$");

    public static boolean inClientTask(String text, int offset) {
        int end = Math.min(offset, text.length());
        int start = end;
        while (start > 0 && ";{}".indexOf(text.charAt(start - 1)) < 0) {
            start--;
        }
        return CLIENT_TASK.matcher(text.substring(start, end)).matches();
    }

    public static String identifierBefore(String text, int end) {
        int stop = end;
        while (stop > 0 && Character.isWhitespace(text.charAt(stop - 1))) {
            stop--;
        }
        int start = stop;
        while (start > 0 && (Character.isLetterOrDigit(text.charAt(start - 1)) || text.charAt(start - 1) == '_')) {
            start--;
        }
        return start < stop && (start == 0 || text.charAt(start - 1) != '.') ? text.substring(start, stop) : null;
    }

    public static String prefixAt(String text, int offset) {
        int start = Math.min(offset, text.length());
        while (start > 0 && (Character.isLetterOrDigit(text.charAt(start - 1)) || text.charAt(start - 1) == '_')) {
            start--;
        }
        return text.substring(start, Math.min(offset, text.length()));
    }

    public static boolean isCallAt(String text, int end) {
        int i = end;
        while (i < text.length() && (text.charAt(i) == ' ' || text.charAt(i) == '\t')) {
            i++;
        }
        return i < text.length() && text.charAt(i) == '(';
    }
}
