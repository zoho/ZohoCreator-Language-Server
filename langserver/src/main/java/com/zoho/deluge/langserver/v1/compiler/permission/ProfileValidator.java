package com.zoho.deluge.langserver.v1.compiler.permission;

import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.validator.ExpressionValidator;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.ProfileFieldEntry;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.ProfileModuleEntry;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.ProfileSymbol;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AllFieldVisbilityContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ComponentNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.EnablePropContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldPermContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldPermissionsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.MapKeyValPairContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ModuleAttrContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ModuleEnabledContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ModulePermContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ModulePermissionsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ProfileContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ProfileDescriptionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ProfileNameContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ProfilePermissionsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ProfileTypeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ReportPermContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ReportPermissionsContext;

public final class ProfileValidator {

    private static final int MAX_NAME_LENGTH = 100;

    private static final Set<String> VALID_PERMISSION_KEYS = new HashSet<>(Arrays.asList(
            "Chat", "Predefined", "ApiAccess", "PIIAccess", "ePHIAccess"
    ));

    private static final Set<String> PREDEFINED_PROFILE_NAMES = new HashSet<>(Arrays.asList(
            "administrator", "member", "user", "customer", "developer",
            "read", "write", "add & read"
    ));

    private static final List<String> PREDEFINED_PROFILE_NAMES_EXACT = Arrays.asList(
            "Administrator", "Developer", "Member", "User", "Customer",
            "Read", "Write", "Add & Read"
    );

    private static final String TYPE_USERS_PERMISSIONS = "users_permissions";

    private static final String TYPE_CUSTOMER_PORTAL = "customer_portal";

    private static final String DIAG_CODE = DiagnosticsCodeRegistry.PROFILE_INVALID.code();

    private static final Set<String> PERMISSION_SYSTEM_FIELDS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "added_location", "modified_location",
                    "added_user_ip_address", "modified_user_ip_address",
                    "added_user", "modified_user",
                    "added_time", "modified_time",
                    "record_status", "zc_record_type"
            )));

    private static boolean isPermissionSystemField(String name) {
        return name != null && PERMISSION_SYSTEM_FIELDS.contains(name.toLowerCase());
    }

    private ProfileValidator() {}

    public static void validateProfile(ProfileContext ctx, List<Diagnostic> diagnostics,
                                        FileContentsTracker fileContentsTracker, URI documentURI) {
        validateProfileName(ctx, diagnostics);
        validateProfileDescription(ctx, diagnostics);
        for (ProfilePermissionsContext permCtx : ctx.profileAttr().profilePermissions()) {
            validatePermissionKeys(permCtx, diagnostics);
            validatePredefinedFlag(ctx, permCtx, diagnostics);
        }
        ModulePermissionsContext modulePerms = ctx.profileAttr().modulePermissions();
        if (modulePerms != null) {
            validateModulePermissions(modulePerms, diagnostics, fileContentsTracker, documentURI);
        }

        AppSymbolTable appSymbolTable = fileContentsTracker != null
                ? fileContentsTracker.getAppSymbolTable(documentURI)
                : null;
        populateProfileSymbol(ctx, documentURI, appSymbolTable);
    }

    private static void validateProfileName(ProfileContext ctx, List<Diagnostic> diagnostics) {
        List<ProfileNameContext> profileNames = ctx.profileAttr().profileName();
        if (profileNames == null || profileNames.isEmpty()) {

            ComponentNameContext nameCtx = ctx.componentName();
            if (nameCtx != null) {
                int line  = nameCtx.getStart().getLine() - 1;
                int start = nameCtx.getStart().getCharPositionInLine();
                int end   = start + nameCtx.getText().length();
                diagnostics.add(createDiagnostic(line, start, end,
                        "Profile must have a 'name' attribute.",
                        DIAG_CODE));
            }
            return;
        }
        for (ProfileNameContext nameCtx : profileNames) {
            Token token = nameCtx.DOUBLE_QOUTE_CONSTANT().getSymbol();
            String raw   = token.getText();
            String name  = stripQuotes(raw);
            int line     = token.getLine() - 1;
            int start    = token.getCharPositionInLine();
            int end      = start + raw.length();

            if (name.isEmpty()) {
                diagnostics.add(createDiagnostic(line, start, end,
                        "Profile name must not be empty.", DIAG_CODE));
            } else if (name.length() > MAX_NAME_LENGTH) {
                diagnostics.add(createDiagnostic(line, start, end,
                        "Profile name must not exceed " + MAX_NAME_LENGTH + " characters.",
                        DIAG_CODE));
            }
        }
    }

    private static void validateProfileDescription(ProfileContext ctx, List<Diagnostic> diagnostics) {
        if (isPredefinedProfile(ctx)) {
            return;
        }
        List<ProfileDescriptionContext> descs = ctx.profileAttr().profileDescription();
        if (descs == null || descs.isEmpty()) {

            ComponentNameContext nameCtx = ctx.componentName();
            if (nameCtx != null) {
                int line  = nameCtx.getStart().getLine() - 1;
                int start = nameCtx.getStart().getCharPositionInLine();
                int end   = start + nameCtx.getText().length();
                diagnostics.add(createDiagnostic(line, start, end,
                        "Custom profile must have a 'description' attribute.",
                        DIAG_CODE));
            }
        }
    }

    public static void validateProfileDuplicates(List<ProfileContext> profiles,
                                                  List<Diagnostic> diagnostics) {
        Set<String> userProfileNames = new HashSet<>();
        Set<String> portalProfileNames = new HashSet<>();

        for (ProfileContext ctx : profiles) {
            String profileName = extractProfileName(ctx);
            String profileType = extractProfileType(ctx);
            if (profileName == null || profileType == null) {
                continue;
            }
            String lowerName = profileName.toLowerCase();
            String lowerType = profileType.toLowerCase();

            ComponentNameContext nameCtx = ctx.componentName();
            int line  = nameCtx != null ? nameCtx.getStart().getLine() - 1 : 0;
            int start = nameCtx != null ? nameCtx.getStart().getCharPositionInLine() : 0;
            int end   = nameCtx != null ? start + nameCtx.getText().length() : 0;

            if ("developer".equals(lowerName)) {
                diagnostics.add(createDiagnostic(line, start, end,
                        "Profile name 'developer' is restricted.",
                        DIAG_CODE));
                continue;
            }

            Set<String> nameSet = TYPE_USERS_PERMISSIONS.equals(lowerType) ? userProfileNames
                    : TYPE_CUSTOMER_PORTAL.equals(lowerType) ? portalProfileNames
                    : null;
            if (nameSet != null && !nameSet.add(lowerName)) {
                diagnostics.add(createDiagnostic(line, start, end,
                        "Duplicate profile name '" + profileName
                        + "' for type '" + profileType + "'.", DIAG_CODE));
            }
        }
    }

    private static void validatePredefinedFlag(ProfileContext ctx, ProfilePermissionsContext permCtx,
                                               List<Diagnostic> diagnostics) {
        if (permCtx.jsonExpr() == null) {
            return;
        }
        String name = extractProfileName(ctx);
        if (name == null || PREDEFINED_PROFILE_NAMES_EXACT.contains(name)) {
            return;
        }
        for (MapKeyValPairContext pair : permCtx.jsonExpr().mapKeyValPair()) {
            if (pair.expression() == null || pair.booleanExpression() == null
                    || !"Predefined".equals(stripQuotes(pair.expression().getText()))
                    || !"true".equalsIgnoreCase(pair.booleanExpression().getText())) {
                continue;
            }
            Token valueToken = pair.booleanExpression().getStart();
            int line  = valueToken.getLine() - 1;
            int start = valueToken.getCharPositionInLine();
            int end   = start + pair.booleanExpression().getText().length();
            diagnostics.add(createDiagnostic(line, start, end,
                    "'" + name + "' is not a predefined profile. Predefined profiles are "
                    + String.join(", ", PREDEFINED_PROFILE_NAMES_EXACT)
                    + " (case-sensitive). Set Predefined to false for a custom profile.",
                    DIAG_CODE));
        }
    }

    private static void validatePermissionKeys(ProfilePermissionsContext ctx,
                                                List<Diagnostic> diagnostics) {
        if (ctx.jsonExpr() == null) {
            return;
        }
        for (MapKeyValPairContext pair : ctx.jsonExpr().mapKeyValPair()) {
            if (pair.expression() == null) {
                continue;
            }
            String raw = pair.expression().getText();
            String key = stripQuotes(raw);
            if (!VALID_PERMISSION_KEYS.contains(key)) {
                int line  = pair.expression().getStart().getLine() - 1;
                int start = pair.expression().getStart().getCharPositionInLine();
                int end   = start + raw.length();
                diagnostics.add(createDiagnostic(line, start, end,
                        "Unknown permission key '" + key + "'. "
                        + "Valid keys are: Chat, Predefined, ApiAccess, PIIAccess, ePHIAccess.",
                        DIAG_CODE));
            }
        }
    }

    private static void validateModulePermissions(ModulePermissionsContext ctx,
                                                   List<Diagnostic> diagnostics,
                                                   FileContentsTracker fileContentsTracker,
                                                   URI documentURI) {
        for (ModulePermContext modulePerm : ctx.modulePerm()) {
            String formName = stripQuotes(modulePerm.name.getText());

            if (!formName.isEmpty() && fileContentsTracker != null) {

                fileContentsTracker.getSymbolTable().recordFormReference(documentURI, formName);
                fileContentsTracker.getSymbolTable().recordPageReference(documentURI, formName);
                fileContentsTracker.getSymbolTable().recordViewReference(documentURI, null, formName);
            }

            for (ModuleAttrContext attrCtx : modulePerm.moduleAttr()) {
                if (attrCtx.reportPermissions() != null) {
                    validateReportPermissions(attrCtx.reportPermissions(), formName,
                            diagnostics, fileContentsTracker, documentURI);
                }
                if (attrCtx.fieldPermissions() != null) {
                    validateFieldPermissions(attrCtx.fieldPermissions(), formName,
                            diagnostics, fileContentsTracker, documentURI);
                }
            }
        }
    }

    private static void validateReportPermissions(ReportPermissionsContext ctx, String formName,
                                                   List<Diagnostic> diagnostics,
                                                   FileContentsTracker fileContentsTracker,
                                                   URI documentURI) {
        if (fileContentsTracker == null || formName.isEmpty()) {
            return;
        }
        Set<String> viewNames = fileContentsTracker.getSymbolTable().getViewNamesForForm(formName, documentURI);
        if (viewNames == null) {

            return;
        }
        for (ReportPermContext reportPerm : ctx.reportPerm()) {
            String raw        = reportPerm.name.getText();
            String reportName = stripQuotes(raw);
            if (!reportName.isEmpty()) {
                fileContentsTracker.getSymbolTable().recordViewReference(documentURI, formName, reportName);
            }
            if (!reportName.isEmpty() && !viewNames.contains(reportName)) {
                int startLine  = reportPerm.name.getStart().getLine() - 1;
                int startIndex = reportPerm.name.getStart().getCharPositionInLine();
                int endIndex   = startIndex + raw.length();
                diagnostics.add(createDiagnostic(startLine, startIndex, endIndex,
                        "Report/view '" + reportName + "' does not exist in form '"
                        + formName + "'.", DIAG_CODE));
            }
        }
    }

    private static void validateFieldPermissions(FieldPermissionsContext ctx, String formName,
                                                  List<Diagnostic> diagnostics,
                                                  FileContentsTracker fileContentsTracker,
                                                  URI documentURI) {
        if (fileContentsTracker == null || formName == null || formName.isEmpty()) {
            return;
        }
        for (FieldPermContext fieldPerm : ctx.fieldPerm()) {
            String fieldName = stripQuotes(fieldPerm.name.getText());

            if (!fieldName.isEmpty()
                    && !ExpressionValidator.isCreatorSystemField(fieldName)
                    && !isPermissionSystemField(fieldName)) {
                fileContentsTracker.getSymbolTable().recordFieldReference(documentURI, formName, fieldName);
            }
        }
    }

    static void populateProfileSymbol(ProfileContext ctx, URI sourceUri,
                                       AppSymbolTable appSymbolTable) {
        if (ctx == null || appSymbolTable == null) {
            return;
        }

        String profileLinkName = ctx.componentName() != null
                ? stripQuotes(ctx.componentName().getText().trim()) : "";
        String displayName  = extractProfileName(ctx);
        String profileType  = extractProfileType(ctx);

        ProfileSymbol symbol = new ProfileSymbol(profileLinkName, displayName,
                profileType, sourceUri);

        ModulePermissionsContext modulePerms = ctx.profileAttr().modulePermissions();
        if (modulePerms != null) {
            for (ModulePermContext modulePerm : modulePerms.modulePerm()) {
                String moduleName = stripQuotes(modulePerm.name.getText());

                Set<String> enabledPerms    = new LinkedHashSet<>();
                boolean     allFieldsVisible = true;
                Map<String, ProfileFieldEntry> fields = new LinkedHashMap<>();

                for (ModuleAttrContext attrCtx : modulePerm.moduleAttr()) {

                    ModuleEnabledContext enabledCtx = attrCtx.moduleEnabled();
                    if (enabledCtx != null) {
                        for (EnablePropContext ep : enabledCtx.enableProp()) {
                            enabledPerms.add(ep.getText().toLowerCase());
                        }
                    }

                    AllFieldVisbilityContext visCtx = attrCtx.allFieldVisbility();
                    if (visCtx != null && visCtx.BOOLEAN_CONSTANT() != null) {
                        allFieldsVisible = "true".equalsIgnoreCase(
                                visCtx.BOOLEAN_CONSTANT().getText());
                    }

                    FieldPermissionsContext fpCtx = attrCtx.fieldPermissions();
                    if (fpCtx != null) {
                        for (FieldPermContext fp : fpCtx.fieldPerm()) {
                            String fieldName = stripQuotes(fp.name.getText());
                            boolean visible  = true;
                            boolean readOnly = false;

                            if (fp.jsonExpr() != null) {
                                for (MapKeyValPairContext pair : fp.jsonExpr().mapKeyValPair()) {
                                    if (pair.expression() == null) {
                                        continue;
                                    }
                                    String key = stripQuotes(pair.expression().getText());
                                    String val = pair.booleanExpression() != null
                                            ? pair.booleanExpression().getText() : "";
                                    if ("visibility".equalsIgnoreCase(key)) {
                                        visible = "true".equalsIgnoreCase(val);
                                    } else if ("read_only".equalsIgnoreCase(key)) {
                                        readOnly = "true".equalsIgnoreCase(val);
                                    }
                                }
                            }
                            fields.put(fieldName.toLowerCase(),
                                    new ProfileFieldEntry(fieldName, visible, readOnly));
                        }
                    }
                }

                symbol.putModule(new ProfileModuleEntry(moduleName, enabledPerms,
                        allFieldsVisible, fields));
            }
        }

        appSymbolTable.putProfile(symbol);
    }

    static String extractRoleNameFromUri(URI uri) {
        if (uri == null) {
            return null;
        }
        String path = uri.getPath();
        if (path == null || !path.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
            return null;
        }
        int lastSlash = path.lastIndexOf('/');
        if (lastSlash < 0) {
            return null;
        }
        String fileName = path.substring(lastSlash + 1);
        return fileName.substring(0, fileName.length() - 3);
    }

    static URI computeRolesUri(URI uri) {
        if (uri == null) {
            return null;
        }
        String path = uri.getPath();
        if (path == null) {
            return null;
        }
        String permissionsSegment = CreatorApplicationDirectorySchema.segment(CreatorApplicationDirectorySchema.PERMISSIONS_DIR);
        int permissionsIdx = path.toLowerCase(java.util.Locale.ROOT).lastIndexOf(permissionsSegment);
        if (permissionsIdx < 0) {
            return null;
        }
        String rolesPath = path.substring(0, permissionsIdx + permissionsSegment.length())
                + CreatorApplicationDirectorySchema.ROLES_DS_FILENAME;
        try {
            return new URI(uri.getScheme(), uri.getAuthority(), rolesPath,
                    uri.getQuery(), uri.getFragment());
        } catch (Exception e) {
            return null;
        }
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

    private static boolean isPredefinedProfile(ProfileContext ctx) {

        String name = extractProfileName(ctx);
        if (name != null && PREDEFINED_PROFILE_NAMES.contains(name.toLowerCase())) {
            return true;
        }

        for (ProfilePermissionsContext permCtx : ctx.profileAttr().profilePermissions()) {
            if (permCtx.jsonExpr() == null) {
                continue;
            }
            for (MapKeyValPairContext pair : permCtx.jsonExpr().mapKeyValPair()) {
                if (pair.expression() == null) {
                    continue;
                }
                String key = stripQuotes(pair.expression().getText());

            }
        }
        return false;
    }

    static String extractProfileName(ProfileContext ctx) {
        List<ProfileNameContext> profileNames = ctx.profileAttr().profileName();
        if (profileNames == null || profileNames.isEmpty()) {
            return null;
        }
        Token token = profileNames.get(0).DOUBLE_QOUTE_CONSTANT().getSymbol();
        return stripQuotes(token.getText());
    }

    static String extractProfileType(ProfileContext ctx) {
        List<ProfileTypeContext> types = ctx.profileAttr().profileType();
        if (types == null || types.isEmpty() || types.get(0).PROFILETYPES() == null) {
            return null;
        }
        return types.get(0).PROFILETYPES().getText();
    }
}
