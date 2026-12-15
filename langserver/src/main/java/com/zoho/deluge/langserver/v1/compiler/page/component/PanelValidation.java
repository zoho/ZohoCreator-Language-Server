package com.zoho.deluge.langserver.v1.compiler.page.component;

import com.zoho.deluge.langserver.v1.compiler.page.ExecuteFunctionArgs;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.CriteriaValidator;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.io.StringReader;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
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
import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BooleanExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.ParserGeneratorUtil;
import com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeErrorListener;

public final class PanelValidation {

    private static final String ELEM_PANEL  = "panel";
    private static final String ELEM_PR     = "pr";
    private static final String ELEM_PC     = "pc";
    private static final String ELEM_TEXT   = "text";
    private static final String ELEM_IMAGE  = "image";
    private static final String ELEM_BUTTON = "button";
    private static final String ELEM_LINE   = "line";
    private static final String ELEM_SPACER = "spacer";
    private static final String ELEM_PREFIX = "prefix";
    private static final String ELEM_SUFFIX = "suffix";

    private static final Set<String> PANEL_CHILDREN = Collections.singleton(ELEM_PR);
    private static final Set<String> PR_CHILDREN    = Collections.singleton(ELEM_PC);
    private static final Set<String> PC_CHILDREN    = new HashSet<>(Arrays.asList(
            ELEM_PR, ELEM_TEXT, ELEM_IMAGE, ELEM_BUTTON, ELEM_LINE, ELEM_SPACER));
    private static final Set<String> TEXT_CHILDREN  = new HashSet<>(Arrays.asList(
            ELEM_PREFIX, ELEM_SUFFIX));

    private static final Logger LOGGER = Logger.getLogger(PanelValidation.class.getName());

    private static final Pattern DOLLAR_BRACE_PATTERN = Pattern.compile("\\$\\{([^}]+)\\}");

    private static final Set<String> BOOLEAN_VALUES = new HashSet<>(Arrays.asList(
            "true", "false", ""));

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

    private static final Set<String> THOUSANDS_SEP_VALUES = new HashSet<>(Arrays.asList(
            ".", ",", " ", "", "DOT", "COMMA", "COMMA_IND", "SPACE", "QUOT", "LOCALE", "NONE"));

    private static final Set<String> DECIMAL_SEP_VALUES = new HashSet<>(Arrays.asList(
            ".", ",", "DOT", "COMMA"));

    private static final Set<String> NUMBER_SCALE_VALUES = new HashSet<>(Arrays.asList(
            "none", "K", "M", "B"));

    private static final Set<String> TEXT_DISPLAY_VALUES = new HashSet<>(Arrays.asList(
            "actual", "percentage", "fraction",
            "Percentage against total value", "Percentage against a number",
            "Fraction with total value in denominator", "Field Value"));

    private static final Set<String> WHITE_SPACE_VALUES = new HashSet<>(Arrays.asList(
            "normal", ""));

    private static final Set<String> ICON_DATA_VALUES = new HashSet<>(Arrays.asList(
            "outline", "solid"));

    private static final Set<String> TARGET_VALUES = new HashSet<>(Arrays.asList(
            "new-window", "same-window", "popup"));

    private static final Set<String> EXECUTE_WORKFLOW_VALUES = new HashSet<>(Arrays.asList(
            "atOnce", "afterConfirmation"));

    private static final Set<String> RANKING_VALUES = new HashSet<>(Arrays.asList(
            "default", "defaultInReverse"));

    private static final Set<String> COUNT_FOR_VALUES = new HashSet<>(Arrays.asList(
            "all", "open", "closed"));

    private static final Set<String> BG_REPEAT_VALUES = new HashSet<>(Arrays.asList(
            "repeat", "repeat-y", "repeat-x", "no-repeat", "initial",
            "repeat repeat", "no-repeat no-repeat"));

    private static final Set<String> BG_POSITION_VALUES = new HashSet<>(Arrays.asList(
            "fill", "fit", "tile"));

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

    private static final Set<String> ID_TITLE_GROUP_ATTRS = new HashSet<>(Arrays.asList(
            "id", "title", "titleSize", "boldTitle", "italicTitle", "titleColor",
            "titleFontFamily", "titleEnabled", "rowtitleenabled"));

    private static final Set<String> BG_PROPS_GROUP_ATTRS = new HashSet<>(Arrays.asList(
            "fileId", "size", "criteria", "iconType"));

    private static final Set<String> PANEL_ALLOWED_ATTRS;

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
        Set<String> panelAttrs = new HashSet<>();
        panelAttrs.addAll(STYLE_GROUP_ATTRS);
        panelAttrs.addAll(BG_PROPS_GROUP_ATTRS);
        panelAttrs.addAll(ID_TITLE_GROUP_ATTRS);
        panelAttrs.add("elementName");
        panelAttrs.add("isMiniBuilderCustomized");
        PANEL_ALLOWED_ATTRS = Collections.unmodifiableSet(panelAttrs);

        Set<String> pcAttrs = new HashSet<>();
        pcAttrs.addAll(STYLE_GROUP_ATTRS);
        pcAttrs.addAll(ACTION_GROUP_ATTRS);
        pcAttrs.add("id");
        pcAttrs.add("contentType");
        pcAttrs.add("max-width");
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

    private PanelValidation() {}

    public static void validatePanel(String xmlContent, List<Diagnostic> diagnostics) {
        validatePanel(xmlContent, diagnostics, null, null);
    }

    public static void validatePanel(String xmlContent, List<Diagnostic> diagnostics,
                                     FileContentsTracker fileContentsTracker, URI documentURI) {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(false);
            factory.setValidating(false);
            SAXParser saxParser = factory.newSAXParser();
            PanelHandler handler = new PanelHandler(diagnostics, xmlContent, fileContentsTracker, documentURI);
            saxParser.parse(new InputSource(new StringReader(xmlContent)), handler);
        } catch (SAXParseException e) {

            int line = Math.max(0, e.getLineNumber() - 1);
            int col  = Math.max(0, e.getColumnNumber() - 1);
            diagnostics.add(createDiagnostic(line, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.PANEL_PARSE_ERROR.code()));
        } catch (Exception e) {
            diagnostics.add(createDiagnostic(0, 0, 1,
                    "Panel XML parse error: " + e.getMessage(), DiagnosticsCodeRegistry.PANEL_PARSE_ERROR.code()));
        }
    }

    private static final class PanelHandler extends DefaultHandler {

        private final List<Diagnostic> diagnostics;

        private final String[] lines;
        private Locator locator;
        private final Deque<String> elementStack = new ArrayDeque<>();
        private final FileContentsTracker fileContentsTracker;
        private final URI documentURI;

        PanelHandler(List<Diagnostic> diagnostics, String xmlContent,
                     FileContentsTracker fileContentsTracker, URI documentURI) {
            this.diagnostics = diagnostics;
            this.lines = xmlContent.split("\n", -1);
            this.fileContentsTracker = fileContentsTracker;
            this.documentURI = documentURI;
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

        @Override
        public void setDocumentLocator(Locator locator) {
            this.locator = locator;
        }

        @Override
        public void error(SAXParseException e) {
            addXmlError(e);
        }

        @Override
        public void fatalError(SAXParseException e) throws SAXParseException {
            addXmlError(e);
            throw e;
        }

        private void addXmlError(SAXParseException e) {
            int line = Math.max(0, e.getLineNumber() - 1);
            int col  = Math.max(0, e.getColumnNumber() - 1);
            diagnostics.add(createDiagnostic(line, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.PANEL_PARSE_ERROR.code()));
        }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attrs) {
            String parent = elementStack.isEmpty() ? null : elementStack.peek();
            validateChildElement(qName, parent);
            validateElementAttributes(qName, attrs);

            if (ELEM_TEXT.equals(qName)) {
                String textType  = attrs.getValue("type");
                String criteria  = attrs.getValue("criteria");
                String valueAttr = attrs.getValue("value");
                if ("Form Data".equals(textType) && criteria != null && !criteria.isEmpty()) {
                    validateTextCriteria(criteria, valueAttr);
                }
            }
            validateExecuteFunctionArgs(attrs);
            elementStack.push(qName);
        }

        private void validateExecuteFunctionArgs(Attributes attrs) {
            String functionName = attrs.getValue("functionName");
            String attrName = attrs.getValue("parameters") != null ? "parameters" : "params";
            String parameters = attrs.getValue(attrName);
            if (!"ExecuteFunction".equalsIgnoreCase(attrs.getValue("action")) || functionName == null
                    || parameters == null || fileContentsTracker == null || documentURI == null
                    || !fileContentsTracker.isWorkspaceLoaded()) {
                return;
            }
            AppSymbolTable appTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
            if (appTable == null) {
                return;
            }

            String name = functionName.trim();
            appTable.recordFunctionReference(documentURI,
                    !appTable.hasUserFunction(name) && name.contains(".") ? name.substring(name.indexOf('.') + 1) : name);
            for (String message : ExecuteFunctionArgs.errors(appTable, functionName, parameters)) {
                int[] pos = locateAttrValue(attrName, parameters);
                diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2], message,
                        DiagnosticsCodeRegistry.ZML_FUNCTION_ARG_INVALID.code()));
            }
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            if (!elementStack.isEmpty()) {
                elementStack.pop();
            }
        }

        private void validateChildElement(String elemName, String parentName) {
            if (parentName == null) {

                if (!ELEM_PR.equals(elemName) && !ELEM_PANEL.equals(elemName)) {
                    addError("Root element must be 'pr', found '" + elemName + "'", DiagnosticsCodeRegistry.PANEL_ELEMENT_NOT_ALLOWED.code());
                }
                return;
            }
            Set<String> allowed = getAllowedChildren(parentName);
            if (allowed != null && !allowed.isEmpty() && !allowed.contains(elemName)) {
                addError("Element '" + elemName + "' is not allowed inside '" + parentName +
                        "'. Allowed: " + String.join(", ", allowed), DiagnosticsCodeRegistry.PANEL_ELEMENT_NOT_ALLOWED.code());
            }
        }

        private static Set<String> getAllowedChildren(String parent) {
            switch (parent) {
                case ELEM_PANEL:  return PANEL_CHILDREN;
                case ELEM_PR:     return PR_CHILDREN;
                case ELEM_PC:     return PC_CHILDREN;
                case ELEM_TEXT:   return TEXT_CHILDREN;
                default:          return Collections.emptySet();
            }
        }

        private static Set<String> getAllowedAttributes(String elemName) {
            switch (elemName) {
                case ELEM_PANEL:  return PANEL_ALLOWED_ATTRS;
                case ELEM_PR:     return PR_ALLOWED_ATTRS;
                case ELEM_PC:     return PC_ALLOWED_ATTRS;
                case ELEM_TEXT:   return TEXT_ALLOWED_ATTRS;
                case ELEM_IMAGE:  return IMAGE_ALLOWED_ATTRS;
                case ELEM_BUTTON: return BUTTON_ALLOWED_ATTRS;
                case ELEM_LINE:
                case ELEM_SPACER: return LINE_SPACER_ALLOWED_ATTRS;
                case ELEM_PREFIX:
                case ELEM_SUFFIX: return PREFIX_SUFFIX_ALLOWED_ATTRS;
                default:          return null;
            }
        }

        private void validateElementAttributes(String elemName, Attributes attrs) {

            switch (elemName) {
                case ELEM_TEXT:
                    checkRequired(attrs, "value", elemName);
                    break;
                case ELEM_IMAGE:
                    checkRequired(attrs, "type", elemName);
                    break;
                case ELEM_BUTTON:
                    checkRequired(attrs, "text", elemName);
                    break;
                case ELEM_PREFIX:
                case ELEM_SUFFIX:
                    checkRequired(attrs, "value", elemName);
                    break;
                default:
                    break;
            }

            Set<String> allowedAttrs = getAllowedAttributes(elemName);
            for (int i = 0; i < attrs.getLength(); i++) {
                String attrName  = attrs.getQName(i);
                String attrValue = attrs.getValue(i);
                if (allowedAttrs != null && !allowedAttrs.contains(attrName)) {
                    int[] pos = locateAttrName(attrName);
                    diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                            "Unknown attribute '" + attrName + "' on element '<" + elemName +
                            ">'. Did you mean one of: " + suggestSimilar(attrName, allowedAttrs), DiagnosticsCodeRegistry.PANEL_UNKNOWN_ATTRIBUTE.code()));
                } else {
                    validateAttr(elemName, attrName, attrValue);
                }
            }
        }

        private void checkRequired(Attributes attrs, String attrName, String elemName) {
            if (attrs.getValue(attrName) == null) {
                addError("Element '" + elemName + "' is missing required attribute '" + attrName + "'", DiagnosticsCodeRegistry.PANEL_MISSING_REQUIRED.code());
            }
        }

        private void validateAttr(String elemName, String attrName, String value) {
            switch (attrName) {

                case "bold":
                case "italic":
                case "strike":
                case "underline":
                case "uppercase":
                case "renderAsHtml":
                case "linkToView":
                case "isMiniBuilderCustomized":
                case "titleEnabled":
                case "rowtitleenabled":
                case "isDefault":
                case "isIndianFormat":
                    if (!BOOLEAN_VALUES.contains(value)) {
                        addAttrError(attrName, value, "true, false or empty", DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "bgColorType":
                case "colorType":
                case "borderColorType":
                    if (!FILL_COLOR_VALUES.contains(value)) {
                        addAttrError(attrName, value, FILL_COLOR_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "hAlign":
                    if (!H_ALIGN_VALUES.contains(value)) {
                        addAttrError(attrName, value, H_ALIGN_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "vAlign":
                case "vert-align":
                    if (!V_ALIGN_VALUES.contains(value)) {
                        addAttrError(attrName, value, V_ALIGN_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "thousandsSeperator":
                    if (!THOUSANDS_SEP_VALUES.contains(value)) {
                        addAttrError(attrName, value, THOUSANDS_SEP_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "decimalSeperator":
                    if (!DECIMAL_SEP_VALUES.contains(value)) {
                        addAttrError(attrName, value, DECIMAL_SEP_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "numberScale":
                    if (!NUMBER_SCALE_VALUES.contains(value)) {
                        addAttrError(attrName, value, NUMBER_SCALE_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "decimalPlaces":
                    if (!value.isEmpty()) {
                        try {
                            int n = Integer.parseInt(value);
                            if (n < 0 || n > 3) {
                                addAttrError(attrName, value, "integer 0–3", DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                            }
                        } catch (NumberFormatException ignored) {
                            addAttrError(attrName, value, "integer 0–3", DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                        }
                    }
                    break;

                case "displayType":
                    if (!TEXT_DISPLAY_VALUES.contains(value)) {
                        addAttrError(attrName, value, TEXT_DISPLAY_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "white-space":
                    if (!WHITE_SPACE_VALUES.contains(value)) {
                        addAttrError(attrName, value, WHITE_SPACE_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "iconType":
                    if (!ICON_DATA_VALUES.contains(value)) {
                        addAttrError(attrName, value, ICON_DATA_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "target":
                    if (!TARGET_VALUES.contains(value)) {
                        addAttrError(attrName, value, TARGET_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "executeWorkflow":
                    if (!EXECUTE_WORKFLOW_VALUES.contains(value)) {
                        addAttrError(attrName, value, EXECUTE_WORKFLOW_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "ranking":
                    if (!RANKING_VALUES.contains(value)) {
                        addAttrError(attrName, value, RANKING_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "countFor":
                    if (!COUNT_FOR_VALUES.contains(value)) {
                        addAttrError(attrName, value, COUNT_FOR_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "bgImageRepeat":
                    if (!BG_REPEAT_VALUES.contains(value)) {
                        addAttrError(attrName, value, BG_REPEAT_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "bgImagePosition":
                    if (!BG_POSITION_VALUES.contains(value)) {
                        addAttrError(attrName, value, BG_POSITION_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "type":
                    if (ELEM_IMAGE.equals(elemName)) {
                        if (!IMAGE_SRC_VALUES.contains(value)) {
                            addAttrError(attrName, value, IMAGE_SRC_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                        }
                    } else if (ELEM_BUTTON.equals(elemName) && !value.isEmpty()) {
                        if (!BTN_SHAPE_VALUES.contains(value)) {
                            addAttrError(attrName, value, BTN_SHAPE_VALUES.toString(), DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                        }
                    }
                    break;

                case "bgColor":
                case "color":
                case "borderColor":
                case "overlayColor":
                    if (!value.isEmpty() && !COLOR_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "valid color (hex, rgb/rgba, named, theme, palette)", DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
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
                                "valid dimension (e.g. 100px, 50%, fill, auto, inherit)", DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "padding":
                case "margin":
                case "paddingLeft":
                case "paddingRight":
                case "paddingTop":
                case "paddingBottom":
                case "marginLeft":
                case "marginTop":
                case "marginRight":
                case "marginBottom":
                case "borderWidth":
                case "cornerRadius":
                case "borderLeftWidth":
                case "borderRightWidth":
                case "borderTopWidth":
                case "borderBottomWidth":
                case "itemGap":
                    if (!value.isEmpty() && !PIXEL_PERCENT_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "valid pixel/percentage value (e.g. 10px, 5%)", DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "size":
                    if ((ELEM_TEXT.equals(elemName) || ELEM_PREFIX.equals(elemName)
                            || ELEM_SUFFIX.equals(elemName) || ELEM_BUTTON.equals(elemName))
                            && !value.isEmpty()
                            && !FONT_MIN_MAX_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "valid font size (e.g. 12px, 1.5rem)", DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "titleSize":
                    if (!value.isEmpty() && !FONT_MIN_MAX_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "valid font size (e.g. 12px, 1.5rem)", DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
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
                    if (!value.isEmpty() && !MULTI_DIGIT_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "numeric value", DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "appLinkName":
                case "componentLinkName":
                case "connectionLinkName":
                    if (!value.isEmpty() && !LINK_NAME_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "link name (alphanumeric, hyphens, underscores)", DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "criteria":
                case "DelugeCriteria":
                    validateDelugeCriteria(attrName, value);
                    break;

                default:
                    break;
            }
        }

        private void validateDelugeCriteria(String attrName, String value) {
            java.util.regex.Matcher m = DOLLAR_BRACE_PATTERN.matcher(value);
            while (m.find()) {
                String inner   = m.group(1);
                String matched = m.group(0);
                if (!inner.startsWith("input.")) {
                    int[] pos = locateLiteralInAttr(attrName, matched);
                    diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                            "Invalid page parameter reference '" + matched + "' in " + attrName + ". " +
                            "Use 'input." + inner + "' to reference page parameters " +
                            "(e.g. " + attrName + "='Field == input." + inner + "')",
                            DiagnosticsCodeRegistry.PANEL_INVALID_ATTRIBUTE_VALUE.code()));
                }
            }
        }

        private void validateTextCriteria(String criteria, String valueAttr) {

            String formName = extractFormLinkName(valueAttr);

            try {
                DelugeV1ApplicationParser appParser = ParserGeneratorUtil.getApplicationParser(criteria);
                BooleanExpressionContext boolExpr = appParser.booleanExpression();

                List<com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeSyntaxError> syntaxErrors =
                        ((DelugeErrorListener) appParser.getErrorListeners().get(0)).getSyntaxError();
                for (com.zoho.deluge.v1.generator.antlr4.grammar.error.DelugeSyntaxError err : syntaxErrors) {
                    int sl  = err.getStartLine() - 1;
                    int sc  = err.getStartPositionInLine();

                    int[] attrPos = locateAttrValue("criteria", criteria);
                    int reportLine = attrPos[0];
                    int reportCol  = attrPos[1] + sc;
                    diagnostics.add(createDiagnostic(reportLine, reportCol, reportCol + 1,
                            "Invalid criteria expression: " + err.getMessage(), DiagnosticsCodeRegistry.PANEL_CRITERIA_INVALID.code()));
                }

                if (syntaxErrors.isEmpty() && formName != null
                        && fileContentsTracker != null && documentURI != null) {

                    int[] attrPos = locateAttrValue("criteria", criteria);
                    List<Diagnostic> critDiagnostics = new ArrayList<>();
                    CriteriaValidator.validateBooleanExpressionFields(
                            boolExpr, formName, fileContentsTracker, critDiagnostics, documentURI);
                    for (Diagnostic d : critDiagnostics) {

                        Position s = d.getRange().getStart();
                        Position e = d.getRange().getEnd();
                        d.getRange().setStart(new Position(
                                attrPos[0] + s.getLine(), attrPos[1] + s.getCharacter()));
                        d.getRange().setEnd(new Position(
                                attrPos[0] + e.getLine(), attrPos[1] + e.getCharacter()));
                        diagnostics.add(d);
                    }
                }
            } catch (Exception ex) {
                LOGGER.log(Level.WARNING, "Failed to parse panel text criteria: " + ex.getMessage(), ex);
            }
        }

        private static String extractFormLinkName(String valueAttr) {
            if (valueAttr == null || valueAttr.isEmpty()) {
                return null;
            }
            String[] parts = valueAttr.split("\\.", -1);
            if (parts.length >= 2 && "thisapp".equalsIgnoreCase(parts[0])) {
                return parts[1];
            }
            return null;
        }

        private int[] locateLiteralInAttr(String attrName, String literal) {
            int locLine = locator != null ? locator.getLineNumber() - 1 : 0;
            java.util.regex.Pattern attrPat = java.util.regex.Pattern.compile(
                    "(?<![\\w-])" + java.util.regex.Pattern.quote(attrName) + "\\s*=");
            for (int i = Math.min(locLine, lines.length - 1); i >= Math.max(0, locLine - 50); i--) {
                java.util.regex.Matcher m = attrPat.matcher(lines[i]);
                if (m.find()) {
                    int idx = lines[i].indexOf(literal, m.end());
                    if (idx >= 0) {
                        return new int[]{i, idx, idx + literal.length()};
                    }
                    return new int[]{i, m.start(), m.start() + attrName.length()};
                }
            }
            return new int[]{locLine, 0, 1};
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
            int[] prev = new int[n + 1];
            int[] curr = new int[n + 1];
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
