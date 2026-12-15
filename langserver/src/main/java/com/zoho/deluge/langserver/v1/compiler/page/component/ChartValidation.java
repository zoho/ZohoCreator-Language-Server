package com.zoho.deluge.langserver.v1.compiler.page.component;

import com.zoho.deluge.langserver.v1.compiler.CriteriaValidator;
import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes;
import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;

import java.io.StringReader;
import java.net.URI;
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

public final class ChartValidation {

    private static final String ELEM_CHART = "chart";

    private static final Set<String> CHART_TYPE_VALUES = new HashSet<>(Arrays.asList(
            "Column", "Stacked Column", "Stacked Percentage Column",
            "Bar", "Stacked Bar", "Stacked Percentage Bar",
            "Line", "Pie", "Scatter",
            "Stacked Area", "Stacked Web", "Web",
            "Area", "Donut", "Funnel", "Semi Donut"));

    private static final Set<String> HEIGHT_TYPE_VALUES = new HashSet<>(Arrays.asList(
            "auto", "custom"));

    private static final Set<String> LEGEND_POS_VALUES = new HashSet<>(Arrays.asList(
            "none", "center.top", "center.bottom",
            "left.center", "right.center"));

    private static final Set<String> DATE_GROUPING_VALUES = new HashSet<>(Arrays.asList(
            "actual", "year", "month_year", "quarter_year"));

    private static final Set<String> BOOLEAN_VALUES = new HashSet<>(Arrays.asList(
            "true", "false", ""));

    private static final Pattern MULTI_DIGIT_PATTERN = Pattern.compile("[0-9]*");

    private static final Pattern LINK_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_\\-]*");

    private static final Pattern COLOR_PATTERN = Pattern.compile(
            "(rgb|RGB|rgba|RGBA)\\([0-9,. %]*\\)" +
            "|#[a-zA-Z0-9]+" +
            "|[a-zA-Z][a-zA-Z_ ]*" +
            "|theme(:[0-9]{1,3})?" +
            "|palette[1-8]+" +
            "|gradientPalette[1-8]+" +
            "|[0-9.]+deg(, ?#[a-fA-F0-9]{3,6} ?[0-9.]+%){1,9}" +
            "|");

    private static final Pattern INTERVAL_PATTERN = Pattern.compile("[0-9]+(\\.[0-9]+)?[a-zA-Z%]*|");

    private static final Pattern DOLLAR_BRACE_PATTERN = Pattern.compile("\\$\\{([^}]+)\\}");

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

    private static final Set<String> ELEMENT_IDENTIFIERS_ATTRS = new HashSet<>(Arrays.asList(
            "elementName"));

    private static final Set<String> CHART_ALLOWED_ATTRS;

    static {
        Set<String> attrs = new HashSet<>();
        attrs.addAll(ID_TITLE_GROUP_ATTRS);
        attrs.addAll(STYLE_GROUP_ATTRS);
        attrs.addAll(ELEMENT_IDENTIFIERS_ATTRS);

        attrs.addAll(Arrays.asList(
                "type",
                "heightType",
                "heightValue",
                "appLinkName",
                "appId",
                "formLinkName",
                "formid",
                "xfield",
                "xfieldId",
                "yfields",
                "yfieldsId",
                "xtitle",
                "ytitle",
                "groupBy",
                "groupById",
                "legendPos",
                "theme",
                "DelugeCriteria",
                "DelugeCriteriaIds",
                "criteriaFileId",
                "importedTemplate",
                "underlyingReportId",
                "underlyingReport",
                "showDataLabel",
                "allowPublicAccess",
                "quickFilterIds",
                "quickFilters",
                "yAxisInterval",
                "dateGrouping"
        ));
        CHART_ALLOWED_ATTRS = Collections.unmodifiableSet(attrs);
    }

    private ChartValidation() {}

    public static void validateChart(String xmlContent, List<Diagnostic> diagnostics,
                                     FileContentsTracker fileContentsTracker, URI documentURI) {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(false);
            factory.setValidating(false);
            SAXParser saxParser = factory.newSAXParser();
            ChartHandler handler = new ChartHandler(diagnostics, xmlContent, fileContentsTracker, documentURI);
            saxParser.parse(new InputSource(new StringReader(xmlContent)), handler);
        } catch (SAXParseException e) {
            int line = Math.max(0, e.getLineNumber() - 1);
            int col  = Math.max(0, e.getColumnNumber() - 1);
            diagnostics.add(createDiagnostic(line, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.MARKUP_PARSE_ERROR.code()));
        } catch (Exception e) {
            diagnostics.add(createDiagnostic(0, 0, 1,
                    "Chart XML parse error: " + e.getMessage(), DiagnosticsCodeRegistry.MARKUP_PARSE_ERROR.code()));
        }
    }

    private static final class ChartHandler extends DefaultHandler {

        private final List<Diagnostic> diagnostics;

        private final String[] lines;
        private final FileContentsTracker fileContentsTracker;
        private final URI documentURI;
        private Locator locator;
        private boolean rootSeen = false;
        private String currentFormLinkName;

        ChartHandler(List<Diagnostic> diagnostics, String xmlContent,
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
            diagnostics.add(createDiagnostic(line, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.MARKUP_PARSE_ERROR.code()));
        }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attrs) {
            if (!rootSeen) {
                rootSeen = true;
                if (!ELEM_CHART.equals(qName)) {
                    addError("Root element must be 'chart', found '" + qName + "'", qName, DiagnosticsCodeRegistry.CHART_ELEMENT_NOT_ALLOWED.code());
                    return;
                }
            } else {

                addError("Element '" + qName + "' is not allowed inside '<chart>'. " +
                        "The chart element must be self-closing with no child elements.", qName, DiagnosticsCodeRegistry.CHART_ELEMENT_NOT_ALLOWED.code());
                return;
            }
            validateChartAttributes(attrs);
        }

        private void validateChartAttributes(Attributes attrs) {

            if (attrs.getValue("type") == null) {
                addError("Element 'chart' is missing required attribute 'type'", ELEM_CHART, DiagnosticsCodeRegistry.CHART_MISSING_REQUIRED.code());
            }

            String formLinkName  = attrs.getValue("formLinkName");
            this.currentFormLinkName = formLinkName;
            String elementName   = attrs.getValue("elementName");
            String xfield        = attrs.getValue("xfield");
            String yfields       = attrs.getValue("yfields");
            String groupBy       = attrs.getValue("groupBy");
            String quickFilters  = attrs.getValue("quickFilters");
            String dateGrouping  = attrs.getValue("dateGrouping");

            for (int i = 0; i < attrs.getLength(); i++) {
                String attrName  = attrs.getQName(i);
                String attrValue = attrs.getValue(i);
                if (!CHART_ALLOWED_ATTRS.contains(attrName)) {
                    int[] pos = locateAttrName(attrName);
                    diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                            "Unknown attribute '" + attrName + "' on element '<chart>'. " +
                            "Did you mean one of: " + suggestSimilar(attrName, CHART_ALLOWED_ATTRS), DiagnosticsCodeRegistry.CHART_UNKNOWN_ATTRIBUTE.code()));
                } else {
                    validateAttr(attrName, attrValue);
                }
            }

            if (fileContentsTracker != null && formLinkName != null && !formLinkName.isEmpty()) {
                validateChartFields(formLinkName, elementName, xfield, yfields, groupBy, quickFilters, dateGrouping);
            }
        }

        private void validateChartFields(String formLinkName, String elementName,
                                         String xfield, String yfields, String groupBy,
                                         String quickFilters, String dateGrouping) {
            fileContentsTracker.getSymbolTable().recordFormReference(documentURI, formLinkName);
            FormSymbol form = fileContentsTracker.getSymbolTable().resolveFormSymbol(formLinkName, documentURI);
            if (form == null || (form.getFields().isEmpty() && form.isFromWorkspaceScan())) {
                return;
            }

            String chartCtx = (elementName != null && !elementName.isEmpty()
                    ? "Chart '" + elementName + "' (form: '" + formLinkName + "')"
                    : "Chart (form: '" + formLinkName + "')");

            if (xfield != null && !xfield.isEmpty()) {
                validateFieldExists(form, xfield, "xfield", chartCtx);
            }

            if (yfields != null && !yfields.isEmpty()) {
                for (String entry : yfields.split(",", -1)) {
                    String[] parts = entry.split(":", 2);
                    if (parts.length == 2 && !parts[1].isEmpty()) {
                        validateFieldExists(form, parts[1].trim(), "yfields", chartCtx);
                    }
                }
            }

            if (groupBy != null && !groupBy.isEmpty()) {
                validateFieldExists(form, groupBy, "groupBy", chartCtx);
            }

            if (quickFilters != null && !quickFilters.isEmpty()) {
                for (String filterId : quickFilters.split(",", -1)) {
                    String trimmed = filterId.trim();
                    if (!trimmed.isEmpty()) {
                        validateFieldExists(form, trimmed, "quickFilters", chartCtx);
                    }
                }
            }

            if (xfield != null && !xfield.isEmpty()
                    && dateGrouping != null && !"actual".equals(dateGrouping)) {
                if (!isDateLikeField(form, xfield)) {
                    int[] pos = locateLiteralInAttr("xfield", xfield);
                    diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                            chartCtx + " - '" + xfield +
                            "' - mentioned field is not a date field. Date range is not applicable",
                            DiagnosticsCodeRegistry.CHART_INVALID_ATTRIBUTE_VALUE.code()));
                }
            }
        }

        private void validateFieldExists(FormSymbol form, String fieldName, String attrName, String chartCtx) {
            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, form.getLinkName(), fieldName);

            FieldSymbol field = form.getField(fieldName);
            if ((field == null || !fieldName.equals(field.getLinkName()))
                    && !isLookupFieldReference(form, fieldName)) {
                int[] pos = locateLiteralInAttr(attrName, fieldName);
                diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                        chartCtx + " - '" + fieldName + "' - mentioned field does not exist",
                        DiagnosticsCodeRegistry.CHART_INVALID_ATTRIBUTE_VALUE.code()));
            }
        }

        private boolean isLookupFieldReference(FormSymbol form, String fieldName) {
            int dot = fieldName.indexOf('.');
            if (dot <= 0 || dot != fieldName.lastIndexOf('.')) {
                return false;
            }
            FieldSymbol lookup = form.getField(fieldName.substring(0, dot));
            if (lookup == null || !lookup.isLookup()) {
                return false;
            }
            String lookupFormName = lookup.getLookupFormName();
            FormSymbol lookupForm = (lookupFormName == null) ? null
                    : fileContentsTracker.getSymbolTable().resolveFormSymbol(lookupFormName, documentURI);
            return lookupForm == null || lookupForm.getField(fieldName.substring(dot + 1)) != null;
        }

        private static boolean isDateLikeField(FormSymbol form, String fieldName) {
            FieldSymbol field = form.getField(fieldName);
            if (field == null) {
                return true;
            }
            String type = field.getFieldType();
            if (type == null) {
                return true;
            }
            String lower = type.toLowerCase();
            return "date".equals(lower) || "datetime".equals(lower);
        }

        private void validateAttr(String attrName, String value) {
            switch (attrName) {

                case "type":
                    if (!CHART_TYPE_VALUES.contains(value)) {
                        addAttrError(attrName, value, CHART_TYPE_VALUES.toString(), DiagnosticsCodeRegistry.CHART_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "heightType":
                    if (!value.isEmpty() && !HEIGHT_TYPE_VALUES.contains(value)) {
                        addAttrError(attrName, value, HEIGHT_TYPE_VALUES.toString(), DiagnosticsCodeRegistry.CHART_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "heightValue":

                    break;

                case "legendPos":
                    if (!LEGEND_POS_VALUES.contains(value)) {
                        addAttrError(attrName, value, LEGEND_POS_VALUES.toString(), DiagnosticsCodeRegistry.CHART_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "dateGrouping":
                    if (!DATE_GROUPING_VALUES.contains(value)) {
                        addAttrError(attrName, value, DATE_GROUPING_VALUES.toString(), DiagnosticsCodeRegistry.CHART_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "importedTemplate":
                case "showDataLabel":
                case "allowPublicAccess":
                    if (!BOOLEAN_VALUES.contains(value)) {
                        addAttrError(attrName, value, "true, false or empty", DiagnosticsCodeRegistry.CHART_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "appId":
                case "formid":
                case "criteriaFileId":
                case "underlyingReportId":
                    if (!value.isEmpty() && !MULTI_DIGIT_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "numeric value", DiagnosticsCodeRegistry.CHART_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "appLinkName":
                case "formLinkName":
                case "underlyingReport":
                    if (!value.isEmpty() && !LINK_NAME_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "link name (alphanumeric, hyphens, underscores)", DiagnosticsCodeRegistry.CHART_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "titleColor":
                case "bgColor":
                case "color":
                case "borderColor":
                    if (!value.isEmpty() && !COLOR_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "valid color (hex, rgb/rgba, named, theme, palette)", DiagnosticsCodeRegistry.CHART_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "yAxisInterval":
                    if (!value.isEmpty() && !INTERVAL_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "numeric interval value (e.g. 10, 0.5)", DiagnosticsCodeRegistry.CHART_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;

                case "DelugeCriteria":
                    validateDelugeCriteria(attrName, value);
                    break;

                default:
                    break;
            }
        }

        private static String parentPageFolder(URI uri) {
            String path = (uri == null) ? null : uri.getPath();
            int fileSlash = (path == null) ? -1 : path.lastIndexOf('/');
            if (fileSlash <= 0) {
                return null;
            }
            String pageDir = path.substring(0, fileSlash);
            if (pageDir.endsWith("/" + CreatorApplicationDirectorySchema.PAGE_CONTENT_DIR)) {
                pageDir = pageDir.substring(0, pageDir.lastIndexOf('/'));
            }
            return pageDir.substring(pageDir.lastIndexOf('/') + 1);
        }

        private void validateDelugeCriteria(String attrName, String value) {
            int[] pos = locateAttrValue(attrName, value);
            FormSymbol form = (fileContentsTracker != null && currentFormLinkName != null
                    && !currentFormLinkName.isEmpty())
                    ? fileContentsTracker.getSymbolTable().resolveFormSymbol(currentFormLinkName, documentURI)
                    : null;
            AppSymbolTable appST = (fileContentsTracker != null)
                    ? fileContentsTracker.getAppSymbolTable(documentURI) : null;
            String pageFolder = parentPageFolder(documentURI);
            java.util.Map<String, DelugeDataTypes.DataType> pageParams = (appST != null && pageFolder != null)
                    ? appST.getPageParameters(appST.pageNameForFolder(pageFolder)) : null;
            CriteriaValidator.validatePageCriteriaString(
                    value, currentFormLinkName, form, appST, pageParams, diagnostics, pos[0], pos[1], documentURI);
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
