package com.zoho.deluge.langserver;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.Trees;
import org.eclipse.lsp4j.Position;

import com.zoho.deluge.langserver.document.TextPositions;
import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.page.DsHtmlValidation;
import com.zoho.deluge.langserver.v1.compiler.page.PageDsValidation;
import com.zoho.deluge.langserver.v1.compiler.page.ZmlValidation;
import com.zoho.deluge.langserver.v1.provider.script.ScriptBlock;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser;

final class ScriptBlockLocator {

    private static final Pattern FORM_ATTRIBUTE = Pattern.compile("(?im)^\\s*form\\s*=\\s*([A-Za-z_][A-Za-z0-9_]*)");

    private static final Pattern SCRIPT_OPENER = Pattern.compile("(?i)custom\\s+deluge\\s+script\\s*\\(");

    private final AppFileValidator appFileValidator;
    private final FileContentsTracker tracker;

    private final Map<URI, CachedParse> parses = new ConcurrentHashMap<>();

    private record CachedParse(DelugeFileType type, String content, AppFileValidator.ParseResult result) { }

    ScriptBlockLocator(AppFileValidator appFileValidator, FileContentsTracker tracker) {
        this.appFileValidator = appFileValidator;
        this.tracker = tracker;
    }

    void evict(URI uri) {
        parses.remove(uri);
    }

    List<ScriptBlock> blocks(DelugeFileType type, URI uri, String content) {
        if (content == null) {
            return List.of();
        }
        AppSymbolTable app = tracker.getAppSymbolTable(uri);
        switch (type) {
            case PAGE_DS:
                PageDsValidation.PageScript script = PageDsValidation.pageScript(content);
                return script != null ? List.of(pageScriptBlock(content, script)) : List.of();
            case DSHTML:
                return List.of(dshtmlBlock(uri, content, app));
            case ZML:
                return List.of(zmlBlock(uri, content, app));
            case STANDALONE_FUNCTION, DSCRIPT_ACTION:
                return List.of(wholeFileBlock(type, uri, content));
            default:
                List<ScriptBlock> out = new ArrayList<>();
                FormSymbol form = null;
                boolean formResolved = false;
                for (ParserRuleContext ctx : workflowNodes(type, uri, content)) {
                    if (!formResolved) {
                        form = formOf(type, uri, content, app);
                        formResolved = true;
                    }
                    ScriptBlock block = withContext(blockOf(content, ctx), uri, form);

                    if (out.isEmpty() || !out.get(out.size() - 1).contains(new Position(block.startLine(), block.startCol()))) {
                        out.add(block);
                    }
                }
                return out;
        }
    }

    ScriptBlock blockAt(DelugeFileType type, URI uri, String content, Position position) {
        if (content == null || position == null) {
            return null;
        }
        AppSymbolTable app = tracker.getAppSymbolTable(uri);
        return switch (type) {
            case STANDALONE_FUNCTION, DSCRIPT_ACTION -> wholeFileBlock(type, uri, content);
            case PAGE_DS -> {
                PageDsValidation.PageScript script = PageDsValidation.pageScript(content);
                yield script != null && position.getLine() >= script.startLine() && position.getLine() <= script.endLine()
                        ? pageScriptBlock(content, script) : null;
            }
            case DSHTML -> insideScriptlet(content, position) ? dshtmlBlock(uri, content, app) : null;
            case ZML -> insideScriptlet(content, position) ? zmlBlock(uri, content, app) : null;
            default -> workflowBlock(type, uri, content, position, app);
        };
    }

    private ScriptBlock wholeFileBlock(DelugeFileType type, URI uri, String content) {
        return switch (type) {
            case STANDALONE_FUNCTION -> ScriptBlock.whole(content, ScriptBlock.Rule.FUNCTION);
            case DSCRIPT_ACTION -> ScriptBlock.whole(content, ScriptBlock.Rule.STATEMENTS)
                    .withPageParameters(appFileValidator.dscriptActionPageParameters(uri));
            default -> ScriptBlock.whole(content, ScriptBlock.Rule.STATEMENTS);
        };
    }

    private static ScriptBlock pageScriptBlock(String content, PageDsValidation.PageScript script) {
        return ScriptBlock.whole(script.text(), ScriptBlock.Rule.STATEMENTS)
                .withPageParameters(PageDsValidation.declaredPageParameters(content));
    }

    private static ScriptBlock dshtmlBlock(URI uri, String content, AppSymbolTable app) {
        return ScriptBlock.whole(DsHtmlValidation.delugeView(content), ScriptBlock.Rule.STATEMENTS)
                .withPageParameters(app != null ? app.getPageParameters(
                        app.pageNameForFolder(DsHtmlValidation.pageNameFromUri(uri))) : null);
    }

    private static ScriptBlock zmlBlock(URI uri, String content, AppSymbolTable app) {
        return ScriptBlock.whole(ZmlValidation.delugeView(content), ScriptBlock.Rule.STATEMENTS)
                .withPageParameters(app != null ? app.getPageParameters(DsHtmlValidation.pageNameFromUri(uri)) : null);
    }

    private static boolean insideScriptlet(String content, Position position) {
        String normalized = content.replace("\r\n", "\n").replace("\r", "\n");
        int offset = TextPositions.getOffset(normalized, position);
        if (offset < 0) {
            return false;
        }
        int open = normalized.lastIndexOf("<%", Math.max(0, offset - 1));
        int close = normalized.lastIndexOf("%>", Math.max(0, offset - 1));
        return open >= 0 && open > close;
    }

    private ScriptBlock workflowBlock(DelugeFileType type, URI uri, String content, Position position, AppSymbolTable app) {
        int offset = TextPositions.getOffset(content, position);
        if (offset < 0) {
            return null;
        }
        ParserRuleContext best = null;
        for (ParserRuleContext ctx : workflowNodes(type, uri, content)) {
            if (offset >= ctx.getStart().getStartIndex() && offset <= ctx.getStop().getStopIndex() + 1
                    && (best == null || length(ctx) < length(best))) {
                best = ctx;
            }
        }
        ScriptBlock block = best != null ? blockOf(content, best) : scannedScriptBlock(content, offset);
        return block != null ? withContext(block, uri, formOf(type, uri, content, app)) : null;
    }

    private List<ParserRuleContext> workflowNodes(DelugeFileType type, URI uri, String content) {
        CachedParse cached = parses.get(uri);
        AppFileValidator.ParseResult parsed;
        if (cached != null && cached.type() == type && cached.content().equals(content)) {
            parsed = cached.result();
        } else {
            parsed = appFileValidator.parseGrammarFile(uri, type, content);
            if (parsed == null) {
                return List.of();
            }
            parses.put(uri, new CachedParse(type, content, parsed));
        }
        List<ParserRuleContext> out = new ArrayList<>();
        for (ParseTree node : Trees.findAllRuleNodes(parsed.tree, DelugeV1ApplicationParser.RULE_workflow)) {
            ParserRuleContext ctx = (ParserRuleContext) node;
            Token start = ctx.getStart();
            Token stop = ctx.getStop();
            if (start != null && stop != null && start.getStartIndex() >= 0 && stop.getStopIndex() >= start.getStartIndex()) {
                out.add(ctx);
            }
        }
        return out;
    }

    private static int length(ParserRuleContext ctx) {
        return ctx.getStop().getStopIndex() - ctx.getStart().getStartIndex();
    }

    private static ScriptBlock blockOf(String content, ParserRuleContext ctx) {
        Token start = ctx.getStart();
        return new ScriptBlock(content.substring(start.getStartIndex(), ctx.getStop().getStopIndex() + 1),
                start.getLine() - 1, start.getCharPositionInLine(), ScriptBlock.Rule.WORKFLOW, null, null, null);
    }

    private static ScriptBlock withContext(ScriptBlock block, URI uri, FormSymbol form) {
        block = block.withForm(form);
        if (isUnder(uri, CreatorApplicationDirectorySchema.WORKFLOWS_APPROVAL_DIR)) {

            block = block.withPredeclared(Map.of("approver", DataType.OBJECT));
        }
        return block;
    }

    static ScriptBlock scannedScriptBlock(String content, int offset) {
        Matcher m = SCRIPT_OPENER.matcher(content);
        while (m.find()) {
            int bodyStart = m.end();
            if (bodyStart > offset) {
                return null;
            }
            int bodyEnd = matchingClose(content, bodyStart);
            if (offset <= bodyEnd) {
                Position start = positionOf(content, bodyStart);
                return new ScriptBlock(content.substring(bodyStart, bodyEnd), start.getLine(), start.getCharacter(),
                        ScriptBlock.Rule.WORKFLOW, null, null, null);
            }
        }
        return null;
    }

    private static int matchingClose(String text, int from) {
        int depth = 1;
        char literal = 0;
        for (int i = from; i < text.length(); i++) {
            char c = text.charAt(i);
            char next = i + 1 < text.length() ? text.charAt(i + 1) : 0;
            if (literal != 0) {
                if (c == '\\') {
                    i++;
                } else if (c == literal) {
                    literal = 0;
                }
            } else if (c == '"' || c == '\'') {
                literal = c;
            } else if (c == '/' && next == '/') {
                int eol = text.indexOf('\n', i);
                i = eol < 0 ? text.length() : eol;
            } else if (c == '/' && next == '*') {
                int end = text.indexOf("*/", i + 2);
                i = end < 0 ? text.length() : end + 1;
            } else if (c == '(') {
                depth++;
            } else if (c == ')' && --depth == 0) {
                return i;
            }
        }
        return text.length();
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

    private static FormSymbol formOf(DelugeFileType type, URI uri, String content, AppSymbolTable app) {
        if (app == null) {
            return null;
        }
        if (type == DelugeFileType.FORM) {
            FormSymbol form = app.getFormByUri(uri);
            if (form != null) {
                return form;
            }
        }
        Matcher m = FORM_ATTRIBUTE.matcher(content);
        if (m.find() && app.getForm(m.group(1)) != null) {
            return app.getForm(m.group(1));
        }
        String path = uri.getPath();
        String components = CreatorApplicationDirectorySchema.segment(CreatorApplicationDirectorySchema.COMPONENTS_DIR);
        int at = path != null ? path.lastIndexOf(components) : -1;
        if (at < 0) {
            return null;
        }
        String rest = path.substring(at + components.length());
        int slash = rest.indexOf('/');
        return slash > 0 ? app.getForm(rest.substring(0, slash)) : null;
    }

    private static boolean isUnder(URI uri, String dir) {
        String path = uri.getPath();
        return path != null && path.contains(CreatorApplicationDirectorySchema.segment(dir));
    }
}
