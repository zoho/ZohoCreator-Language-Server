package com.zoho.deluge.langserver.v1.compiler.device;

import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.ReportSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.report.ViewValidation;
import com.zoho.deluge.langserver.v1.validator.ExpressionValidator;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeContentListRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AttributeRuleContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ComponentNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ColorOptionsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomAttrContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomCSSContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomIconContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomizeIconTypeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomLogoContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomizationContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceCustomAttrContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceCustomizationContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceDesignComponentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.LabelcontentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.LayoutCustomizationContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSectionConfigContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificComponentsConfigContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificFormConfigContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DevicePreferenceContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificMenuContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificPageConfigContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomActionAttributeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewActionTypesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewConfigContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewLayoutBlockMappingContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewPermissionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewTypeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormAttributeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificChatConfigContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpaceContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSystemComponentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewColNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewColumnDefContext;

public final class UiDeviceConfigValidator {

    private static final Set<String> VALID_LABEL_PLACEMENT_VALUES = new HashSet<>(Arrays.asList(
            "TopBottom", "left", "right", "labelinplace", "auto"
    ));

    private static final String LABEL_PLACEMENT_LABEL = "labelplacement";

    private static final String HIDE_LABEL = "hide";

    private static final String DISPLAYNAME_LABEL = "displayname";

    private static final String ICON_LABEL = "icon";

    private static final Set<String> VALID_LEGEND_POSITIONS = new HashSet<>(Arrays.asList(
            "RIGHT", "LEFT", "TOPLEFT", "TOPCENTER", "TOPRIGHT",
            "BOTTOMLEFT", "BOTTOMCENTER", "BOTTOMRIGHT", "NONE"
    ));

    private static final String LEGEND_LABEL = "legend";

    private static final Set<String> VALID_CUSTOMIZATION_KEYS = new HashSet<>(Arrays.asList(
            "colour", "layout", "font", "style", "newtheme", "labelplacement"
    ));

    private static final Set<String> VALID_THEME_NAMES = new HashSet<>(Arrays.asList(
            "theme_1", "theme_2", "theme_3", "theme_4", "theme_5",
            "theme_6", "theme_7", "theme_8", "theme_9", "theme_10",
            "theme_11", "theme_12"
    ));

    private static final Set<String> VALID_VARIANT_NAMES = new HashSet<>(Arrays.asList(
            "variant_1", "variant_2", "variant_3"
    ));

    private static final Set<String> VALID_LAYOUT_CUSTOMIZATION_KEYS = new HashSet<>(Arrays.asList(
            "theme", "variant"
    ));

    private static final Set<String> VALID_COLOR_OPTIONS_KEYS = new HashSet<>(Arrays.asList(
            "color", "type", "name", "brandcolor", "headercolor", "menucolor",
            "submenucolor", "darkmodecolor", "secondarycolor", "navigationbackgroundcolor"
    ));

    private static final Set<String> VALID_COLOR_TYPE_VALUES = new HashSet<>(Arrays.asList(
            "preset", "custom"
    ));

    private static final Set<String> VALID_PRESET_COLOR_NAMES = new HashSet<>(Arrays.asList(
            "blue", "darkgrey", "red", "green", "yellow", "turquoise", "amethyst",
            "rose", "lightred", "chryslerpurple", "berryrose", "spectrumblue",
            "russianviolet", "cafenoir", "midnightgreen"
    ));

    private static final Set<String> VALID_SECTION_ATTR_KEYS = new HashSet<>(Arrays.asList(
            "displayname", "icon", "hide", "type"
    ));

    private static final Set<String> VALID_SYSTEM_COMPONENT_TYPES = new HashSet<>(Arrays.asList(
            "localization", "connection", "approval"
    ));

    private static final Set<String> VALID_APPROVAL_STATUS_VALUES = new HashSet<>(Arrays.asList(
            "pending", "completed"
    ));

    private static final String APPROVAL_STATUS_LABEL = "approvalstatus";

    private static final Set<String> VALID_SYSTEM_COMPONENT_ATTR_KEYS = new HashSet<>(Arrays.asList(
            "type", "displayname", "icon", "approvalstatus"
    ));

    private static final String DIAG_CODE = DiagnosticsCodeRegistry.DEVICE_CONFIG_INVALID.code();

    private static final Set<String> VALID_ICON_NAMES = loadIconNames();

    private static Set<String> loadIconNames() {
        try (java.io.InputStream in = UiDeviceConfigValidator.class.getResourceAsStream("/nucleo-icons.json")) {
            if (in == null) {
                return Set.of();
            }
            org.json.JSONArray names = new org.json.JSONArray(
                    new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            Set<String> icons = new HashSet<>();
            for (int i = 0; i < names.length(); i++) {
                icons.add(names.getString(i));
            }
            return java.util.Collections.unmodifiableSet(icons);
        } catch (java.io.IOException | org.json.JSONException e) {
            return Set.of();
        }
    }

    private static final String CUSTOMIZATION_DIAG_CODE = DiagnosticsCodeRegistry.DEVICE_CUSTOMIZATION_INVALID.code();

    private static final Set<String> VALID_CUSTOM_CSS_KEYS = new HashSet<>(Arrays.asList(
            "content"
    ));

    private static final Set<String> VALID_LOGO_KEYS = new HashSet<>(Arrays.asList(
            "preference", "placement"
    ));

    private static final Set<String> VALID_ICON_KEYS = new HashSet<>(Arrays.asList(
            "name", "value", "type", "backgroundcolor", "foregroundcolor",
            "text", "image", "icon"
    ));

    private static final Set<String> VALID_ICON_TYPE_VALUES = new HashSet<>(Arrays.asList(
            "icon", "text", "image", "url"
    ));

    private static final Set<String> VALID_ICON_TYPE_NUMERIC_VALUES = new HashSet<>(Arrays.asList(
            "1", "3", "4", "5"
    ));

    private UiDeviceConfigValidator() {}

    public static void validateDeviceSpecificComponentsConfig(
            DeviceSpecificComponentsConfigContext ctx,
            List<Diagnostic> diagnostics,
            FileContentsTracker fileContentsTracker,
            URI documentURI) {

        boolean isForms = ctx.FORMS() != null;

        Set<String> listedFormNames = com.zoho.deluge.langserver.v1.compiler.application.symboltable.LinkNameMap.newSet();
        for (DeviceSpecificFormConfigContext formConfig : ctx.deviceSpecificFormConfig()) {
            String formLinkName = formConfig.name != null ? stripQuotes(formConfig.name.getText()) : "";
            if (!formLinkName.isEmpty()) {
                validateDuplicateFormNameEntries(formConfig, listedFormNames, diagnostics);
                listedFormNames.add(formLinkName);
                validateFormNameExists(formConfig, formLinkName, diagnostics, fileContentsTracker, documentURI);
            }
            validateFormConfig(formConfig, formLinkName, diagnostics);
        }
        validateMissingFormConfigAttributes(ctx, diagnostics, listedFormNames);

        String owningFormName = (!isForms && fileContentsTracker != null)
                ? fileContentsTracker.getSymbolTable().getFormName(documentURI) : null;
        AppSymbolTable appST = (owningFormName != null)
                ? fileContentsTracker.getAppSymbolTable(documentURI) : null;
        FormSymbol owningForm = (appST != null) ? appST.getForm(owningFormName) : null;

        for (DeviceSpecificViewConfigContext viewConfig : ctx.deviceSpecificViewConfig()) {
            validateDeviceSpecificViewConfig(viewConfig, diagnostics, fileContentsTracker, documentURI);

            if (owningForm != null && viewConfig.name != null
                    && fileContentsTracker != null && fileContentsTracker.isWorkspaceLoaded()) {
                String viewName = stripQuotes(viewConfig.name.getText());
                if (!viewName.isEmpty()) {
                    appST.recordViewReference(documentURI, owningFormName, viewName);
                }
                if (!viewName.isEmpty() && !owningForm.hasView(viewName)
                        && fileContentsTracker.getSymbolTable().viewExistsInApp(viewName, documentURI)) {
                    int line  = viewConfig.name.getStart().getLine() - 1;
                    int start = viewConfig.name.getStart().getCharPositionInLine();
                    int end   = start + viewConfig.name.getText().length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "Report '" + viewName + "' is not declared in the top-level reports block of form '"
                                    + owningFormName + "'.",
                            DIAG_CODE));
                }
            }
        }

        if (isForms && fileContentsTracker != null && fileContentsTracker.isWorkspaceLoaded()) {
            validateAllWorkspaceFormsCovered(ctx, listedFormNames, diagnostics, fileContentsTracker, documentURI);
        }
    }

    public static void validateDeviceSpecificMenu(
            DeviceSpecificMenuContext ctx,
            List<Diagnostic> diagnostics,
            FileContentsTracker fileContentsTracker,
            URI documentURI) {
        if (fileContentsTracker == null || ctx.deviceUnused() == null) {
            if (fileContentsTracker != null) {

                fileContentsTracker.getSymbolTable().setDeviceUnusedForms(documentURI, new HashSet<>());
            }
        }

        if (fileContentsTracker != null && ctx.deviceUnused() != null) {
            Set<String> unusedForms = com.zoho.deluge.langserver.v1.compiler.application.symboltable.LinkNameMap.newSet();
            for (DeviceSpecificFormConfigContext formConfig : ctx.deviceUnused().deviceSpecificFormConfig()) {
                if (formConfig.name == null) {
                    int line  = formConfig.getStart().getLine() - 1;
                    int start = formConfig.getStart().getCharPositionInLine();
                    int end   = start + formConfig.getStart().getText().length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "Form name must not be empty.", DIAG_CODE));
                    continue;
                }
                String name = stripQuotes(formConfig.name.getText());
                if (name.isEmpty()) {
                    int line  = formConfig.name.getStart().getLine() - 1;
                    int start = formConfig.name.getStart().getCharPositionInLine();
                    int end   = start + formConfig.name.getText().length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "Form name must not be empty.", DIAG_CODE));
                    continue;
                }
                unusedForms.add(name);
            }
            fileContentsTracker.getSymbolTable().setDeviceUnusedForms(documentURI, unusedForms);

            for (DeviceSpecificChatConfigContext chatConfig : ctx.deviceUnused().deviceSpecificChatConfig()) {
                if (chatConfig.name == null) {
                    int line  = chatConfig.getStart().getLine() - 1;
                    int start = chatConfig.getStart().getCharPositionInLine();
                    int end   = start + chatConfig.getStart().getText().length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "Chat name must not be empty.", DIAG_CODE));
                    continue;
                }
                String chatName = stripQuotes(chatConfig.name.getText());
                if (chatName.isEmpty()) {
                    int line  = chatConfig.name.getStart().getLine() - 1;
                    int start = chatConfig.name.getStart().getCharPositionInLine();
                    int end   = start + chatConfig.name.getText().length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "Chat name must not be empty.", DIAG_CODE));
                    continue;
                }
                WorkspaceSymbolTable st = fileContentsTracker.getSymbolTable();
                recordAppReference(fileContentsTracker, documentURI, com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.CHAT, chatName);
                if (!st.getChatNamesInApp(documentURI).contains(chatName.toLowerCase())) {
                    int line  = chatConfig.name.getStart().getLine() - 1;
                    int start = chatConfig.name.getStart().getCharPositionInLine();
                    int end   = start + chatConfig.name.getText().length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "Chat '" + chatName + "' does not exist in the application.",
                            DIAG_CODE));
                }
            }
        }

        validateDeviceSpaces(ctx, diagnostics);

        validateDuplicateComponents(ctx, diagnostics);

        if (fileContentsTracker != null && fileContentsTracker.isWorkspaceLoaded()) {
            validateAllComponentsCoveredByMenu(ctx, diagnostics, fileContentsTracker, documentURI);
        }

        validateDevicePreference(ctx.devicePreference(), diagnostics);
    }

    private static void validateDeviceSpaces(DeviceSpecificMenuContext ctx,
                                              List<Diagnostic> diagnostics) {
        Set<String> seenSectionNames = new HashSet<>();

        if (ctx.deviceUnused() != null) {
            for (DeviceSectionConfigContext section : ctx.deviceUnused().deviceSectionConfig()) {
                checkDuplicateSectionName(section, seenSectionNames, diagnostics);
            }
        }
        for (DeviceSpaceContext space : ctx.deviceSpace()) {

            if (space.spaceName == null || space.spaceName.getText().trim().isEmpty()) {
                int line  = space.getStart().getLine() - 1;
                int start = space.getStart().getCharPositionInLine();
                int end   = start + space.getStart().getText().length();
                diagnostics.add(createDiagnostic(line, start, end,
                        "Device space name must not be empty.", DIAG_CODE));
            }

            for (FormAttributeContext frmAttr : space.spaceAttr) {
                if (frmAttr.frmatt == null) { continue; }
                for (AttributeRuleContext attr : frmAttr.frmatt) {
                    if (attr.identifier() == null || attr.identifier().isEmpty() || attr.labCon == null) {
                        continue;
                    }
                    if (ICON_LABEL.equals(buildAttributeKey(attr.identifier()))) {
                        validateIconValue(attr.labCon, diagnostics);
                    }
                }
            }

            for (DeviceSectionConfigContext section : space.deviceSectionConfig()) {
                checkDuplicateSectionName(section, seenSectionNames, diagnostics);

                validateDesignComponentLinkNames(section.deviceDesignComponent(), diagnostics);
            }
            validateDesignComponentLinkNames(space.deviceDesignComponent(), diagnostics);
        }
    }

    private static void checkDuplicateSectionName(DeviceSectionConfigContext section, Set<String> seenSectionNames,
                                                  List<Diagnostic> diagnostics) {
        if (section.name == null) {
            return;
        }
        String sectionName = stripQuotes(section.name.getText());
        if (!sectionName.isEmpty() && !seenSectionNames.add(sectionName)) {
            int line  = section.name.getStart().getLine() - 1;
            int start = section.name.getStart().getCharPositionInLine();
            int end   = start + section.name.getText().length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "Duplicate section link name '" + section.name.getText()
                    + "' in this device menu.",
                    DIAG_CODE));
        }
    }

    private static final String DESIGN_COMPONENT_NAME_PREFIX = "designcomponent";

    private static void validateDesignComponentLinkNames(List<DeviceDesignComponentContext> designComponents,
                                                          List<Diagnostic> diagnostics) {
        for (DeviceDesignComponentContext designComponent : designComponents) {
            if (designComponent.designCompName == null) {
                int line  = designComponent.getStart().getLine() - 1;
                int start = designComponent.getStart().getCharPositionInLine();
                int end   = start + designComponent.getStart().getText().length();
                diagnostics.add(createDiagnostic(line, start, end,
                        "designcomponent is missing a link name; expected designcomponent followed by a number.",
                        DIAG_CODE));
                continue;
            }
            String actualName = designComponent.designCompName.getText().trim();
            if (!DESIGN_COMPONENT_LINK_NAME.matcher(actualName).matches()) {
                int line  = designComponent.designCompName.getStart().getLine() - 1;
                int start = designComponent.designCompName.getStart().getCharPositionInLine();
                int end   = start + designComponent.designCompName.getText().length();
                diagnostics.add(createDiagnostic(line, start, end,
                        "Invalid designcomponent link name '" + actualName
                        + "'. It must be designcomponent followed by a number, for example designcomponent1.",
                        DIAG_CODE));
            }
        }
    }

    private static final java.util.regex.Pattern DESIGN_COMPONENT_LINK_NAME =
            java.util.regex.Pattern.compile(DESIGN_COMPONENT_NAME_PREFIX + "\\d{1,9}");

    private static final class MenuComponentRef {
        final String type;
        final String rawName;
        final String key;
        final ComponentNameContext name;

        MenuComponentRef(String type, String rawName, String key, ComponentNameContext name) {
            this.type = type;
            this.rawName = rawName;
            this.key = key;
            this.name = name;
        }
    }

    private static void validateDuplicateComponents(DeviceSpecificMenuContext ctx,
                                                    List<Diagnostic> diagnostics) {
        List<MenuComponentRef> refs = new ArrayList<>();
        for (DeviceSpaceContext space : ctx.deviceSpace()) {
            collectComponentRefs(space.deviceSpecificFormConfig(),
                    space.deviceSpecificViewConfig(), space.deviceSpecificPageConfig(),
                    space.deviceSpecificChatConfig(), refs);
            for (DeviceSectionConfigContext section : space.deviceSectionConfig()) {
                collectComponentRefs(section.deviceSpecificFormConfig(),
                        section.deviceSpecificViewConfig(), section.deviceSpecificPageConfig(),
                        section.deviceSpecificChatConfig(), refs);
            }
        }

        Map<String, MenuComponentRef> firstByKey = new HashMap<>();
        for (MenuComponentRef ref : refs) {
            MenuComponentRef current = firstByKey.get(ref.key);
            if (current == null
                    || ref.name.getStart().getLine() < current.name.getStart().getLine()) {
                firstByKey.put(ref.key, ref);
            }
        }

        for (MenuComponentRef ref : refs) {
            MenuComponentRef first = firstByKey.get(ref.key);
            if (first == ref) {
                continue;
            }
            int line  = ref.name.getStart().getLine() - 1;
            int start = ref.name.getStart().getCharPositionInLine();
            int end   = start + ref.name.getText().length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "Duplicate " + ref.type + " '" + ref.rawName
                    + "' in device menu; first declared at line "
                    + first.name.getStart().getLine() + ".",
                    DIAG_CODE));
        }
    }

    private static void collectComponentRefs(List<DeviceSpecificFormConfigContext> forms,
                                             List<DeviceSpecificViewConfigContext> views,
                                             List<DeviceSpecificPageConfigContext> pages,
                                             List<DeviceSpecificChatConfigContext> chats,
                                             List<MenuComponentRef> refs) {
        for (DeviceSpecificFormConfigContext fc : forms) {
            addComponentRef("form", fc.name, refs);
        }
        for (DeviceSpecificViewConfigContext vc : views) {
            addComponentRef("view", vc.name, refs);
        }
        for (DeviceSpecificPageConfigContext pc : pages) {
            addComponentRef("page", pc.name, refs);
        }
        for (DeviceSpecificChatConfigContext cc : chats) {
            addComponentRef("chat", cc.name, refs);
        }
    }

    private static void addComponentRef(String type, ComponentNameContext name,
                                        List<MenuComponentRef> refs) {
        if (name == null) {
            return;
        }
        String raw = stripQuotes(name.getText());
        if (raw.isEmpty()) {
            return;
        }
        refs.add(new MenuComponentRef(type, raw, raw.toLowerCase(), name));
    }

    private static void validateAllComponentsCoveredByMenu(DeviceSpecificMenuContext ctx,
                                                            List<Diagnostic> diagnostics,
                                                            FileContentsTracker fileContentsTracker,
                                                            URI documentURI) {

        Set<String> spaceForms = new HashSet<>();
        Set<String> spaceViews = new HashSet<>();
        Set<String> spacePages = new HashSet<>();
        Set<String> spaceChats = new HashSet<>();

        for (DeviceSpaceContext space : ctx.deviceSpace()) {
            collectFormNames(space.deviceSpecificFormConfig(), spaceForms);
            collectViewNames(space.deviceSpecificViewConfig(), spaceViews);
            collectPageNames(space.deviceSpecificPageConfig(), spacePages);
            collectChatNames(space.deviceSpecificChatConfig(), spaceChats);
            for (DeviceSectionConfigContext section : space.deviceSectionConfig()) {
                collectFormNames(section.deviceSpecificFormConfig(), spaceForms);
                collectViewNames(section.deviceSpecificViewConfig(), spaceViews);
                collectPageNames(section.deviceSpecificPageConfig(), spacePages);
                collectChatNames(section.deviceSpecificChatConfig(), spaceChats);
            }
        }

        if (ctx.deviceUnused() != null) {
            for (DeviceSpecificFormConfigContext fc : ctx.deviceUnused().deviceSpecificFormConfig()) {
                if (fc.name == null) { continue; }
                String name = stripQuotes(fc.name.getText());
                if (spaceForms.contains(name)) {
                    int line  = fc.name.getStart().getLine() - 1;
                    int start = fc.name.getStart().getCharPositionInLine();
                    int end   = start + fc.name.getText().length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "Form '" + stripQuotes(fc.name.getText()) + "' is already present in a menu space/section and must not also appear in the unused block.",
                            DIAG_CODE));
                }
            }
            for (DeviceSpecificViewConfigContext vc : ctx.deviceUnused().deviceSpecificViewConfig()) {
                if (vc.name == null) { continue; }
                String name = stripQuotes(vc.name.getText());
                if (spaceViews.contains(name)) {
                    int line  = vc.name.getStart().getLine() - 1;
                    int start = vc.name.getStart().getCharPositionInLine();
                    int end   = start + vc.name.getText().length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "View '" + stripQuotes(vc.name.getText()) + "' is already present in a menu space/section and must not also appear in the unused block.",
                            DIAG_CODE));
                }
            }
            for (DeviceSpecificPageConfigContext pc : ctx.deviceUnused().deviceSpecificPageConfig()) {
                if (pc.name == null) { continue; }
                String name = stripQuotes(pc.name.getText());
                if (spacePages.contains(name)) {
                    int line  = pc.name.getStart().getLine() - 1;
                    int start = pc.name.getStart().getCharPositionInLine();
                    int end   = start + pc.name.getText().length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "Page '" + stripQuotes(pc.name.getText()) + "' is already present in a menu space/section and must not also appear in the unused block.",
                            DIAG_CODE));
                }
            }
            for (DeviceSpecificChatConfigContext cc : ctx.deviceUnused().deviceSpecificChatConfig()) {
                if (cc.name == null) { continue; }
                String name = stripQuotes(cc.name.getText());
                if (spaceChats.contains(name)) {
                    int line  = cc.name.getStart().getLine() - 1;
                    int start = cc.name.getStart().getCharPositionInLine();
                    int end   = start + cc.name.getText().length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "Chat '" + stripQuotes(cc.name.getText()) + "' is already present in a menu space/section and must not also appear in the unused block.",
                            DIAG_CODE));
                }
            }
        }

        Set<String> menuForms = new HashSet<>(spaceForms);
        Set<String> menuViews = new HashSet<>(spaceViews);
        Set<String> menuPages = new HashSet<>(spacePages);
        Set<String> menuChats = new HashSet<>(spaceChats);
        if (ctx.deviceUnused() != null) {
            collectFormNames(ctx.deviceUnused().deviceSpecificFormConfig(), menuForms);
            collectViewNames(ctx.deviceUnused().deviceSpecificViewConfig(), menuViews);
            collectPageNames(ctx.deviceUnused().deviceSpecificPageConfig(), menuPages);
            collectChatNames(ctx.deviceUnused().deviceSpecificChatConfig(), menuChats);
        }

        int menuLine  = ctx.getStart().getLine() - 1;
        int menuStart = ctx.getStart().getCharPositionInLine();
        int menuEnd   = menuStart + ctx.getStart().getText().length();

        WorkspaceSymbolTable st = fileContentsTracker.getSymbolTable();

        st.recordFormReference(documentURI, com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.ANY);
        st.recordViewReference(documentURI, null, com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.ANY);
        st.recordPageReference(documentURI, com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.ANY);
        recordAppReference(fileContentsTracker, documentURI, com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.CHAT, com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.ANY);
        Set<String> allForms = fileContentsTracker.getFormNamesInApp(documentURI);
        Set<String> allViews = st.getViewNamesInApp(documentURI);
        Set<String> allPages = st.getPageNamesInApp(documentURI);
        Set<String> allChats = st.getChatNamesInApp(documentURI);

        for (String workspaceForm : allForms) {
            if (!menuForms.contains(workspaceForm)) {
                diagnostics.add(createDiagnostic(menuLine, menuStart, menuEnd,
                        "Form '" + workspaceForm + "' is not present in any menu section or unused block.",
                        DIAG_CODE));
            }
        }
        for (String workspaceView : allViews) {
            if (!menuViews.contains(workspaceView)) {
                diagnostics.add(createDiagnostic(menuLine, menuStart, menuEnd,
                        "View '" + workspaceView + "' is not present in any menu section or unused block.",
                        DIAG_CODE));
            }
        }
        for (String workspacePage : allPages) {
            if (!menuPages.contains(workspacePage)) {
                diagnostics.add(createDiagnostic(menuLine, menuStart, menuEnd,
                        "Page '" + workspacePage + "' is not present in any menu section or unused block.",
                        DIAG_CODE));
            }
        }
        for (String workspaceChat : allChats) {
            if (!menuChats.contains(workspaceChat)) {
                diagnostics.add(createDiagnostic(menuLine, menuStart, menuEnd,
                        "Chat '" + workspaceChat + "' is not present in any menu section or unused block.",
                        DIAG_CODE));
            }
        }
    }

    private static void collectFormNames(List<DeviceSpecificFormConfigContext> configs,
                                          Set<String> target) {
        for (DeviceSpecificFormConfigContext config : configs) {
            if (config.name == null) { continue; }
            String name = stripQuotes(config.name.getText());
            if (!name.isEmpty()) {
                target.add(name);
            }
        }
    }

    private static void collectViewNames(List<DeviceSpecificViewConfigContext> configs,
                                          Set<String> target) {
        for (DeviceSpecificViewConfigContext config : configs) {
            if (config.name == null) { continue; }
            String name = stripQuotes(config.name.getText());
            if (!name.isEmpty()) {
                target.add(name);
            }
        }
    }

    private static void collectPageNames(List<DeviceSpecificPageConfigContext> configs,
                                          Set<String> target) {
        for (DeviceSpecificPageConfigContext config : configs) {
            if (config.name == null) { continue; }
            String name = stripQuotes(config.name.getText());
            if (!name.isEmpty()) {
                target.add(name);
            }
        }
    }

    private static void collectChatNames(List<DeviceSpecificChatConfigContext> configs,
                                          Set<String> target) {
        for (DeviceSpecificChatConfigContext config : configs) {
            if (config.name == null) { continue; }
            String name = stripQuotes(config.name.getText());
            if (!name.isEmpty()) {
                target.add(name);
            }
        }
    }

    private static void validateFormNameExists(DeviceSpecificFormConfigContext ctx,
                                               String formLinkName,
                                               List<Diagnostic> diagnostics,
                                               FileContentsTracker fileContentsTracker,
                                               URI documentURI) {
        fileContentsTracker.getSymbolTable().recordFormReference(documentURI, formLinkName);
        WorkspaceSymbolTable st = fileContentsTracker.getSymbolTable();
        boolean found = st.formExists(null, formLinkName)
                || st.getURIForFormNameInApp(formLinkName, documentURI) != null;
        if (!found) {
            int startLine  = ctx.name.getStart().getLine() - 1;
            int startIndex = ctx.name.getStart().getCharPositionInLine();
            int endIndex   = startIndex + ctx.name.getText().length();
            diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                    "Form '" + formLinkName + "' does not exist in the application.",
                    DIAG_CODE));
        }
    }
    private static void validateDuplicateFormNameEntries(DeviceSpecificFormConfigContext ctx, Set<String> seenFormNames, List<Diagnostic> diagnostics) {
        if (ctx.name == null) {
            return;
        }
        String formLinkName = stripQuotes(ctx.name.getText());
        if (formLinkName.isEmpty()) {
            return;
        }
        if (seenFormNames.contains(formLinkName)) {
            int line  = ctx.name.getStart().getLine() - 1;
            int start = ctx.name.getStart().getCharPositionInLine();
            int end   = start + ctx.name.getText().length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "Duplicate form link name '" + formLinkName + "' in this device configuration.",
                    DIAG_CODE));
        } else {
            seenFormNames.add(formLinkName);
        }
    }

    private static void validateMissingFormConfigAttributes(
            DeviceSpecificComponentsConfigContext ctx,
            List<Diagnostic> diagnostics,
            Set<String> listedFormNames) {
        for (DeviceSpecificFormConfigContext formConfig : ctx.deviceSpecificFormConfig()) {
            String formLinkName = formConfig.name != null
                    ? stripQuotes(formConfig.name.getText())
                    : "";
            if (!listedFormNames.contains(formLinkName)) {
                int line  = formConfig.getStart().getLine() - 1;
                int start = formConfig.getStart().getCharPositionInLine();
                int end   = start + formConfig.getStart().getText().length();
                diagnostics.add(createDiagnostic(line, start, end,
                        "Form entry is missing a name.", DIAG_CODE));
            }
        }
    }

    private static void validateAllWorkspaceFormsCovered(DeviceSpecificComponentsConfigContext ctx,
                                                          Set<String> listedFormNames,
                                                          List<Diagnostic> diagnostics,
                                                          FileContentsTracker fileContentsTracker,
                                                          URI documentURI) {

        recordAppReference(fileContentsTracker, documentURI, com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.DEVICE_MENU,
                com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable.deviceDirKey(documentURI));
        Set<String> unusedForms = fileContentsTracker.getSymbolTable().getDeviceUnusedForms(documentURI);
        if (unusedForms == null) {

            return;
        }
        fileContentsTracker.getSymbolTable().recordFormReference(documentURI, com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.ANY);
        Set<String> allWorkspaceForms = fileContentsTracker.getFormNamesInApp(documentURI);
        if (allWorkspaceForms.isEmpty()) {
            return;
        }
        int formsTokenLine  = ctx.getStart().getLine() - 1;
        int formsTokenStart = ctx.getStart().getCharPositionInLine();
        int formsTokenEnd   = formsTokenStart + ctx.getStart().getText().length();
        for (String workspaceForm : allWorkspaceForms) {
            if (!listedFormNames.contains(workspaceForm) && !unusedForms.contains(workspaceForm)) {
                diagnostics.add(createDiagnostic(formsTokenLine, formsTokenStart, formsTokenEnd,
                        "Form '" + workspaceForm + "' is not mapped to this device. "
                        + "Add it to the forms block or to the unused block in menu.ds.",
                        DIAG_CODE));
            }
        }
    }

    private static void validateFormConfig(DeviceSpecificFormConfigContext ctx,
                                           String formLinkName,
                                           List<Diagnostic> diagnostics) {
        if (ctx.frmAttr == null || ctx.frmAttr.frmatt == null) {
            return;
        }
        for (AttributeRuleContext attr : ctx.frmAttr.frmatt) {
            if (attr.identifier() == null || attr.identifier().isEmpty()) {
                continue;
            }
            String key = buildAttributeKey(attr.identifier());
            if (!LABEL_PLACEMENT_LABEL.equals(key)) {

                org.antlr.v4.runtime.Token tok = attr.getStart();
                int line  = tok.getLine() - 1;
                int start = tok.getCharPositionInLine();
                int end   = attr.getStop().getCharPositionInLine() + attr.getStop().getText().length();

                continue;
            }
            if (attr.labCon == null) {
                continue;
            }
            String raw   = attr.labCon.getText();
            String value = stripQuotes(raw);
            if (!isValidLabelPlacementValue(value)) {
                int line  = attr.labCon.getStart().getLine() - 1;
                int start = attr.labCon.getStart().getCharPositionInLine();
                int end   = start + raw.length();

            }
        }
    }

    public static void validateDeviceSectionConfig(DeviceSectionConfigContext ctx,
                                                    List<Diagnostic> diagnostics,
                                                    FileContentsTracker fileContentsTracker,
                                                    URI documentURI) {

        if (ctx.name != null) {
            String raw = ctx.name.getText();
            String sectionName = stripQuotes(raw);
            if (sectionName.isEmpty()) {
                int line  = ctx.name.getStart().getLine() - 1;
                int start = ctx.name.getStart().getCharPositionInLine();
                int end   = start + raw.length();
                diagnostics.add(createDiagnostic(line, start, end,
                        "Section name must not be empty.", DIAG_CODE));

            } else if (ctx.getParent() instanceof DeviceSpaceContext
                    && ctx.getParent().getParent() instanceof DeviceSpecificMenuContext) {

                DeviceSpaceContext parentSpace = (DeviceSpaceContext) ctx.getParent();
                DeviceSpecificMenuContext menu = (DeviceSpecificMenuContext) parentSpace.getParent();
                outer:
                for (DeviceSpaceContext space : menu.deviceSpace()) {
                    for (DeviceSectionConfigContext sibling : space.deviceSectionConfig()) {
                        if (sibling == ctx) {
                            break outer;
                        }
                        if (sibling.name != null && sectionName.equals(stripQuotes(sibling.name.getText()))) {
                            int line  = ctx.name.getStart().getLine() - 1;
                            int start = ctx.name.getStart().getCharPositionInLine();
                            int end   = start + raw.length();
                            diagnostics.add(createDiagnostic(line, start, end,
                                    "Duplicate section name '" + sectionName
                                    + "' already used in space '"
                                    + stripQuotes(space.spaceName != null ? space.spaceName.getText() : "")
                                    + "'.", DIAG_CODE));
                            break outer;
                        }
                    }
                }
            }
        }

        if (ctx.frmAttr != null && ctx.frmAttr.frmatt != null) {
            validateSectionAttributes(ctx.frmAttr.frmatt, diagnostics);
        }
    }

    public static void validateMenuFormEntry(DeviceSpecificFormConfigContext ctx,
                                              List<Diagnostic> diagnostics,
                                              FileContentsTracker fileContentsTracker,
                                              URI documentURI) {
        if (ctx.name == null) {
            int line  = ctx.getStart().getLine() - 1;
            int start = ctx.getStart().getCharPositionInLine();
            int end   = start + ctx.getStart().getText().length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "Form name must not be empty.", DIAG_CODE));
            return;
        }
        validateComponentName(ctx.name, "Form", diagnostics, fileContentsTracker, documentURI);
        validateFormConfig(ctx, stripQuotes(ctx.name.getText()), diagnostics);
    }

    private static void validateSectionAttributes(List<AttributeRuleContext> attrs,
                                                   List<Diagnostic> diagnostics) {
        for (AttributeRuleContext attr : attrs) {
            if (attr.identifier() == null || attr.identifier().isEmpty()) {
                continue;
            }
            String key = buildAttributeKey(attr.identifier());
            if (!VALID_SECTION_ATTR_KEYS.contains(key)) {
                int startLine  = attr.getStart().getLine() - 1;
                int startIndex = attr.getStart().getCharPositionInLine();
                int endIndex   = attr.identifier().get(attr.identifier().size() - 1).getStop()
                        .getCharPositionInLine()
                        + attr.identifier().get(attr.identifier().size() - 1).getText().length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Unknown attribute '" + key + "' in section block. "
                        + "Valid attributes: displayname, icon, hide, type.",
                        DIAG_CODE));
            } else if (HIDE_LABEL.equals(key) && attr.labCon != null) {
                String value = attr.labCon.getText().trim().toLowerCase();
                if (!"true".equals(value) && !"false".equals(value)) {
                    int line  = attr.labCon.getStart().getLine() - 1;
                    int start = attr.labCon.getStart().getCharPositionInLine();
                    int end   = start + attr.labCon.getText().length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "'hide' value must be a boolean (true or false).",
                            DIAG_CODE));
                } else if ("true".equals(value)) {

                    int line  = attr.labCon.getStart().getLine() - 1;
                    int start = attr.labCon.getStart().getCharPositionInLine();
                    int end   = start + attr.labCon.getText().length();
                    Diagnostic warning = createDiagnostic(line, start, end,
                            "Section is hidden ('hide = true'). All components in this section will be moved to the hidden section and not visible in the app menu.",
                            DIAG_CODE);
                    warning.setSeverity(DiagnosticSeverity.Warning);
                    diagnostics.add(warning);
                }
            } else if (ICON_LABEL.equals(key) && attr.labCon != null) {
                validateIconValue(attr.labCon, diagnostics);
            }
        }
    }

    public static void validateDeviceSystemComponent(DeviceSystemComponentContext ctx,
                                                      List<Diagnostic> diagnostics) {
        String typeValue = null;
        boolean hasType = false, hasDisplayName = false, hasIcon = false;
        AttributeRuleContext approvalStatusAttr = null;

        for (FormAttributeContext frmAttr : ctx.systemCompProps) {
            if (frmAttr.frmatt == null) { continue; }
            for (AttributeRuleContext attr : frmAttr.frmatt) {
                if (attr.identifier() == null || attr.identifier().isEmpty()) { continue; }
                String key = buildAttributeKey(attr.identifier());

                if (!VALID_SYSTEM_COMPONENT_ATTR_KEYS.contains(key)) {
                    int startLine  = attr.getStart().getLine() - 1;
                    int startIndex = attr.getStart().getCharPositionInLine();
                    int endIndex   = attr.identifier().get(attr.identifier().size() - 1).getStop()
                            .getCharPositionInLine()
                            + attr.identifier().get(attr.identifier().size() - 1).getText().length();
                    diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                            "Unknown attribute '" + key + "' in systemcomponent block. "
                            + "Valid attributes: type, displayname, icon, approval status.",
                            DIAG_CODE));
                    continue;
                }

                switch (key) {
                    case "type":
                        hasType = true;
                        if (attr.labCon != null) {
                            typeValue = stripQuotes(attr.labCon.getText()).trim().toLowerCase();
                            if (!VALID_SYSTEM_COMPONENT_TYPES.contains(typeValue)) {
                                int line  = attr.labCon.getStart().getLine() - 1;
                                int start = attr.labCon.getStart().getCharPositionInLine();
                                int end   = start + attr.labCon.getText().length();
                                diagnostics.add(createDiagnostic(line, start, end,
                                        "Invalid systemcomponent type '" + typeValue
                                        + "'. Valid values: localization, connection, approval.",
                                        DIAG_CODE));
                            }
                        }
                        break;
                    case "displayname":
                        hasDisplayName = true;
                        break;
                    case "icon":
                        hasIcon = true;
                        if (attr.labCon != null) {
                            validateIconValue(attr.labCon, diagnostics);
                        }
                        break;
                    case APPROVAL_STATUS_LABEL:
                        approvalStatusAttr = attr;
                        break;
                    default:
                        break;
                }
            }
        }

        if (approvalStatusAttr != null) {
            if (!"approval".equals(typeValue)) {
                int startLine  = approvalStatusAttr.getStart().getLine() - 1;
                int startIndex = approvalStatusAttr.getStart().getCharPositionInLine();
                int endIndex   = approvalStatusAttr.identifier().get(approvalStatusAttr.identifier().size() - 1).getStop()
                        .getCharPositionInLine()
                        + approvalStatusAttr.identifier().get(approvalStatusAttr.identifier().size() - 1).getText().length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "'approval status' is only valid when type = approval.", DIAG_CODE));
            } else if (approvalStatusAttr.labCon != null) {
                String statusValue = stripQuotes(approvalStatusAttr.labCon.getText()).trim().toLowerCase();
                if (!VALID_APPROVAL_STATUS_VALUES.contains(statusValue)) {
                    int line  = approvalStatusAttr.labCon.getStart().getLine() - 1;
                    int start = approvalStatusAttr.labCon.getStart().getCharPositionInLine();
                    int end   = start + approvalStatusAttr.labCon.getText().length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "Invalid approval status '" + statusValue
                            + "'. Valid values: pending, completed.",
                            DIAG_CODE));
                }
            }
        }

        if (!hasType) {
            int line  = ctx.getStart().getLine() - 1;
            int start = ctx.getStart().getCharPositionInLine();
            int end   = start + ctx.getStart().getText().length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "systemcomponent is missing required attribute 'type'.", DIAG_CODE));
        }
        if (!hasDisplayName) {
            int line  = ctx.getStart().getLine() - 1;
            int start = ctx.getStart().getCharPositionInLine();
            int end   = start + ctx.getStart().getText().length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "systemcomponent is missing required attribute 'displayname'.", DIAG_CODE));
        }
        if (!hasIcon) {
            int line  = ctx.getStart().getLine() - 1;
            int start = ctx.getStart().getCharPositionInLine();
            int end   = start + ctx.getStart().getText().length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "systemcomponent is missing required attribute 'icon'.", DIAG_CODE));
        }
    }

    public static void validateDeviceSpecificViewConfig(DeviceSpecificViewConfigContext ctx,
                                                         List<Diagnostic> diagnostics,
                                                         FileContentsTracker fileContentsTracker,
                                                         URI documentURI) {
        validateViewConfig(ctx, diagnostics, fileContentsTracker, documentURI);
    }

    private static void validateViewConfig(DeviceSpecificViewConfigContext ctx,
                                            List<Diagnostic> diagnostics,
                                            FileContentsTracker fileContentsTracker,
                                            URI documentURI) {
        validateComponentName(ctx.name, "View", diagnostics, fileContentsTracker, documentURI);

        for (int i = 0; i < ctx.formAttribute().size(); i++) {
            if (ctx.formAttribute(i).frmatt != null) {
                validateViewAttributes(ctx.formAttribute(i).frmatt, diagnostics);
            }
        }

        validateLayoutConfiguredTwice(ctx, diagnostics, fileContentsTracker, documentURI);
        validateDetailViewPresent(ctx, diagnostics);

        if (!ctx.viewAttr.isEmpty() && ctx.name != null && fileContentsTracker != null) {
            String viewName = stripQuotes(ctx.name.getText());
            if (!viewName.isEmpty()) {
                validateLayoutFields(ctx.viewAttr, viewName, ctx.name, fileContentsTracker, diagnostics, documentURI);
                com.zoho.deluge.langserver.v1.compiler.application.symboltable.ReportSymbol report =
                        fileContentsTracker.getSymbolTable().getReportSymbol(viewName, documentURI);
                if (report != null) {
                    com.zoho.deluge.langserver.v1.compiler.report.IntegrationReportValidation.validateDeviceReport(
                            report.getParentFormName(), viewName, ctx.viewAttr, fileContentsTracker, documentURI, diagnostics);
                }
            }
        }
    }

    private static void validateDetailViewPresent(DeviceSpecificViewConfigContext ctx,
                                                  List<Diagnostic> diagnostics) {
        if (ctx.name == null || ctx.viewAttr.isEmpty()) {
            return;
        }
        DeviceSpecificViewTypeContext quickView = null;
        for (DeviceSpecificViewTypeContext vs : ctx.viewAttr) {
            if (vs.DETAIL_VIEW_TEXT() != null) {
                return;
            }
            if (quickView == null && vs.QUICK_VIEW_TEXT() != null) {
                quickView = vs;
            }
        }
        if (quickView == null) {
            return;
        }
        String viewName = stripQuotes(ctx.name.getText());
        int line = quickView.getStart().getLine() - 1;
        int start = quickView.getStart().getCharPositionInLine();
        diagnostics.add(createDiagnostic(line, start, start + quickView.getStart().getText().length(),
                "Report '" + viewName + "' has a quickview layout but no detailview layout. Add a detailview block.",
                DiagnosticsCodeRegistry.DEVICE_REPORT_DETAIL_VIEW_MISSING.code()));
    }

    private static void validateLayoutConfiguredTwice(DeviceSpecificViewConfigContext ctx,
                                                      List<Diagnostic> diagnostics,
                                                      FileContentsTracker fileContentsTracker,
                                                      URI documentURI) {
        if (ctx.name == null || fileContentsTracker == null || !isWebDeviceFile(documentURI)) {
            return;
        }
        String viewName = stripQuotes(ctx.name.getText());
        if (viewName.isEmpty()) {
            return;
        }
        fileContentsTracker.getSymbolTable().recordViewReference(documentURI, null, viewName);
        ReportSymbol report = fileContentsTracker.getSymbolTable().getReportSymbol(viewName, documentURI);
        if (report != null && report.hasDefinitionLayouts()) {
            int line = ctx.name.getStart().getLine() - 1;
            int start = ctx.name.getStart().getCharPositionInLine();
            diagnostics.add(createDiagnostic(line, start, start + ctx.name.getText().length(),
                    "Layout configuration for the report '" + viewName + "' has been present multiple times. "
                            + "The quick view / detail view block should be present only in device configuration.",
                    DiagnosticsCodeRegistry.VIEW_LAYOUT_CONFIGURED_TWICE.code()));
        }
    }

    private static boolean isWebDeviceFile(URI documentURI) {
        if (documentURI == null || documentURI.getPath() == null) {
            return false;
        }
        java.nio.file.Path path = java.nio.file.Paths.get(documentURI.getPath());
        java.nio.file.Path file = path.getFileName();
        java.nio.file.Path parent = path.getParent();
        return file != null && file.toString().equalsIgnoreCase("web.ds")
                && parent != null && parent.getFileName() != null
                && parent.getFileName().toString().equalsIgnoreCase("devices");
    }

    private static void recordReportColumns(DeviceSpecificViewLayoutBlockMappingContext block, String viewName,
                                            FileContentsTracker fileContentsTracker, URI documentURI) {
        if (block.fieldMapping == null || viewName == null || documentURI == null || fileContentsTracker == null) {
            return;
        }
        AppSymbolTable app = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        if (app == null) {
            return;
        }
        for (ViewColumnDefContext colDef : block.fieldMapping.viewColumnDef()) {
            List<ViewColNameContext> parts = colDef.colName != null ? colDef.colName.viewColName() : null;
            if (parts == null || parts.isEmpty()) {
                continue;
            }
            StringBuilder column = new StringBuilder();
            for (ViewColNameContext part : parts) {
                if (part.identifier() == null) {
                    column = null;
                    break;
                }
                column.append(column.length() > 0 ? "." : "").append(part.identifier().getText());
            }
            if (column != null && column.length() > 0) {
                app.recordReference(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.REPORT_COLUMN,
                        documentURI, viewName + "." + column);
            }
        }
    }

    private static void validateLayoutFields(List<DeviceSpecificViewTypeContext> viewAttr,
                                              String viewName,
                                              ComponentNameContext nameCtx,
                                              FileContentsTracker fileContentsTracker,
                                              List<Diagnostic> diagnostics,
                                              URI documentURI) {
        fileContentsTracker.getSymbolTable().recordViewReference(documentURI, null, viewName);
        ReportSymbol reportSymbol = fileContentsTracker.getSymbolTable().getReportSymbol(viewName, documentURI);

        boolean hasSymbol = reportSymbol != null && !reportSymbol.isEmpty();

        com.zoho.deluge.langserver.v1.compiler.report.ViewValidation.validateLayoutRecordsPerRow(
                viewAttr, reportSymbol != null ? reportSymbol.getViewType() : null, diagnostics);
        AppSymbolTable appTable = hasSymbol
                ? fileContentsTracker.getSymbolTable().getAppForDocument(documentURI) : null;

        com.zoho.deluge.langserver.v1.compiler.report.ViewValidation.validateCustomLayoutUsage(viewAttr,
                reportSymbol != null ? reportSymbol.getCustomLayouts() : null,
                hasSymbol ? reportSymbol::getDeclaredColumn : null,
                reportSymbol != null ? reportSymbol.getParentFormName() : null,
                fileContentsTracker, diagnostics, documentURI);
        java.util.Set<String> usedCustomActions = new java.util.HashSet<>();
        java.util.Set<String> menuUsedCustomActions = new java.util.HashSet<>();
        for (DeviceSpecificViewTypeContext vs : viewAttr) {
            if (vs.layout == null) {
                continue;
            }

            boolean layoutTypeAttrFound = false;
            for (FormAttributeContext fa : vs.layout.formAttribute()) {
                if (fa.frmatt == null) { continue; }
                for (AttributeRuleContext ar : fa.frmatt) {
                    if (buildAttributeKey(ar.identifier()).equals("type")) {
                        layoutTypeAttrFound = true;
                        break;
                    }
                }
                if (layoutTypeAttrFound) { break; }
            }
            if (!layoutTypeAttrFound) {
                int sl = vs.layout.getStart().getLine() - 1;
                int si = vs.layout.getStart().getCharPositionInLine();
                int ei = si + vs.layout.getStart().getText().length();

            }

            for (DeviceSpecificViewLayoutBlockMappingContext block
                    : vs.layout.deviceSpecificViewLayoutBlockMapping()) {

                boolean datablockLayoutTypeFound = false;
                for (AttributeRuleContext ar : block.attributeRule()) {
                    if (buildAttributeKey(ar.identifier()).equals("layouttype")) {
                        datablockLayoutTypeFound = true;
                        break;
                    }
                }
                if (!datablockLayoutTypeFound) {
                    int sl = block.getStart().getLine() - 1;
                    int si = block.getStart().getCharPositionInLine();
                    int ei = si + block.getStart().getText().length();

                }

                recordReportColumns(block, viewName, fileContentsTracker, documentURI);
                if (!hasSymbol || block.fieldMapping == null) {
                    continue;
                }

                String relatedSubFormFieldName = null;
                for (AttributeRuleContext ar : block.attributeRule()) {
                    List<IdentifierContext> ids = ar.identifier();
                    if (ids.size() >= 2
                            && "related".equalsIgnoreCase(ids.get(0).getText())
                            && "field".equalsIgnoreCase(ids.get(1).getText())
                            && ar.labCon != null) {
                        relatedSubFormFieldName = ar.labCon.getText().trim();
                        break;
                    }
                }
                boolean isRelatedBlock = relatedSubFormFieldName != null;

                FormSymbol relatedFormSymbol = null;
                if (isRelatedBlock && appTable != null) {
                    String parentFormName = reportSymbol.getParentFormName();
                    if (documentURI != null) {
                        appTable.recordFieldReference(documentURI, parentFormName, relatedSubFormFieldName);
                    }
                    FormSymbol parentForm = appTable.getForm(parentFormName);
                    if (parentForm != null) {
                        FieldSymbol subFormField = parentForm.getField(relatedSubFormFieldName);
                        if (subFormField != null && subFormField.isSubFormField()) {
                            if (documentURI != null && subFormField.getLookupFormName() != null) {
                                appTable.recordFormReference(documentURI, subFormField.getLookupFormName());
                            }
                            relatedFormSymbol = ExpressionValidator.resolveSubFormSymbol(subFormField, appTable);
                        }
                    }
                }
                for (ViewColumnDefContext colDef : block.fieldMapping.viewColumnDef()) {
                    if (colDef.colName == null) {
                        continue;
                    }
                    List<ViewColNameContext> parts = colDef.colName.viewColName();
                    if (parts == null || parts.isEmpty()) {
                        continue;
                    }
                    ViewColNameContext firstPart = parts.get(0);
                    boolean isConstant = firstPart.DOUBLE_QOUTE_CONSTANT() != null;

                    String fieldName = null;
                    if (isConstant) {
                        String raw = firstPart.DOUBLE_QOUTE_CONSTANT().getText();
                        fieldName = raw.length() >= 2 ? raw.substring(1, raw.length() - 1) : raw;
                    } else {
                        StringBuilder sb = new StringBuilder();
                        for (int p = 0; p < parts.size(); p++) {
                            ViewColNameContext part = parts.get(p);
                            if (part.identifier() == null) { sb = null; break; }
                            if (p > 0) {
                                sb.append('.');
                            }
                            sb.append(part.identifier().getText());
                        }
                        fieldName = sb != null ? sb.toString() : null;
                    }
                    if (fieldName == null || fieldName.isEmpty()) {
                        continue;
                    }
                    ViewColNameContext lastPart = parts.get(parts.size() - 1);
                    int sl = firstPart.getStart().getLine() - 1;
                    int si = firstPart.getStart().getCharPositionInLine();
                    int ei = lastPart.getStop().getCharPositionInLine()
                            + lastPart.getStop().getText().length();
                    if (isConstant) {

                        if (!reportSymbol.hasCustomAction(fieldName)) {
                            diagnostics.add(createDiagnostic(sl, si, ei,
                                    "Custom action '" + fieldName
                                            + "' is not declared in view '" + viewName + "'",
                                    DIAG_CODE));
                        } else {
                            if(!reportSymbol.getCustomAction(fieldName).isVisible())
                            {
                                diagnostics.add(createDiagnostic(sl, si, ei,
                                        "Custom action '" + fieldName
                                                + "' is not declared in showable column in '" + viewName + "'",
                                        DIAG_CODE));
                            }
                            usedCustomActions.add(fieldName);
                        }
                    } else if (isRelatedBlock) {

                        if (relatedFormSymbol != null && documentURI != null && appTable != null) {
                            appTable.recordFieldReference(documentURI, relatedFormSymbol.getLinkName(), fieldName);
                        }
                        if (relatedFormSymbol != null && !relatedFormSymbol.hasField(fieldName)) {
                            diagnostics.add(createDiagnostic(sl, si, ei,
                                    "Field '" + fieldName + "' does not exist in subform '"
                                            + relatedSubFormFieldName + "'", DIAG_CODE));
                        }
                    } else {

                        if (!reportSymbol.hasColumn(fieldName)) {
                            diagnostics.add(createDiagnostic(sl, si, ei,
                                    "Field '" + fieldName + "' does not exist in view '"
                                            + viewName + "'", DIAG_CODE));
                        }
                    }
                }
            }

            validateSystemActionNames(vs, diagnostics);
            if (!hasSymbol) {
                continue;
            }

            List<DeviceSpecificViewPermissionContext> menuPermissions = new ArrayList<>();
            List<DeviceSpecificViewPermissionContext> actionPermissions = new ArrayList<>();
            if (vs.menu != null) {
                if (vs.menu.deviceSpecificViewMenuHeader() != null) {
                    menuPermissions.addAll(vs.menu.deviceSpecificViewMenuHeader().deviceSpecificViewPermission());
                }
                if (vs.menu.deviceSpecificViewMenuRecord() != null) {
                    menuPermissions.addAll(vs.menu.deviceSpecificViewMenuRecord().deviceSpecificViewPermission());
                }
            }
            if (vs.actions != null) {
                for (DeviceSpecificViewActionTypesContext actionType : vs.actions.deviceSpecificViewActionTypes()) {
                    actionPermissions.addAll(actionType.permissions);
                }
            }

            for (DeviceSpecificViewPermissionContext perm : menuPermissions) {
                CustomActionAttributeContext caa = perm.customActionAttribute();
                if (caa == null || caa.baseActName == null) {
                    continue;
                }
                String raw = caa.baseActName.getText();
                String actionName = raw.length() >= 2 ? raw.substring(1, raw.length() - 1) : raw;
                if (reportSymbol.hasCustomAction(actionName)) {
                    usedCustomActions.add(actionName);
                    menuUsedCustomActions.add(actionName);
                    Boolean isMenuAction = reportSymbol.isCustomActionMenuAction(actionName);
                    if (isMenuAction != null && !isMenuAction) {
                        int sl = caa.baseActName.getLine() - 1;
                        int si = caa.baseActName.getCharPositionInLine();
                        int ei = si + raw.length();
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "Custom action '" + actionName
                                        + "' is configured to show for each record, not in edit record menu",
                                DIAG_CODE));
                    }
                } else {
                    int sl = caa.baseActName.getLine() - 1;
                    int si = caa.baseActName.getCharPositionInLine();
                    int ei = si + raw.length();
                    diagnostics.add(createDiagnostic(sl, si, ei,
                            "Custom action '" + actionName
                                    + "' is not declared in view '" + viewName + "'",
                            DIAG_CODE));
                }
            }

            for (DeviceSpecificViewPermissionContext perm : actionPermissions) {
                CustomActionAttributeContext caa = perm.customActionAttribute();
                if (caa == null || caa.baseActName == null) {
                    continue;
                }
                String raw = caa.baseActName.getText();
                String actionName = raw.length() >= 2 ? raw.substring(1, raw.length() - 1) : raw;
                if (reportSymbol.hasCustomAction(actionName)) {
                    usedCustomActions.add(actionName);
                } else {
                    int sl = caa.baseActName.getLine() - 1;
                    int si = caa.baseActName.getCharPositionInLine();
                    int ei = si + raw.length();
                    diagnostics.add(createDiagnostic(sl, si, ei,
                            "Custom action '" + actionName
                                    + "' is not declared in view '" + viewName + "'",
                            DIAG_CODE));
                }
            }
        }

        if (hasSymbol && nameCtx != null) {
            for (String actionName : reportSymbol.getCustomActionNames()) {
                org.antlr.v4.runtime.Token anchor = nameCtx.getStart();
                int sl = anchor.getLine() - 1;
                int si = anchor.getCharPositionInLine();
                int ei = si + anchor.getText().length();
                if (!usedCustomActions.contains(actionName)) {
                    diagnostics.add(createDiagnostic(sl, si, ei,
                            "Custom action '" + actionName + "' declared on view '" + viewName
                                    + "' is not surfaced in this device UI's layout",
                            DIAG_CODE));
                } else {
                    Boolean isMenuAction = reportSymbol.isCustomActionMenuAction(actionName);
                    if (isMenuAction != null && isMenuAction
                            && !menuUsedCustomActions.contains(actionName)) {
                        diagnostics.add(createDiagnostic(sl, si, ei,
                                "Custom action '" + actionName + "' is configured to show in edit record menu"
                                        + " but is not declared in any menu(header/record) block",
                                DIAG_CODE));
                    }
                }
            }
        }
    }

    private static void validateSystemActionNames(DeviceSpecificViewTypeContext vs,
                                                  List<Diagnostic> diagnostics) {
        List<DeviceSpecificViewPermissionContext> permissions = new ArrayList<>();
        if (vs.menu != null) {
            if (vs.menu.deviceSpecificViewMenuHeader() != null) {
                permissions.addAll(vs.menu.deviceSpecificViewMenuHeader().deviceSpecificViewPermission());
            }
            if (vs.menu.deviceSpecificViewMenuRecord() != null) {
                permissions.addAll(vs.menu.deviceSpecificViewMenuRecord().deviceSpecificViewPermission());
            }
        }
        if (vs.actions != null) {
            for (DeviceSpecificViewActionTypesContext actionType : vs.actions.deviceSpecificViewActionTypes()) {
                permissions.addAll(actionType.permissions);
            }
        }
        for (DeviceSpecificViewPermissionContext perm : permissions) {
            ViewValidation.validateMenuPermission(perm, diagnostics);
        }
    }

    private static void validateViewAttributes(List<AttributeRuleContext> attrs,
                                                List<Diagnostic> diagnostics) {
        for (AttributeRuleContext attr : attrs) {
            if (attr.identifier() == null || attr.identifier().isEmpty() || attr.labCon == null) {
                continue;
            }
            String key = buildAttributeKey(attr.identifier());
            String raw = attr.labCon.getText();
            String value = stripQuotes(raw);

            if (LEGEND_LABEL.equals(key)) {
                if (!VALID_LEGEND_POSITIONS.contains(value.toUpperCase())) {
                    int line  = attr.labCon.getStart().getLine() - 1;
                    int start = attr.labCon.getStart().getCharPositionInLine();
                    int end   = start + raw.length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "Invalid legend position '" + value + "'. Valid values are: "
                            + "RIGHT, LEFT, TOPLEFT, TOPCENTER, TOPRIGHT, "
                            + "BOTTOMLEFT, BOTTOMCENTER, BOTTOMRIGHT, NONE.",
                            DIAG_CODE));
                }
            } else if (HIDE_LABEL.equals(key)) {
                String lowerVal = value.toLowerCase();
                if (!"true".equals(lowerVal) && !"false".equals(lowerVal)) {
                    int line  = attr.labCon.getStart().getLine() - 1;
                    int start = attr.labCon.getStart().getCharPositionInLine();
                    int end   = start + raw.length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "'hide' value must be a boolean (true or false).",
                            DIAG_CODE));
                }
            } else if (ICON_LABEL.equals(key)) {
                validateIconValue(attr.labCon, diagnostics);
            }
        }
    }

    public static void validateDeviceSpecificPageConfig(DeviceSpecificPageConfigContext ctx,
                                                         List<Diagnostic> diagnostics,
                                                         FileContentsTracker fileContentsTracker,
                                                         URI documentURI) {
        validateComponentName(ctx.name, "Page", diagnostics, fileContentsTracker, documentURI);
        if (ctx.frmAttr != null && ctx.frmAttr.frmatt != null) {
            for (AttributeRuleContext attr : ctx.frmAttr.frmatt) {
                if (attr.identifier() == null || attr.identifier().isEmpty() || attr.labCon == null) {
                    continue;
                }
                if (ICON_LABEL.equals(buildAttributeKey(attr.identifier()))) {
                    validateIconValue(attr.labCon, diagnostics);
                }
            }
        }
    }

    public static void validateDeviceSpecificChatConfig(DeviceSpecificChatConfigContext ctx,
                                                        List<Diagnostic> diagnostics,
                                                        FileContentsTracker fileContentsTracker,
                                                        URI documentURI) {
        validateComponentName(ctx.name, "Chat", diagnostics, fileContentsTracker, documentURI);
        if (ctx.chatAttr != null && ctx.chatAttr.frmatt != null) {
            for (AttributeRuleContext attr : ctx.chatAttr.frmatt) {
                if (attr.identifier() == null || attr.identifier().isEmpty() || attr.labCon == null) {
                    continue;
                }
                if (ICON_LABEL.equals(buildAttributeKey(attr.identifier()))) {
                    validateIconValue(attr.labCon, diagnostics);
                }
            }
        }
    }

    private static boolean isWebFile(URI documentURI) {
        return documentURI != null && documentURI.getPath() != null
                && documentURI.getPath().toLowerCase(java.util.Locale.ROOT)
                        .contains(CreatorApplicationDirectorySchema.segment(CreatorApplicationDirectorySchema.UI_WEB_DEVICE_DIR));
    }

    private static void validateConfigColorOptionsValues(List<AttributeRuleContext> rules,
                                                          List<Diagnostic> diagnostics,
                                                          String diagCode) {
        String typeValue  = null;
        String colorValue = null;
        AttributeRuleContext colorRule = null;

        for (AttributeRuleContext rule : rules) {
            List<IdentifierContext> ids = rule.identifier();
            if (ids == null || ids.isEmpty()) { continue; }
            String key = buildAttributeKey(ids);
            String rawValue = extractRawValue(rule.labCon);
            if ("type".equals(key)) {
                typeValue = rawValue;
            } else if ("color".equals(key)) {
                colorValue = rawValue;
                colorRule  = rule;
            }
        }

        boolean isCustomType = "custom".equalsIgnoreCase(typeValue);
        if (!isCustomType && colorValue != null && colorRule != null && !isNumericString(colorValue)) {
            boolean isPresetName = VALID_PRESET_COLOR_NAMES.contains(colorValue.toLowerCase());
            LabelcontentContext labCon = colorRule.labCon;
            int startLine  = labCon.getStart().getLine() - 1;
            int startIndex = labCon.getStart().getCharPositionInLine();
            int endIndex   = startIndex + labCon.getText().length();
            Diagnostic diag;
            if (isPresetName) {

                diag = createDiagnostic(startLine, startIndex, endIndex,
                        "Named preset color '" + colorValue + "' is not supported here "
                        + "Either set "
                        + "'type = custom' on this color options block, or replace '" + colorValue
                        + "' with its numeric preset index.",
                        diagCode);
            } else {
                diag = createDiagnostic(startLine, startIndex, endIndex,
                        "Invalid color value '" + colorValue
                        + "': expected a numeric preset color index. Set 'type = custom' "
                        + "to use a non-numeric color value.",
                        diagCode);
            }
            diagnostics.add(diag);
        }
    }

    private static boolean isNumericString(String s) {
        if (s == null || s.isEmpty()) { return false; }
        try {
            Integer.parseInt(s);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static String extractRawValue(LabelcontentContext labCon) {
        if (labCon == null) { return null; }
        String raw = labCon.getText();
        if (raw == null) { return null; }
        raw = raw.trim();
        if (raw.length() >= 2 && raw.charAt(0) == '"' && raw.charAt(raw.length() - 1) == '"') {
            raw = raw.substring(1, raw.length() - 1);
        }
        return raw;
    }

    private static void validateAttributeKeys(List<AttributeRuleContext> rules,
                                               Set<String> validKeys,
                                               String blockName,
                                               List<Diagnostic> diagnostics,
                                               String diagCode) {
        for (AttributeRuleContext rule : rules) {
            List<IdentifierContext> identifiers = rule.identifier();
            if (identifiers == null || identifiers.isEmpty()) {
                continue;
            }
            String key = buildAttributeKey(identifiers);
            if (!validKeys.contains(key)) {
                int startLine  = rule.getStart().getLine() - 1;
                int startIndex = rule.getStart().getCharPositionInLine();
                int endIndex   = getKeyEndIndex(identifiers);
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Unknown attribute '" + key + "' in '" + blockName + "' block.",
                        diagCode));
            }
        }
    }

    private static void validateAttributeContentListKeys(List<AttributeContentListRuleContext> rules,
                                                          Set<String> validKeys,
                                                          String blockName,
                                                          List<Diagnostic> diagnostics,
                                                          String diagCode) {
        for (AttributeContentListRuleContext rule : rules) {
            List<IdentifierContext> identifiers = rule.identifier();
            if (identifiers == null || identifiers.isEmpty()) {
                continue;
            }
            String key = buildAttributeKey(identifiers);
            if (!validKeys.contains(key)) {
                int startLine  = rule.getStart().getLine() - 1;
                int startIndex = rule.getStart().getCharPositionInLine();
                int endIndex   = getKeyEndIndex(identifiers);
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Unknown attribute '" + key + "' in '" + blockName + "' block.",
                        diagCode));
            }
        }
    }

    private static int getKeyEndIndex(List<IdentifierContext> identifiers) {
        IdentifierContext last = identifiers.get(identifiers.size() - 1);
        return last.getStop().getCharPositionInLine() + last.getText().length();
    }

    public static void validateDeviceCustomization(CustomizationContext ctx, List<Diagnostic> diagnostics,
            URI documentURI) {
        CustomAttrContext customAttr = ctx.customAttr();
        if (customAttr == null) {
            return;
        }

        for (CustomCSSContext cssCtx : customAttr.customCSS()) {
            validateAttributeKeys(cssCtx.attributeRule(), VALID_CUSTOM_CSS_KEYS,
                    "custom css", diagnostics, CUSTOMIZATION_DIAG_CODE);
        }

        for (CustomLogoContext logoCtx : customAttr.customLogo()) {
            validateAttributeKeys(logoCtx.attributeRule(), VALID_LOGO_KEYS,
                    "logo", diagnostics, CUSTOMIZATION_DIAG_CODE);
        }

        boolean isWebFile = isWebFile(documentURI);
        for (ColorOptionsContext colorCtx : customAttr.colorOptions()) {
            validateAttributeKeys(colorCtx.attributeRule(), VALID_COLOR_OPTIONS_KEYS,
                    "color options", diagnostics, CUSTOMIZATION_DIAG_CODE);
            if (isWebFile) {
                validateConfigColorOptionsValues(colorCtx.attributeRule(), diagnostics, CUSTOMIZATION_DIAG_CODE);
            }
        }

        for (CustomizeIconTypeContext iconTypeCtx : customAttr.customizeIconType()) {
            if (iconTypeCtx.WHOLE_NUMBER_CONSTANT() != null) {
                String value = iconTypeCtx.WHOLE_NUMBER_CONSTANT().getText();
                if (!VALID_ICON_TYPE_NUMERIC_VALUES.contains(value)) {
                    org.antlr.v4.runtime.Token tok = iconTypeCtx.WHOLE_NUMBER_CONSTANT().getSymbol();
                    int line  = tok.getLine() - 1;
                    int start = tok.getCharPositionInLine();
                    int end   = start + value.length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "Unrecognised icon type value '" + value + "'. "
                            + "Valid values: 1 (icon), 3 (text), 4 (image), 5 (url).",
                            CUSTOMIZATION_DIAG_CODE));
                }
            }
        }

        for (CustomIconContext iconCtx : customAttr.customIcon()) {
            validateCustomIcon(iconCtx, diagnostics, CUSTOMIZATION_DIAG_CODE);
        }

        for (LayoutCustomizationContext layoutCtx : customAttr.layoutCustomization()) {
            validateLayoutCustomization(layoutCtx, diagnostics, CUSTOMIZATION_DIAG_CODE);
        }
    }

    public static void validateDeviceCustomization(DeviceCustomizationContext ctx,
                                                    List<Diagnostic> diagnostics,
                                                    URI documentURI) {
        if (ctx == null) {
            return;
        }
        DeviceCustomAttrContext customAttr = ctx.deviceCustomAttr();
        if (customAttr == null) {
            return;
        }
        for (AttributeRuleContext attr : customAttr.attributeRule()) {
            if (attr.identifier() == null || attr.identifier().isEmpty()) {
                continue;
            }
            String key = buildAttributeKey(attr.identifier());
            if (!VALID_CUSTOMIZATION_KEYS.contains(key)) {
                int startLine  = attr.getStart().getLine() - 1;
                int startIndex = attr.getStart().getCharPositionInLine();
                int endIndex   = attr.identifier().get(attr.identifier().size() - 1).getStop()
                        .getCharPositionInLine()
                        + attr.identifier().get(attr.identifier().size() - 1).getText().length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Unknown customization attribute '" + key + "'. "
                        + "Valid attributes: colour, layout, font, style, new theme, labelplacement.",
                        DIAG_CODE));
            }
        }
        for (CustomCSSContext cssCtx : customAttr.customCSS()) {
            validateAttributeKeys(cssCtx.attributeRule(), VALID_CUSTOM_CSS_KEYS,
                    "custom css", diagnostics, DIAG_CODE);
        }

        for (CustomLogoContext logoCtx : customAttr.customLogo()) {
            validateAttributeKeys(logoCtx.attributeRule(), VALID_LOGO_KEYS,
                    "logo", diagnostics, DIAG_CODE);
        }

        for (LayoutCustomizationContext layoutCtx : customAttr.layoutCustomization()) {
            validateLayoutCustomization(layoutCtx, diagnostics, DIAG_CODE);
        }
        boolean isWebFile = isWebFile(documentURI);
        for (ColorOptionsContext colorCtx : customAttr.colorOptions()) {
            validateColorOptions(colorCtx, diagnostics, isWebFile);
        }

        boolean devHasValidLayout = customAttr.layoutCustomization().stream().anyMatch(lc -> {
            for (AttributeRuleContext a : lc.attributeRule()) {
                if (a.identifier() == null || a.identifier().isEmpty() || a.labCon == null) {
                    continue;
                }
                if ("theme".equals(buildAttributeKey(a.identifier()))) {
                    return VALID_THEME_NAMES.contains(stripQuotes(a.labCon.getText()).toLowerCase());
                }
            }
            return false;
        });
        boolean devHasOldColour = customAttr.attributeRule().stream().anyMatch(a -> {
            if (a.identifier() == null || a.identifier().isEmpty()) { return false; }
            return "colour".equals(buildAttributeKey(a.identifier()));
        });
        boolean devHasPresetColorOptions = customAttr.colorOptions().stream().anyMatch(co -> {
            boolean isCustomType = false;
            boolean hasColorAttr = false;
            for (AttributeRuleContext a : co.attributeRule()) {
                if (a.identifier() == null || a.identifier().isEmpty() || a.labCon == null) { continue; }
                String k = buildAttributeKey(a.identifier());
                if ("type".equals(k) && "custom".equalsIgnoreCase(stripQuotes(a.labCon.getText()))) {
                    isCustomType = true;
                }
                if ("color".equals(k)) { hasColorAttr = true; }
            }
            return !isCustomType && hasColorAttr;
        });
        if (!devHasValidLayout && !devHasOldColour && !devHasPresetColorOptions) {
            int errLine  = ctx.getStart().getLine() - 1;
            int errStart = ctx.getStart().getCharPositionInLine();
            int errEnd   = errStart + "customize".length();

        }

        if (!isWebFile(documentURI) || customAttr.getChildCount() == 0) {
            return;
        }
        boolean devHasCustomColorOptions = customAttr.colorOptions().stream().anyMatch(co ->
                co.attributeRule().stream().anyMatch(a -> a.identifier() != null && !a.identifier().isEmpty()
                        && a.labCon != null
                        && "type".equals(buildAttributeKey(a.identifier()))
                        && "custom".equalsIgnoreCase(stripQuotes(a.labCon.getText()))));
        if (!devHasOldColour && !devHasPresetColorOptions && !devHasCustomColorOptions) {
            int errLine  = ctx.getStart().getLine() - 1;
            int errStart = ctx.getStart().getCharPositionInLine();
            int errEnd   = errStart + "customize".length();

            diagnostics.add(createDiagnostic(errLine, errStart, errEnd,
                    "The web customize block must set a color. "
                    + "Add a 'color options' block with a color, for example color = \"1\".",
                    CUSTOMIZATION_DIAG_CODE));
        }
    }

    private static void validateLayoutCustomization(LayoutCustomizationContext ctx,
                                                     List<Diagnostic> diagnostics,
                                                     String diagCode) {
        for (AttributeRuleContext attr : ctx.attributeRule()) {
            if (attr.identifier() == null || attr.identifier().isEmpty()) {
                continue;
            }
            String key = buildAttributeKey(attr.identifier());
            if (!VALID_LAYOUT_CUSTOMIZATION_KEYS.contains(key)) {
                int startLine  = attr.getStart().getLine() - 1;
                int startIndex = attr.getStart().getCharPositionInLine();
                int endIndex   = attr.identifier().get(attr.identifier().size() - 1).getStop()
                        .getCharPositionInLine()
                        + attr.identifier().get(attr.identifier().size() - 1).getText().length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Unknown layout attribute '" + key + "'. Valid attributes: theme, variant.",
                        diagCode));
            } else if (attr.labCon != null) {
                String raw   = attr.labCon.getText();
                String value = stripQuotes(raw).toLowerCase();
                if ("theme".equals(key) && !VALID_THEME_NAMES.contains(value)) {
                    int line  = attr.labCon.getStart().getLine() - 1;
                    int start = attr.labCon.getStart().getCharPositionInLine();
                    int end   = start + raw.length();
                    Diagnostic diag = createDiagnostic(line, start, end,
                            "Unrecognised theme '" + stripQuotes(raw) + "'. "
                            + "Valid values: theme_1 through theme_12.",
                            diagCode);
                    diag.setSeverity(DiagnosticSeverity.Warning);
                    diagnostics.add(diag);
                } else if ("variant".equals(key) && !VALID_VARIANT_NAMES.contains(value)) {
                    int line  = attr.labCon.getStart().getLine() - 1;
                    int start = attr.labCon.getStart().getCharPositionInLine();
                    int end   = start + raw.length();
                    Diagnostic diag = createDiagnostic(line, start, end,
                            "Unrecognised variant '" + stripQuotes(raw) + "'. "
                            + "Valid values: variant_1, variant_2, variant_3.",
                            diagCode);
                    diag.setSeverity(DiagnosticSeverity.Warning);
                    diagnostics.add(diag);
                }
            }
        }
    }

    private static void validateDevicePreference(DevicePreferenceContext ctx,
                                                  List<Diagnostic> diagnostics)
    {

    }

    private static void validateCustomIcon(CustomIconContext ctx,
                                            List<Diagnostic> diagnostics,
                                            String diagCode) {
        validateAttributeKeys(ctx.attributeRule(), VALID_ICON_KEYS, "icon", diagnostics, diagCode);
        validateAttributeContentListKeys(ctx.attributeContentListRule(), VALID_ICON_KEYS, "icon", diagnostics, diagCode);
        for (AttributeRuleContext attr : ctx.attributeRule()) {
            if (attr.identifier() == null || attr.identifier().isEmpty() || attr.labCon == null) {
                continue;
            }
            String key = buildAttributeKey(attr.identifier());
            if ("type".equals(key)) {
                String raw   = attr.labCon.getText();
                String value = stripQuotes(raw).toLowerCase();
                if (!VALID_ICON_TYPE_VALUES.contains(value)) {
                    int line  = attr.labCon.getStart().getLine() - 1;
                    int start = attr.labCon.getStart().getCharPositionInLine();
                    int end   = start + raw.length();
                    diagnostics.add(createDiagnostic(line, start, end,
                            "Unrecognised icon type '" + stripQuotes(raw) + "'. "
                            + "Valid values: icon, text, image, url.",
                            diagCode));
                }
            }
        }
    }

    private static void validateColorOptions(ColorOptionsContext ctx,
                                              List<Diagnostic> diagnostics,
                                              boolean isWebFile) {
        for (AttributeRuleContext attr : ctx.attributeRule()) {
            if (attr.identifier() == null || attr.identifier().isEmpty()) {
                continue;
            }
            String key = buildAttributeKey(attr.identifier());
            if (!VALID_COLOR_OPTIONS_KEYS.contains(key)) {
                int startLine  = attr.getStart().getLine() - 1;
                int startIndex = attr.getStart().getCharPositionInLine();
                int endIndex   = attr.identifier().get(attr.identifier().size() - 1).getStop()
                        .getCharPositionInLine()
                        + attr.identifier().get(attr.identifier().size() - 1).getText().length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Unknown color options attribute '" + key + "'. "
                        + "Valid attributes: color, type, name, brandColor, headerColor, menuColor, "
                        + "subMenuColor, darkModeColor, navigationBackgroundColor.",
                        DIAG_CODE));
            } else if ("type".equals(key) && attr.labCon != null) {
                String raw   = attr.labCon.getText();
                String value = stripQuotes(raw).toLowerCase();
                if (!VALID_COLOR_TYPE_VALUES.contains(value)) {
                    int line  = attr.labCon.getStart().getLine() - 1;
                    int start = attr.labCon.getStart().getCharPositionInLine();
                    int end   = start + raw.length();
                    Diagnostic diag = createDiagnostic(line, start, end,
                            "Unrecognised color options type '" + stripQuotes(raw) + "'. "
                            + "Expected 'preset' or 'custom'.",
                            DIAG_CODE);
                    diag.setSeverity(DiagnosticSeverity.Warning);
                    diagnostics.add(diag);
                }
            }
        }
        if (isWebFile) {
            validateConfigColorOptionsValues(ctx.attributeRule(), diagnostics, DIAG_CODE);
        }
    }

    private static void validateComponentName(ComponentNameContext nameCtx, String componentType,
                                               List<Diagnostic> diagnostics,
                                               FileContentsTracker fileContentsTracker,
                                               URI documentURI) {
        if (nameCtx == null) {
            return;
        }
        String raw = nameCtx.getText();
        String name = stripQuotes(raw);
        if (name.isEmpty()) {
            int line  = nameCtx.getStart().getLine() - 1;
            int start = nameCtx.getStart().getCharPositionInLine();
            int end   = start + raw.length();
            diagnostics.add(createDiagnostic(line, start, end,
                    componentType + " name must not be empty.", DIAG_CODE));
            return;
        }
        if (fileContentsTracker == null || !fileContentsTracker.isWorkspaceLoaded()) {
            return;
        }
        boolean found;
        WorkspaceSymbolTable st = fileContentsTracker.getSymbolTable();
        switch (componentType) {
            case "Form":
                fileContentsTracker.getSymbolTable().recordFormReference(documentURI, name);
                found = st.formExists( WorkspaceSymbolTable.deriveAppNameFromPath(documentURI), name)
                        || st.getURIForFormNameInApp(name, documentURI) != null;
                break;
            case "View":
                fileContentsTracker.getSymbolTable().recordViewReference(documentURI, null, name);
                found = st.viewExistsInApp(name, documentURI);
                break;
            case "Page":
                fileContentsTracker.getSymbolTable().recordPageReference(documentURI, name);
                found = st.pageExistsInApp(name, documentURI);
                break;
            case "Chat":
                recordAppReference(fileContentsTracker, documentURI, com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.CHAT, name);
                found = st.chatExistsInApp(name, documentURI);
                break;
            default:
                return;
        }

        if (!found || !hasDeclaredSpelling(componentType, name, st, documentURI)) {
            int line  = nameCtx.getStart().getLine() - 1;
            int start = nameCtx.getStart().getCharPositionInLine();
            int end   = start + raw.length();
            diagnostics.add(createDiagnostic(line, start, end,
                    componentType + " '" + name + "' does not exist in the application.",
                    DIAG_CODE));
        }
    }

    private static boolean hasDeclaredSpelling(String componentType, String name,
                                               WorkspaceSymbolTable st, URI documentURI) {
        Set<String> declared;
        switch (componentType) {
            case "Form": declared = st.getFormNamesInApp(documentURI); break;
            case "View": declared = st.getViewNamesInApp(documentURI); break;
            case "Page": declared = st.getPageNamesInApp(documentURI); break;
            default:     return true;
        }
        return declared == null || declared.isEmpty() || declared.stream().anyMatch(name::equals);
    }

    private static String buildAttributeKey(List<IdentifierContext> identifiers) {
        StringBuilder sb = new StringBuilder();
        for (IdentifierContext id : identifiers) {
            sb.append(id.getText().toLowerCase());
        }
        return sb.toString();
    }

    private static void validateIconValue(LabelcontentContext labCon, List<Diagnostic> diagnostics) {
        String raw   = labCon.getText();
        String value = stripQuotes(raw);
        if (!VALID_ICON_NAMES.isEmpty() && !VALID_ICON_NAMES.contains(value)) {
            int line  = labCon.getStart().getLine() - 1;
            int start = labCon.getStart().getCharPositionInLine();
            int end   = start + raw.length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "Invalid icon '" + value + "'. Not a recognised icon name.", DIAG_CODE));
        }
    }

    private static boolean isValidLabelPlacementValue(String value) {
        for (String valid : VALID_LABEL_PLACEMENT_VALUES) {
            if (valid.equalsIgnoreCase(value)) {
                return true;
            }
        }
        return false;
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

    private static void recordAppReference(FileContentsTracker tracker, URI documentURI,
                                           com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind kind, String key) {
        var app = tracker != null ? tracker.getAppSymbolTable(documentURI) : null;
        if (app != null) {
            app.recordReference(kind, documentURI, key);
        }
    }
}
