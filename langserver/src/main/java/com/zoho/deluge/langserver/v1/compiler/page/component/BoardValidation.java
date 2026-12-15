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

public final class BoardValidation {

    private static final String ELEM_BOARD        = "board";
    private static final String ELEM_BOARDHEADER  = "boardHeader";
    private static final String ELEM_BOARDLAYOUT  = "boardLayout";
    private static final String ELEM_PR           = "pr";
    private static final String ELEM_PC           = "pc";
    private static final String ELEM_TEXT         = "text";
    private static final String ELEM_IMAGE        = "image";
    private static final String ELEM_BUTTON       = "button";
    private static final String ELEM_LINE         = "line";
    private static final String ELEM_SPACER       = "spacer";
    private static final String ELEM_PREFIX       = "prefix";
    private static final String ELEM_SUFFIX       = "suffix";

    private static final Set<String> BOARD_CHILDREN = new HashSet<>(Arrays.asList(
            ELEM_BOARDHEADER, ELEM_BOARDLAYOUT));
    private static final Set<String> BOARDHEADER_CHILDREN  = Collections.singleton(ELEM_PR);
    private static final Set<String> BOARDLAYOUT_CHILDREN  = Collections.singleton(ELEM_PR);
    private static final Set<String> PR_CHILDREN = Collections.singleton(ELEM_PC);
    private static final Set<String> PC_CHILDREN = new HashSet<>(Arrays.asList(
            ELEM_PR, ELEM_TEXT, ELEM_IMAGE, ELEM_BUTTON, ELEM_LINE, ELEM_SPACER));
    private static final Set<String> TEXT_CHILDREN = new HashSet<>(Arrays.asList(
            ELEM_PREFIX, ELEM_SUFFIX));

    private static final Set<String> BOOLEAN_VALUES = new HashSet<>(Arrays.asList(
            "true", "false", ""));

    private static final Set<String> BOLD_VALUES = new HashSet<>(Arrays.asList(
            "true", "false", "600", "400"));

    private static final Set<String> ITALIC_VALUES = new HashSet<>(Arrays.asList(
            "true", "false", "italic", "normal"));

    private static final Set<String> DATE_GROUPING_VALUES = new HashSet<>(Arrays.asList(
            "actual", "year", "month_year", "quarter_year"));

    private static final Set<String> ORDER_VALUES = new HashSet<>(Arrays.asList(
            "lowestToHighest", "highestToLowest"));

    private static final Set<String> DISPLAY_VAL_VALUES = new HashSet<>(Arrays.asList(
            "sum", "min", "max", "median", "avg", "count", "distinctCount"));

    private static final Set<String> LAYOUT_TYPE_VALUES = new HashSet<>(Arrays.asList(
            "grid", "carousel"));

    private static final Set<String> IMAGE_SRC_VALUES = new HashSet<>(Arrays.asList(
            "gallery", "weburl", "userprofile", "icon", "field", "none", ""));

    private static final Set<String> BTN_SHAPE_VALUES = new HashSet<>(Arrays.asList(
            "flat", "rounded"));

    private static final Set<String> H_ALIGN_VALUES = new HashSet<>(Arrays.asList(
            "center", "left", "right", ""));

    private static final Set<String> V_ALIGN_VALUES = new HashSet<>(Arrays.asList(
            "middle", "center", "top", "bottom", ""));

    private static final Set<String> FILL_COLOR_VALUES = new HashSet<>(Arrays.asList(
            "noFill", "solid", "gradient", "palette"));

    private static final Set<String> TARGET_VALUES = new HashSet<>(Arrays.asList(
            "new-window", "same-window", "popup"));

    private static final Set<String> EXECUTE_WORKFLOW_VALUES = new HashSet<>(Arrays.asList(
            "atOnce", "afterConfirmation"));

    private static final Set<String> WHITE_SPACE_VALUES = new HashSet<>(Arrays.asList(
            "normal", ""));

    private static final Set<String> TEXT_DISPLAY_VALUES = new HashSet<>(Arrays.asList(
            "actual", "percentage", "fraction",
            "Percentage against total value", "Percentage against a number",
            "Fraction with total value in denominator", "Field Value"));

    private static final Set<String> RANKING_VALUES = new HashSet<>(Arrays.asList(
            "default", "defaultInReverse"));

    private static final Set<String> COUNT_FOR_VALUES = new HashSet<>(Arrays.asList(
            "all", "open", "closed"));

    private static final Set<String> NUMBER_SCALE_VALUES = new HashSet<>(Arrays.asList(
            "none", "K", "M", "B"));

    private static final Set<String> THOUSANDS_SEP_VALUES = new HashSet<>(Arrays.asList(
            ".", ",", " ", "", "DOT", "COMMA", "COMMA_IND", "SPACE", "QUOT", "LOCALE", "NONE"));

    private static final Set<String> DECIMAL_SEP_VALUES = new HashSet<>(Arrays.asList(
            ".", ",", "DOT", "COMMA"));

    private static final Set<String> BG_REPEAT_VALUES = new HashSet<>(Arrays.asList(
            "repeat", "repeat-y", "repeat-x", "no-repeat", "initial",
            "repeat repeat", "no-repeat no-repeat"));

    private static final Set<String> BG_POSITION_VALUES = new HashSet<>(Arrays.asList(
            "fill", "fit", "tile"));

    private static final Set<String> ICON_DATA_VALUES = new HashSet<>(Arrays.asList(
            "outline", "solid"));

    private static final Pattern COLOR_PATTERN = Pattern.compile(
            "(rgb|RGB|rgba|RGBA)\\([0-9,. %]*\\)" +
            "|#[a-zA-Z0-9]+" +
            "|[a-zA-Z][a-zA-Z_ ]*" +
            "|theme(:[0-9]{1,3})?" +
            "|palette[1-8]+" +
            "|gradientPalette[1-8]+" +
            "|[0-9.]+deg(, ?#[a-fA-F0-9]{3,6} ?[0-9.]+%){1,9}" +
            "|");

    private static final Pattern HEIGHT_WIDTH_PATTERN = Pattern.compile(
            "\\$\\{[0-9a-zA-Z_]*(\\.[a-zA-Z_]+\\([\"']?[0-9a-zA-Z]+[\"']?\\))?\\}" +
            "|([0-9]+(\\.[0-9]+)?)(px|%)?" +
            "|fill|auto|initial|inherit|none|");

    private static final Pattern PIXEL_PERCENT_PATTERN = Pattern.compile(
            "([0-9]+(\\.[0-9]+)?)[px%]*|");

    private static final Pattern FONT_MIN_MAX_PATTERN = Pattern.compile(
            "[1-9][0-9]?(px|rem)|[1-9]|([0-9]+(\\.[0-9]+))(px|rem)");

    private static final Pattern MULTI_DIGIT_PATTERN = Pattern.compile("[0-9]*");

    private static final Pattern LINK_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_\\-]*");

    private static final Pattern FIELD_ID_PATTERN = Pattern.compile(
            "[0-9]+|(([0-9])+[.]([0-9])+)");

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

    private static final Set<String> ID_TITLE_GROUP_ATTRS = new HashSet<>(Arrays.asList(
            "id", "title", "titleSize", "boldTitle", "italicTitle", "titleColor",
            "titleFontFamily", "titleEnabled", "rowtitleenabled"));

    private static final Set<String> ACTION_GROUP_ATTRS = new HashSet<>(Arrays.asList(
            "functionName", "functionId", "parameters", "target", "action", "url",
            "appLinkName", "actionAppId", "componentLinkName", "actionCompId", "successMsg",
            "popupWidth", "popupHeight", "executeWorkflow", "confirmationMsg",
            "confirmButtonText", "cancelButtonText", "actionId", "actionName"));

    private static final Set<String> TEXT_PROPS_GROUP_ATTRS = new HashSet<>(Arrays.asList(
            "id", "size", "criteriaString", "DelugeCriteria", "criteria", "DelugeCriteriaIds",
            "criteriaFileId", "appId", "formId", "fieldId", "zc_dflt", "displayType",
            "displayField", "compareTo", "decimalPlaces", "isDefault", "isIndianFormat",
            "decimalSeperator", "thousandsSeperator", "numberScale"));

    private static final Set<String> BG_PROPS_GROUP_ATTRS = new HashSet<>(Arrays.asList(
            "fileId", "size", "criteria", "iconType"));

    private static final Set<String> BOARD_ALLOWED_ATTRS;

    private static final Set<String> BOARDHEADER_ALLOWED_ATTRS;

    private static final Set<String> BOARDLAYOUT_ALLOWED_ATTRS;

    private static final Set<String> PR_ALLOWED_ATTRS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "id", "vert-align", "width", "height", "max-width", "min-width", "white-space")));

    private static final Set<String> PC_ALLOWED_ATTRS;

    private static final Set<String> TEXT_ALLOWED_ATTRS;

    private static final Set<String> IMAGE_ALLOWED_ATTRS;

    private static final Set<String> BUTTON_ALLOWED_ATTRS;

    private static final Set<String> LINE_SPACER_ALLOWED_ATTRS;

    private static final Set<String> PREFIX_SUFFIX_ALLOWED_ATTRS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("value", "size", "color", "colorType", "bold", "italic")));

    static {
        Set<String> boardAttrs = new HashSet<>();
        boardAttrs.addAll(ID_TITLE_GROUP_ATTRS);
        boardAttrs.addAll(STYLE_GROUP_ATTRS);
        boardAttrs.addAll(Arrays.asList(
                "elementName",
                "appId",
                "formId",
                "appLinkName",
                "formLinkName",
                "rankBy",
                "groupById",
                "rankAggregate",
                "rankById",
                "rankOrder",
                "groupBy",
                "criteriaString",
                "criteriaFileId",
                "limit",
                "dateGrouping",
                "items",
                "layoutType"
        ));
        BOARD_ALLOWED_ATTRS = Collections.unmodifiableSet(boardAttrs);

        Set<String> headerAttrs = new HashSet<>();
        headerAttrs.addAll(ID_TITLE_GROUP_ATTRS);
        headerAttrs.addAll(STYLE_GROUP_ATTRS);
        BOARDHEADER_ALLOWED_ATTRS = Collections.unmodifiableSet(headerAttrs);

        BOARDLAYOUT_ALLOWED_ATTRS = Collections.unmodifiableSet(new HashSet<>(STYLE_GROUP_ATTRS));

        Set<String> pcAttrs = new HashSet<>();
        pcAttrs.addAll(STYLE_GROUP_ATTRS);
        pcAttrs.addAll(ACTION_GROUP_ATTRS);
        pcAttrs.addAll(Arrays.asList("id", "contentType", "max-width"));
        PC_ALLOWED_ATTRS = Collections.unmodifiableSet(pcAttrs);

        Set<String> textAttrs = new HashSet<>();
        textAttrs.addAll(STYLE_GROUP_ATTRS);
        textAttrs.addAll(ACTION_GROUP_ATTRS);
        textAttrs.addAll(TEXT_PROPS_GROUP_ATTRS);
        textAttrs.addAll(Arrays.asList(
                "value", "presetId", "variableId", "white-space", "type", "module",
                "viewId", "deptId", "connectionId", "connectionLinkName",
                "portalId", "projectId", "countFor", "projectType",
                "resourceId", "worksheetName", "cellAddress", "namedRange",
                "displayOption", "displayValue", "link", "trueLabel", "falseLabel",
                "linkToView", "delimiter", "numOfLines", "lineHeight",
                "renderAsHtml", "criteriaRule", "ranking"));
        TEXT_ALLOWED_ATTRS = Collections.unmodifiableSet(textAttrs);

        Set<String> imageAttrs = new HashSet<>();
        imageAttrs.addAll(STYLE_GROUP_ATTRS);
        imageAttrs.addAll(ACTION_GROUP_ATTRS);
        imageAttrs.addAll(BG_PROPS_GROUP_ATTRS);
        imageAttrs.addAll(Arrays.asList("type", "value", "id", "unicodeValue"));
        IMAGE_ALLOWED_ATTRS = Collections.unmodifiableSet(imageAttrs);

        Set<String> buttonAttrs = new HashSet<>();
        buttonAttrs.addAll(STYLE_GROUP_ATTRS);
        buttonAttrs.addAll(ACTION_GROUP_ATTRS);
        buttonAttrs.addAll(Arrays.asList("id", "size", "text", "type", "content"));
        BUTTON_ALLOWED_ATTRS = Collections.unmodifiableSet(buttonAttrs);

        Set<String> lineSpacerAttrs = new HashSet<>();
        lineSpacerAttrs.addAll(STYLE_GROUP_ATTRS);
        lineSpacerAttrs.addAll(Arrays.asList("id", "size", "type"));
        LINE_SPACER_ALLOWED_ATTRS = Collections.unmodifiableSet(lineSpacerAttrs);
    }

    private BoardValidation() {}

    public static void validateBoard(String xmlContent, List<Diagnostic> diagnostics) {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(false);
            factory.setValidating(false);
            SAXParser saxParser = factory.newSAXParser();
            BoardHandler handler = new BoardHandler(diagnostics, xmlContent);
            saxParser.parse(new InputSource(new StringReader(xmlContent)), handler);
        } catch (SAXParseException e) {
            int line = Math.max(0, e.getLineNumber() - 1);
            int col  = Math.max(0, e.getColumnNumber() - 1);
            diagnostics.add(createDiagnostic(line, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.BOARD_PARSE_ERROR.code()));
        } catch (Exception e) {
            diagnostics.add(createDiagnostic(0, 0, 1,
                    "Board XML parse error: " + e.getMessage(), DiagnosticsCodeRegistry.BOARD_PARSE_ERROR.code()));
        }
    }

    private static final class BoardHandler extends DefaultHandler {

        private final List<Diagnostic> diagnostics;
        private final String[] lines;
        private Locator locator;
        private final Deque<String> elementStack = new ArrayDeque<>();
        private boolean boardLayoutSeen = false;

        BoardHandler(List<Diagnostic> diagnostics, String xmlContent) {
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
            diagnostics.add(createDiagnostic(line, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.BOARD_PARSE_ERROR.code()));
        }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attrs) {
            String parent = elementStack.isEmpty() ? null : elementStack.peek();
            validateChildElement(qName, parent);
            validateElementAttributes(qName, attrs);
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
            if (!boardLayoutSeen) {
                int locLine = locator != null ? Math.max(0, locator.getLineNumber() - 1) : 0;
                diagnostics.add(createDiagnostic(locLine, 0, 1,
                        "Element 'board' is missing required child element 'boardLayout'", DiagnosticsCodeRegistry.BOARD_MISSING_REQUIRED.code()));
            }
        }

        private void validateChildElement(String elem, String parent) {
            if (parent == null) {
                if (!ELEM_BOARD.equals(elem)) {
                    addError("Root element must be 'board', found '" + elem + "'", DiagnosticsCodeRegistry.BOARD_ELEMENT_NOT_ALLOWED.code());
                }
                return;
            }

            Set<String> allowed = getAllowedChildren(parent);
            if (allowed != null && !allowed.isEmpty() && !allowed.contains(elem)) {
                addError("Element '" + elem + "' is not allowed inside '<" + parent + ">'. " +
                        "Allowed: " + String.join(", ", allowed), DiagnosticsCodeRegistry.BOARD_ELEMENT_NOT_ALLOWED.code());
            }
            if (ELEM_BOARDLAYOUT.equals(elem)) {
                boardLayoutSeen = true;
            }
        }

        private static Set<String> getAllowedChildren(String parent) {
            switch (parent) {
                case ELEM_BOARD:       return BOARD_CHILDREN;
                case ELEM_BOARDHEADER: return BOARDHEADER_CHILDREN;
                case ELEM_BOARDLAYOUT: return BOARDLAYOUT_CHILDREN;
                case ELEM_PR:          return PR_CHILDREN;
                case ELEM_PC:          return PC_CHILDREN;
                case ELEM_TEXT:        return TEXT_CHILDREN;
                default:               return Collections.emptySet();
            }
        }

        private static Set<String> getAllowedAttributes(String elemName) {
            switch (elemName) {
                case ELEM_BOARD:        return BOARD_ALLOWED_ATTRS;
                case ELEM_BOARDHEADER:  return BOARDHEADER_ALLOWED_ATTRS;
                case ELEM_BOARDLAYOUT:  return BOARDLAYOUT_ALLOWED_ATTRS;
                case ELEM_PR:           return PR_ALLOWED_ATTRS;
                case ELEM_PC:           return PC_ALLOWED_ATTRS;
                case ELEM_TEXT:         return TEXT_ALLOWED_ATTRS;
                case ELEM_IMAGE:        return IMAGE_ALLOWED_ATTRS;
                case ELEM_BUTTON:       return BUTTON_ALLOWED_ATTRS;
                case ELEM_LINE:
                case ELEM_SPACER:       return LINE_SPACER_ALLOWED_ATTRS;
                case ELEM_PREFIX:
                case ELEM_SUFFIX:       return PREFIX_SUFFIX_ALLOWED_ATTRS;
                default:                return null;
            }
        }

        private void validateElementAttributes(String elemName, Attributes attrs) {
            switch (elemName) {
                case ELEM_TEXT:   checkRequired(attrs, "value", elemName); break;
                case ELEM_IMAGE:  checkRequired(attrs, "type", elemName); break;
                case ELEM_BUTTON: checkRequired(attrs, "text", elemName); break;
                case ELEM_PREFIX:
                case ELEM_SUFFIX: checkRequired(attrs, "value", elemName); break;
                default: break;
            }
            Set<String> allowedAttrs = getAllowedAttributes(elemName);
            for (int i = 0; i < attrs.getLength(); i++) {
                String attrName  = attrs.getQName(i);
                String attrValue = attrs.getValue(i);
                if (allowedAttrs != null && !allowedAttrs.contains(attrName)) {
                    int[] pos = locateAttrName(attrName);
                    diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                            "Unknown attribute '" + attrName + "' on element '<" + elemName + ">'. " +
                            "Did you mean one of: " + suggestSimilar(attrName, allowedAttrs), DiagnosticsCodeRegistry.BOARD_UNKNOWN_ATTRIBUTE.code()));
                } else {
                    validateAttr(elemName, attrName, attrValue);
                }
            }
        }

        private void checkRequired(Attributes attrs, String attrName, String elemName) {
            if (attrs.getValue(attrName) == null) {
                addError("Element '" + elemName + "' is missing required attribute '" + attrName + "'",
                        DiagnosticsCodeRegistry.BOARD_MISSING_REQUIRED.code());
            }
        }

        private void validateAttr(String elemName, String attrName, String value) {
            switch (attrName) {

                case "dateGrouping":
                    if (!DATE_GROUPING_VALUES.contains(value)) {
                        addAttrError(attrName, value, DATE_GROUPING_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "rankOrder":
                    if (!value.isEmpty() && !ORDER_VALUES.contains(value)) {
                        addAttrError(attrName, value, ORDER_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "rankAggregate":
                    if (!value.isEmpty() && !DISPLAY_VAL_VALUES.contains(value)) {
                        addAttrError(attrName, value, DISPLAY_VAL_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "layoutType":
                    if (!value.isEmpty() && !LAYOUT_TYPE_VALUES.contains(value)) {
                        addAttrError(attrName, value, LAYOUT_TYPE_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "limit":
                    if (!value.isEmpty()) {
                        try {
                            int n = Integer.parseInt(value);
                            if (n < 1 || n > 15) {
                                addAttrError(attrName, value, "integer 1-15", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                            }
                        } catch (NumberFormatException ignored) {
                            addAttrError(attrName, value, "integer 1-15", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                        }
                    }
                    break;
                case "items":
                    if (!value.isEmpty()) {
                        try {
                            int n = Integer.parseInt(value);
                            if (n < 1 || n > 3) {
                                addAttrError(attrName, value, "integer 1-3", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                            }
                        } catch (NumberFormatException ignored) {
                            addAttrError(attrName, value, "integer 1-3", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                        }
                    }
                    break;
                case "boldTitle":
                    if (!BOLD_VALUES.contains(value)) {
                        addAttrError(attrName, value, BOLD_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "italicTitle":
                    if (!ITALIC_VALUES.contains(value)) {
                        addAttrError(attrName, value, ITALIC_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "bold":
                case "italic":
                case "strike":
                case "underline":
                case "uppercase":
                case "renderAsHtml":
                case "linkToView":
                case "titleEnabled":
                case "rowtitleenabled":
                case "isDefault":
                case "isIndianFormat":
                    if (!BOOLEAN_VALUES.contains(value)) {
                        addAttrError(attrName, value, "true, false or empty", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "bgColorType":
                case "colorType":
                case "borderColorType":
                    if (!FILL_COLOR_VALUES.contains(value)) {
                        addAttrError(attrName, value, FILL_COLOR_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "hAlign":
                    if (!H_ALIGN_VALUES.contains(value)) {
                        addAttrError(attrName, value, H_ALIGN_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "vAlign":
                case "vert-align":
                    if (!V_ALIGN_VALUES.contains(value)) {
                        addAttrError(attrName, value, V_ALIGN_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "thousandsSeperator":
                    if (!THOUSANDS_SEP_VALUES.contains(value)) {
                        addAttrError(attrName, value, THOUSANDS_SEP_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "decimalSeperator":
                    if (!DECIMAL_SEP_VALUES.contains(value)) {
                        addAttrError(attrName, value, DECIMAL_SEP_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "numberScale":
                    if (!NUMBER_SCALE_VALUES.contains(value)) {
                        addAttrError(attrName, value, NUMBER_SCALE_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "decimalPlaces":
                    if (!value.isEmpty()) {
                        try {
                            int n = Integer.parseInt(value);
                            if (n < 0 || n > 3) {
                                addAttrError(attrName, value, "integer 0-3", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                            }
                        } catch (NumberFormatException ignored) {
                            addAttrError(attrName, value, "integer 0-3", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                        }
                    }
                    break;

                case "displayType":
                    if (!TEXT_DISPLAY_VALUES.contains(value)) {
                        addAttrError(attrName, value, TEXT_DISPLAY_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "white-space":
                    if (!WHITE_SPACE_VALUES.contains(value)) {
                        addAttrError(attrName, value, WHITE_SPACE_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "iconType":
                    if (!ICON_DATA_VALUES.contains(value)) {
                        addAttrError(attrName, value, ICON_DATA_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "target":
                    if (!TARGET_VALUES.contains(value)) {
                        addAttrError(attrName, value, TARGET_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "executeWorkflow":
                    if (!EXECUTE_WORKFLOW_VALUES.contains(value)) {
                        addAttrError(attrName, value, EXECUTE_WORKFLOW_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "ranking":
                    if (!RANKING_VALUES.contains(value)) {
                        addAttrError(attrName, value, RANKING_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "countFor":
                    if (!COUNT_FOR_VALUES.contains(value)) {
                        addAttrError(attrName, value, COUNT_FOR_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "bgImageRepeat":
                    if (!BG_REPEAT_VALUES.contains(value)) {
                        addAttrError(attrName, value, BG_REPEAT_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "bgImagePosition":
                    if (!BG_POSITION_VALUES.contains(value)) {
                        addAttrError(attrName, value, BG_POSITION_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "type":
                    if (ELEM_IMAGE.equals(elemName) && !IMAGE_SRC_VALUES.contains(value)) {
                        addAttrError(attrName, value, IMAGE_SRC_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    } else if (ELEM_BUTTON.equals(elemName) && !value.isEmpty()
                            && !BTN_SHAPE_VALUES.contains(value)) {
                        addAttrError(attrName, value, BTN_SHAPE_VALUES.toString(), DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "bgColor":
                case "color":
                case "borderColor":
                case "overlayColor":
                case "titleColor":
                    if (!value.isEmpty() && !COLOR_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "valid color (hex, rgb/rgba, named, theme, palette)", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "width":
                case "height":
                case "max-width":
                case "min-width":
                case "popupWidth":
                case "popupHeight":
                    if (!value.isEmpty() && !HEIGHT_WIDTH_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "valid dimension (e.g. 100px, 50%, fill, auto)", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "padding": case "margin": case "paddingLeft": case "paddingRight":
                case "paddingTop": case "paddingBottom": case "marginLeft": case "marginTop":
                case "marginRight": case "marginBottom": case "borderWidth": case "cornerRadius":
                case "borderLeftWidth": case "borderRightWidth": case "borderTopWidth":
                case "borderBottomWidth": case "itemGap":
                    if (!value.isEmpty() && !PIXEL_PERCENT_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "valid pixel/percentage value (e.g. 10px, 5%)", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "size":
                    if ((ELEM_TEXT.equals(elemName) || ELEM_PREFIX.equals(elemName)
                            || ELEM_SUFFIX.equals(elemName) || ELEM_BUTTON.equals(elemName))
                            && !value.isEmpty()
                            && !FONT_MIN_MAX_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "valid font size (e.g. 12px, 1.5rem)", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "titleSize":
                    if (!value.isEmpty() && !FONT_MIN_MAX_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "valid font size (e.g. 12px, 1.5rem)", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "appId":
                case "formId":
                case "functionId":
                case "actionCompId":
                case "actionAppId":
                case "presetId":
                case "variableId":
                case "connectionId":
                case "portalId":
                case "projectId":
                case "numOfLines":
                case "lineHeight":
                case "criteriaFileId":
                    if (!value.isEmpty() && !MULTI_DIGIT_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "numeric value", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "groupById":
                    if (!value.isEmpty() && !FIELD_ID_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "field ID (number or decimal)", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "appLinkName":
                case "formLinkName":
                case "componentLinkName":
                case "connectionLinkName":
                    if (!value.isEmpty() && !LINK_NAME_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "link name (alphanumeric, hyphens, underscores)", DiagnosticsCodeRegistry.BOARD_INVALID_ATTRIBUTE_VALUE.code());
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

        private void addError(String message, String code) {
            int locLine = locator != null ? Math.max(0, locator.getLineNumber() - 1) : 0;
            String currentElem = elementStack.isEmpty() ? null : elementStack.peek();
            if (currentElem != null) {
                java.util.regex.Pattern p = java.util.regex.Pattern.compile(
                        "<" + java.util.regex.Pattern.quote(currentElem) + "[\\s>/]");
                for (int i = Math.min(locLine, lines.length - 1); i >= Math.max(0, locLine - 50); i--) {
                    java.util.regex.Matcher m = p.matcher(lines[i]);
                    if (m.find()) {
                        int start = m.start() + 1;
                        diagnostics.add(createDiagnostic(i, start, start + currentElem.length(), message, code));
                        return;
                    }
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
