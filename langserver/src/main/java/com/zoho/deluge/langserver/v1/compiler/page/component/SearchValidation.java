package com.zoho.deluge.langserver.v1.compiler.page.component;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.io.StringReader;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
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

public final class SearchValidation {

    private static final String ELEM_SEARCH      = "search";
    private static final String ELEM_SEARCHBAR   = "searchbar";
    private static final String ELEM_SEARCHBUTTON = "searchbutton";

    private static final Set<String> SEARCH_CHILDREN = new HashSet<>(Arrays.asList(
            ELEM_SEARCHBAR, ELEM_SEARCHBUTTON));

    private static final Set<String> BOOLEAN_VALUES = new HashSet<>(Arrays.asList(
            "true", "false", ""));

    private static final Set<String> BTN_SHAPE_VALUES = new HashSet<>(Arrays.asList(
            "flat", "rounded"));

    private static final Set<String> TARGET_VALUES = new HashSet<>(Arrays.asList(
            "new-window", "same-window", "popup"));

    private static final Set<String> RESULT_COMPONENT_VALUES = new HashSet<>(Arrays.asList(
            "report", "page"));

    private static final Set<String> FILL_COLOR_VALUES = new HashSet<>(Arrays.asList(
            "noFill", "solid", "gradient", "palette"));

    private static final Pattern MULTI_DIGIT_PATTERN = Pattern.compile("[0-9]*");

    private static final Pattern LINK_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_\\-]*");

    private static final Pattern HEIGHT_WIDTH_PATTERN = Pattern.compile(
            "\\$\\{[0-9a-zA-Z_]*(\\.[a-zA-Z_]+\\([\"']?[0-9a-zA-Z]+[\"']?\\))?\\}" +
            "|([0-9]+(\\.[0-9]+)?)(px|%)?" +
            "|fill|auto|initial|inherit|none|");

    private static final Pattern COLOR_PATTERN = Pattern.compile(
            "(rgb|RGB|rgba|RGBA)\\([0-9,. %]*\\)" +
            "|#[a-zA-Z0-9]+" +
            "|[a-zA-Z][a-zA-Z_ ]*" +
            "|theme(:[0-9]{1,3})?" +
            "|palette[1-8]+" +
            "|gradientPalette[1-8]+" +
            "|[0-9.]+deg(, ?#[a-fA-F0-9]{3,6} ?[0-9.]+%){1,9}" +
            "|");

    private static final Pattern FONT_MIN_MAX_PATTERN = Pattern.compile(
            "[1-9][0-9]?(px|rem)|[1-9]|([0-9]+(\\.[0-9]+))(px|rem)");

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

    private static final Set<String> SEARCH_ALLOWED_ATTRS;

    private static final Set<String> SEARCHBARBTN_ALLOWED_ATTRS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "bold", "italic", "color", "colorType", "bgColor", "bgColorType", "fontSize"
            )));

    static {
        Set<String> attrs = new HashSet<>();
        attrs.addAll(ID_TITLE_GROUP_ATTRS);
        attrs.addAll(STYLE_GROUP_ATTRS);
        attrs.addAll(Arrays.asList(
                "elementName",
                "style",
                "appId",
                "reportId",
                "pageId",
                "parameters",
                "criteriaString",
                "DelugeCriteriaIds",
                "criteriaFileId",
                "shape",
                "placeholder",
                "defaultValue",
                "resultComponent",
                "target",
                "appLinkName",
                "linkName",
                "isCompPublished",
                "allowPublicAccess",
                "popupWidth",
                "popupHeight"
        ));
        SEARCH_ALLOWED_ATTRS = Collections.unmodifiableSet(attrs);
    }

    private SearchValidation() {}

    public static void validateSearch(String xmlContent, List<Diagnostic> diagnostics) {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(false);
            factory.setValidating(false);
            SAXParser saxParser = factory.newSAXParser();
            SearchHandler handler = new SearchHandler(diagnostics, xmlContent);
            saxParser.parse(new InputSource(new StringReader(xmlContent)), handler);
        } catch (SAXParseException e) {
            int line = Math.max(0, e.getLineNumber() - 1);
            int col  = Math.max(0, e.getColumnNumber() - 1);
            diagnostics.add(createDiagnostic(line, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.SEARCH_PARSE_ERROR.code()));
        } catch (Exception e) {
            diagnostics.add(createDiagnostic(0, 0, 1,
                    "Search XML parse error: " + e.getMessage(), DiagnosticsCodeRegistry.SEARCH_PARSE_ERROR.code()));
        }
    }

    private static final class SearchHandler extends DefaultHandler {

        private final List<Diagnostic> diagnostics;
        private final String[] lines;
        private Locator locator;
        private final Deque<String> elementStack = new ArrayDeque<>();
        private boolean searchbarSeen = false;

        SearchHandler(List<Diagnostic> diagnostics, String xmlContent) {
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
        public void fatalError(SAXParseException e) throws SAXParseException { throw e; }

        private void addXmlError(SAXParseException e) {
            int line = Math.max(0, e.getLineNumber() - 1);
            int col  = Math.max(0, e.getColumnNumber() - 1);
            diagnostics.add(createDiagnostic(line, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.SEARCH_PARSE_ERROR.code()));
        }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attrs) {
            String parent = elementStack.isEmpty() ? null : elementStack.peek();

            if (parent == null) {

                if (!ELEM_SEARCH.equals(qName)) {
                    addError("Root element must be 'search', found '" + qName + "'", qName, DiagnosticsCodeRegistry.SEARCH_ELEMENT_NOT_ALLOWED.code());
                } else {
                    validateSearchAttributes(attrs);
                }
            } else if (ELEM_SEARCH.equals(parent)) {

                if (!SEARCH_CHILDREN.contains(qName)) {
                    addError("Element '" + qName + "' is not allowed inside '<search>'. " +
                            "Allowed: searchbar, searchbutton", qName, DiagnosticsCodeRegistry.SEARCH_ELEMENT_NOT_ALLOWED.code());
                } else {
                    if (ELEM_SEARCHBAR.equals(qName)) {
                        searchbarSeen = true;
                    }
                    validateSearchbarBtnAttributes(qName, attrs);
                }
            } else {

                addError("Element '" + qName + "' is not allowed inside '<" + parent + ">'.",
                        qName, DiagnosticsCodeRegistry.SEARCH_ELEMENT_NOT_ALLOWED.code());
            }
            elementStack.push(qName);
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            if (!elementStack.isEmpty()) {
                elementStack.pop();
            }
        }

        @Override
        public void endDocument() {
            if (elementStack.isEmpty() && !searchbarSeen) {

                int locLine = locator != null ? Math.max(0, locator.getLineNumber() - 1) : 0;
                diagnostics.add(createDiagnostic(locLine, 0, 1,
                        "Element 'search' is missing required child element 'searchbar'", DiagnosticsCodeRegistry.SEARCH_MISSING_REQUIRED.code()));
            }
        }

        private void validateSearchAttributes(Attributes attrs) {
            if (attrs.getValue("resultComponent") == null) {
                addError("Element 'search' is missing required attribute 'resultComponent'",
                        ELEM_SEARCH, DiagnosticsCodeRegistry.SEARCH_MISSING_REQUIRED.code());
            }
            for (int i = 0; i < attrs.getLength(); i++) {
                String attrName  = attrs.getQName(i);
                String attrValue = attrs.getValue(i);
                if (!SEARCH_ALLOWED_ATTRS.contains(attrName)) {
                    int[] pos = locateAttrName(attrName);
                    diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                            "Unknown attribute '" + attrName + "' on element '<search>'. " +
                            "Did you mean one of: " + suggestSimilar(attrName, SEARCH_ALLOWED_ATTRS), DiagnosticsCodeRegistry.SEARCH_UNKNOWN_ATTRIBUTE.code()));
                } else {
                    validateSearchAttr(attrName, attrValue);
                }
            }
        }

        private void validateSearchAttr(String attrName, String value) {
            switch (attrName) {
                case "resultComponent":
                    if (!RESULT_COMPONENT_VALUES.contains(value)) {
                        addAttrError(attrName, value, RESULT_COMPONENT_VALUES.toString(), DiagnosticsCodeRegistry.SEARCH_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "shape":
                    if (!value.isEmpty() && !BTN_SHAPE_VALUES.contains(value)) {
                        addAttrError(attrName, value, BTN_SHAPE_VALUES.toString(), DiagnosticsCodeRegistry.SEARCH_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "target":
                    if (!TARGET_VALUES.contains(value)) {
                        addAttrError(attrName, value, TARGET_VALUES.toString(), DiagnosticsCodeRegistry.SEARCH_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "isCompPublished":
                case "allowPublicAccess":
                case "bold":
                case "italic":
                case "titleEnabled":
                case "rowtitleenabled":
                    if (!BOOLEAN_VALUES.contains(value)) {
                        addAttrError(attrName, value, "true, false or empty", DiagnosticsCodeRegistry.SEARCH_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "appId":
                case "reportId":
                case "pageId":
                case "criteriaFileId":
                case "style":
                    if (!value.isEmpty() && !MULTI_DIGIT_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "numeric value", DiagnosticsCodeRegistry.SEARCH_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "appLinkName":
                case "linkName":
                    if (!value.isEmpty() && !LINK_NAME_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "link name (alphanumeric, hyphens, underscores)", DiagnosticsCodeRegistry.SEARCH_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "popupWidth":
                case "popupHeight":
                    if (!value.isEmpty() && !HEIGHT_WIDTH_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "valid dimension (e.g. 320px, 50%, auto)", DiagnosticsCodeRegistry.SEARCH_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                default:
                    break;
            }
        }

        private void validateSearchbarBtnAttributes(String elemName, Attributes attrs) {
            for (int i = 0; i < attrs.getLength(); i++) {
                String attrName  = attrs.getQName(i);
                String attrValue = attrs.getValue(i);
                if (!SEARCHBARBTN_ALLOWED_ATTRS.contains(attrName)) {
                    int[] pos = locateAttrName(attrName);
                    diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                            "Unknown attribute '" + attrName + "' on element '<" + elemName + ">'. " +
                            "Did you mean one of: " + suggestSimilar(attrName, SEARCHBARBTN_ALLOWED_ATTRS), DiagnosticsCodeRegistry.SEARCH_UNKNOWN_ATTRIBUTE.code()));
                } else {
                    switch (attrName) {
                        case "bold":
                        case "italic":
                            if (!BOOLEAN_VALUES.contains(attrValue)) {
                                addAttrError(attrName, attrValue, "true, false or empty", DiagnosticsCodeRegistry.SEARCH_INVALID_ATTRIBUTE_VALUE.code());
                            }
                            break;
                        case "color":
                        case "bgColor":
                            if (!attrValue.isEmpty() && !COLOR_PATTERN.matcher(attrValue).matches()) {
                                addAttrError(attrName, attrValue,
                                        "valid color (hex, rgb/rgba, named, theme, palette)", DiagnosticsCodeRegistry.SEARCH_INVALID_ATTRIBUTE_VALUE.code());
                            }
                            break;
                        case "colorType":
                        case "bgColorType":
                            if (!FILL_COLOR_VALUES.contains(attrValue)) {
                                addAttrError(attrName, attrValue, FILL_COLOR_VALUES.toString(), DiagnosticsCodeRegistry.SEARCH_INVALID_ATTRIBUTE_VALUE.code());
                            }
                            break;
                        case "fontSize":
                            if (!attrValue.isEmpty() && !FONT_MIN_MAX_PATTERN.matcher(attrValue).matches()) {
                                addAttrError(attrName, attrValue,
                                        "valid font size (e.g. 12px, 1.5rem)", DiagnosticsCodeRegistry.SEARCH_INVALID_ATTRIBUTE_VALUE.code());
                            }
                            break;
                        default:
                            break;
                    }
                }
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
