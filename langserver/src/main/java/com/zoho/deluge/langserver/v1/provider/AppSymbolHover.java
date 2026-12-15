package com.zoho.deluge.langserver.v1.provider;

import java.util.List;

import org.eclipse.lsp4j.MarkupContent;
import org.eclipse.lsp4j.MarkupKind;
import org.eclipse.lsp4j.Position;

import com.zoho.deluge.langserver.document.TextPositions;
import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol;
import com.zoho.deluge.langserver.v1.provider.navigation.NameOccurrenceScanner;
import com.zoho.deluge.langserver.v1.provider.script.ScriptAnalysis;
import com.zoho.deluge.langserver.v1.provider.script.ScriptText;
import com.zoho.deluge.langserver.v1.validator.ExpressionValidator;

final class AppSymbolHover {

    private static final String INPUT = "input";
    private static final String THISAPP = "thisapp";

    private AppSymbolHover() {
    }

    static MarkupContent hover(ScriptAnalysis analysis, Position position) {
        AppSymbolTable app = analysis.app();
        Position local = analysis.block().toLocal(position);
        if (app == null || local == null) {
            return null;
        }
        String text = analysis.block().text();
        NameOccurrenceScanner.Word word = NameOccurrenceScanner.wordAt(text, local);
        if (word == null) {
            return null;
        }
        String name = word.name();
        List<String> qualifiers = word.qualifiers();
        int wordStart = TextPositions.getOffset(text, word.range().getStart());
        int wordEnd = TextPositions.getOffset(text, word.range().getEnd());
        boolean isCall = ScriptText.isCallAt(text, wordEnd);
        FormSymbol form = analysis.block().form();
        int chainStart = wordStart;
        for (String q : qualifiers) {
            chainStart -= q.length() + 1;
        }
        if (!isCall && form != null && ScriptText.inClientTask(text, chainStart)) {

            return qualifiers.isEmpty() ? fieldHover(form, name)
                    : qualifiers.size() == 1 ? subformColumnHover(app, form, qualifiers.get(0), name) : null;
        }

        if (qualifiers.isEmpty()) {
            if (isCall && app.getUserFunction(name) != null) {
                return function(app.getUserFunction(name));
            }
            String criteriaForm = ScriptText.criteriaOwner(text, TextPositions.getOffset(text, word.range().getStart()));
            FormSymbol owner = criteriaForm != null ? app.getForm(criteriaForm) : null;
            if (owner != null && fieldHover(owner, name) != null) {
                return fieldHover(owner, name);
            }
            if (analysis.variable(name) == null && app.getForm(name) != null) {
                return form(app.getForm(name));
            }
            return null;
        }
        String head = qualifiers.get(0);
        if (isCall) {
            String key = THISAPP.equalsIgnoreCase(head)
                    ? String.join(".", qualifiers.subList(1, qualifiers.size())) : String.join(".", qualifiers);
            UserFunctionSymbol fn = app.getUserFunction(key.isEmpty() ? name : key + "." + name);
            if (fn != null && (THISAPP.equalsIgnoreCase(head) || analysis.variable(head) == null)) {
                return function(fn);
            }
            return null;
        }
        if (qualifiers.size() == 1) {
            FormSymbol owner = null;
            if (INPUT.equalsIgnoreCase(head)) {
                owner = analysis.block().form();
            } else {
                DeclaredVariable variable = analysis.variable(head);
                owner = variable != null ? variable.getFetchedFormSymbol() : null;
            }
            if (owner != null) {
                return fieldHover(owner, name);
            }
        }
        return null;
    }

    private static MarkupContent function(UserFunctionSymbol fn) {
        StringBuilder params = new StringBuilder();
        for (UserFunctionSymbol.FunctionParam p : fn.getParams()) {
            params.append(params.length() > 0 ? ", " : "").append(p);
        }
        String path = fn.getSourceUri() != null ? fn.getSourceUri().getPath() : null;
        String file = path != null ? path.substring(path.lastIndexOf('/') + 1) : null;
        return markdown("```deluge\n" + SignatureHelpProvider.typeName(fn.getReturnType()) + " " + fn.getLinkName()
                + "(" + params + ")\n```\nUser function" + (file != null ? " · `" + file + "`" : ""));
    }

    private static MarkupContent subformColumnHover(AppSymbolTable app, FormSymbol form, String subform, String name) {
        FieldSymbol sub = form.getField(subform);
        if (sub == null) {
            return null;
        }
        if (sub.getInlineSubFormFields() != null) {
            for (FieldSymbol column : sub.getInlineSubFormFields().values()) {
                if (column.getLinkName().equalsIgnoreCase(name)) {
                    return field(form.getLinkName() + "." + sub.getLinkName(), column);
                }
            }
        }
        FormSymbol rowForm = sub.getLookupFormName() != null ? app.getForm(sub.getLookupFormName()) : null;
        FieldSymbol column = rowForm != null ? rowForm.getField(name) : null;
        return column != null ? field(form.getLinkName() + "." + sub.getLinkName(), column) : null;
    }

    private static MarkupContent fieldHover(FormSymbol form, String name) {
        FieldSymbol field = form.getField(name);
        if (field != null) {
            return field(form.getLinkName(), field);
        }
        if (!ExpressionValidator.isCreatorSystemField(name)) {
            return null;
        }
        String spelled = name;
        for (String s : ExpressionValidator.CREATOR_SYSTEM_FIELD_NAMES) {
            if (s.equalsIgnoreCase(name)) {
                spelled = s;
            }
        }
        return markdown("```deluge\n" + form.getLinkName() + "." + spelled + "\n```\n`"
                + ExpressionValidator.getSystemFieldDataType(name).getValue() + "` system field");
    }

    private static MarkupContent field(String owner, FieldSymbol field) {
        StringBuilder md = new StringBuilder("```deluge\n").append(owner).append('.')
                .append(field.getLinkName()).append("\n```\n");
        md.append('`').append(field.getFieldType()).append("` field");
        if (field.getDisplayName() != null && !field.getDisplayName().isBlank()) {
            md.append(" · \"").append(field.getDisplayName()).append('"');
        }
        if (field.getLookupFormName() != null) {
            md.append(" · lookup of `").append(field.getLookupFormName()).append('`');
        }
        return markdown(md.toString());
    }

    private static MarkupContent form(FormSymbol form) {
        StringBuilder md = new StringBuilder("```deluge\nform ").append(form.getLinkName()).append("\n```\n");
        if (form.getDisplayName() != null && !form.getDisplayName().isBlank()) {
            md.append('"').append(form.getDisplayName()).append("\" · ");
        }
        md.append(form.getFieldNames().size()).append(" fields");
        return markdown(md.toString());
    }

    private static MarkupContent markdown(String value) {
        return new MarkupContent(MarkupKind.MARKDOWN, value);
    }
}
