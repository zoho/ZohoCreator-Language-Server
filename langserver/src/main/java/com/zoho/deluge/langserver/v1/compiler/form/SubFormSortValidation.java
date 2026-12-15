package com.zoho.deluge.langserver.v1.compiler.form;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.antlr.v4.runtime.ParserRuleContext;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SortColumnContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewSortByContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewSortColumnContext;

public final class SubFormSortValidation {

    private SubFormSortValidation() {
        throw new IllegalStateException("Utility class");
    }

    private static final Set<String> EXCLUDED_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "textarea", "list", "multiselect", "checkboxes", "grid", "section",
            "upload file", "uploadfile", "upload", "image", "audio", "video", "url",
            "plaintext", "signature", "richtext"
    )));

    private static final Set<String> COORDINATE_SUBFIELDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "latitude", "longitude"
    )));

    public static void validate(ViewSortByContext sortBy, String refFormName, String gridLink,
                                FileContentsTracker fileContentsTracker, URI documentURI,
                                List<Diagnostic> diagnostics) {
        if (sortBy == null || fileContentsTracker == null || fileContentsTracker.getSymbolTable() == null) {
            return;
        }
        AppSymbolTable appTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        Map<String, FieldSymbol> rowFields = null;
        FormSymbol refForm = null;
        if (refFormName != null) {
            refForm = appTable != null ? appTable.getForm(refFormName) : null;
        } else if (gridLink != null) {
            FormSymbol form = fileContentsTracker.getSymbolTable().getFormByUri(documentURI);
            FieldSymbol grid = form != null ? form.getField(gridLink) : null;
            rowFields = grid != null ? grid.getInlineSubFormFields() : null;
        }
        if (refForm == null && rowFields == null) {
            return;
        }
        for (ViewSortColumnContext col : sortBy.viewSortColumn()) {
            SortColumnContext sortCol = col.col;
            if (sortCol == null) {
                continue;
            }
            if (sortCol.identifier() != null) {
                String name = sortCol.identifier().getText();
                FieldSymbol field = field(refForm, rowFields, name);
                if (field != null && isExcluded(field)) {
                    diagnostics.add(diagnostic(sortCol, "Subform field sorting cannot be based on '" + name + "'",
                            DiagnosticsCodeRegistry.SUBFORM_SORT_FIELD_UNSUPPORTED.code()));
                } else if (field != null && field.isEncryptedField()) {
                    diagnostics.add(encryptedDiagnostic(sortCol));
                }
            } else if (sortCol.fetchField() != null && sortCol.fetchField().identifier().size() == 2) {
                List<IdentifierContext> ids = sortCol.fetchField().identifier();
                String name = ids.get(0).getText();
                String sub = ids.get(1).getText();
                FieldSymbol field = field(refForm, rowFields, name);
                if (field == null) {
                    continue;
                }
                if (isExcluded(field)) {
                    diagnostics.add(diagnostic(sortCol, "Subform field sorting cannot be based on '" + name + "'",
                            DiagnosticsCodeRegistry.SUBFORM_SORT_FIELD_UNSUPPORTED.code()));
                } else if (field.isEncryptedField()) {
                    diagnostics.add(encryptedDiagnostic(sortCol));
                } else if ("address".equals(field.getFieldType()) && COORDINATE_SUBFIELDS.contains(sub)) {
                    diagnostics.add(diagnostic(sortCol, "Sorting by geo coordinates is not supported",
                            DiagnosticsCodeRegistry.SUBFORM_SORT_COORDINATE_UNSUPPORTED.code()));
                } else if (field.isCompositeField()) {
                    if (field.getCompositeSubFields().stream().noneMatch(sub::equalsIgnoreCase)) {
                        diagnostics.add(diagnostic(sortCol, "Subfield '" + sub + "' of composite field '" + name
                                + "' does not exist in this form",
                                DiagnosticsCodeRegistry.SUBFORM_SORT_SUBFIELD_NOT_EXIST.code()));
                    }
                } else if (!field.isLookup() && !field.isUsersField() && !field.isSubFormField()) {

                    diagnostics.add(diagnostic(sortCol, "'" + name + "' is neither a lookup nor a composite field; '"
                            + name + "." + sub + "' cannot be used to sort the subform",
                            DiagnosticsCodeRegistry.SUBFORM_SORT_SUBFIELD_NOT_EXIST.code()));
                } else if (field.isLookup() && field.getLookupFormName() != null && appTable != null) {
                    FormSymbol target = appTable.getForm(field.getLookupFormName());
                    FieldSymbol targetField = target != null ? target.getField(sub) : null;
                    if (targetField != null && (isExcluded(targetField) || targetField.isLookup()
                            || "address".equals(targetField.getFieldType())
                            || "name".equals(targetField.getFieldType()))) {
                        diagnostics.add(diagnostic(sortCol, "Subform field sorting cannot be based on '"
                                + name + "." + sub + "'",
                                DiagnosticsCodeRegistry.SUBFORM_SORT_FIELD_UNSUPPORTED.code()));
                    } else if (targetField != null && targetField.isEncryptedField()) {
                        diagnostics.add(encryptedDiagnostic(sortCol));
                    }
                }
            }
        }
    }

    private static FieldSymbol field(FormSymbol refForm, Map<String, FieldSymbol> rowFields, String name) {
        if (refForm != null) {
            return refForm.getField(name);
        }
        return rowFields.get(name);
    }

    private static boolean isExcluded(FieldSymbol field) {
        String type = field.getFieldType();
        return (type != null && EXCLUDED_TYPES.contains(type))
                || field.isNotesField()
                || field.isUsersField()
                || field.isNewMultiLineFormula()
                || (field.isBarcodeField() && field.isTextDisplay());
    }

    private static Diagnostic encryptedDiagnostic(ParserRuleContext ctx) {
        return diagnostic(ctx, "Encrypted fields cannot be used to sort subform fields",
                DiagnosticsCodeRegistry.SUBFORM_SORT_ENCRYPTED_FIELD.code());
    }

    private static Diagnostic diagnostic(ParserRuleContext ctx, String message, String code) {
        int sl = ctx.getStart().getLine() - 1;
        int si = ctx.getStart().getCharPositionInLine();
        int ei = ctx.getStop() != null && ctx.getStop().getLine() == ctx.getStart().getLine()
                ? ctx.getStop().getCharPositionInLine() + ctx.getStop().getText().length()
                : si + ctx.getStart().getText().length();
        Diagnostic d = new Diagnostic(new Range(new Position(sl, si), new Position(sl, ei)), message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(code);
        return d;
    }
}
