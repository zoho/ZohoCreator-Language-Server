package com.zoho.deluge.langserver.v1.compiler.page;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;

final class PageDsSchema {

    private PageDsSchema() {}

    static final Predicate<String> ANY          = s -> true;
    static final Predicate<String> MIN_LENGTH_1 = s -> s != null && !s.isEmpty();

    static final Predicate<String> BOOLEAN     = inEnum("true", "false", "");
    static final Predicate<String> BOLD_TYPE   = inEnum("true", "false", "600", "400");
    static final Predicate<String> ITALIC_TYPE = inEnum("true", "false", "italic", "normal");

    static final Predicate<String> COLOR = matches(
        "(rgb|RGB|rgba|RGBA)[()0-9,.% ]*|#[a-zA-Z0-9]*|[a-zA-Z_ ]+|theme(:([0-9]|[1-9][0-9]|100))?|()|palette[1-8]+|gradientPalette[1-8]+|([0-9.]+deg(, ?#[a-fA-F0-9]{3,6} ?[0-9.]+%){1,9})");
    static final Predicate<String> FILL_COLOR = inEnum("noFill", "solid", "gradient", "palette");

    static final Predicate<String> H_ALIGN       = inEnum("center", "left", "right", "");
    static final Predicate<String> V_ALIGN       = inEnum("middle", "center", "top", "bottom", "");
    static final Predicate<String> BG_REPEAT     = inEnum("repeat", "repeat-y", "repeat-x", "no-repeat", "initial", "repeat repeat", "no-repeat no-repeat");
    static final Predicate<String> BG_POSITION   = inEnum("fill", "fit", "tile");
    static final Predicate<String> IMAGE_SRC     = inEnum("gallery", "weburl", "userprofile", "icon", "field", "none", "");
    static final Predicate<String> BTN_SHAPE     = inEnum("flat", "rounded");
    static final Predicate<String> STYLE_HEIGHT_T = inEnum("auto", "custom");

    static final Predicate<String> TARGET           = inEnum("new-window", "same-window", "popup");
    static final Predicate<String> REDIRECT_TARGET  = inEnum("", "new window", "same window");
    static final Predicate<String> REDIRECTION     = inEnum("none", "form", "report", "page", "url");
    static final Predicate<String> RESULT_COMPONENT = inEnum("report", "page");

    static final Predicate<String> DATE_GROUPING = inEnum("actual", "year", "month_year", "quarter_year");
    static final Predicate<String> DISPLAY_VAL   = inEnum("sum", "min", "max", "median", "avg", "count", "distinctCount");
    static final Predicate<String> GAUGE_DISPLAY = inEnum("gauge-sum", "gauge-min", "gauge-max", "gauge-median", "gauge-avg", "gauge-count", "gauge-distinctCount");
    static final Predicate<String> ORDER         = inEnum("lowestToHighest", "highestToLowest");
    static final Predicate<String> RANKING       = inEnum("default", "defaultInReverse");

    static final Predicate<String> COUNT_FOR        = inEnum("all", "open", "closed");
    static final Predicate<String> ICON_DATA        = inEnum("outline", "solid");
    static final Predicate<String> NUMBER_SCALE     = inEnum("none", "K", "M", "B");
    static final Predicate<String> TEXT_DISPLAY     = inEnum("actual", "percentage", "fraction",
            "Percentage against total value", "Percentage against a number",
            "Fraction with total value in denominator", "Field Value");
    static final Predicate<String> WHITE_SPACE      = inEnum("normal", "");
    static final Predicate<String> EXECUTE_WORKFLOW = inEnum("atOnce", "afterConfirmation");
    static final Predicate<String> SDP_MODULE       = inEnum("task", "request");
    static final Predicate<String> TYPE_VIEWER      = inEnum("AR");
    static final Predicate<String> FRAME_TYPE       = inEnum("appStudio");
    static final Predicate<String> THOUSANDS_SEP    = inEnum(".", ",", "", " ", "DOT", "COMMA", "COMMA_IND", "SPACE", "QUOT", "LOCALE", "NONE");
    static final Predicate<String> DECIMAL_SEP      = inEnum(".", ",", "DOT", "COMMA");
    static final Predicate<String> CHART_TYPE       = inEnum("Column", "Stacked Column", "Stacked Percentage Column",
            "Bar", "Stacked Bar", "Stacked Percentage Bar", "Line", "Pie", "Scatter",
            "Stacked Area", "Stacked Web", "Web", "Area", "Donut", "Funnel", "Semi Donut");
    static final Predicate<String> LAYOUT_TYPE      = matches("grid|carousel");

    static final Predicate<String> MULTI_DIGIT      = matches("[0-9]*");
    static final Predicate<String> SINGLE_DIGIT     = matches("[1-9]");
    static final Predicate<String> PIXEL_OR_PCT     = matches("([0-9]*|(([0-9])+[.]([0-9])+))+[px|%]*");
    static final Predicate<String> HEIGHT_WIDTH     = matches(
            "(\\$\\{)[0-9a-zA-Z_]*(\\.get\\([\"]?[0-9a-zA-Z]+[\"]?\\))?(\\})|([0-9]+|(([0-9])+[.]([0-9])+))+(px|%)|([0-9]+|(([0-9])+[.]([0-9])+))+|fill|auto|initial|inherit|none|()");
    static final Predicate<String> GAUGE_TARGET_MAX = matches(
            "()|([0-9]+(\\.[0-9]+)?)|(\\$\\{)[0-9a-zA-Z_]*(\\.get\\([\"]?[0-9a-zA-Z]+[\"]?\\))?(\\})");
    static final Predicate<String> INTERVAL         = GAUGE_TARGET_MAX;
    static final Predicate<String> FONT_FAMILY      = matches("[a-zA-Z\\s\\-,_]*");
    static final Predicate<String> FIELD_ID         = matches("[0-9]+|(([0-9])+[.]([0-9])+)");
    static final Predicate<String> MULTI_FIELD_ID   = matches("(([0-9]+[,]*)+|((([0-9])+[.]([0-9])+)[,]*)+)+");
    static final Predicate<String> YFIELDS_ID       = matches("(([A-z]+):([0-9]*|(([0-9])+[.]([0-9])+))[,]*)+");
    static final Predicate<String> LEGEND_POS       = matches("none|center\\.top|right\\.center|left\\.center|center\\.bottom");
    static final Predicate<String> LINK_NAME        = matches("[A-Za-z0-9_\\-]*");
    static final Predicate<String> FONT_MIN_MAX     = matches("[1-9]|[1-9](px|rem)|[1-9][0-9](px|rem)|(([0-9])+[.]([0-9])+)+(px|rem)");
    static final Predicate<String> VIEWER_MARKER    = matches("(([0-9]+[,]*)*|([A-Za-z0-9\\-_\\s]+[,]*)+)*");
    static final Predicate<String> VIEWER_DIRECT    = matches("(((\\$\\{)[0-9a-zA-Z_]*(\\}))+[,]*)*");
    static final Predicate<String> ELEMENT_NAME     = matches("[\\p{L}\\p{M}\\p{N}\\-_\\r\\t *@/\\\\!.:|~&]{1,50}");
    static final Predicate<String> SHADOW           = matches(
            "none|Thin|Light|Medium|Bold|Heavy|(-?\\d+\\.?\\d*)px\\s+(-?\\d+\\.?\\d*)px\\s+(\\d+\\.?\\d*)px\\s+(\\d+\\.?\\d*)px\\s+(#[\\da-fA-F]{3,8})");

    static final Predicate<String> DECIMAL_PLACES = intRange(0, 3);
    static final Predicate<String> PANEL_LIMIT    = intRange(1, 15);
    static final Predicate<String> ITEMS_PER_ROW  = intRange(1, 3);

    static final class AttrDef {
        final String name;
        final Predicate<String> validator;
        final boolean required;
        AttrDef(String name, Predicate<String> validator, boolean required) {
            this.name = name;
            this.validator = validator;
            this.required = required;
        }
    }

    static final class ElementDef {
        final String name;
        final Map<String, AttrDef> attrs = new LinkedHashMap<>();
        final Set<String> allowedChildren = new HashSet<>();
        final Set<String> requiredChildren = new HashSet<>();
        boolean openChildren = false;
        boolean openAttrs    = false;

        ElementDef(String name) { this.name = name; }

        ElementDef attr(String n, Predicate<String> v) { attrs.put(n, new AttrDef(n, v, false)); return this; }
        ElementDef req (String n, Predicate<String> v) { attrs.put(n, new AttrDef(n, v, true));  return this; }
        ElementDef child(String... c)                  { allowedChildren.addAll(Arrays.asList(c)); return this; }
        ElementDef requiredChild(String c)             { allowedChildren.add(c); requiredChildren.add(c); return this; }
        ElementDef with(Consumer<ElementDef> group)    { group.accept(this); return this; }
        ElementDef openChildren()                      { this.openChildren = true; return this; }
        ElementDef openAttrs()                         { this.openAttrs = true; return this; }
    }

    private static final Map<String, ElementDef> ELEMENTS = new HashMap<>();

    static ElementDef get(String name)    { return ELEMENTS.get(name); }
    static boolean    isKnown(String name) { return ELEMENTS.containsKey(name); }

    private static ElementDef def(String name) {
        ElementDef e = new ElementDef(name);
        ELEMENTS.put(name, e);
        return e;
    }

    private static final Consumer<ElementDef> ID_TITLE_GROUP = e -> e
            .attr("id",              ANY)
            .attr("title",           MIN_LENGTH_1)
            .attr("titleSize",       FONT_MIN_MAX)
            .attr("boldTitle",       BOLD_TYPE)
            .attr("italicTitle",     ITALIC_TYPE)
            .attr("titleColor",      COLOR)
            .attr("titleFontFamily", FONT_FAMILY)
            .attr("titleEnabled",    BOOLEAN)
            .attr("rowtitleenabled", BOOLEAN);

    private static final Consumer<ElementDef> ELEMENT_IDS_GROUP = e -> e
            .attr("elementName", ELEMENT_NAME);

    private static final Consumer<ElementDef> ACTION_GROUP = e -> e
            .attr("functionName",      ANY)
            .attr("functionId",        MULTI_DIGIT)
            .attr("parameters",        ANY)
            .attr("target",            TARGET)
            .attr("action",            ANY)
            .attr("url",               ANY)
            .attr("appLinkName",       LINK_NAME)
            .attr("actionAppId",       MULTI_DIGIT)
            .attr("componentLinkName", LINK_NAME)
            .attr("actionCompId",      MULTI_DIGIT)
            .attr("successMsg",        ANY)
            .attr("popupWidth",        HEIGHT_WIDTH)
            .attr("popupHeight",       HEIGHT_WIDTH)
            .attr("executeWorkflow",   EXECUTE_WORKFLOW)
            .attr("confirmationMsg",   ANY)
            .attr("confirmButtonText", ANY)
            .attr("cancelButtonText",  ANY)
            .attr("actionId",          MIN_LENGTH_1)
            .attr("actionName",        MIN_LENGTH_1);

    private static final Consumer<ElementDef> STYLE_GROUP = e -> e
            .attr("borderColor",       COLOR)
            .attr("borderColorType",   FILL_COLOR)
            .attr("cornerRadius",      PIXEL_OR_PCT)
            .attr("width",             HEIGHT_WIDTH)
            .attr("height",            HEIGHT_WIDTH)
            .attr("display",           ANY)
            .attr("min-width",         HEIGHT_WIDTH)
            .attr("background",        ANY)
            .attr("bgColorType",       FILL_COLOR)
            .attr("colorType",         FILL_COLOR)
            .attr("bgColor",           COLOR)
            .attr("bgImage",           ANY)
            .attr("bgImageRepeat",     BG_REPEAT)
            .attr("bgHorizontalAlign", H_ALIGN)
            .attr("bgVerticalAlign",   V_ALIGN)
            .attr("fontWeight",        ANY)
            .attr("fontStyle",         ANY)
            .attr("color",             COLOR)
            .attr("fontSize",          SINGLE_DIGIT)
            .attr("fontFamily",        FONT_FAMILY)
            .attr("margin",            PIXEL_OR_PCT)
            .attr("padding",           PIXEL_OR_PCT)
            .attr("paddingLeft",       PIXEL_OR_PCT)
            .attr("paddingRight",      PIXEL_OR_PCT)
            .attr("paddingTop",        PIXEL_OR_PCT)
            .attr("paddingBottom",     PIXEL_OR_PCT)
            .attr("marginLeft",        PIXEL_OR_PCT)
            .attr("marginTop",         PIXEL_OR_PCT)
            .attr("marginRight",       PIXEL_OR_PCT)
            .attr("marginBottom",      PIXEL_OR_PCT)
            .attr("borderWidth",       PIXEL_OR_PCT)
            .attr("borderLeftWidth",   PIXEL_OR_PCT)
            .attr("borderRightWidth",  PIXEL_OR_PCT)
            .attr("borderTopWidth",    PIXEL_OR_PCT)
            .attr("borderBottomWidth", PIXEL_OR_PCT)
            .attr("textAlign",         H_ALIGN)
            .attr("align",             H_ALIGN)
            .attr("bold",              BOOLEAN)
            .attr("shadow",            SHADOW)
            .attr("italic",            BOOLEAN)
            .attr("strike",            BOOLEAN)
            .attr("underline",         BOOLEAN)
            .attr("uppercase",         BOOLEAN)
            .attr("bgtype",            IMAGE_SRC)
            .attr("bgImagePosition",   BG_POSITION)
            .attr("overlayColor",      COLOR)
            .attr("itemGap",           PIXEL_OR_PCT)
            .attr("vAlign",            V_ALIGN)
            .attr("hAlign",            H_ALIGN);

    private static final Consumer<ElementDef> STYLE_HEIGHT_GROUP = e -> e
            .attr("heightType",  STYLE_HEIGHT_T)
            .attr("heightValue", HEIGHT_WIDTH);

    private static final Consumer<ElementDef> BG_PROPS_GROUP = e -> e
            .attr("fileId",   ANY)
            .attr("size",     FONT_MIN_MAX)
            .attr("criteria", ANY)
            .attr("iconType", ICON_DATA);

    private static final Consumer<ElementDef> TEXT_PROPS_GROUP = e -> e
            .attr("id",                 ANY)
            .attr("size",               FONT_MIN_MAX)
            .attr("criteriaString",     ANY)
            .attr("DelugeCriteria",     ANY)
            .attr("criteria",           ANY)
            .attr("DelugeCriteriaIds",  MULTI_FIELD_ID)
            .attr("criteriaFileId",     MULTI_DIGIT)
            .attr("appId",              MULTI_DIGIT)
            .attr("formId",             MULTI_DIGIT)
            .attr("fieldId",            MULTI_FIELD_ID)
            .attr("zc_dflt",            ANY)
            .attr("displayType",        TEXT_DISPLAY)
            .attr("displayField",       ANY)
            .attr("compareTo",          ANY)
            .attr("decimalPlaces",      DECIMAL_PLACES)
            .attr("isDefault",          BOOLEAN)
            .attr("isIndianFormat",     BOOLEAN)
            .attr("decimalSeperator",   DECIMAL_SEP)
            .attr("thousandsSeperator", THOUSANDS_SEP)
            .attr("numberScale",        NUMBER_SCALE);

    private static final Consumer<ElementDef> SEARCHBAR_BTN_GROUP = e -> e
            .attr("bold",        BOOLEAN)
            .attr("italic",      BOOLEAN)
            .attr("color",       COLOR)
            .attr("colorType",   FILL_COLOR)
            .attr("bgColor",     COLOR)
            .attr("bgColorType", FILL_COLOR)
            .attr("fontSize",    FONT_MIN_MAX);

    private static final Consumer<ElementDef> INNER_GAUGE_GROUP = e -> e
            .req ("value",      GAUGE_TARGET_MAX)
            .attr("size",       FONT_MIN_MAX)
            .attr("color",      COLOR)
            .attr("fontFamily", FONT_FAMILY)
            .attr("bold",       BOOLEAN)
            .attr("italic",     BOOLEAN);

    static {

        def("zml")
                .child("layout").requiredChild("layout")
                .openAttrs();
        def("layout")
                .child("row").requiredChild("row")
                .openAttrs();
        def("row")
                .child("column").requiredChild("column")
                .openAttrs();
        def("column")
                .child("row", "panel", "chart", "search", "form", "report", "embed",
                        "dsp", "dspZml", "panelList", "gauge", "widgets", "viewer",
                        "uiblock", "board")
                .openAttrs();

        def("dspZml").openAttrs().openChildren();

        def("panel")
                .child("pr").requiredChild("pr")
                .with(STYLE_GROUP).with(BG_PROPS_GROUP).with(ID_TITLE_GROUP).with(ELEMENT_IDS_GROUP)
                .attr("isMiniBuilderCustomized", BOOLEAN);

        def("board")
                .child("boardHeader", "boardLayout").requiredChild("boardLayout")
                .with(ID_TITLE_GROUP).with(ELEMENT_IDS_GROUP).with(STYLE_GROUP)
                .attr("appId",          MULTI_DIGIT)
                .attr("formId",         MULTI_DIGIT)
                .attr("appLinkName",    LINK_NAME)
                .attr("formLinkName",   LINK_NAME)
                .attr("rankBy",         ANY)
                .attr("groupById",      FIELD_ID)
                .attr("rankAggregate",  DISPLAY_VAL)
                .attr("rankById",       ANY)
                .attr("rankOrder",      ORDER)
                .attr("groupBy",        ANY)
                .attr("criteriaString", ANY)
                .attr("criteriaFileId", MULTI_DIGIT)
                .attr("limit",          PANEL_LIMIT)
                .attr("dateGrouping",   DATE_GROUPING)
                .attr("items",          ITEMS_PER_ROW)
                .attr("layoutType",     LAYOUT_TYPE);

        def("boardHeader")
                .child("pr").requiredChild("pr")
                .with(ID_TITLE_GROUP).with(STYLE_GROUP);
        def("boardLayout")
                .child("pr").requiredChild("pr")
                .with(STYLE_GROUP);

        def("pr")
                .child("pc").requiredChild("pc")
                .attr("id",          ANY)
                .attr("vert-align",  V_ALIGN)
                .attr("width",       HEIGHT_WIDTH)
                .attr("height",      HEIGHT_WIDTH)
                .attr("max-width",   HEIGHT_WIDTH)
                .attr("min-width",   HEIGHT_WIDTH)
                .attr("white-space", WHITE_SPACE);

        def("pc")
                .child("pr", "text", "image", "button", "line", "spacer")
                .with(STYLE_GROUP).with(ACTION_GROUP)
                .attr("id",          ANY)
                .attr("contentType", ANY)
                .attr("max-width",   HEIGHT_WIDTH);

        def("text")
                .child("prefix", "suffix")
                .with(STYLE_GROUP).with(ACTION_GROUP).with(TEXT_PROPS_GROUP)
                .req ("value",              MIN_LENGTH_1)
                .attr("presetId",           MULTI_DIGIT)
                .attr("variableId",         MULTI_DIGIT)
                .attr("white-space",        WHITE_SPACE)
                .attr("type",               ANY)
                .attr("module",             SDP_MODULE)
                .attr("viewId",             ANY)
                .attr("deptId",             ANY)
                .attr("connectionId",       MULTI_DIGIT)
                .attr("connectionLinkName", LINK_NAME)
                .attr("portalId",           MULTI_DIGIT)
                .attr("projectId",          MULTI_DIGIT)
                .attr("countFor",           COUNT_FOR)
                .attr("projectType",        ANY)
                .attr("resourceId",         ANY)
                .attr("worksheetName",      ANY)
                .attr("cellAddress",        ANY)
                .attr("namedRange",         ANY)
                .attr("displayOption",      ANY)
                .attr("displayValue",       ANY)
                .attr("link",               ANY)
                .attr("trueLabel",          ANY)
                .attr("falseLabel",         ANY)
                .attr("linkToView",         BOOLEAN)
                .attr("delimiter",          ANY)
                .attr("numOfLines",         MULTI_DIGIT)
                .attr("lineHeight",         MULTI_DIGIT)
                .attr("renderAsHtml",       BOOLEAN)
                .attr("criteriaRule",       ANY)
                .attr("ranking",            RANKING);

        def("prefix")
                .req ("value",     ANY)
                .attr("size",      FONT_MIN_MAX)
                .attr("color",     COLOR)
                .attr("colorType", FILL_COLOR)
                .attr("bold",      BOOLEAN)
                .attr("italic",    BOOLEAN);
        def("suffix")
                .req ("value",     ANY)
                .attr("size",      FONT_MIN_MAX)
                .attr("color",     COLOR)
                .attr("colorType", FILL_COLOR)
                .attr("bold",      BOOLEAN)
                .attr("italic",    BOOLEAN);

        def("button")
                .with(STYLE_GROUP).with(ACTION_GROUP)
                .attr("id",      ANY)
                .attr("size",    FONT_MIN_MAX)
                .req ("text",    MIN_LENGTH_1)
                .attr("type",    BTN_SHAPE)
                .attr("content", ANY);

        def("image")
                .with(STYLE_GROUP).with(ACTION_GROUP).with(BG_PROPS_GROUP)
                .req ("type",         IMAGE_SRC)
                .attr("value",        ANY)
                .attr("id",           ANY)
                .attr("unicodeValue", ANY);

        def("line")
                .with(STYLE_GROUP)
                .attr("id",   ANY)
                .attr("size", SINGLE_DIGIT)
                .attr("type", ANY);

        def("spacer")
                .with(STYLE_GROUP)
                .attr("id",   ANY)
                .attr("size", SINGLE_DIGIT)
                .attr("type", ANY);

        def("panelList")
                .child("pr").requiredChild("pr")
                .with(ID_TITLE_GROUP).with(STYLE_GROUP).with(BG_PROPS_GROUP)
                .attr("sort",           ANY)
                .attr("DelugeCriteria", ANY)
                .attr("limit",          ANY)
                .attr("formName",       ANY)
                .attr("groupBy",        ANY)
                .attr("columncount",    ANY)
                .attr("listType",       ANY);

        def("chart")
                .with(ID_TITLE_GROUP).with(STYLE_GROUP).with(ELEMENT_IDS_GROUP)
                .req ("type",               CHART_TYPE)
                .attr("heightType",         STYLE_HEIGHT_T)
                .attr("heightValue",        ANY)
                .attr("appLinkName",        LINK_NAME)
                .attr("appId",              MULTI_DIGIT)
                .attr("formLinkName",       LINK_NAME)
                .attr("formid",             MULTI_DIGIT)
                .attr("xfield",             ANY)
                .attr("xfieldId",           FIELD_ID)
                .attr("yfields",            ANY)
                .attr("yfieldsId",          YFIELDS_ID)
                .attr("xtitle",             ANY)
                .attr("ytitle",             ANY)
                .attr("groupBy",            ANY)
                .attr("groupById",          FIELD_ID)
                .attr("legendPos",          LEGEND_POS)
                .attr("theme",              ANY)
                .attr("DelugeCriteria",     ANY)
                .attr("DelugeCriteriaIds",  MULTI_FIELD_ID)
                .attr("criteriaFileId",     MULTI_DIGIT)
                .attr("importedTemplate",   BOOLEAN)
                .attr("underlyingReportId", MULTI_DIGIT)
                .attr("underlyingReport",   LINK_NAME)
                .attr("showDataLabel",      BOOLEAN)
                .attr("allowPublicAccess",  BOOLEAN)
                .attr("quickFilterIds",     MULTI_FIELD_ID)
                .attr("quickFilters",       ANY)
                .attr("yAxisInterval",      INTERVAL)
                .attr("dateGrouping",       DATE_GROUPING);

        def("embed")
                .with(STYLE_GROUP).with(ID_TITLE_GROUP).with(ELEMENT_IDS_GROUP)
                .req ("url",              ANY)
                .attr("frameBorder",      ANY)
                .attr("name",             ANY)
                .attr("scrolling",        ANY)
                .attr("importedTemplate", BOOLEAN);

        def("form")
                .with(STYLE_GROUP).with(ID_TITLE_GROUP).with(ELEMENT_IDS_GROUP)
                .attr("appLinkName",       LINK_NAME)
                .attr("appId",             MULTI_DIGIT)
                .attr("linkName",          LINK_NAME)
                .attr("formId",            MULTI_DIGIT)
                .attr("searchString",      ANY)
                .attr("zc_NextUrl",        ANY)
                .attr("urlCompId",         MULTI_DIGIT)
                .attr("urlAppId",          MULTI_DIGIT)
                .attr("urlType",           REDIRECTION)
                .attr("urlAppLinkName",    LINK_NAME)
                .attr("zc_OpenUrlIn",      REDIRECT_TARGET)
                .attr("zc_SubmitVal",      ANY)
                .attr("zc_SuccMsg",        ANY)
                .attr("heightType",        STYLE_HEIGHT_T)
                .attr("heightValue",       ANY)
                .attr("zc_Header",         BOOLEAN)
                .attr("zc_ResetVal",       ANY)
                .attr("importedTemplate",  BOOLEAN)
                .attr("isCompPublished",   BOOLEAN)
                .attr("allowPublicAccess", BOOLEAN);

        def("report")
                .with(STYLE_GROUP).with(ID_TITLE_GROUP).with(ELEMENT_IDS_GROUP)
                .attr("appLinkName",       LINK_NAME)
                .attr("appId",             MULTI_DIGIT)
                .attr("linkName",          LINK_NAME)
                .attr("heightType",        STYLE_HEIGHT_T)
                .attr("heightValue",       ANY)
                .attr("formId",            MULTI_DIGIT)
                .attr("iszreport",         BOOLEAN)
                .attr("criteriaIds",       ANY)
                .attr("reportId",          MULTI_DIGIT)
                .attr("zc_Print",          BOOLEAN)
                .attr("zc_Export",         BOOLEAN)
                .attr("searchString",      ANY)
                .attr("criteriaString",    ANY)
                .attr("criteriaFileId",    MULTI_DIGIT)
                .attr("zc_Header",         BOOLEAN)
                .attr("zc_Footer",         BOOLEAN)
                .attr("zc_SecHeader",      BOOLEAN)
                .attr("zc_AddRec",         BOOLEAN)
                .attr("zc_EditRec",        BOOLEAN)
                .attr("zc_DelRec",         BOOLEAN)
                .attr("zc_DuplRec",        BOOLEAN)
                .attr("zc_EditBulkRec",    BOOLEAN)
                .attr("zc_BulkDelete",     BOOLEAN)
                .attr("zc_BulkDuplicate",  BOOLEAN)
                .attr("zc_SaveRec",        BOOLEAN)
                .attr("zc_Filter",         BOOLEAN)
                .attr("zc_Search",         BOOLEAN)
                .attr("zc_RetainChanges",  BOOLEAN)
                .attr("zc_Paging",         BOOLEAN)
                .attr("zc_RecLimit",       BOOLEAN)
                .attr("zc_SumRow",         BOOLEAN)
                .attr("zc_ColMenu",        BOOLEAN)
                .attr("zc_Summary",        BOOLEAN)
                .attr("zc_RecSelect",      BOOLEAN)
                .attr("zc_AltRowClr",      BOOLEAN)
                .attr("eDiscoveryError",   BOOLEAN)
                .attr("appName",           ANY)
                .attr("reportName",        ANY)
                .attr("reportType",        ANY)
                .attr("toIDX",             ANY)
                .attr("importedTemplate",  BOOLEAN)
                .attr("isCompPublished",   BOOLEAN)
                .attr("allowPublicAccess", BOOLEAN);

        def("dsp")
                .with(STYLE_HEIGHT_GROUP).with(STYLE_GROUP).with(ID_TITLE_GROUP).with(ELEMENT_IDS_GROUP)
                .attr("htmlViewId", ANY);

        def("search")
                .child("searchbar", "searchbutton").requiredChild("searchbar")
                .with(ID_TITLE_GROUP).with(ELEMENT_IDS_GROUP).with(STYLE_GROUP)
                .attr("style",             MULTI_DIGIT)
                .attr("appId",             MULTI_DIGIT)
                .attr("reportId",          MULTI_DIGIT)
                .attr("pageId",            MULTI_DIGIT)
                .attr("parameters",        ANY)
                .attr("criteriaString",    ANY)
                .attr("DelugeCriteriaIds", MULTI_FIELD_ID)
                .attr("criteriaFileId",    MULTI_DIGIT)
                .attr("shape",             BTN_SHAPE)
                .attr("placeholder",       MIN_LENGTH_1)
                .attr("defaultValue",      MIN_LENGTH_1)
                .req ("resultComponent",   RESULT_COMPONENT)
                .attr("target",            TARGET)
                .attr("appLinkName",       LINK_NAME)
                .attr("linkName",          LINK_NAME)
                .attr("isCompPublished",   BOOLEAN)
                .attr("allowPublicAccess", BOOLEAN)
                .attr("popupWidth",        HEIGHT_WIDTH)
                .attr("popupHeight",       HEIGHT_WIDTH);

        def("searchbar")   .with(SEARCHBAR_BTN_GROUP);
        def("searchbutton").with(SEARCHBAR_BTN_GROUP);

        def("widgets")
                .with(ID_TITLE_GROUP).with(STYLE_HEIGHT_GROUP).with(STYLE_GROUP).with(ELEMENT_IDS_GROUP)
                .attr("widgetsId",            ANY)
                .attr("type",                 ANY)
                .attr("name",                 ANY)
                .attr("linkName",             LINK_NAME)
                .attr("importedTemplate",     BOOLEAN)
                .attr("installedExtensionId", ANY)
                .attr("extensionLinkName",    LINK_NAME);

        def("gauge")
                .child("target", "ranges", "maximumvalue")
                .with(STYLE_GROUP).with(TEXT_PROPS_GROUP).with(ELEMENT_IDS_GROUP)
                .req ("value",            MIN_LENGTH_1)
                .attr("title",            MIN_LENGTH_1)
                .attr("titleSize",        FONT_MIN_MAX)
                .attr("boldTitle",        BOLD_TYPE)
                .attr("italicTitle",      ITALIC_TYPE)
                .attr("titleColor",       COLOR)
                .attr("titleFontFamily",  FONT_FAMILY)
                .attr("titleEnabled",     BOOLEAN)
                .attr("rowtitleenabled",  BOOLEAN)
                .attr("displayVal",       DISPLAY_VAL)
                .attr("displayId",        GAUGE_DISPLAY)
                .attr("maxVal",           GAUGE_TARGET_MAX)
                .attr("theme",            ANY)
                .attr("targetVal",        GAUGE_TARGET_MAX)
                .req ("type",             SINGLE_DIGIT)
                .attr("targetColor",      COLOR)
                .attr("filledColor",      COLOR)
                .attr("nonFilledColor",   COLOR)
                .attr("needleColor",      COLOR)
                .attr("markerColor",      COLOR)
                .attr("appLinkName",      LINK_NAME)
                .attr("formLinkName",     LINK_NAME)
                .attr("fieldName",        ANY)
                .attr("importedTemplate", BOOLEAN);

        def("target")      .with(INNER_GAUGE_GROUP);
        def("maximumvalue").with(INNER_GAUGE_GROUP);

        def("ranges")
                .child("range").requiredChild("range");
        def("range")
                .attr("color", COLOR)
                .attr("width", HEIGHT_WIDTH);

        def("viewer")
                .with(ID_TITLE_GROUP).with(ELEMENT_IDS_GROUP)
                .attr("type",        TYPE_VIEWER)
                .attr("markerInput", VIEWER_MARKER)
                .attr("directInput", VIEWER_DIRECT)
                .attr("heightType",  STYLE_HEIGHT_T)
                .attr("heightValue", HEIGHT_WIDTH);

        def("uiblock")
                .with(ID_TITLE_GROUP).with(ELEMENT_IDS_GROUP)
                .attr("type",             FRAME_TYPE)
                .attr("importedTemplate", BOOLEAN)
                .req ("route",            MIN_LENGTH_1)
                .attr("heightType",       STYLE_HEIGHT_T)
                .attr("heightValue",      HEIGHT_WIDTH);
    }

    static String sortedList(Collection<String> items) {
        List<String> list = new ArrayList<>(items);
        list.sort(String::compareTo);
        return String.join(", ", list);
    }

    private static Predicate<String> inEnum(String... vals) {
        Set<String> set = new HashSet<>(Arrays.asList(vals));
        return set::contains;
    }

    private static Predicate<String> matches(String regex) {
        Pattern p = Pattern.compile(regex);
        return v -> p.matcher(v).matches();
    }

    private static Predicate<String> intRange(int lo, int hi) {
        return v -> {
            try {
                int n = Integer.parseInt(v.trim());
                return n >= lo && n <= hi;
            } catch (NumberFormatException ex) {
                return false;
            }
        };
    }
}
