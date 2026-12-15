package com.zoho.deluge.langserver.v1.compiler.form;

import java.util.Map;
import java.util.HashMap;
import java.util.stream.Collectors;
import java.util.Arrays;

public enum FormAttributeKey {

    DISPLAY_NAME("displayname", ValueType.STRING, null),
    STORE_DATA_IN_ZC("storedatainzc", ValueType.BOOLEAN, null),
    SUCCESS_MESSAGE("successmessage", ValueType.STRING, null),
    ICON_PATH("iconpath", ValueType.STRING, null),
    SEQUENCE_ORDER("sequenceorder", ValueType.INTEGER, null),
    CAPTCHA("captcha", ValueType.BOOLEAN, null),
    HIDDEN("hidden", null, null),
    HIDE("hide", ValueType.BOOLEAN, null),
    FIELD_ALIGNMENT("fieldalignment", null, "LEFT|RIGHT|TOP|LABELINPLACE"),
    FEATURE_PROPERTY("featureproperty", ValueType.LONG, null),
    ENCRYPT_IP("encrypt_ip", ValueType.BOOLEAN, null),
    ALLOW_BULK_SUBMIT("allowbulksubmit", ValueType.BOOLEAN, null),
    LAYOUT("layout", null, "TopBottom|Left|Right"),
    RECORD_OWNER("recordowner", null, null),
    DATA_SOURCE("datasource", null, null);

    private final String key;
    private final ValueType valueType;
    private final String regexPattern;

    private static final Map<String, FormAttributeKey> LOOKUP = new HashMap<>();

    static {
        for (FormAttributeKey attr : values()) {
            LOOKUP.put(attr.key, attr);
        }
    }

    FormAttributeKey(String key, ValueType valueType, String regexPattern) {
        this.key = key;
        this.valueType = valueType;
        this.regexPattern = regexPattern;
    }

    public String getKey() {
        return key;
    }

    public ValueType getValueType() {
        return valueType;
    }

    public String getRegexPattern() {
        return regexPattern;
    }

    public static FormAttributeKey fromKey(String key) {
        return LOOKUP.get(key);
    }

    public static boolean isValid(String key) {
        return LOOKUP.containsKey(key);
    }

    public static String supportedKeys() {
        return Arrays.stream(values())
                .map(FormAttributeKey::getKey)
                .collect(Collectors.joining(", "));
    }

    public enum ValueType {
        STRING,
        BOOLEAN,
        INTEGER,
        LONG
    }
}
