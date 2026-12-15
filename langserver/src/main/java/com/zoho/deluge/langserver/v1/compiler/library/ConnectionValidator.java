package com.zoho.deluge.langserver.v1.compiler.library;

import java.net.URI;
import java.util.List;
import java.util.Set;

import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.CustomConnectorSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.LinkNameMap;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ConnectionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;

public final class ConnectionValidator {

    private static final int MAX_LINK_NAME = 50;
    private static final int MAX_DISPLAY_NAME = 50;

    private static final Set<String> PROPERTIES = Set.of(
            "displayname", "service_version", "useraccess", "authperenv", "connector",
            "permissions", "connectionmode", "customconnector");

    private static final java.util.regex.Pattern DISPLAY_NAME_REGEX = java.util.regex.Pattern.compile(
            "^[\\p{L}\\p{M}\\p{N}\\-\\_\\r\\t\\f\\ \\*\\@\\/\\\\!\\:\\|\\~|&amp;\\.\\+]+$");

    private ConnectionValidator() {
    }

    public static void validate(List<ConnectionContext> connections, AppSymbolTable appTable, URI documentURI,
                                List<Diagnostic> diagnostics) {
        Set<String> seen = LinkNameMap.newSet();
        for (ConnectionContext conn : connections) {
            if (conn.componentName() == null) {
                continue;
            }
            String name = stripQuotes(conn.componentName().getText());
            Token nameTok = conn.componentName().getStart();
            if (name.length() > MAX_LINK_NAME) {
                diagnostics.add(diagnostic(nameTok, name.length(),
                        "Connection link name '" + name + "' cannot exceed " + MAX_LINK_NAME + " characters",
                        DiagnosticsCodeRegistry.CONNECTION_LINK_NAME_TOO_LONG.code()));
            }
            if (appTable != null && documentURI != null) {

                appTable.recordReference(SymbolReferenceIndex.Kind.CONNECTION, documentURI, name);
            }
            if (!seen.add(name) || (appTable != null && appTable.isConnectionDeclaredElsewhere(name, documentURI))) {
                diagnostics.add(diagnostic(nameTok, conn.componentName().getText().length(),
                        "Found duplicate connection link name '" + name + "'",
                        DiagnosticsCodeRegistry.CONNECTION_DUPLICATE.code()));
            }
            validateProperties(conn, name, appTable, documentURI, diagnostics);
        }
    }

    private static void validateProperties(ConnectionContext conn, String name, AppSymbolTable appTable,
                                           URI documentURI, List<Diagnostic> diagnostics) {
        boolean connectorSeen = false;
        boolean customConnectorSeen = false;
        AttributeRuleContext customConnector = null;
        AttributeRuleContext permissions = null;
        for (AttributeRuleContext attr : conn.attributeRule()) {
            String key = key(attr.identifier());
            Token keyTok = attr.getStart();
            if (!PROPERTIES.contains(key)) {
                diagnostics.add(diagnostic(keyTok, keyTok.getText().length(),
                        "Invalid property '" + key + "' found for '" + name + "' connection. Supported: "
                                + String.join(", ", new java.util.TreeSet<>(PROPERTIES)),
                        DiagnosticsCodeRegistry.CONNECTION_PROPERTY_INVALID.code()));
                continue;
            }
            String value = attr.labCon != null ? attr.labCon.getText().trim() : "";
            switch (key) {
                case "displayname":
                    String display = stripQuotes(value);
                    display = display.replace("\\\"", "\"");
                    if (display.length() > MAX_DISPLAY_NAME) {
                        diagnostics.add(diagnostic(keyTok, keyTok.getText().length(),
                                "Connection display name cannot exceed " + MAX_DISPLAY_NAME + " characters",
                                DiagnosticsCodeRegistry.CONNECTION_DISPLAY_NAME_TOO_LONG.code()));
                    } else if (!DISPLAY_NAME_REGEX.matcher(display).matches()) {
                        diagnostics.add(diagnostic(keyTok, keyTok.getText().length(),
                                "Connection display name can only contain the following special characters: * _ - @ / ! : | & ~ \\ + .",
                                DiagnosticsCodeRegistry.CONNECTION_DISPLAY_NAME_INVALID.code()));
                    }
                    break;
                case "service_version":
                case "connector":
                    if (connectorSeen || customConnectorSeen) {
                        diagnostics.add(diagnostic(keyTok, keyTok.getText().length(), customConnectorSeen
                                        ? "The connection has both connector (service_version) and customconnector; remove one of them"
                                        : "The connection declares its connector (connector / service_version) more than once",
                                DiagnosticsCodeRegistry.CONNECTION_CONNECTOR_CONFLICT.code()));
                    }
                    connectorSeen = true;
                    break;
                case "customconnector":
                    if (connectorSeen || customConnectorSeen) {
                        diagnostics.add(diagnostic(keyTok, keyTok.getText().length(), connectorSeen
                                        ? "The connection has both connector (service_version) and customconnector; remove one of them"
                                        : "The connection declares customconnector more than once",
                                DiagnosticsCodeRegistry.CONNECTION_CONNECTOR_CONFLICT.code()));
                    }
                    customConnectorSeen = true;
                    if (customConnector == null) {
                        customConnector = attr;
                    }
                    break;
                case "permissions":
                    if (!value.startsWith("{") && !value.startsWith("[")) {
                        diagnostics.add(diagnostic(keyTok, keyTok.getText().length(),
                                "The permissions of connection '" + name
                                        + "' must be a list, for example permissions = {\"scope1\"}",
                                DiagnosticsCodeRegistry.CONNECTION_PERMISSIONS_NOT_LIST.code()));
                    } else if (permissionItems(value).isEmpty()) {

                        diagnostics.add(diagnostic(keyTok, keyTok.getText().length(),
                                "The permissions of connection '" + name + "' must list at least one permission",
                                DiagnosticsCodeRegistry.CONNECTION_PERMISSIONS_NOT_LIST.code()));
                        permissions = attr;
                    } else {
                        permissions = attr;
                    }
                    break;
                default:
                    break;
            }
        }
        Token nameTok = conn.componentName().getStart();
        if (!connectorSeen && !customConnectorSeen) {

            diagnostics.add(diagnostic(nameTok, conn.componentName().getText().length(),
                    "The connection '" + name + "' has no connector or custom connector",
                    DiagnosticsCodeRegistry.CONNECTION_CUSTOM_CONNECTOR_NOT_FOUND.code()));
        } else if (customConnector != null && !connectorSeen && appTable != null) {
            validateCustomConnector(customConnector, permissions, name, appTable, documentURI, diagnostics);
        } else if (connectorSeen && !customConnectorSeen && permissions != null) {
            validatePublicPermissions(conn, permissions, name, diagnostics);
        }
    }

    private static final Set<String> PERMISSION_MIGRATION_CONNECTORS = Set.of(
            "zohocrm", "zohocrm1", "zohorecruit", "quickbooks", "zohoprojects", "zohosheet");

    private static void validatePublicPermissions(ConnectionContext conn, AttributeRuleContext permissions, String name,
                                                  List<Diagnostic> diagnostics) {
        String connector = null;
        for (AttributeRuleContext attr : conn.attributeRule()) {
            String key = key(attr.identifier());
            if (("connector".equals(key) || "service_version".equals(key)) && attr.labCon != null) {
                connector = stripQuotes(attr.labCon.getText().trim());
            }
        }
        if (connector == null || PERMISSION_MIGRATION_CONNECTORS.contains(connector.toLowerCase())) {
            return;
        }
        Set<String> seen = new java.util.HashSet<>();
        Token t = permissions.getStart();
        for (String p : permissionItems(permissions.labCon.getText().trim())) {
            if (!seen.add(p)) {
                diagnostics.add(diagnostic(t, t.getText().length(),
                        "The permission '" + p + "' of '" + name + "' connection contains a duplicate value.",
                        DiagnosticsCodeRegistry.CONNECTION_PERMISSION_DUPLICATE.code()));
            }
        }
    }

    private static void validateCustomConnector(AttributeRuleContext attr, AttributeRuleContext permissions, String name,
                                                AppSymbolTable appTable, URI documentURI, List<Diagnostic> diagnostics) {
        String connector = attr.labCon != null ? attr.labCon.getText().trim() : "";
        Token keyTok = attr.getStart();
        if (documentURI != null) {

            appTable.recordReference(SymbolReferenceIndex.Kind.CUSTOM_CONNECTOR, documentURI, stripQuotes(connector));
        }

        CustomConnectorSymbol symbol = appTable.getCustomConnector(connector);
        if (symbol == null) {
            for (CustomConnectorSymbol c : appTable.getCustomConnectorsOutside(null)) {
                if (c.getLinkName().equalsIgnoreCase(connector)) {
                    symbol = c;
                    break;
                }
            }
        }
        if (symbol == null) {
            diagnostics.add(diagnostic(keyTok, keyTok.getText().length(),
                    "Custom connector with link name '" + connector + "' does not exist.",
                    DiagnosticsCodeRegistry.CONNECTION_CUSTOM_CONNECTOR_NOT_FOUND.code()));
            return;
        }
        List<String> scopes = symbol.getScopes();
        if (scopes == null && permissions != null) {
            Token t = permissions.getStart();
            diagnostics.add(diagnostic(t, t.getText().length(),
                    "The permission set is not supported for the connection.",
                    DiagnosticsCodeRegistry.CONNECTION_PERMISSIONS_MISMATCH.code()));
        } else if (scopes != null && permissions == null) {
            diagnostics.add(diagnostic(keyTok, keyTok.getText().length(),
                    "The permission set is required for connection '" + name + "'.",
                    DiagnosticsCodeRegistry.CONNECTION_PERMISSIONS_MISMATCH.code()));
        }
        if (scopes == null || scopes.isEmpty() || permissions == null || permissions.labCon == null) {
            return;
        }
        Token t = permissions.getStart();
        Set<String> seen = new java.util.HashSet<>();
        for (String scope : permissionItems(permissions.labCon.getText().trim())) {
            if (!seen.add(scope)) {
                diagnostics.add(diagnostic(t, t.getText().length(),
                        "The permission scope '" + scope + "' of '" + name + "' connection contains a duplicate value.",
                        DiagnosticsCodeRegistry.CONNECTION_PERMISSION_DUPLICATE.code()));
            } else if (!scopes.contains(scope)) {
                diagnostics.add(diagnostic(t, t.getText().length(),
                        "The permission scope '" + scope + "' of '" + name + "' connection is invalid.",
                        DiagnosticsCodeRegistry.CONNECTION_PERMISSION_INVALID.code()));
            }
        }
    }

    static List<String> permissionItems(String list) {
        List<String> out = new java.util.ArrayList<>();
        String body = list.length() >= 2 ? list.substring(1, list.length() - 1) : "";
        StringBuilder cur = new StringBuilder();
        char quote = 0;
        for (int k = 0; k < body.length(); k++) {
            char ch = body.charAt(k);
            if (quote != 0) {
                cur.append(ch);
                if (ch == '\\' && k + 1 < body.length()) {
                    cur.append(body.charAt(++k));
                } else if (ch == quote) {
                    quote = 0;
                }
            } else if (ch == '"' || ch == '\'') {
                quote = ch;
                cur.append(ch);
            } else if (ch == ',') {
                addItem(out, cur);
            } else {
                cur.append(ch);
            }
        }
        addItem(out, cur);
        return out;
    }

    private static void addItem(List<String> out, StringBuilder cur) {
        String item = cur.toString().trim();
        cur.setLength(0);
        if (item.isEmpty()) {
            return;
        }
        if ((item.startsWith("\"") || item.startsWith("'")) && item.length() >= 2) {
            item = item.substring(1, item.length() - 1);
        }
        out.add(item);
    }

    private static String key(List<IdentifierContext> identifiers) {
        StringBuilder sb = new StringBuilder();
        for (IdentifierContext id : identifiers) {
            sb.append(id.getText());
        }
        return sb.toString().toLowerCase();
    }

    private static String stripQuotes(String s) {
        return s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"") ? s.substring(1, s.length() - 1) : s;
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
