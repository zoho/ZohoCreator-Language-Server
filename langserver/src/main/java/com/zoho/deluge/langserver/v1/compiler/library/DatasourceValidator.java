package com.zoho.deluge.langserver.v1.compiler.library;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.DatasourceSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DatasourceContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DatasourceDefContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DatasourceFieldContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;

public final class DatasourceValidator {

    private static final int MAX_LINK_NAME = 200;
    private static final int MAX_DISPLAY_NAME = 200;
    private static final int MAX_SOURCE_FIELD_NAME = 255;

    private static final Set<String> DATASOURCE_PROPERTIES = Set.of(
            "displayname", "module", "connection", "systemconnection");

    private static final Set<String> FIELD_PROPERTIES = Set.of(
            "displayname", "systemfield", "primary", "reportonly", "searchoperators",
            "displayformat", "values", "sourcefieldname");

    private static final Set<String> FIELD_TYPES = Set.of(
            "text", "textarea", "number", "decimal", "checkbox", "datetime", "picklist", "richtext",
            "date", "list", "email", "percentage", "time", "url", "externalselectfield");

    private static final Set<String> VALUES_TYPES = Set.of("picklist", "list");

    private static final Set<String> SEARCH_OPERATORS = Set.of("equals", "startsWith", "like", "in");

    private static final Set<String> SYSTEM_SERVICES = Set.of(
            "zohocrm", "zohorecruit", "zohobooks", "zohoconnect", "zohodocs", "zohosubscriptions",
            "zohochat", "sdpod", "zohoinvoice", "zohoprojects", "zohocreator", "zohoinventory",
            "zohosign", "zohosheet", "zlabs", "zohoml", "zohopeople", "zohocalendar", "zohosupport",
            "zohogadgets", "zohomdm", "report_live", "zohoreports", "zohocloud", "zohoplatformgadgets",
            "zohocheckout", "zohopayments", "zohoflow", "zeptomail", "platformai", "zia", "openai1",
            "google1", "deepseek", "siliconflow", "anthropic1", "zoho_campus", "zoho_campus_internal",
            "platformai_op", "openai_op", "google_op", "anthropic_op", "zoho_bookings",
            "zoho_phonebridge", "mutual_tls", "custom_smtp", "gmail_smtp", "outlook_smtp",
            "exchange_smtp", "zohomail360", "qntrl_bridge", "zoho_appstudio", "ssh", "zoho_apptics",
            "email_channel", "zoho_creator_metrics", "zoho_search", "zoho_qengine", "zoho_creator_cloud");

    private static final Map<String, String> SYSTEM_SERVICES_WITHOUT_DATASOURCE = Map.of(
            "zohocreator", "Zoho Creator",
            "zohosupport", "ZohoSupport");

    private static final Map<String, String> CONNECTORS_WITHOUT_DATASOURCE = Map.of(
            "zoho_oauth", "Zoho OAuth");

    private static final Pattern QUOTED = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");

    private DatasourceValidator() {
    }

    public static DatasourceSymbol validate(DatasourceDefContext ds, AppSymbolTable appTable, URI documentURI,
                                            List<Diagnostic> diagnostics) {
        if (ds == null || ds.componentName() == null) {
            return null;
        }
        String name = stripQuotes(ds.componentName().getText());
        Token nameTok = ds.componentName().getStart();
        int nameLen = ds.componentName().getText().length();
        DatasourceSymbol symbol = new DatasourceSymbol(documentURI, name);

        if (appTable != null && documentURI != null) {
            appTable.recordReference(SymbolReferenceIndex.Kind.DATASOURCE, documentURI, name);
            if (appTable.isDatasourceDeclaredElsewhere(name, documentURI)) {
                diagnostics.add(diagnostic(nameTok, nameLen,
                        "Same link name found for datasource '" + name + "'.",
                        DiagnosticsCodeRegistry.DATASOURCE_DUPLICATE.code()));
            }
        }
        if (name.length() > MAX_LINK_NAME) {
            diagnostics.add(diagnostic(nameTok, nameLen,
                    "Datasource link name cannot exceed " + MAX_LINK_NAME + " characters.",
                    DiagnosticsCodeRegistry.DATASOURCE_LINK_NAME_TOO_LONG.code()));
        }

        String connection = null;
        String systemConnection = null;
        boolean connectionSeen = false;
        boolean moduleSeen = false;
        for (DatasourceContext group : ds.datasource()) {
            for (AttributeRuleContext attr : group.attributeRule()) {
                String key = key(attr.identifier());
                Token keyTok = attr.getStart();
                String raw = attr.labCon != null ? attr.labCon.getText().trim() : "";
                if (!DATASOURCE_PROPERTIES.contains(key)) {
                    diagnostics.add(diagnostic(keyTok, keyTok.getText().length(),
                            "Invalid property found for '" + key.toUpperCase() + "' field.",
                            DiagnosticsCodeRegistry.DATASOURCE_PROPERTY_INVALID.code()));
                    continue;
                }
                switch (key) {
                    case "displayname":
                        if (raw.length() > MAX_DISPLAY_NAME) {
                            diagnostics.add(diagnostic(keyTok, keyTok.getText().length(),
                                    "Datasource display name cannot exceed " + MAX_DISPLAY_NAME
                                            + " characters (the quotes count).",
                                    DiagnosticsCodeRegistry.DATASOURCE_DISPLAY_NAME_TOO_LONG.code()));
                        }
                        break;
                    case "module":
                        moduleSeen = moduleSeen || !raw.isEmpty();
                        break;
                    case "connection":
                    case "systemconnection":
                        if (connectionSeen) {
                            diagnostics.add(diagnostic(keyTok, keyTok.getText().length(),
                                    "More than one connection property found for datasource '" + name + "'.",
                                    DiagnosticsCodeRegistry.DATASOURCE_MORE_THAN_ONE_CONNECTION.code()));
                        }
                        connectionSeen = true;
                        if ("connection".equals(key)) {
                            connection = connection != null ? connection : raw;
                        } else if (SYSTEM_SERVICES.contains(raw)) {
                            systemConnection = systemConnection != null ? systemConnection : raw;
                        }
                        break;
                    default:
                        break;
                }
            }
        }

        if (connection == null && systemConnection == null) {
            diagnostics.add(diagnostic(nameTok, nameLen,
                    "Connection property not found for datasource '" + name + "'."
                            + (connectionSeen ? " The system connection must be a Creator system service such as zohocrm." : ""),
                    DiagnosticsCodeRegistry.DATASOURCE_CONNECTION_MISSING.code()));
        } else if (systemConnection != null && connection == null) {
            String service = SYSTEM_SERVICES_WITHOUT_DATASOURCE.get(systemConnection);
            if (service != null) {
                diagnostics.add(diagnostic(nameTok, nameLen,
                        "This connection '" + systemConnection + "' of service '" + service
                                + "' does not support datasource.",
                        DiagnosticsCodeRegistry.DATASOURCE_CONNECTION_UNSUPPORTED.code()));
            }
        } else if (connection != null && appTable != null) {
            String conn = stripQuotes(connection);
            appTable.recordReference(SymbolReferenceIndex.Kind.CONNECTION, documentURI, conn);
            if (!appTable.hasConnection(conn)) {
                diagnostics.add(diagnostic(nameTok, nameLen,
                        "Connection '" + conn + "' used by datasource '" + name
                                + "' is not defined in this application.",
                        DiagnosticsCodeRegistry.DATASOURCE_CONNECTION_NOT_DEFINED.code()));
            } else {
                String connector = appTable.getConnectionConnector(conn);
                String service = connector != null ? CONNECTORS_WITHOUT_DATASOURCE.get(connector) : null;
                if (service != null) {
                    diagnostics.add(diagnostic(nameTok, nameLen,
                            "This connection '" + conn + "' of service '" + service
                                    + "' does not support datasource.",
                            DiagnosticsCodeRegistry.DATASOURCE_CONNECTION_UNSUPPORTED.code()));
                }
            }
        }
        if (!moduleSeen) {
            diagnostics.add(diagnostic(nameTok, nameLen,
                    "Module property not found for datasource '" + name + "'.",
                    DiagnosticsCodeRegistry.DATASOURCE_MODULE_MISSING.code()));
        }

        validateFields(ds, name, symbol, systemConnection != null && connection == null, diagnostics);

        if (appTable != null && documentURI != null) {
            appTable.setDatasourceForFile(documentURI, symbol);
        }
        return symbol;
    }

    private static void validateFields(DatasourceDefContext ds, String dsName, DatasourceSymbol symbol,
                                       boolean primaryRequired, List<Diagnostic> diagnostics) {
        Set<String> linkNames = new HashSet<>();
        Set<String> sourceNames = new HashSet<>();
        boolean primarySeen = false;
        for (DatasourceContext group : ds.datasource()) {
            for (DatasourceFieldContext field : group.datasourceField()) {
                if (field.componentName() == null) {
                    continue;
                }
                String fname = stripQuotes(field.componentName().getText());
                Token nameTok = field.componentName().getStart();
                int nameLen = field.componentName().getText().length();
                String type = field.fieldTypeDef() != null && field.fieldTypeDef().t != null
                        ? field.fieldTypeDef().t.getText().trim().toLowerCase() : null;
                boolean typeValid = type != null && FIELD_TYPES.contains(type);
                if (type != null && !type.isEmpty() && !typeValid) {
                    diagnostics.add(diagnostic(field.fieldTypeDef().t.getStart(), field.fieldTypeDef().t.getText().length(),
                            "Invalid field type value '" + type + "' found. A datasource field type is one of "
                                    + String.join(", ", new java.util.TreeSet<>(FIELD_TYPES)),
                            DiagnosticsCodeRegistry.DATASOURCE_FIELD_TYPE_INVALID.code()));
                }
                if (fname.length() > MAX_LINK_NAME) {
                    diagnostics.add(diagnostic(nameTok, nameLen,
                            "Datasource field link name cannot exceed " + MAX_LINK_NAME + " characters.",
                            DiagnosticsCodeRegistry.DATASOURCE_FIELD_LINK_NAME_TOO_LONG.code()));
                }

                boolean primary = false;
                boolean reportOnly = false;
                String source = null;
                boolean valuesSeen = false;
                for (AttributeRuleContext attr : field.attributeRule()) {
                    String key = key(attr.identifier());
                    Token keyTok = attr.getStart();
                    String raw = attr.labCon != null ? attr.labCon.getText().trim() : "";
                    if (!FIELD_PROPERTIES.contains(key)
                            || ("values".equals(key) && typeValid && !VALUES_TYPES.contains(type))) {
                        diagnostics.add(diagnostic(keyTok, keyTok.getText().length(),
                                "Invalid property found for '" + key.toUpperCase() + "' field."
                                        + ("values".equals(key) ? " Values are supported on picklist and list fields only." : ""),
                                DiagnosticsCodeRegistry.DATASOURCE_FIELD_PROPERTY_INVALID.code()));
                        continue;
                    }
                    if (!typeValid) {
                        continue;
                    }
                    switch (key) {
                        case "displayname":
                            if (raw.length() > MAX_DISPLAY_NAME) {
                                diagnostics.add(diagnostic(keyTok, keyTok.getText().length(),
                                        "Datasource field display name cannot exceed " + MAX_DISPLAY_NAME
                                                + " characters (the quotes count).",
                                        DiagnosticsCodeRegistry.DATASOURCE_FIELD_DISPLAY_NAME_TOO_LONG.code()));
                            }
                            break;
                        case "sourcefieldname":
                            if (raw.length() > MAX_SOURCE_FIELD_NAME) {
                                diagnostics.add(diagnostic(keyTok, keyTok.getText().length(),
                                        "Datasource API field link name can't exceed " + MAX_SOURCE_FIELD_NAME
                                                + " characters (the quotes count).",
                                        DiagnosticsCodeRegistry.DATASOURCE_FIELD_SOURCE_NAME_TOO_LONG.code()));
                            }
                            source = source != null ? source : raw;
                            break;
                        case "primary":
                            primary = primary || Boolean.parseBoolean(raw);
                            break;
                        case "reportonly":
                            reportOnly = reportOnly || Boolean.parseBoolean(raw);
                            break;
                        case "searchoperators":
                            validateSearchOperators(attr, raw, fname, diagnostics);
                            break;
                        case "displayformat":
                            if (!isValidDateTimeFormat(stripQuotes(raw))) {
                                diagnostics.add(diagnostic(keyTok, keyTok.getText().length(),
                                        "Invalid value found for the display format property of the field '" + fname + "'.",
                                        DiagnosticsCodeRegistry.DATASOURCE_FIELD_DISPLAY_FORMAT_INVALID.code()));
                            }
                            break;
                        case "values":
                            valuesSeen = true;
                            validateValues(attr, raw, diagnostics);
                            break;
                        default:
                            break;
                    }
                }
                if (!typeValid) {
                    continue;
                }
                if ("list".equals(type) && !valuesSeen) {
                    diagnostics.add(diagnostic(nameTok, nameLen,
                            "Datasource field '" + fname + "' of type list must have values",
                            DiagnosticsCodeRegistry.DATASOURCE_FIELD_VALUES_REQUIRED.code()));
                }
                if (primary) {
                    if (primarySeen) {
                        diagnostics.add(diagnostic(nameTok, nameLen,
                                "The datasource can contain only one primary field.",
                                DiagnosticsCodeRegistry.DATASOURCE_ONLY_ONE_PRIMARY.code()));
                    }
                    primarySeen = true;
                }
                if (!linkNames.add(fname)) {
                    diagnostics.add(diagnostic(nameTok, nameLen,
                            "Duplicate field link name '" + fname + "' found in datasource '" + dsName + "'.",
                            DiagnosticsCodeRegistry.DATASOURCE_FIELD_DUPLICATE.code()));
                }
                if (source == null) {
                    diagnostics.add(diagnostic(nameTok, nameLen,
                            "Source link name property not found for datasource field '" + fname + "'.",
                            DiagnosticsCodeRegistry.DATASOURCE_FIELD_SOURCE_NAME_MISSING.code()));
                } else if (!sourceNames.add(stripQuotes(source))) {
                    diagnostics.add(diagnostic(nameTok, nameLen,
                            "Duplicate source link name '" + stripQuotes(source) + "' found for datasource field '"
                                    + fname + "'.",
                            DiagnosticsCodeRegistry.DATASOURCE_FIELD_SOURCE_DUPLICATE.code()));
                }
                symbol.addField(new DatasourceSymbol.Field(fname, type, field.MUST() != null, primary, reportOnly));
            }
        }
        if (primaryRequired && !primarySeen) {
            Token nameTok = ds.componentName().getStart();
            diagnostics.add(diagnostic(nameTok, ds.componentName().getText().length(),
                    "The datasource needs to contain at least one primary field.",
                    DiagnosticsCodeRegistry.DATASOURCE_PRIMARY_FIELD_MISSING.code()));
        }
    }

    private static void validateSearchOperators(AttributeRuleContext attr, String raw, String fname,
                                                List<Diagnostic> diagnostics) {
        Token tok = attr.getStart();
        if (!raw.startsWith("{") || !raw.endsWith("}")) {
            diagnostics.add(diagnostic(tok, tok.getText().length(),
                    "The search operators of field '" + fname + "' must be a list.",
                    DiagnosticsCodeRegistry.DATASOURCE_FIELD_SEARCH_OPERATORS_NOT_LIST.code()));
            return;
        }
        List<String> items = listItems(raw.substring(1, raw.length() - 1));
        if (items.isEmpty()) {
            diagnostics.add(diagnostic(tok, tok.getText().length(),
                    "The search operators of field '" + fname + "' must list one operator (equals, startsWith, like or in).",
                    DiagnosticsCodeRegistry.DATASOURCE_FIELD_SEARCH_OPERATORS_NOT_LIST.code()));
            return;
        }
        if (items.size() > 1) {
            diagnostics.add(diagnostic(tok, tok.getText().length(),
                    "Datasource field '" + fname + "' can contain only one search operator.",
                    DiagnosticsCodeRegistry.DATASOURCE_FIELD_SEARCH_OPERATOR_LIMIT.code()));
            return;
        }
        String op = items.get(0);
        if (!SEARCH_OPERATORS.contains(stripQuotes(op))) {
            diagnostics.add(diagnostic(tok, tok.getText().length(),
                    "Invalid search operator '" + op + "' found. Supported: equals, startsWith, like, in",
                    DiagnosticsCodeRegistry.DATASOURCE_FIELD_SEARCH_OPERATOR_INVALID.code()));
        }
    }

    private static void validateValues(AttributeRuleContext attr, String raw, List<Diagnostic> diagnostics) {
        if (!raw.startsWith("{") || !raw.endsWith("}") || raw.contains("\":")) {
            return;
        }
        Set<String> seen = new HashSet<>();
        for (String item : listItems(raw.substring(1, raw.length() - 1))) {
            String choice = stripQuotes(item);
            if (!seen.add(choice)) {
                Token tok = attr.getStart();
                diagnostics.add(diagnostic(tok, tok.getText().length(),
                        "Duplicate choice found for datasource field '" + choice + "'.",
                        DiagnosticsCodeRegistry.DATASOURCE_FIELD_DUPLICATE_CHOICE.code()));
                return;
            }
        }
    }

    private static List<String> listItems(String body) {
        List<String> items = new ArrayList<>();
        int i = 0;
        while (i < body.length()) {
            char c = body.charAt(i);
            if (c == ',' || Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (c == '"') {
                Matcher m = QUOTED.matcher(body);
                if (m.find(i) && m.start() == i) {
                    items.add(m.group());
                    i = m.end();
                    continue;
                }
            }
            int end = body.indexOf(',', i);
            end = end < 0 ? body.length() : end;
            items.add(body.substring(i, end).trim());
            i = end;
        }
        return items;
    }

    private static boolean isValidDateTimeFormat(String format) {
        try {
            new java.text.SimpleDateFormat(format);
            return true;
        } catch (IllegalArgumentException e) {
            return "milliseconds".equals(format);
        }
    }

    private static String key(List<IdentifierContext> identifiers) {
        StringBuilder sb = new StringBuilder();
        for (IdentifierContext id : identifiers) {
            sb.append(id.getText());
        }
        return sb.toString().toLowerCase();
    }

    private static String stripQuotes(String s) {
        return s != null && s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"") ? s.substring(1, s.length() - 1) : s;
    }

    private static Diagnostic diagnostic(Token tok, int length, String message, String code) {
        int line = tok.getLine() - 1;
        int start = tok.getCharPositionInLine();
        Diagnostic d = new Diagnostic(new Range(new Position(line, start), new Position(line, start + length)), message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(code);
        return d;
    }
}
