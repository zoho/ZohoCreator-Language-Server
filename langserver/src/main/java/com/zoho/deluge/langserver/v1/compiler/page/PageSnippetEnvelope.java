package com.zoho.deluge.langserver.v1.compiler.page;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PageSnippetEnvelope {

    private static final Pattern HEADER =
            Pattern.compile("\\s*htmlpage\\s+[^\\n]*\\n\\s*content[ \\t]*(?:\\n|$)");
    private static final Pattern FULL_OPEN = Pattern.compile("<%\\s*\\{\\s*%>");
    private static final Pattern FULL_CLOSE = Pattern.compile("<%\\s*\\}\\s*%>\\s*$");
    private static final Pattern COMPACT_OPEN = Pattern.compile("<%\\s*(\\{)");
    private static final Pattern COMPACT_CLOSE = Pattern.compile("(\\})\\s*%>\\s*$");

    private PageSnippetEnvelope() {
    }

    public static String blank(String normalized) {
        if (normalized == null) {
            return null;
        }
        Matcher header = HEADER.matcher(normalized);
        if (!header.lookingAt()) {
            return normalized;
        }
        StringBuilder out = new StringBuilder(normalized);
        blankRange(out, 0, header.end());

        int bodyStart = header.end();
        while (bodyStart < out.length() && Character.isWhitespace(out.charAt(bodyStart))) {
            bodyStart++;
        }
        String body = normalized.substring(bodyStart);
        Matcher fullOpen = FULL_OPEN.matcher(body);
        if (fullOpen.lookingAt()) {
            blankRange(out, bodyStart, bodyStart + fullOpen.end());
            Matcher fullClose = FULL_CLOSE.matcher(body);
            if (fullClose.find() && fullClose.start() >= fullOpen.end()) {
                blankRange(out, bodyStart + fullClose.start(), bodyStart + fullClose.end());
            }
            return out.toString();
        }
        Matcher compactOpen = COMPACT_OPEN.matcher(body);
        if (compactOpen.lookingAt()) {
            blankRange(out, bodyStart + compactOpen.start(1), bodyStart + compactOpen.end(1));
            Matcher compactClose = COMPACT_CLOSE.matcher(body);
            if (compactClose.find() && compactClose.start() >= compactOpen.end()) {
                blankRange(out, bodyStart + compactClose.start(1), bodyStart + compactClose.end(1));
            }
        }
        return out.toString();
    }

    private static void blankRange(StringBuilder sb, int from, int to) {
        for (int i = from; i < to && i < sb.length(); i++) {
            if (sb.charAt(i) != '\n') {
                sb.setCharAt(i, ' ');
            }
        }
    }
}
