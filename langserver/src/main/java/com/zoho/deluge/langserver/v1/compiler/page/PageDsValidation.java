package com.zoho.deluge.langserver.v1.compiler.page;

import com.zoho.deluge.langserver.v1.util.ScriptParsing;
import com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser;
import com.zoho.deluge.langserver.v1.compiler.PartialParse;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import com.zoho.deluge.langserver.v1.compiler.CriteriaValidator;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.io.StringReader;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.validator.ExpressionValidator;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeErrorListener;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeSyntaxError;
import org.antlr.v4.runtime.tree.ParseTree;
import javax.xml.parsers.SAXParser;
import com.zoho.deluge.langserver.util.SecureXml;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.Locator;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;
import com.zoho.deluge.langserver.util.FileContentsTracker;

public final class PageDsValidation {

    private static final int MAX_LINK_NAME_LENGTH    = 50;
    private static final int MAX_DISPLAY_NAME_LENGTH = 255;

    private static final Pattern VALID_LINK_NAME =
            Pattern.compile("^[a-zA-Z]([a-zA-Z0-9_]*[a-zA-Z0-9])?$");

    private static final String ZML_ROOT  = "zml";
    private static final String FILE_ELEM = "file";

    private static final Pattern FILE_INCLUDE_PATTERN =
            Pattern.compile("<file\\s+name:[^\\s/>]+\\s*/>");

    private static final Pattern FILE_INCLUDE_REF_PATTERN =
            Pattern.compile("<file\\s+name:([^\\s/>]+)\\s*/>");

    private static final Pattern FILE_TAG_PATTERN =
            Pattern.compile("<file(?=[\\s/>])[^>]*>");

    private static final Pattern HTMLPAGE_FUNC =
            Pattern.compile("\\bhtmlpage\\s+(\\w+)\\s*\\(([^)]*?)\\)", Pattern.CASE_INSENSITIVE);

    private static final Pattern DSP_FILE_ONLY =
            Pattern.compile("<dsp\\b([^>]*)>\\s*<file\\s+name:([^\\s/>]+)\\s*/>\\s*</dsp>");

    private static final Pattern SCRIPT_FILE_REF =
            Pattern.compile("\\s*<file\\s+name:([^\\s/>]+)\\s*/>\\s*");

    private static final Pattern PAGE_VAR_REF =
            Pattern.compile("\\$\\{([a-zA-Z_][a-zA-Z0-9_]*)\\}");

    private PageDsValidation() {}

    public static String extractPageLinkName(String content) {
        if (content == null) { return null; }
        String normalized = content.replace("\r\n", "\n").replace("\r", "\n");
        String[] lines = normalized.split("\n", -1);
        for (String line : lines) {
            if (line.trim().startsWith("<page")) {
                String linkname = extractAttrValue(line, "linkname");
                return (linkname != null && !linkname.trim().isEmpty()) ? linkname.trim() : null;
            }
        }
        return null;
    }

    public static String extractPageParameters(String content) {
        if (content == null) { return null; }
        String normalized = content.replace("\r\n", "\n").replace("\r", "\n");
        for (String line : normalized.split("\n", -1)) {
            if (line.trim().startsWith("<page")) {
                return extractAttrValue(line, "parameters");
            }
        }
        return null;
    }

    public static void validatePageDs(String content, Path pageFile, URI documentURI,
                                       FileContentsTracker fileContentsTracker,
                                       AppSymbolTable appSymbolTable,
                                       List<Diagnostic> diagnostics) {
        String normalized = content.replace("\r\n", "\n").replace("\r", "\n");
        String[] lines = normalized.split("\n", -1);

        String linkname = validatePageHeader(lines, diagnostics);

        if (linkname != null && !linkname.trim().isEmpty() && documentURI != null && fileContentsTracker != null) {
            fileContentsTracker.getSymbolTable().setPageName(documentURI, linkname.trim());
        }

        if (linkname != null && !linkname.trim().isEmpty()
                && documentURI != null && fileContentsTracker != null
                && fileContentsTracker.isWorkspaceLoaded() && appSymbolTable != null) {
            String name = linkname.trim();

            int pageLineIdx = 0;
            int valCol = 0;
            for (int i = 0; i < lines.length; i++) {
                if (lines[i].trim().startsWith("<page")) {
                    pageLineIdx = i;
                    int linknamePos = lines[i].indexOf("linkname");
                    if (linknamePos >= 0) {
                        int v = lines[i].indexOf(name, linknamePos);
                        valCol = v >= 0 ? v : linknamePos;
                    }
                    break;
                }
            }

            appSymbolTable.recordPageReference(documentURI, name);
            appSymbolTable.recordFormReference(documentURI, name);
            appSymbolTable.recordViewReference(documentURI, null, name);
            URI existingPageUri = appSymbolTable.getPageUri(name);
            URI existingFormUri = appSymbolTable.getFormUri(name);
            boolean conflictsWithView = fileContentsTracker.getSymbolTable().viewExistsInApp(name, documentURI);
            if (existingPageUri != null && !documentURI.equals(existingPageUri)) {
                addDiagnostic(pageLineIdx, valCol, valCol + name.length(),
                        "Page '" + name + "' already exists in the application", DiagnosticsCodeRegistry.PAGE_ALREADY_EXISTS.code(), diagnostics);
            } else if (existingFormUri != null) {
                addDiagnostic(pageLineIdx, valCol, valCol + name.length(),
                        "Page '" + name + "' conflicts with existing form '" + name + "' in the application",
                        DiagnosticsCodeRegistry.PAGE_ALREADY_EXISTS.code(), diagnostics);
            } else if (conflictsWithView) {
                addDiagnostic(pageLineIdx, valCol, valCol + name.length(),
                        "Page '" + name + "' conflicts with existing view '" + name + "' in the application",
                        DiagnosticsCodeRegistry.PAGE_ALREADY_EXISTS.code(), diagnostics);
            }
        }

        java.util.Map<String, DataType> pageParams = null;
        String pageParamLine = findPageLine(lines);
        if (pageParamLine != null) {
            pageParams = parsePageParameters(extractAttrValue(pageParamLine, "parameters"));
        }
        if (linkname != null && !linkname.trim().isEmpty() && appSymbolTable != null && pageParams != null) {
            appSymbolTable.setPageParameters(linkname.trim(), pageParams);
        }

        validateZmlContent(lines, pageFile, documentURI, appSymbolTable, linkname, diagnostics);
        validatePageScript(lines, pageFile, documentURI, appSymbolTable, pageParams, diagnostics);
    }

    private static void validatePageScript(String[] lines, Path pageFile, URI documentURI, AppSymbolTable appSymbolTable,
                                           java.util.Map<String, DataType> pageParams,
                                           List<Diagnostic> diagnostics) {
        PageScript script = pageScript(lines);
        if (script == null || script.text().trim().isEmpty()) {
            return;
        }

        Matcher scriptRef = SCRIPT_FILE_REF.matcher(script.text());
        if (scriptRef.matches()) {
            validateScriptFileRef(lines, script, scriptRef.group(1), pageFile, diagnostics);
            return;
        }
        int startLine = script.startLine();

        try {
            ScriptParsing.Parsed<DelugeV1Parser.StatementsContext> parsed =
                    ScriptParsing.parse(script.text(), DelugeV1Parser::statements);
            DelugeV1Parser parser = parsed.parser();
            ParseTree tree = parsed.tree();
            List<DelugeSyntaxError> syntaxErrors =
                    ((DelugeErrorListener) parser.getErrorListeners().get(0)).getSyntaxError();
            for (DelugeSyntaxError error : syntaxErrors) {
                Diagnostic diagnostic = new Diagnostic(new Range(
                        new Position(error.getStartLine() - 1, error.getStartPositionInLine()),
                        new Position(error.getEndLine() - 1, error.getEndPositionInLine())),
                        error.getMessage());
                diagnostic.setSeverity(DiagnosticSeverity.Error);
                diagnostic.setCode(DiagnosticsCodeRegistry.SYNTAX_ERROR.code());
                diagnostic.setSource(error.getErrorReference().getReferenceLink());
                diagnostics.add(diagnostic);
            }
            List<Diagnostic> semantic = new ArrayList<>();
            DelugeScriptAnalyser analyser = new DelugeScriptAnalyser(semantic);

            analyser.setWorkflowType(WorkflowType.PAGE_SCRIPT);
            if (documentURI != null) {
                analyser.setDocumentURI(documentURI);
            }
            if (appSymbolTable != null) {
                analyser.setAppSymbolTable(appSymbolTable);
            }
            if (pageParams != null) {
                analyser.setPageParameters(pageParams);
            }
            PartialParse.analyse(syntaxErrors, semantic, () -> analyser.visit(tree));
            diagnostics.addAll(semantic);
        } catch (Exception ex) {
            addDiagnostic(startLine, 0, lines[startLine].length(),
                    "Failed to parse page script: " + ex.getMessage(),
                    DiagnosticsCodeRegistry.ZML_PARSE_ERROR.code(), diagnostics);
        }
    }

    private static void validateScriptFileRef(String[] lines, PageScript script, String fileName,
                                              Path pageFile, List<Diagnostic> diagnostics) {
        Path pageDir = pageFile != null ? pageFile.getParent() : null;
        if (pageDir == null) {
            return;
        }
        Path scriptDir = pageDir.resolve(CreatorApplicationDirectorySchema.DSCRIPT_SCRIPT_SUBDIR);
        Path scriptFile = SecureXml.resolveWithin(scriptDir, fileName);
        if (scriptFile != null && Files.exists(scriptFile)) {
            return;
        }
        for (int i = script.startLine(); i <= script.endLine(); i++) {
            Matcher m = FILE_INCLUDE_PATTERN.matcher(lines[i]);
            if (m.find()) {
                addDiagnostic(i, m.start(), m.end(),
                        "Referenced on-load script '" + fileName + "' does not exist at '"
                                + (scriptFile != null ? scriptFile : scriptDir.resolve(fileName)).toAbsolutePath() + "'",
                        DiagnosticsCodeRegistry.PAGE_COMPONENT_NOT_FOUND.code(), diagnostics);
                return;
            }
        }
    }

    public record PageScript(String text, int startLine, int endLine) { }

    public static PageScript pageScript(String content) {
        PageScript script = content != null ? pageScript(lines(content)) : null;
        return script != null && SCRIPT_FILE_REF.matcher(script.text()).matches() ? null : script;
    }

    private static String[] lines(String content) {
        return content.replace("\r\n", "\n").replace("\r", "\n").split("\n", -1);
    }

    private static PageScript pageScript(String[] lines) {
        String openTag = "<script>";
        String closeTag = "</script>";
        int startLine = -1;
        int endLine = -1;
        for (int i = 0; i < lines.length; i++) {
            if (startLine < 0 && lines[i].contains(openTag)) {
                startLine = i;
            }
            if (startLine >= 0 && lines[i].contains(closeTag)) {
                endLine = i;
                break;
            }
        }
        if (startLine < 0 || endLine < 0) {
            return null;
        }

        StringBuilder script = new StringBuilder();
        for (int i = 0; i <= endLine; i++) {
            String line = i < startLine ? "" : lines[i];
            if (i == startLine) {
                int bodyStart = line.indexOf(openTag) + openTag.length();
                line = " ".repeat(bodyStart) + line.substring(bodyStart);
            }
            if (i == endLine) {
                int closeAt = line.indexOf(closeTag, i == startLine ? line.indexOf(openTag) : 0);
                line = closeAt >= 0 ? line.substring(0, closeAt) : line;
            }
            script.append(line).append('\n');
        }
        return new PageScript(script.toString(), startLine, endLine);
    }

    public static java.util.Map<String, DataType> declaredPageParameters(String content) {
        String pageLine = content != null ? findPageLine(lines(content)) : null;
        return pageLine != null ? parsePageParameters(extractAttrValue(pageLine, "parameters")) : null;
    }

    private static String validatePageHeader(String[] lines, List<Diagnostic> diagnostics) {
        int pageLineIdx = -1;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].trim().startsWith("<page")) {
                pageLineIdx = i;
                break;
            }
        }
        if (pageLineIdx < 0) {
            addDiagnostic(0, 0, 1,
                    "Missing <page linkname=\"...\" displayname=\"...\"/> header",
                    DiagnosticsCodeRegistry.PAGE_HEADER_MISSING.code(), diagnostics);
            return null;
        }
        String pageLine = lines[pageLineIdx];

        String linkname    = extractAttrValue(pageLine, "linkname");
        int    linknameCol = pageLine.indexOf("linkname");
        if (linkname == null || linkname.trim().isEmpty()) {
            int col = linknameCol < 0 ? 0 : linknameCol;
            addDiagnostic(pageLineIdx, col, col + 8,
                    "Page link name must not be empty", DiagnosticsCodeRegistry.PAGE_LINK_NAME_EMPTY.code(), diagnostics);
        } else {

            String raw    = linkname.trim();
            int    valCol = pageLine.indexOf(linkname, Math.max(0, linknameCol));
            if (!VALID_LINK_NAME.matcher(raw).matches()) {
                addDiagnostic(pageLineIdx, valCol, valCol + raw.length(),
                        "Page link name '" + raw + "' is invalid. "
                                + "It must start with a letter and contain only letters, digits, or underscores.",
                        DiagnosticsCodeRegistry.PAGE_LINK_NAME_INVALID.code(), diagnostics);
            }
            if (raw.length() > MAX_LINK_NAME_LENGTH) {
                addDiagnostic(pageLineIdx, valCol, valCol + raw.length(),
                        "Page link name must not exceed " + MAX_LINK_NAME_LENGTH + " characters",
                        DiagnosticsCodeRegistry.PAGE_LINK_NAME_TOO_LONG.code(), diagnostics);
            }
        }

        String displayname    = extractAttrValue(pageLine, "displayname");
        int    displaynameCol = pageLine.indexOf("displayname");
        if (displayname == null || displayname.trim().isEmpty()) {
            int col = displaynameCol < 0 ? 0 : displaynameCol;
            addDiagnostic(pageLineIdx, col, col + 11,
                    "Page display name must not be empty", DiagnosticsCodeRegistry.PAGE_DISPLAY_NAME_EMPTY.code(), diagnostics);
        } else if (displayname.trim().length() > MAX_DISPLAY_NAME_LENGTH) {
            int valCol = pageLine.indexOf(displayname, Math.max(0, displaynameCol));
            addDiagnostic(pageLineIdx, valCol, valCol + displayname.length(),
                    "Page display name must not exceed " + MAX_DISPLAY_NAME_LENGTH + " characters",
                    DiagnosticsCodeRegistry.PAGE_DISPLAY_NAME_TOO_LONG.code(), diagnostics);
        }

        return linkname;
    }

    private static void validateZmlContent(String[] lines, Path pageFile, URI documentURI,
                                            AppSymbolTable appSymbolTable, String pageLinkName,
                                            List<Diagnostic> diagnostics) {

        int contentStartLine = -1;
        int contentEndLine   = -1;
        for (int i = 0; i < lines.length; i++) {
            String t = lines[i].trim();
            if ("<content>".equals(t) && contentStartLine < 0) {
                contentStartLine = i;
            } else if ("</content>".equals(t)) {
                contentEndLine = i;
                break;
            }
        }
        if (contentStartLine < 0) {
            addDiagnostic(0, 0, 1, "Missing <content> block", DiagnosticsCodeRegistry.PAGE_CONTENT_MISSING.code(), diagnostics);
            return;
        }
        if (contentEndLine < 0) {
            addDiagnostic(contentStartLine, 0, lines[contentStartLine].length(),
                    "Unclosed <content> — missing </content>", DiagnosticsCodeRegistry.PAGE_CONTENT_UNCLOSED.code(), diagnostics);
            return;
        }

        int zmlFirstLine = contentStartLine + 1;
        StringBuilder sb = new StringBuilder();
        for (int i = zmlFirstLine; i < contentEndLine; i++) {
            sb.append(lines[i]).append('\n');
        }
        String zmlRaw = sb.toString();
        if (zmlRaw.trim().isEmpty()) {
            addDiagnostic(contentStartLine, 0, lines[contentStartLine].length(),
                    "Empty <content> block — expected <zml> element", DiagnosticsCodeRegistry.PAGE_CONTENT_EMPTY.code(), diagnostics);
            return;
        }

        validateCdataOnNewLine(lines, zmlFirstLine, contentEndLine, diagnostics);

        validateIncludeSyntax(zmlRaw, zmlFirstLine, diagnostics);

        if (pageFile != null) {
            validateFileIncludes(zmlRaw, zmlFirstLine, pageFile, diagnostics);
            validateDspIdsUniqueAcrossPages(lines, zmlFirstLine, contentEndLine, pageFile, diagnostics);
        }

        String parseable = FILE_INCLUDE_PATTERN.matcher(zmlRaw).replaceAll("<file/>");

        try {
            SAXParser parser = SecureXml.newSaxParser(false);
            String[] zmlLines = zmlRaw.split("\n", -1);
            ZmlHandler handler = new ZmlHandler(zmlFirstLine, diagnostics, appSymbolTable, documentURI, pageLinkName, zmlLines);
            handler.snippetBodies = fileOnlyDspBodies(zmlRaw, pageFile);
            parser.parse(new InputSource(new StringReader(parseable)), handler);
        } catch (SAXParseException e) {
            int fileLine = Math.max(0, e.getLineNumber() - 1) + zmlFirstLine;
            int col      = Math.max(0, e.getColumnNumber() - 1);
            addDiagnostic(fileLine, col, col + 1,
                    "ZML XML error: " + e.getMessage(), DiagnosticsCodeRegistry.ZML_PARSE_ERROR.code(), diagnostics);
        } catch (Exception e) {
            addDiagnostic(contentStartLine, 0, 1,
                    "Failed to parse ZML content: " + e.getMessage(), DiagnosticsCodeRegistry.ZML_PARSE_ERROR.code(), diagnostics);
        }
    }

    private static final Pattern BARE_ID_ATTR =
            Pattern.compile("(?<![\\w-])id\\s*=\\s*['\"]([^'\"]+)['\"]");

    private static Map<String, String> fileOnlyDspBodies(String zmlRaw, Path pageFile) {
        Path pageDir = pageFile != null ? pageFile.getParent() : null;
        if (pageDir == null) {
            return Map.of();
        }
        Path contentDir = pageDir.resolve(CreatorApplicationDirectorySchema.PAGE_CONTENT_DIR);
        Map<String, String> bodies = new java.util.HashMap<>();
        Matcher m = DSP_FILE_ONLY.matcher(zmlRaw);
        while (m.find()) {
            Matcher idAttr = BARE_ID_ATTR.matcher(m.group(1));
            String id = idAttr.find() ? idAttr.group(1) : null;
            Path snippetFile = SecureXml.resolveWithin(contentDir, m.group(2));
            if (id == null || snippetFile == null || !Files.isRegularFile(snippetFile)) {
                continue;
            }
            try {
                bodies.put(id, Files.readString(snippetFile));
            } catch (java.io.IOException | java.io.UncheckedIOException e) {

            }
        }
        return bodies;
    }

    private static void validateCdataOnNewLine(String[] lines, int zmlFirstLine,
                                                int contentEndLine, List<Diagnostic> diagnostics) {
        String marker = "<![CDATA[";
        for (int i = zmlFirstLine; i < contentEndLine; i++) {
            String line = lines[i];
            int from = 0;
            while (true) {
                int idx = line.indexOf(marker, from);
                if (idx < 0) {
                    break;
                }
                String before = line.substring(0, idx);
                if (!before.trim().isEmpty()) {
                    addDiagnostic(i, idx, idx + marker.length(),
                            "<![CDATA[ must start on a new line — insert a line break before it",
                            DiagnosticsCodeRegistry.ZML_CDATA_NOT_ON_NEW_LINE.code(), diagnostics);
                }
                from = idx + marker.length();
            }
        }
    }

    private static void validateIncludeSyntax(String zmlRaw, int zmlFirstLine,
                                              List<Diagnostic> diagnostics) {
        String[] zmlLines = zmlRaw.split("\n", -1);
        for (int i = 0; i < zmlLines.length; i++) {
            Matcher m = FILE_TAG_PATTERN.matcher(zmlLines[i]);
            while (m.find()) {
                if (FILE_INCLUDE_PATTERN.matcher(m.group()).matches()) {
                    continue;
                }
                addDiagnostic(zmlFirstLine + i, m.start(), m.end(),
                        "Invalid file include '" + m.group() + "' — use <file name:FileName/> with the file name "
                                + "relative to the page folder, e.g. <file name:Header.ds/>",
                        DiagnosticsCodeRegistry.ZML_FILE_INCLUDE_INVALID.code(), diagnostics);
            }
        }
    }

    private static void validateFileIncludes(String zmlRaw, int zmlFirstLine,
                                              Path pageFile, List<Diagnostic> diagnostics) {
        Path pagesDir = pageFile.getParent();
        if (pagesDir == null) {
            return;
        }

        Path componentDir = pagesDir.resolve(CreatorApplicationDirectorySchema.PAGE_CONTENT_DIR);

        String[] zmlLines = zmlRaw.split("\n", -1);
        for (int i = 0; i < zmlLines.length; i++) {
            Matcher m = FILE_INCLUDE_REF_PATTERN.matcher(zmlLines[i]);
            while (m.find()) {
                String fileName = m.group(1);
                Path componentFile = SecureXml.resolveWithin(componentDir, fileName);
                if (componentFile == null || !Files.exists(componentFile)) {
                    int fileLine = zmlFirstLine + i;
                    int col      = m.start();
                    addDiagnostic(fileLine, col, col + m.group().length(),
                            "Referenced component '" + fileName + "' does not exist at '"
                                    + (componentFile != null ? componentFile : componentDir.resolve(fileName)).toAbsolutePath() + "'",
                            DiagnosticsCodeRegistry.PAGE_COMPONENT_NOT_FOUND.code(), diagnostics);
                }
            }
        }
    }

    private static final Set<String> VALID_AGGREGATES = new HashSet<>(Arrays.asList(
            "sum", "min", "max", "median", "avg", "count", "distinctcount"));

    private static final java.util.regex.Pattern DSP_ID_ATTR =
            java.util.regex.Pattern.compile("<dsp\\s[^>]*?\\bid\\s*=\\s*['\"]([^'\"]+)['\"]");

    private static void validateDspIdsUniqueAcrossPages(String[] lines, int from, int to, Path pageFile,
                                                        List<Diagnostic> diagnostics) {
        Map<String, String> otherPages = null;
        for (int i = from; i < to; i++) {
            java.util.regex.Matcher m = DSP_ID_ATTR.matcher(lines[i]);
            while (m.find()) {
                if (otherPages == null) {
                    otherPages = dspIdsOfOtherPages(pageFile);
                }
                String otherPage = otherPages.get(m.group(1));
                if (otherPage != null) {
                    addDiagnostic(i, m.start(1), m.end(1),
                            "dsp id '" + m.group(1) + "' is also used on page '" + otherPage
                                    + "'; each dsp id (htmlpage name) must be unique in the application",
                            DiagnosticsCodeRegistry.PAGE_DSP_ID_CLASH.code(), diagnostics);
                }
            }
        }
    }

    static Map<String, String> dspIdsOfOtherPages(Path pageFile) {
        Path pagesDir = pageFile.getParent();
        while (pagesDir != null && pagesDir.getFileName() != null
                && !"pages".equalsIgnoreCase(pagesDir.getFileName().toString())) {
            pagesDir = pagesDir.getParent();
        }
        if (pagesDir == null || pagesDir.getFileName() == null || !java.nio.file.Files.isDirectory(pagesDir)) {
            return Map.of();
        }
        String ownPage = pagesDir.relativize(pageFile).getName(0).toString().replaceFirst("\\.(ds|zml)$", "");
        Map<String, String> ids = new java.util.HashMap<>();
        try (java.util.stream.Stream<Path> files = java.nio.file.Files.walk(pagesDir, 3)) {
            for (Path file : (Iterable<Path>) files::iterator) {

                String fileName = file.toString();
                if (!(fileName.endsWith(".ds") || fileName.endsWith(".zml")) || file.equals(pageFile)) {
                    continue;
                }
                String page = pagesDir.relativize(file).getName(0).toString().replaceFirst("\\.(ds|zml)$", "");
                if (page.equals(ownPage)) {
                    continue;
                }
                java.util.regex.Matcher m = DSP_ID_ATTR.matcher(java.nio.file.Files.readString(file));
                while (m.find()) {
                    ids.putIfAbsent(m.group(1), page);
                }
            }
        } catch (java.io.IOException | java.io.UncheckedIOException e) {
            return Map.of();
        }
        return ids;
    }

    private static final class ZmlHandler extends DefaultHandler {

        private final int zmlFirstLine;
        private final List<Diagnostic> diagnostics;
        private final AppSymbolTable appSymbolTable;
        private final URI documentURI;
        private final String pageLinkName;

        Map<String, String> snippetBodies = Map.of();

        private final Set<String> pageVarNames;

        private final String[] zmlLines;
        private Locator locator;

        private static final class Frame {
            final String name;
            final int line;
            final int col;
            final Set<String> seenChildren = new HashSet<>();
            String dspId = null;
            StringBuilder charContent = null;
            Frame(String name, int line, int col) {
                this.name = name; this.line = line; this.col = col;
            }
        }

        private final Deque<Frame> stack = new ArrayDeque<>();
        private boolean rootSeen = false;

        ZmlHandler(int zmlFirstLine, List<Diagnostic> diagnostics, AppSymbolTable appSymbolTable,
                   URI documentURI, String pageLinkName, String[] zmlLines) {
            this.zmlFirstLine   = zmlFirstLine;
            this.diagnostics    = diagnostics;
            this.appSymbolTable = appSymbolTable;
            this.documentURI    = documentURI;
            this.pageLinkName   = pageLinkName;
            this.zmlLines       = zmlLines;
            if (appSymbolTable != null && pageLinkName != null && documentURI != null) {
                appSymbolTable.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.PAGE_PARAMETERS, documentURI, pageLinkName);
            }

            Set<String> declared = (appSymbolTable != null && pageLinkName != null)
                    ? appSymbolTable.getPageParameters(pageLinkName).keySet() : null;
            if (declared != null) {
                this.pageVarNames = com.zoho.deluge.langserver.v1.compiler.application.symboltable.LinkNameMap.newSet();
                this.pageVarNames.addAll(declared);
            } else {
                this.pageVarNames = null;
            }
        }

        @Override
        public void setDocumentLocator(Locator locator) {
            this.locator = locator;
        }

        private int[] findAttrPos(int locFileLine, String attrName) {
            Pattern p = Pattern.compile(
                    Pattern.quote(attrName) + "\\s*=\\s*[\"']([^\"']*)[\"']");
            for (int fileIdx = locFileLine; fileIdx >= zmlFirstLine; fileIdx--) {
                int zmlIdx = fileIdx - zmlFirstLine;
                if (zmlIdx < 0 || zmlIdx >= zmlLines.length) { break; }
                Matcher m = p.matcher(zmlLines[zmlIdx]);
                if (m.find()) {
                    return new int[]{fileIdx, m.start(1), m.end(1)};
                }

                if (zmlLines[zmlIdx].contains("<")) { break; }
            }
            return null;
        }

        private int[] findAttrNamePos(int locFileLine, String attrName) {
            Pattern p = Pattern.compile(
                    "(?<![\\w-])" + Pattern.quote(attrName) + "\\s*=");
            for (int fileIdx = locFileLine; fileIdx >= zmlFirstLine; fileIdx--) {
                int zmlIdx = fileIdx - zmlFirstLine;
                if (zmlIdx < 0 || zmlIdx >= zmlLines.length) { break; }
                Matcher m = p.matcher(zmlLines[zmlIdx]);
                if (m.find()) {
                    return new int[]{fileIdx, m.start(), m.start() + attrName.length()};
                }
                if (zmlLines[zmlIdx].contains("<")) { break; }
            }
            return null;
        }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attrs) {
            int line = locLine();
            int col  = locCol();

            if (FILE_ELEM.equals(qName)) {
                Frame parentFrame = stack.peek();
                if (parentFrame != null) {
                    parentFrame.seenChildren.add(qName);
                }
                stack.push(new Frame(qName, line, col));
                return;
            }

            Frame parent = stack.peek();
            PageDsSchema.ElementDef parentDef = (parent == null) ? null : PageDsSchema.get(parent.name);

            if (parent == null) {
                if (!ZML_ROOT.equals(qName)) {
                    addError(line, col,
                            "Expected root element <zml>, found <" + qName + ">", DiagnosticsCodeRegistry.ZML_ROOT_INVALID.code());
                } else {
                    rootSeen = true;
                }
            } else {
                if (parentDef != null && !parentDef.openChildren
                        && !parentDef.allowedChildren.contains(qName)) {
                    String expected = parentDef.allowedChildren.isEmpty()
                            ? "no children allowed"
                            : "expected one of: " + PageDsSchema.sortedList(parentDef.allowedChildren);
                    addError(line, col,
                            "<" + qName + "> is not allowed inside <" + parent.name + ">; "
                                    + expected, DiagnosticsCodeRegistry.ZML_ELEMENT_NOT_ALLOWED.code());
                }
                parent.seenChildren.add(qName);
            }

            PageDsSchema.ElementDef def = PageDsSchema.get(qName);
            if (def != null) {

                for (PageDsSchema.AttrDef a : def.attrs.values()) {
                    if (a.required && attrs.getValue(a.name) == null) {
                        addError(line, col,
                                "<" + qName + "> is missing required attribute '" + a.name + "'",
                                DiagnosticsCodeRegistry.ZML_REQUIRED_ATTRIBUTE_MISSING.code());
                    }
                }

                for (int i = 0; i < attrs.getLength(); i++) {
                    String n = attrs.getQName(i);
                    String v = attrs.getValue(i);
                    PageDsSchema.AttrDef a = def.attrs.get(n);
                    if (a == null) {
                        if (!def.openAttrs) {
                            int[] pos = findAttrNamePos(line, n);
                            if (pos != null) {
                                addDiagnostic(pos[0], pos[1], pos[2],
                                        "Unknown attribute '" + n + "' on <" + qName + ">",
                                        DiagnosticsCodeRegistry.ZML_UNKNOWN_ATTRIBUTE.code(), diagnostics);
                            } else {
                                addError(line, col,
                                        "Unknown attribute '" + n + "' on <" + qName + ">",
                                        DiagnosticsCodeRegistry.ZML_UNKNOWN_ATTRIBUTE.code());
                            }
                        }
                    } else if (v != null && !a.validator.test(v)) {
                        int[] pos = findAttrPos(line, n);
                        if (pos != null) {
                            addDiagnostic(pos[0], pos[1], pos[2],
                                    "Invalid value for attribute '" + n + "' on <" + qName
                                            + ">: '" + v + "'",
                                    DiagnosticsCodeRegistry.ZML_ATTRIBUTE_VALUE_INVALID.code(), diagnostics);
                        } else {
                            addError(line, col,
                                    "Invalid value for attribute '" + n + "' on <" + qName
                                            + ">: '" + v + "'",
                                    DiagnosticsCodeRegistry.ZML_ATTRIBUTE_VALUE_INVALID.code());
                        }
                    }
                }
            }

            String valueAttr = attrs.getValue("value");
            if (valueAttr != null && valueAttr.startsWith("thisapp.")) {
                int[] vPos = findAttrPos(line, "value");
                int[] pos  = (vPos != null) ? vPos : new int[]{line, col, col + 1};
                validateThisappRef(valueAttr, pos[0], pos[1], pos[2]);
            }

            String actionAttr = attrs.getValue("action");
            String funcNameAttr = attrs.getValue("functionName");
            if (appSymbolTable != null && funcNameAttr != null && !funcNameAttr.isEmpty()
                    && "ExecuteFunction".equalsIgnoreCase(actionAttr)) {
                int[] fPos = findAttrPos(line, "functionName");
                int[] pos  = (fPos != null) ? fPos : new int[]{line, col, col + 1};
                validateFunctionName(funcNameAttr, pos[0], pos[1], pos[2]);
                String paramsAttr = attrs.getValue("parameters") != null
                        ? attrs.getValue("parameters") : attrs.getValue("params");
                if (paramsAttr != null) {
                    int[] pPos = findAttrPos(line, attrs.getValue("parameters") != null ? "parameters" : "params");
                    int[] ppos = (pPos != null) ? pPos : new int[]{line, col, col + 1};
                    validateFunctionArgs(funcNameAttr, paramsAttr, ppos[0], ppos[1], ppos[2]);
                }
            }

            validateElementSymbolRefs(qName, attrs, line, col);

            validatePageVarRefs(attrs, line, col);

            Frame newFrame = new Frame(qName, line, col);
            if ("dsp".equals(qName)) {
                String dspIdVal = attrs.getValue("id");
                if (dspIdVal != null && !dspIdVal.isEmpty()) {
                    newFrame.dspId = dspIdVal;
                    newFrame.charContent = new StringBuilder();
                }
            }
            stack.push(newFrame);
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            if (stack.isEmpty()) {
                return;
            }
            Frame f = stack.pop();
            PageDsSchema.ElementDef def = PageDsSchema.get(f.name);
            if (def != null) {
                for (String required : def.requiredChildren) {
                    if (!f.seenChildren.contains(required)) {
                        addDiagnostic(f.line, f.col, f.col + 1,
                                "<" + f.name + "> is missing required child <" + required + ">",
                                DiagnosticsCodeRegistry.ZML_REQUIRED_CHILD_MISSING.code(), diagnostics);
                    }
                }
            }

            if ("dsp".equals(f.name) && f.dspId != null && f.charContent != null) {
                String body = f.charContent.toString();
                if (!HTMLPAGE_FUNC.matcher(body).find() && snippetBodies.containsKey(f.dspId)) {
                    body = snippetBodies.get(f.dspId);
                }
                java.util.regex.Matcher m = HTMLPAGE_FUNC.matcher(body);
                if (m.find()) {
                    String htmlPageName = m.group(1);
                    if (!f.dspId.equals(htmlPageName)) {
                        addDiagnostic(f.line, f.col, f.col + 1,
                                "dsp id '" + f.dspId + "' does not match htmlpage function name '"
                                        + htmlPageName + "'; they must be the same",
                                DiagnosticsCodeRegistry.PAGE_DSP_INVALID.code(), diagnostics);
                    }

                    String clashType = componentTypeNamed(f.dspId);
                    if (clashType != null) {
                        addDiagnostic(f.line, f.col, f.col + 1,
                                "dsp id '" + f.dspId + "' is already the link name of a " + clashType
                                        + " in this application; use a different id and htmlpage name "
                                        + "(e.g. '" + f.dspId + "_Content')",
                                DiagnosticsCodeRegistry.PAGE_DSP_ID_CLASH.code(), diagnostics);
                    }
                    String fullFunctionString = m.group(0);
                    String parameterString = fullFunctionString.substring(fullFunctionString.indexOf("(")+1,fullFunctionString.indexOf(")"));
                    if(!parameterString.isEmpty()){
                        addDiagnostic(f.line+1, f.col, f.col + 1, "'"+
                                        htmlPageName + "' page function doesn't support parameters which uses page parameters as arguments",
                                DiagnosticsCodeRegistry.PAGE_DSP_INVALID.code(), diagnostics);
                    }

                }
            }
        }

        private String componentTypeNamed(String name) {
            if (appSymbolTable == null || name == null) {
                return null;
            }
            if (appSymbolTable.getForm(name) != null) {
                return "form";
            }
            for (String page : appSymbolTable.getPageNames()) {
                if (page.equalsIgnoreCase(name)) {
                    return "page";
                }
            }
            for (String view : appSymbolTable.getAllViewNames()) {
                if (view.equalsIgnoreCase(name)) {
                    return "report";
                }
            }
            return null;
        }

        @Override
        public void characters(char[] ch, int start, int length) {
            Frame top = stack.peek();
            if (top != null && top.charContent != null) {
                top.charContent.append(ch, start, length);
            }
        }

        @Override
        public void endDocument() {
            if (!rootSeen) {
                addDiagnostic(zmlFirstLine, 0, 1,
                        "Missing root <zml> element", DiagnosticsCodeRegistry.ZML_ROOT_INVALID.code(), diagnostics);
            }
        }

        @Override
        public void error(SAXParseException e) {
            addXmlError(e);
        }

        @Override
        public void fatalError(SAXParseException e) throws SAXParseException {
            throw e;
        }

        private void addXmlError(SAXParseException e) {
            int fileLine = Math.max(0, e.getLineNumber() - 1) + zmlFirstLine;
            int col      = Math.max(0, e.getColumnNumber() - 1);
            addDiagnostic(fileLine, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.ZML_PARSE_ERROR.code(), diagnostics);
        }

        private int locLine() {
            return (locator != null)
                    ? Math.max(0, locator.getLineNumber() - 1) + zmlFirstLine
                    : zmlFirstLine;
        }

        private int locCol() {
            return (locator != null) ? Math.max(0, locator.getColumnNumber() - 1) : 0;
        }

        private void validateElementSymbolRefs(String element, Attributes attrs, int line, int col) {
            if (appSymbolTable == null) {
                return;
            }
            String appAttr = attrs.getValue("appLinkName");
            boolean isThisApp = appAttr == null || appAttr.isEmpty()
                    || "thisapp".equalsIgnoreCase(appAttr);
            if (!isThisApp) {
                return;
            }
            switch (element) {
                case "chart":     validateChartRefs(attrs, line, col);     break;
                case "gauge":     validateGaugeRefs(attrs, line, col);     break;
                case "board":     validateBoardRefs(attrs, line, col);     break;
                case "form":      validateFormRef(attrs, line, col);       break;
                case "panelList": validatePanelListRefs(attrs, line, col); break;
                case "text":      validateTextRefs(attrs, line, col);      break;
            }
        }

        private void validateChartRefs(Attributes attrs, int line, int col) {
            String formLinkName = attrs.getValue("formLinkName");
            if (formLinkName == null || formLinkName.isEmpty()) {
                return;
            }
            if (documentURI != null) {
                appSymbolTable.recordFormReference(documentURI, formLinkName);
            }
            FormSymbol form = appSymbolTable.getForm(formLinkName);
            if (form == null) {
                int[] pos = findAttrPos(line, "formLinkName");
                if (pos != null) { addDiagnostic(pos[0], pos[1], pos[2], "Form '" + formLinkName + "' not found in app", DiagnosticsCodeRegistry.ZML_FORM_NOT_FOUND.code(), diagnostics); }
                else             { addError(line, col, "Form '" + formLinkName + "' not found in app", DiagnosticsCodeRegistry.ZML_FORM_NOT_FOUND.code()); }
                return;
            }
            String xfield = attrs.getValue("xfield");
            if (xfield != null && !xfield.isEmpty()) {
                int[] pos = findAttrPos(line, "xfield");
                if (pos != null) { validateFieldOnForm(xfield, form, formLinkName, pos[0], pos[1], pos[2]); }
                else             { validateFieldOnForm(xfield, form, formLinkName, line, col); }
            }
            String yfields = attrs.getValue("yfields");
            if (yfields != null && !yfields.isEmpty()) {
                int[] pos = findAttrPos(line, "yfields");
                for (String part : yfields.split(",")) {
                    String[] tokens = part.trim().split(":");
                    if (tokens.length >= 2) {
                        String fieldName = tokens[1].trim();
                        if (!fieldName.isEmpty()) {
                            if (pos != null) { validateFieldOnForm(fieldName, form, formLinkName, pos[0], pos[1], pos[2]); }
                            else             { validateFieldOnForm(fieldName, form, formLinkName, line, col); }
                        }
                    }
                }
            }
            String groupBy = attrs.getValue("groupBy");
            if (groupBy != null && !groupBy.isEmpty()) {
                int[] pos = findAttrPos(line, "groupBy");
                if (pos != null) { validateFieldOnForm(groupBy, form, formLinkName, pos[0], pos[1], pos[2]); }
                else             { validateFieldOnForm(groupBy, form, formLinkName, line, col); }
            }
            String delugeCriteria = attrs.getValue("DelugeCriteria");
            if (delugeCriteria != null && !delugeCriteria.isEmpty()) {
                validateDelugeCriteriaFields(delugeCriteria, form, formLinkName, line, col);
            }
        }

        private void validateGaugeRefs(Attributes attrs, int line, int col) {
            String formLinkName = attrs.getValue("formLinkName");
            if (formLinkName == null || formLinkName.isEmpty()) {
                return;
            }
            if (documentURI != null) {
                appSymbolTable.recordFormReference(documentURI, formLinkName);
            }
            FormSymbol form = appSymbolTable.getForm(formLinkName);
            if (form == null) {
                int[] pos = findAttrPos(line, "formLinkName");
                if (pos != null) { addDiagnostic(pos[0], pos[1], pos[2], "Form '" + formLinkName + "' not found in app", DiagnosticsCodeRegistry.ZML_FORM_NOT_FOUND.code(), diagnostics); }
                else             { addError(line, col, "Form '" + formLinkName + "' not found in app", DiagnosticsCodeRegistry.ZML_FORM_NOT_FOUND.code()); }
                return;
            }
            String fieldName = attrs.getValue("fieldName");
            if (fieldName != null && !fieldName.isEmpty()) {
                int[] pos = findAttrPos(line, "fieldName");
                if (pos != null) { validateFieldOnForm(fieldName, form, formLinkName, pos[0], pos[1], pos[2]); }
                else             { validateFieldOnForm(fieldName, form, formLinkName, line, col); }
            }
            String delugeCriteria = attrs.getValue("DelugeCriteria");
            if (delugeCriteria != null && !delugeCriteria.isEmpty()) {
                validateDelugeCriteriaFields(delugeCriteria, form, formLinkName, line, col);
            }
        }

        private void validateBoardRefs(Attributes attrs, int line, int col) {
            String formLinkName = attrs.getValue("formLinkName");
            if (formLinkName == null || formLinkName.isEmpty()) {
                return;
            }
            if (documentURI != null) {
                appSymbolTable.recordFormReference(documentURI, formLinkName);
            }
            FormSymbol form = appSymbolTable.getForm(formLinkName);
            if (form == null) {
                int[] pos = findAttrPos(line, "formLinkName");
                if (pos != null) { addDiagnostic(pos[0], pos[1], pos[2], "Form '" + formLinkName + "' not found in app", DiagnosticsCodeRegistry.ZML_FORM_NOT_FOUND.code(), diagnostics); }
                else             { addError(line, col, "Form '" + formLinkName + "' not found in app", DiagnosticsCodeRegistry.ZML_FORM_NOT_FOUND.code()); }
                return;
            }
            String groupBy = attrs.getValue("groupBy");
            if (groupBy != null && !groupBy.isEmpty()) {
                int[] pos = findAttrPos(line, "groupBy");
                if (pos != null) { validateFieldOnForm(groupBy, form, formLinkName, pos[0], pos[1], pos[2]); }
                else             { validateFieldOnForm(groupBy, form, formLinkName, line, col); }
            }
            String rankBy = attrs.getValue("rankBy");
            if (rankBy != null && !rankBy.isEmpty()) {
                int[] pos = findAttrPos(line, "rankBy");
                if (pos != null) { validateFieldOnForm(rankBy, form, formLinkName, pos[0], pos[1], pos[2]); }
                else             { validateFieldOnForm(rankBy, form, formLinkName, line, col); }
            }
            String delugeCriteria = attrs.getValue("DelugeCriteria");
            if (delugeCriteria != null && !delugeCriteria.isEmpty()) {
                validateDelugeCriteriaFields(delugeCriteria, form, formLinkName, line, col);
            }
        }

        private void validateFormRef(Attributes attrs, int line, int col) {
            String linkName = attrs.getValue("linkName");
            if (linkName == null || linkName.isEmpty()) {
                return;
            }
            if (documentURI != null) {
                appSymbolTable.recordFormReference(documentURI, linkName);
            }
            if (!appSymbolTable.hasForm(linkName)) {
                int[] pos = findAttrPos(line, "linkName");
                if (pos != null) { addDiagnostic(pos[0], pos[1], pos[2], "Form '" + linkName + "' not found in app", DiagnosticsCodeRegistry.ZML_FORM_NOT_FOUND.code(), diagnostics); }
                else             { addError(line, col, "Form '" + linkName + "' not found in app", DiagnosticsCodeRegistry.ZML_FORM_NOT_FOUND.code()); }
            }

            String urlType  = attrs.getValue("urlType");
            String nextUrl  = attrs.getValue("zc_NextUrl");
            if ("page".equalsIgnoreCase(urlType) && nextUrl != null && !nextUrl.trim().isEmpty()) {
                String pageRef = nextUrl.trim();
                if (pageRef.startsWith("#Page:")) {
                    pageRef = pageRef.substring("#Page:".length());
                }

                if (documentURI != null) {
                    appSymbolTable.recordPageReference(documentURI, pageRef);
                }
                if (!appSymbolTable.pageExists(pageRef)) {
                    int[] pos = findAttrPos(line, "zc_NextUrl");
                    String msg = "Form element '" + linkName + "' has a redirect URL '"
                            + nextUrl + "' that references a page '"
                            + pageRef + "' which does not exist in the application";
                    if (pos != null) { addDiagnostic(pos[0], pos[1], pos[2], msg, DiagnosticsCodeRegistry.REDIRECT_PAGE_NOT_FOUND.code(), diagnostics); }
                    else             { addError(line, col, msg, DiagnosticsCodeRegistry.REDIRECT_PAGE_NOT_FOUND.code()); }
                }
            }
        }

        private void validatePanelListRefs(Attributes attrs, int line, int col) {
            String formName = attrs.getValue("formName");
            if (formName == null || formName.isEmpty()) {
                return;
            }
            if (documentURI != null) {
                appSymbolTable.recordFormReference(documentURI, formName);
            }
            FormSymbol form = appSymbolTable.getForm(formName);
            if (form == null) {

                return;
            }
            String delugeCriteria = attrs.getValue("DelugeCriteria");
            if (delugeCriteria != null && !delugeCriteria.isEmpty()) {
                validateDelugeCriteriaFields(delugeCriteria, form, formName, line, col);
            }
        }

        private void validateTextRefs(Attributes attrs, int line, int col) {

            String value = attrs.getValue("value");
            if (value == null || !value.startsWith("thisapp.")) {
                return;
            }
            String[] parts = value.split("\\.", -1);
            if (parts.length < 3) {
                return;
            }
            String formLinkName = parts[1];
            if (documentURI != null) {
                appSymbolTable.recordFormReference(documentURI, formLinkName);
            }
            FormSymbol form = appSymbolTable.getForm(formLinkName);
            if (form == null) {
                return;
            }
            String delugeCriteria = attrs.getValue("DelugeCriteria");
            if (delugeCriteria != null && !delugeCriteria.isEmpty()) {
                validateDelugeCriteriaFields(delugeCriteria, form, formLinkName, line, col);
            }
        }

        private void validateFieldOnForm(String fieldLinkName, FormSymbol form,
                                          String formLinkName, int line, int col) {
            validateFieldOnForm(fieldLinkName, form, formLinkName, line, col, col + fieldLinkName.length());
        }

        private void validateFieldOnForm(String fieldLinkName, FormSymbol form,
                                          String formLinkName, int line, int startCol, int endCol) {
            if (documentURI != null) {
                appSymbolTable.recordFieldReference(documentURI, formLinkName, fieldLinkName);
            }

            int dotIdx = fieldLinkName.indexOf('.');
            if (dotIdx > 0) {
                String parentName = fieldLinkName.substring(0, dotIdx);
                String subName    = fieldLinkName.substring(dotIdx + 1);
                FieldSymbol parent = form.getField(parentName);
                if (parent == null || !parent.isCompositeField()) {
                    addDiagnostic(line, startCol, endCol,
                            "Field '" + fieldLinkName + "' not found in form '" + formLinkName + "'",
                            DiagnosticsCodeRegistry.ZML_FIELD_NOT_FOUND.code(), diagnostics);
                } else if (!parent.getCompositeSubFields().contains(subName.toLowerCase())) {
                    addDiagnostic(line, startCol, endCol,
                            "Sub-field '" + subName + "' is not valid for composite field '" + parentName + "'",
                            DiagnosticsCodeRegistry.ZML_FIELD_NOT_FOUND.code(), diagnostics);
                }
                return;
            }

            FieldSymbol field = form.getField(fieldLinkName);
            if (!ExpressionValidator.isCreatorSystemField(fieldLinkName)
                    && (field == null || !fieldLinkName.equals(field.getLinkName()))) {
                addDiagnostic(line, startCol, endCol,
                        "Field '" + fieldLinkName + "' not found in form '" + formLinkName + "'",
                        DiagnosticsCodeRegistry.ZML_FIELD_NOT_FOUND.code(), diagnostics);
            }
        }

        private void validateDelugeCriteriaFields(String criteriaText, FormSymbol form,
                                                   String formLinkName, int line, int col) {
            java.util.Map<String, com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType> pageParams =
                    (appSymbolTable != null && pageLinkName != null)
                    ? appSymbolTable.getPageParameters(pageLinkName) : null;
            CriteriaValidator.validatePageCriteriaString(
                    criteriaText, formLinkName, form, appSymbolTable, pageParams, diagnostics, line, col, documentURI);
        }

        private void validateFunctionName(String functionName, int line, int startCol, int endCol) {

            String name = functionName.trim();
            String[] parts = name.split("\\.", 2);
            if (parts.length == 2 && !appSymbolTable.hasUserFunction(name) && appSymbolTable.hasUserFunction(parts[1])) {
                name = parts[1];
            }
            if (documentURI != null) {
                appSymbolTable.recordFunctionReference(documentURI, name);
            }
            if (!appSymbolTable.hasUserFunction(name)) {
                addDiagnostic(line, startCol, endCol,
                        "Function '" + functionName + "' not found in app", DiagnosticsCodeRegistry.ZML_FUNCTION_NOT_FOUND.code(), diagnostics);
            }
        }

        private void validateFunctionArgs(String functionName, String paramsValue, int line, int startCol, int endCol) {
            for (String message : ExecuteFunctionArgs.errors(appSymbolTable, functionName, paramsValue)) {
                addDiagnostic(line, startCol, endCol, message,
                        DiagnosticsCodeRegistry.ZML_FUNCTION_ARG_INVALID.code(), diagnostics);
            }
        }

        private void validateThisappRef(String value, int line, int startCol, int endCol) {
            String[] parts = value.split("\\.", -1);
            if (parts.length < 3) {
                addDiagnostic(line, startCol, endCol,
                        "Invalid data source reference '" + value
                                + "': expected 'thisapp.<form>.<field>[.<aggregate>]'",
                        DiagnosticsCodeRegistry.ZML_DATA_SOURCE_INVALID.code(), diagnostics);
                return;
            }
            if (appSymbolTable == null) {
                return;
            }
            String formLinkName  = parts[1];
            String fieldLinkName = parts[2];
            if (documentURI != null) {
                appSymbolTable.recordFormReference(documentURI, formLinkName);
            }
            FormSymbol form = appSymbolTable.getForm(formLinkName);
            if (form == null) {
                addDiagnostic(line, startCol, endCol,
                        "Form '" + formLinkName + "' not found in the app", DiagnosticsCodeRegistry.ZML_FORM_NOT_FOUND.code(), diagnostics);
                return;
            }
            if (documentURI != null) {
                appSymbolTable.recordFieldReference(documentURI, formLinkName, fieldLinkName);
            }
            if (!form.hasField(fieldLinkName)) {
                addDiagnostic(line, startCol, endCol,
                        "Field '" + fieldLinkName + "' not found in form '" + formLinkName + "'",
                        DiagnosticsCodeRegistry.ZML_FIELD_NOT_FOUND.code(), diagnostics);
                return;
            }
            if (parts.length >= 4) {
                String agg = parts[3].toLowerCase();
                if (!VALID_AGGREGATES.contains(agg)) {
                    addDiagnostic(line, startCol, endCol,
                            "Invalid aggregate '" + parts[3]
                                    + "': expected one of sum, min, max, median, avg, count, distinctCount",
                            DiagnosticsCodeRegistry.ZML_AGGREGATE_INVALID.code(), diagnostics);
                }
            }
        }

        private void validatePageVarRefs(Attributes attrs, int line, int col) {
            if (pageVarNames == null) {
                return;
            }
            for (int i = 0; i < attrs.getLength(); i++) {
                String attrName = attrs.getQName(i);
                String value    = attrs.getValue(i);
                if (value == null || !value.contains("${")) {
                    continue;
                }
                int[] attrPos = findAttrPos(line, attrName);
                java.util.regex.Matcher m = PAGE_VAR_REF.matcher(value);
                while (m.find()) {
                    String varName = m.group(1);

                    if ("htmlViewId".equals(varName)) {
                        continue;
                    }
                    if (!pageVarNames.contains(varName)) {
                        if (attrPos != null) {
                            addDiagnostic(attrPos[0], attrPos[1], attrPos[2],
                                    "Page variable '${" + varName + "}' is not declared in this page",
                                    DiagnosticsCodeRegistry.PAGE_VARIABLE_NOT_DECLARED.code(), diagnostics);
                        } else {
                            addError(line, col,
                                    "Page variable '${" + varName + "}' is not declared in this page",
                                    DiagnosticsCodeRegistry.PAGE_VARIABLE_NOT_DECLARED.code());
                        }
                    }
                }
            }
        }

        private void addError(int line, int col, String message, String code) {
            addDiagnostic(line, col, col + 1, message, code, diagnostics);
        }
    }

    private static String findPageLine(String[] lines) {
        for (String line : lines) {
            if (line.trim().startsWith("<page")) { return line; }
        }
        return null;
    }

    static java.util.Map<String, DataType> parseHtmlpageFunctionParams(String raw) {
        java.util.Map<String, DataType> result = new java.util.LinkedHashMap<>();
        if (raw == null || raw.trim().isEmpty()) { return result; }
        for (String spec : raw.split(",")) {
            String[] parts = spec.trim().split("\\s+");
            if (parts.length == 0) { continue; }

            String paramName = parts[parts.length - 1].trim();
            if (!paramName.isEmpty()) {
                result.put(paramName, DataType.OBJECT);
            }
        }
        return result;
    }

    public static java.util.Map<String, DataType> parsePageParameters(String raw) {
        java.util.Map<String, DataType> result = new java.util.LinkedHashMap<>();
        if (raw == null || raw.trim().isEmpty()) { return result; }
        for (String spec : raw.split(",")) {
            String[] parts = spec.trim().split("\\s+");
            if (parts.length < 2) { continue; }
            String typeName = parts[0].toLowerCase();
            String paramName = parts[1];
            if (paramName.isEmpty()) { continue; }
            DataType dt = pageParamDataType(typeName);
            result.put(paramName, dt);
        }
        return result;
    }

    private static DataType pageParamDataType(String typeName) {
        switch (typeName) {
            case "string":   return DataType.STRING;
            case "int":   return DataType.NUMBER;
            case "bool":  return DataType.BOOLEAN;
            case "decimal":  return DataType.DECIMAL;
            case "date":     return DataType.DATE;
            case "datetime": return DataType.TIMESTAMP;
            case "list":     return DataType.LIST;
            case "map":      return DataType.MAP;
            case "collection": return DataType.COLLECTION;
            default:         return DataType.OBJECT;
        }
    }

    private static String extractAttrValue(String text, String attrName) {
        Pattern p = Pattern.compile(Pattern.quote(attrName) + "\\s*=\\s*[\"']([^\"']*)[\"']");
        Matcher m = p.matcher(text);
        return m.find() ? m.group(1) : null;
    }

    private static void addDiagnostic(int line, int startCol, int endCol,
                                      String message, String code,
                                      List<Diagnostic> diagnostics) {
        Diagnostic d = new Diagnostic(
                new Range(new Position(line, startCol), new Position(line, endCol)),
                message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(code);
        diagnostics.add(d);
    }
}
