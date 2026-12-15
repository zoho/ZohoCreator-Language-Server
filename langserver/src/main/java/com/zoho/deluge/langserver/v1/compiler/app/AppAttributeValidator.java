package com.zoho.deluge.langserver.v1.compiler.app;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;

import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppAttributeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppDateFormatContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppTimeFormatContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppTimeZoneContext;

public final class AppAttributeValidator {

    private static final Set<String> VALID_DATE_FORMATS = new HashSet<>(Arrays.asList(
            "dd/MM/yyyy","dd-MM-yyyy","dd.MM.yyyy","dd/MM/yy","dd-MM-yy","dd.MM.yy",
            "MM/dd/yyyy","MM-dd-yyyy","MM.dd.yyyy","MM/dd/yy","MM-dd-yy","MM.dd.yy",
            "yyyy/MM/dd","yyyy-MM-dd","yyyy.MM.dd","yy/MM/dd","yy-MM-dd","yy.MM.dd",
            "dd-MMM-yyyy","dd-MMMM-yyyy","dd-MMM-yy","dd-MMMM-yy","dd MMM yyyy",
            "dd MMM,yyyy","dd MMMM yyyy","dd MMMM,yyyy","dd MMM yy","dd MMM,yy",
            "dd MMMM yy","dd MMMM,yy","MMM dd,yyyy","MMM dd yyyy","MMMM dd,yyyy",
            "MMMM dd yyyy","MMM dd,yy","MMM dd yy","MMMM dd,yy","MMMM dd yy",
            "E,MMM dd,yyyy","E,MMMM dd,yyyy","E dd.MM.yyyy","dd MM yyyy"
    ));

    private static final Set<String> VALID_TIME_FORMATS = new HashSet<>(Arrays.asList(
            "12-hr", "24-hr"
    ));

    private static final Set<String> VALID_TIME_ZONES =
            new HashSet<>(Arrays.asList(TimeZone.getAvailableIDs()));

    private static final String DIAG_CODE = DiagnosticsCodeRegistry.APP_ATTRIBUTE_INVALID.code();

    private AppAttributeValidator() {}

    public static void validateAppAttribute(AppAttributeContext ctx, List<Diagnostic> diagnostics) {
        for (AppDateFormatContext dateCtx : ctx.appDateFormat()) {
            validateDateFormat(dateCtx, diagnostics);
        }
        for (AppTimeZoneContext tzCtx : ctx.appTimeZone()) {
            validateTimeZone(tzCtx, diagnostics);
        }
        for (AppTimeFormatContext tfCtx : ctx.appTimeFormat()) {
            validateTimeFormat(tfCtx, diagnostics);
        }
    }

    private static void validateDateFormat(AppDateFormatContext ctx, List<Diagnostic> diagnostics) {
        Token token = ctx.DOUBLE_QOUTE_CONSTANT().getSymbol();
        String raw   = token.getText();
        String value = stripQuotes(raw);
        if (!VALID_DATE_FORMATS.contains(value)) {
            int line  = token.getLine() - 1;
            int start = token.getCharPositionInLine();
            int end   = start + raw.length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "Invalid date format '" + value
                    + "'. Use a supported format (e.g. dd-MMM-yyyy, MM/dd/yyyy).",
                    DIAG_CODE));
        }
    }

    private static void validateTimeZone(AppTimeZoneContext ctx, List<Diagnostic> diagnostics) {
        Token token = ctx.DOUBLE_QOUTE_CONSTANT().getSymbol();
        String raw   = token.getText();
        String value = stripQuotes(raw);
        if (!VALID_TIME_ZONES.contains(value)) {
            int line  = token.getLine() - 1;
            int start = token.getCharPositionInLine();
            int end   = start + raw.length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "Invalid time zone '" + value
                    + "'. Use a valid time zone ID (e.g. America/New_York, Asia/Kolkata).",
                    DIAG_CODE));
        }
    }

    private static void validateTimeFormat(AppTimeFormatContext ctx, List<Diagnostic> diagnostics) {
        Token token = ctx.DOUBLE_QOUTE_CONSTANT().getSymbol();
        String raw   = token.getText();
        String value = stripQuotes(raw);
        if (!VALID_TIME_FORMATS.contains(value)) {
            int line  = token.getLine() - 1;
            int start = token.getCharPositionInLine();
            int end   = start + raw.length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "Invalid time format '" + value + "'. Expected \"12-hr\" or \"24-hr\".",
                    DIAG_CODE));
        }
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
}
