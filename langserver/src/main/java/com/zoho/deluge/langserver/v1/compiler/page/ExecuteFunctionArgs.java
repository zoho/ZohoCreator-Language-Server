package com.zoho.deluge.langserver.v1.compiler.page;

import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ExecuteFunctionArgs {

    private static final Pattern GROUP = Pattern.compile("\\[.*?]|\\{.*?}");

    private ExecuteFunctionArgs() {}

    public static List<String> errors(AppSymbolTable appSymbolTable, String functionName, String parameters) {
        if (appSymbolTable == null || functionName == null || parameters == null) {
            return Collections.emptyList();
        }
        String name = functionName.trim();
        UserFunctionSymbol fn = appSymbolTable.getUserFunction(name);
        String[] parts = name.split("\\.", 2);
        if (fn == null && parts.length == 2) {
            fn = appSymbolTable.getUserFunction(parts[1]);
        }
        if (fn == null || fn.getParams().isEmpty()) {
            return Collections.emptyList();
        }
        List<String> types = new ArrayList<>();
        for (UserFunctionSymbol.FunctionParam param : fn.getParams()) {
            String type = creatorArgType(param.getTypeName());
            if (type == null) {
                return Collections.emptyList();
            }
            types.add(type);
        }
        List<String> values = splitParameters(parameters);
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < types.size() && i < values.size(); i++) {
            String value = values.get(i).trim();
            if (value.isEmpty() || value.contains("${")) {
                continue;
            }
            if (!isValidLiteral(types.get(i), value)) {
                errors.add("Execute Function: Invalid " + types.get(i) + " value for argument at position "
                        + (i + 1) + " in parameters attribute.");
            }
        }
        return errors;
    }

    private static String creatorArgType(String typeName) {
        if (typeName == null) {
            return null;
        }
        switch (typeName) {
            case "int": case "bigint": return "BIGINT";
            case "decimal": case "float": return "DECIMAL";
            case "string": return "STRING";
            case "bool": case "boolean": return "BOOLEAN";
            case "date": return "TIMESTAMP";
            default: return null;
        }
    }

    private static boolean isValidLiteral(String type, String value) {
        try {
            switch (type) {
                case "BIGINT":
                    Long.valueOf(value);
                    return true;
                case "DECIMAL":
                    BigDecimal.valueOf(Double.parseDouble(value));
                    return true;
                case "BOOLEAN":
                    return value.equalsIgnoreCase("true") || value.equalsIgnoreCase("false");
                case "TIMESTAMP":
                    return value.chars().anyMatch(Character::isDigit);
                default:
                    return true;
            }
        } catch (NumberFormatException e) {
            return false;
        }
    }

    static List<String> splitParameters(String parameters) {
        List<String> groups = new ArrayList<>();
        Matcher m = GROUP.matcher(parameters);
        StringBuilder working = new StringBuilder();
        int last = 0;
        while (m.find()) {
            working.append(parameters, last, m.start()).append('\0').append(groups.size()).append('\0');
            groups.add(m.group());
            last = m.end();
        }
        working.append(parameters.substring(last));
        List<String> result = new ArrayList<>();
        for (String part : working.toString().split(",", -1)) {
            for (int g = 0; g < groups.size(); g++) {
                part = part.replace("\0" + g + "\0", groups.get(g));
            }
            result.add(part);
        }
        return result;
    }
}
