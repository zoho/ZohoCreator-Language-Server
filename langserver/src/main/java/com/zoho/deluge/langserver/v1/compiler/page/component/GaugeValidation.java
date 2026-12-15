package com.zoho.deluge.langserver.v1.compiler.page.component;

import com.zoho.deluge.langserver.v1.compiler.CriteriaValidator;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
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

public final class GaugeValidation {

    private static final String ELEM_GAUGE        = "gauge";
    private static final String ELEM_TARGET       = "target";
    private static final String ELEM_RANGES       = "ranges";
    private static final String ELEM_RANGE        = "range";
    private static final String ELEM_MAXIMUMVALUE = "maximumvalue";

    private static final Set<String> GAUGE_CHILDREN = new HashSet<>(Arrays.asList(
            ELEM_TARGET, ELEM_RANGES, ELEM_MAXIMUMVALUE));

    private static final Set<String> RANGES_CHILDREN = Collections.singleton(ELEM_RANGE);

    private static final Set<String> BOOLEAN_VALUES = new HashSet<>(Arrays.asList(
            "true", "false", ""));

    private static final Set<String> BOLD_VALUES = new HashSet<>(Arrays.asList(
            "true", "false", "600", "400"));

    private static final Set<String> ITALIC_VALUES = new HashSet<>(Arrays.asList(
            "true", "false", "italic", "normal"));

    private static final Set<String> DISPLAY_VAL_VALUES = new HashSet<>(Arrays.asList(
            "sum", "min", "max", "median", "avg", "count", "distinctCount"));

    private static final Set<String> GAUGE_DISPLAY_VALUES = new HashSet<>(Arrays.asList(
            "gauge-sum", "gauge-min", "gauge-max", "gauge-median",
            "gauge-avg", "gauge-count", "gauge-distinctCount"));

    private static final Pattern SINGLE_DIGIT_PATTERN = Pattern.compile("[1-9]");

    private static final Pattern GAUGE_VALUE_PATTERN = Pattern.compile(
            "|[0-9]+(\\.[0-9]+)?|\\$\\{[0-9a-zA-Z_]*(\\.[a-zA-Z_]+\\([\"']?[0-9a-zA-Z]+[\"']?\\))?\\}");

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

    private static final Pattern FONT_FAMILY_PATTERN = Pattern.compile("[a-zA-Z\\s\\-,_]*");

    private static final Pattern MULTI_DIGIT_PATTERN = Pattern.compile("[0-9]*");

    private static final Pattern DOLLAR_BRACE_PATTERN = Pattern.compile("\\$\\{([^}]+)\\}");

    private static final Pattern LINK_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_\\-]*");

    private static final Pattern HEIGHT_WIDTH_PATTERN = Pattern.compile(
            "\\$\\{[0-9a-zA-Z_]*(\\.[a-zA-Z_]+\\([\"']?[0-9a-zA-Z]+[\"']?\\))?\\}" +
            "|([0-9]+(\\.[0-9]+)?)(px|%)?" +
            "|fill|auto|initial|inherit|none|");

    private static final Set<String> FILL_COLOR_VALUES = new HashSet<>(Arrays.asList(
            "noFill", "solid", "gradient", "palette"));

    private static final Set<String> NUMBER_SCALE_VALUES = new HashSet<>(Arrays.asList(
            "none", "K", "M", "B"));

    private static final Set<String> TEXT_DISPLAY_VALUES = new HashSet<>(Arrays.asList(
            "actual", "percentage", "fraction",
            "Percentage against total value", "Percentage against a number",
            "Fraction with total value in denominator", "Field Value"));

    private static final Set<String> THOUSANDS_SEP_VALUES = new HashSet<>(Arrays.asList(
            ".", ",", " ", "", "DOT", "COMMA", "COMMA_IND", "SPACE", "QUOT", "LOCALE", "NONE"));

    private static final Set<String> DECIMAL_SEP_VALUES = new HashSet<>(Arrays.asList(
            ".", ",", "DOT", "COMMA"));

    private static final Set<String> TEXT_PROPS_GROUP_ATTRS = new HashSet<>(Arrays.asList(
            "id", "size", "criteriaString", "DelugeCriteria", "criteria", "DelugeCriteriaIds",
            "criteriaFileId", "appId", "formId", "fieldId", "zc_dflt", "displayType",
            "displayField", "compareTo", "decimalPlaces", "isDefault", "isIndianFormat",
            "decimalSeperator", "thousandsSeperator", "numberScale"));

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

    private static final Set<String> GAUGE_ALLOWED_ATTRS;

    private static final Set<String> INNER_GAUGE_ALLOWED_ATTRS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "value", "size", "color", "fontFamily", "bold", "italic"
            )));

    private static final Set<String> INNER_RANGE_ALLOWED_ATTRS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("color", "width")));

    static {
        Set<String> attrs = new HashSet<>();
        attrs.addAll(TEXT_PROPS_GROUP_ATTRS);
        attrs.addAll(STYLE_GROUP_ATTRS);
        attrs.addAll(Arrays.asList(
                "elementName",
                "value",
                "title",
                "titleSize",
                "boldTitle",
                "italicTitle",
                "titleColor",
                "titleFontFamily",
                "titleEnabled",
                "rowtitleenabled",
                "displayVal",
                "displayId",
                "maxVal",
                "theme",
                "targetVal",
                "type",
                "targetColor",
                "filledColor",
                "nonFilledColor",
                "needleColor",
                "markerColor",
                "appLinkName",
                "formLinkName",
                "fieldName",
                "importedTemplate"
        ));
        GAUGE_ALLOWED_ATTRS = Collections.unmodifiableSet(attrs);
    }

    private GaugeValidation() {}

    public static void validateGauge(String xmlContent, List<Diagnostic> diagnostics) {
        validateGauge(xmlContent, diagnostics, null);
    }

    public static void validateGauge(String xmlContent, List<Diagnostic> diagnostics,
                                     AppSymbolTable appSymbolTable) {
        validateGauge(xmlContent, diagnostics, appSymbolTable, null);
    }

    public static void validateGauge(String xmlContent, List<Diagnostic> diagnostics,
                                     AppSymbolTable appSymbolTable, java.net.URI documentURI) {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(false);
            factory.setValidating(false);
            SAXParser saxParser = factory.newSAXParser();
            GaugeHandler handler = new GaugeHandler(diagnostics, xmlContent, appSymbolTable, documentURI);
            saxParser.parse(new InputSource(new StringReader(xmlContent)), handler);
        } catch (SAXParseException e) {
            int line = Math.max(0, e.getLineNumber() - 1);
            int col  = Math.max(0, e.getColumnNumber() - 1);
            diagnostics.add(createDiagnostic(line, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.GAUGE_PARSE_ERROR.code()));
        } catch (Exception e) {
            diagnostics.add(createDiagnostic(0, 0, 1,
                    "Gauge XML parse error: " + e.getMessage(), DiagnosticsCodeRegistry.GAUGE_PARSE_ERROR.code()));
        }
    }

    private static final class GaugeHandler extends DefaultHandler {

        private final List<Diagnostic> diagnostics;
        private final String[] lines;
        private Locator locator;
        private final Deque<String> elementStack = new ArrayDeque<>();

        private int  gaugeType  = -1;
        private boolean seenTarget = false;
        private final AppSymbolTable appSymbolTable;
        private String currentFormLinkName;

        private final java.net.URI documentURI;

        GaugeHandler(List<Diagnostic> diagnostics, String xmlContent, AppSymbolTable appSymbolTable,
                     java.net.URI documentURI) {
            this.diagnostics = diagnostics;
            this.lines = xmlContent.split("\n", -1);
            this.appSymbolTable = appSymbolTable;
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

        @Override public void setDocumentLocator(Locator locator) { this.locator = locator; }
        @Override public void error(SAXParseException e) { addXmlError(e); }
        @Override
        public void fatalError(SAXParseException e) throws SAXParseException { throw e; }

        private void addXmlError(SAXParseException e) {
            int line = Math.max(0, e.getLineNumber() - 1);
            int col  = Math.max(0, e.getColumnNumber() - 1);
            diagnostics.add(createDiagnostic(line, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.GAUGE_PARSE_ERROR.code()));
        }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attrs) {
            String parent = elementStack.isEmpty() ? null : elementStack.peek();

            if (parent == null) {

                if (!ELEM_GAUGE.equals(qName)) {
                    addError("Root element must be 'gauge', found '" + qName + "'", qName, DiagnosticsCodeRegistry.GAUGE_ELEMENT_NOT_ALLOWED.code());
                } else {
                    validateGaugeAttributes(attrs);
                }
            } else if (ELEM_GAUGE.equals(parent)) {
                if (!GAUGE_CHILDREN.contains(qName)) {
                    addError("Element '" + qName + "' is not allowed inside '<gauge>'. " +
                            "Allowed: target, ranges, maximumvalue", qName, DiagnosticsCodeRegistry.GAUGE_ELEMENT_NOT_ALLOWED.code());
                } else if (!ELEM_RANGES.equals(qName)) {

                    if (ELEM_TARGET.equals(qName)) {
                        seenTarget = true;
                    }
                    validateInnerGaugeAttributes(qName, attrs);
                }

            } else if (ELEM_RANGES.equals(parent)) {
                if (!ELEM_RANGE.equals(qName)) {
                    addError("Element '" + qName + "' is not allowed inside '<ranges>'. " +
                            "Allowed: range", qName, DiagnosticsCodeRegistry.GAUGE_ELEMENT_NOT_ALLOWED.code());
                } else {
                    validateRangeAttributes(attrs);
                }
            } else {
                addError("Element '" + qName + "' is not allowed inside '<" + parent + ">'.",
                        qName, DiagnosticsCodeRegistry.GAUGE_ELEMENT_NOT_ALLOWED.code());
            }
            elementStack.push(qName);
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            if (ELEM_GAUGE.equals(qName) && elementStack.size() == 1) {

                if (gaugeType != 4 && !seenTarget) {
                    int line = locator != null ? Math.max(0, locator.getLineNumber() - 1) : 0;
                    diagnostics.add(createDiagnostic(line, 0, 1,
                            "<gauge> (type " + gaugeType + ") is missing a required <target> sub-element.",
                            DiagnosticsCodeRegistry.GAUGE_MISSING_REQUIRED.code()));
                }
            }
            if (!elementStack.isEmpty()) {
                elementStack.pop();
            }
        }

        private void validateGaugeAttributes(Attributes attrs) {
            this.currentFormLinkName = attrs.getValue("formLinkName");
            if (attrs.getValue("type") == null) {
                addError("Element 'gauge' is missing required attribute 'type'", ELEM_GAUGE, DiagnosticsCodeRegistry.GAUGE_MISSING_REQUIRED.code());
            } else {
                try {
                    gaugeType = Integer.parseInt(attrs.getValue("type"));
                } catch (NumberFormatException ignored) {
                    gaugeType = -1;
                }
            }

            if (attrs.getValue("value") == null) {
                String elemNameAttr = attrs.getValue("elementName");
                String elemCtx = (elemNameAttr != null && !elemNameAttr.isEmpty())
                        ? "Element '" + elemNameAttr + "'" : "gauge element";
                addError(elemCtx + " is missing required attribute 'value'. "
                        + "Add a 'value' attribute referencing the field or page variable to display.",
                        ELEM_GAUGE, DiagnosticsCodeRegistry.GAUGE_MISSING_REQUIRED.code());
            }
            for (int i = 0; i < attrs.getLength(); i++) {
                String attrName  = attrs.getQName(i);
                String attrValue = attrs.getValue(i);
                if (!GAUGE_ALLOWED_ATTRS.contains(attrName)) {
                    int[] pos = locateAttrName(attrName);
                    diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                            "Unknown attribute '" + attrName + "' on element '<gauge>'. " +
                            "Did you mean one of: " + suggestSimilar(attrName, GAUGE_ALLOWED_ATTRS), DiagnosticsCodeRegistry.GAUGE_UNKNOWN_ATTRIBUTE.code()));
                } else {
                    validateGaugeAttr(attrName, attrValue);
                }
            }
        }

        private void validateGaugeAttr(String attrName, String value) {
            switch (attrName) {
                case "type":
                    if (!SINGLE_DIGIT_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "digit 1-9", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "displayVal":
                    if (!value.isEmpty() && !DISPLAY_VAL_VALUES.contains(value)) {
                        addAttrError(attrName, value, DISPLAY_VAL_VALUES.toString(), DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "displayId":
                    if (!value.isEmpty() && !GAUGE_DISPLAY_VALUES.contains(value)) {
                        addAttrError(attrName, value, GAUGE_DISPLAY_VALUES.toString(), DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "boldTitle":
                    if (!BOLD_VALUES.contains(value)) {
                        addAttrError(attrName, value, BOLD_VALUES.toString(), DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "italicTitle":
                    if (!ITALIC_VALUES.contains(value)) {
                        addAttrError(attrName, value, ITALIC_VALUES.toString(), DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "maxVal":
                case "targetVal":
                    if (!value.isEmpty() && !GAUGE_VALUE_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "numeric value or ${expression}", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "titleColor":
                case "targetColor":
                case "filledColor":
                case "nonFilledColor":
                case "needleColor":
                case "markerColor":
                case "color":
                case "bgColor":
                case "borderColor":
                    if (!value.isEmpty() && !COLOR_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "valid color (hex, rgb/rgba, named, theme, palette)", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "titleSize":
                    if (!value.isEmpty() && !FONT_MIN_MAX_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "valid font size (e.g. 12px, 1.5rem)", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "titleFontFamily":
                case "fontFamily":
                    if (!value.isEmpty() && !FONT_FAMILY_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "font family name", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "importedTemplate":
                case "titleEnabled":
                case "rowtitleenabled":
                case "isDefault":
                case "isIndianFormat":
                case "bold":
                case "italic":
                    if (!BOOLEAN_VALUES.contains(value)) {
                        addAttrError(attrName, value, "true, false or empty", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "bgColorType":
                case "colorType":
                case "borderColorType":
                    if (!FILL_COLOR_VALUES.contains(value)) {
                        addAttrError(attrName, value, FILL_COLOR_VALUES.toString(), DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "appId":
                case "formId":
                case "criteriaFileId":
                    if (!value.isEmpty() && !MULTI_DIGIT_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "numeric value", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "appLinkName":
                case "formLinkName":
                    if (!value.isEmpty() && !LINK_NAME_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "link name (alphanumeric, hyphens, underscores)", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "numberScale":
                    if (!value.isEmpty() && !NUMBER_SCALE_VALUES.contains(value)) {
                        addAttrError(attrName, value, NUMBER_SCALE_VALUES.toString(), DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "displayType":
                    if (!TEXT_DISPLAY_VALUES.contains(value)) {
                        addAttrError(attrName, value, TEXT_DISPLAY_VALUES.toString(), DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "thousandsSeperator":
                    if (!THOUSANDS_SEP_VALUES.contains(value)) {
                        addAttrError(attrName, value, THOUSANDS_SEP_VALUES.toString(), DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "decimalSeperator":
                    if (!DECIMAL_SEP_VALUES.contains(value)) {
                        addAttrError(attrName, value, DECIMAL_SEP_VALUES.toString(), DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "decimalPlaces":
                    if (!value.isEmpty()) {
                        try {
                            int n = Integer.parseInt(value);
                            if (n < 0 || n > 3) {
                                addAttrError(attrName, value, "integer 0-3", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                            }
                        } catch (NumberFormatException ignored) {
                            addAttrError(attrName, value, "integer 0-3", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                        }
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
            int[] pos = locateAttrValue(attrName, value);
            FormSymbol form = (appSymbolTable != null && currentFormLinkName != null
                    && !currentFormLinkName.isEmpty())
                    ? appSymbolTable.getForm(currentFormLinkName) : null;
            CriteriaValidator.validatePageCriteriaString(
                    value, currentFormLinkName, form, appSymbolTable, null, diagnostics, pos[0], pos[1], documentURI);
        }

        private void validateInnerGaugeAttributes(String elemName, Attributes attrs) {

            if (attrs.getValue("value") == null) {
                addError("Sub-element '<" + elemName + ">' inside 'gauge' is missing required attribute 'value'.",
                        elemName, DiagnosticsCodeRegistry.GAUGE_MISSING_REQUIRED.code());
            }
            for (int i = 0; i < attrs.getLength(); i++) {
                String attrName  = attrs.getQName(i);
                String attrValue = attrs.getValue(i);
                if (!INNER_GAUGE_ALLOWED_ATTRS.contains(attrName)) {
                    int[] pos = locateAttrName(attrName);
                    diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                            "Unknown attribute '" + attrName + "' on element '<" + elemName + ">'. " +
                            "Allowed: " + String.join(", ", INNER_GAUGE_ALLOWED_ATTRS), DiagnosticsCodeRegistry.GAUGE_UNKNOWN_ATTRIBUTE.code()));
                } else {
                    switch (attrName) {
                        case "value":
                            if (!attrValue.isEmpty() && !GAUGE_VALUE_PATTERN.matcher(attrValue).matches()) {
                                addAttrError(attrName, attrValue,
                                        "numeric value or ${expression}", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                            }
                            break;
                        case "size":
                            if (!attrValue.isEmpty() && !FONT_MIN_MAX_PATTERN.matcher(attrValue).matches()) {
                                addAttrError(attrName, attrValue,
                                        "valid font size (e.g. 12px, 1.5rem)", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                            }
                            break;
                        case "color":
                            if (!attrValue.isEmpty() && !COLOR_PATTERN.matcher(attrValue).matches()) {
                                addAttrError(attrName, attrValue,
                                        "valid color (hex, rgb/rgba, named, theme, palette)", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                            }
                            break;
                        case "fontFamily":
                            if (!attrValue.isEmpty() && !FONT_FAMILY_PATTERN.matcher(attrValue).matches()) {
                                addAttrError(attrName, attrValue, "font family name", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                            }
                            break;
                        case "bold":
                        case "italic":
                            if (!BOOLEAN_VALUES.contains(attrValue)) {
                                addAttrError(attrName, attrValue, "true, false or empty", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                            }
                            break;
                        default:
                            break;
                    }
                }
            }
        }

        private void validateRangeAttributes(Attributes attrs) {
            for (int i = 0; i < attrs.getLength(); i++) {
                String attrName  = attrs.getQName(i);
                String attrValue = attrs.getValue(i);
                if (!INNER_RANGE_ALLOWED_ATTRS.contains(attrName)) {
                    int[] pos = locateAttrName(attrName);
                    diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                            "Unknown attribute '" + attrName + "' on element '<range>'. " +
                            "Allowed: color, width", DiagnosticsCodeRegistry.GAUGE_UNKNOWN_ATTRIBUTE.code()));
                } else {
                    switch (attrName) {
                        case "color":
                            if (!attrValue.isEmpty() && !COLOR_PATTERN.matcher(attrValue).matches()) {
                                addAttrError(attrName, attrValue,
                                        "valid color (hex, rgb/rgba, named, theme, palette)", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
                            }
                            break;
                        case "width":
                            if (!attrValue.isEmpty() && !HEIGHT_WIDTH_PATTERN.matcher(attrValue).matches()) {
                                addAttrError(attrName, attrValue,
                                        "valid dimension (e.g. 10px, 50%)", DiagnosticsCodeRegistry.GAUGE_INVALID_ATTRIBUTE_VALUE.code());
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
