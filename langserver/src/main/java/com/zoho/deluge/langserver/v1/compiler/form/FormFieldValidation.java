package com.zoho.deluge.langserver.v1.compiler.form;

import com.zoho.deluge.langserver.v1.compiler.CriteriaValidator;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable;
import com.zoho.deluge.langserver.v1.validator.FormulaFieldValidator;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CriteriaContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldAttrContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldDefContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormFieldsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormObjContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.LookupDefOptContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.LookupDisplayFormatContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.LookupDisplayOptSingleEleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.MyFetchEndlessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.NewentryContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SetvalueattrContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SetvaluesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomAllowHoursContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomHourRangeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.HourFormatContext;
import org.antlr.v4.runtime.ParserRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SortColumnContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SubformvalContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewSortByContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewSortColumnContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ZiaDefContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ZiafieldAttrContext;

public final class FormFieldValidation {

    private static final int MAX_FIELD_DISPLAY_NAME_LENGTH = 200;
    private static final int MAX_FIELD_LINK_NAME_LENGTH = 100;
    private static final int MAXCHAR_LIMIT_TEXT = 255;
    private static final int MAXCHAR_LIMIT_NUMBER = 19;
    private static final int MAXCHAR_LIMIT_DECIMAL = 16;
    private static final int MAX_LOOKUP_DISPLAY_FIELDS = 4;
    private static final int MAX_BARCODE_FIELDS = 2;

    private static final Set<String> VALID_BARCODE_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "ean-8", "ean-13", "upc-a", "upc-e", "qr code", "code-128"
    )));

    private static final Pattern VALID_FIELD_LINK_NAME =
            Pattern.compile("^[a-zA-Z]([a-zA-Z0-9_]*[a-zA-Z0-9]){0,}$");

    private static final Pattern VALID_EMAIL =
            Pattern.compile("^[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}$");

    private static final Map<String, Pattern> SYSTEM_VARIABLE_PATTERNS = new HashMap<>();
    static {

        SYSTEM_VARIABLE_PATTERNS.put("date",
                Pattern.compile("\\$\\{zoho\\.(currentdate)\\}"));

        SYSTEM_VARIABLE_PATTERNS.put("datetime",
                Pattern.compile("\\$\\{zoho\\.(currenttime|currentdate)\\}"));

        SYSTEM_VARIABLE_PATTERNS.put("time",
                Pattern.compile("\\$\\{zoho\\.(currenttime)\\}"));

        SYSTEM_VARIABLE_PATTERNS.put("email",
                Pattern.compile("\\$\\{zoho\\.(loginuserid|adminuserid)\\}"));

        Pattern textSysVarPattern = Pattern.compile(
                "\\$\\{zoho\\.(loginuserid|loginuser|adminuserid|adminuser|currenttime|currentdate|ipaddress|appname|appuri|device\\.type)\\}");
        SYSTEM_VARIABLE_PATTERNS.put("singleline", textSysVarPattern);
        SYSTEM_VARIABLE_PATTERNS.put("text", textSysVarPattern);
    }

    private static final Pattern SYSTEM_VARIABLE_TOKEN =
            Pattern.compile("\\$\\{zoho\\.[^}]*\\}");

    private static final Set<String> COMMON_FIELD_ATTRS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "type", "displayname", "column", "fieldtype", "height", "must", "private", "row",
            "tooltip", "width", "isencrypted", "personaldata", "isephi", "datasourcefield",

            "manualinput", "qrcode", "barcode", "showonload", "showgallery", "camera",
            "previewduration", "timerallowed", "switchcamera", "submitonscan",
            "annotation", "compression", "filecount"
    )));

    private static final Set<String> CURRENCY_SCRIPT_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(

            "inr", "usd", "afn", "all", "dzd", "ars", "aud", "ats", "bsd", "bhd",
            "bdt", "bbd", "bef", "bmd", "brl", "bgn", "cad", "clp", "cny", "cop",
            "crc", "hrk", "cyp", "czk", "dkk", "dem", "dop", "nlg", "xcd", "egp",
            "eek", "eur", "fjd", "fim", "frf", "grd", "hkd", "huf", "isk", "idr",
            "irr", "iqd", "iep", "ils", "itl", "jmd", "jpy", "jod", "kes", "krw",
            "kwd", "lbp", "luf", "myr", "mtl", "mur", "mxn", "mad", "nzd", "nok",
            "omr", "pkr", "pen", "php", "pln", "pte", "qar", "ron", "rol", "rub",
            "sar", "sgd", "skk", "sit", "zar", "esp", "lkr", "sdg", "sek", "chf",
            "twd", "thb", "ttd", "tnd", "try", "aed", "gbp", "veb", "vnd", "zmw",
            "gtq", "tzs", "ang", "ghs", "hnl", "mmk", "pab", "xpf", "uah", "vef",
            "ltl", "lyd", "pgk", "ugx", "kyd", "ngn", "xaf", "xof", "aoa", "byr",
            "bob", "nio", "bzd", "rsd", "pyg", "lak", "gmd", "mwk", "amd", "srd",
            "bam", "clf", "mnt", "ssp", "htg", "tjs", "uzs", "etb", "gnf", "awg",
            "khr", "djf", "gel", "nad", "syp", "yer", "rwf", "bnd", "zwg", "mga",
            "bwp", "mzn",

            "sdd",

            "dollar", "dollars",
            "rupee", "rupees"
    )));

    private static final Set<String> VALID_COUNTRY_CODES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        "af","al","dz","as","ad","ao","ai","ag","ar","am","aw","au","at","az",
        "bs","bh","bd","bb","by","be","bz","bj","bm","bt","bo","ba","bw","br",
        "io","vg","bn","bg","bf","bi","kh","cm","ca","cv","bq","ky","cf","td",
        "cl","cn","cx","cc","co","km","cd","cg","ck","cr","ci","hr","cu","cw",
        "cy","cz","dk","dj","dm","do","ec","eg","sv","gq","er","ee","et","fk",
        "fo","fj","fi","fr","gf","pf","ga","gm","ge","de","gh","gi","gr","gl",
        "gd","gp","gu","gt","gg","gn","gw","gy","ht","hn","hk","hu","is","in",
        "id","ir","iq","ie","im","il","it","jm","jp","je","jo","kz","ke","ki",
        "xk","kw","kg","la","lv","lb","ls","lr","ly","li","lt","lu","mo","mk",
        "mg","mw","my","mv","ml","mt","mh","mq","mr","mu","yt","mx","fm","md",
        "mc","mn","me","ms","ma","mz","mm","na","nr","np","nl","nc","nz","ni",
        "ne","ng","nu","nf","kp","mp","no","om","pk","pw","ps","pa","pg","py",
        "pe","ph","pl","pt","pr","qa","re","ro","ru","rw","bl","sh","kn","lc",
        "mf","pm","vc","ws","sm","st","sa","sn","rs","sc","sl","sg","sx","sk",
        "si","sb","so","za","kr","ss","es","lk","sd","sr","sj","sz","se","ch",
        "sy","tw","tj","tz","th","tl","tg","tk","to","tt","tn","tr","tm","tc",
        "tv","vi","ug","ua","ae","gb","us","uy","uz","vu","va","ve","vn","wf",
        "eh","ye","zm","zw","ax"
    )));

    private static final Set<String> VALID_FIELD_TYPES;

    static {
        Set<String> s = new HashSet<>(Arrays.asList(

                "none", "text", "password", "textarea", "email", "number", "currency", "percentage",
                "phonenumber", "checkbox", "date", "time", "picklist", "list", "plaintext", "formula",
                "float", "fromto", "upload", "decimal", "image", "url", "datetime", "grid", "richtext",
                "external", "externallink", "users", "autonumber", "name", "address", "section",
                "signature", "integration", "linkfield", "annotation", "externalselectfield", "barcode", "qrcode",
                "ar", "blueprintstage", "blueprint", "datasourceoption", "audio", "video",

                "singleline",
                "multiline",
                "decisionbox",
                "radiobuttons",
                "checkboxes",
                "upload file",
                "script",
                "zohocrm",
                "sdpod"
        ));

        s.addAll(CURRENCY_SCRIPT_TYPES);
        VALID_FIELD_TYPES = Collections.unmodifiableSet(s);
    }

    private static final Set<String> VALID_TIME_DISPLAY_OPTIONS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "hh:mm:ss", "hh:mm"
    )));

    private static final Set<String> VALID_DISPLAY_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "text", "textarea"
    )));

    private static final Set<String> VALID_SEPARATOR_FORMATS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "default", "commadotwestern", "commadotindian", "spacecomma", "dotcomma", "quotedot"
    )));

    private static final Set<String> VALID_DISPLAY_FORMATS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "plaintext", "html"
    )));

    private static final String SUPPORTED_FIELD_TYPES_MSG;

    static {
        String[] types = {
            "address", "annotation", "ar", "audio", "autonumber", "barcode", "blueprint",
            "blueprintstage", "checkbox", "checkboxes", "currency", "datasourceoption", "date",
            "datetime", "decisionbox", "decimal", "email", "external", "externallink",
            "externalselectfield", "formula", "grid", "image", "integration", "linkfield", "list",
            "multiline", "name", "number", "percentage", "phone", "picklist", "plaintext",
            "qrcode", "radiobuttons", "richtext", "script", "sdpod", "section", "signature", "singleline",
            "time", "upload", "upload file", "url", "usd", "users", "video", "zohocrm"
        };
        SUPPORTED_FIELD_TYPES_MSG = String.join(", ", types);
    }

    private static final List<String> VALID_ZIA_FIELD_TYPES = Collections.unmodifiableList(Arrays.asList(
            "Prediction", "SentimentAnalysis", "KeywordExtractor", "OCR", "ObjectDetection"
    ));

    private static final Set<String> ZIA_PICKLIST_HOST_TYPE = Collections.unmodifiableSet(
            Collections.singleton("picklist"));
    private static final Set<String> ZIA_TEXTAREA_HOST_TYPE = Collections.unmodifiableSet(
            Collections.singleton("textarea"));

    private static Set<String> allowedZiaHostFieldTypes(String ziaFieldType) {
        switch (ziaFieldType) {
            case "SentimentAnalysis":
                return ZIA_PICKLIST_HOST_TYPE;
            case "KeywordExtractor":
            case "OCR":
            case "ObjectDetection":
                return ZIA_TEXTAREA_HOST_TYPE;
            default:
                return null;
        }
    }

    private static final Set<String> ZIA_TEXT_BASEFIELD_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "text", "singleline", "textarea", "multiline"
    )));

    private static final Set<String> ZIA_OCR_BASEFIELD_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "image", "upload", "upload file"
    )));

    private static final Set<String> ZIA_IMAGE_BASEFIELD_TYPES = Collections.unmodifiableSet(
            Collections.singleton("image"));

    private static Set<String> allowedZiaBaseFieldTypes(String ziaFieldType) {
        switch (ziaFieldType) {
            case "SentimentAnalysis":
            case "KeywordExtractor":
                return ZIA_TEXT_BASEFIELD_TYPES;
            case "OCR":
                return ZIA_OCR_BASEFIELD_TYPES;
            case "ObjectDetection":
                return ZIA_IMAGE_BASEFIELD_TYPES;
            default:
                return null;
        }
    }

    private static final Set<String> LOOKUP_CAPABLE_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "picklist", "radiobuttons", "list", "checkboxes", "grid",
            "zohocrm", "sdpod", "external"
    )));

    private static final Set<String> SYSTEM_FIELDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "id", "added_user", "added_time", "modified_user", "modified_time",
            "added_user_ip_address", "modified_user_ip_address",
            "added_location", "modified_location",
            "added_user_id", "modified_user_id",
            "record_status", "zc_record_type",
            "blueprint_stage", "blueprint"
    )));

    private static final Set<String> NAME_VALID_SUBTYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "prefix", "first_name", "last_name", "suffix"
    )));

    private static final Set<String> ADDRESS_VALID_SUBTYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "address_line_1", "address_line_2", "district_city", "state_province",
            "postal_code", "country", "latitude", "longitude"
    )));

    private static final Set<String> VALID_COMPOSITE_SUBFIELDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(

            "prefix", "first_name", "last_name", "suffix",

            "address_line_1", "address_line_2", "district_city", "state_province",
            "postal_Code", "country", "latitude", "longitude"
    )));

    private static final String NAME_REQUIRED_SUBTYPE    = "first_name";
    private static final String ADDRESS_REQUIRED_SUBTYPE = "address_line_1";

    private static final Set<String> COMPOSITE_SUBFIELD_VALID_ATTRS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "type", "displayname", "visibility", "value"
    )));

    private static final Set<String> VALUE_ACCEPTING_SUBTYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "prefix", "country"
    )));

    private static final int MAX_COMPOSITE_CHOICES = 200;

    private static final Set<String> NOT_MANDATORY_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "section", "plaintext", "script", "formula", "autonumber"
    )));

    private static final Set<String> DUPLICATE_CHOICE_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "radiobuttons", "list", "checkboxes"
    )));

    private static final Set<String> VALID_DESCRIPTION_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "tooltip", "help_text", "none"
    )));

    private static final int MAX_TOOLTIP_LENGTH = 255;

    private static final List<String> VALID_ASPECT_RATIOS = Collections.unmodifiableList(Arrays.asList(
            "original", "square", "3:2", "5:3", "4:3", "5:4", "7:5", "16:9"
    ));

    private static final int MAX_ALLOWED_FILE_FORMATS = 20;

    private static final Set<String> ALLOWED_FILE_FORMATS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "zip", "7z", "gz", "ipa", "apk", "crx", "jar", "war", "tar", "rar",
            "3gp", "avi", "flv", "mov", "mkv", "mpeg", "webm", "wmv", "mp4",
            "aac", "amr", "flac", "m4a", "mp3", "ogg", "opus", "wav",
            "jpg", "jpeg", "png", "gif", "bmp", "tiff", "ico", "webp", "jp2", "avif", "heic", "heif", "jxl",
            "raw", "dng", "stl", "dwg", "shp", "dxf", "3dm", "skp",
            "doc", "docx", "dotx", "xls", "xlsx", "xlsm", "xltx", "xlsb", "xltm", "xlw", "ppt", "pptx",
            "potx", "ppsx", "mpp", "vsd", "vsdx", "pub", "pst",
            "psd", "eps", "indd", "idml", "ai", "afdesign", "ps", "ttf", "otf", "ttc",
            "msi", "deb", "dmg", "iso", "exe",
            "pdf", "epub", "xps", "odp", "ods", "odt", "pages", "numbers", "p7s", "p7m", "p12",
            "htm", "html", "xhtml", "xml", "svg", "bash", "sh", "bat", "py", "rb", "java", "js", "css",
            "json", "yaml", "log", "md", "vcf", "ics", "csv", "tsv", "ofx", "qfx",
            "txt", "rtf", "tex", "eml", "srt", "kml", "gpx", "kmz", "iges", "sql"
    )));

    private static final Map<String, Set<String>> EXTRA_VALID_ATTRS;

    static {
        Map<String, Set<String>> m = new HashMap<>();
        Set<String> maxcharInitDef = attrs("maxchar", "initialvalue", "defaultvalue");
        Set<String> maxcharInitDefFmt = attrs("maxchar", "initialvalue", "defaultvalue", "decimalplace", "format");

        m.put("singleline",   new HashSet<>(maxcharInitDef));
        m.put("email",        new HashSet<>(maxcharInitDef));
        m.put("url",          attrs("initialvalue", "maxchar"));
        m.put("multiline",    Collections.emptySet());
        m.put("richtext",     attrs("toolbar"));
        m.put("plaintext",    attrs("value"));

        m.put("number",      new HashSet<>(maxcharInitDefFmt));
        m.put("decimal",     new HashSet<>(maxcharInitDefFmt));
        m.put("percentage",  new HashSet<>(maxcharInitDefFmt));

        m.put("currency",    attrs("maxchar", "initialvalue", "defaultvalue", "decimalplace", "format"));

        Set<String> currencyAttrs = attrs("maxchar", "initialvalue", "defaultvalue", "decimalplace", "format");
        for (String code : CURRENCY_SCRIPT_TYPES) {
            m.put(code, new HashSet<>(currencyAttrs));
        }

        m.put("date",     attrs("initialvalue", "alloweddays", "allowedhours"));
        m.put("time",     attrs("initialvalue", "mins_displayinterval", "timedisplayoptions"));
        m.put("datetime", attrs("initialvalue", "alloweddays", "allowedhours",
                                "mins_displayinterval", "timedisplayoptions"));

        m.put("checkbox",    attrs("initialvalue", "searchable"));
        m.put("decisionbox", attrs("initialvalue", "searchable"));

        Set<String> choiceAttrs = attrs("maxchar", "initialvalue", "values", "othersoption",
                                        "sortorder", "layout", "advancedfieldsearch", "bidirectional", "searchable");
        m.put("picklist",     new HashSet<>(choiceAttrs));
        m.put("radiobuttons", new HashSet<>(choiceAttrs));

        Set<String> multiAttrs = attrs("values", "othersoption", "sortorder", "layout",
                                       "advancedfieldsearch", "maxrow", "autowidth",
                                       "defaultrow", "sorttype", "viewtype","bidirectional","searchable");

        Set<String> listAttrs = new HashSet<>(multiAttrs);
        listAttrs.add("initialvalue");
        m.put("list",       new HashSet<>(listAttrs));
        m.put("checkboxes", new HashSet<>(listAttrs));
        Set<String> gridAttrs = new HashSet<>(multiAttrs);
        gridAttrs.add("islinkenabled");
        m.put("grid", gridAttrs);

        m.put("image",     Collections.emptySet());
        m.put("signature", Collections.emptySet());
        m.put("video",     attrs("duration"));
        m.put("audio",     attrs("duration"));

        m.put("upload file", attrs("allowedfileformats"));

        m.put("script",    attrs("visibility", "format", "value", "displaytype"));
        m.put("autonumber",attrs("startindex"));
        m.put("name",      attrs("value"));
        m.put("address",   attrs("value", "usemap", "inlinesearch",
                                 "capture_coordinates", "adjust_using_map"));
        m.put("phone",     attrs("initialvalue", "defaultcountry", "defaultcountries", "allowedcountries"));

        m.put("users",     attrs("usertype", "module", "unique"));
        m.put("section",   attrs("visibility"));
        m.put("barcode",   attrs("barcodetype", "value"));

        m.put("qrcode",    attrs("barcodetype", "value", "displaytype"));

        m.put("zohocrm",   Collections.emptySet());
        m.put("sdpod",     Collections.emptySet());
        m.put("external",  Collections.emptySet());

        m.put("integration", attrs("integservice", "integmodule", "integfield", "datasource", "integconnection", "sortorder"));

        m.put("ar",        attrs("arsets"));

        m.put("formula",   attrs("visibility", "format", "value", "displaytype"));

        m.put("text",        new HashSet<>(maxcharInitDef));
        m.put("textarea",    Collections.emptySet());
        m.put("phonenumber", attrs("initialvalue", "defaultcountry", "defaultcountries", "allowedcountries"));

        m.put("password",  Collections.emptySet());
        m.put("float",     Collections.emptySet());
        m.put("fromto",    Collections.emptySet());

        m.put("linkfield",          attrs("arsets"));
        m.put("externallink",       Collections.emptySet());
        m.put("externalselectfield",Collections.emptySet());
        m.put("blueprintstage",     Collections.emptySet());
        m.put("blueprint",          Collections.emptySet());
        m.put("datasourceoption",   Collections.emptySet());

        m.put("annotation", Collections.emptySet());

        for (String t : new String[] {
                "singleline", "text", "email", "number", "decimal", "percentage",
                "currency", "date", "time", "datetime",
                "phone", "phonenumber", "autonumber"}) {
            Set<String> s = m.get(t);
            if (s != null) { s.add("unique"); }
        }
        for (String code : CURRENCY_SCRIPT_TYPES) {
            Set<String> s = m.get(code);
            if (s != null) { s.add("unique"); }
        }

        EXTRA_VALID_ATTRS = Collections.unmodifiableMap(m);
    }

    private static Set<String> attrs(String... keys) {
        return new HashSet<>(Arrays.asList(keys));
    }

    private FormFieldValidation() {}

    public static void validateFormFields(List<FormFieldsContext> cols, List<Diagnostic> diagnostics,
                                          FileContentsTracker fileContentsTracker, URI documentURI) {
        if (cols == null || cols.isEmpty()) {
            return;
        }
        if (cols.size() > 2) {
            FormFieldsContext extraCol = cols.get(2);
            int startLine = extraCol.getStart().getLine() - 1;
            int startIndex = extraCol.getStart().getCharPositionInLine();
            diagnostics.add(createDiagnostic(startLine, startIndex,
                    startIndex + extraCol.getStart().getText().length(),
                    "A form supports a maximum of 2 column sections", DiagnosticsCodeRegistry.FORM_TOO_MANY_COLUMN_SECTIONS.code()));
            return;
        }
        Map<String, String> fieldTypesByLinkName = collectFieldTypesByLinkName(cols);

        boolean formHasSection = fieldTypesByLinkName.containsValue("section");
        Set<String> seenFieldNames = new HashSet<>();
        int barcodeCount = 0;
        for (FormFieldsContext col : cols) {
            for (FieldDefContext fieldDef : col.fld) {
                String fieldType = getFieldType(fieldDef);
                if ("barcode".equalsIgnoreCase(fieldType) || "qrcode".equalsIgnoreCase(fieldType)) {
                    barcodeCount++;
                    if (barcodeCount > MAX_BARCODE_FIELDS && fieldDef.fieldName != null) {
                        int startLine = fieldDef.fieldName.getStart().getLine() - 1;
                        int startIndex = fieldDef.fieldName.getStart().getCharPositionInLine();
                        int endIndex = startIndex + fieldDef.fieldName.getText().length();
                        diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                                "Only " + MAX_BARCODE_FIELDS + " QR/Barcode fields are allowed per form", DiagnosticsCodeRegistry.FIELD_TOO_MANY_BARCODES.code()));
                    }
                }
                validateField(fieldDef, seenFieldNames, fieldTypesByLinkName, formHasSection, diagnostics, fileContentsTracker, documentURI);
            }
        }
    }

    private static Map<String, String> collectFieldTypesByLinkName(List<FormFieldsContext> cols) {
        Map<String, String> types = new com.zoho.deluge.langserver.v1.compiler.application.symboltable.LinkNameMap<>();
        for (FormFieldsContext col : cols) {
            for (FieldDefContext fieldDef : col.fld) {
                if (fieldDef.fieldName == null) {
                    continue;
                }

                String linkName = stripQuotes(fieldDef.fieldName.getText().trim());
                if (linkName.isEmpty()) {
                    continue;
                }
                String fieldType = getFieldType(fieldDef);
                if (fieldType != null) {
                    types.put(linkName, fieldType);
                }
            }
        }
        return types;
    }

    private static void validateField(FieldDefContext ctx, Set<String> seenFieldNames,
                                       Map<String, String> fieldTypesByLinkName, boolean formHasSection,
                                       List<Diagnostic> diagnostics,
                                       FileContentsTracker fileContentsTracker, URI documentURI) {
        if (ctx.fieldName == null) {
            return;
        }
        String fieldName = ctx.fieldName.getText();
        String fieldLinkName = stripQuotes(fieldName);
        int startLine = ctx.fieldName.getStart().getLine() - 1;
        int startIndex = ctx.fieldName.getStart().getCharPositionInLine();
        int endIndex = startIndex + fieldName.length();

        if (fieldLinkName.isEmpty()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Field link name must not be empty", DiagnosticsCodeRegistry.FIELD_LINK_NAME_EMPTY.code()));
            return;
        }

        if (!VALID_FIELD_LINK_NAME.matcher(fieldLinkName).matches()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Field link name '" + fieldLinkName + "' is invalid. Must start with a letter, contain only letters, digits, or underscores, and must not end with an underscore", DiagnosticsCodeRegistry.FIELD_LINK_NAME_INVALID.code()));
        }

        if (fieldLinkName.length() > MAX_FIELD_LINK_NAME_LENGTH) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Field link name must not exceed " + MAX_FIELD_LINK_NAME_LENGTH + " characters", DiagnosticsCodeRegistry.FIELD_LINK_NAME_TOO_LONG.code()));
        }

        if (SYSTEM_FIELDS.contains(fieldLinkName.toLowerCase())) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + fieldLinkName + "' is a reserved system field and cannot be declared in a form.", DiagnosticsCodeRegistry.FIELD_RESERVED_NAME.code()));
            return;
        }

        if (seenFieldNames.stream().anyMatch(seen -> seen.equalsIgnoreCase(fieldLinkName))) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Duplicate field link name '" + fieldLinkName + "' in this form", DiagnosticsCodeRegistry.FIELD_LINK_NAME_DUPLICATE.code()));
        } else {
            seenFieldNames.add(fieldLinkName);
        }

        validateFieldDisplayName(ctx, diagnostics);

        String fieldType = getFieldType(ctx);
        validateZiaDef(ctx, fieldLinkName, fieldType, fieldTypesByLinkName, diagnostics);

        if (isIntegrationFormField(ctx)) {

            if (fieldType != null && VALID_FIELD_TYPES.contains(fieldType)) {
                validateFieldByType(ctx, fieldType, diagnostics, fileContentsTracker, documentURI);
            }
            if (formHasSection && !hasAttribute(ctx, "row")) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Field '" + fieldLinkName + "' is missing required 'row' attribute (the form has a section, so every field needs a row of at least 1)", DiagnosticsCodeRegistry.LOOKUP_FORM_NOT_FOUND.code()));
            }
            return;
        }
        if (fieldType == null) {

            if ("customize".equalsIgnoreCase(fieldLinkName)) {
                return;
            }
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Field '" + fieldLinkName + "' must have a 'type' attribute", DiagnosticsCodeRegistry.FIELD_TYPE_REQUIRED.code()));
        } else if (!VALID_FIELD_TYPES.contains(fieldType)) {
            reportInvalidFieldType(ctx, fieldType, diagnostics);
        } else {

            boolean hasRowAttr = false;
            for (FieldAttrContext fa : ctx.fieldAttr()) {
                AttributeRuleContext ar = fa.attributeRule();
                if (ar != null && !ar.identifier().isEmpty()
                        && "row".equals(buildAttributeKey(ar.identifier()))) {
                    hasRowAttr = true;
                    break;
                }
            }
            if (!hasRowAttr && formHasSection) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Field '" + fieldLinkName + "' is missing required 'row' attribute (the form has a section, so every field needs a row of at least 1)", DiagnosticsCodeRegistry.LOOKUP_FORM_NOT_FOUND.code()));
            }
            validateFieldByType(ctx, fieldType, diagnostics, fileContentsTracker, documentURI);
            validateUniqueKeyword(ctx, fieldLinkName, fieldType, diagnostics);
            validateMustKeyword(ctx, fieldLinkName, fieldType, diagnostics);
        }
        validateDeleteKeyword(ctx, fieldLinkName, fieldType, diagnostics);
    }

    private static void validateDeleteKeyword(FieldDefContext ctx, String fieldLinkName, String fieldType,
                                              List<Diagnostic> diagnostics) {
        if (ctx.DELETE() == null) {
            return;
        }
        if ("grid".equals(fieldType)
                && ctx.fieldAttr().stream().anyMatch(fa -> fa.subformval() != null)) {
            return;
        }
        org.antlr.v4.runtime.Token tok = ctx.DELETE().getSymbol();
        int line  = tok.getLine() - 1;
        int start = tok.getCharPositionInLine();
        diagnostics.add(createDiagnostic(line, start, start + tok.getText().length(),
                "The 'delete' property is not supported for field named '" + fieldLinkName + "'",
                DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_UNSUPPORTED.code()));
    }

    private static void validateUniqueKeyword(FieldDefContext ctx, String fieldLinkName, String fieldType,
                                              List<Diagnostic> diagnostics) {
        if (ctx.UNIQUE() == null) {
            return;
        }
        org.antlr.v4.runtime.Token tok = ctx.UNIQUE().getSymbol();
        int line  = tok.getLine() - 1;
        int start = tok.getCharPositionInLine();
        int end   = start + tok.getText().length();
        Set<String> typeAttrs = EXTRA_VALID_ATTRS.get(fieldType);
        if (typeAttrs == null || !typeAttrs.contains("unique")) {
            diagnostics.add(createDiagnostic(line, start, end,
                    "The 'unique' property is not supported for field named '" + fieldLinkName
                            + "' (field type '" + fieldType + "')",
                            DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_UNSUPPORTED.code()));
            return;
        }
        for (FieldAttrContext fa : ctx.fieldAttr()) {
            AttributeRuleContext ar = fa.attributeRule();
            if (ar != null && !ar.identifier().isEmpty() && ar.labCon != null
                    && "isencrypted".equals(buildAttributeKey(ar.identifier()))
                    && "true".equalsIgnoreCase(stripQuotes(ar.labCon.getText().trim()))) {
                diagnostics.add(createDiagnostic(line, start, end,
                        "The 'unique' property is not supported for encrypted field '" + fieldLinkName + "'",
                        DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_UNSUPPORTED.code()));
                return;
            }
        }
    }

    private static void validateMustKeyword(FieldDefContext ctx, String fieldLinkName, String fieldType,
                                            List<Diagnostic> diagnostics) {
        if (ctx.MUST() == null) {
            return;
        }
        org.antlr.v4.runtime.Token tok = ctx.MUST().getSymbol();
        int line  = tok.getLine() - 1;
        int start = tok.getCharPositionInLine();
        int end   = ctx.HAVE() != null
                ? ctx.HAVE().getSymbol().getCharPositionInLine() + ctx.HAVE().getText().length()
                : start + tok.getText().length();
        if (NOT_MANDATORY_TYPES.contains(fieldType) || hasZiaDef(ctx)) {
            diagnostics.add(createDiagnostic(line, start, end,
                    "The 'must have' property is not supported for field named '" + fieldLinkName
                            + "' (field type '" + fieldType + "')",
                    DiagnosticsCodeRegistry.FIELD_MANDATORY_UNSUPPORTED.code()));
            return;
        }
        for (FieldAttrContext fa : ctx.fieldAttr()) {
            AttributeRuleContext ar = fa.attributeRule();
            if (ar != null && !ar.identifier().isEmpty()
                    && "private".equals(buildAttributeKey(ar.identifier()))) {
                int sl = ar.getStart().getLine() - 1;
                int si = ar.getStart().getCharPositionInLine();
                diagnostics.add(createDiagnostic(sl, si, getAttributeKeyEndIndex(ar.identifier()),
                        "Mandatory fields cannot be private: remove 'private' or 'must have' from field '"
                                + fieldLinkName + "'",
                        DiagnosticsCodeRegistry.FIELD_MANDATORY_PRIVATE.code()));
                return;
            }
        }
    }

    private static void reportInvalidFieldType(FieldDefContext ctx, String fieldType,
                                                List<Diagnostic> diagnostics) {
        for (FieldAttrContext fieldAttr : ctx.fieldAttr()) {
            if (fieldAttr.fieldTypeDef() != null) {
                int startLine = fieldAttr.fieldTypeDef().t.getStart().getLine() - 1;
                int startIndex = fieldAttr.fieldTypeDef().t.getStart().getCharPositionInLine();
                int endIndex = fieldAttr.fieldTypeDef().t.getStop().getCharPositionInLine()
                        + fieldAttr.fieldTypeDef().t.getStop().getText().length();

                String message =  "Unknown field type '" + fieldType + "'. Supported types: " + SUPPORTED_FIELD_TYPES_MSG;
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex, message, DiagnosticsCodeRegistry.FIELD_TYPE_UNKNOWN.code()));
                return;
            } else if (fieldAttr.attributeRule() != null
                    && !fieldAttr.attributeRule().identifier().isEmpty()
                    && "type".equals(fieldAttr.attributeRule().identifier().get(0).getText())) {
                int startLine = fieldAttr.attributeRule().labelcontent().getStart().getLine() - 1;
                int startIndex = fieldAttr.attributeRule().labelcontent().getStart().getCharPositionInLine();
                int endIndex = fieldAttr.attributeRule().labelcontent().getStop().getCharPositionInLine()
                        + fieldAttr.attributeRule().labelcontent().getStop().getText().length();
                String message = "Unknown field type '" + fieldType + "'. Supported types: " + SUPPORTED_FIELD_TYPES_MSG;
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex, message, DiagnosticsCodeRegistry.FIELD_TYPE_UNKNOWN.code()));
                return;
            }
        }
    }

    private static void validateFieldDisplayName(FieldDefContext ctx, List<Diagnostic> diagnostics) {
        for (FieldAttrContext fieldAttr : ctx.fieldAttr()) {
            AttributeRuleContext attrRule = fieldAttr.attributeRule();
            if (attrRule == null) {
                continue;
            }
            List<IdentifierContext> identifiers = attrRule.identifier();
            if (identifiers.isEmpty() || !"displayname".equals(buildAttributeKey(identifiers))) {
                continue;
            }
            if (attrRule.labCon == null) {
                continue;
            }
            String content = stripQuotes(attrRule.labCon.getText().trim());
            int startLine = attrRule.getStart().getLine() - 1;
            int startIndex = attrRule.labCon.getStart().getCharPositionInLine();
            int endIndex = attrRule.labCon.getStop().getCharPositionInLine()
                    + attrRule.labCon.getStop().getText().length();

            if (content.isEmpty()) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Field displayname must not be empty", DiagnosticsCodeRegistry.FIELD_DISPLAY_NAME_EMPTY.code()));
            } else if (content.length() > MAX_FIELD_DISPLAY_NAME_LENGTH) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Field display name must be lesser than " + MAX_FIELD_DISPLAY_NAME_LENGTH + " characters", DiagnosticsCodeRegistry.FIELD_DISPLAY_NAME_TOO_LONG.code()));
            }
        }
    }

    private static void validateZiaDef(FieldDefContext ctx, String fieldLinkName, String fieldType,
                                        Map<String, String> fieldTypesByLinkName, List<Diagnostic> diagnostics) {
        for (FieldAttrContext fieldAttr : ctx.fieldAttr()) {
            ZiaDefContext ziaDef = fieldAttr.ziaDef();
            if (ziaDef == null) {
                continue;
            }

            int ziaStartLine = ziaDef.ZIA_DEFINITION_TEXT().getSymbol().getLine() - 1;
            int ziaStartIndex = ziaDef.ZIA_DEFINITION_TEXT().getSymbol().getCharPositionInLine();
            int ziaEndIndex = ziaStartIndex + ziaDef.ZIA_DEFINITION_TEXT().getText().length();

            boolean hasFieldTypeAttr = false;
            String ziaFieldType = null;
            String baseFieldName = null;
            AttributeRuleContext baseFieldAttrRule = null;

            for (ZiafieldAttrContext ziaAttr : ziaDef.ziafieldAttr()) {
                AttributeRuleContext attrRule = ziaAttr.attributeRule();
                if (attrRule == null || attrRule.identifier().isEmpty() || attrRule.labCon == null) {
                    continue;
                }
                String key = buildAttributeKey(attrRule.identifier());
                if ("fieldtype".equals(key)) {
                    hasFieldTypeAttr = true;
                    String typeName = stripQuotes(attrRule.labCon.getText().trim());
                    if (!VALID_ZIA_FIELD_TYPES.contains(typeName)) {
                        int startLine = attrRule.labCon.getStart().getLine() - 1;
                        int startIndex = attrRule.labCon.getStart().getCharPositionInLine();
                        int endIndex = attrRule.labCon.getStop().getCharPositionInLine()
                                + attrRule.labCon.getStop().getText().length();
                        diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                                "Unknown AI field type '" + typeName + "' for field '" + fieldLinkName
                                        + "'. Supported types: " + String.join(", ", VALID_ZIA_FIELD_TYPES), DiagnosticsCodeRegistry.AI_FIELD_TYPE_UNKNOWN.code()));
                    } else {
                        ziaFieldType = typeName;
                    }
                } else if ("basefield".equals(key)) {
                    baseFieldName = stripQuotes(attrRule.labCon.getText().trim());
                    baseFieldAttrRule = attrRule;
                }
            }

            if (!hasFieldTypeAttr) {
                diagnostics.add(createDiagnostic(ziaStartLine, ziaStartIndex, ziaEndIndex,
                        "AI_Properties for field '" + fieldLinkName + "' must have a 'fieldtype' attribute", DiagnosticsCodeRegistry.AI_FIELD_TYPE_REQUIRED.code()));
                continue;
            }
            if (ziaFieldType == null) {
                continue;
            }

            Set<String> allowedHostFieldTypes = allowedZiaHostFieldTypes(ziaFieldType);
            if (allowedHostFieldTypes != null && !allowedHostFieldTypes.contains(fieldType)) {
                diagnostics.add(createDiagnostic(ziaStartLine, ziaStartIndex, ziaEndIndex,
                        "AI field type '" + ziaFieldType + "' is only supported on '"
                                + String.join("', '", allowedHostFieldTypes) + "' fields; field '"
                                + fieldLinkName + "' has type '" + fieldType + "'", DiagnosticsCodeRegistry.AI_FIELD_HOST_TYPE_UNSUPPORTED.code()));
            }

            if (baseFieldName == null || baseFieldName.isEmpty()) {
                continue;
            }

            Set<String> allowedBaseFieldTypes = allowedZiaBaseFieldTypes(ziaFieldType);
            if (allowedBaseFieldTypes == null) {
                continue;
            }
            int baseStartLine = baseFieldAttrRule.labCon.getStart().getLine() - 1;
            int baseStartIndex = baseFieldAttrRule.labCon.getStart().getCharPositionInLine();
            int baseEndIndex = baseFieldAttrRule.labCon.getStop().getCharPositionInLine()
                    + baseFieldAttrRule.labCon.getStop().getText().length();
            String baseFieldType = fieldTypesByLinkName.get(baseFieldName);
            if (baseFieldType == null) {
                diagnostics.add(createDiagnostic(baseStartLine, baseStartIndex, baseEndIndex,
                        "basefield '" + baseFieldName + "' does not exist in this form", DiagnosticsCodeRegistry.AI_BASE_FIELD_NOT_FOUND.code()));
            } else if (!allowedBaseFieldTypes.contains(baseFieldType)) {
                diagnostics.add(createDiagnostic(baseStartLine, baseStartIndex, baseEndIndex,
                        "basefield '" + baseFieldName + "' has type '" + baseFieldType
                                + "', which is not supported for AI field type '" + ziaFieldType + "'", DiagnosticsCodeRegistry.AI_BASE_FIELD_TYPE_UNSUPPORTED.code()));
            }
        }
    }

    private static boolean hasZiaDef(FieldDefContext ctx) {
        for (FieldAttrContext fa : ctx.fieldAttr()) {
            if (fa.ziaDef() != null) { return true; }
        }
        return false;
    }

    private static boolean isSentimentAnalysisZiaField(FieldDefContext ctx) {
        for (FieldAttrContext fieldAttr : ctx.fieldAttr()) {
            ZiaDefContext ziaDef = fieldAttr.ziaDef();
            if (ziaDef == null) {
                continue;
            }
            for (ZiafieldAttrContext ziaAttr : ziaDef.ziafieldAttr()) {
                AttributeRuleContext attrRule = ziaAttr.attributeRule();
                if (attrRule == null || attrRule.identifier().isEmpty() || attrRule.labCon == null) {
                    continue;
                }
                if ("fieldtype".equals(buildAttributeKey(attrRule.identifier()))
                        && "SentimentAnalysis".equals(stripQuotes(attrRule.labCon.getText().trim()))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasAttribute(FieldDefContext ctx, String key) {
        for (FieldAttrContext fa : ctx.fieldAttr()) {
            AttributeRuleContext ar = fa.attributeRule();
            if (ar != null && !ar.identifier().isEmpty() && key.equals(buildAttributeKey(ar.identifier()))) {
                return true;
            }
        }
        return false;
    }

    static boolean isIntegrationFormField(FieldDefContext ctx) {
        org.antlr.v4.runtime.ParserRuleContext p = ctx.getParent();
        while (p != null && !(p instanceof com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormContext)) {
            if (p instanceof FieldDefContext) {
                return false;
            }
            p = p.getParent();
        }
        if (p == null) {
            return false;
        }
        var form = (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormContext) p;
        if (form.frmAttr == null || form.frmAttr.frmatt == null) {
            return false;
        }
        for (AttributeRuleContext ar : form.frmAttr.frmatt) {
            if ("datasource".equals(buildAttributeKey(ar.identifier()))) {
                return true;
            }
        }
        return false;
    }

    public static String getFieldType(FieldDefContext ctx) {
        String rawType     = null;
        String moduleValue = null;
        boolean hasService    = false;
        boolean hasDatasource = false;

        for (FieldAttrContext fieldAttr : ctx.fieldAttr()) {
            if (fieldAttr.fieldTypeDef() != null) {
                rawType = fieldAttr.fieldTypeDef().t.getText().toLowerCase().trim();
            } else if (fieldAttr.attributeRule() != null
                    && !fieldAttr.attributeRule().identifier().isEmpty()) {
                String key = buildAttributeKey(fieldAttr.attributeRule().identifier());
                if ("type".equals(key) && fieldAttr.attributeRule().labelcontent() != null) {
                    rawType = fieldAttr.attributeRule().labelcontent().getText().toLowerCase().trim();
                } else if ("datasource".equals(key)) {
                    hasDatasource = true;
                } else if ("module".equals(key)
                        && fieldAttr.attributeRule().labCon != null) {
                    moduleValue = stripQuotes(
                            fieldAttr.attributeRule().labCon.getText().trim()).toLowerCase();
                } else if ("service".equals(key)) {
                    hasService = true;
                }
            }
        }

        if ("picklist".equals(rawType)) {

            if (hasDatasource) {
                return "integration";
            }

            if (!hasService
                    && ("users".equals(moduleValue) || "portal users".equals(moduleValue))) {
                return "users";
            }
        }
        return rawType;
    }

    private static final Set<String> VALUES_MANDATORY_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "picklist", "radiobuttons", "list", "checkboxes"
    )));

    private static void validateFieldByType(FieldDefContext ctx, String fieldType,
                                             List<Diagnostic> diagnostics,
                                             FileContentsTracker fileContentsTracker, URI documentURI) {

        if ("list".equals(fieldType) && isMultiSelectUsersField(ctx)) {
            fieldType = "users";
        }
         Set<String> typeExtraAttrs = EXTRA_VALID_ATTRS.get(fieldType);
        if (typeExtraAttrs == null) {
            return;
        }

        boolean isZia = hasZiaDef(ctx);

        boolean isLookupCapable = LOOKUP_CAPABLE_TYPES.contains(fieldType);
        boolean isComposite = "name".equals(fieldType) || "address".equals(fieldType);
        boolean isGrid = "grid".equals(fieldType);

        Set<String> seenSubTypes = isComposite ? new HashSet<>() : null;
        boolean[] foundRequired = isComposite ? new boolean[]{false} : null;
        String requiredSubType = "name".equals(fieldType) ? NAME_REQUIRED_SUBTYPE : ADDRESS_REQUIRED_SUBTYPE;
        Set<String> validSubTypes = "name".equals(fieldType) ? NAME_VALID_SUBTYPES : ADDRESS_VALID_SUBTYPES;

        Set<String> seenSubFormFieldNames = isGrid ? com.zoho.deluge.langserver.v1.compiler.application.symboltable.LinkNameMap.newSet() : null;

        boolean hasValuesAttr  = false;
        boolean hasSubformval  = false;
        boolean hasValueAttr   = false;
        boolean hasStartIndex  = false;

        LookupDisplayFormatContext pendingDisplayFormat = null;

        AttributeRuleContext pendingBidirectional = null;

        ViewSortByContext pendingSortBy = null;

        NewentryContext pendingNewEntry = null;

        String lookupRefFormName = null;

        AttributeRuleContext sortTypeAttr = null;

        String capturedDefaultCountry = null;
        int capturedDefaultCountryLine = 0;
        int capturedDefaultCountryCol  = 0;
        List<String> capturedAllowedCountries = null;

        for (FieldAttrContext fieldAttr : ctx.fieldAttr()) {

            if (isComposite && fieldAttr.fieldDef() != null) {
                validateCompositeSubField(fieldAttr.fieldDef(), validSubTypes, requiredSubType,
                        seenSubTypes, foundRequired, diagnostics);
                continue;
            }

            if (isGrid && fieldAttr.fieldDef() != null) {
                validateSubFormField(fieldAttr.fieldDef(), seenSubFormFieldNames, diagnostics,
                        fileContentsTracker, documentURI);
                continue;
            }

            if (fieldAttr.subformval() != null) {
                hasSubformval = true;
                validateSubformVal(fieldAttr.subformval(), fieldType, isLookupCapable, diagnostics,
                        fileContentsTracker, documentURI);
                if (isLookupCapable && lookupRefFormName == null) {
                    lookupRefFormName = extractRefFormNameFromSubformval(fieldAttr.subformval());
                }
                continue;
            }
            if (fieldAttr.picklistval() != null) {
                hasValuesAttr = true;
                if (DUPLICATE_CHOICE_TYPES.contains(fieldType)) {
                    validateDuplicateChoices(fieldAttr.picklistval().val, ctx, diagnostics);
                }
                continue;
            }
            if (fieldAttr.fieldDescription() != null) {
                validateFieldDescription(fieldAttr.fieldDescription(), ctx, diagnostics);
                continue;
            }
            if (fieldAttr.aspectOption() != null) {
                validateAspectRatio(fieldAttr.aspectOption(), ctx, diagnostics);
                continue;
            }
            if (fieldAttr.lookupDisplayFormat() != null) {
                if (!isLookupCapable) {
                    if ("users".equals(fieldType)) {

                        validateUsersDisplayFormat(fieldAttr.lookupDisplayFormat(), diagnostics);
                    } else if (!"integration".equals(fieldType)) {

                        validateLookupDisplayFormat(fieldAttr.lookupDisplayFormat(), fieldType, false,
                                null, null, diagnostics, documentURI);
                    }
                } else {

                    pendingDisplayFormat = fieldAttr.lookupDisplayFormat();
                }
                continue;
            }
            if (fieldAttr.newentry() != null) {
                validateNewEntry(fieldAttr.newentry(), fieldType, isLookupCapable, diagnostics);
                if (isLookupCapable) {
                    pendingNewEntry = fieldAttr.newentry();
                }
                continue;
            }

            if (fieldAttr.viewSortBy() != null) {
                pendingSortBy = fieldAttr.viewSortBy();
                continue;
            }

            AttributeRuleContext attrRule = fieldAttr.attributeRule();
            if (attrRule == null) {
                continue;
            }
            List<IdentifierContext> identifiers = attrRule.identifier();
            if (identifiers.isEmpty()) {
                continue;
            }
            String keyStr = buildAttributeKey(identifiers);

            if (!COMMON_FIELD_ATTRS.contains(keyStr) && !typeExtraAttrs.contains(keyStr)) {

                int startLine = attrRule.getStart().getLine() - 1;
                int startIndex = attrRule.getStart().getCharPositionInLine();
                diagnostics.add(createDiagnostic(startLine, startIndex, getAttributeKeyEndIndex(identifiers),
                     "Attribute '" + keyStr + "' is not supported for field type '" + fieldType + "'", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_UNSUPPORTED.code()));
            } else {

                if ("unique".equals(keyStr) && isZia) {
                    int startLine = attrRule.getStart().getLine() - 1;
                    int startIndex = attrRule.getStart().getCharPositionInLine();
                    diagnostics.add(createDiagnostic(startLine, startIndex, getAttributeKeyEndIndex(identifiers),
                            "'unique' is not supported for ZIA fields", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_UNSUPPORTED.code()));
                    continue;
                }

                if (isLookupCapable && "values".equalsIgnoreCase(keyStr)
                        && lookupRefFormName == null && attrRule.labCon != null) {
                    lookupRefFormName = extractRefFormNameFromAttributeValue(attrRule.labCon.getText().trim());
                }
                validateFieldAttributeValue(keyStr, fieldType, attrRule, diagnostics);

                if ("arsets".equals(keyStr)) {
                    validateDuplicateArSets(attrRule, ctx, diagnostics);
                }

                if ("value".equals(keyStr)) {
                    hasValueAttr = true;
                    if ("script".equals(fieldType) || "formula".equals(fieldType)) {
                        String fldLink = (ctx.fieldName != null)
                                ? stripQuotes(ctx.fieldName.getText()) : null;

                        String subformName = ctx.getParent() instanceof FieldAttrContext
                                && ctx.getParent().getParent() instanceof FieldDefContext grid
                                && grid.fieldName != null ? stripQuotes(grid.fieldName.getText()) : null;
                        FormulaFieldValidator.validateFormulaExpression(attrRule, fldLink, subformName,
                                fileContentsTracker, documentURI, diagnostics);
                    }
                }

                if ("startindex".equals(keyStr) && "autonumber".equals(fieldType)) {
                    hasStartIndex = true;
                }

                if ("sorttype".equals(keyStr) && attrRule.labCon != null) {
                    sortTypeAttr = attrRule;
                }

                if (attrRule.labCon != null && ("phonenumber".equals(fieldType))) {
                    if ("defaultcountry".equals(keyStr)) {
                        capturedDefaultCountry = stripQuotes(attrRule.labCon.getText().trim());
                        capturedDefaultCountryLine = attrRule.getStart().getLine() - 1;
                        capturedDefaultCountryCol  = attrRule.labCon.getStart().getCharPositionInLine();
                    } else if ("allowedcountries".equals(keyStr) || "defaultcountries".equals(keyStr)) {
                        capturedAllowedCountries = parseCountryCodes(attrRule.labCon.getText().trim());
                    }
                }

                if ("bidirectional".equals(keyStr) && isLookupCapable) {
                    pendingBidirectional = attrRule;
                }
            }
        }

        if (pendingDisplayFormat != null) {
            validateLookupDisplayFormat(pendingDisplayFormat, fieldType, true,
                    lookupRefFormName, fileContentsTracker, diagnostics, documentURI);
        }

        if (pendingNewEntry != null) {
            validateSetValues(pendingNewEntry, ctx, lookupRefFormName, fileContentsTracker, documentURI, diagnostics);
        }

        validateUploadFileCount(ctx, fieldType, diagnostics);

        if ("datetime".equals(fieldType) || "time".equals(fieldType)) {
            validateAllowedHours(ctx, diagnostics);
        }

        if (pendingBidirectional != null && lookupRefFormName != null && fileContentsTracker != null) {
            validateBidirectionalField(pendingBidirectional, lookupRefFormName,
                    fileContentsTracker, documentURI, diagnostics);
        }

        if (pendingSortBy != null) {
            if (lookupRefFormName != null && fileContentsTracker != null) {

                validateSortByFields(pendingSortBy, lookupRefFormName,
                        fileContentsTracker, documentURI, diagnostics);
            } else if (isGrid && seenSubFormFieldNames != null) {

                validateInlineGridSortBy(pendingSortBy, seenSubFormFieldNames, diagnostics);
            }
            SubFormSortValidation.validate(pendingSortBy, lookupRefFormName,
                    ctx.fieldName != null ? stripQuotes(ctx.fieldName.getText()) : null,
                    fileContentsTracker, documentURI, diagnostics);
        }

        if (VALUES_MANDATORY_TYPES.contains(fieldType) && !hasValuesAttr && !hasSubformval
                && !isSentimentAnalysisZiaField(ctx)) {
            int startLine = ctx.fieldName.getStart().getLine() - 1;
            int startIndex = ctx.fieldName.getStart().getCharPositionInLine();
            int endIndex = startIndex + ctx.fieldName.getText().length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + fieldType + "' field requires a 'values' attribute or a lookup values(...) definition", DiagnosticsCodeRegistry.FIELD_REQUIRED_ATTRIBUTE_MISSING.code()));
        }

        if (("script".equals(fieldType) || "formula".equals(fieldType)) && !hasValueAttr) {
            int startLine = ctx.fieldName.getStart().getLine() - 1;
            int startIndex = ctx.fieldName.getStart().getCharPositionInLine();
            int endIndex = startIndex + ctx.fieldName.getText().length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + fieldType + "' field requires a 'value' attribute containing the formula expression", DiagnosticsCodeRegistry.FIELD_REQUIRED_ATTRIBUTE_MISSING.code()));
        }

        if ("autonumber".equals(fieldType) && !hasStartIndex) {
            int startLine = ctx.fieldName.getStart().getLine() - 1;
            int startIndex = ctx.fieldName.getStart().getCharPositionInLine();
            int endIndex = startIndex + ctx.fieldName.getText().length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'autonumber' field requires a 'start index' attribute", DiagnosticsCodeRegistry.FIELD_REQUIRED_ATTRIBUTE_MISSING.code()));
        }

        if (("barcode".equals(fieldType) || "qrcode".equals(fieldType)) && !hasValueAttr) {
            int startLine = ctx.fieldName.getStart().getLine() - 1;
            int startIndex = ctx.fieldName.getStart().getCharPositionInLine();
            int endIndex = startIndex + ctx.fieldName.getText().length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + fieldType + "' field requires a 'value' attribute (the encoded content)", DiagnosticsCodeRegistry.FIELD_REQUIRED_ATTRIBUTE_MISSING.code()));
        }

        if (isGrid && sortTypeAttr != null) {
            String sortType = stripQuotes(sortTypeAttr.labCon.getText().trim()).toLowerCase();
            String fldLink = stripQuotes(ctx.fieldName.getText());
            String message = null;
            if ("custom".equals(sortType) && pendingSortBy != null) {
                message = "Custom sorting is enabled for the subform '" + fldLink
                        + "', so 'sort by' is not applicable. Remove 'sort by' or change 'sorttype'";
            } else if (("field_based".equals(sortType) || "fieldbased".equals(sortType)) && pendingSortBy == null) {
                message = "Field-based sorting is enabled for the subform '" + fldLink
                        + "' but no 'sort by (...)' field is configured";
            }
            if (message != null) {
                int sl = sortTypeAttr.getStart().getLine() - 1;
                int si = sortTypeAttr.getStart().getCharPositionInLine();
                int ei = sortTypeAttr.labCon.getStop().getCharPositionInLine()
                        + sortTypeAttr.labCon.getStop().getText().length();
                diagnostics.add(createDiagnostic(sl, si, ei, message,
                        DiagnosticsCodeRegistry.SUBFORM_SORT_CONFIG_INVALID.code()));
            }
        }

        if (isComposite && !foundRequired[0]) {
            int startLine = ctx.fieldName.getStart().getLine() - 1;
            int startIndex = ctx.fieldName.getStart().getCharPositionInLine();
            int endIndex = startIndex + ctx.fieldName.getText().length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Composite '" + fieldType + "' field must include a '" + requiredSubType + "' sub-field", DiagnosticsCodeRegistry.COMPOSITE_SUB_FIELD_MISSING.code()));
        }

        if (capturedDefaultCountry != null && capturedAllowedCountries != null
                && !capturedAllowedCountries.contains(capturedDefaultCountry)) {
            diagnostics.add(createDiagnostic(capturedDefaultCountryLine, capturedDefaultCountryCol,
                    capturedDefaultCountryCol + capturedDefaultCountry.length() + 2,
                    "Value of 'defaultcountry' ('" + capturedDefaultCountry +
                    "') must be listed in 'allowedcountries'", DiagnosticsCodeRegistry.FIELD_VALUE_INVALID.code()));
        }
    }

    private static void validateCompositeSubField(FieldDefContext subField,
                                                   Set<String> validSubTypes,
                                                   String requiredSubType,
                                                   Set<String> seenSubTypes,
                                                   boolean[] foundRequired,
                                                   List<Diagnostic> diagnostics) {

        String subType = null;
        int typeLine = -1, typeStart = -1, typeEnd = -1;

        for (FieldAttrContext fa : subField.fieldAttr()) {
            if (fa.fieldTypeDef() != null) {
                subType = fa.fieldTypeDef().t.getText().toLowerCase().trim();
                typeLine  = fa.fieldTypeDef().t.getStart().getLine() - 1;
                typeStart = fa.fieldTypeDef().t.getStart().getCharPositionInLine();
                typeEnd   = fa.fieldTypeDef().t.getStop().getCharPositionInLine()
                        + fa.fieldTypeDef().t.getStop().getText().length();
                break;
            }
            AttributeRuleContext ar = fa.attributeRule();
            if (ar != null && !ar.identifier().isEmpty()
                    && "type".equals(buildAttributeKey(ar.identifier()))) {
                if (ar.labCon != null) {
                    subType   = ar.labCon.getText().trim().toLowerCase();
                    typeLine  = ar.labCon.getStart().getLine() - 1;
                    typeStart = ar.labCon.getStart().getCharPositionInLine();
                    typeEnd   = ar.labCon.getStop().getCharPositionInLine()
                            + ar.labCon.getStop().getText().length();
                }
                break;
            }
        }

        int nameLine  = subField.fieldName.getStart().getLine() - 1;
        int nameStart = subField.fieldName.getStart().getCharPositionInLine();
        int nameEnd   = nameStart + subField.fieldName.getText().length();

        if (subType == null) {
            diagnostics.add(createDiagnostic(nameLine, nameStart, nameEnd,
                    "Composite sub-field must declare its type with 'type = <subtype>'", DiagnosticsCodeRegistry.COMPOSITE_SUB_FIELD_TYPE_INVALID.code()));
            return;
        }

        if (!validSubTypes.contains(subType)) {

            diagnostics.add(createDiagnostic(typeLine, typeStart, typeEnd,
                    "Unknown composite sub-field type '" + subType + "'. Supported: "
                            + String.join(", ", validSubTypes.stream().sorted().toArray(String[]::new)), DiagnosticsCodeRegistry.COMPOSITE_SUB_FIELD_TYPE_INVALID.code()));
            return;
        }

        if (seenSubTypes.contains(subType)) {
            diagnostics.add(createDiagnostic(nameLine, nameStart, nameEnd,
                    "Duplicate composite sub-field type '" + subType + "'", DiagnosticsCodeRegistry.COMPOSITE_SUB_FIELD_DUPLICATE.code()));
            return;
        }
        seenSubTypes.add(subType);

        if (subType.equals(requiredSubType)) {
            foundRequired[0] = true;
        }

        for (FieldAttrContext fa : subField.fieldAttr()) {
            AttributeRuleContext ar = fa.attributeRule();
            if (ar == null) {
                continue;
            }
            List<IdentifierContext> ids = ar.identifier();
            if (ids.isEmpty()) {
                continue;
            }
            String keyStr = buildAttributeKey(ids);
            if (!COMPOSITE_SUBFIELD_VALID_ATTRS.contains(keyStr)) {
                diagnostics.add(createDiagnostic(ar.getStart().getLine() - 1,
                        ar.getStart().getCharPositionInLine(), getAttributeKeyEndIndex(ids),
                        "Attribute '" + keyStr + "' is not supported inside a composite sub-field. "
                                + "Supported: displayname, visibility, value", DiagnosticsCodeRegistry.COMPOSITE_SUB_FIELD_ATTRIBUTE_UNSUPPORTED.code()));
                continue;
            }
            if (ar.labCon == null) {
                continue;
            }
            validateCompositeSubFieldAttr(keyStr, subType, ar, diagnostics);
        }
    }

    private static void validateSubFormField(FieldDefContext ctx, Set<String> seenFieldNames,
                                              List<Diagnostic> diagnostics,
                                              FileContentsTracker fileContentsTracker, URI documentURI) {
        if (ctx.fieldName == null) {
            return;
        }
        String fieldName = ctx.fieldName.getText();
        String fieldLinkName = stripQuotes(fieldName);
        int startLine = ctx.fieldName.getStart().getLine() - 1;
        int startIndex = ctx.fieldName.getStart().getCharPositionInLine();
        int endIndex = startIndex + fieldName.length();

        if (fieldLinkName.isEmpty()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "SubForm field link name must not be empty", DiagnosticsCodeRegistry.FIELD_LINK_NAME_EMPTY.code()));
            return;
        }

        if (!VALID_FIELD_LINK_NAME.matcher(fieldLinkName).matches()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "SubForm field link name '" + fieldLinkName + "' is invalid. Must start with a letter, contain only letters, digits, or underscores, and must not end with an underscore", DiagnosticsCodeRegistry.FIELD_LINK_NAME_INVALID.code()));
        }

        if (fieldLinkName.length() > MAX_FIELD_LINK_NAME_LENGTH) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "SubForm field link name must not exceed " + MAX_FIELD_LINK_NAME_LENGTH + " characters", DiagnosticsCodeRegistry.FIELD_LINK_NAME_TOO_LONG.code()));
        }

        if (seenFieldNames.stream().anyMatch(seen -> seen.equalsIgnoreCase(fieldLinkName))) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Duplicate field link name '" + fieldLinkName + "' in SubForm", DiagnosticsCodeRegistry.FIELD_LINK_NAME_DUPLICATE.code()));
        } else {
            seenFieldNames.add(fieldLinkName);
        }

        validateFieldDisplayName(ctx, diagnostics);

        String fieldType = getFieldType(ctx);
        if (fieldType == null) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "SubForm field '" + fieldLinkName + "' must have a 'type' attribute", DiagnosticsCodeRegistry.FIELD_TYPE_REQUIRED.code()));
        } else if (!VALID_FIELD_TYPES.contains(fieldType)) {
            reportInvalidFieldType(ctx, fieldType, diagnostics);
        } else {

            validateFieldByType(ctx, fieldType, diagnostics, fileContentsTracker, documentURI);
        }
    }

    private static void validateCompositeSubFieldAttr(String keyStr, String subType,
                                                       AttributeRuleContext attrRule,
                                                       List<Diagnostic> diagnostics) {
        String value = attrRule.labCon.getText().trim();
        int startLine = attrRule.getStart().getLine() - 1;
        int startIndex = attrRule.labCon.getStart().getCharPositionInLine();
        int endIndex = attrRule.labCon.getStop().getCharPositionInLine()
                + attrRule.labCon.getStop().getText().length();

        switch (keyStr) {
            case "displayname":
                String content = stripQuotes(value);
                if (content.isEmpty()) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "Sub-field 'displayname' must not be empty", DiagnosticsCodeRegistry.FIELD_DISPLAY_NAME_EMPTY.code()));
                } else if (content.length() > MAX_FIELD_DISPLAY_NAME_LENGTH) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "Field display name must be lesser than " + MAX_FIELD_DISPLAY_NAME_LENGTH + " characters", DiagnosticsCodeRegistry.FIELD_DISPLAY_NAME_TOO_LONG.code()));
                }
                break;

            case "visibility":
                if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "'visibility' expects a boolean value (true/false)", DiagnosticsCodeRegistry.COMPOSITE_VISIBILITY_NOT_BOOLEAN.code()));
                }
                break;

            case "value":
                if (!VALUE_ACCEPTING_SUBTYPES.contains(subType)) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "'value' is only supported for 'prefix' and 'country' sub-fields", DiagnosticsCodeRegistry.COMPOSITE_VALUE_INVALID.code()));
                    break;
                }

                if (!value.startsWith("{")) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "'value' must be a list of choices, e.g. {\"Mr.\", \"Ms.\"}", DiagnosticsCodeRegistry.COMPOSITE_VALUE_INVALID.code()));
                } else if (listItems(attrRule.labCon).size() > MAX_COMPOSITE_CHOICES) {

                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "Prefix can only contain up to " + MAX_COMPOSITE_CHOICES + " choices.",
                            DiagnosticsCodeRegistry.COMPOSITE_CHOICE_LIMIT_EXCEEDED.code()));
                }
                break;
        }
    }

    private static boolean isFormReference(AttributeRuleContext attrRule) {
        if (attrRule.labCon == null) {
            return false;
        }
        String value = attrRule.labCon.getText().trim();
        if (value.startsWith("{")) {
            return false;
        }

        String[] parts = value.split("\\.", -1);
        return parts.length == 2 || parts.length == 3;
    }

    private static void validateSubformVal(SubformvalContext ctx, String fieldType,
                                            boolean isLookupCapable, List<Diagnostic> diagnostics,
                                            FileContentsTracker fileContentsTracker, URI documentURI) {
        int startLine = ctx.getStart().getLine() - 1;
        int startIndex = ctx.getStart().getCharPositionInLine();
        int endIndex = startIndex + ctx.getStart().getText().length();
        if (!isLookupCapable) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Lookup 'values' clause is not supported for field type '" + fieldType + "'", DiagnosticsCodeRegistry.LOOKUP_CLAUSE_UNSUPPORTED.code()));
            return;
        }
        if (ctx.lookupDefOpt() == null) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Lookup 'values' clause must specify a valid form.field or app.form.field reference", DiagnosticsCodeRegistry.LOOKUP_CLAUSE_UNSUPPORTED.code()));
            return;
        }
        validateLookupRef(ctx.lookupDefOpt(), fileContentsTracker, diagnostics, documentURI);
    }

    private static void validateLookupRef(LookupDefOptContext ctx,
                                           FileContentsTracker fileContentsTracker,
                                           List<Diagnostic> diagnostics, URI documentURI) {

        if (ctx.myFetchEndless() != null) {

            MyFetchEndlessContext mfe = ctx.myFetchEndless();
            int partCount = 1 + mfe.memberIdentifier().size();
            if (partCount == 1) {

                int sl = ctx.getStart().getLine() - 1;
                int si = ctx.getStart().getCharPositionInLine();
                diagnostics.add(createDiagnostic(sl, si, si + ctx.getText().length(),
                        "Invalid lookup definition '" + ctx.getText() + "'. Expected format is Form.Field, e.g. "
                                + ctx.getText() + ".ID",
                        DiagnosticsCodeRegistry.LOOKUP_REFERENCE_FIELD_MISSING.code()));
                return;
            }
            if (partCount == 2 || partCount == 3) {
                String appLinkName2   = partCount == 3 ? mfe.identifier().getText() : null;
                String formLinkName2  = partCount == 3 ? mfe.memberIdentifier().get(0).getText() : mfe.identifier().getText();
                String fieldLinkName2 = mfe.memberIdentifier().get(mfe.memberIdentifier().size() - 1).getText();
                int sl = ctx.getStart().getLine() - 1;
                int si = ctx.getStart().getCharPositionInLine();
                int ei = ctx.getStop().getCharPositionInLine() + ctx.getStop().getText().length();
                if (appLinkName2 != null && fileContentsTracker != null
                        && fileContentsTracker.isWorkspaceLoaded()) {
                    if (!fileContentsTracker.getSymbolTable().appExists(appLinkName2)) {
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "Application '" + appLinkName2 + "' does not exist", DiagnosticsCodeRegistry.LOOKUP_APPLICATION_NOT_FOUND.code()));
                        return;
                    }
                }
                if (fileContentsTracker != null && fileContentsTracker.isWorkspaceLoaded()) {
                    WorkspaceSymbolTable st = fileContentsTracker.getSymbolTable();

                    st.recordFormReference(documentURI, formLinkName2);
                    boolean formFound = st.formExists(appLinkName2, formLinkName2)
                            || st.getURIForFormNameInApp(formLinkName2, documentURI) != null
                            || formExistsInSymbolTable(fileContentsTracker, appLinkName2, formLinkName2, documentURI);
                    if (!formFound) {
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "Form '" + formLinkName2 + "' does not exist in the application", DiagnosticsCodeRegistry.LOOKUP_FORM_NOT_FOUND.code()));
                        return;
                    }
                }
                if (fileContentsTracker != null && !SYSTEM_FIELDS.contains(fieldLinkName2.toLowerCase())) {
                    fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formLinkName2, fieldLinkName2);
                    Set<String> formFields = fileContentsTracker.getSymbolTable().getFormFieldsInApp(formLinkName2, documentURI);

                    if (formFields != null && !formFields.contains(fieldLinkName2)) {
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "Field '" + fieldLinkName2 + "' does not exist in form '" + formLinkName2 + "'", DiagnosticsCodeRegistry.LOOKUP_FIELD_NOT_IN_FORM.code()));
                    }
                }
            }
            return;
        }

        FormObjContext formObjCtx = ctx.formObj();
        if (formObjCtx == null || formObjCtx.formPath() == null
                || formObjCtx.formPath().identifier().isEmpty()) {
            return;
        }

        int startLine = ctx.getStart().getLine() - 1;
        int startIndex = ctx.getStart().getCharPositionInLine();
        int endIndex = ctx.getStop().getCharPositionInLine() + ctx.getStop().getText().length();

        List<IdentifierContext> identifiers = ctx.identifier();
        List<IdentifierContext> formPathIds = formObjCtx.formPath().identifier();
        String formLinkName  = formPathIds.get(0).getText();
        String appLinkName   = null;
        String fieldLinkName = null;

        if (formPathIds.size() > 1) {

            fieldLinkName = formPathIds.get(formPathIds.size() - 1).getText();
            if (!identifiers.isEmpty()) {

                appLinkName = identifiers.get(0).getText();
            }
        } else {

            if (identifiers.size() == 1) {

                fieldLinkName = identifiers.get(0).getText();
            } else if (identifiers.size() >= 2) {

                appLinkName   = identifiers.get(0).getText();
                fieldLinkName = identifiers.get(1).getText();
            }
        }

        if (appLinkName != null && fileContentsTracker != null
                && fileContentsTracker.isWorkspaceLoaded()) {
            if (!fileContentsTracker.getSymbolTable().appExists(appLinkName)) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Application '" + appLinkName + "' does not exist", DiagnosticsCodeRegistry.LOOKUP_APPLICATION_NOT_FOUND.code()));
                return;
            }
        }

        if (fileContentsTracker != null && fileContentsTracker.isWorkspaceLoaded()) {
            WorkspaceSymbolTable st = fileContentsTracker.getSymbolTable();

            st.recordFormReference(documentURI, formLinkName);
            boolean formFound = st.formExists(appLinkName, formLinkName)
                    || st.getURIForFormNameInApp(formLinkName, documentURI) != null
                    || formExistsInSymbolTable(fileContentsTracker, appLinkName, formLinkName, documentURI);
            if (!formFound) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Form '" + formLinkName + "' does not exist in the application", DiagnosticsCodeRegistry.LOOKUP_FORM_NOT_FOUND.code()));
                return;
            }
        }

        if (fieldLinkName != null && fileContentsTracker != null
                && !SYSTEM_FIELDS.contains(fieldLinkName.toLowerCase())) {
            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formLinkName, fieldLinkName);
            Set<String> formFields = fileContentsTracker.getSymbolTable().getFormFieldsInApp(formLinkName, documentURI);
            if (formFields != null && !formFields.contains(fieldLinkName)) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Field '" + fieldLinkName + "' does not exist in form '" + formLinkName + "'", DiagnosticsCodeRegistry.LOOKUP_FIELD_NOT_IN_FORM.code()));
            }
        }

        CriteriaContext criteria = formObjCtx.criteria();
        if (criteria != null && fileContentsTracker != null) {

            String inputFormName = fileContentsTracker.getSymbolTable().getFormName(documentURI);
            CriteriaValidator.validateCriteriaFields(criteria, formLinkName,
                    inputFormName != null ? inputFormName : "", fileContentsTracker, diagnostics, documentURI);
        }
    }

    private static void validateLookupDisplayFormat(LookupDisplayFormatContext ctx, String fieldType,
                                                     boolean isLookupCapable, String refFormName,
                                                     FileContentsTracker fileContentsTracker,
                                                     List<Diagnostic> diagnostics, URI documentURI) {
        int startLine = ctx.getStart().getLine() - 1;
        int startIndex = ctx.getStart().getCharPositionInLine();
        int endIndex = startIndex + ctx.getStart().getText().length();
        if (!isLookupCapable) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Lookup 'displayformat' is not supported for field type '" + fieldType + "'", DiagnosticsCodeRegistry.LOOKUP_CLAUSE_UNSUPPORTED.code()));
            return;
        }
        if (ctx.dispOpt == null) {
            return;
        }

        long numFields = ctx.dispOpt.lookupDisplayOptSingleEle().stream()
                .filter(ele -> ele.DOUBLE_QOUTE_CONSTANT() == null)
                .count();
        if (numFields > MAX_LOOKUP_DISPLAY_FIELDS) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Lookup 'displayformat' exceeds the maximum of " + MAX_LOOKUP_DISPLAY_FIELDS + " display fields (found " + numFields + ")", DiagnosticsCodeRegistry.LOOKUP_DISPLAY_FORMAT_TOO_MANY.code()));
        }

        for (LookupDisplayOptSingleEleContext ele : ctx.dispOpt.lookupDisplayOptSingleEle()) {
            List<IdentifierContext> ids = ele.identifier();
            if (ele.DOUBLE_QOUTE_CONSTANT() == null && ids != null && ids.size() == 1
                    && "ID".equalsIgnoreCase(ids.get(0).getText())) {
                IdentifierContext idCtx = ids.get(0);
                int sl = idCtx.getStart().getLine() - 1;
                int si = idCtx.getStart().getCharPositionInLine();
                Diagnostic d = createDiagnostic(sl, si, si + idCtx.getText().length(),
                        "'" + idCtx.getText() + "' (the record ID) should not be used in a lookup 'displayformat'; "
                        + "display a field of the referenced form instead",
                        DiagnosticsCodeRegistry.LOOKUP_DISPLAY_FORMAT_ID.code());
                d.setSeverity(DiagnosticSeverity.Warning);
                diagnostics.add(d);
            }
        }

        if (refFormName == null || fileContentsTracker == null) {
            return;
        }
        WorkspaceSymbolTable symbolTable = fileContentsTracker.getSymbolTable();

        symbolTable.recordFormReference(documentURI, refFormName);
        Set<String> refFormFields = symbolTable.getFormFieldsInApp(refFormName, documentURI);
        if (refFormFields == null) {
            return;
        }

        AppSymbolTable appTable = symbolTable.getAppForDocument(documentURI);
        FormSymbol refFormSymbol = appTable != null ? appTable.getForm(refFormName) : null;

        for (LookupDisplayOptSingleEleContext ele : ctx.dispOpt.lookupDisplayOptSingleEle()) {
            if (ele.DOUBLE_QOUTE_CONSTANT() != null) {
                continue;
            }
            List<IdentifierContext> ids = ele.identifier();
            if (ids == null || ids.isEmpty()) {
                continue;
            }
            IdentifierContext firstCtx = ids.get(0);
            String firstName = firstCtx.getText();

            symbolTable.recordFieldReference(documentURI, refFormName, firstName);
            if (!refFormFields.contains(firstName)
                    && !SYSTEM_FIELDS.contains(firstName.toLowerCase())) {
                int sl = firstCtx.getStart().getLine() - 1;
                int si = firstCtx.getStart().getCharPositionInLine();
                int ei = si + firstName.length();
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "'" + firstName + "' does not exist in form '" + refFormName + "'",
                        DiagnosticsCodeRegistry.LOOKUP_DISPLAY_FIELD_NOT_IN_FORM.code()));
                }
                else {

                    FieldSymbol fieldSym = refFormSymbol != null
                            ? refFormSymbol.getField(firstName) : null;
                    if (fieldSym != null && fieldSym.isLookup()) {
                        int sl = firstCtx.getStart().getLine() - 1;
                        int si = firstCtx.getStart().getCharPositionInLine();
                        int ei = si + firstName.length();
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "Lookup field does not supported in displayformat '"
                                + firstName + "'", DiagnosticsCodeRegistry.LOOKUP_IN_DISPLAY_FORMAT.code()));
                    }
                    else if (ids.size() == 1 && fieldSym != null) {
                        String unsupportedType = unsupportedDisplayFieldType(fieldSym);
                        if (unsupportedType != null) {
                            int sl = firstCtx.getStart().getLine() - 1;
                            int si = firstCtx.getStart().getCharPositionInLine();
                            int ei = si + firstName.length();

                            Diagnostic d = createDiagnostic(sl, si, ei,
                                    "The " + unsupportedType + " field '" + firstName + "' of form '" + refFormName
                                    + "' cannot be used as a lookup display field",
                                    DiagnosticsCodeRegistry.LOOKUP_DISPLAY_FIELD_TYPE_UNSUPPORTED.code());
                            d.setSeverity(DiagnosticSeverity.Warning);
                            diagnostics.add(d);
                        }
                    }
                }
             if(ids.size()>1) {

                 IdentifierContext secondCtx = ids.get(1);
                 String secondName = secondCtx.getText();
                 FieldSymbol fieldSym = refFormSymbol != null
                         ? refFormSymbol.getField(firstName) : null;
                 if (fieldSym==null || !fieldSym.getCompositeSubFields().contains(secondName)) {
                     int sl = secondCtx.getStart().getLine() - 1;
                     int si = secondCtx.getStart().getCharPositionInLine();
                     int ei = si + secondName.length();
                     diagnostics.add(createDiagnostic(sl, si, ei,
                             "'" + secondName + "' Invalid CompositeField",
                             DiagnosticsCodeRegistry.LOOKUP_DISPLAY_FIELD_NOT_IN_FORM.code()));
                 }
             }
        }
    }

    private static String unsupportedDisplayFieldType(FieldSymbol fieldSym) {
        if (fieldSym.isUsersField()) {
            return "users";
        }
        if (fieldSym.isBarcodeField() && fieldSym.isTextDisplay()) {
            return "text barcode";
        }
        String type = fieldSym.getFieldType();
        if (type == null) {
            return null;
        }
        switch (type.toLowerCase()) {
            case "textarea":
            case "multiline":
                return "multi line";
            case "richtext":
                return "rich text";
            case "datetime":
                return "date-time";
            default:
                return null;
        }
    }

    private static void validateBidirectionalField(AttributeRuleContext attrRule,
                                                    String refFormName,
                                                    FileContentsTracker fileContentsTracker,
                                                    URI documentURI,
                                                    List<Diagnostic> diagnostics) {
        if (attrRule.labCon == null) {
            return;
        }
        String raw = attrRule.labCon.getText().trim();
        String fieldName = stripQuotes(raw);
        if (fieldName.isEmpty()) {
            return;
        }

        fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, refFormName, fieldName);
        Set<String> refFormFields = fileContentsTracker.getSymbolTable()
                .getFormFieldsInApp(refFormName, documentURI);
        if (refFormFields == null) {
            return;
        }
        if (!refFormFields.contains(fieldName)) {
            int sl = attrRule.labCon.getStart().getLine() - 1;
            int si = attrRule.labCon.getStart().getCharPositionInLine();
            int ei = attrRule.labCon.getStop().getCharPositionInLine()
                    + attrRule.labCon.getStop().getText().length();
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "Field '" + fieldName + "' does not exist in form '" + refFormName + "'",
                    DiagnosticsCodeRegistry.LOOKUP_DISPLAY_FIELD_NOT_IN_FORM.code()));
        }
    }

    private static void validateSortByFields(ViewSortByContext sortByCtx,
                                              String refFormName,
                                              FileContentsTracker fileContentsTracker,
                                              URI documentURI,
                                              List<Diagnostic> diagnostics) {
        WorkspaceSymbolTable symbolTable = fileContentsTracker.getSymbolTable();

        symbolTable.recordFormReference(documentURI, refFormName);
        Set<String> refFormFields = symbolTable.getFormFieldsInApp(refFormName, documentURI);
        if (refFormFields == null) {
            return;
        }

        AppSymbolTable appTable = symbolTable.getAppForDocument(documentURI);
        FormSymbol refFormSymbol = appTable != null ? appTable.getForm(refFormName) : null;

        for (ViewSortColumnContext col : sortByCtx.viewSortColumn()) {
            SortColumnContext sortCol = col.col;
            if (sortCol == null) {
                continue;
            }

            if (sortCol.identifier() != null) {

                String fieldName = sortCol.identifier().getText();
                if (fieldName.isEmpty()) { continue; }
                symbolTable.recordFieldReference(documentURI, refFormName, fieldName);
                IdentifierContext id = sortCol.identifier();
                int sl = id.getStart().getLine() - 1;
                int si = id.getStart().getCharPositionInLine();
                int ei = id.getStop().getCharPositionInLine()
                         + id.getStop().getText().length();
                if (!refFormFields.contains(fieldName)) {
                    diagnostics.add(createDiagnostic(sl, si, ei,
                            "Field '" + fieldName + "' does not exist in form '" + refFormName + "'",
                            DiagnosticsCodeRegistry.LOOKUP_REFERENCED_FIELD_NOT_IN_FORM.code()));
                } else if (refFormSymbol != null) {

                    FieldSymbol fieldSym = refFormSymbol.getField(fieldName);
                    if (fieldSym != null && fieldSym.isLookup()) {
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "Lookup field '" + fieldName + "' cannot be used directly in 'sort by'; "
                                + "use '" + fieldName + ".<FieldName>' format instead",
                                DiagnosticsCodeRegistry.LOOKUP_FIELD_IN_SORT_BY.code()));
                    }
                }

            } else if (sortCol.fetchField() != null
                    && sortCol.fetchField().identifier().size() >= 2) {

                IdentifierContext lookupId  = sortCol.fetchField().identifier().get(0);
                IdentifierContext subFieldId = sortCol.fetchField().identifier().get(1);
                String lookupFieldName = lookupId.getText();
                String subFieldName    = subFieldId.getText();
                if (lookupFieldName.isEmpty()) { continue; }

                symbolTable.recordFieldReference(documentURI, refFormName, lookupFieldName);
                if (!refFormFields.contains(lookupFieldName)) {
                    int sl = lookupId.getStart().getLine() - 1;
                    int si = lookupId.getStart().getCharPositionInLine();
                    int ei = lookupId.getStop().getCharPositionInLine()
                             + lookupId.getStop().getText().length();
                    diagnostics.add(createDiagnostic(sl, si, ei,
                            "Field '" + lookupFieldName + "' does not exist in form '" + refFormName + "'",
                            DiagnosticsCodeRegistry.LOOKUP_REFERENCED_FIELD_NOT_IN_FORM.code()));
                    continue;
                }

                if (refFormSymbol == null || subFieldName.isEmpty()) { continue; }
                FieldSymbol lookupFieldSym = refFormSymbol.getField(lookupFieldName);
                if (lookupFieldSym == null || !lookupFieldSym.isLookup()) { continue; }
                String lookupTargetForm = lookupFieldSym.getLookupFormName();
                if (lookupTargetForm == null || lookupTargetForm.isEmpty()) { continue; }

                symbolTable.recordFieldReference(documentURI, lookupTargetForm, subFieldName);
                Set<String> targetFormFields = symbolTable.getFormFieldsInApp(lookupTargetForm, documentURI);
                if (targetFormFields == null) { continue; }
                if (!targetFormFields.contains(subFieldName)) {
                    int sl = subFieldId.getStart().getLine() - 1;
                    int si = subFieldId.getStart().getCharPositionInLine();
                    int ei = subFieldId.getStop().getCharPositionInLine()
                             + subFieldId.getStop().getText().length();
                    diagnostics.add(createDiagnostic(sl, si, ei,
                            "Field '" + subFieldName + "' does not exist in form '" + lookupTargetForm + "'",
                            DiagnosticsCodeRegistry.LOOKUP_REFERENCED_FIELD_NOT_IN_FORM.code()));
                }
            }
        }
    }

    private static void validateInlineGridSortBy(ViewSortByContext sortByCtx,
                                                  Set<String> inlineFieldNames,
                                                  List<Diagnostic> diagnostics) {
        for (ViewSortColumnContext col : sortByCtx.viewSortColumn()) {
            SortColumnContext sortCol = col.col;
            if (sortCol == null) {
                continue;
            }
            if (sortCol.identifier() != null) {

                String fieldName = sortCol.identifier().getText();
                if (fieldName.isEmpty()) { continue; }
                boolean inInline = inlineFieldNames.contains(fieldName);
                if (!inInline && !SYSTEM_FIELDS.contains(fieldName.toLowerCase())) {
                    int sl = sortCol.identifier().getStart().getLine() - 1;
                    int si = sortCol.identifier().getStart().getCharPositionInLine();
                    int ei = sortCol.identifier().getStop().getCharPositionInLine()
                             + sortCol.identifier().getStop().getText().length();
                    diagnostics.add(createDiagnostic(sl, si, ei,
                            "Field '" + fieldName + "' does not exist in this subform", DiagnosticsCodeRegistry.LOOKUP_REFERENCED_FIELD_NOT_IN_FORM.code()));
                }
            }

        }
    }

    private static final Set<String> USERS_DISPLAY_FORMAT_VALUES = Collections.unmodifiableSet(
            new java.util.HashSet<>(java.util.Arrays.asList(
                    "username", "emailid", "firstname", "lastname",
                    "name", "firstname_lastname", "lastname_firstname", "mobilenumber"
            )));

    private static void validateUsersDisplayFormat(LookupDisplayFormatContext ctx,
                                                    List<Diagnostic> diagnostics) {
        if (ctx == null || ctx.dispOpt == null) {
            return;
        }
        for (LookupDisplayOptSingleEleContext ele : ctx.dispOpt.lookupDisplayOptSingleEle()) {
            if (ele.DOUBLE_QOUTE_CONSTANT() != null) {
                continue;
            }
            List<IdentifierContext> ids = ele.identifier();
            if (ids == null || ids.isEmpty()) {
                continue;
            }
            IdentifierContext fieldCtx = ids.get(ids.size() - 1);
            String fieldName = fieldCtx.getText();
            if (!USERS_DISPLAY_FORMAT_VALUES.contains(fieldName.toLowerCase())) {
                int sl = fieldCtx.getStart().getLine() - 1;
                int si = fieldCtx.getStart().getCharPositionInLine();
                int ei = si + fieldName.length();
                Diagnostic d = createDiagnostic(sl, si, ei,
                        "'" + fieldName + "' is not a valid users field display attribute; "
                        + "expected one of: username, emailid, firstname, lastname, "
                        + "name, lastname_firstname, mobilenumber", DiagnosticsCodeRegistry.USERS_FIELD_DISPLAY_INVALID.code());
                d.setSeverity(DiagnosticSeverity.Warning);
                diagnostics.add(d);
            }
        }
    }

    private static String extractRefFormNameFromSubformval(SubformvalContext subformval) {
        LookupDefOptContext lookupDefOpt = subformval.lookupDefOpt();
        if (lookupDefOpt == null) {
            return null;
        }
        MyFetchEndlessContext mfe = lookupDefOpt.myFetchEndless();
        if (mfe != null) {

            int memberCount = mfe.memberIdentifier().size();
            if (memberCount == 1) {
                return mfe.identifier().getText();
            } else if (memberCount == 2) {
                return mfe.memberIdentifier().get(0).getText();
            }
            return null;
        }
        FormObjContext formObj = lookupDefOpt.formObj();
        if (formObj != null && formObj.formPath() != null
                && !formObj.formPath().identifier().isEmpty()) {
            return formObj.formPath().identifier().get(0).getText();
        }
        return null;
    }

    private static String extractRefFormNameFromAttributeValue(String valueText) {
        if (valueText == null || valueText.startsWith("{")) {
            return null;
        }
        String[] parts = valueText.split("\\.", -1);
        if (parts.length == 2) {
            return parts[0];
        } else if (parts.length == 3) {
            return parts[1];
        }
        return null;
    }

    private static void validateNewEntry(NewentryContext ctx, String fieldType,
                                          boolean isLookupCapable, List<Diagnostic> diagnostics) {
        if (!isLookupCapable) {
            int startLine = ctx.getStart().getLine() - 1;
            int startIndex = ctx.getStart().getCharPositionInLine();
            int endIndex = startIndex + ctx.getStart().getText().length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'Allow New Entries' is not supported for field type '" + fieldType + "'", DiagnosticsCodeRegistry.FIELD_ALLOW_NEW_ENTRIES_UNSUPPORTED.code()));
        }
    }

    private static final int MAX_LOOKUP_PASS_PARAMS = 10;
    private static final int MAX_MULTI_FILE_COUNT = 10;

    private static final Set<String> PASS_PARAM_EXCLUDED_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "section", "plaintext", "notes", "url", "image", "upload", "uploadfile", "upload file",
            "signature", "audio", "video", "autonumber", "formula", "script", "barcode", "qrcode",
            "users", "user", "grid"
    )));

    private static final Set<String> PASS_PARAM_EXCLUDED_SYSTEM_FIELDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "added_user", "modified_user"
    )));

    private static void validateSetValues(NewentryContext newEntry, FieldDefContext fieldCtx, String lookupRefFormName,
                                          FileContentsTracker fileContentsTracker, URI documentURI,
                                          List<Diagnostic> diagnostics) {
        if (newEntry.newentryAttr() == null) {
            return;
        }
        List<SetvalueattrContext> mappings = new ArrayList<>();
        for (SetvaluesContext setValues : newEntry.newentryAttr().setvalues()) {
            mappings.addAll(setValues.setvalueattr());
        }
        if (mappings.isEmpty()) {
            return;
        }
        if (mappings.size() > MAX_LOOKUP_PASS_PARAMS) {
            SetvaluesContext first = newEntry.newentryAttr().setvalues(0);
            int sl = first.getStart().getLine() - 1;
            int si = first.getStart().getCharPositionInLine();
            diagnostics.add(createDiagnostic(sl, si, si + "set values".length(),
                    "You can only map a maximum of " + MAX_LOOKUP_PASS_PARAMS + " fields in 'set values'",
                    DiagnosticsCodeRegistry.LOOKUP_SET_VALUES_LIMIT_EXCEEDED.code()));
        }

        boolean inSubForm = fieldCtx.getParent() instanceof FieldAttrContext;
        FormSymbol refForm = null;
        FormSymbol baseForm = null;
        String refFormName = null;
        if (!inSubForm && fileContentsTracker != null && fileContentsTracker.getSymbolTable() != null) {
            WorkspaceSymbolTable st = fileContentsTracker.getSymbolTable();
            String baseFormName = st.getFormName(documentURI);
            baseForm = baseFormName != null ? st.resolveFormSymbol(baseFormName, documentURI) : null;
            refFormName = lookupRefFormName;
            if (baseForm != null && fieldCtx.fieldName != null) {
                FieldSymbol self = baseForm.getField(stripQuotes(fieldCtx.fieldName.getText()));
                if (self != null && self.getLookupFormName() != null) {
                    refFormName = self.getLookupFormName();
                }
            }
            if (refFormName != null) {
                if (st.getFormFieldsInApp(refFormName, documentURI) != null) {
                    refForm = st.resolveFormSymbol(refFormName, documentURI);
                }
            }
            if (baseForm != null && baseForm.getFieldNames().isEmpty() && baseForm.isFromWorkspaceScan()) {
                baseForm = null;
            }
        }

        Set<String> seenRefFields = new HashSet<>();
        for (SetvalueattrContext mapping : mappings) {
            List<IdentifierContext> all = mapping.identifier();
            List<IdentifierContext> values = mapping.value;
            int refCount = all.size() - values.size();
            if (refCount <= 0) {
                continue;
            }
            StringBuilder ref = new StringBuilder();
            for (int i = 0; i < refCount; i++) {
                if (i > 0) {
                    ref.append('.');
                }
                ref.append(all.get(i).getText());
            }
            String refField = ref.toString();
            IdentifierContext refStart = all.get(0);
            IdentifierContext refEnd = all.get(refCount - 1);
            int sl = refStart.getStart().getLine() - 1;
            int refSi = refStart.getStart().getCharPositionInLine();
            int refEi = refEnd.getStop().getCharPositionInLine() + refEnd.getStop().getText().length();

            if (values.size() < 2 || !"input".equals(values.get(0).getText())) {
                IdentifierContext vEnd = values.get(values.size() - 1);
                int vsi = values.get(0).getStart().getCharPositionInLine();
                int vei = vEnd.getStop().getCharPositionInLine() + vEnd.getStop().getText().length();
                diagnostics.add(createDiagnostic(values.get(0).getStart().getLine() - 1, vsi, vei,
                        "Invalid 'set values' mapping for '" + refField + "': the value must be input.<FieldName>",
                        DiagnosticsCodeRegistry.LOOKUP_SET_VALUES_SYNTAX_INVALID.code()));
                continue;
            }
            StringBuilder base = new StringBuilder();
            for (int i = 1; i < values.size(); i++) {
                if (i > 1) {
                    base.append('.');
                }
                base.append(values.get(i).getText());
            }
            String baseField = base.toString();
            IdentifierContext baseStart = values.get(1);
            IdentifierContext baseEnd = values.get(values.size() - 1);
            int baseSi = baseStart.getStart().getCharPositionInLine();
            int baseEi = baseEnd.getStop().getCharPositionInLine() + baseEnd.getStop().getText().length();

            if (!seenRefFields.add(refField.toLowerCase())) {
                diagnostics.add(createDiagnostic(sl, refSi, refEi,
                        "Field '" + refField + "' already used in the 'set values' mapping",
                        DiagnosticsCodeRegistry.LOOKUP_SET_VALUES_FIELD_DUPLICATE.code()));
                continue;
            }

            if (refFormName != null) {

                fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, refFormName, all.get(0).getText());
            }
            if (refForm != null) {
                String error = passParamFieldError(refForm, refField);
                if (error == null && refField.indexOf('.') > 0) {

                    String parent = refField.substring(0, refField.indexOf('.'));
                    for (SetvalueattrContext other : mappings) {
                        int otherRefCount = other.identifier().size() - other.value.size();
                        if (otherRefCount == 1 && other.identifier().get(0).getText().equalsIgnoreCase(parent)) {
                            diagnostics.add(createDiagnostic(sl, refSi, refEi,
                                    "For composite field '" + refField + "', both the parent field and the subfield "
                                    + "cannot be mapped together",
                                    DiagnosticsCodeRegistry.LOOKUP_SET_VALUES_FIELD_DUPLICATE.code()));
                            break;
                        }
                    }
                }
                if (reportPassParamError(error, refField, refFormName, sl, refSi, refEi, diagnostics)) {
                    continue;
                }
            }
            if (baseForm != null) {
                String error = passParamFieldError(baseForm, baseField);
                reportPassParamError(error, baseField, baseForm.getLinkName(),
                        baseStart.getStart().getLine() - 1, baseSi, baseEi, diagnostics);
            }
        }
    }

    private static String passParamFieldError(FormSymbol form, String fieldPath) {
        String[] parts = fieldPath.split("\\.", -1);
        if (parts.length == 1 && SYSTEM_FIELDS.contains(parts[0].toLowerCase())) {
            return PASS_PARAM_EXCLUDED_SYSTEM_FIELDS.contains(parts[0].toLowerCase()) ? "unsupported" : null;
        }
        FieldSymbol field = form.getField(parts[0]);

        if (field == null || parts.length > 2 || !parts[0].equals(field.getLinkName())) {
            return "missing";
        }
        if (parts.length == 2) {
            for (String sub : field.getCompositeSubFields()) {
                if (sub.equalsIgnoreCase(parts[1])) {
                    return null;
                }
            }
            return "missing";
        }
        String type = field.getFieldType() != null ? field.getFieldType().toLowerCase() : "";
        if (PASS_PARAM_EXCLUDED_TYPES.contains(type) || field.isUsersField() || field.isZiaField()
                || field.isFormulaField() || field.isSubFormField() || field.isBarcodeField()) {
            return "unsupported";
        }
        return null;
    }

    private static boolean reportPassParamError(String error, String fieldPath, String formName,
                                                int sl, int si, int ei, List<Diagnostic> diagnostics) {
        if ("missing".equals(error)) {
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "'" + fieldPath + "' does not exist in form '" + formName + "'",
                    DiagnosticsCodeRegistry.LOOKUP_SET_VALUES_FIELD_NOT_FOUND.code()));
            return true;
        }
        if ("unsupported".equals(error)) {
            diagnostics.add(createDiagnostic(sl, si, ei,
                    "Mapping is not applicable to the '" + fieldPath + "' field",
                    DiagnosticsCodeRegistry.LOOKUP_SET_VALUES_FIELD_UNSUPPORTED.code()));
            return true;
        }
        return false;
    }

    private static void validateUploadFileCount(FieldDefContext ctx, String fieldType, List<Diagnostic> diagnostics) {
        AttributeRuleContext fileCount = null;
        for (FieldAttrContext fa : ctx.fieldAttr()) {
            AttributeRuleContext ar = fa.attributeRule();
            if (ar != null && ar.labCon != null && !ar.identifier().isEmpty()
                    && "filecount".equals(buildAttributeKey(ar.identifier()))) {
                fileCount = ar;
            }
        }
        if (fileCount == null) {
            return;
        }
        String value = fileCount.labCon.getText().trim();
        if (value.matches("\\d+")) {
            long count = value.length() > 9 ? Long.MAX_VALUE : Long.parseLong(value);
            if (count <= 0 || count > MAX_MULTI_FILE_COUNT) {
                int sl = fileCount.labCon.getStart().getLine() - 1;
                int si = fileCount.labCon.getStart().getCharPositionInLine();
                diagnostics.add(createDiagnostic(sl, si, si + value.length(),
                        "Invalid file count. The file count must be between 1 and " + MAX_MULTI_FILE_COUNT,
                        DiagnosticsCodeRegistry.FIELD_FILE_COUNT_INVALID.code()));
            }
        }
        if (!"image".equals(fieldType)) {
            return;
        }
        for (FieldAttrContext fa : ctx.fieldAttr()) {
            ParserRuleContext at = null;
            String prop = null;
            if (fa.aspectOption() != null && fa.aspectOption().t != null
                    && !"original".equalsIgnoreCase(fa.aspectOption().t.getText().trim())) {
                at = fa.aspectOption();
                prop = "aspect ratio";
            } else if (fa.sourceOption() != null && !fa.sourceOption().PUBLIC_URL().isEmpty()) {
                at = fa.sourceOption();
                prop = "public_url";
            } else if (fa.target() != null && fa.target().SAME() != null) {
                at = fa.target();
                prop = "target";
            } else if (fa.richTextEnableAttr() != null && !fa.richTextEnableAttr().LINK().isEmpty()) {
                at = fa.richTextEnableAttr();
                prop = "link";
            } else if (fa.richTextEnableAttr() != null && !fa.richTextEnableAttr().TITLE().isEmpty()) {
                at = fa.richTextEnableAttr();
                prop = "title";
            }
            if (at != null) {
                int sl = at.getStart().getLine() - 1;
                int si = at.getStart().getCharPositionInLine();
                int ei = at.getStop().getLine() == at.getStart().getLine()
                        ? at.getStop().getCharPositionInLine() + at.getStop().getText().length()
                        : si + at.getStart().getText().length();
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "'" + prop + "' property is not supported for multi-image upload field",
                        DiagnosticsCodeRegistry.MULTI_IMAGE_PROPERTY_UNSUPPORTED.code()));
            }
        }
    }

    private static void validateAllowedHours(FieldDefContext ctx, List<Diagnostic> diagnostics) {
        String fieldLinkName = ctx.fieldName != null ? stripQuotes(ctx.fieldName.getText()) : "";
        for (FieldAttrContext fa : ctx.fieldAttr()) {
            CustomAllowHoursContext ah = fa.customAllowHours();
            if (ah == null || ah.customHourRange() == null || ah.customHourRange().hourFormat().size() != 2) {
                continue;
            }
            CustomHourRangeContext range = ah.customHourRange();
            int start = parseAllowedHour(range.hourFormat(0));
            int end = parseAllowedHour(range.hourFormat(1));
            int sl = range.getStart().getLine() - 1;
            int si = range.getStart().getCharPositionInLine();
            int ei = range.getStop().getCharPositionInLine() + range.getStop().getText().length();
            if (start < 0 || end < 0) {
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Invalid allowedhours value for the field '" + fieldLinkName
                        + "'. Expected format is HH:MM-HH:MM",
                        DiagnosticsCodeRegistry.FIELD_ALLOWED_HOURS_INVALID.code()));
            } else if (end < start) {
                diagnostics.add(createDiagnostic(sl, si, ei,
                        "Start time should be less than end time in allowedhours of the field '" + fieldLinkName + "'",
                        DiagnosticsCodeRegistry.FIELD_ALLOWED_HOURS_INVALID.code()));
            }
        }
    }

    private static int parseAllowedHour(HourFormatContext hf) {
        if (hf.WHOLE_NUMBER_CONSTANT().size() != 2) {
            return -1;
        }
        String h = hf.WHOLE_NUMBER_CONSTANT(0).getText();
        String m = hf.WHOLE_NUMBER_CONSTANT(1).getText();
        if (h.length() > 2 || m.length() > 2 || Integer.parseInt(m) > 59) {
            return -1;
        }
        int hour = Integer.parseInt(h);
        if (hf.MERIDIEMFORMATS() == null) {
            return hour <= 23 ? hour : -1;
        }
        if (hour < 1 || hour > 12) {
            return -1;
        }
        boolean pm = hf.MERIDIEMFORMATS().getText().toLowerCase().startsWith("p");
        return (hour % 12) + (pm ? 12 : 0);
    }

    private static void validateFieldAttributeValue(String keyStr, String fieldType,
                                                     AttributeRuleContext attrRule,
                                                     List<Diagnostic> diagnostics) {
        if (attrRule.labCon == null) {
            return;
        }
        String value = attrRule.labCon.getText().trim();
        int startLine = attrRule.getStart().getLine() - 1;
        int startIndex = attrRule.labCon.getStart().getCharPositionInLine();
        int endIndex = attrRule.labCon.getStop().getCharPositionInLine()
                + attrRule.labCon.getStop().getText().length();

        switch (keyStr) {

            case "maxchar":
                validateMaxChar(value, fieldType, startLine, startIndex, endIndex, diagnostics);
                break;
            case "decimalplace":
                validateDecimalPlace(value, fieldType, startLine, startIndex, endIndex, diagnostics);
                break;
            case "initialvalue":
                validateInitialValue(value, fieldType, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;
            case "defaultvalue":

                validateInitialValue(value, fieldType, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;
            case "startindex":
            case "duration":
                validatePositiveInteger(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;

            case "private":
            case "personaldata":
            case "isencrypted":
            case "isephi":
            case "othersoption":
            case "searchable":
            case "advancedfieldsearch":
            case "autowidth":
            case "manualinput":
            case "qrcode":
            case "barcode":
            case "showonload":
            case "showgallery":
            case "timerallowed":
            case "switchcamera":
            case "submitonscan":
            case "annotation":
            case "compression":
            case "islinkenabled":
                validateBooleanAttr(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;

            case "height":
                validatePixelOrIntegerAttr(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;
            case "row":

                validatePositiveInteger(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;
            case "column":
            case "layout":
            case "maxrow":
            case "defaultrow":
            case "mins_displayinterval":
            case "previewduration":
            case "filecount":
                validateIntegerAttr(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;

            case "format":
                validateFormatAttr(value, fieldType, startLine, startIndex, endIndex, diagnostics);
                break;

            case "tooltip":
                validateStringAttr(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                validateTooltipLength(value, startLine, startIndex, endIndex, diagnostics);
                break;
            case "allowedfileformats":
                validateAllowedFileFormats(value, startLine, startIndex, endIndex, diagnostics);
                break;
            case "alloweddays":
                validateStringAttr(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;
            case "allowedhours":

                if ("datetime".equals(fieldType) || "time".equals(fieldType)) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "Invalid allowedhours value. Expected format is HH:MM-HH:MM without quotes",
                            DiagnosticsCodeRegistry.FIELD_ALLOWED_HOURS_INVALID.code()));
                } else {
                    validateStringAttr(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                }
                break;
            case "viewtype":
                validateViewTypeAttr(value, startLine, startIndex, endIndex, diagnostics);
                break;
            case "sorttype":
                validateSortType(value, startLine, startIndex, endIndex, diagnostics);
                break;
            case "defaultcountry":
                validateDefaultCountry(value, startLine, startIndex, endIndex, diagnostics);
                break;
            case "allowedcountries":
            case "defaultcountries":
                validateCountryCodes(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;

            case "values":
                validateListAttr(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;

            case "sortorder":
                validateSortOrder(value, startLine, startIndex, endIndex, diagnostics);
                break;
            case "barcodetype":
                validateBarcodeType(value, startLine, startIndex, endIndex, diagnostics);
                break;
            case "width":
                validateWidth(value, startLine, startIndex, endIndex, diagnostics);
                break;

            case "timedisplayoptions":
                validateTimeDisplayOptions(value, startLine, startIndex, endIndex, diagnostics);
                break;

            case "displaytype":
                validateDisplayType(value, fieldType, startLine, startIndex, endIndex, diagnostics);
                break;

            case "visibility":
                validateBooleanAttr(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;

            case "bidirectional":
                break;

            case "usemap":
            case "inlinesearch":
            case "capture_coordinates":
            case "adjust_using_map":
                validateBooleanAttr(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;

            case "value":
                validateValueAttr(value, fieldType, startLine, startIndex, endIndex, diagnostics);
                break;

            case "arsets":
                validateListAttr(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;

            case "integservice":
            case "integmodule":
            case "integfield":
            case "integconnection":
                validateStringAttr(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;

            case "datasource":
                break;

            case "camera":
                validateCameraType(value, startLine, startIndex, endIndex, diagnostics);
                break;

            case "usertype":
                validateUserType(value, startLine, startIndex, endIndex, diagnostics);
                break;

            case "displayname":
                validateStringAttr(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;

            case "datasourcefield":
                break;

            case "must":
            case "unique":
                validateBooleanAttr(value, keyStr, startLine, startIndex, endIndex, diagnostics);
                break;

            case "toolbar":
                break;
        }
    }

    public static boolean isMultiSelectUsersField(FieldDefContext ctx) {
        String rawType = null;
        String module = null;
        boolean hasService = false;
        for (FieldAttrContext fieldAttr : ctx.fieldAttr()) {
            if (fieldAttr.fieldTypeDef() != null) {
                rawType = fieldAttr.fieldTypeDef().t.getText().toLowerCase().trim();
            } else if (fieldAttr.attributeRule() != null && !fieldAttr.attributeRule().identifier().isEmpty()) {
                String key = buildAttributeKey(fieldAttr.attributeRule().identifier());
                if ("type".equals(key) && fieldAttr.attributeRule().labelcontent() != null) {
                    rawType = fieldAttr.attributeRule().labelcontent().getText().toLowerCase().trim();
                } else if ("module".equals(key) && fieldAttr.attributeRule().labCon != null) {
                    module = stripQuotes(fieldAttr.attributeRule().labCon.getText().trim()).toLowerCase();
                } else if ("service".equals(key)) {
                    hasService = true;
                }
            }
        }
        return "list".equals(rawType) && !hasService
                && ("users".equals(module) || "portal users".equals(module));
    }

    static List<List<org.antlr.v4.runtime.Token>> listItems(org.antlr.v4.runtime.ParserRuleContext value) {
        List<org.antlr.v4.runtime.Token> tokens = new ArrayList<>();
        collectTokens(value, tokens);
        List<List<org.antlr.v4.runtime.Token>> items = new ArrayList<>();
        if (tokens.size() < 2) {
            return items;
        }
        String open = tokens.get(0).getText();
        String close = tokens.get(tokens.size() - 1).getText();
        if (!("{".equals(open) && "}".equals(close)) && !("[".equals(open) && "]".equals(close))) {
            return items;
        }
        int depth = 0;
        List<org.antlr.v4.runtime.Token> current = new ArrayList<>();
        for (int i = 1; i < tokens.size() - 1; i++) {
            org.antlr.v4.runtime.Token t = tokens.get(i);
            String text = t.getText();
            if (depth == 0 && ",".equals(text)) {
                items.add(current);
                current = new ArrayList<>();
                continue;
            }
            if ("{".equals(text) || "[".equals(text) || "(".equals(text)) {
                depth++;
            } else if ("}".equals(text) || "]".equals(text) || ")".equals(text)) {
                depth--;
            }
            current.add(t);
        }
        if (!current.isEmpty() || !items.isEmpty()) {
            items.add(current);
        }
        return items;
    }

    private static void collectTokens(org.antlr.v4.runtime.tree.ParseTree node, List<org.antlr.v4.runtime.Token> out) {
        if (node instanceof org.antlr.v4.runtime.tree.TerminalNode terminal) {
            if (terminal.getSymbol().getType() != org.antlr.v4.runtime.Token.EOF) {
                out.add(terminal.getSymbol());
            }
            return;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            collectTokens(node.getChild(i), out);
        }
    }

    private static void validateDuplicateArSets(AttributeRuleContext attrRule, FieldDefContext ctx,
                                                List<Diagnostic> diagnostics) {
        if (attrRule.labCon == null) {
            return;
        }
        Set<String> exact = new HashSet<>();
        Set<String> normalized = new HashSet<>();
        for (List<org.antlr.v4.runtime.Token> item : listItems(attrRule.labCon)) {
            if (item.size() != 1) {
                continue;
            }
            org.antlr.v4.runtime.Token tok = item.get(0);
            String set = unescapeString(stripQuotes(tok.getText())).trim();
            if (!exact.add(set)) {
                continue;
            }
            String norm = java.text.Normalizer.normalize(set.toLowerCase(), java.text.Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "");
            if (!normalized.add(norm)) {
                int start = tok.getCharPositionInLine();
                diagnostics.add(createDiagnostic(tok.getLine() - 1, start, start + tok.getText().length(),
                        "Field " + stripQuotes(ctx.fieldName.getText()) + " contains duplicate AR set '" + set
                                + "' (AR sets may not differ only in case, accents or spaces)",
                        DiagnosticsCodeRegistry.AR_SET_DUPLICATE.code()));
            }
        }
    }

    private static void validateDuplicateChoices(List<org.antlr.v4.runtime.Token> choices,
                                                 FieldDefContext ctx, List<Diagnostic> diagnostics) {
        Set<String> exact = new HashSet<>();
        Set<String> normalized = new HashSet<>();
        for (org.antlr.v4.runtime.Token tok : choices) {
            String choice = unescapeString(stripQuotes(tok.getText()));
            if (!exact.add(choice)) {
                continue;
            }
            String norm = java.text.Normalizer.normalize(choice.trim().toLowerCase(), java.text.Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "");
            if (!normalized.add(norm)) {
                int line = tok.getLine() - 1;
                int start = tok.getCharPositionInLine();
                Diagnostic d = createDiagnostic(line, start, start + tok.getText().length(),
                        "Field '" + stripQuotes(ctx.fieldName.getText()) + "' value contains duplicate choice '"
                                + choice + "' (choices may not differ only in case, accents or spaces)",
                        DiagnosticsCodeRegistry.FIELD_CHOICE_DUPLICATE.code());
                d.setSeverity(DiagnosticSeverity.Warning);
                diagnostics.add(d);
            }
        }
    }

    private static void validateFieldDescription(
            com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldDescriptionContext desc,
            FieldDefContext ctx, List<Diagnostic> diagnostics) {
        List<AttributeRuleContext> rules = desc.attributeRule();
        if (rules.isEmpty()) {
            return;
        }
        AttributeRuleContext typeRule = rules.get(0);
        if (typeRule.labCon != null) {
            String type = stripQuotes(typeRule.labCon.getText().trim());
            if (!VALID_DESCRIPTION_TYPES.contains(type)) {
                int sl = typeRule.labCon.getStart().getLine() - 1;
                int si = typeRule.labCon.getStart().getCharPositionInLine();
                diagnostics.add(createDiagnostic(sl, si, si + typeRule.labCon.getText().length(),
                        "Invalid description type '" + type + "' for the field named '"
                                + stripQuotes(ctx.fieldName.getText()) + "'. Expected one of: tooltip, help_text, none",
                        DiagnosticsCodeRegistry.FIELD_DESCRIPTION_TYPE_INVALID.code()));
            }
        }
        if (rules.size() > 1 && rules.get(1).labCon != null) {
            AttributeRuleContext msg = rules.get(1);
            int sl = msg.labCon.getStart().getLine() - 1;
            int si = msg.labCon.getStart().getCharPositionInLine();
            validateTooltipLength(msg.labCon.getText().trim(), sl, si,
                    si + msg.labCon.getStart().getText().length(), diagnostics);
        }
    }

    private static void validateTooltipLength(String value, int startLine, int startIndex, int endIndex,
                                              List<Diagnostic> diagnostics) {
        if (!isQuotedString(value)) {
            return;
        }
        int length = unescapeString(stripQuotes(value)).length();
        if (length > MAX_TOOLTIP_LENGTH) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "The tooltip / description must be within " + MAX_TOOLTIP_LENGTH
                            + " characters (found " + length + ")",
                    DiagnosticsCodeRegistry.FIELD_TOOLTIP_TOO_LONG.code()));
        }
    }

    private static void validateAspectRatio(
            com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AspectOptionContext aspect,
            FieldDefContext ctx, List<Diagnostic> diagnostics) {
        if (aspect.t == null) {
            return;
        }
        String ratio = aspect.t.getText().trim();
        for (String valid : VALID_ASPECT_RATIOS) {
            if (valid.equalsIgnoreCase(ratio)) {
                return;
            }
        }
        int sl = aspect.t.getStart().getLine() - 1;
        int si = aspect.t.getStart().getCharPositionInLine();
        diagnostics.add(createDiagnostic(sl, si, si + aspect.t.getText().length(),
                "'aspect ratio' of the field '" + stripQuotes(ctx.fieldName.getText())
                        + "' should be one of: " + String.join(", ", VALID_ASPECT_RATIOS),
                DiagnosticsCodeRegistry.FIELD_ASPECT_RATIO_INVALID.code()));
    }

    private static void validateAllowedFileFormats(String value, int startLine, int startIndex, int endIndex,
                                                   List<Diagnostic> diagnostics) {
        if (!value.startsWith("{") || !value.endsWith("}")) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'allowedfileformats' expects a list, e.g. {\"pdf\", \"png\"}",
                    DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_NOT_LIST.code()));
            return;
        }
        String inner = value.substring(1, value.length() - 1).trim();
        if (inner.isEmpty()) {
            return;
        }
        String[] formats = inner.split(",");
        if (formats.length > MAX_ALLOWED_FILE_FORMATS) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "The allowed file formats exceed the maximum limit of " + MAX_ALLOWED_FILE_FORMATS
                            + " types (found " + formats.length + ")",
                    DiagnosticsCodeRegistry.FIELD_FILE_FORMAT_INVALID.code()));
        }
        for (String f : formats) {
            String format = stripQuotes(f.trim()).toLowerCase();
            if (!ALLOWED_FILE_FORMATS.contains(format)) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Unsupported file type '" + format + "' in allowed file formats",
                        DiagnosticsCodeRegistry.FIELD_FILE_FORMAT_INVALID.code()));
            }
        }
    }

    private static String unescapeString(String s) {
        return s.replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\");
    }

    private static void validateMaxChar(String value, String fieldType,
                                         int startLine, int startIndex, int endIndex,
                                         List<Diagnostic> diagnostics) {
        if (!value.matches("\\d+")) {
            return;
        }
        int maxChar = Integer.parseInt(value);
        if (maxChar <= 0) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'maxchar' must be greater than 0", DiagnosticsCodeRegistry.FIELD_MAXCHAR_NOT_POSITIVE.code()));
            return;
        }
        int limit;
        if ("number".equals(fieldType) || "currency".equals(fieldType)
                || CURRENCY_SCRIPT_TYPES.contains(fieldType)) {
            limit = MAXCHAR_LIMIT_NUMBER;
        } else if ("decimal".equals(fieldType) || "percentage".equals(fieldType)) {
            limit = MAXCHAR_LIMIT_DECIMAL;
        } else {
            limit = MAXCHAR_LIMIT_TEXT;
        }
        if (maxChar > limit) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'maxchar' must not exceed " + limit + " for field type '" + fieldType + "'", DiagnosticsCodeRegistry.FIELD_MAXCHAR_TOO_LARGE.code()));
        }
    }

    private static void validateDecimalPlace(String value, String fieldType,
                                              int startLine, int startIndex, int endIndex,
                                              List<Diagnostic> diagnostics) {

        boolean supported = "decimal".equals(fieldType) || "percentage".equals(fieldType)
                || "currency".equals(fieldType) || CURRENCY_SCRIPT_TYPES.contains(fieldType);
        if (!supported) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'decimalplace' is only supported for decimal, percentage, and currency field types", DiagnosticsCodeRegistry.FIELD_DECIMAL_PLACES_UNSUPPORTED.code()));
            return;
        }
        if (!value.matches("\\d+")) {
            return;
        }
        if (Integer.parseInt(value) < 0) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'decimalplace' must be a non-negative value", DiagnosticsCodeRegistry.FIELD_DECIMAL_PLACES_NEGATIVE.code()));
        }
    }

    private static void validateInitialValue(String value, String fieldType, String attrName,
                                              int startLine, int startIndex, int endIndex,
                                              List<Diagnostic> diagnostics) {

        if (CURRENCY_SCRIPT_TYPES.contains(fieldType)) {
            if (!value.equalsIgnoreCase("null") && !value.matches("-?\\d+(\\.\\d+)?")) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "'initialvalue' for '" + fieldType + "' expects a number or null", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
            }
            return;
        }
        switch (fieldType) {
            case "number":
            case "decimal":
            case "percentage":
            case "float":

                if (!value.equalsIgnoreCase("null") && !value.matches("-?\\d+(\\.\\d+)?")) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "'initialvalue' for '" + fieldType + "' expects a number or null", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
                }
                break;

            case "checkbox":
            case "decisionbox":

                if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "'initialvalue' for '" + fieldType + "' expects true or false", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
                }
                break;

            case "email":
                validateEmailInitialValue(value, fieldType, startLine, startIndex, endIndex, diagnostics);
                break;

            case "list":
            case "checkboxes":

                if (value.startsWith("{")) {
                    break;
                }
                validateStringOrNull(value, attrName, startLine, startIndex, endIndex, diagnostics);
                break;
            case "picklist":
            case "radiobuttons":

                validateStringOrNull(value, attrName, startLine, startIndex, endIndex, diagnostics);
                break;

            default:

                if (!isQuotedString(value)) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "'initialvalue' expects a quoted string value", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
                } else {

                    validateSystemVariableForFieldType(value, fieldType, startLine, startIndex, endIndex, diagnostics);

                    String unquoted = stripQuotes(value).trim();
                    if (("date".equals(fieldType) || "time".equals(fieldType) || "datetime".equals(fieldType))
                            && !isSystemVariable(value) && unquoted.toLowerCase().startsWith("zoho.")) {
                        diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                                "'" + unquoted + "' is not a valid initial value for a " + fieldType
                                        + " field; use ${" + unquoted + "}",
                                        DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
                    }
                }
                break;
        }
    }

    private static void validateEmailInitialValue(String value, String fieldType,
                                                   int startLine, int startIndex, int endIndex,
                                                   List<Diagnostic> diagnostics) {
        String email = stripQuotes(value);
        if (email.isEmpty()) {
            return;
        }

        if (isSystemVariable(value)) {
            validateSystemVariableForFieldType(value, fieldType, startLine, startIndex, endIndex, diagnostics);
            return;
        }
        if (!VALID_EMAIL.matcher(email).matches()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + email + "' is not a valid email address for 'initialvalue'", DiagnosticsCodeRegistry.FIELD_VALUE_INVALID.code()));
        }
    }

    private static boolean isSystemVariable(String value) {
        return stripQuotes(value).contains("${zoho.");
    }

    private static void validateSystemVariableForFieldType(String value, String fieldType,
                                                            int startLine, int startIndex, int endIndex,
                                                            List<Diagnostic> diagnostics) {
        String unquoted = stripQuotes(value);
        Pattern allowedPattern = SYSTEM_VARIABLE_PATTERNS.get(fieldType);
        if (allowedPattern == null) {

            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'initialvalue' for '" + fieldType + "' does not support system variables", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
            return;
        }
        if (value.contains("{") && !value.contains("$")) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + unquoted + "' is not a valid system variable for '" + fieldType + "' initialvalue, valid system variable value ${zoho.x}", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
            return;
        }
        Matcher sysVarMatcher = SYSTEM_VARIABLE_TOKEN.matcher(unquoted);
        if (!sysVarMatcher.find()) {
            return;
        }
        String token = sysVarMatcher.group();
        if (!allowedPattern.matcher(token).matches()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + token + "' is not a supported system variable for '" + fieldType + "' initialvalue", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
        }
    }

    private static void validateBarcodeType(String value,
                                             int startLine, int startIndex, int endIndex,
                                             List<Diagnostic> diagnostics) {
        String stripped = stripQuotes(value).trim();
        if (!VALID_BARCODE_TYPES.contains(stripped.toLowerCase())) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'barcodetype' expects one of: EAN-8, EAN-13, UPC-A, UPC-E, QR Code, Code-128", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
        }
    }

    private static void validateTimeDisplayOptions(String value,
                                                    int startLine, int startIndex, int endIndex,
                                                    List<Diagnostic> diagnostics) {
        String stripped = stripQuotes(value).trim();
        if (!VALID_TIME_DISPLAY_OPTIONS.contains(stripped)) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'timedisplayoptions' expects one of: hh:mm:ss, hh:mm", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
        }
    }

    private static void validateDisplayType(String value, String fieldType,
                                             int startLine, int startIndex, int endIndex,
                                             List<Diagnostic> diagnostics) {
        String stripped = stripQuotes(value).trim().toLowerCase();
        if (!VALID_DISPLAY_TYPES.contains(stripped)) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'displaytype' expects one of: text, textarea", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
        }
    }

    private static void validateValueAttr(String value, String fieldType,
                                           int startLine, int startIndex, int endIndex,
                                           List<Diagnostic> diagnostics) {
        switch (fieldType) {
            case "plaintext":

                if (!isQuotedString(value)) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "'value' for plaintext expects a quoted string", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
                }
                break;
            case "barcode":
            case "qrcode":

                if (!isQuotedString(value)) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "'value' for " + fieldType + " expects a quoted string expression", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
                }
                break;
            case "script":
            case "formula":

                break;
            default:

                break;
        }
    }

    private static void validatePositiveInteger(String value, String attrName,
                                                 int startLine, int startIndex, int endIndex,
                                                 List<Diagnostic> diagnostics) {
        if (!value.matches("\\d+")) {
            return;
        }
        if (Integer.parseInt(value) <= 0) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + attrName + "' must be a positive value", DiagnosticsCodeRegistry.FIELD_VALUE_NOT_POSITIVE.code()));
        }
    }

    private static void validateBooleanAttr(String value, String attrName,
                                             int startLine, int startIndex, int endIndex,
                                             List<Diagnostic> diagnostics) {
        if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + attrName + "' expects a boolean value (true/false)", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_NOT_BOOLEAN.code()));
        }
    }

    private static void validateCameraType(String value, int startLine, int startIndex, int endIndex,
                                            List<Diagnostic> diagnostics) {
        String v = stripQuotes(value).toLowerCase().trim();
        if (!v.equals("primary") && !v.equals("secondary")) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'camera' expects 'primary' or 'secondary'", DiagnosticsCodeRegistry.FIELD_CAMERA_INVALID.code()));
        }
    }

    private static void validateUserType(String value, int startLine, int startIndex, int endIndex,
                                          List<Diagnostic> diagnostics) {
        String v = stripQuotes(value).toLowerCase().trim();
        if (!v.equals("users") && !v.equals("portal users")) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'usertype' expects 'users' or 'portal users'", DiagnosticsCodeRegistry.FIELD_USER_TYPE_INVALID.code()));
        }
    }

    private static void validateIntegerAttr(String value, String attrName,
                                             int startLine, int startIndex, int endIndex,
                                             List<Diagnostic> diagnostics) {
        if (!value.matches("\\d+")) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + attrName + "' expects an integer value", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_NOT_INTEGER.code()));
        }
    }

    private static void validateStringAttr(String value, String attrName,
                                            int startLine, int startIndex, int endIndex,
                                            List<Diagnostic> diagnostics) {
        if (!isQuotedString(value)) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + attrName + "' expects a string value (e.g., \"text\")", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
        }
    }

    private static void validateViewTypeAttr(String value, int startLine, int startIndex,
                                              int endIndex, List<Diagnostic> diagnostics) {
        if (!isQuotedString(value) && !value.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'viewtype' expects a keyword or string value (e.g., list, card, table)", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
        }
    }

    private static void validateFormatAttr(String value, String fieldType,
                                            int startLine, int startIndex, int endIndex,
                                            List<Diagnostic> diagnostics) {
        if ("script".equals(fieldType) || "formula".equals(fieldType)) {

            String stripped = value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2
                    ? value.substring(1, value.length() - 1) : value;
            if (!VALID_DISPLAY_FORMATS.contains(stripped.toLowerCase())) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "'format' for script/formula expects one of: "
                                + String.join(", ", VALID_DISPLAY_FORMATS), DiagnosticsCodeRegistry.FIELD_FORMAT_INVALID.code()));
            }
        } else {

            if (!VALID_SEPARATOR_FORMATS.contains(value.toLowerCase())) {
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "'format' expects one of: "
                                + String.join(", ", VALID_SEPARATOR_FORMATS), DiagnosticsCodeRegistry.FIELD_FORMAT_INVALID.code()));
            }
        }
    }

    private static void validateStringOrNull(String value, String attrName,
                                              int startLine, int startIndex, int endIndex,
                                              List<Diagnostic> diagnostics) {
        if (!isQuotedString(value) && !value.equalsIgnoreCase("null")) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + attrName + "' expects a string value (e.g., \"text\") or null", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_VALUE_INVALID.code()));
        }
    }

    private static void validateListAttr(String value, String attrName,
                                          int startLine, int startIndex, int endIndex,
                                          List<Diagnostic> diagnostics) {
        if (!value.startsWith("{")) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + attrName + "' expects a list value (e.g., {\"Option1\", \"Option2\"})", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_NOT_LIST.code()));
        }
    }

    private static void validateSortOrder(String value, int startLine, int startIndex, int endIndex,
                                           List<Diagnostic> diagnostics) {
        String order = stripQuotes(value).toLowerCase();
        if (!order.equals("asc") && !order.equals("ascending")) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'sortorder' expects 'asc' or 'ascending'", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_OPTION_INVALID.code()));
        }
    }

    private static void validateSortType(String value, int startLine, int startIndex, int endIndex,
                                          List<Diagnostic> diagnostics) {
        String v = stripQuotes(value).toLowerCase();
        if (!v.equals("disabled") && !v.equals("field_based") && !v.equals("custom")&& !v.equals("fieldbased")) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'sorttype' expects one of: disabled, field_based, fieldbased, custom", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_OPTION_INVALID.code()));
        }
    }

    private static void validateDefaultCountry(String value, int startLine, int startIndex, int endIndex,
                                                List<Diagnostic> diagnostics) {
        String code = stripQuotes(value);
        if (!VALID_COUNTRY_CODES.contains(code)) {
            String suggestion = code.toLowerCase();
            String hint = VALID_COUNTRY_CODES.contains(suggestion)
                    ? " Did you mean '" + suggestion + "'?" : "";
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Invalid country code '" + code +
                    "' for 'defaultcountry'. Codes must be lowercase (e.g. 'in', 'us')." + hint, DiagnosticsCodeRegistry.FIELD_VALUE_INVALID.code()));
        }
    }

    private static void validateCountryCodes(String value, String attrName,
                                              int startLine, int startIndex, int endIndex,
                                              List<Diagnostic> diagnostics) {
        for (String code : parseCountryCodes(value)) {
            if (!VALID_COUNTRY_CODES.contains(code)) {
                String suggestion = code.toLowerCase();
                String hint = VALID_COUNTRY_CODES.contains(suggestion)
                        ? " Did you mean '" + suggestion + "'?" : "";
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Invalid country code '" + code +
                        "' in '" + attrName + "'. Codes must be lowercase (e.g. 'in', 'us')." + hint, DiagnosticsCodeRegistry.FIELD_VALUE_INVALID.code()));
            }
        }
    }

    private static List<String> parseCountryCodes(String raw) {
        String stripped = stripQuotes(raw).replaceAll("[{}\"']", "");
        List<String> result = new ArrayList<>();
        for (String part : stripped.split(",")) {
            String code = part.trim();
            if (!code.isEmpty()) {
                result.add(code);
            }
        }
        return result;
    }

    private static void validateWidth(String value, int startLine, int startIndex, int endIndex,
                                       List<Diagnostic> diagnostics) {
        if (value.matches("\\d+(px)?")) {
            return;
        }
        String sized = stripQuotes(value).toLowerCase();
        if (!sized.matches("\\d+(px)?")
                && !sized.equals("large") && !sized.equals("medium") && !sized.equals("small")) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'width' expects an integer, px value (e.g. 100px), or one of: large, medium, small", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_OPTION_INVALID.code()));
        }
    }

    private static void validatePixelOrIntegerAttr(String value, String attrName,
                                                    int startLine, int startIndex, int endIndex,
                                                    List<Diagnostic> diagnostics) {
        if (!value.matches("\\d+(px)?")) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "'" + attrName + "' expects an integer or px value (e.g. 100 or 100px)", DiagnosticsCodeRegistry.FIELD_ATTRIBUTE_NOT_INTEGER.code()));
        }
    }

    private static boolean isQuotedString(String value) {
        return value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2;
    }

    private static String buildAttributeKey(List<IdentifierContext> identifiers) {
        StringBuilder key = new StringBuilder();
        for (IdentifierContext keyCtx : identifiers) {
            key.append(keyCtx.getText().toLowerCase());
        }
        return key.toString();
    }

    private static int getAttributeKeyEndIndex(List<IdentifierContext> identifiers) {
        IdentifierContext last = identifiers.get(identifiers.size() - 1);
        return last.getStop().getCharPositionInLine() + last.getText().length();
    }

    private static String stripQuotes(String value) {
        if (value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private static boolean formExistsInSymbolTable(FileContentsTracker fileContentsTracker,
                                                    String appName, String formName,
                                                    URI documentURI) {
        var symbolTable = fileContentsTracker.getSymbolTable();
        if (symbolTable == null || !symbolTable.isLoaded()) {
            return false;
        }
        if (appName != null) {

            var appTable = symbolTable.getApp(appName);
            return appTable != null && appTable.getForm(formName) != null;
        }

        var appTable = symbolTable.getAppForDocument(documentURI);
        if (appTable != null && appTable.getForm(formName) != null) {
            return true;
        }

        return symbolTable.resolveForm(null, formName) != null;
    }

    private static Diagnostic createDiagnostic(int startLine, int startIndex, int endIndex,
                                                String message, String code) {
        Diagnostic diagnostic = new Diagnostic(
                new Range(new Position(startLine, startIndex), new Position(startLine, endIndex)),
                message);
        diagnostic.setSeverity(DiagnosticSeverity.Error);
        diagnostic.setCode(code);
        return diagnostic;
    }

    public static boolean isCurrencyFieldType(String fieldType) {
        return fieldType != null && CURRENCY_SCRIPT_TYPES.contains(fieldType.toLowerCase());
    }

}
