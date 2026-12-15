package com.zoho.deluge.langserver.v1.compiler.library;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.CustomConnectorSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex;

public final class ConnectorValidator {

    private static final Pattern DISPLAY_NAME_REGEX = Pattern.compile(
            "^[\\p{L}\\p{M}\\p{N}\\_][\\p{L}\\p{M}\\p{N}\\-\\_\\r\\t\\f\\ \\*\\@\\/\\\\!\\:\\|\\~|&amp;\\.\\+]+$");
    private static final Pattern DESCRIPTION_REGEX = Pattern.compile(
            "^[\\p{L}\\p{M}\\p{N}\\s\\,\\.\\(\\)\\-\\_\\ \\*\\@\\/\\\\\\!\\:\\|\\~|&amp;]*$");
    private static final Pattern DISPLAY_NAME_NO_INITIAL_UNDERSCORE_REGEX = Pattern.compile(
            "^[\\p{L}\\p{M}\\p{N}][\\p{L}\\p{M}\\p{N}\\-\\_\\r\\t\\f\\ \\*\\@\\/\\\\!\\:\\|\\~|&amp;\\.\\+]+$");
    private static final Pattern LINK_NAME_REGEX = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{0,49}$");
    private static final Pattern SCOPE_DELIMITER_REGEX = Pattern.compile("^[ ,+]$");
    private static final Pattern BEARER_NAME_REGEX = Pattern.compile("^[A-Za-z0-9]+$");
    private static final Pattern OAUTH_URL_REGEX = Pattern.compile(
            "^http(s?):\\/\\/[a-zA-Z0-9]+([a-zA-Z0-9\\-\\.\\?\\&\\,\\:\\/\\\\\\+=\\$_@~#\\[\\]\\(\\)\\*;!]*)?$");
    private static final Pattern CLIENT_INPUT_FIELDS_REGEX = Pattern.compile("^[\\x20-\\x7E]+$");
    private static final int MIN_EXPIRY_TIME_SECONDS = 900;
    private static final int MAX_EXPIRY_TIME_SECONDS = 86400;
    private static final int MAX_ALLOWED_SCOPES_PER_CONNECTOR = 50;

    private static final Set<String> CONNECTOR_PROPERTIES = Set.of("displayname", "description", "authtype");

    private static final Set<String> CONFIGURATIONS = Set.of(
            "permissions", "parameters", "clientid", "clientsecret", "consumerkey", "consumersecret",
            "authorizeurl", "tokenurl", "refreshtokenurl", "requesttokenurl", "revoketokenurl",
            "permissiondelimiter", "expirytime", "bearername", "granttype", "clientauthentication",
            "awsregion", "awsservicename");

    private static final Set<String> STATIC_OAUTH_CONFIGURATIONS = Set.of(
            "clientid", "clientsecret", "consumerkey", "consumersecret", "authorizeurl", "tokenurl",
            "refreshtokenurl", "requesttokenurl", "revoketokenurl");

    private static final Set<String> DYNAMIC_OAUTH_CONFIGURATIONS = Set.of(
            "permissiondelimiter", "expirytime", "bearername", "granttype", "clientauthentication");

    private static final Set<String> AUTH_TYPES = Set.of(
            "oauth_1", "oauth_2", "basic_auth", "api_key", "bearer_token", "aws_signature");

    private static final Set<String> GRANT_TYPES = Set.of("auth_code", "client_credentials", "auth_code_with_pkce");

    private static final Set<String> CLIENT_AUTHENTICATIONS = Set.of(
            "client_secret_basic", "client_secret_post", "client_secret_jwt", "mutual_tls");

    private static final Set<String> LOCATIONS = Set.of("header", "formdata", "querystring");

    private ConnectorValidator() {
    }

    public static void register(URI uri, String content, AppSymbolTable appTable) {
        if (appTable == null || uri == null) {
            return;
        }
        List<Connector> connectors = new Parser(content).parseFile();
        List<CustomConnectorSymbol> symbols = new ArrayList<>();
        for (Connector c : connectors) {
            symbols.add(c.toSymbol(uri));
        }
        appTable.setCustomConnectorsForFile(uri, symbols);
    }

    public static void validate(URI uri, String content, AppSymbolTable appTable, List<Diagnostic> diagnostics) {
        Parser parser = new Parser(content);
        List<Connector> connectors = parser.parseFile();
        for (Tok t : parser.failures) {
            Diagnostic d = new Diagnostic(new Range(new Position(t.line(), t.col()), new Position(t.line(), t.endCol())),
                    "Syntax error in the custom connector: expected <link name> ( <property> = <value> ... configurations ( ... ) )");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_SYNTAX_INVALID.code());
            diagnostics.add(d);
        }
        List<CustomConnectorSymbol> symbols = new ArrayList<>();
        for (Connector c : connectors) {
            c.buildModel();
            symbols.add(c.toSymbol(uri));
        }
        if (appTable != null && uri != null) {
            appTable.setCustomConnectorsForFile(uri, symbols);
        }
        List<CustomConnectorSymbol> others = appTable != null && uri != null
                ? appTable.getCustomConnectorsOutside(uri) : List.of();
        Set<String> seenLinks = new HashSet<>();
        Set<String> seenDisplays = new HashSet<>();
        for (Connector c : connectors) {
            if (appTable != null && uri != null) {

                appTable.recordReference(SymbolReferenceIndex.Kind.CUSTOM_CONNECTOR, uri, c.linkName);
                if (c.displayName != null) {
                    appTable.recordReference(SymbolReferenceIndex.Kind.CUSTOM_CONNECTOR, uri,
                            AppSymbolTable.CUSTOM_CONNECTOR_DISPLAY_KEY + c.displayName);
                }
            }
            boolean dupLink = !seenLinks.add(c.linkName)
                    || others.stream().anyMatch(o -> c.linkName.equals(o.getLinkName()));
            boolean dupDisplay = c.displayName != null && (!seenDisplays.add(c.displayName)
                    || others.stream().anyMatch(o -> c.displayName.equals(o.getDisplayName())));
            new Checker(c, diagnostics).check(dupLink, dupDisplay);
        }
    }

    private enum TokType { WORD, STRING, PUNCT }

    private record Tok(TokType type, String text, int line, int col) {
        int endCol() {
            return col + text.length();
        }
    }

    private static final class Val {
        Tok tok;
        Tok end;
        boolean object;
        boolean list;
        final List<Val[]> pairs = new ArrayList<>();
        final List<Val> items = new ArrayList<>();

        boolean atom() {
            return !object && !list;
        }

        String text() {
            if (!atom()) {
                return tok.text();
            }
            String s = tok.text();
            if (tok.type() == TokType.STRING && s.length() >= 2) {
                s = s.substring(1, s.length() - 1);
            }
            return s.replace("\\\"", "\"");
        }
    }

    private record Attr(String label, Tok labelTok, Val value) {}

    private static final class Param {
        String key;
        String displayName;
        String location;
        boolean fromAws;
    }

    private static final class Connector {
        Tok nameTok;
        String linkName;
        final List<Attr> attrs = new ArrayList<>();
        Tok configTok;
        List<Attr> config;

        Tok syntaxTok;
        String syntaxError;
        boolean paramsMalformed;

        String displayName;
        String description;
        String authType;
        Attr authAttr;
        boolean oauthConfig;
        String clientId;
        String authorizeUrl;
        String tokenUrl;
        String refreshUrl;
        String revokeUrl;
        String grantType;
        List<Param> params;
        List<String[]> scopes;

        void syntax(Tok at, String message) {
            if (syntaxError == null) {
                syntaxTok = at;
                syntaxError = message;
            }
        }

        void buildModel() {
            for (Attr a : attrs) {
                String v = a.value().text();
                switch (a.label()) {
                    case "displayname" -> displayName = v;
                    case "description" -> description = v;
                    case "authtype" -> {
                        authType = v;
                        authAttr = a;
                    }
                    default -> { }
                }
            }
            for (Attr a : config != null ? config : List.<Attr>of()) {
                String label = a.label();
                if (!CONFIGURATIONS.contains(label)) {
                    continue;
                }
                Val val = a.value();
                String v = val.text();
                switch (label) {
                    case "parameters" -> {
                        paramsMalformed = !val.list || val.items.isEmpty() || val.items.stream().anyMatch(it -> !it.object);
                        if (val.list) {
                            params = new ArrayList<>();
                            for (Val item : val.items) {
                                Param p = new Param();
                                for (Val[] kv : item.pairs) {
                                    String k = kv[0].text().toLowerCase(Locale.ROOT);
                                    String pv = kv[1].text();
                                    switch (k) {
                                        case "key" -> { if (p.key == null) { p.key = pv; } }
                                        case "displayname" -> { if (p.displayName == null) { p.displayName = pv; } }
                                        case "location" -> { if (p.location == null) { p.location = pv; } }
                                        default -> { }
                                    }
                                }
                                params.add(p);
                            }
                        }
                    }
                    case "permissions" -> {
                        if (val.object) {
                            scopes = new ArrayList<>();
                            for (Val[] kv : val.pairs) {
                                scopes.add(new String[]{kv[0].text(), kv[1] != null ? kv[1].text() : ""});
                            }
                        }
                    }
                    case "awsregion", "awsservicename" -> {
                        if (params == null) {
                            params = new ArrayList<>();
                        }
                        Param p = new Param();
                        p.key = "awsregion".equals(label) ? "aws_region" : "aws_service_name";
                        p.displayName = "awsregion".equals(label) ? "AWS Region" : "AWS Service Name";
                        p.fromAws = true;
                        params.add(p);
                    }
                    default -> {
                        if (DYNAMIC_OAUTH_CONFIGURATIONS.contains(label)) {

                            if (oauthConfig && "granttype".equals(label)) {
                                grantType = v;
                            }
                        } else if (STATIC_OAUTH_CONFIGURATIONS.contains(label)) {
                            oauthConfig = true;
                            switch (label) {
                                case "clientid", "consumerkey" -> clientId = v;
                                case "authorizeurl" -> authorizeUrl = v;
                                case "tokenurl" -> tokenUrl = v;
                                case "refreshtokenurl", "requesttokenurl" -> refreshUrl = v;
                                case "revoketokenurl" -> revokeUrl = v;
                                default -> { }
                            }
                        }
                    }
                }
            }
        }

        CustomConnectorSymbol toSymbol(URI uri) {
            List<String> scopeValues = null;
            Attr perms = null;
            for (Attr a : config != null ? config : List.<Attr>of()) {
                if ("permissions".equals(a.label())) {
                    perms = a;
                }
            }
            if (perms != null && perms.value().object) {
                scopeValues = new ArrayList<>();
                for (Val[] kv : perms.value().pairs) {
                    scopeValues.add(kv[0].text());
                }
            }
            String disp = null;
            for (Attr a : attrs) {
                if ("displayname".equals(a.label())) {
                    disp = a.value().text();
                }
            }
            return new CustomConnectorSymbol(linkName, disp, scopeValues, uri);
        }
    }

    private static final class Parser {
        private final List<Tok> toks;
        private int i;

        final List<Tok> failures = new ArrayList<>();

        Parser(String content) {
            this.toks = tokenize(content != null ? content : "");
        }

        List<Connector> parseFile() {
            List<Connector> out = new ArrayList<>();
            if (i + 1 < toks.size() && "connectors".equalsIgnoreCase(toks.get(i).text()) && is(i + 1, "{")) {
                i += 2;
            }
            while (i < toks.size()) {
                if (is(i, "}")) {
                    i++;
                    continue;
                }
                int start = i;
                Connector c = parseConnector();
                if (c == null) {

                    int failedAt = Math.min(Math.max(i, start), toks.size() - 1);
                    failures.add(toks.get(failedAt));
                    i = Math.max(start + 1, skipBlock(start));
                    continue;
                }
                out.add(c);
            }
            return out;
        }

        private int skipBlock(int from) {
            int j = from;
            while (j < toks.size() && !is(j, "(")) {
                j++;
            }
            int depth = 0;
            for (; j < toks.size(); j++) {
                if (is(j, "(") || is(j, "{") || is(j, "[")) {
                    depth++;
                } else if (is(j, ")") || is(j, "}") || is(j, "]")) {
                    depth--;
                    if (depth <= 0) {
                        return j + 1;
                    }
                }
            }
            return toks.size();
        }

        private Connector parseConnector() {
            if (i + 1 >= toks.size() || toks.get(i).type() == TokType.PUNCT || !is(i + 1, "(")) {
                return null;
            }
            Connector c = new Connector();
            c.nameTok = toks.get(i);
            c.linkName = c.nameTok.text();
            i += 2;
            int after = 0;
            while (i < toks.size() && !is(i, ")")) {
                if ("configurations".equalsIgnoreCase(toks.get(i).text()) && is(i + 1, "(")) {
                    if (c.config != null) {
                        c.syntax(toks.get(i), "A custom connector can have only one 'configurations' block.");
                    } else if (c.attrs.isEmpty()) {
                        c.syntax(toks.get(i), "The 'configurations' block must come after the connector attributes (displayname, description, auth type).");
                    }
                    Tok configTok = toks.get(i);
                    i += 2;
                    if (c.config == null) {
                        c.configTok = configTok;
                        c.config = new ArrayList<>();
                    }
                    if (is(i, ")")) {
                        c.syntax(configTok, "The 'configurations' block must declare at least one property.");
                    }
                    while (i < toks.size() && !is(i, ")")) {
                        Attr a = parseAttr();
                        if (a == null) {
                            return null;
                        }
                        c.config.add(a);
                    }
                    if (i >= toks.size()) {
                        return null;
                    }
                    i++;
                    continue;
                }
                Attr a = parseAttr();
                if (a == null) {
                    return null;
                }
                if (c.config != null && ++after == 2) {
                    c.syntax(a.labelTok(), "Only one attribute can follow the 'configurations' block; move the others above it.");
                }
                c.attrs.add(a);
            }
            if (i >= toks.size()) {
                return null;
            }
            i++;
            return c;
        }

        private Attr parseAttr() {
            StringBuilder label = new StringBuilder();
            Tok first = null;
            while (i < toks.size() && toks.get(i).type() == TokType.WORD) {
                if (first == null) {
                    first = toks.get(i);
                }
                label.append(toks.get(i).text());
                i++;
            }
            if (first == null || !is(i, "=")) {
                return null;
            }
            i++;
            Val v = parseValue();
            if (v == null) {
                return null;
            }
            return new Attr(label.toString().toLowerCase(Locale.ROOT), first, v);
        }

        private Val parseValue() {
            if (i >= toks.size()) {
                return null;
            }
            Tok t = toks.get(i);
            Val v = new Val();
            v.tok = t;
            if (t.type() != TokType.PUNCT) {
                i++;
                v.end = t;
                return v;
            }
            if ("{".equals(t.text())) {
                v.object = true;
                i++;
                while (i < toks.size() && !is(i, "}")) {
                    Val key = parseValue();
                    if (key == null) {
                        return null;
                    }
                    Val value = null;
                    if (is(i, ":")) {
                        i++;
                        value = parseValue();
                        if (value == null) {
                            return null;
                        }
                    }
                    v.pairs.add(new Val[]{key, value});
                    if (is(i, ",")) {
                        i++;
                    }
                }
            } else if ("[".equals(t.text())) {
                v.list = true;
                i++;
                while (i < toks.size() && !is(i, "]")) {
                    Val item = parseValue();
                    if (item == null) {
                        return null;
                    }
                    v.items.add(item);
                    if (is(i, ",")) {
                        i++;
                    }
                }
            } else {
                return null;
            }
            if (i >= toks.size()) {
                return null;
            }
            v.end = toks.get(i);
            i++;
            return v;
        }

        private boolean is(int k, String punct) {
            return k < toks.size() && toks.get(k).type() == TokType.PUNCT && toks.get(k).text().equals(punct);
        }

        private static List<Tok> tokenize(String s) {
            List<Tok> out = new ArrayList<>();
            int line = 0;
            int col = 0;
            int n = s.length();
            int k = 0;
            while (k < n) {
                char ch = s.charAt(k);
                if (ch == '\n') {
                    line++;
                    col = 0;
                    k++;
                } else if (Character.isWhitespace(ch)) {
                    col++;
                    k++;
                } else if (ch == '/' && k + 1 < n && s.charAt(k + 1) == '/') {
                    while (k < n && s.charAt(k) != '\n') {
                        k++;
                    }
                } else if (ch == '/' && k + 1 < n && s.charAt(k + 1) == '*') {
                    k += 2;
                    col += 2;
                    while (k < n && !(s.charAt(k) == '*' && k + 1 < n && s.charAt(k + 1) == '/')) {
                        if (s.charAt(k) == '\n') {
                            line++;
                            col = 0;
                        } else {
                            col++;
                        }
                        k++;
                    }
                    k += 2;
                    col += 2;
                } else if (ch == '"' || ch == '\'') {
                    int start = k;
                    int startCol = col;
                    k++;
                    while (k < n && s.charAt(k) != ch && s.charAt(k) != '\n') {
                        k += s.charAt(k) == '\\' && k + 1 < n ? 2 : 1;
                    }
                    k = Math.min(k + 1, n);
                    out.add(new Tok(TokType.STRING, s.substring(start, k), line, startCol));
                    col = startCol + (k - start);
                } else if ("(){}[]=:,".indexOf(ch) >= 0) {
                    out.add(new Tok(TokType.PUNCT, String.valueOf(ch), line, col));
                    col++;
                    k++;
                } else {
                    int start = k;
                    while (k < n && !Character.isWhitespace(s.charAt(k)) && "(){}[]=:,\"'".indexOf(s.charAt(k)) < 0
                            && !(s.charAt(k) == '/' && k + 1 < n && (s.charAt(k + 1) == '/' || s.charAt(k + 1) == '*'))) {
                        k++;
                    }
                    out.add(new Tok(TokType.WORD, s.substring(start, k), line, col));
                    col += k - start;
                }
            }
            return out;
        }
    }

    private static final class Checker {
        private final Connector c;
        private final List<Diagnostic> diagnostics;

        Checker(Connector c, List<Diagnostic> diagnostics) {
            this.c = c;
            this.diagnostics = diagnostics;
        }

        void check(boolean dupLink, boolean dupDisplay) {
            if (c.syntaxError != null) {
                add(c.syntaxTok, c.syntaxError, DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_SYNTAX_INVALID);
            }
            checkTree(dupLink);
            checkApplication(dupDisplay);
        }

        private void checkTree(boolean dupLink) {
            String link = c.linkName;
            if (link.length() > 50) {
                add(c.nameTok, "Link name of the connector can contain only upto 50 characters.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_LINK_NAME_TOO_LONG);
            } else if (!LINK_NAME_REGEX.matcher(link).matches()) {
                add(c.nameTok, "Link name of the connector cannot contain any special characters except _ (underscore).",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_LINK_NAME_INVALID);
            }
            if (dupLink) {
                add(c.nameTok, "Custom connector with the link name '" + link + "' already exists.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_DUPLICATE);
            }
            for (Attr a : c.attrs) {
                if (!CONNECTOR_PROPERTIES.contains(a.label())) {
                    add(a.labelTok(), "'" + a.label().toUpperCase(Locale.ROOT)
                                    + "' parameter is not defined in the connector configuration. Please remove the parameter or update the configuration.",
                            DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PROPERTY_INVALID);
                } else if ("authtype".equals(a.label()) && !AUTH_TYPES.contains(a.value().text())) {
                    add(a.value().tok, "'" + a.value().text() + "' is not one of the allowed auth types.",
                            DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_AUTH_TYPE_INVALID);
                }
            }
            for (Attr a : c.config != null ? c.config : List.<Attr>of()) {
                checkConfiguration(a);
            }
        }

        private void checkConfiguration(Attr a) {
            String label = a.label();
            Val v = a.value();
            if (!CONFIGURATIONS.contains(label)) {
                add(a.labelTok(), "'" + label.toUpperCase(Locale.ROOT)
                                + "' parameter is not defined in the OAuth configuration. Please remove the parameter or update the configuration.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_CONFIGURATION_INVALID);
                return;
            }
            String value = v.text();
            switch (label) {
                case "parameters" -> checkParameters(a);
                case "permissions" -> checkScopes(a);
                case "bearername" -> {
                    if (value.length() > 100) {
                        add(v.tok, "Bearer name of a custom connector can contain only upto 100 characters.",
                                DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_BEARER_NAME_INVALID);
                    } else if (!BEARER_NAME_REGEX.matcher(value).matches()) {
                        add(v.tok, "Bearer name of the connector can contain only alphanumeric characters.",
                                DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_BEARER_NAME_INVALID);
                    }
                }
                case "expirytime" -> {
                    try {
                        int expiry = Integer.parseInt(value);
                        if (expiry < MIN_EXPIRY_TIME_SECONDS) {
                            add(v.tok, "Expiry time cannot be lesser than 900 seconds.",
                                    DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_EXPIRY_TIME_INVALID);
                        } else if (expiry > MAX_EXPIRY_TIME_SECONDS) {
                            add(v.tok, "Expiry time cannot be more than 86400 seconds.",
                                    DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_EXPIRY_TIME_INVALID);
                        }
                    } catch (NumberFormatException e) {
                        add(v.tok, "Expiry time of OAuth2 connector can only be a number.",
                                DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_EXPIRY_TIME_INVALID);
                    }
                }
                case "permissiondelimiter" -> {
                    if (!SCOPE_DELIMITER_REGEX.matcher(value).matches()) {
                        add(v.tok, "Scope Delimiter can contain only the following special characters ,(comma), +(plus), and (space).",
                                DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_OAUTH_SETTING_INVALID);
                    }
                }
                case "granttype" -> {
                    if (!GRANT_TYPES.contains(value)) {
                        add(v.tok, "'" + value + "' is not one of the allowed grant types.",
                                DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_OAUTH_SETTING_INVALID);
                    }
                }
                case "clientauthentication" -> {
                    if (!CLIENT_AUTHENTICATIONS.contains(value)) {
                        add(v.tok, "'" + value + "' is not one of the allowed client authentication.",
                                DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_OAUTH_SETTING_INVALID);
                    }
                }
                default -> { }
            }
        }

        private void checkParameters(Attr a) {
            Val v = a.value();
            if (!v.list) {
                add(a.labelTok(), "The parameters of connector '" + c.linkName + "' must be a list.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETER_INVALID);
                return;
            }
            if (v.items.isEmpty()) {

                add(a.labelTok(), "The parameters of connector '" + c.linkName + "' must list at least one parameter.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETER_INVALID);
                return;
            }
            Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            Set<String> keys = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (Val item : v.items) {
                if (!item.object) {
                    add(item.tok, "The parameters of connector '" + c.linkName + "' must be a list of JSON objects.",
                            DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETER_INVALID);
                    continue;
                }
                Set<String> declared = new HashSet<>();
                for (Val[] kv : item.pairs) {
                    String jsonKey = kv[0].text();
                    String k = jsonKey.toLowerCase(Locale.ROOT);
                    String jsonValue = kv[1] != null ? kv[1].text() : "";
                    Tok at = kv[0].tok;
                    if (!Set.of("key", "displayname", "location", "token_prefix").contains(k)) {
                        add(at, "'" + jsonKey + "' is not one of the auth parameter.",
                                DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETER_INVALID);
                        continue;
                    }
                    if (!declared.add(k)) {
                        add(at, "'" + jsonKey + "' parameter already exists for the '" + c.linkName + "' connector.",
                                DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETER_INVALID);
                        continue;
                    }
                    Tok valTok = kv[1] != null ? kv[1].tok : at;
                    switch (k) {
                        case "key" -> {
                            if (!keys.add(jsonValue)) {
                                add(valTok, "Parameter key '" + jsonValue + "' already exists. Please remove or replace the key.",
                                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETER_DUPLICATE);
                            } else if (jsonValue.length() > 255) {
                                add(valTok, "Parameter key can contain only upto 255 characters.",
                                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETER_INVALID);
                            }
                        }
                        case "displayname" -> {
                            if (!names.add(jsonValue)) {
                                add(valTok, "Parameter with name '" + jsonValue + "' already exists. Please remove or replace the key.",
                                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETER_DUPLICATE);
                            } else if (jsonValue.length() > 50) {
                                add(valTok, "Parameter name can contain only upto 50 characters.",
                                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETER_INVALID);
                            } else if (!DISPLAY_NAME_NO_INITIAL_UNDERSCORE_REGEX.matcher(jsonValue).matches()) {
                                add(valTok, "Parameter name can contain only the following special characters * _ - @ / ! : | & ~ \\ + .",
                                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETER_INVALID);
                            }
                        }
                        case "location" -> {
                            if (!LOCATIONS.contains(jsonValue)) {
                                add(valTok, "'" + jsonValue + "' is not one of the allowed location: header, querystring, and formdata",
                                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETER_INVALID);
                            }
                        }
                        default -> { }
                    }
                }
            }
        }

        private void checkScopes(Attr a) {
            Val v = a.value();
            if (!v.object) {
                add(a.labelTok(), "The permissions of connector '" + c.linkName + "' must be a json list of scopes.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_SCOPE_INVALID);
                return;
            }
            if (v.pairs.isEmpty()) {

                add(a.labelTok(), "'" + c.linkName + "' is an OAuth2 type custom connector and hence at least one scope is required.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_SCOPE_INVALID);
                return;
            }
            for (Val[] kv : v.pairs) {
                if (kv[1] == null) {
                    add(kv[0].tok, "The permissions of connector '" + c.linkName
                                    + "' must be a json list of scopes, for example {\"scope\":\"Scope name\"}.",
                            DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_SCOPE_INVALID);
                    continue;
                }
                String scope = kv[0].text();
                String name = kv[1].text();
                if (!DISPLAY_NAME_NO_INITIAL_UNDERSCORE_REGEX.matcher(name).matches()) {
                    add(kv[1].tok, "Scope name can contain only the following special characters * _ - @ / ! : | & ~ \\ + .",
                            DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_SCOPE_INVALID);
                } else if (name.length() > 50) {
                    add(kv[1].tok, "Display name of OAuth2 scope can contain only upto 50 characters.",
                            DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_SCOPE_INVALID);
                } else if (scope.length() > 255) {
                    add(kv[0].tok, "Value of OAuth2 scope can contain only upto 255 characters.",
                            DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_SCOPE_INVALID);
                }
            }
        }

        private void checkApplication(boolean dupDisplay) {
            String link = c.linkName;
            Tok at = c.nameTok;
            String disp = c.displayName;
            if (disp == null) {
                add(at, "Custom connector must have a display name.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_DISPLAY_NAME_INVALID);
            } else if (dupDisplay) {
                add(at, "Custom connector with the display name '" + disp + "' already exists.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_DISPLAY_NAME_DUPLICATE);
            } else if (disp.length() > 50) {
                add(attrTok("displayname"), "Display name of the connector can contain only upto 50 characters.",
                        DiagnosticsCodeRegistry.CONNECTOR_ATTRIBUTE_TOO_LONG);
            } else if (!DISPLAY_NAME_REGEX.matcher(disp).matches()) {
                add(attrTok("displayname"),
                        "Display name of the connector can contain only the following special characters * _ - @ / ! : | & ~ \\ + .",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_DISPLAY_NAME_INVALID);
            }
            if (c.description != null) {
                if (c.description.length() > 255) {
                    add(attrTok("description"), "Description of the connector can contain only upto 255 characters",
                            DiagnosticsCodeRegistry.CONNECTOR_ATTRIBUTE_TOO_LONG);
                } else if (!DESCRIPTION_REGEX.matcher(c.description).matches()) {
                    add(attrTok("description"),
                            "Description of the connector can contain only the following special characters , ( ) - _ * @ / \\ ! : | ~ | & .",
                            DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_DESCRIPTION_INVALID);
                }
            }
            if (c.authType == null) {
                add(at, "Authentication type is required for '" + link + "' connector.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_AUTH_TYPE_MISSING);
                return;
            }
            if (c.paramsMalformed) {
                return;
            }
            switch (c.authType) {
                case "oauth_1" -> checkOAuth1();
                case "oauth_2" -> checkOAuth2();
                case "basic_auth" -> checkBasic();
                case "aws_signature" -> checkAws();
                case "bearer_token", "api_key" -> checkApiKey();
                default -> { }
            }
        }

        private void checkOAuth1() {
            String link = c.linkName;
            if (!c.oauthConfig) {
                add(c.nameTok, "OAuth configuration is required for '" + link + "' connector.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_OAUTH_CONFIG_MISSING);
                return;
            }
            if (c.clientId != null && !c.clientId.isBlank() && c.clientId.length() > 1000) {
                add(configTok("consumerkey", "clientid"), "Consumer key can contain only upto 1000 characters.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_CLIENT_ID_INVALID);
            }
            String type = "OAuth1";
            requiredUrl(c.authorizeUrl, "authorize url", type, "Authorize URL", "authorizeurl");
            requiredUrl(c.tokenUrl, "token url", type, "Token URL", "tokenurl");
            if (c.refreshUrl != null) {
                requiredUrl(c.refreshUrl, "request token url", type, "Request token URL", "requesttokenurl", "refreshtokenurl");
            }
            if (c.revokeUrl != null) {
                revokeUrl();
            }
            publicUrls();
            locationRequired();
        }

        private void checkOAuth2() {
            String link = c.linkName;
            if (!c.oauthConfig) {
                add(c.nameTok, "OAuth configuration is required for '" + link + "' connector.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_OAUTH_CONFIG_MISSING);
                return;
            }
            if (c.clientId != null && c.clientId.length() > 1000) {
                add(configTok("clientid", "consumerkey"), "Client ID can contain only upto 1000 characters.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_CLIENT_ID_INVALID);
            } else if (c.clientId != null && !CLIENT_INPUT_FIELDS_REGEX.matcher(c.clientId).matches()) {
                add(configTok("clientid", "consumerkey"), "Client ID contains unsupported characters.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_CLIENT_ID_INVALID);
            }
            String type = "OAuth2";
            if (!"client_credentials".equals(c.grantType)) {
                requiredUrl(c.authorizeUrl, "authorize url", type, "Authorize URL", "authorizeurl");
                if (c.refreshUrl != null) {
                    requiredUrl(c.refreshUrl, "refresh token url", type, "Refresh token URL", "refreshtokenurl", "requesttokenurl");
                }
                if (c.revokeUrl != null) {
                    revokeUrl();
                }
            } else {
                notForClientCredentials(c.authorizeUrl, "authorize url", "authorizeurl");
                notForClientCredentials(c.refreshUrl, "refresh token url", "refreshtokenurl", "requesttokenurl");
                notForClientCredentials(c.revokeUrl, "revoke token url", "revoketokenurl");
            }
            requiredUrl(c.tokenUrl, "token url", type, "Token URL", "tokenurl");
            publicUrls();
            if (c.scopes != null) {
                Tok perms = configTok("permissions");

                if (c.scopes.size() > MAX_ALLOWED_SCOPES_PER_CONNECTOR) {
                    add(perms, "Number of scopes cannot be more than 50.",
                            DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_SCOPE_INVALID);
                }
                Set<String> values = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                for (String[] s : c.scopes) {
                    String dup = !values.add(s[0]) ? s[0] : !names.add(s[1]) ? s[1] : null;
                    if (dup != null) {
                        add(perms, "'" + dup + "' scope already exists for the '" + link + "' connector.",
                                DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_SCOPE_DUPLICATE);
                    }
                }
            }
            locationRequired();
        }

        private void checkBasic() {
            String link = c.linkName;
            List<Param> params = c.params;
            if (params == null || params.isEmpty()) {
                add(c.nameTok, "'" + link + "' is a 'basic_auth' type custom connector and hence 'Parameter' is required.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETERS_INVALID);
                return;
            }
            String allowed = "'Username' and 'Password' are the only required parameters for Basic authentication type connectors.";
            if (params.size() != 2) {
                add(paramsTok(), allowed, DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETERS_INVALID);
                return;
            }
            boolean user = false;
            boolean password = false;
            for (Param p : params) {
                if (p.displayName == null) {
                    add(paramsTok(), "Parameter 'Display name' is required for Basic authentication type connectors.",
                            DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETERS_INVALID);
                    return;
                } else if (p.key == null) {
                    add(paramsTok(), "Parameter 'Key' is required for Basic authentication type connectors.",
                            DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETERS_INVALID);
                    return;
                }
                if ("username".equals(p.key) && !user) {
                    user = true;
                } else if ("password".equals(p.key) && !password) {
                    password = true;
                } else {
                    add(paramsTok(), "username".equals(p.key) ? "'Username' parameter already exists."
                                    : "password".equals(p.key) ? "'Password' parameter already exists." : allowed,
                            DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETERS_INVALID);
                    return;
                }
            }
        }

        private void checkAws() {
            String link = c.linkName;
            List<Param> params = c.params;
            if (params == null || params.isEmpty()) {
                add(c.nameTok, "'" + link + "' is a 'aws_signature' type custom connector and hence 'Configuration' is required.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETERS_INVALID);
                return;
            }
            String allowed = "'AWS Region' and 'AWS Service Name' are the only required parameters for AWS Signature authentication type connectors.";
            if (params.size() != 2) {
                add(paramsTok(), allowed, DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETERS_INVALID);
                return;
            }
            boolean region = false;
            boolean service = false;
            for (Param p : params) {
                if ("aws_region".equals(p.key) && !region) {
                    region = true;
                } else if ("aws_service_name".equals(p.key) && !service) {
                    service = true;
                } else {
                    add(paramsTok(), "aws_region".equals(p.key) ? "'AWS Region' parameter already exists."
                                    : "aws_service_name".equals(p.key) ? "'AWS Service Name' parameter already exists." : allowed,
                            DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETERS_INVALID);
                    return;
                }
            }
        }

        private void checkApiKey() {
            String link = c.linkName;
            List<Param> params = c.params;
            if (params == null || params.isEmpty()) {
                add(c.nameTok, "'" + link + "' is a '" + c.authType + "' type custom connector and hence 'Parameter' is required.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETERS_INVALID);
                return;
            }
            if (params.size() > 1) {
                add(paramsTok(), "API Key authentication type connectors can have only one parameter.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETERS_INVALID);
                return;
            }
            Param p = params.get(0);
            if (p.displayName == null) {
                add(paramsTok(), "Parameter 'Display name' is required for API key authentication type connectors.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETERS_INVALID);
            } else if (p.key == null) {
                add(paramsTok(), "Parameter 'Key' is required for API key authentication type connectors.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETERS_INVALID);
            } else if (p.location == null) {
                add(paramsTok(), "Parameter location is required for '" + link + "' connector.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETERS_INVALID);
            }
        }

        private void locationRequired() {
            if (c.params != null && c.params.stream().anyMatch(p -> p.location == null)) {
                add(paramsTok(), "Parameter location is required for '" + c.linkName + "' connector.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_PARAMETERS_INVALID);
            }
        }

        private void requiredUrl(String url, String name, String type, String title, String... labels) {
            Tok at = configTok(labels);
            if (url == null || url.isBlank()) {
                add(url == null ? c.nameTok : at, "'" + c.linkName + "' is an " + type
                                + " type custom connector and hence '" + name + "' is required.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_OAUTH_URL_INVALID);
            } else if (url.length() > 255) {
                add(at, title + " can contain only upto 255 characters.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_OAUTH_URL_INVALID);
            } else if (!OAUTH_URL_REGEX.matcher(url).matches()) {
                add(at, "'" + name + "' is not in the correct format.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_OAUTH_URL_INVALID);
            }
        }

        private void revokeUrl() {
            Tok at = configTok("revoketokenurl");
            if (c.revokeUrl.isBlank()) {
                add(at, "'" + c.linkName + "' is an OAuth type custom connector and hence 'Revoke Token URL' is required.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_OAUTH_URL_INVALID);
            } else if (c.revokeUrl.length() > 255) {
                add(at, "Revoke token URL can contain only upto 255 characters.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_OAUTH_URL_INVALID);
            } else if (!OAUTH_URL_REGEX.matcher(c.revokeUrl).matches()) {
                add(at, "'revoke token url' is not in the correct format.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_OAUTH_URL_INVALID);
            }
        }

        private void notForClientCredentials(String url, String name, String... labels) {
            if (url != null) {
                add(configTok(labels), "'" + name
                                + "' parameter is not defined in the OAuth configuration. Please remove the parameter or update the configuration.",
                        DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_CONFIGURATION_INVALID);
            }
        }

        private void publicUrls() {
            String[][] urls = {
                    {c.authorizeUrl, "authorize url", "authorizeurl"},
                    {c.tokenUrl, "token url", "tokenurl"},
                    {c.refreshUrl, refreshName(), "refreshtokenurl"},
                    {c.revokeUrl, "revoke token url", "revoketokenurl"}};
            for (String[] u : urls) {
                if (u[0] != null && OAUTH_URL_REGEX.matcher(u[0]).matches() && u[0].length() <= 255 && isPrivateHost(u[0])) {
                    add(configTok(u[2], "requesttokenurl"), "Enter a publicly accessible '" + u[1] + "'.",
                            DiagnosticsCodeRegistry.CUSTOM_CONNECTOR_OAUTH_URL_INVALID);
                }
            }
        }

        private String refreshName() {
            return "oauth_1".equals(c.authType) ? "request token url" : "refresh token url";
        }

        private static final Pattern URL_HOST = Pattern.compile("^https?://([^/:?#]+)", Pattern.CASE_INSENSITIVE);

        static boolean isPrivateHost(String url) {
            Matcher m = URL_HOST.matcher(url);
            if (!m.find()) {
                return false;
            }
            String host = m.group(1).toLowerCase(Locale.ROOT);
            if ("localhost".equals(host)) {
                return true;
            }
            String[] parts = host.split("\\.", -1);
            if (parts.length != 4) {
                return false;
            }
            int[] o = new int[4];
            for (int k = 0; k < 4; k++) {
                if (!parts[k].matches("\\d{1,3}")) {
                    return false;
                }
                o[k] = Integer.parseInt(parts[k]);
                if (o[k] > 255) {
                    return false;
                }
            }
            return o[0] == 10 || o[0] == 127 || o[0] == 0 || (o[0] == 172 && o[1] >= 16 && o[1] <= 31)
                    || (o[0] == 192 && o[1] == 168) || (o[0] == 169 && o[1] == 254);
        }

        private Tok attrTok(String label) {
            Tok last = null;
            for (Attr a : c.attrs) {
                if (label.equals(a.label())) {
                    last = a.labelTok();
                }
            }
            return last != null ? last : c.nameTok;
        }

        private Tok configTok(String... labels) {
            Tok last = null;
            for (Attr a : c.config != null ? c.config : List.<Attr>of()) {
                for (String l : labels) {
                    if (l.equals(a.label())) {
                        last = a.labelTok();
                    }
                }
            }
            return last != null ? last : c.configTok != null ? c.configTok : c.nameTok;
        }

        private Tok paramsTok() {
            return configTok("parameters", "awsregion", "awsservicename");
        }

        private void add(Tok tok, String message, DiagnosticsCodeRegistry code) {
            Diagnostic d = new Diagnostic(new Range(new Position(tok.line(), tok.col()),
                    new Position(tok.line(), tok.endCol())), message);
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(code.code());
            diagnostics.add(d);
        }
    }
}
