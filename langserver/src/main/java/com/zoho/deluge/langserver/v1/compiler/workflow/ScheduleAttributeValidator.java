package com.zoho.deluge.langserver.v1.compiler.workflow;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Pattern;

import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import java.net.URI;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.validator.ExpressionValidator;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.LabelcontentContext;

public final class ScheduleAttributeValidator {

    private static final Set<String> VALID_FREQUENCIES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "daily",
                    "weekly",
                    "monthly",
                    "yearly"
            )));

    private static final String VALID_FREQUENCIES_MSG =
            "daily, weekly, monthly, yearly";

    private static final Set<String> SINGLE_LINE_FIELD_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList("text", "singleline")));

    private static final Pattern TIME_PATTERN =
            Pattern.compile("^([01]?\\d|2[0-3]):([0-5]?\\d):([0-5]?\\d)$");

    private static final String CUSTOM_START_FORMAT = "yyyy-MM-dd HH:mm:ss";

    private static final Set<String> AVAILABLE_TIMEZONES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(TimeZone.getAvailableIDs())));

    private ScheduleAttributeValidator() {}

    public static void validate(AppWorkFlowContext ctx, AppSymbolTable appSymbolTable,
                                List<Diagnostic> diagnostics,
                                FileContentsTracker fileContentsTracker,
                                URI documentURI) {
        if (ctx == null || ctx.props == null || ctx.props.isEmpty()) {
            return;
        }
        if (!isScheduleWorkflow(ctx)) {
            return;
        }
        FormSymbol formSymbol = resolveFormSymbol(ctx, appSymbolTable, fileContentsTracker, documentURI);

        AttributeRuleContext startAttr = findAttr(ctx, "start");
        AttributeRuleContext formAttr  = findAttr(ctx, "form");
        boolean customMode = startAttr != null
                && startAttr.labCon != null
                && isOnlyQuotedConstant(startAttr.labCon);

        validateMode(customMode, startAttr, formAttr, formSymbol, diagnostics);

        String[] keys = new String[ctx.props.size()];
        for (int i = 0; i < ctx.props.size(); i++) {
            keys[i] = resolvedKey(i > 0 ? ctx.props.get(i - 1) : null, ctx.props.get(i));
        }
        for (int i = 0; i < ctx.props.size(); i++) {
            AttributeRuleContext attr = ctx.props.get(i);
            String key = keys[i];
            AttributeRuleContext prev = i > 0 ? ctx.props.get(i - 1) : null;
            if (isDelayFieldCarrier(prev, attr)
                    && "start".equalsIgnoreCase(attributeKey(prev)) && formSymbol != null && !customMode
                    && findTimeConstant(prev.labCon) == null) {

                validateStartDelayField(attr.identifier().get(1).getStart(), formSymbol, diagnostics,
                        fileContentsTracker, documentURI);
            }
            if (key == null || attr.labCon == null) {
                continue;
            }
            switch (key.toLowerCase()) {
                case "start":
                case "end":
                    validateStartEnd(attr, formSymbol, diagnostics, key,
                            fileContentsTracker, documentURI, customMode,
                            "end".equalsIgnoreCase(key) && isFrequencyInEffect(keys, i));
                    break;
                case "frequency":
                    validateFrequency(attr, diagnostics);
                    break;
                case "timezone":
                    validateTimezone(attr, diagnostics);
                    break;

                default:

            }
        }
    }

    private static String resolvedKey(AttributeRuleContext prev, AttributeRuleContext attr) {
        String key = attributeKey(attr);
        if (key == null) {
            return null;
        }
        int keyIndex = 0;
        if (isDelayFieldCarrier(prev, attr)) {
            keyIndex = 2;
            if (attr.identifier().size() <= keyIndex) {
                return null;
            }
            key = attr.identifier().get(keyIndex).getText();
        }

        if ("time".equalsIgnoreCase(key) && attr.identifier().size() > keyIndex + 1
                && "zone".equalsIgnoreCase(attr.identifier().get(keyIndex + 1).getText())) {
            key = "timezone";
        }
        return key;
    }

    private static boolean isFrequencyInEffect(String[] keys, int endIndex) {
        for (int j = 0; j < keys.length; j++) {
            if (j != endIndex + 1 && "frequency".equalsIgnoreCase(keys[j])) {
                return true;
            }
        }
        return false;
    }

    private static boolean isDelayFieldCarrier(AttributeRuleContext prev, AttributeRuleContext attr) {
        if (prev == null || prev.labCon == null || prev.getStop() == null
                || attr.identifier() == null || attr.identifier().size() < 2) {
            return false;
        }
        String prevKey = attributeKey(prev);
        if (!"start".equalsIgnoreCase(prevKey) && !"end".equalsIgnoreCase(prevKey)) {
            return false;
        }
        String first = attr.identifier().get(0).getText();
        if (!"before".equalsIgnoreCase(first) && !"after".equalsIgnoreCase(first)) {
            return false;
        }
        return attr.getStart().getLine() == prev.getStop().getLine();
    }

    private static void validateStartDelayField(Token delayTok, FormSymbol formSymbol,
                                                List<Diagnostic> diagnostics,
                                                FileContentsTracker fileContentsTracker,
                                                URI documentURI) {
        String fieldName = delayTok.getText();
        int line = delayTok.getLine() - 1;
        int sc = delayTok.getCharPositionInLine();
        Range range = new Range(new Position(line, sc), new Position(line, sc + fieldName.length()));
        if (fileContentsTracker != null) {
            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formSymbol.getLinkName(), fieldName);
        }
        FieldSymbol field = formSymbol.getField(fieldName);
        String message;
        String code;
        if (field == null && !ExpressionValidator.isCreatorSystemField(fieldName)) {
            message = "'" + fieldName + "' does not exist in '" + formSymbol.getLinkName() + "' form";
            code = DiagnosticsCodeRegistry.SCHEDULE_FIELD_NOT_IN_FORM.code();
        } else if (field == null || field.getFieldType() == null
                || !SINGLE_LINE_FIELD_TYPES.contains(field.getFieldType().toLowerCase())) {

            message = "Single line field expected as delay field: '" + fieldName
                    + "' is " + (field == null ? "a system field" : "a " + field.getFieldType() + " field");
            code = DiagnosticsCodeRegistry.SCHEDULE_DELAY_FIELD_NOT_SINGLE_LINE.code();
        } else {
            return;
        }
        Diagnostic d = new Diagnostic(range, message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(code);
        diagnostics.add(d);
    }

    private static AttributeRuleContext findAttr(AppWorkFlowContext ctx, String name) {
        for (AttributeRuleContext attr : ctx.props) {
            String key = attributeKey(attr);
            if (key != null && key.equalsIgnoreCase(name)) {
                return attr;
            }
        }
        return null;
    }

    private static boolean isScheduleWorkflow(AppWorkFlowContext ctx) {
        for (AttributeRuleContext attr : ctx.props) {
            String key = attributeKey(attr);
            if (key != null && "type".equalsIgnoreCase(key)
                    && attr.labCon != null
                    && "schedule".equalsIgnoreCase(attr.labCon.getText().trim())) {
                return true;
            }
        }
        return false;
    }

    private static FormSymbol resolveFormSymbol(AppWorkFlowContext ctx, AppSymbolTable appSymbolTable,
                                                FileContentsTracker fileContentsTracker,
                                                URI documentURI) {
        if (appSymbolTable == null) {
            return null;
        }
        for (AttributeRuleContext attr : ctx.props) {
            String key = attributeKey(attr);
            if (key != null && "form".equalsIgnoreCase(key)
                    && attr.labCon != null) {
                String formName = attr.labCon.getText().trim();
                int bracket = formName.indexOf('[');
                if (bracket >= 0) {
                    formName = formName.substring(0, bracket).trim();
                }
                if (!formName.isEmpty()) {
                    if (fileContentsTracker != null) {
                        fileContentsTracker.getSymbolTable().recordFormReference(documentURI, formName);
                    }
                    return appSymbolTable.getForm(formName);
                }
            }
        }
        return null;
    }

    private static String attributeKey(AttributeRuleContext attr) {
        if (attr == null || attr.identifier() == null || attr.identifier().isEmpty()) {
            return null;
        }
        IdentifierContext id = attr.identifier().get(0);
        return id != null ? id.getText() : null;
    }

    private static void validateStartEnd(AttributeRuleContext attr, FormSymbol formSymbol,
                                         List<Diagnostic> diagnostics, String key,
                                         FileContentsTracker fileContentsTracker,
                                         URI documentURI, boolean customMode,
                                         boolean frequencyInEffect) {
        LabelcontentContext labCon = attr.labCon;

        if (isOnlyQuotedConstant(labCon)) {

            if ("start".equalsIgnoreCase(key)) {
                TerminalNode literal = firstQuotedConstant(labCon);
                if (literal != null) {
                    validateCustomStartLiteral(literal, diagnostics);
                }
            }
            return;
        }

        ScheduleValue value = ScheduleValue.of(labCon);
        if (value.noDateField) {

            if (!value.delayField.isEmpty() && ("start".equalsIgnoreCase(key) || frequencyInEffect)) {
                reportDelayWithoutDateField(labCon, value.delayField, diagnostics, key);
            }
        } else {
            if (!value.dateField.isEmpty() && formSymbol != null) {
                validateFieldReference(new IdentifierPath(value.dateField), formSymbol, diagnostics, key,
                        fileContentsTracker, documentURI);
            }

            if (!value.delayField.isEmpty() && "start".equalsIgnoreCase(key)
                    && formSymbol != null && !customMode) {
                validateStartDelayField(value.delayField.get(0).getSymbol(), formSymbol, diagnostics,
                        fileContentsTracker, documentURI);
            }
        }

        TerminalNode timeToken = findTimeConstant(labCon);
        if (timeToken != null) {
            validateTimeConstant(timeToken, diagnostics);
        }
    }

    private static final class ScheduleValue {
        final List<TerminalNode> dateField = new java.util.ArrayList<>();
        final List<TerminalNode> delayField = new java.util.ArrayList<>();
        boolean noDateField;

        static ScheduleValue of(LabelcontentContext labCon) {
            ScheduleValue v = new ScheduleValue();
            List<TerminalNode> t = flattenTerminals(labCon);
            int i = 0;
            if (!t.isEmpty() && type(t, 0) == DelugeV1ApplicationParser.DELAY_UNIT) {
                if (type(t, 1) == DelugeV1ApplicationParser.WHOLE_NUMBER_CONSTANT) {

                    i = 3;
                    if (type(t, i) == DelugeV1ApplicationParser.FROM) {
                        i++;
                    }
                } else {
                    v.noDateField = true;
                    readPath(t, 1, v.delayField);
                    return v;
                }
            }
            i = readPath(t, i, v.dateField);
            if (type(t, i) == DelugeV1ApplicationParser.DELAY_UNIT) {
                readPath(t, i + 1, v.delayField);
            }
            return v;
        }

        private static int readPath(List<TerminalNode> t, int i, List<TerminalNode> out) {
            if (i >= t.size() || !isName(type(t, i))) {
                return i;
            }
            out.add(t.get(i++));
            while (type(t, i) == DelugeV1ApplicationParser.DOT_SYMBOL && i + 1 < t.size() && isName(type(t, i + 1))) {
                out.add(t.get(i + 1));
                i += 2;
            }
            return i;
        }

        private static boolean isName(int type) {
            return type != DelugeV1ApplicationParser.DELAY_UNIT && type != DelugeV1ApplicationParser.AT
                    && type != DelugeV1ApplicationParser.DOT_SYMBOL && type != Token.EOF;
        }

        private static int type(List<TerminalNode> t, int i) {
            return i < t.size() ? t.get(i).getSymbol().getType() : Token.EOF;
        }
    }

    private static void reportDelayWithoutDateField(LabelcontentContext labCon, List<TerminalNode> fieldPath,
                                                    List<Diagnostic> diagnostics, String key) {
        String unit = labCon.getStart().getText();
        String fieldName = fieldPath.get(fieldPath.size() - 1).getText();
        Token t = labCon.getStart();
        int line = t.getLine() - 1;
        int sc = t.getCharPositionInLine();
        Diagnostic d = new Diagnostic(
                new Range(new Position(line, sc), new Position(line, sc + labCon.getText().length())),
                "Schedule '" + key + "' = " + unit + " " + fieldName
                        + " has no date field; write '<dateField> " + unit + " " + fieldName + "'");
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.SCHEDULE_DELAY_WITHOUT_DATE_FIELD.code());
        diagnostics.add(d);
    }

    private static TerminalNode firstQuotedConstant(ParseTree root) {
        for (TerminalNode tn : flattenTerminals(root)) {
            if (tn.getSymbol().getType() == DelugeV1ApplicationParser.DOUBLE_QOUTE_CONSTANT) {
                return tn;
            }
        }
        return null;
    }

    private static void validateCustomStartLiteral(TerminalNode literal, List<Diagnostic> diagnostics) {
        String raw = literal.getText();
        String value = stripQuotes(raw);
        SimpleDateFormat fmt = new SimpleDateFormat(CUSTOM_START_FORMAT);
        fmt.setLenient(false);
        try {
            fmt.parse(value);
        } catch (ParseException ex) {
            diagnostics.add(diag(literal, raw.length(),
                    "Schedule 'start' literal '" + value
                            + "' is invalid. Expected format: " + CUSTOM_START_FORMAT,
                    DiagnosticsCodeRegistry.SCHEDULE_START_INVALID.code()));
        }
    }

    private static void validateMode(boolean customMode, AttributeRuleContext startAttr,
                                     AttributeRuleContext formAttr, FormSymbol formSymbol,
                                     List<Diagnostic> diagnostics) {
        if (customMode) {
            if (formAttr != null && formAttr.labCon != null) {
                Token t = formAttr.labCon.getStart();
                int line = t.getLine() - 1;
                int sc   = t.getCharPositionInLine();
                int ec   = sc + formAttr.labCon.getText().length();
                Diagnostic d = new Diagnostic(
                        new Range(new Position(line, sc), new Position(line, ec)),
                        "Schedule with constant 'start' is a custom schedule and must not declare 'form'");
                d.setSeverity(DiagnosticSeverity.Error);
                d.setCode(DiagnosticsCodeRegistry.SCHEDULE_FORM_DECLARATION_INVALID.code());
                diagnostics.add(d);
            }
            return;
        }

        if (startAttr != null && formAttr == null) {
            Token t = startAttr.labCon != null ? startAttr.labCon.getStart()
                                               : startAttr.getStart();
            int line = t.getLine() - 1;
            int sc   = t.getCharPositionInLine();
            int ec   = sc + (startAttr.labCon != null
                    ? startAttr.labCon.getText().length()
                    : startAttr.getText().length());
            Diagnostic d = new Diagnostic(
                    new Range(new Position(line, sc), new Position(line, ec)),
                    "Schedule with a field-based 'start' must declare a 'form' attribute");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.SCHEDULE_FORM_DECLARATION_INVALID.code());
            diagnostics.add(d);
        }

        if (formSymbol == null && formAttr != null) {

            return;
        }
    }

    private static void validateTimezone(AttributeRuleContext attr, List<Diagnostic> diagnostics) {
        String raw = attr.labCon.getText().trim();
        String value = stripQuotes(raw);
        if (value.isEmpty() || AVAILABLE_TIMEZONES.contains(value)) {
            return;
        }
        Token t = attr.labCon.getStart();
        int line = t.getLine() - 1;
        int sc   = t.getCharPositionInLine();
        int ec   = sc + raw.length();
        Diagnostic d = new Diagnostic(
                new Range(new Position(line, sc), new Position(line, ec)),
                "Invalid value for 'Time Zone': '" + value
                        + "' is not a Java TimeZone ID (e.g. UTC, Asia/Kolkata)");
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(DiagnosticsCodeRegistry.SCHEDULE_TIMEZONE_INVALID.code());
        diagnostics.add(d);
    }

    private static boolean isOnlyQuotedConstant(LabelcontentContext labCon) {
        boolean seenConstant = false;
        for (Token tok : flatten(labCon)) {
            int type = tok.getType();
            if (type == Token.EOF) {
                continue;
            }
            if (type == DelugeV1ApplicationParser.DOUBLE_QOUTE_CONSTANT) {
                if (seenConstant) {
                    return false;
                }
                seenConstant = true;
            } else {
                return false;
            }
        }
        return seenConstant;
    }

    private static void validateFieldReference(IdentifierPath fieldPath, FormSymbol formSymbol,
                                               List<Diagnostic> diagnostics, String key,
                                               FileContentsTracker fileContentsTracker,
                                               URI documentURI) {
        String wfFormName = formSymbol.getLinkName();
        String fieldName;
        TerminalNode fieldToken;

        if (fieldPath.parts.size() >= 2) {

            TerminalNode formTok = fieldPath.parts.get(0);
            String formPart = formTok.getText();
            String fieldPart = fieldPath.parts.get(1).getText();
            diagnostics.add(diag(formTok, (formPart + "." + fieldPart).length(),
                    "Schedule '" + key + "': use the bare field name '" + fieldPart
                            + "' instead of '" + formPart + "." + fieldPart + "'",
                    DiagnosticsCodeRegistry.SCHEDULE_FIELD_NOT_BARE.code()));
            return;
        } else {

            fieldToken = fieldPath.parts.get(0);
            fieldName = fieldToken.getText();
        }

        if (fileContentsTracker != null) {
            fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formSymbol.getLinkName(), fieldName);
        }
        FieldSymbol field = formSymbol.getField(fieldName);
        if (field == null) {
            if (!ExpressionValidator.isCreatorSystemField(fieldName)) {
                diagnostics.add(diag(fieldToken, fieldName.length(),
                        "Schedule '" + key + "' field '" + fieldName
                                + "' does not exist in form '" + wfFormName + "'",
                        DiagnosticsCodeRegistry.SCHEDULE_FIELD_NOT_IN_FORM.code()));
            }
            return;
        }
        String ft = field.getFieldType();
        if (ft != null && !"date".equalsIgnoreCase(ft)
                && !"datetime".equalsIgnoreCase(ft)) {

            Diagnostic d = diag(fieldToken, fieldName.length(),
                    "Schedule '" + key + "' field '" + fieldName
                            + "' should be a date or datetime field (got " + ft + ")",
                    DiagnosticsCodeRegistry.SCHEDULE_FIELD_NOT_DATE.code());
            d.setSeverity(DiagnosticSeverity.Warning);
            diagnostics.add(d);
        }
    }

    private static void validateTimeConstant(TerminalNode timeToken, List<Diagnostic> diagnostics) {
        String raw = timeToken.getText();
        String value = stripQuotes(raw);
        if (!TIME_PATTERN.matcher(value).matches()) {

            Diagnostic d = diag(timeToken, raw.length(),
                    "Schedule time '" + value + "' is invalid. Expected HH:mm:ss (00:00:00 – 23:59:59)",
                    DiagnosticsCodeRegistry.SCHEDULE_TIME_INVALID.code());
            d.setSeverity(DiagnosticSeverity.Warning);
            diagnostics.add(d);
        }
    }

    private static void validateFrequency(AttributeRuleContext attr, List<Diagnostic> diagnostics) {
        String value = attr.labCon.getText().trim();
        if (!VALID_FREQUENCIES.contains(value)) {
            int line = attr.labCon.getStart().getLine() - 1;
            int startCol = attr.labCon.getStart().getCharPositionInLine();
            int endCol = startCol + value.length();
            Diagnostic d = new Diagnostic(
                    new Range(new Position(line, startCol), new Position(line, endCol)),
                    "Unknown schedule frequency '" + value + "' runs once. Expected one of: "
                            + VALID_FREQUENCIES_MSG);

            d.setSeverity(DiagnosticSeverity.Warning);
            d.setCode(DiagnosticsCodeRegistry.SCHEDULE_FREQUENCY_INVALID.code());
            diagnostics.add(d);
        }
    }

    private static final class IdentifierPath {
        final List<TerminalNode> parts;
        IdentifierPath(List<TerminalNode> parts) { this.parts = parts; }
    }

    private static TerminalNode findTimeConstant(ParseTree root) {
        List<TerminalNode> terms = flattenTerminals(root);
        boolean seenAt = false;
        for (TerminalNode tn : terms) {
            int type = tn.getSymbol().getType();
            if (type == DelugeV1ApplicationParser.AT) {
                seenAt = true;
                continue;
            }
            if (seenAt && type == DelugeV1ApplicationParser.DOUBLE_QOUTE_CONSTANT) {
                return tn;
            }
        }
        return null;
    }

    private static List<Token> flatten(ParseTree root) {
        List<Token> tokens = new java.util.ArrayList<>();
        for (TerminalNode tn : flattenTerminals(root)) {
            tokens.add(tn.getSymbol());
        }
        return tokens;
    }

    private static List<TerminalNode> flattenTerminals(ParseTree root) {
        List<TerminalNode> terms = new java.util.ArrayList<>();
        flattenInto(root, terms);
        return terms;
    }

    private static void flattenInto(ParseTree node, List<TerminalNode> termsOut) {
        if (node == null) {
            return;
        }
        if (node instanceof TerminalNode) {
            termsOut.add((TerminalNode) node);
            return;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            flattenInto(node.getChild(i), termsOut);
        }
    }

    private static Diagnostic diag(TerminalNode tok, int length, String message, String code) {
        int line = tok.getSymbol().getLine() - 1;
        int startCol = tok.getSymbol().getCharPositionInLine();
        int endCol = startCol + length;
        Diagnostic d = new Diagnostic(
                new Range(new Position(line, startCol), new Position(line, endCol)),
                message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(code);
        return d;
    }

    private static String stripQuotes(String text) {
        if (text != null && text.length() >= 2
                && text.charAt(0) == '"' && text.charAt(text.length() - 1) == '"') {
            return text.substring(1, text.length() - 1);
        }
        return text != null ? text : "";
    }
}
