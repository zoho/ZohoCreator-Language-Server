package com.zoho.deluge.langserver.v1.compiler.library;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.workflow.WorkflowScriptValidator;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ApiDefContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ApiStatusCodeCustomContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.StatementContext;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

public final class CustomApiValidator {

    private static final int MAX_LINK_NAME_LENGTH    = 100;
    private static final int MAX_DISPLAY_NAME_LENGTH = 200;
    private static final int MAX_DESCRIPTION_LENGTH  = 2000;

    private static final Pattern VALID_LINK_NAME = Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]*$");

    private static final Set<String> VALID_SCOPES = Set.of(
            "admin_only", "selective_users", "all_users", "portal_users",
            "admin_and_select_users", "all_account_users", "app_portal_users");

    private CustomApiValidator() {}

    public static void validate(ApiDefContext api, URI documentURI, AppSymbolTable appSymbolTable,
                                List<Diagnostic> diagnostics) {
        if (api == null) { return; }
        validateName(api, documentURI, diagnostics);
        validateDisplayName(api, diagnostics);
        validateDescription(api, diagnostics);
        validateRequestShape(api, diagnostics);
        validateScope(api, diagnostics);
        validateStatusCodes(api, diagnostics);
        validateActions(api, documentURI, appSymbolTable, diagnostics);
    }

    private static void validateName(ApiDefContext api, URI documentURI, List<Diagnostic> diagnostics) {
        if (api.name == null) { return; }
        String name = unquote(api.name.getText()).trim();
        ParserRuleContext at = api.name;
        if (name.isEmpty() || !VALID_LINK_NAME.matcher(name).matches()) {
            diagnostics.add(diag(at, DiagnosticSeverity.Error,
                    "Custom API link name '" + name
                            + "' is invalid. It must start with a letter and contain only letters, digits, or underscores.",
                    DiagnosticsCodeRegistry.CUSTOM_API_NAME_INVALID.code()));
        }
        if (name.length() > MAX_LINK_NAME_LENGTH) {
            diagnostics.add(diag(at, DiagnosticSeverity.Error,
                    "Custom API link name must not exceed " + MAX_LINK_NAME_LENGTH + " characters",
                    DiagnosticsCodeRegistry.CUSTOM_API_NAME_TOO_LONG.code()));
        }
        String stem = fileStem(documentURI);
        if (stem != null && !stem.equalsIgnoreCase(name)) {
            diagnostics.add(diag(at, DiagnosticSeverity.Error,
                    "Custom API link name '" + name + "' does not match its file name '" + stem + ".ds'",
                    DiagnosticsCodeRegistry.CUSTOM_API_NAME_FILE_MISMATCH.code()));
        }
    }

    private static void validateDisplayName(ApiDefContext api, List<Diagnostic> diagnostics) {
        if (api.dispName == null || api.dispName.val == null) {

            diagnostics.add(diag(api.name != null ? api.name : api, DiagnosticSeverity.Error,
                    "Custom API 'display name' is required",
                    DiagnosticsCodeRegistry.CUSTOM_API_DISPLAY_NAME_REQUIRED.code()));
            return;
        }
        String text = unquote(api.dispName.val.getText());
        if (text.trim().isEmpty()) {
            diagnostics.add(diagAt(api.dispName.val, DiagnosticSeverity.Error,
                    "Custom API 'display name' must not be empty",
                    DiagnosticsCodeRegistry.CUSTOM_API_DISPLAY_NAME_REQUIRED.code()));
        } else if (text.length() > MAX_DISPLAY_NAME_LENGTH) {
            diagnostics.add(diagAt(api.dispName.val, DiagnosticSeverity.Error,
                    "Custom API 'display name' must not exceed " + MAX_DISPLAY_NAME_LENGTH + " characters",
                    DiagnosticsCodeRegistry.CUSTOM_API_DISPLAY_NAME_INVALID.code()));
        } else if (hasControlChars(text)) {
            diagnostics.add(diagAt(api.dispName.val, DiagnosticSeverity.Error,
                    "Custom API 'display name' contains control characters",
                    DiagnosticsCodeRegistry.CUSTOM_API_DISPLAY_NAME_INVALID.code()));
        }
    }

    private static void validateDescription(ApiDefContext api, List<Diagnostic> diagnostics) {
        if (api.desc == null || api.desc.val == null) { return; }
        String text = unquote(api.desc.val.getText());
        if (text.length() > MAX_DESCRIPTION_LENGTH) {
            diagnostics.add(diagAt(api.desc.val, DiagnosticSeverity.Error,
                    "Custom API 'description' must not exceed " + MAX_DESCRIPTION_LENGTH + " characters",
                    DiagnosticsCodeRegistry.CUSTOM_API_DESCRIPTION_INVALID.code()));
        } else if (hasControlChars(text)) {
            diagnostics.add(diagAt(api.desc.val, DiagnosticSeverity.Error,
                    "Custom API 'description' contains control characters",
                    DiagnosticsCodeRegistry.CUSTOM_API_DESCRIPTION_INVALID.code()));
        }
    }

    private static void validateRequestShape(ApiDefContext api, List<Diagnostic> diagnostics) {
        if (api.meth != null && api.meth.typ != null) {
            String method = api.meth.typ.getText().toUpperCase(Locale.ROOT);
            if (!method.equals("POST") && !method.equals("PUT")) {
                if (api.contType != null) {
                    diagnostics.add(diag(api.contType, DiagnosticSeverity.Warning,
                            "'content type' is ignored for " + method + " requests (only POST and PUT carry a body)",
                            DiagnosticsCodeRegistry.CUSTOM_API_BODY_SETTING_IGNORED.code()));
                }
                if (api.argType != null) {
                    diagnostics.add(diag(api.argType, DiagnosticSeverity.Warning,
                            "'argument type' is ignored for " + method + " requests (only POST and PUT carry a body)",
                            DiagnosticsCodeRegistry.CUSTOM_API_BODY_SETTING_IGNORED.code()));
                }
            }
        }
        if (api.contType != null && api.argType != null && api.contType.typ != null
                && api.contType.typ.FORM_DATA_TEXT() != null) {
            diagnostics.add(diag(api.argType, DiagnosticSeverity.Warning,
                    "'argument type' only applies to JSON content and is ignored for FORM-DATA",
                    DiagnosticsCodeRegistry.CUSTOM_API_BODY_SETTING_IGNORED.code()));
        }
    }

    private static void validateScope(ApiDefContext api, List<Diagnostic> diagnostics) {
        if (api.auth == null || api.auth.typ == null) { return; }
        boolean oauth = api.auth.typ.getText().toLowerCase(Locale.ROOT).startsWith("oauth");
        if (oauth) {
            if (api.scp == null || api.scp.val == null) {
                diagnostics.add(diag(api.auth, DiagnosticSeverity.Error,
                        "'scope' is required for OAuth2 authentication",
                        DiagnosticsCodeRegistry.CUSTOM_API_SCOPE_REQUIRED.code()));
                return;
            }
            String scope = normaliseScope(unquote(api.scp.val.getText()));
            if (!VALID_SCOPES.contains(scope)) {
                diagnostics.add(diagAt(api.scp.val, DiagnosticSeverity.Error,
                        "Invalid scope " + api.scp.val.getText()
                                + ". Expected one of: \"Admin only\", \"Selective users\", \"All users\", \"Portal users\"",
                        DiagnosticsCodeRegistry.CUSTOM_API_SCOPE_INVALID.code()));
            }
        } else {

            diagnostics.add(diag(api.auth, DiagnosticSeverity.Information,
                    "Private keys are not exported: this API is imported as a draft and a new key must be generated before publishing",
                    DiagnosticsCodeRegistry.CUSTOM_API_PUBLIC_KEY_DRAFT.code()));
        }
    }

    private static String normaliseScope(String raw) {
        return raw.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", "_");
    }

    private static void validateStatusCodes(ApiDefContext api, List<Diagnostic> diagnostics) {
        if (api.statusCodes == null) { return; }
        boolean custom = api.respType != null && api.respType.typ != null
                && api.respType.typ.CUSTOM() != null;
        if (!custom) {
            diagnostics.add(diag(api.statusCodes, DiagnosticSeverity.Warning,
                    "'api status codes' only apply when 'response type = CUSTOM'",
                    DiagnosticsCodeRegistry.CUSTOM_API_STATUS_CODES_IGNORED.code()));
        }
        for (ApiStatusCodeCustomContext c : api.statusCodes.cust) {
            if (c.sc == null || c.sc.val == null) { continue; }
            int code = parseInt(c.sc.val.getText());
            if (code < 100 || code > 599) {
                diagnostics.add(diagAt(c.sc.val, DiagnosticSeverity.Error,
                        "HTTP status code " + c.sc.val.getText() + " must be between 100 and 599",
                        DiagnosticsCodeRegistry.CUSTOM_API_STATUS_CODE_INVALID.code()));
            }
        }
    }

    private static void validateActions(ApiDefContext api, URI documentURI, AppSymbolTable appSymbolTable,
                                        List<Diagnostic> diagnostics) {
        if (api.act == null || api.act.wf == null) { return; }
        boolean hasFunctionCall = false;
        for (StatementContext stmt : api.act.wf.statement()) {
            if (stmt.functionCallStatement() != null) { hasFunctionCall = true; break; }
        }
        if (!hasFunctionCall) {
            diagnostics.add(diag(api.act, DiagnosticSeverity.Error,
                    "'actions' must call a function",
                    DiagnosticsCodeRegistry.CUSTOM_API_FUNCTION_REQUIRED.code()));
        }

        WorkflowScriptValidator.validateDelugeScript(api.act.wf, null, appSymbolTable,
                WorkflowType.DEFAULT, diagnostics, documentURI);
    }

    private static String unquote(String s) {
        if (s != null && s.length() >= 2 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"') {
            return s.substring(1, s.length() - 1);
        }
        return s == null ? "" : s;
    }

    private static boolean hasControlChars(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isISOControl(c) && c != '\t' && c != '\n' && c != '\r') { return true; }
        }
        return false;
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return -1; }
    }

    private static String fileStem(URI uri) {
        if (uri == null || uri.getPath() == null) { return null; }
        String path = uri.getPath();
        String leaf = path.substring(path.lastIndexOf('/') + 1);
        return leaf.toLowerCase(Locale.ROOT).endsWith(".ds") ? leaf.substring(0, leaf.length() - 3) : leaf;
    }

    private static Diagnostic diag(ParserRuleContext ctx, DiagnosticSeverity severity, String message, String code) {
        Token start = ctx.getStart();
        Token stop = ctx.getStop() != null ? ctx.getStop() : start;
        Position from = new Position(start.getLine() - 1, start.getCharPositionInLine());
        Position to = new Position(stop.getLine() - 1, stop.getCharPositionInLine() + stop.getText().length());
        return build(from, to, severity, message, code);
    }

    private static Diagnostic diagAt(Token tok, DiagnosticSeverity severity, String message, String code) {
        Position from = new Position(tok.getLine() - 1, tok.getCharPositionInLine());
        Position to = new Position(tok.getLine() - 1, tok.getCharPositionInLine() + tok.getText().length());
        return build(from, to, severity, message, code);
    }

    private static Diagnostic build(Position from, Position to, DiagnosticSeverity severity, String message, String code) {
        Diagnostic d = new Diagnostic(new Range(from, to), message);
        d.setSeverity(severity);
        d.setCode(code);
        return d;
    }
}
