package com.zoho.deluge.langserver.v1.compiler.page;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormAttributeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FuncParamsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.PagesContext;

public final class PageValidation {

    private static final int MAX_LINK_NAME_LENGTH    = 50;
    private static final int MAX_DISPLAY_NAME_LENGTH = 255;
    private static final int MAX_VARIABLE_NAME_LENGTH = 100;

    private static final Pattern VALID_LINK_NAME =
            Pattern.compile("^[a-zA-Z]([a-zA-Z0-9_]*[a-zA-Z0-9])?$");

    private static final Set<String> VALID_PAGE_VAR_TYPES = new HashSet<>(Arrays.asList(
            "string", "int", "float", "bool", "collection"));

    private PageValidation() {}

    public static void validatePage(PagesContext ctx, List<Diagnostic> diagnostics) {
        validatePageLinkName(ctx, diagnostics);
        validatePageDisplayName(ctx, diagnostics);
        validatePageVariables(ctx, diagnostics);
    }

    public static java.util.Map<String, DataType> pageVariables(PagesContext ctx) {
        java.util.Map<String, DataType> out = new java.util.LinkedHashMap<>();
        for (FuncParamsContext fp : ctx.funcParams()) {
            if (fp.identifier().size() >= 2) {
                out.put(fp.identifier(1).getText(), pageVariableType(fp.identifier(0).getText()));
            }
        }
        for (IdentifierContext id : ctx.identifier()) {
            out.putIfAbsent(id.getText(), DataType.OBJECT);
        }
        return out;
    }

    private static DataType pageVariableType(String type) {
        switch (type.toLowerCase()) {
            case "string":     return DataType.STRING;
            case "int":        return DataType.NUMBER;
            case "float":      return DataType.DECIMAL;
            case "bool":       return DataType.BOOLEAN;
            case "collection": return DataType.COLLECTION;
            default:           return DataType.OBJECT;
        }
    }

    private static void validatePageLinkName(PagesContext ctx, List<Diagnostic> diagnostics) {
        if (ctx.name == null) {
            return;
        }
        String raw = ctx.name.getText();

        if (raw.length() >= 2 && raw.charAt(0) == '"' && raw.charAt(raw.length() - 1) == '"') {
            raw = raw.substring(1, raw.length() - 1);
        }
        raw = raw.trim();

        int startLine  = ctx.name.getStart().getLine() - 1;
        int startIndex = ctx.name.getStart().getCharPositionInLine();
        int endIndex   = startIndex + ctx.name.getText().length();

        if (raw.isEmpty()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Page link name must not be empty", DiagnosticsCodeRegistry.PAGE_LINK_NAME_EMPTY.code()));
            return;
        }
        if (!VALID_LINK_NAME.matcher(raw).matches()) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Page link name '" + raw + "' is invalid. "
                            + "It must start with a letter and contain only letters, digits, or underscores.",
                    DiagnosticsCodeRegistry.PAGE_LINK_NAME_INVALID.code()));
        }
        if (raw.length() > MAX_LINK_NAME_LENGTH) {
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Page link name must not exceed " + MAX_LINK_NAME_LENGTH + " characters",
                    DiagnosticsCodeRegistry.PAGE_LINK_NAME_TOO_LONG.code()));
        }
    }

    private static void validatePageDisplayName(PagesContext ctx, List<Diagnostic> diagnostics) {
        if (ctx.prop == null || ctx.prop.isEmpty()) {
            return;
        }
        for (FormAttributeContext frmAttr : ctx.prop) {
            for (AttributeRuleContext attrRule : frmAttr.frmatt) {
                List<IdentifierContext> ids = attrRule.identifier();
                if (ids == null || ids.isEmpty()) {
                    continue;
                }
                String key = ids.get(0).getText();
                if (!"displayname".equalsIgnoreCase(key)) {
                    continue;
                }

                if (attrRule.labCon == null) {
                    continue;
                }
                String raw   = attrRule.labCon.getText().trim();
                String value = stripQuotes(raw);

                int startLine  = attrRule.labCon.getStart().getLine() - 1;
                int startIndex = attrRule.labCon.getStart().getCharPositionInLine();
                int endIndex   = startIndex + raw.length();

                if (value.trim().isEmpty()) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "Page display name must not be empty", DiagnosticsCodeRegistry.PAGE_DISPLAY_NAME_EMPTY.code()));
                } else if (value.length() > MAX_DISPLAY_NAME_LENGTH) {
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "Page display name must not exceed " + MAX_DISPLAY_NAME_LENGTH + " characters",
                            DiagnosticsCodeRegistry.PAGE_DISPLAY_NAME_TOO_LONG.code()));
                }
            }
        }
    }

    public static Set<String> collectPageVariableNames(PagesContext ctx) {
        Set<String> names = new LinkedHashSet<>();
        for (FuncParamsContext fp : ctx.funcParams()) {
            if (fp.identifier().size() >= 2) {
                names.add(fp.identifier(1).getText());
            }
        }
        for (IdentifierContext id : ctx.identifier()) {
            names.add(id.getText());
        }
        return names;
    }

    private static void validatePageVariables(PagesContext ctx, List<Diagnostic> diagnostics) {
        Set<String> seen = new HashSet<>();

        for (FuncParamsContext fp : ctx.funcParams()) {
            if (fp.identifier().size() < 2) {
                continue;
            }
            IdentifierContext typeCtx = fp.identifier(0);
            IdentifierContext nameCtx = fp.identifier(1);
            String type = typeCtx.getText();
            String name = nameCtx.getText();

            int line  = nameCtx.getStart().getLine() - 1;
            int start = nameCtx.getStart().getCharPositionInLine();
            int end   = start + name.length();

            if (name.length() > MAX_VARIABLE_NAME_LENGTH) {
                diagnostics.add(createDiagnostic(line, start, end,
                        "Page variable name cannot exceed " + MAX_VARIABLE_NAME_LENGTH
                                + " characters - '" + name + "'", DiagnosticsCodeRegistry.PAGE_VARIABLE_NAME_TOO_LONG.code()));
            }
            if (!seen.add(name.toLowerCase())) {
                diagnostics.add(createDiagnostic(line, start, end,
                        "Duplicate page variable found '" + name + "'", DiagnosticsCodeRegistry.PAGE_VARIABLE_DUPLICATE.code()));
            }
            if (!VALID_PAGE_VAR_TYPES.contains(type.toLowerCase())) {
                int tLine  = typeCtx.getStart().getLine() - 1;
                int tStart = typeCtx.getStart().getCharPositionInLine();
                int tEnd   = tStart + type.length();
                diagnostics.add(createDiagnostic(tLine, tStart, tEnd,
                        "Incompatible datatype for page variable '" + name + "': '" + type
                                + "'. Expected one of: string, int, float, bool, collection",
                        DiagnosticsCodeRegistry.PAGE_VARIABLE_DATATYPE_INVALID.code()));
            }
        }

        for (IdentifierContext id : ctx.identifier()) {
            String name = id.getText();
            int line  = id.getStart().getLine() - 1;
            int start = id.getStart().getCharPositionInLine();
            int end   = start + name.length();

            if (name.length() > MAX_VARIABLE_NAME_LENGTH) {
                diagnostics.add(createDiagnostic(line, start, end,
                        "Page variable name cannot exceed " + MAX_VARIABLE_NAME_LENGTH
                                + " characters - '" + name + "'", DiagnosticsCodeRegistry.PAGE_VARIABLE_NAME_TOO_LONG.code()));
            }
            if (!seen.add(name.toLowerCase())) {
                diagnostics.add(createDiagnostic(line, start, end,
                        "Duplicate page variable found '" + name + "'", DiagnosticsCodeRegistry.PAGE_VARIABLE_DUPLICATE.code()));
            }
        }
    }

    private static String stripQuotes(String text) {
        if (text != null && text.length() >= 2
                && text.charAt(0) == '"' && text.charAt(text.length() - 1) == '"') {
            return text.substring(1, text.length() - 1);
        }
        return text != null ? text : "";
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
}
