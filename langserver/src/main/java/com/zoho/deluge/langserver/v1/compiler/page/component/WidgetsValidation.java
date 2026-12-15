package com.zoho.deluge.langserver.v1.compiler.page.component;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.io.StringReader;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.Locator;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

public final class WidgetsValidation {

    private static final String ELEM_WIDGETS = "widgets";

    private static final Set<String> STYLE_HEIGHT_VALUES = new HashSet<>(Arrays.asList(
            "auto", "custom"));

    private static final Set<String> BOOLEAN_VALUES = new HashSet<>(Arrays.asList(
            "true", "false", ""));

    private static final Pattern HEIGHT_WIDTH_PATTERN = Pattern.compile(
            "\\$\\{[0-9a-zA-Z_]*(\\.[a-zA-Z_]+\\([\"']?[0-9a-zA-Z]+[\"']?\\))?\\}" +
            "|([0-9]+(\\.[0-9]+)?)(px|%)?" +
            "|fill|auto|initial|inherit|none|");

    private static final Pattern LINK_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_\\-]*");

    private static final Set<String> ID_TITLE_GROUP_ATTRS = new HashSet<>(Arrays.asList(
            "id", "title", "titleSize", "boldTitle", "italicTitle", "titleColor",
            "titleFontFamily", "titleEnabled", "rowtitleenabled"));

    private static final Set<String> STYLE_GROUP_ATTRS = new HashSet<>(Arrays.asList(
            "border", "borderColor", "borderColorType", "cornerRadius", "width", "height",
            "display", "min-width", "background", "bgColorType", "colorType", "bgColor",
            "bgImage", "bgImageRepeat", "bgHorizontalAlign", "bgVerticalAlign", "bgImageSize",
            "fontWeight", "fontStyle", "color", "fontSize", "fontFamily",
            "margin", "padding", "paddingLeft", "paddingRight", "paddingTop", "paddingBottom",
            "marginLeft", "marginTop", "marginRight", "marginBottom",
            "borderWidth", "borderLeftWidth", "borderRightWidth", "borderTopWidth", "borderBottomWidth",
            "textAlign", "align", "bold", "shadow", "italic", "strike", "underline", "uppercase",
            "bgtype", "bgImagePosition", "overlayColor", "itemGap", "vAlign", "hAlign"));

    private static final Set<String> WIDGETS_ALLOWED_ATTRS;

    static {
        Set<String> attrs = new HashSet<>();
        attrs.addAll(ID_TITLE_GROUP_ATTRS);
        attrs.addAll(STYLE_GROUP_ATTRS);
        attrs.addAll(Arrays.asList(
                "elementName",
                "heightType",
                "heightValue",
                "widgetsId",
                "type",
                "name",
                "linkName",
                "importedTemplate",
                "installedExtensionId",
                "extensionLinkName"
        ));
        WIDGETS_ALLOWED_ATTRS = Collections.unmodifiableSet(attrs);
    }

    private WidgetsValidation() {}

    public static void validateWidgets(String xmlContent, List<Diagnostic> diagnostics) {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(false);
            factory.setValidating(false);
            SAXParser saxParser = factory.newSAXParser();
            WidgetsHandler handler = new WidgetsHandler(diagnostics, xmlContent);
            saxParser.parse(new InputSource(new StringReader(xmlContent)), handler);
        } catch (SAXParseException e) {
            int line = Math.max(0, e.getLineNumber() - 1);
            int col  = Math.max(0, e.getColumnNumber() - 1);
            diagnostics.add(createDiagnostic(line, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.WIDGETS_PARSE_ERROR.code()));
        } catch (Exception e) {
            diagnostics.add(createDiagnostic(0, 0, 1,
                    "Widgets XML parse error: " + e.getMessage(), DiagnosticsCodeRegistry.WIDGETS_PARSE_ERROR.code()));
        }
    }

    private static final class WidgetsHandler extends DefaultHandler {

        private final List<Diagnostic> diagnostics;
        private final String[] lines;
        private Locator locator;
        private boolean rootSeen = false;

        WidgetsHandler(List<Diagnostic> diagnostics, String xmlContent) {
            this.diagnostics = diagnostics;
            this.lines = xmlContent.split("\n", -1);
        }

        private int[] locateAttrName(String attrName) {
            int locLine = locator != null ? locator.getLineNumber() - 1 : 0;
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(
                    "(?<![\\w-])" + java.util.regex.Pattern.quote(attrName) + "\\s*=");
            for (int i = Math.min(locLine, lines.length - 1); i >= Math.max(0, locLine - 50); i--) {
                java.util.regex.Matcher m = p.matcher(lines[i]);
                if (m.find()) {
                    return new int[]{i, m.start(), m.start() + attrName.length()};
                }
            }
            return new int[]{locLine, 0, 1};
        }

        private int[] locateAttrValue(String attrName, String attrValue) {
            int locLine = locator != null ? locator.getLineNumber() - 1 : 0;
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(
                    "(?<![\\w-])" + java.util.regex.Pattern.quote(attrName) + "\\s*=");
            for (int i = Math.min(locLine, lines.length - 1); i >= Math.max(0, locLine - 50); i--) {
                java.util.regex.Matcher m = p.matcher(lines[i]);
                if (m.find()) {
                    String line = lines[i];
                    int valIdx = m.end();
                    while (valIdx < line.length()
                            && (line.charAt(valIdx) == '\'' || line.charAt(valIdx) == '"')) {
                        valIdx++;
                    }
                    return new int[]{i, valIdx, valIdx + attrValue.length()};
                }
            }
            return new int[]{locLine, 0, 1};
        }

        @Override public void setDocumentLocator(Locator locator) { this.locator = locator; }
        @Override public void error(SAXParseException e) { addXmlError(e); }
        @Override
        public void fatalError(SAXParseException e) throws SAXParseException { addXmlError(e); throw e; }

        private void addXmlError(SAXParseException e) {
            int line = Math.max(0, e.getLineNumber() - 1);
            int col  = Math.max(0, e.getColumnNumber() - 1);
            diagnostics.add(createDiagnostic(line, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.WIDGETS_PARSE_ERROR.code()));
        }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attrs) {
            if (!rootSeen) {
                rootSeen = true;
                if (!ELEM_WIDGETS.equals(qName)) {
                    addError("Root element must be 'widgets', found '" + qName + "'", qName, DiagnosticsCodeRegistry.WIDGETS_ELEMENT_NOT_ALLOWED.code());
                    return;
                }
            } else {
                addError("Element '" + qName + "' is not allowed inside '<widgets>'.", qName, DiagnosticsCodeRegistry.WIDGETS_ELEMENT_NOT_ALLOWED.code());
                return;
            }
            validateAttributes(attrs);
        }

        private void validateAttributes(Attributes attrs) {
            for (int i = 0; i < attrs.getLength(); i++) {
                String attrName  = attrs.getQName(i);
                String attrValue = attrs.getValue(i);
                if (!WIDGETS_ALLOWED_ATTRS.contains(attrName)) {
                    int[] pos = locateAttrName(attrName);
                    diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                            "Unknown attribute '" + attrName + "' on element '<widgets>'. " +
                            "Did you mean one of: " + suggestSimilar(attrName, WIDGETS_ALLOWED_ATTRS), DiagnosticsCodeRegistry.WIDGETS_UNKNOWN_ATTRIBUTE.code()));
                } else {
                    validateAttr(attrName, attrValue);
                }
            }
        }

        private void validateAttr(String attrName, String value) {
            switch (attrName) {
                case "heightType":
                    if (!value.isEmpty() && !STYLE_HEIGHT_VALUES.contains(value)) {
                        addAttrError(attrName, value, STYLE_HEIGHT_VALUES.toString(), DiagnosticsCodeRegistry.WIDGETS_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "heightValue":
                    if (!value.isEmpty() && !HEIGHT_WIDTH_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "valid dimension (e.g. 320px, 50%, auto)", DiagnosticsCodeRegistry.WIDGETS_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "linkName":
                case "extensionLinkName":
                    if (!value.isEmpty() && !LINK_NAME_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "link name (alphanumeric, hyphens, underscores)", DiagnosticsCodeRegistry.WIDGETS_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "importedTemplate":
                case "titleEnabled":
                case "rowtitleenabled":
                case "bold":
                case "italic":
                    if (!BOOLEAN_VALUES.contains(value)) {
                        addAttrError(attrName, value, "true, false or empty", DiagnosticsCodeRegistry.WIDGETS_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                default:
                    break;
            }
        }

        private static String suggestSimilar(String input, Set<String> candidates) {
            List<String> close = new java.util.ArrayList<>();
            for (String candidate : candidates) {
                if (levenshtein(input.toLowerCase(), candidate.toLowerCase()) <= 2) {
                    close.add(candidate);
                }
            }
            if (close.isEmpty()) {
                return "(no similar attribute found)";
            }
            Collections.sort(close);
            return String.join(", ", close);
        }

        private static int levenshtein(String a, String b) {
            int m = a.length(), n = b.length();
            int[] prev = new int[n + 1], curr = new int[n + 1];
            for (int j = 0; j <= n; j++) {
                prev[j] = j;
            }
            for (int i = 1; i <= m; i++) {
                curr[0] = i;
                for (int j = 1; j <= n; j++) {
                    int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                    curr[j] = Math.min(Math.min(prev[j] + 1, curr[j - 1] + 1), prev[j - 1] + cost);
                }
                int[] tmp = prev; prev = curr; curr = tmp;
            }
            return prev[n];
        }

        private void addError(String message, String elemName, String code) {
            int locLine = locator != null ? Math.max(0, locator.getLineNumber() - 1) : 0;
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(
                    "<" + java.util.regex.Pattern.quote(elemName) + "[\\s>/]");
            for (int i = Math.min(locLine, lines.length - 1); i >= Math.max(0, locLine - 50); i--) {
                java.util.regex.Matcher m = p.matcher(lines[i]);
                if (m.find()) {
                    int start = m.start() + 1;
                    diagnostics.add(createDiagnostic(i, start, start + elemName.length(), message, code));
                    return;
                }
            }
            diagnostics.add(createDiagnostic(locLine, 0, 1, message, code));
        }

        private void addAttrError(String attrName, String attrValue, String expected, String code) {
            int[] pos = locateAttrValue(attrName, attrValue);
            diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                    "Invalid value '" + attrValue + "' for attribute '" + attrName +
                    "'. Expected: " + expected, code));
        }
    }

    private static Diagnostic createDiagnostic(int startLine, int startCol, int endCol,
                                                String message, String code) {
        Diagnostic diagnostic = new Diagnostic(
                new Range(new Position(startLine, startCol), new Position(startLine, endCol)),
                message);
        diagnostic.setSeverity(DiagnosticSeverity.Error);
        diagnostic.setCode(code);
        return diagnostic;
    }
}
