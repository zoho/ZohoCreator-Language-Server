package com.zoho.deluge.langserver.v1.compiler.permission;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.util.FileContentsTracker;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ComponentNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormAttributeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.RoleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.RolesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SharingRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SharingRulesContext;

public final class RolesValidator {

    private static final int MAX_ROLE_NAME_LENGTH = 50;

    private static final Set<String> VALID_ROLE_ATTR_KEYS = new HashSet<>(Arrays.asList(
            "description",
            "sharedatawithpeers"
    ));

    private static final String DIAG_CODE = DiagnosticsCodeRegistry.ROLE_INVALID.code();

    private static final String SHARING_RULES_DIAG_CODE = DiagnosticsCodeRegistry.SHARING_RULE_INVALID.code();

    private static final Set<String> VALID_SHARING_RULE_ATTR_KEYS = new HashSet<>(Arrays.asList(
            "form", "sharedfromtype", "sharedtotype",
            "levelofaccess", "sharedfrom", "sharedto"
    ));

    private RolesValidator() {}

    public static void validateRoles(RolesContext ctx, List<Diagnostic> diagnostics,
                                     FileContentsTracker fileContentsTracker, URI documentURI) {

        Set<String> seenNames = new HashSet<>();
        for (RoleContext roleCtx : ctx.role()) {
            validateRole(roleCtx, seenNames, diagnostics);
        }

        fileContentsTracker.getSymbolTable().setRoleNames(documentURI, seenNames);
    }

    private static void validateRole(RoleContext ctx, Set<String> seenNames,
                                     List<Diagnostic> diagnostics) {
        ComponentNameContext nameCtx = ctx.name;
        String raw = nameCtx.getText();
        String name = stripQuotes(raw);

        int nameLine  = nameCtx.getStart().getLine() - 1;
        int nameStart = nameCtx.getStart().getCharPositionInLine();
        int nameEnd   = nameStart + raw.length();

        if (name.isEmpty()) {
            diagnostics.add(createDiagnostic(nameLine, nameStart, nameEnd,
                    "Role name must not be empty.", DIAG_CODE));
        } else {
            if (name.length() > MAX_ROLE_NAME_LENGTH) {
                diagnostics.add(createDiagnostic(nameLine, nameStart, nameEnd,
                        "Role name must not exceed " + MAX_ROLE_NAME_LENGTH + " characters.",
                        DIAG_CODE));
            }
            String lowerName = name.toLowerCase();
            if (!seenNames.add(lowerName)) {
                diagnostics.add(createDiagnostic(nameLine, nameStart, nameEnd,
                        "Duplicate role name '" + name + "'. A role with this name already exists.",
                        DIAG_CODE));
            }
        }

        FormAttributeContext attrCtx = ctx.attr;
        if (attrCtx != null) {
            validateRoleAttributes(attrCtx, diagnostics);
        }

        for (RoleContext childRole : ctx.rls) {
            validateRole(childRole, seenNames, diagnostics);
        }
    }

    private static void validateRoleAttributes(FormAttributeContext ctx,
                                                List<Diagnostic> diagnostics) {
        for (AttributeRuleContext attrRule : ctx.frmatt) {
            List<IdentifierContext> identifiers = attrRule.identifier();
            if (identifiers == null || identifiers.isEmpty()) {
                continue;
            }
            String key = buildAttributeKey(identifiers);
            if (!VALID_ROLE_ATTR_KEYS.contains(key)) {
                int startLine  = attrRule.getStart().getLine() - 1;
                int startIndex = attrRule.getStart().getCharPositionInLine();
                int endIndex   = getKeyEndIndex(identifiers);
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Unknown attribute '" + key + "' in role block. "
                        + "Valid attributes: 'description', 'share data with peers'.",
                        DIAG_CODE));
            } else if ("sharedatawithpeers".equals(key) && attrRule.labCon != null) {
                String value = attrRule.labCon.getText().trim().toLowerCase();
                if (!"true".equals(value) && !"false".equals(value)) {
                    int startLine  = attrRule.labCon.getStart().getLine() - 1;
                    int startIndex = attrRule.labCon.getStart().getCharPositionInLine();
                    int endIndex   = attrRule.labCon.getStop().getCharPositionInLine()
                            + attrRule.labCon.getStop().getText().length();
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "'share data with peers' value must be a boolean (true or false).",
                            DIAG_CODE));
                }
            }
        }
    }

    private static String buildAttributeKey(List<IdentifierContext> identifiers) {
        StringBuilder key = new StringBuilder();
        for (IdentifierContext idCtx : identifiers) {
            key.append(idCtx.getText().toLowerCase());
        }
        return key.toString();
    }

    private static int getKeyEndIndex(List<IdentifierContext> identifiers) {
        IdentifierContext last = identifiers.get(identifiers.size() - 1);
        return last.getStop().getCharPositionInLine() + last.getText().length();
    }

    private static String stripQuotes(String value) {
        if (value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2) {
            return value.substring(1, value.length() - 1);
        }
        return value;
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

    public static void validateSharingRules(SharingRulesContext ctx,
                                             List<Diagnostic> diagnostics) {
        if (ctx == null) {
            return;
        }
        Set<String> seenRuleParams = new HashSet<>();
        for (SharingRuleContext ruleCtx : ctx.sharingRule()) {
            validateSharingRuleEntry(ruleCtx, seenRuleParams, diagnostics);
        }
    }

    private static void validateSharingRuleEntry(SharingRuleContext ctx, Set<String> seenRuleParams,
                                                  List<Diagnostic> diagnostics) {

        ComponentNameContext dispNameCtx = ctx.dispName;
        if (dispNameCtx != null) {
            String raw = dispNameCtx.getText();
            String name = stripQuotes(raw);
            if (name.isEmpty()) {
                int line  = dispNameCtx.getStart().getLine() - 1;
                int start = dispNameCtx.getStart().getCharPositionInLine();
                int end   = start + raw.length();
                diagnostics.add(createDiagnostic(line, start, end,
                        "Sharing rule name must not be empty.",
                        SHARING_RULES_DIAG_CODE));
            }
        }

        FormAttributeContext attrCtx = ctx.attr;
        if (attrCtx == null) {
            return;
        }
        String sharedFromType = "";
        String sharedToType = "";
        String sharedFrom = "";
        String sharedTo = "";
        StringBuilder paramBuilder = new StringBuilder();

        for (AttributeRuleContext attrRule : attrCtx.frmatt) {
            List<IdentifierContext> identifiers = attrRule.identifier();
            if (identifiers == null || identifiers.isEmpty()) {
                continue;
            }
            String key = buildAttributeKey(identifiers);
            if (!VALID_SHARING_RULE_ATTR_KEYS.contains(key)) {
                int startLine  = attrRule.getStart().getLine() - 1;
                int startIndex = attrRule.getStart().getCharPositionInLine();
                int endIndex   = getKeyEndIndex(identifiers);
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Unknown attribute '" + key + "' in sharing rule. "
                        + "Valid attributes: form, sharedFromType, sharedToType, "
                        + "levelOfAccess, sharedFrom, sharedTo.",
                        SHARING_RULES_DIAG_CODE));
            }
            String value = attrRule.labCon != null
                    ? stripQuotes(attrRule.labCon.getText().trim()) : "";
            if ("sharedfromtype".equals(key)) {
                sharedFromType = value;
            } else if ("sharedtotype".equals(key)) {
                sharedToType = value;
            } else if ("sharedfrom".equals(key)) {
                sharedFrom = value;
            } else if ("sharedto".equals(key)) {
                sharedTo = value;
            }
            paramBuilder.append(value).append('$');
        }

        if (sharedFromType.equals(sharedToType) && sharedFrom.equals(sharedTo)
                && !sharedFrom.isEmpty()) {
            int line  = dispNameCtx != null ? dispNameCtx.getStart().getLine() - 1 : 0;
            int start = dispNameCtx != null ? dispNameCtx.getStart().getCharPositionInLine() : 0;
            int end   = dispNameCtx != null ? start + dispNameCtx.getText().length() : 0;
            diagnostics.add(createDiagnostic(line, start, end,
                    "Sharing rule shares data with itself "
                    + "(sharedFrom and sharedTo are the same).",
                    SHARING_RULES_DIAG_CODE));
            return;
        }

        String paramKey = paramBuilder.toString();
        if (!paramKey.isEmpty() && !seenRuleParams.add(paramKey)) {
            int line  = dispNameCtx != null ? dispNameCtx.getStart().getLine() - 1 : 0;
            int start = dispNameCtx != null ? dispNameCtx.getStart().getCharPositionInLine() : 0;
            int end   = dispNameCtx != null ? start + dispNameCtx.getText().length() : 0;
            diagnostics.add(createDiagnostic(line, start, end,
                    "Duplicate sharing rule (same parameters already defined).",
                    SHARING_RULES_DIAG_CODE));
        }
    }
}
