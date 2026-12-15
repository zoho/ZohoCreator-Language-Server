package com.zoho.deluge.langserver.v1.compiler.page.component;

import com.zoho.deluge.langserver.v1.compiler.CriteriaValidator;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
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

public final class ReportComponentValidation {

    private static final String ELEM_REPORT = "report";

    private static final Set<String> BOOLEAN_VALUES = new HashSet<>(Arrays.asList(
            "true", "false", ""));

    private static final Set<String> STYLE_HEIGHT_VALUES = new HashSet<>(Arrays.asList(
            "auto", "custom"));

    private static final Pattern MULTI_DIGIT_PATTERN = Pattern.compile("[0-9]*");

    private static final Pattern LINK_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_\\-]*");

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

    private static final Set<String> BOOLEAN_ATTRS = new HashSet<>(Arrays.asList(
            "iszreport", "zc_Print", "zc_Export", "zc_Header", "zc_Footer",
            "zc_SecHeader", "zc_AddRec", "zc_EditRec", "zc_DelRec", "zc_DuplRec",
            "zc_EditBulkRec", "zc_BulkDelete", "zc_BulkDuplicate", "zc_SaveRec",
            "zc_Filter", "zc_Search", "zc_RetainChanges", "zc_Paging", "zc_RecLimit",
            "zc_SumRow", "zc_ColMenu", "zc_Summary", "zc_RecSelect", "zc_AltRowClr",
            "eDiscoveryError", "importedTemplate", "isCompPublished", "allowPublicAccess",
            "titleEnabled", "rowtitleenabled", "bold", "italic", "strike", "underline", "uppercase"));

    private static final Set<String> REPORT_ALLOWED_ATTRS;

    static {
        Set<String> attrs = new HashSet<>();
        attrs.addAll(ID_TITLE_GROUP_ATTRS);
        attrs.addAll(STYLE_GROUP_ATTRS);
        attrs.addAll(BOOLEAN_ATTRS);
        attrs.addAll(Arrays.asList(
                "elementName",
                "appLinkName",
                "appId",
                "linkName",
                "heightType",
                "heightValue",
                "formId",
                "criteriaIds",
                "reportId",
                "searchString",
                "criteriaString",
                "criteriaFileId",
                "appName",
                "reportName",
                "reportType",
                "toIDX"
        ));
        REPORT_ALLOWED_ATTRS = Collections.unmodifiableSet(attrs);
    }

    private ReportComponentValidation() {}

    public static void validateReportComponent(String xmlContent,
                                               AppSymbolTable appSymbolTable,
                                               String pageLinkName,
                                               List<Diagnostic> diagnostics,
                                               java.net.URI documentURI) {
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(false);
            factory.setValidating(false);
            SAXParser saxParser = factory.newSAXParser();
            ReportHandler handler = new ReportHandler(diagnostics, xmlContent, appSymbolTable, pageLinkName, documentURI);
            saxParser.parse(new InputSource(new StringReader(xmlContent)), handler);
        } catch (SAXParseException e) {
            int line = Math.max(0, e.getLineNumber() - 1);
            int col  = Math.max(0, e.getColumnNumber() - 1);
            diagnostics.add(createDiagnostic(line, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.REPORT_COMPONENT_PARSE_ERROR.code()));
        } catch (Exception e) {
            diagnostics.add(createDiagnostic(0, 0, 1,
                    "Report component XML parse error: " + e.getMessage(), DiagnosticsCodeRegistry.REPORT_COMPONENT_PARSE_ERROR.code()));
        }
    }

    private static final class ReportHandler extends DefaultHandler {

        private final List<Diagnostic> diagnostics;
        private final String[] lines;
        private final AppSymbolTable appSymbolTable;
        private final String pageLinkName;
        private Locator locator;
        private boolean rootSeen = false;
        private String currentLinkName;

        private final java.net.URI documentURI;

        ReportHandler(List<Diagnostic> diagnostics, String xmlContent,
                      AppSymbolTable appSymbolTable, String pageLinkName, java.net.URI documentURI) {
            this.diagnostics = diagnostics;
            this.lines = xmlContent.split("\n", -1);
            this.appSymbolTable = appSymbolTable;
            this.pageLinkName = pageLinkName;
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
            diagnostics.add(createDiagnostic(line, col, col + 1, e.getMessage(), DiagnosticsCodeRegistry.REPORT_COMPONENT_PARSE_ERROR.code()));
        }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attrs) {
            if (!rootSeen) {
                rootSeen = true;
                if (!ELEM_REPORT.equals(qName)) {
                    addError("Root element must be 'report', found '" + qName + "'", qName, DiagnosticsCodeRegistry.REPORT_COMPONENT_ELEMENT_NOT_ALLOWED.code());
                    return;
                }
            } else {
                addError("Element '" + qName + "' is not allowed inside '<report>'. " +
                        "The report component element must be self-closing with no child elements.",
                        qName, DiagnosticsCodeRegistry.REPORT_COMPONENT_ELEMENT_NOT_ALLOWED.code());
                return;
            }
            this.currentLinkName = attrs.getValue("linkName");
            validateAttributes(attrs);
            validateLinkNameExistence(attrs.getValue("appLinkName"), attrs.getValue("linkName"));
        }

        private void validateAttributes(Attributes attrs) {
            for (int i = 0; i < attrs.getLength(); i++) {
                String attrName  = attrs.getQName(i);
                String attrValue = attrs.getValue(i);
                if (!REPORT_ALLOWED_ATTRS.contains(attrName)) {
                    int[] pos = locateAttrName(attrName);
                    diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                            "Unknown attribute '" + attrName + "' on element '<report>'. " +
                            "Did you mean one of: " + suggestSimilar(attrName, REPORT_ALLOWED_ATTRS), DiagnosticsCodeRegistry.REPORT_COMPONENT_UNKNOWN_ATTRIBUTE.code()));
                } else {
                    validateAttr(attrName, attrValue);
                }
            }
        }

        private void validateAttr(String attrName, String value) {

            if (BOOLEAN_ATTRS.contains(attrName)) {
                if (!BOOLEAN_VALUES.contains(value)) {
                    addAttrError(attrName, value, "true, false or empty", DiagnosticsCodeRegistry.REPORT_COMPONENT_INVALID_ATTRIBUTE_VALUE.code());
                }
                return;
            }
            switch (attrName) {
                case "heightType":
                    if (!value.isEmpty() && !STYLE_HEIGHT_VALUES.contains(value)) {
                        addAttrError(attrName, value, STYLE_HEIGHT_VALUES.toString(), DiagnosticsCodeRegistry.REPORT_COMPONENT_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "appId":
                case "formId":
                case "reportId":
                case "criteriaFileId":
                    if (!value.isEmpty() && !MULTI_DIGIT_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value, "numeric value", DiagnosticsCodeRegistry.REPORT_COMPONENT_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "appLinkName":
                case "linkName":
                    if (!value.isEmpty() && !LINK_NAME_PATTERN.matcher(value).matches()) {
                        addAttrError(attrName, value,
                                "link name (alphanumeric, hyphens, underscores)", DiagnosticsCodeRegistry.REPORT_COMPONENT_INVALID_ATTRIBUTE_VALUE.code());
                    }
                    break;
                case "criteriaString":
                    validateCriteriaString(attrName, value);
                    break;
                default:
                    break;
            }
        }

        private void validateLinkNameExistence(String appLinkName, String linkName) {
            if (appSymbolTable == null || linkName == null || linkName.isEmpty()) {
                return;
            }
            if (!"thisapp".equalsIgnoreCase(appLinkName)) {
                return;
            }
            if (documentURI != null) {
                appSymbolTable.recordViewReference(documentURI, null, linkName);
            }
            if (!appSymbolTable.getAllViewNames().contains(linkName)) {
                int[] pos = locateAttrValue("linkName", linkName);
                diagnostics.add(createDiagnostic(pos[0], pos[1], pos[2],
                        "Report or view '" + linkName + "' does not exist in this application. " +
                        "Check that 'linkName' matches an existing report/view link name.",
                        DiagnosticsCodeRegistry.REPORT_COMPONENT_INVALID_ATTRIBUTE_VALUE.code()));
            }
        }

        private void validateCriteriaString(String attrName, String value) {
            int[] pos = locateAttrValue(attrName, value);
            FormSymbol form = (appSymbolTable != null && currentLinkName != null && !currentLinkName.isEmpty())
                    ? appSymbolTable.getFormForView(currentLinkName) : null;
            String formName = (form != null) ? form.getLinkName() : null;
            if (appSymbolTable != null && pageLinkName != null && documentURI != null) {
                appSymbolTable.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.PAGE_PARAMETERS, documentURI, pageLinkName);
            }
            java.util.Map<String, com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType> pageParams =
                    (appSymbolTable != null && pageLinkName != null)
                    ? appSymbolTable.getPageParameters(pageLinkName) : null;
            CriteriaValidator.validatePageCriteriaString(
                    value, formName, form, appSymbolTable, pageParams, diagnostics, pos[0], pos[1], documentURI);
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
