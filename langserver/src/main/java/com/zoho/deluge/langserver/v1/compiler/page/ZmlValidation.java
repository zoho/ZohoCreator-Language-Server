package com.zoho.deluge.langserver.v1.compiler.page;

import com.zoho.deluge.langserver.v1.util.ScriptParsing;
import com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser;
import com.zoho.deluge.langserver.v1.compiler.PartialParse;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.langserver.v1.compiler.page.component.PanelValidation;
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
import java.util.ArrayList;
import java.util.List;

public final class ZmlValidation {

    private static final String EXPR_ASSIGN_PREFIX = "_E=";

    private static final class Body {
        final int startLine, startCol, endLine, endCol;
        Body(int startLine, int startCol, int endLine, int endCol) {
            this.startLine = startLine;
            this.startCol  = startCol;
            this.endLine   = endLine;
            this.endCol    = endCol;
        }
        boolean contains(Position p) {
            int line = p.getLine(), col = p.getCharacter();
            if (line <  startLine || line >  endLine) {
                return false;
            }
            if (line == startLine && col <  startCol) {
                return false;
            }
            if (line == endLine   && col >  endCol) {
                return false;
            }
            return true;
        }
    }

    private ZmlValidation() {}

    public static void validateZml(String content, URI documentURI,
                                    FileContentsTracker fileContentsTracker,
                                    List<Diagnostic> diagnostics) {
        String normalized = content.replace("\r\n", "\n").replace("\r", "\n");
        normalized = PageSnippetEnvelope.blank(normalized);
        String[] lines = normalized.split("\n", -1);

        int[] lineStarts = new int[lines.length];
        for (int i = 1; i < lines.length; i++) {
            lineStarts[i] = lineStarts[i - 1] + lines[i - 1].length() + 1;
        }

        DsHtmlValidation.checkUnclosedTags(normalized, lineStarts, diagnostics);

        String markupOnly = DsHtmlValidation.buildHtmlOnly(normalized);
        if (!markupOnly.trim().isEmpty()) {
            List<int[]> dynamicAttrRanges = findScriptletAttrRanges(normalized, lineStarts);
            List<Diagnostic> markupDiagnostics = new ArrayList<>();
            PanelValidation.validatePanel(markupOnly, markupDiagnostics, fileContentsTracker, documentURI);
            for (Diagnostic d : markupDiagnostics) {
                if (!rangeStartsInside(d.getRange().getStart(), dynamicAttrRanges)) {
                    diagnostics.add(d);
                }
            }
        }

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

    private static String buildUnifiedDelugeView(String content, int[] lineStarts,
                                                  List<Body> bodies) {
        int len = content.length();
        StringBuilder sb = new StringBuilder(len);
        int i = 0;
        while (i < len) {
            if (i + 1 < len && content.charAt(i) == '<' && content.charAt(i + 1) == '%') {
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

    private static int findScriptletClose(String content, int from) {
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
                    if (content.charAt(i) == '\\' && i + 1 < len) {
                        i++;
                    }
                    i++;
                }
                if (i < len) {
                    i++;
                }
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

                        analyser.setPageParameters(appTable.getPageParameters(
                                DsHtmlValidation.pageNameFromUri(documentURI)));
                    }
                }
            }
            PartialParse.analyse(syntaxErrors, semantic, () -> analyser.visit(tree));
            diagnostics.addAll(semantic);
        } catch (Exception ex) {
            Range range = new Range(new Position(0, 0), new Position(0, 1));
            Diagnostic diagnostic = new Diagnostic(range,
                    "Failed to parse zml: " + ex.getMessage());
            diagnostic.setSeverity(DiagnosticSeverity.Error);
            diagnostic.setCode(DiagnosticsCodeRegistry.MARKUP_PARSE_ERROR.code());
            diagnostics.add(diagnostic);
        }
    }

    private static void snapRangeToBodies(Range range, List<Body> bodies) {
        if (bodies.isEmpty()) {
            return;
        }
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
            if (b.contains(p)) {
                return p;
            }
        }

        Body bestBody = bodies.get(0);
        long bestDist = Long.MAX_VALUE;
        for (Body b : bodies) {
            long distStart = distance(p, b.startLine, b.startCol);
            long distEnd   = distance(p, b.endLine,   b.endCol);
            long d = Math.min(distStart, distEnd);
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

    private static List<int[]> findScriptletAttrRanges(String content, int[] lineStarts) {
        List<int[]> ranges = new ArrayList<>();
        int len = content.length();
        int i = 0;
        boolean insideScriptlet = false;
        while (i < len) {
            char c = content.charAt(i);

            if (!insideScriptlet && c == '<' && i + 1 < len && content.charAt(i + 1) == '%') {
                insideScriptlet = true;
                i += 2;
                continue;
            }
            if (insideScriptlet) {
                if (c == '%' && i + 1 < len && content.charAt(i + 1) == '>') {
                    insideScriptlet = false;
                    i += 2;
                    continue;
                }
                i++;
                continue;
            }
            if (c == '"' || c == '\'') {
                int valueStart = i + 1;
                int j = valueStart;
                boolean hasScriptlet = false;
                while (j < len && content.charAt(j) != c) {
                    if (j + 1 < len && content.charAt(j) == '<' && content.charAt(j + 1) == '%') {
                        hasScriptlet = true;
                        int closeIdx = content.indexOf("%>", j + 2);
                        if (closeIdx < 0) { j = len; break; }
                        j = closeIdx + 2;
                    } else {
                        j++;
                    }
                }
                if (hasScriptlet && j <= len) {
                    int[] s = offsetToLineCol(lineStarts, valueStart);
                    int[] e = offsetToLineCol(lineStarts, j);
                    ranges.add(new int[]{s[0], s[1], e[0], e[1]});
                }
                i = (j < len) ? j + 1 : len;
                continue;
            }
            i++;
        }
        return ranges;
    }

    private static boolean rangeStartsInside(Position p, List<int[]> ranges) {
        int line = p.getLine(), col = p.getCharacter();
        for (int[] r : ranges) {
            int sl = r[0], sc = r[1], el = r[2], ec = r[3];
            if (line <  sl || line >  el) {
                continue;
            }
            if (line == sl && col <  sc) {
                continue;
            }
            if (line == el && col >= ec) {
                continue;
            }
            return true;
        }
        return false;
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
}
