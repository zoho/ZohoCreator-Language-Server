package com.zoho.deluge.langserver.v1.provider;

import java.net.URI;

import com.zoho.deluge.langserver.document.DocumentStore;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.DeclarationParams;
import org.eclipse.lsp4j.Location;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CalendarViewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CharViewDisplayPropContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ChartViewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FetchFieldContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldAttrContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldDefContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormFieldsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormObjContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormPathContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ListGridSumViewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.LookupDefOptContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.LookupDisplayFormatContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.LookupDisplayOptSingleEleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.MyFetchEndlessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.NewreportContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ReportBasedOnContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ReportContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SortColumnContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SubformvalContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewColNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewColumnDefContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewColumnNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewDisplaydetailsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewGroupByContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewSortByContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewSortColumnContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.ParserGeneratorUtil;

public final class ApplicationDeclarationProvider {

    private static final Logger LOGGER =
            Logger.getLogger(ApplicationDeclarationProvider.class.getName());

    private ApplicationDeclarationProvider() {
        throw new IllegalStateException("Utility class");
    }

    public static List<Location> provideReportDeclaration(
            FileContentsTracker tracker, DeclarationParams params) {
        URI fileUri = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        String content = tracker.getContents(fileUri);
        if (content == null || content.isEmpty()) {
            return Collections.emptyList();
        }
        int line = params.getPosition().getLine();
        int col  = params.getPosition().getCharacter();
        try {
            ParserGeneratorUtil.ParsedApplication pa = ParserGeneratorUtil.parseApplication(content, DelugeV1ApplicationParser::report);
            return resolveReport((ReportContext) pa.tree, line, col, tracker, fileUri);
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "ApplicationDeclarationProvider: report parse error", ex);
        }
        return Collections.emptyList();
    }

    public static List<Location> provideNewReportDeclaration(
            FileContentsTracker tracker, DeclarationParams params) {
        URI fileUri = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        String content = tracker.getContents(fileUri);
        if (content == null || content.isEmpty()) {
            return Collections.emptyList();
        }
        int line = params.getPosition().getLine();
        int col  = params.getPosition().getCharacter();
        try {
            ParserGeneratorUtil.ParsedApplication pa = ParserGeneratorUtil.parseApplication(content, DelugeV1ApplicationParser::newreport);
            return resolveNewReport((NewreportContext) pa.tree, line, col, tracker, fileUri);
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "ApplicationDeclarationProvider: newreport parse error", ex);
        }
        return Collections.emptyList();
    }

    public static List<Location> provideViewDeclaration(
            FileContentsTracker tracker, DeclarationParams params) {
        URI fileUri = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        String content = tracker.getContents(fileUri);
        if (content == null || content.isEmpty()) {
            return Collections.emptyList();
        }
        int line = params.getPosition().getLine();
        int col  = params.getPosition().getCharacter();
        try {
            ParserGeneratorUtil.ParsedApplication pa = ParserGeneratorUtil.parseApplication(content, DelugeV1ApplicationParser::view);
            return resolveView((ViewContext) pa.tree, line, col, tracker, fileUri);
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "ApplicationDeclarationProvider: view parse error", ex);
        }
        return Collections.emptyList();
    }

    public static List<Location> provideFormDeclaration(
            FileContentsTracker tracker, DeclarationParams params) {
        URI fileUri = DocumentStore.parseDocumentUri(params.getTextDocument().getUri());
        String content = tracker.getContents(fileUri);
        if (content == null || content.isEmpty()) {
            return Collections.emptyList();
        }
        int line = params.getPosition().getLine();
        int col  = params.getPosition().getCharacter();
        try {
            ParserGeneratorUtil.ParsedApplication pa = ParserGeneratorUtil.parseApplication(
                    content, DelugeV1ApplicationParser::form);
            return resolveForm((FormContext) pa.tree, line, col, tracker, fileUri);
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "ApplicationDeclarationProvider: form parse error", ex);
        }
        return Collections.emptyList();
    }

    private static List<Location> resolveForm(
            FormContext ctx, int line, int col,
            FileContentsTracker tracker, URI fileUri) {
        if (ctx == null || ctx.col == null) {
            return Collections.emptyList();
        }
        for (FormFieldsContext cols : ctx.col) {
            for (FieldDefContext fieldDef : cols.fld) {
                List<Location> result = resolveFieldDefLookup(fieldDef, line, col, tracker, fileUri);
                if (!result.isEmpty()) {
                    return result;
                }
            }
        }
        return Collections.emptyList();
    }

    private static List<Location> resolveFieldDefLookup(
            FieldDefContext fieldDef, int line, int col,
            FileContentsTracker tracker, URI fileUri) {
        String lookupRefFormName = null;
        for (FieldAttrContext fieldAttr : fieldDef.fieldAttr()) {

            if (fieldAttr.subformval() != null) {
                SubformvalContext subformval = fieldAttr.subformval();
                LookupDefOptContext lookupDefOpt = subformval.lookupDefOpt();
                if (lookupDefOpt != null) {
                    List<Location> result = resolveLookupDefOpt(lookupDefOpt, line, col, tracker, fileUri);
                    if (!result.isEmpty()) {
                        return result;
                    }

                    if (lookupRefFormName == null) {
                        lookupRefFormName = extractRefFormName(lookupDefOpt);
                    }
                }
            }

            if (fieldAttr.lookupDisplayFormat() != null && lookupRefFormName != null) {
                List<Location> result = resolveLookupDisplayFormat(
                        fieldAttr.lookupDisplayFormat(), lookupRefFormName, line, col, tracker, fileUri);
                if (!result.isEmpty()) {
                    return result;
                }
            }
        }
        return Collections.emptyList();
    }

    private static List<Location> resolveLookupDefOpt(
            LookupDefOptContext ctx, int line, int col,
            FileContentsTracker tracker, URI fileUri) {

        MyFetchEndlessContext mfe = ctx.myFetchEndless();
        if (mfe != null) {

            int memberCount = mfe.memberIdentifier().size();
            if (memberCount == 1) {

                IdentifierContext formId = mfe.identifier();
                ParserRuleContext fieldId = mfe.memberIdentifier().get(0);
                if (isAtToken(formId.getStart(), line, col)) {
                    return resolveFormDeclaration(formId.getText(), tracker, fileUri);
                }
                if (isAtToken(fieldId.getStart(), line, col)) {
                    return resolveFieldDeclaration(formId.getText(), fieldId.getText(), tracker, fileUri);
                }
            } else if (memberCount == 2) {

                ParserRuleContext formId  = mfe.memberIdentifier().get(0);
                ParserRuleContext fieldId = mfe.memberIdentifier().get(1);
                if (isAtToken(formId.getStart(), line, col)) {
                    return resolveFormDeclaration(formId.getText(), tracker, fileUri);
                }
                if (isAtToken(fieldId.getStart(), line, col)) {
                    return resolveFieldDeclaration(formId.getText(), fieldId.getText(), tracker, fileUri);
                }
            }
            return Collections.emptyList();
        }

        FormObjContext formObj = ctx.formObj();
        if (formObj != null && formObj.formPath() != null) {
            List<IdentifierContext> formPathIds = formObj.formPath().identifier();
            List<IdentifierContext> identifiers = ctx.identifier();

            if (formPathIds.isEmpty()) {
                return Collections.emptyList();
            }

            String formLinkName = formPathIds.get(0).getText();
            String fieldLinkName = null;

            if (formPathIds.size() > 1) {

                fieldLinkName = formPathIds.get(formPathIds.size() - 1).getText();
            } else if (identifiers != null && !identifiers.isEmpty()) {
                if (identifiers.size() == 1) {
                    fieldLinkName = identifiers.get(0).getText();
                } else if (identifiers.size() >= 2) {
                    fieldLinkName = identifiers.get(1).getText();
                }
            }

            IdentifierContext formCtx = formPathIds.get(0);
            if (isAtToken(formCtx.getStart(), line, col)) {
                return resolveFormDeclaration(formLinkName, tracker, fileUri);
            }

            if (formPathIds.size() > 1) {
                IdentifierContext fieldCtx = formPathIds.get(formPathIds.size() - 1);
                if (isAtToken(fieldCtx.getStart(), line, col)) {
                    return resolveFieldDeclaration(formLinkName, fieldCtx.getText(), tracker, fileUri);
                }
            }

            if (identifiers != null) {
                for (IdentifierContext id : identifiers) {
                    if (isAtToken(id.getStart(), line, col) && fieldLinkName != null) {
                        return resolveFieldDeclaration(formLinkName, id.getText(), tracker, fileUri);
                    }
                }
            }
        }
        return Collections.emptyList();
    }

    private static List<Location> resolveLookupDisplayFormat(
            LookupDisplayFormatContext ctx, String refFormName,
            int line, int col,
            FileContentsTracker tracker, URI fileUri) {
        if (ctx.dispOpt == null) {
            return Collections.emptyList();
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
            if (isAtToken(fieldCtx.getStart(), line, col)) {
                return resolveFieldDeclaration(refFormName, fieldCtx.getText(), tracker, fileUri);
            }
        }
        return Collections.emptyList();
    }

    private static String extractRefFormName(LookupDefOptContext ctx) {
        MyFetchEndlessContext mfe = ctx.myFetchEndless();
        if (mfe != null) {

            int memberCount = mfe.memberIdentifier().size();
            if (memberCount == 1) {
                return mfe.identifier().getText();
            } else if (memberCount == 2) {
                return mfe.memberIdentifier().get(0).getText();
            }
            return null;
        }
        FormObjContext formObj = ctx.formObj();
        if (formObj != null && formObj.formPath() != null
                && !formObj.formPath().identifier().isEmpty()) {
            return formObj.formPath().identifier().get(0).getText();
        }
        return null;
    }

    private static List<Location> resolveReport(
            ReportContext ctx, int line, int col,
            FileContentsTracker tracker, URI fileUri) {

        for (ReportBasedOnContext basedOn : ctx.reportBasedOn()) {
            IdentifierContext id = basedOn.identifier();
            if (id != null && isAtToken(id.getStart(), line, col)) {
                return resolveFormDeclaration(id.getText(), tracker, fileUri);
            }
        }
        return Collections.emptyList();
    }

    private static List<Location> resolveNewReport(
            NewreportContext ctx, int line, int col,
            FileContentsTracker tracker, URI fileUri) {

        if (ctx.formnme != null && isAtContext(ctx.formnme, line, col)) {
            return resolveFormDeclaration(stripQuotes(ctx.formnme.getText()), tracker, fileUri);
        }

        if (ctx.viewLinkname != null && isAtContext(ctx.viewLinkname, line, col)) {
            return resolveFormDeclaration(stripQuotes(ctx.viewLinkname.getText()), tracker, fileUri);
        }

        String baseForm = ctx.formnme != null ? stripQuotes(ctx.formnme.getText()) : null;

        for (ViewColumnDefContext colDef : ctx.coldef) {
            ViewColumnNameContext colName = colDef.colName;
            if (colName == null) {
                continue;
            }
            List<ViewColNameContext> parts = colName.viewColName();
            if (parts.size() == 1) {

                ViewColNameContext part = parts.get(0);
                if (isAtContext(part, line, col)) {
                    String fieldName = colNameText(part);
                    return resolveFieldDeclaration(baseForm, fieldName, tracker, fileUri);
                }
            } else if (parts.size() >= 2) {

                ViewColNameContext first  = parts.get(0);
                ViewColNameContext second = parts.get(1);
                if (isAtContext(first, line, col)) {

                    return resolveFormDeclaration(colNameText(first), tracker, fileUri);
                }
                if (isAtContext(second, line, col)) {

                    String refForm = colNameText(first);
                    String fieldName = colNameText(second);
                    List<Location> result = resolveFieldDeclaration(refForm, fieldName, tracker, fileUri);
                    if (!result.isEmpty()) {
                        return result;
                    }

                    return resolveFieldDeclaration(baseForm, fieldName, tracker, fileUri);
                }
            }
        }
        return Collections.emptyList();
    }

    private static List<Location> resolveView(
            ViewContext ctx, int line, int col,
            FileContentsTracker tracker, URI fileUri) {
        if (ctx.listGridSumView() != null) {
            return resolveListGridSumView(ctx.listGridSumView(), line, col, tracker, fileUri);
        }
        if (ctx.calendarView() != null) {
            return resolveCalendarView(ctx.calendarView(), line, col, tracker, fileUri);
        }
        if (ctx.chartView() != null) {
            return resolveChartView(ctx.chartView(), line, col, tracker, fileUri);
        }
        return Collections.emptyList();
    }

    private static List<Location> resolveListGridSumView(
            ListGridSumViewContext ctx, int line, int col,
            FileContentsTracker tracker, URI fileUri) {
        String baseForm = resolveFormNameFromDispDet(ctx.dispDet);
        List<Location> result = resolveViewDisplayDetails(ctx.dispDet, baseForm, line, col, tracker, fileUri);
        if (!result.isEmpty()) {
            return result;
        }
        result = resolveSortByColumns(ctx.srtBy, baseForm, line, col, tracker, fileUri);
        if (!result.isEmpty()) {
            return result;
        }
        return resolveGroupByColumns(ctx.grpBy, baseForm, line, col, tracker, fileUri);
    }

    private static List<Location> resolveCalendarView(
            CalendarViewContext ctx, int line, int col,
            FileContentsTracker tracker, URI fileUri) {
        String baseForm = resolveFormNameFromDispDet(ctx.dispDet);
        List<Location> result = resolveViewDisplayDetails(ctx.dispDet, baseForm, line, col, tracker, fileUri);
        if (!result.isEmpty()) {
            return result;
        }
        result = resolveSortByColumns(ctx.srtBy, baseForm, line, col, tracker, fileUri);
        if (!result.isEmpty()) {
            return result;
        }
        return resolveGroupByColumns(ctx.grpBy, baseForm, line, col, tracker, fileUri);
    }

    private static List<Location> resolveChartView(
            ChartViewContext ctx, int line, int col,
            FileContentsTracker tracker, URI fileUri) {
        CharViewDisplayPropContext prop = ctx.prop;
        if (prop == null || prop.nme == null) {
            return Collections.emptyList();
        }
        FormPathContext fp = prop.nme.formPath();
        if (fp == null) {
            return Collections.emptyList();
        }
        List<IdentifierContext> ids = fp.identifier();
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        IdentifierContext formCtx = ids.get(ids.size() - 1);
        if (isAtToken(formCtx.getStart(), line, col)) {
            return resolveFormDeclaration(formCtx.getText(), tracker, fileUri);
        }
        return Collections.emptyList();
    }

    private static String resolveFormNameFromDispDet(ViewDisplaydetailsContext dispDet) {
        if (dispDet == null || dispDet.nme == null) {
            return null;
        }
        FormPathContext fp = dispDet.nme.formPath();
        if (fp == null) {
            return null;
        }
        List<IdentifierContext> ids = fp.identifier();
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        return ids.get(ids.size() - 1).getText();
    }

    private static List<Location> resolveViewDisplayDetails(
            ViewDisplaydetailsContext dispDet, String baseForm,
            int line, int col,
            FileContentsTracker tracker, URI fileUri) {
        if (dispDet == null) {
            return Collections.emptyList();
        }

        if (dispDet.nme != null) {
            FormPathContext fp = dispDet.nme.formPath();
            if (fp != null) {
                List<IdentifierContext> ids = fp.identifier();
                if (ids != null && !ids.isEmpty()) {
                    IdentifierContext formCtx = ids.get(ids.size() - 1);
                    if (isAtToken(formCtx.getStart(), line, col)) {
                        return resolveFormDeclaration(formCtx.getText(), tracker, fileUri);
                    }
                }
            }
        }

        for (ViewColumnDefContext colDef : dispDet.viewColumnDef()) {
            ViewColumnNameContext colName = colDef.colName;
            if (colName == null) {
                continue;
            }
            List<ViewColNameContext> parts = colName.viewColName();
            if (parts.size() == 1) {
                ViewColNameContext part = parts.get(0);
                if (isAtContext(part, line, col)) {
                    return resolveFieldDeclaration(baseForm, colNameText(part), tracker, fileUri);
                }
            } else if (parts.size() >= 2) {
                ViewColNameContext first  = parts.get(0);
                ViewColNameContext second = parts.get(1);
                if (isAtContext(first, line, col)) {
                    return resolveFormDeclaration(colNameText(first), tracker, fileUri);
                }
                if (isAtContext(second, line, col)) {
                    String refForm = colNameText(first);
                    String fieldName = colNameText(second);
                    List<Location> result = resolveFieldDeclaration(refForm, fieldName, tracker, fileUri);
                    if (!result.isEmpty()) {
                        return result;
                    }
                    return resolveFieldDeclaration(baseForm, fieldName, tracker, fileUri);
                }
            }
        }
        return Collections.emptyList();
    }

    private static List<Location> resolveSortByColumns(
            ViewSortByContext sortBy, String baseForm,
            int line, int col,
            FileContentsTracker tracker, URI fileUri) {
        if (sortBy == null) {
            return Collections.emptyList();
        }
        for (ViewSortColumnContext sc : sortBy.lst) {
            List<Location> result = resolveSortColumn(sc.col, baseForm, line, col, tracker, fileUri);
            if (!result.isEmpty()) {
                return result;
            }
        }
        return Collections.emptyList();
    }

    private static List<Location> resolveGroupByColumns(
            ViewGroupByContext groupBy, String baseForm,
            int line, int col,
            FileContentsTracker tracker, URI fileUri) {
        if (groupBy == null) {
            return Collections.emptyList();
        }
        for (ViewSortColumnContext sc : groupBy.srtCol) {
            List<Location> result = resolveSortColumn(sc.col, baseForm, line, col, tracker, fileUri);
            if (!result.isEmpty()) {
                return result;
            }
        }
        return Collections.emptyList();
    }

    private static List<Location> resolveSortColumn(
            SortColumnContext col, String baseForm,
            int line, int colPos,
            FileContentsTracker tracker, URI fileUri) {
        if (col == null) {
            return Collections.emptyList();
        }
        if (col.identifier() != null) {
            IdentifierContext id = col.identifier();
            if (isAtToken(id.getStart(), line, colPos)) {
                return resolveFieldDeclaration(baseForm, id.getText(), tracker, fileUri);
            }
        } else if (col.fetchField() != null) {
            FetchFieldContext ff = col.fetchField();
            List<IdentifierContext> ids = ff.identifier();
            if (ids == null || ids.size() < 2) {
                return Collections.emptyList();
            }
            IdentifierContext first  = ids.get(0);
            IdentifierContext second = ids.get(1);
            if (isAtToken(first.getStart(), line, colPos)) {
                return resolveFieldDeclaration(baseForm, first.getText(), tracker, fileUri);
            }
            if (isAtToken(second.getStart(), line, colPos)) {
                List<Location> result = resolveFieldDeclaration(first.getText(), second.getText(), tracker, fileUri);
                if (!result.isEmpty()) {
                    return result;
                }
                return resolveFieldDeclaration(baseForm, second.getText(), tracker, fileUri);
            }
        }
        return Collections.emptyList();
    }

    private static List<Location> resolveFormDeclaration(
            String formName, FileContentsTracker tracker, URI fileUri) {
        if (formName == null || formName.isEmpty()) {
            return Collections.emptyList();
        }
        WorkspaceSymbolTable symbolTable = tracker.getSymbolTable();
        AppSymbolTable appTable = symbolTable.getAppForDocument(fileUri);
        if (appTable == null) {
            return Collections.emptyList();
        }
        FormSymbol form = appTable.getForm(formName);
        if (form == null) {
            return Collections.emptyList();
        }
        Range range = form.getDeclarationRange();
        if (range == null) {
            range = new Range(new Position(0, 0), new Position(0, 0));
        }
        return Collections.singletonList(new Location(form.getSourceUri().toString(), range));
    }

    private static List<Location> resolveFieldDeclaration(
            String formName, String fieldName,
            FileContentsTracker tracker, URI fileUri) {
        if (formName == null || fieldName == null || formName.isEmpty() || fieldName.isEmpty()) {
            return Collections.emptyList();
        }
        WorkspaceSymbolTable symbolTable = tracker.getSymbolTable();
        AppSymbolTable appTable = symbolTable.getAppForDocument(fileUri);
        if (appTable == null) {
            return Collections.emptyList();
        }
        FormSymbol form = appTable.getForm(formName);
        if (form == null) {
            return Collections.emptyList();
        }
        FieldSymbol field = form.getField(fieldName);
        if (field == null || field.getDeclarationRange() == null) {
            return Collections.emptyList();
        }
        return Collections.singletonList(
                new Location(form.getSourceUri().toString(), field.getDeclarationRange()));
    }

    private static boolean isAtToken(Token token, int line, int col) {
        if (token == null) {
            return false;
        }
        int tokenLine  = token.getLine() - 1;
        int tokenStart = token.getCharPositionInLine();
        int tokenEnd   = tokenStart + token.getText().length();
        return tokenLine == line && col >= tokenStart && col <= tokenEnd;
    }

    private static boolean isAtContext(ParserRuleContext ctx, int line, int col) {
        if (ctx == null || ctx.getStart() == null) {
            return false;
        }
        Token start = ctx.getStart();
        Token stop  = ctx.getStop() != null ? ctx.getStop() : start;
        int startLine = start.getLine() - 1;
        int stopLine  = stop.getLine() - 1;
        if (line < startLine || line > stopLine) {
            return false;
        }
        int startCol = start.getCharPositionInLine();
        int stopCol  = stop.getCharPositionInLine() + stop.getText().length();
        return col >= startCol && col <= stopCol;
    }

    private static String colNameText(ViewColNameContext ctx) {
        if (ctx == null) {
            return null;
        }
        if (ctx.identifier() != null) {
            return ctx.identifier().getText();
        }
        if (ctx.DOUBLE_QOUTE_CONSTANT() != null) {
            return stripQuotes(ctx.DOUBLE_QOUTE_CONSTANT().getText());
        }
        return ctx.getText();
    }

    private static String stripQuotes(String text) {
        if (text != null && text.length() >= 2
                && text.charAt(0) == '"' && text.charAt(text.length() - 1) == '"') {
            return text.substring(1, text.length() - 1);
        }
        return text != null ? text : "";
    }
}
