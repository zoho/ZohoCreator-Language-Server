package com.zoho.deluge.langserver.v1.compiler.page;

import com.zoho.deluge.langserver.v1.util.ScriptParsing;
import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser;
import com.zoho.deluge.langserver.v1.compiler.PartialParse;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeErrorListener;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeSyntaxError;
import org.antlr.v4.runtime.tree.ParseTree;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class DsHtmlValidation {

    private static final String EXPR_ASSIGN_PREFIX = "_E=";

    static final class Body {
        final int startLine, startCol, endLine, endCol;
        Body(int startLine, int startCol, int endLine, int endCol) {
            this.startLine = startLine;
            this.startCol  = startCol;
            this.endLine   = endLine;
            this.endCol    = endCol;
        }
        boolean contains(Position p) {
            int line = p.getLine(), col = p.getCharacter();
            if (line <  startLine || line >  endLine) { return false; }
            if (line == startLine && col <  startCol)  { return false; }
            if (line == endLine   && col >  endCol)    { return false; }
            return true;
        }
    }

    private static final Set<String> VOID_ELEMENTS = new HashSet<>(Arrays.asList(
            "area", "base", "br", "col", "embed", "hr", "img", "input", "link",
            "meta", "param", "source", "track", "wbr"
    ));

    private static final Set<String> OPTIONAL_CLOSE_ELEMENTS = new HashSet<>(Arrays.asList(
            "p", "li", "dt", "dd", "option", "optgroup"
    ));

    private static final Set<String> RAW_TEXT_ELEMENTS = new HashSet<>(Arrays.asList(
            "script", "style"
    ));

    private static final Set<String> KNOWN_HTML_ELEMENTS = new HashSet<>(Arrays.asList(

            "a", "abbr", "address", "area", "article", "aside", "audio",
            "b", "base", "bdi", "bdo", "blockquote", "body", "br", "button",
            "canvas", "caption", "cite", "code", "col", "colgroup",
            "data", "datalist", "dd", "del", "details", "dfn", "dialog", "div", "dl", "dt",
            "em", "embed",
            "fieldset", "figcaption", "figure", "footer", "form",
            "h1", "h2", "h3", "h4", "h5", "h6", "head", "header", "hgroup", "hr", "html",
            "i", "iframe", "img", "input", "ins",
            "kbd",
            "label", "legend", "li", "link",
            "main", "map", "mark", "menu", "meta", "meter",
            "nav", "noscript",
            "object", "ol", "optgroup", "option", "output",
            "p", "picture", "pre", "progress",
            "q",
            "rb", "rp", "rt", "rtc", "ruby",
            "s", "samp", "script", "search", "section", "select", "slot", "small", "source", "span",
            "strong", "style", "sub", "summary", "sup",
            "table", "tbody", "td", "template", "textarea", "tfoot", "th", "thead",
            "time", "title", "tr", "track",
            "u", "ul",
            "var", "video",
            "wbr",

            "svg",
            "animate", "animatemotion", "animatetransform",
            "circle", "clippath",
            "defs", "desc",
            "ellipse",
            "feblend", "fecolormatrix", "fecomponenttransfer", "fecomposite",
            "feconvolvematrix", "fediffuselighting", "fedisplacementmap", "fedistantlight",
            "fedropshadow", "feflood", "fefunca", "fefuncb", "fefuncg", "fefuncr",
            "fegaussianblur", "feimage", "femerge", "femergenode", "femorphology",
            "feoffset", "fepointlight", "fespecularlighting", "fespotlight", "fetile", "feturbulence",
            "filter", "foreignobject",
            "g",
            "image",
            "line", "lineargradient",
            "marker", "mask", "metadata", "mpath",
            "path", "pattern", "polygon", "polyline",
            "radialgradient", "rect",
            "set", "stop", "switch", "symbol",
            "text", "textpath", "tspan",
            "use",
            "view"
    ));

    private DsHtmlValidation() {}

    public static void validateDsHtml(String content, URI documentURI,
                                      FileContentsTracker fileContentsTracker,
                                      List<Diagnostic> diagnostics) {

        String normalized = content.replace("\r\n", "\n").replace("\r", "\n");
        normalized = PageSnippetEnvelope.blank(normalized);
        String[] lines = normalized.split("\n", -1);

        int[] lineStarts = new int[lines.length];
        for (int i = 1; i < lines.length; i++) {
            lineStarts[i] = lineStarts[i - 1] + lines[i - 1].length() + 1;
        }

        checkUnclosedTags(normalized, lineStarts, diagnostics);

        String htmlOnly = buildHtmlOnly(normalized);
        validateHtmlStructure(htmlOnly, normalized, lineStarts, diagnostics);

        List<Body> bodies = new ArrayList<>();
        String delugeOnly = buildUnifiedDelugeView(normalized, lineStarts, bodies);
        if (delugeOnly.trim().isEmpty()) {
            return;
        }

        List<Diagnostic> scriptDiagnostics = new ArrayList<>();
        validateUnifiedScript(delugeOnly, documentURI, fileContentsTracker, scriptDiagnostics);
        for (Diagnostic d : scriptDiagnostics) {
            snapRangeToBodies(d.getRange(), bodies);
            diagnostics.add(d);
        }
    }

    static String buildHtmlOnly(String content) {
        int len = content.length();
        StringBuilder sb = new StringBuilder(len);
        int i = 0;
        while (i < len) {
            if (i < len - 1 && content.charAt(i) == '<' && content.charAt(i + 1) == '%') {
                int closeIdx = content.indexOf("%>", i);
                int end = (closeIdx == -1) ? len : closeIdx + 2;
                while (i < end) {
                    char c = content.charAt(i++);
                    sb.append(c == '\n' ? '\n' : ' ');
                }
            } else {
                sb.append(content.charAt(i++));
            }
        }
        return sb.toString();
    }

    private static void validateHtmlStructure(String htmlOnly, String raw, int[] lineStarts,
                                              List<Diagnostic> diagnostics) {
        int len = htmlOnly.length();
        int i = 0;
        Deque<int[]> stack = new ArrayDeque<>();

        while (i < len) {
            if (htmlOnly.charAt(i) != '<') {
                i++;
                continue;
            }
            int tagStart = i;
            i++;
            if (i >= len) {
                break;
            }

            char next = htmlOnly.charAt(i);

            if (next == '!' && i + 2 < len
                    && htmlOnly.charAt(i + 1) == '-' && htmlOnly.charAt(i + 2) == '-') {
                int end = htmlOnly.indexOf("-->", i + 3);
                i = (end == -1) ? len : end + 3;
                continue;
            }

            if (next == '!') {
                while (i < len && htmlOnly.charAt(i) != '>') {
                    i++;
                }
                if (i < len) {
                    i++;
                }
                continue;
            }

            boolean isClose = (next == '/');
            if (isClose) {
                i++;
            }

            int nameStart = i;
            while (i < len && isTagNameChar(htmlOnly.charAt(i))) {
                i++;
            }
            if (i == nameStart) {
                continue;
            }
            int nameEnd = i;
            String tagName = htmlOnly.substring(nameStart, nameEnd).toLowerCase();

            boolean selfClosing = false;
            while (i < len) {
                char c = htmlOnly.charAt(i);
                if (c == '>') {
                    break;
                }
                if ((c == '"' || c == '\'') && !opensAttributeValue(raw, i)) {
                    i++;
                    continue;
                }
                if (c == '"') {
                    i++;
                    while (i < len && htmlOnly.charAt(i) != '"') {
                        i++;
                    }
                } else if (c == '\'') {
                    i++;
                    while (i < len && htmlOnly.charAt(i) != '\'') {
                        i++;
                    }
                } else if (c == '/' && i + 1 < len && htmlOnly.charAt(i + 1) == '>') {
                    selfClosing = true;
                }
                i++;
            }
            if (i < len) {
                i++;
            }

            if (VOID_ELEMENTS.contains(tagName) || selfClosing) {
                continue;
            }

            if (RAW_TEXT_ELEMENTS.contains(tagName) && !isClose) {
                if ("script".equals(tagName)) {
                    int[] pos = offsetToLineCol(lineStarts, tagStart);
                    addHtmlDiagnostic(pos[0], pos[1], pos[1] + "<script>".length(),
                            "<script> tags are not supported in dshtml files", DiagnosticsCodeRegistry.DSHTML_SCRIPT_TAG_UNSUPPORTED.code(), diagnostics);

                    diagnostics.get(diagnostics.size() - 1).setSeverity(DiagnosticSeverity.Warning);
                }
                String closeTag = "</" + tagName;
                int closeIdx = htmlOnly.toLowerCase().indexOf(closeTag, i);
                if (closeIdx != -1) {
                    int afterClose = htmlOnly.indexOf('>', closeIdx);
                    i = (afterClose == -1) ? len : afterClose + 1;
                } else {
                    i = len;
                }
                continue;
            }

            if (OPTIONAL_CLOSE_ELEMENTS.contains(tagName)) {
                continue;
            }

            if (!KNOWN_HTML_ELEMENTS.contains(tagName)) {
                int[] pos = offsetToLineCol(lineStarts, tagStart);
                String label = (isClose ? "</" : "<") + tagName + ">";
                addHtmlDiagnostic(pos[0], pos[1], pos[1] + label.length(),
                        "Unknown HTML element '" + label + "'", DiagnosticsCodeRegistry.DSHTML_UNKNOWN_ELEMENT.code(), diagnostics);
                continue;
            }

            int[] pos = offsetToLineCol(lineStarts, tagStart);

            if (isClose) {
                if (stack.isEmpty()) {
                    addHtmlDiagnostic(pos[0], pos[1], pos[1] + tagName.length() + 3,
                            "Unexpected closing tag '</" + tagName + ">' — no matching open tag",
                            DiagnosticsCodeRegistry.DSHTML_TAG_MISMATCH.code(), diagnostics);
                } else {
                    int[] top = stack.peek();
                    String topName = htmlOnly.substring(top[2], top[3]).toLowerCase();
                    if (topName.equals(tagName)) {
                        stack.pop();
                    } else {
                        addHtmlDiagnostic(pos[0], pos[1], pos[1] + tagName.length() + 3,
                                "Mismatched closing tag '</" + tagName + ">' — expected '</" + topName + ">'",
                                DiagnosticsCodeRegistry.DSHTML_TAG_MISMATCH.code(), diagnostics);
                    }
                }
            } else {
                stack.push(new int[]{pos[0], pos[1], nameStart, nameEnd});
            }
        }

        while (!stack.isEmpty()) {
            int[] entry = stack.pop();
            String name = htmlOnly.substring(entry[2], entry[3]).toLowerCase();
            addHtmlDiagnostic(entry[0], entry[1], entry[1] + name.length() + 2,
                    "Unclosed HTML tag '<" + name + ">'", DiagnosticsCodeRegistry.DSHTML_UNCLOSED_TAG.code(), diagnostics);
        }
    }

    private static boolean opensAttributeValue(String raw, int quoteIdx) {
        int k = quoteIdx - 1;
        while (k >= 0 && Character.isWhitespace(raw.charAt(k))) {
            k--;
        }
        return k >= 0 && raw.charAt(k) == '=';
    }

    private static boolean isTagNameChar(char c) {
        return Character.isLetterOrDigit(c) || c == '-' || c == ':';
    }

    private static void addHtmlDiagnostic(int line, int startCol, int endCol,
                                          String message, String code,
                                          List<Diagnostic> diagnostics) {
        Range range = new Range(new Position(line, startCol), new Position(line, endCol));
        Diagnostic d = new Diagnostic(range, message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(code);
        diagnostics.add(d);
    }

    public static String delugeView(String content) {
        String normalized = content.replace("\r\n", "\n").replace("\r", "\n");
        normalized = PageSnippetEnvelope.blank(normalized);
        String[] lines = normalized.split("\n", -1);
        int[] lineStarts = new int[lines.length];
        for (int i = 1; i < lines.length; i++) {
            lineStarts[i] = lineStarts[i - 1] + lines[i - 1].length() + 1;
        }
        return buildUnifiedDelugeView(normalized, lineStarts, new ArrayList<>());
    }

    static String buildUnifiedDelugeView(String content, int[] lineStarts, List<Body> bodies) {
        int len = content.length();
        StringBuilder sb = new StringBuilder(len);
        int i = 0;
        while (i < len) {
            if (i + 1 < len && content.charAt(i) == '<' && content.charAt(i + 1) == '%'
                    && isAfterLineComment(content, i)) {

                int closeIdx = findScriptletClose(content, i + 2);
                int end = closeIdx < 0 ? len : closeIdx + 2;
                while (i < end) {
                    sb.append(content.charAt(i++) == '\n' ? '\n' : ' ');
                }
            } else if (i + 1 < len && content.charAt(i) == '<' && content.charAt(i + 1) == '%') {
                boolean isExpr = (i + 2 < len && content.charAt(i + 2) == '=');
                int markerLen = isExpr ? 3 : 2;
                int bodyStart = i + markerLen;
                int closeIdx  = findScriptletClose(content, bodyStart);
                int bodyEnd   = (closeIdx < 0) ? len : closeIdx;

                if (bodyEnd > bodyStart) {
                    int[] s = offsetToLineCol(lineStarts, bodyStart);
                    int[] e = offsetToLineCol(lineStarts, bodyEnd);
                    bodies.add(new Body(s[0], s[1], e[0], e[1]));
                }

                sb.append(isExpr ? EXPR_ASSIGN_PREFIX : "  ");
                i = bodyStart;

                while (i < bodyEnd) {
                    sb.append(content.charAt(i++));
                }

                if (closeIdx >= 0) {
                    sb.append(isExpr ? "; " : "  ");
                    i = closeIdx + 2;
                }
            } else {
                char c = content.charAt(i++);
                sb.append(c == '\n' ? '\n' : ' ');
            }
        }
        return sb.toString();
    }

    private static boolean isAfterLineComment(String content, int offset) {
        int lineStart = content.lastIndexOf('\n', offset - 1) + 1;
        return content.substring(lineStart, offset).stripLeading().startsWith("//");
    }

    static int findScriptletClose(String content, int from) {
        int len = content.length();
        int i = from;
        while (i < len - 1) {
            char c = content.charAt(i);
            if (c == '/' && content.charAt(i + 1) == '/') {

                while (i < len && content.charAt(i) != '\n') { i++; }
            } else if (c == '"' || c == '\'') {
                char quote = c;
                i++;
                while (i < len && content.charAt(i) != quote) {
                    if (content.charAt(i) == '\\' && i + 1 < len) { i++; }
                    i++;
                }
                if (i < len) { i++; }
            } else if (c == '%' && content.charAt(i + 1) == '>') {
                return i;
            } else {
                i++;
            }
        }
        return -1;
    }

    private static void validateUnifiedScript(String script, URI documentURI,
                                              FileContentsTracker fileContentsTracker,
                                              List<Diagnostic> diagnostics) {
        try {
            ScriptParsing.Parsed<DelugeV1Parser.StatementsContext> parsed =
                    ScriptParsing.parse(script, DelugeV1Parser::statements);
            DelugeV1Parser parser = parsed.parser();
            ParseTree tree = parsed.tree();

            List<DelugeSyntaxError> syntaxErrors =
                    ((DelugeErrorListener) parser.getErrorListeners().get(0)).getSyntaxError();
            for (DelugeSyntaxError error : syntaxErrors) {
                int startLine = error.getStartLine() - 1;
                int startCol  = error.getStartPositionInLine();
                int endLine   = error.getEndLine() - 1;
                int endCol    = error.getEndPositionInLine();
                Range range = new Range(
                        new Position(startLine, startCol),
                        new Position(endLine,   endCol));
                Diagnostic diagnostic = new Diagnostic(range, error.getMessage());
                diagnostic.setSeverity(DiagnosticSeverity.Error);
                diagnostic.setCode(DiagnosticsCodeRegistry.SYNTAX_ERROR.code());
                diagnostic.setSource(error.getErrorReference().getReferenceLink());
                diagnostics.add(diagnostic);
            }

            List<Diagnostic> semantic = new ArrayList<>();
            DelugeScriptAnalyser analyser = new DelugeScriptAnalyser(semantic);

            analyser.setWorkflowType(WorkflowType.PAGE_SNIPPET);
            if (documentURI != null) {
                analyser.setDocumentURI(documentURI);
            }
            if (documentURI != null && fileContentsTracker != null) {
                var symTable = fileContentsTracker.getSymbolTable();
                if (symTable != null && symTable.isLoaded()) {
                    var appTable = symTable.getAppForDocument(documentURI);
                    if (appTable != null) {
                        analyser.setAppSymbolTable(appTable);
                        String pageName = appTable.pageNameForFolder(pageNameFromUri(documentURI));
                        appTable.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.PAGE_PARAMETERS, documentURI, pageName);
                        analyser.setPageParameters(appTable.getPageParameters(pageName));
                    }
                }
            }
            PartialParse.analyse(syntaxErrors, semantic, () -> analyser.visit(tree));
            diagnostics.addAll(semantic);
        } catch (Exception ex) {
            Range range = new Range(new Position(0, 0), new Position(0, 1));
            Diagnostic diagnostic = new Diagnostic(range,
                    "Failed to parse dshtml: " + ex.getMessage());
            diagnostic.setSeverity(DiagnosticSeverity.Error);
            diagnostic.setCode(DiagnosticsCodeRegistry.MARKUP_PARSE_ERROR.code());
            diagnostics.add(diagnostic);
        }
    }

    static void snapRangeToBodies(Range range, List<Body> bodies) {
        if (bodies.isEmpty()) { return; }
        Position newStart = snapPosition(range.getStart(), bodies, false);
        Position newEnd   = snapPosition(range.getEnd(),   bodies, true);
        if (newEnd.getLine() < newStart.getLine()
                || (newEnd.getLine() == newStart.getLine()
                    && newEnd.getCharacter() < newStart.getCharacter())) {
            newEnd = new Position(newStart.getLine(), newStart.getCharacter());
        }
        range.setStart(newStart);
        range.setEnd(newEnd);
    }

    private static Position snapPosition(Position p, List<Body> bodies, boolean isEnd) {
        for (Body b : bodies) {
            if (b.contains(p)) { return p; }
        }
        Body bestBody = bodies.get(0);
        long bestDist = Long.MAX_VALUE;
        for (Body b : bodies) {
            long d = Math.min(distance(p, b.startLine, b.startCol),
                              distance(p, b.endLine,   b.endCol));
            if (d <= bestDist) {
                bestDist = d;
                bestBody = b;
            }
        }
        long dStart = distance(p, bestBody.startLine, bestBody.startCol);
        long dEnd   = distance(p, bestBody.endLine,   bestBody.endCol);
        if (isEnd) {
            return (dEnd <= dStart)
                    ? new Position(bestBody.endLine,   bestBody.endCol)
                    : new Position(bestBody.startLine, bestBody.startCol);
        }
        return (dStart <= dEnd)
                ? new Position(bestBody.startLine, bestBody.startCol)
                : new Position(bestBody.endLine,   bestBody.endCol);
    }

    private static long distance(Position p, int line, int col) {
        long lineDelta = Math.abs((long) p.getLine() - line);
        long colDelta  = Math.abs((long) p.getCharacter() - col);
        return lineDelta * 100000L + colDelta;
    }

    static void checkUnclosedTags(String content, int[] lineStarts,
                                          List<Diagnostic> diagnostics) {
        int i = 0;
        int len = content.length();
        while (i < len - 1) {
            if (content.charAt(i) == '<' && content.charAt(i + 1) == '%') {
                int closeIdx = content.indexOf("%>", i + 2);
                if (closeIdx == -1) {
                    int[] pos = offsetToLineCol(lineStarts, i);
                    Range range = new Range(
                            new Position(pos[0], pos[1]),
                            new Position(pos[0], pos[1] + 2));
                    Diagnostic diagnostic = new Diagnostic(range,
                            "Unclosed scriptlet tag '<%' — missing closing '%>'");
                    diagnostic.setSeverity(DiagnosticSeverity.Error);
                    diagnostic.setCode(DiagnosticsCodeRegistry.MARKUP_PARSE_ERROR.code());
                    diagnostics.add(diagnostic);
                    break;
                }
                i = closeIdx + 2;
            } else {
                i++;
            }
        }
    }

    private static int[] offsetToLineCol(int[] lineStarts, int offset) {
        int lo = 0, hi = lineStarts.length - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (lineStarts[mid] <= offset) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return new int[]{lo, offset - lineStarts[lo]};
    }

    public static String pageNameFromUri(java.net.URI uri) {
        if (uri == null) { return null; }
        String path = uri.getPath();
        if (path == null) { return null; }
        String pagesSegment = CreatorApplicationDirectorySchema.segment(CreatorApplicationDirectorySchema.PAGES_DIR);
        int pagesIdx = path.lastIndexOf(pagesSegment);
        if (pagesIdx >= 0) {
            String afterPages = path.substring(pagesIdx + pagesSegment.length());
            int slash = afterPages.indexOf('/');
            if (slash > 0) {
                return afterPages.substring(0, slash);
            }
        }

        int lastSlash = path.lastIndexOf('/');
        if (lastSlash <= 0) { return null; }
        String parent = path.substring(0, lastSlash);
        int parentSlash = parent.lastIndexOf('/');
        return parent.substring(parentSlash + 1);
    }

    static String functionNameFromUri(java.net.URI uri) {
        if (uri == null) { return null; }
        String path = uri.getPath();
        if (path == null) { return null; }
        int lastSlash = path.lastIndexOf('/');
        String fileName = path.substring(lastSlash + 1);
        if (fileName.toLowerCase().endsWith(CreatorApplicationDirectorySchema.DSHTML_EXTENSION)) {
            return fileName.substring(0, fileName.length() - 7);
        }
        return null;
    }
}
