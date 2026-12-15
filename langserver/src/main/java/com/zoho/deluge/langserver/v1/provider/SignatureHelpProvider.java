package com.zoho.deluge.langserver.v1.provider;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import org.eclipse.lsp4j.MarkupContent;
import org.eclipse.lsp4j.MarkupKind;
import org.eclipse.lsp4j.ParameterInformation;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.SignatureHelp;
import org.eclipse.lsp4j.SignatureInformation;
import org.eclipse.lsp4j.jsonrpc.messages.Either;

import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.DelugeFunction;
import com.zoho.deluge.langserver.v1.compiler.DelugeFunctionArg;
import com.zoho.deluge.langserver.v1.compiler.DelugePackagedFunctionNode;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol;
import com.zoho.deluge.langserver.v1.provider.script.ScriptAnalysis;

public final class SignatureHelpProvider {

    private static final String THISAPP = "thisapp";

    private SignatureHelpProvider() {
    }

    public static SignatureHelp provide(ScriptAnalysis analysis, Position position) {
        Position local = analysis.block().toLocal(position);
        if (local == null) {
            return null;
        }
        String text = analysis.block().text();
        int offset = Math.min(analysis.offset(local), text.length());
        Call call = enclosingCall(text, offset);
        if (call == null || call.callee().isEmpty()) {
            return null;
        }
        SignatureInformation signature = resolve(analysis, call.callee());
        if (signature == null) {
            return null;
        }
        return new SignatureHelp(List.of(signature), 0, call.argument());
    }

    record Call(String callee, int argument) { }

    static Call enclosingCall(String text, int offset) {

        Deque<int[]> open = new ArrayDeque<>();
        char literal = 0;
        for (int i = 0; i < offset; i++) {
            char c = text.charAt(i);
            char next = i + 1 < text.length() ? text.charAt(i + 1) : 0;
            if (literal != 0) {
                if (c == '\\') {
                    i++;
                } else if (c == literal || c == '\n') {
                    literal = 0;
                }
            } else if (c == '"' || c == '\'') {
                literal = c;
            } else if (c == '/' && next == '/') {
                int eol = text.indexOf('\n', i);
                i = eol < 0 || eol >= offset ? offset : eol;
            } else if (c == '/' && next == '*') {
                int end = text.indexOf("*/", i + 2);
                i = end < 0 || end >= offset ? offset : end + 1;
            } else if (c == '(' || c == '[' || c == '{') {
                open.push(new int[]{i, 0, c});
            } else if ((c == ')' || c == ']' || c == '}') && !open.isEmpty()) {
                open.pop();
            } else if (c == ',' && !open.isEmpty()) {
                open.peek()[1]++;
            } else if (c == ';') {
                open.clear();
            }
        }
        if (literal != 0 || open.isEmpty() || open.peek()[2] != '(') {
            return null;
        }
        int paren = open.peek()[0];
        int end = paren;
        while (end > 0 && Character.isWhitespace(text.charAt(end - 1))) {
            end--;
        }
        int start = end;
        while (start > 0 && (Character.isLetterOrDigit(text.charAt(start - 1)) || text.charAt(start - 1) == '_'
                || text.charAt(start - 1) == '.')) {
            start--;
        }
        String callee = text.substring(start, end);

        if (callee.startsWith(".")) {
            callee = "?" + callee;
        }
        return new Call(callee, open.peek()[1]);
    }

    private static SignatureInformation resolve(ScriptAnalysis analysis, String callee) {
        String[] parts = callee.split("\\.");
        AppSymbolTable app = analysis.app();
        String name = parts[parts.length - 1];
        if (parts.length == 1) {
            UserFunctionSymbol fn = app != null ? app.getUserFunction(name) : null;
            return fn != null ? userSignature(fn) : builtInSignature(DelugeFunction.getStaticBuiltInFunction(name));
        }
        if (THISAPP.equalsIgnoreCase(parts[0])) {
            UserFunctionSymbol fn = app != null ? app.getUserFunction(callee.substring(parts[0].length() + 1)) : null;
            return fn != null ? userSignature(fn) : null;
        }
        DeclaredVariable variable = analysis.variable(parts[0]);
        if (variable == null && app != null && app.hasNamespace(parts[0])) {
            UserFunctionSymbol fn = app.getUserFunction(callee);
            if (fn != null) {
                return userSignature(fn);
            }
        }
        DelugePackagedFunctionNode root = DelugeFunction.getPackagedFunctionNode();
        if (variable == null && root.getName().equals(parts[0])) {
            DelugePackagedFunctionNode node = root;
            for (int i = 1; i < parts.length && node != null; i++) {
                node = node.getPackageFunctionNode(parts[i]);
            }
            return node != null ? builtInSignature(node.getDelugeFunction()) : null;
        }
        if (variable != null && parts.length == 2 && variable.getDatatype() != null) {
            DelugeFunction method = DelugeFunction.getBuiltInFunction(name, variable.getDatatype());
            if (method != null) {
                return builtInSignature(method);
            }
        }
        return builtInSignature(DelugeFunction.getBuiltInFunctionAnyType(name));
    }

    private static SignatureInformation userSignature(UserFunctionSymbol fn) {
        List<ParameterInformation> params = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (UserFunctionSymbol.FunctionParam p : fn.getParams()) {
            labels.add(p.toString());
            params.add(new ParameterInformation(p.toString()));
        }
        String label = fn.getLinkName() + "(" + String.join(", ", labels) + ")";
        SignatureInformation info = new SignatureInformation(label);
        info.setParameters(params);
        info.setDocumentation(Either.forRight(new MarkupContent(MarkupKind.MARKDOWN,
                "Returns `" + typeName(fn.getReturnType()) + "` — user function")));
        return info;
    }

    private static SignatureInformation builtInSignature(DelugeFunction fn) {
        if (fn == null) {
            return null;
        }
        List<ParameterInformation> params = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        if (fn.getArguments() != null) {
            for (DelugeFunctionArg arg : fn.getArguments()) {
                String label = (arg.getDataType() != null ? arg.getDataType() + " " : "") + arg.getName();
                labels.add(label);
                ParameterInformation param = new ParameterInformation(label);
                if (Boolean.FALSE.equals(arg.getMandatory())) {
                    param.setDocumentation("optional");
                }
                params.add(param);
            }
        }
        SignatureInformation info = new SignatureInformation(fn.getFunctionName() + "(" + String.join(", ", labels) + ")");
        info.setParameters(params);
        StringBuilder doc = new StringBuilder("Returns `").append(typeName(fn.getReturnType())).append('`');
        if (fn.getFunctionDescription() != null && !fn.getFunctionDescription().isBlank()) {
            doc.append("\n\n").append(fn.getFunctionDescription());
        }
        info.setDocumentation(Either.forRight(new MarkupContent(MarkupKind.MARKDOWN, doc.toString())));
        return info;
    }

    static String typeName(DataType type) {
        return type == null || type == DataType.NULL ? "void" : type.getValue();
    }
}
