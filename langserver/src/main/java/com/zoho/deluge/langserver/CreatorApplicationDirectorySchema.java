package com.zoho.deluge.langserver;

import java.util.List;
import java.util.Locale;

public final class CreatorApplicationDirectorySchema {

    private CreatorApplicationDirectorySchema() {
    }

    public static final String DS_EXTENSION                = ".ds";
    public static final String DSCRIPT_EXTENSION           = ".dscript";
    public static final String DSHTML_EXTENSION            = ".dshtml";

    public static final String ZML_EXTENSION               = ".zml";

    public static final String DSZML_EXTENSION             = ".dszml";

    public static final String APP_SETTINGS_FILENAME       = "app-settings.ds";
    public static final String COMPONENTS_DIR              = "components";
    public static final String PAGES_DIR                   = "pages";
    public static final String DEVICES_DIR                 = "devices";
    public static final String PERMISSIONS_DIR             = "permissions";
    public static final String LIBRARY_DIR                 = "library";
    public static final String COMMON_DIR                  = "common";
    public static final String CUSTOMIZATION_DIR           = "Customization";

    public static final List<String> APP_TOP_LEVEL_DIRS = List.of(
            COMPONENTS_DIR, PAGES_DIR, DEVICES_DIR, PERMISSIONS_DIR, LIBRARY_DIR, COMMON_DIR, CUSTOMIZATION_DIR);

    public static final String FORM_SUBDIR                 = "form";
    public static final String REPORTS_DIR                 = "reports";

    public static final String REPORT_DEVICES_SUBDIR       = "devices";
    public static final String REPORT_BUTTON_WORKFLOWS_DIR = "report-button-workflows";
    public static final String WORKFLOWS_DIR               = "workflows";
    public static final String WORKFLOWS_FORM_DIR          = "workflows/form-workflows";
    public static final String WORKFLOWS_FIELD_DIR         = "workflows/field-workflows";
    public static final String WORKFLOWS_APPROVAL_DIR      = "workflows/approval-workflows";
    public static final String WORKFLOWS_FORM_SCHEDULES_DIR= "workflows/form-schedules";
    public static final String WORKFLOWS_BLUEPRINT_DIR     = "workflows/blueprint";
    public static final String WORKFLOWS_BATCH_DIR         = "workflows/batch-workflows";
    public static final String WORKFLOWS_PAYMENT_DIR       = "workflows/payment-workflows";
    public static final String RECORD_TEMPLATE_DIR         = "record-template";

    public static final String PAGE_CONTENT_DIR            = "content";

    public static final String DSCRIPT_SCRIPT_SUBDIR       = "scripts";

    public static final String PAGE_ONLOAD_SCRIPT_SUFFIX   = "_onLoad" + DS_EXTENSION;

    public static final List<String> PAGE_MAIN_FILE_EXTENSIONS = List.of(ZML_EXTENSION, DS_EXTENSION, DSCRIPT_EXTENSION);

    public static boolean isPageMainFileName(String fileName) {
        if (fileName == null) {
            return false;
        }
        String lower = fileName.toLowerCase(Locale.ROOT);
        for (String ext : PAGE_MAIN_FILE_EXTENSIONS) {
            if (lower.endsWith(ext) && lower.length() > ext.length()) {
                return true;
            }
        }
        return false;
    }

    public static final List<String> UI_DEVICE_DIRS        = List.of("phone", "tablet", "web");
    public static final String UI_WEB_DEVICE_DIR           = "web";
    public static final String UI_FORMS_FILENAME           = "forms.ds";
    public static final String UI_MENU_FILENAME            = "menu-sections.ds";
    public static final String UI_CUSTOMIZE_FILENAME       = "theme.ds";

    public static final List<String> UI_MANDATORY_WEB_FILES = List.of(
            UI_CUSTOMIZE_FILENAME, UI_MENU_FILENAME);

    public static final String ROLES_DS_FILENAME           = "roles.ds";

    public static final String PERMISSIONS_PORTAL_SUBDIR   = "portal";
    public static final String PERMISSIONS_DATA_SHARING_DIR= "permissions/data-sharing-rules";

    public static final String LIBRARY_APP_VARIABLES_PATH  = "library/app-variables.ds";
    public static final String LIBRARY_FUNCTIONS_DIR       = "library/functions/deluge";
    public static final String LIBRARY_CUSTOM_APIS_DIR     = "library/custom-apis";
    public static final String LIBRARY_CONNECTIONS_DIR     = "library/integrations/connections";
    public static final String LIBRARY_DATASOURCES_DIR     = "library/integrations/datasources";
    public static final String LIBRARY_CONNECTORS_DIR      = "library/integrations/connectors";
    public static final String LIBRARY_PRESETS_DIR         = "library/presets";

    public static final String COMMON_SCHEDULES_DIR        = "common/custom-schedules";
    public static final String LOCALIZATION_DIR            = "common/localization";
    public static final String LANGUAGE_SETTINGS_FILENAME  = "_language-settings.ds";
    public static final String COMMON_CONTEXTUAL_MESSAGES_DIR = "common/contextual-messages";
    public static final String COMMON_HEADER_DS_FILENAME   = "common/header.ds";
    public static final String COMMON_REPORT_CONFIG_FILENAME = "common/report_config.ds";

    public static final String CUSTOMIZATION_DS_FILENAME   = "customization.ds";

    public static String segment(String dir) {
        return "/" + dir + "/";
    }

    public static boolean isAppTopLevelDir(String name) {
        if (name == null) {
            return false;
        }
        for (String dir : APP_TOP_LEVEL_DIRS) {
            if (dir.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isDsFile(String name) {
        return name != null && name.toLowerCase(Locale.ROOT).endsWith(DS_EXTENSION);
    }

    public static boolean isApplicationFile(String name) {
        return name != null && (name.endsWith(DS_EXTENSION) || name.endsWith(DSCRIPT_EXTENSION)
                || name.endsWith(DSHTML_EXTENSION) || name.endsWith(DSZML_EXTENSION)
                || name.endsWith(ZML_EXTENSION));
    }

    public static boolean isSnippetEnvelope(String text) {
        return text != null && SNIPPET_HEADER.matcher(text).lookingAt();
    }

    private static final java.util.regex.Pattern SNIPPET_HEADER =
            java.util.regex.Pattern.compile("\\s*htmlpage\\s");

    public static String leafName(String dir) {
        return dir == null ? null : dir.substring(dir.lastIndexOf('/') + 1);
    }
}
