package com.zoho.deluge.langserver.v1.provider;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

import org.eclipse.lsp4j.CompletionItem;
import org.eclipse.lsp4j.CompletionItemKind;
import org.eclipse.lsp4j.InsertTextFormat;

import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol;
import com.zoho.deluge.langserver.v1.provider.script.ScriptAnalysis;
import com.zoho.deluge.langserver.v1.provider.script.ScriptText;
import com.zoho.deluge.langserver.v1.validator.ExpressionValidator;

final class AppSymbolCompletion {

    private static final String INPUT = "input";
    private static final String THISAPP = "thisapp";

    private AppSymbolCompletion() {
    }

    static void addFormNames(ScriptAnalysis analysis, String prefix, List<CompletionItem> out) {
        AppSymbolTable app = analysis.app();
        if (app == null) {
            return;
        }
        for (FormSymbol form : app.getForms().values()) {
            if (startsWith(form.getLinkName(), prefix)) {
                CompletionItem item = new CompletionItem(form.getLinkName());
                item.setKind(CompletionItemKind.Class);
                item.setDetail(form.getDisplayName() != null ? "form " + form.getDisplayName() : "form");
                out.add(item);
            }
        }
    }

    static void addCriteriaFields(ScriptAnalysis analysis, int offset, List<CompletionItem> out) {
        AppSymbolTable app = analysis.app();
        String text = analysis.block().text();
        String owner = app != null ? ScriptText.criteriaOwner(text, offset) : null;
        if (owner == null) {
            return;
        }
        String prefix = ScriptText.prefixAt(text, offset);
        int start = offset - prefix.length();
        if (start > 0 && text.charAt(start - 1) == '.') {
            return;
        }
        addFields(app.getForm(owner), prefix, out);
    }

    static void addClientTaskFields(ScriptAnalysis analysis, int offset, List<CompletionItem> out) {
        String text = analysis.block().text();
        FormSymbol form = analysis.block().form();
        if (form == null || !ScriptText.inClientTask(text, offset)) {
            return;
        }
        String prefix = ScriptText.prefixAt(text, offset);
        int start = offset - prefix.length();
        if (start > 0 && text.charAt(start - 1) == '.') {
            return;
        }
        addFields(form, prefix, false, out);
    }

    static void addMembers(ScriptAnalysis analysis, String chain, String prefix, List<CompletionItem> out) {
        String[] parts = chain.split("\\.");
        AppSymbolTable app = analysis.app();
        if (parts.length == 1) {
            String head = parts[0];
            if (INPUT.equalsIgnoreCase(head)) {
                addFields(analysis.block().form(), prefix, out);
                addVariables(analysis.functionParameters().keySet(), prefix, out);
                addVariables(analysis.block().pageParameters().keySet(), prefix, out);
            } else if (THISAPP.equalsIgnoreCase(head)) {
                addFunctions(app, null, prefix, out);
            } else {
                DeclaredVariable variable = analysis.variable(head);
                if (variable != null) {
                    addFields(variable.getFetchedFormSymbol(), prefix, out);
                } else if (app != null && app.hasNamespace(head)) {
                    addFunctions(app, head, prefix, out);
                }
            }
        } else if (parts.length == 2 && THISAPP.equalsIgnoreCase(parts[0])) {
            addFunctions(app, parts[1], prefix, out);
        }
    }

    private static void addFields(FormSymbol form, String prefix, List<CompletionItem> out) {
        addFields(form, prefix, true, out);
    }

    private static void addFields(FormSymbol form, String prefix, boolean systemFields, List<CompletionItem> out) {
        if (form == null) {
            return;
        }
        for (FieldSymbol field : form.getFields().values()) {
            if (startsWith(field.getLinkName(), prefix)) {
                CompletionItem item = new CompletionItem(field.getLinkName());
                item.setKind(CompletionItemKind.Field);
                item.setDetail(field.getFieldType());
                if (field.getDisplayName() != null) {
                    item.setDocumentation(field.getDisplayName());
                }
                out.add(item);
            }
        }
        for (String name : systemFields ? ExpressionValidator.CREATOR_SYSTEM_FIELD_NAMES : List.<String>of()) {
            if (startsWith(name, prefix) && !form.hasField(name)) {
                CompletionItem item = new CompletionItem(name);
                item.setKind(CompletionItemKind.Field);
                item.setDetail("system field · " + ExpressionValidator.getSystemFieldDataType(name).getValue());
                item.setSortText("~" + name);
                out.add(item);
            }
        }
    }

    private static void addVariables(Iterable<String> names, String prefix, List<CompletionItem> out) {
        for (String name : names) {
            if (startsWith(name, prefix)) {
                CompletionItem item = new CompletionItem(name);
                item.setKind(CompletionItemKind.Variable);
                out.add(item);
            }
        }
    }

    private static void addFunctions(AppSymbolTable app, String namespace, String prefix, List<CompletionItem> out) {
        if (app == null) {
            return;
        }
        Map<String, String> namespaces = new LinkedHashMap<>();
        for (UserFunctionSymbol fn : app.getUserFunctions().values()) {
            String linkName = fn.getLinkName();
            int dot = linkName.lastIndexOf('.');
            String ns = dot > 0 ? linkName.substring(0, dot) : null;
            String leaf = linkName.substring(dot + 1);
            if (namespace == null && ns != null) {
                String first = ns.contains(".") ? ns.substring(0, ns.indexOf('.')) : ns;
                namespaces.putIfAbsent(first.toLowerCase(), first);
                continue;
            }
            if ((namespace == null ? ns == null : namespace.equalsIgnoreCase(ns)) && startsWith(leaf, prefix)) {
                out.add(functionItem(fn, leaf));
            }
        }
        for (String ns : namespaces.values()) {
            if (startsWith(ns, prefix)) {
                CompletionItem item = new CompletionItem(ns);
                item.setKind(CompletionItemKind.Module);
                item.setDetail("namespace");
                out.add(item);
            }
        }
    }

    private static CompletionItem functionItem(UserFunctionSymbol fn, String leaf) {
        StringJoiner signature = new StringJoiner(", ");
        StringJoiner snippet = new StringJoiner(", ");
        int index = 1;
        for (UserFunctionSymbol.FunctionParam param : fn.getParams()) {
            signature.add(param.toString());
            snippet.add("${" + index++ + ":" + param.getName() + "}");
        }
        CompletionItem item = new CompletionItem(leaf);
        item.setKind(CompletionItemKind.Function);
        DataType returnType = fn.getReturnType();

        String returns = returnType != null && returnType != DataType.NULL ? returnType.getValue() : "void";
        item.setDetail(returns + " " + fn.getLinkName() + "(" + signature + ")");
        item.setInsertText(leaf + "(" + snippet + ")");
        item.setInsertTextFormat(InsertTextFormat.Snippet);
        return item;
    }

    private static boolean startsWith(String name, String prefix) {
        return name != null && name.regionMatches(true, 0, prefix, 0, prefix.length());
    }
}
