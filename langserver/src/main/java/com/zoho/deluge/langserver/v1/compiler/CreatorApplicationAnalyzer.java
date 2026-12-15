package com.zoho.deluge.langserver.v1.compiler;

import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import com.zoho.deluge.langserver.v1.compiler.app.AppAttributeValidator;
import com.zoho.deluge.langserver.v1.compiler.device.UiDeviceConfigValidator;
import com.zoho.deluge.langserver.v1.compiler.form.FormActionValidator;
import com.zoho.deluge.langserver.v1.compiler.form.FormValidation;
import com.zoho.deluge.langserver.v1.compiler.library.AppVariableValidator;
import com.zoho.deluge.langserver.v1.compiler.localization.TranslationValidator;
import com.zoho.deluge.langserver.v1.compiler.permission.ProfileValidator;
import com.zoho.deluge.langserver.v1.compiler.permission.RolesValidator;
import com.zoho.deluge.langserver.v1.compiler.report.ReportsValidation;
import com.zoho.deluge.langserver.v1.compiler.report.ViewValidation;
import com.zoho.deluge.langserver.v1.compiler.workflow.BatchWorkflowValidator;
import com.zoho.deluge.langserver.v1.compiler.library.CustomApiValidator;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ApiDefContext;
import com.zoho.deluge.langserver.v1.compiler.workflow.WorkflowValidator;
import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;
import com.zoho.deluge.langserver.v1.compiler.workflow.WorkflowScriptValidator;
import com.zoho.deluge.langserver.v1.compiler.page.PageValidation;
import java.util.HashSet;
import java.util.Set;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AllReportsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppAttributeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.BatchWorkflowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ConnectionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ConnectionsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CustomizationContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceCustomizationContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSectionConfigContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificChatConfigContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificPageConfigContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificFormConfigContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificViewConfigContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ProfileContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.RolesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.TranslationContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificComponentsConfigContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSpecificMenuContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DeviceSystemComponentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppVariablesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ChatContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.AppWorkFlowsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.CalendarViewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ChartViewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldDefContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.UpdateMultiColumnStatementContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FieldActionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormActionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormAttributeContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OnAddRowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OnDeleteRowContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OnUpdateContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.OnUserInputContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SubFormActionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FormFieldsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ListGridSumViewContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.NewreportContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.FunctionDefinitionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.PagesContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ReportContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.SectionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ShareContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.UserDefinedCustomLanguageFunctionsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.UserDefinedFunctionsContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParserBaseVisitor;

public class CreatorApplicationAnalyzer extends DelugeV1ApplicationParserBaseVisitor<Void> {

    private final List<Diagnostic> diagnostics;
    private final FileContentsTracker fileContentsTracker;
    private final URI documentURI;
    private boolean formDefinitionChanged = false;
    private boolean formNameChanged = false;
    private String oldFormName = null;

    private Set<String> removedFieldNames = java.util.Collections.emptySet();

    private Set<String> changedFieldNames = java.util.Collections.emptySet();

    private String changedFormName = null;

    private boolean fieldSetChanged = false;

    private String renamedPageOldName = null;

    private String renamedPageNewName = null;

    private boolean permissionDefinitionChanged = false;

    private Set<String> changedRoleNames = java.util.Collections.emptySet();

    private Set<String> changedProfileNames = java.util.Collections.emptySet();

    public CreatorApplicationAnalyzer(List<Diagnostic> diagnostics,
                                      FileContentsTracker fileContentsTracker, URI documentURI) {
        this.diagnostics = diagnostics;
        this.fileContentsTracker = fileContentsTracker;
        this.documentURI = documentURI;
    }

    public boolean isFormDefinitionChanged() {
        return formDefinitionChanged;
    }

    public boolean isFormNameChanged() {
        return formNameChanged;
    }

    public String getOldFormName() {
        return oldFormName;
    }

    public Set<String> getChangedFieldNames() {
        return changedFieldNames;
    }

    public Set<String> getRemovedFieldNames() {
        return removedFieldNames;
    }

    public String getChangedFormName() {
        return changedFormName;
    }

    public String getRenamedPageOldName() {
        return renamedPageOldName;
    }

    public String getRenamedPageNewName() {
        return renamedPageNewName;
    }

    public boolean isPermissionDefinitionChanged() {
        return permissionDefinitionChanged;
    }

    public Set<String> getChangedRoleNames() {
        return changedRoleNames;
    }

    public Set<String> getChangedProfileNames() {
        return changedProfileNames;
    }

    @Override
    public Void visitForm(FormContext ctx) {

        oldFormName = fileContentsTracker.getSymbolTable().getFormName(documentURI);

        boolean nameChanged = FormValidation.isFormNameChanged(ctx, fileContentsTracker, documentURI);

        populateFormSymbol(ctx);

        FormValidation.validateForm(ctx, diagnostics, fileContentsTracker, documentURI);
        com.zoho.deluge.langserver.v1.compiler.form.IntegrationFormValidator.validate(ctx,
                fileContentsTracker.getSymbolTable().getAppForDocument(documentURI), documentURI, diagnostics);
        formDefinitionChanged = nameChanged || fieldSetChanged;
        formNameChanged = nameChanged;

        return visitChildren(ctx);
    }

    private void populateFormSymbol(FormContext ctx) {
        WorkspaceSymbolTable symbolTable = fileContentsTracker.getSymbolTable();
        if (symbolTable == null || ctx.componentName() == null) {
            return;
        }
        String formName = ctx.componentName().getText();

        if (formName.length() >= 2 && formName.charAt(0) == '"' && formName.charAt(formName.length() - 1) == '"') {
            formName = formName.substring(1, formName.length() - 1);
        }
        if (formName.isEmpty()) {
            return;
        }

        AppSymbolTable appTable = symbolTable.getAppForDocument(documentURI);
        if (appTable == null) {

            String appName = deriveAppName(documentURI);
            if (appName == null) {
                appName = "__default__";
            }
            appTable = symbolTable.getOrCreateApp(appName);
        }

        FormSymbol formSymbol = new FormSymbol(documentURI, formName);
        if (ctx.componentName() != null) {
            org.antlr.v4.runtime.Token nameToken = ctx.componentName().getStart();
            int nameLine  = nameToken.getLine() - 1;
            int nameStart = nameToken.getCharPositionInLine();
            int nameEnd   = nameStart + ctx.componentName().getText().length();
            formSymbol.setDeclarationRange(new Range(
                    new Position(nameLine, nameStart), new Position(nameLine, nameEnd)));
        }

        boolean stateless = false;

        boolean integration = false;
        String datasourceName = null;
        if (ctx.frmAttr != null) {
            for (var attrRule : ctx.frmAttr.frmatt) {
                StringBuilder key = new StringBuilder();
                attrRule.identifier().forEach(id -> key.append(id.getText().toLowerCase()));
                if ("storedatainzc".equals(key.toString()) && attrRule.labCon != null
                        && "false".equalsIgnoreCase(attrRule.labCon.getText().trim())) {
                    stateless = true;
                }
                if ("datasource".equals(key.toString())) {
                    integration = true;
                    if (attrRule.labCon != null && datasourceName == null) {
                        datasourceName = attrRule.labCon.getText().trim();
                    }
                }
            }
        }
        formSymbol.setStateless(stateless);
        formSymbol.setIntegration(integration);
        formSymbol.setDatasourceName(datasourceName);

        if (ctx.frmAttr != null) {
            for (var attrRule : ctx.frmAttr.frmatt) {
                if (!attrRule.identifier().isEmpty()
                        && "displayname".equalsIgnoreCase(attrRule.identifier().get(0).getText())
                        && attrRule.labCon != null) {
                    String dn = stripQuotes(attrRule.labCon.getText().trim());
                    if (!dn.isEmpty()) {
                        formSymbol.setDisplayName(dn);
                    }
                    break;
                }
            }
        }

        Map<String, FieldSymbol> fieldMap = new HashMap<>();
        if (ctx.col != null) {
            for (FormFieldsContext col : ctx.col) {
                for (FieldDefContext fieldDef : col.fld) {
                    FieldSymbol fieldSym = buildFieldSymbol(fieldDef);
                    if (fieldSym != null) {
                        fieldMap.put(fieldSym.getLinkName(), fieldSym);

                        if (fieldSym.isLookup()) {
                            formSymbol.addLookupTarget(fieldSym.getLookupFormName());
                        }
                    }
                }
            }
        }
        if (datasourceName != null && appTable.getDatasource(datasourceName) != null) {
            appTable.getDatasource(datasourceName).addHiddenFieldsTo(fieldMap);
        }
        formSymbol.setFields(fieldMap);

        java.util.Set<String> templateNames = new java.util.HashSet<>();
        collectTemplateNames(ctx, templateNames);
        collectSplitTemplateNames(documentURI, templateNames);
        formSymbol.setTemplateNames(templateNames);

        FormSymbol existing = appTable.getFormByUri(documentURI);
        if (existing == null) {
            existing = appTable.getForm(formName);
        }

        for (Map.Entry<String, FormSymbol> e : new HashSet<>(appTable.getForms().entrySet())) {
            FormSymbol other = e.getValue();
            if (other != null && documentURI.equals(other.getSourceUri())
                    && !e.getKey().equalsIgnoreCase(formName)) {
                appTable.getReferenceIndex().renameFormKeys(e.getKey(), formName);
                appTable.removeForm(e.getKey());
            }
        }

        Set<String> oldFieldNames = (existing != null && !existing.getFieldNames().isEmpty())
                ? copyOfNames(existing.getFieldNames()) : java.util.Collections.emptySet();
        Map<String, String> oldSignatures = (existing != null) ? fieldSignatures(existing)
                : java.util.Collections.emptyMap();
        String referenceFormName = (existing != null) ? existing.getLinkName() : formName;
        if (existing != null) {

            formSymbol.copyViewRegistrationsFrom(existing);
            if (!formName.equalsIgnoreCase(existing.getLinkName())) {

                appTable.getReferenceIndex().renameFormKeys(existing.getLinkName(), formName);
                appTable.removeForm(existing.getLinkName());
            }
        }

        appTable.putForm(formSymbol);

        Set<String> newFieldNames = formSymbol.getFieldNames();
        if (!oldFieldNames.isEmpty() || !newFieldNames.isEmpty()) {
            Set<String> removed = new HashSet<>(oldFieldNames);
            removed.removeAll(newFieldNames);
            Set<String> added = new HashSet<>(newFieldNames);
            added.removeAll(oldFieldNames);
            if (!removed.isEmpty()) {
                removedFieldNames = removed;

                changedFormName = formName.toLowerCase();
            }
            if (!removed.isEmpty() || !added.isEmpty()) {
                fieldSetChanged = true;
            }
            if (!added.isEmpty()) {

                Set<String> merged = new HashSet<>(changedFieldNames);
                merged.addAll(added);
                changedFieldNames = merged;
                changedFormName = formName.toLowerCase();
            }
        }

        if (existing != null && !existing.isFromWorkspaceScan() && !oldSignatures.isEmpty()) {
            Map<String, String> newSignatures = fieldSignatures(formSymbol);
            Set<String> changed = new HashSet<>();
            for (Map.Entry<String, String> e : newSignatures.entrySet()) {
                String before = oldSignatures.get(e.getKey());
                boolean isTemplate = e.getKey().startsWith(TEMPLATE_KEY_PREFIX);
                if ((before == null && isTemplate) || (before != null && !before.equals(e.getValue()))) {
                    changed.add(e.getKey());
                }
            }
            for (String k : oldSignatures.keySet()) {
                if (k.startsWith(TEMPLATE_KEY_PREFIX) && !newSignatures.containsKey(k)) {
                    changed.add(k);
                }
            }
            if (!changed.isEmpty()) {
                Set<String> merged = new HashSet<>(changedFieldNames);
                merged.addAll(changed);
                changedFieldNames = merged;
                changedFormName = formName.toLowerCase();
                fieldSetChanged = true;
            }
        }
    }

    public static final String TEMPLATE_KEY_PREFIX = "template:";

    private static Map<String, String> fieldSignatures(FormSymbol form) {
        Map<String, String> sig = new java.util.HashMap<>();
        for (FieldSymbol f : form.getFields().values()) {
            StringBuilder sb = new StringBuilder()
                    .append(f.getFieldType()).append('|')
                    .append(f.getLookupFormName()).append('|')
                    .append(f.getLookupFieldName()).append('|')
                    .append(new java.util.TreeSet<>(f.getCompositeSubFields()));
            if (f.hasInlineSubFormFields()) {
                java.util.TreeMap<String, String> sub = new java.util.TreeMap<>();
                for (Map.Entry<String, FieldSymbol> e : f.getInlineSubFormFields().entrySet()) {
                    sub.put(e.getKey(), e.getValue().getFieldType());
                }
                sb.append('|').append(sub);
            }
            sig.put(f.getLinkName(), sb.toString());
        }
        for (String t : form.getTemplateNames()) {
            sig.put(TEMPLATE_KEY_PREFIX + t, "");
        }
        return sig;
    }

    private FieldSymbol buildFieldSymbol(FieldDefContext ctx) {
        if (ctx.fieldName == null) {
            return null;
        }
        String linkName = ctx.fieldName.getText();
        if (linkName.length() >= 2 && linkName.charAt(0) == '"' && linkName.charAt(linkName.length() - 1) == '"') {
            linkName = linkName.substring(1, linkName.length() - 1);
        }
        linkName = linkName.trim();
        if (linkName.isEmpty()) {
            return null;
        }

        String fieldType = extractFieldType(ctx);
        String lookupFormName = extractLookupFormName(ctx);
        String displayName = null;
        String lookupDisplayFormat = null;
        for (var fieldAttr : ctx.fieldAttr()) {
            if (fieldAttr.attributeRule() != null) {
                var attrRule = fieldAttr.attributeRule();
                if (!attrRule.identifier().isEmpty()
                        && "displayname".equalsIgnoreCase(attrRule.identifier().get(0).getText())
                        && attrRule.labCon != null) {
                    displayName = stripQuotes(attrRule.labCon.getText().trim());
                }
            }
            if (fieldAttr.lookupDisplayFormat() != null) {
                var ldf = fieldAttr.lookupDisplayFormat();
                if (ldf.dispOpt != null) {
                    lookupDisplayFormat = "[" + ldf.dispOpt.getText() + "]";
                }
            }
        }
        boolean required = extractRequired(ctx);
        boolean multiFile = isMultiFile(ctx);
        boolean isZia = ctx.fieldAttr().stream().anyMatch(fa -> fa.ziaDef() != null);
        boolean isEncrypted = ctx.fieldAttr().stream()
                .filter(fa -> fa.attributeRule() != null)
                .anyMatch(fa -> {
                    var ar = fa.attributeRule();
                    return !ar.identifier().isEmpty()
                            && "isencrypted".equalsIgnoreCase(ar.identifier().get(0).getText())
                            && ar.labCon != null
                            && "true".equalsIgnoreCase(stripQuotes(ar.labCon.getText().trim()));
                });

        org.antlr.v4.runtime.Token nameToken = ctx.fieldName.getStart();
        int fieldLine  = nameToken.getLine() - 1;
        int fieldStart = nameToken.getCharPositionInLine();
        int fieldEnd   = fieldStart + ctx.fieldName.getText().length();
        Range fieldRange = new Range(
                new Position(fieldLine, fieldStart), new Position(fieldLine, fieldEnd));

        FieldSymbol sym = new FieldSymbol(linkName, fieldType, displayName, lookupFormName, lookupDisplayFormat, required, fieldRange, isZia, isEncrypted,multiFile);

        sym.setUsersModule("picklist".equals(fieldType) && "users".equals(com.zoho.deluge.langserver.v1.compiler.form.FormFieldValidation.getFieldType(ctx)));
        sym.setMultiLineFormula(isMultiLineFormula(ctx, fieldType));
        sym.setTextDisplay("textarea".equals(displayType(ctx)));
        sym.setNewMultiLineFormula(isNewMultiLineFormula(ctx, fieldType));

        if ("grid".equalsIgnoreCase(fieldType) && lookupFormName == null) {
            Map<String, FieldSymbol> inlineFields = new HashMap<>();
            for (var fa : ctx.fieldAttr()) {
                if (fa.fieldDef() != null) {
                    FieldSymbol subSym = buildFieldSymbol(fa.fieldDef());
                    if (subSym != null) {
                        inlineFields.put(subSym.getLinkName(), subSym);
                    }
                }
            }
            if (!inlineFields.isEmpty()) {
                sym.setInlineSubFormFields(inlineFields);
            }
        }

        return sym;
    }

    private String extractFieldType(FieldDefContext ctx) {
        for (var fieldAttr : ctx.fieldAttr()) {
            if (fieldAttr.fieldTypeDef() != null) {
                var t = fieldAttr.fieldTypeDef().t;
                return t.getText().toLowerCase().trim();
            }
            if (fieldAttr.attributeRule() != null
                    && !fieldAttr.attributeRule().identifier().isEmpty()
                    && "type".equals(fieldAttr.attributeRule().identifier().get(0).getText())) {
                return fieldAttr.attributeRule().labelcontent().getText().toLowerCase().trim();
            }
        }
        return null;
    }

    private String extractLookupFormName(FieldDefContext ctx) {
        for (var fieldAttr : ctx.fieldAttr()) {

            if (fieldAttr.subformval() != null) {
                var lookupDefOpt = fieldAttr.subformval().lookupDefOpt();
                if (lookupDefOpt == null) {
                    continue;
                }
                var mfe = lookupDefOpt.myFetchEndless();
                if (mfe != null) {

                    var members = mfe.memberIdentifier();
                    if (members.size() == 1) {
                        return mfe.identifier().getText();
                    }
                    if (members.size() == 2) {
                        return members.get(0).getText();
                    }
                }
                var formObj = lookupDefOpt.formObj();
                if (formObj != null && formObj.formPath() != null
                        && !formObj.formPath().identifier().isEmpty()) {
                    return formObj.formPath().identifier().get(0).getText();
                }
            }

            if (fieldAttr.attributeRule() != null) {
                var ar = fieldAttr.attributeRule();
                if (!ar.identifier().isEmpty()
                        && "values".equalsIgnoreCase(ar.identifier().get(0).getText())
                        && ar.labCon != null) {
                    String raw = ar.labCon.getText().trim();

                    int dotIdx     = raw.indexOf('.');
                    int bracketIdx = raw.indexOf('[');
                    int end;
                    if (dotIdx >= 0 && (bracketIdx < 0 || dotIdx < bracketIdx)) {
                        end = dotIdx;
                    } else if (bracketIdx >= 0) {
                        end = bracketIdx;
                    } else {
                        continue;
                    }
                    String formName = raw.substring(0, end).trim();
                    if (!formName.isEmpty()) {
                        return formName;
                    }
                }
            }
        }
        return null;
    }

    private boolean extractRequired(FieldDefContext ctx) {
        for (var fieldAttr : ctx.fieldAttr()) {
            if (fieldAttr.attributeRule() != null
                    && !fieldAttr.attributeRule().identifier().isEmpty()
                    && "must".equalsIgnoreCase(fieldAttr.attributeRule().identifier().get(0).getText())) {
                String value = fieldAttr.attributeRule().labelcontent() != null
                        ? fieldAttr.attributeRule().labelcontent().getText() : "";
                return "true".equalsIgnoreCase(value);
            }
        }
        return false;
    }

    private static String displayType(FieldDefContext ctx) {
        for (var fieldAttr : ctx.fieldAttr()) {
            var ar = fieldAttr.attributeRule();
            if (ar != null && ar.identifier().size() == 2
                    && "display".equalsIgnoreCase(ar.identifier().get(0).getText())
                    && "type".equalsIgnoreCase(ar.identifier().get(1).getText())
                    && ar.labCon != null) {
                return stripQuotes(ar.labCon.getText().trim()).toLowerCase();
            }
        }
        return null;
    }

    private static boolean isMultiLineFormula(FieldDefContext ctx, String fieldType) {
        for (var fieldAttr : ctx.fieldAttr()) {
            var nested = fieldAttr.fieldDef();
            if (nested != null && nested.fieldName != null
                    && "formula_properties".equalsIgnoreCase(nested.fieldName.getText())) {
                return "textarea".equals(fieldType) || "textarea".equals(displayType(nested));
            }
        }
        return ("formula".equals(fieldType) || "script".equals(fieldType))
                && "textarea".equals(displayType(ctx));
    }

    private static boolean isNewMultiLineFormula(FieldDefContext ctx, String fieldType) {
        for (var fieldAttr : ctx.fieldAttr()) {
            var nested = fieldAttr.fieldDef();
            if (nested != null && nested.fieldName != null
                    && "formula_properties".equalsIgnoreCase(nested.fieldName.getText())) {
                return "textarea".equals(displayType(nested));
            }
        }
        return ("formula".equals(fieldType) || "script".equals(fieldType))
                && "textarea".equals(displayType(ctx));
    }

    private boolean isMultiFile(FieldDefContext ctx){
        for (var fieldAttr : ctx.fieldAttr()) {
            if (fieldAttr.attributeRule() != null
                    && fieldAttr.attributeRule().identifier().size() ==2
                    && "file".equalsIgnoreCase(fieldAttr.attributeRule().identifier().getFirst().getText())
                    && "count".equalsIgnoreCase(fieldAttr.attributeRule().identifier().get(1).getText())) {
               return true;
            }
        }
        return false;
    }

    private static String stripQuotes(String s) {
        if (s == null) {
            return "";
        }
        if (s.length() >= 2 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"') {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private static String deriveAppName(URI uri) {
        String path = uri.getPath();
        if (path == null){
            return null;
        }
        String[] parts = path.replace('\\', '/').split("/");
        for (int i = 1; i < parts.length; i++) {
            String seg = parts[i];
            if (CreatorApplicationDirectorySchema.isAppTopLevelDir(seg)) {
                return parts[i - 1].toLowerCase();
            }
        }
        return null;
    }

    @Override
    public Void visitAllReports(AllReportsContext ctx) {
        return visitChildren(ctx);
    }

    @Override
    public Void visitReport(ReportContext ctx) {
        ReportsValidation.validateReport(ctx, diagnostics, fileContentsTracker, documentURI);
        registerViewInSymbolTable(ctx.name, documentURI);

        if (!ctx.reportBasedOn().isEmpty()) {
            String basedOnForm = ctx.reportBasedOn().get(0).identifier().getText();
            registerUsedLocation(basedOnForm, documentURI);
        }
        return visitChildren(ctx);
    }

    @Override
    public Void visitNewreport(NewreportContext ctx) {
        ReportsValidation.validateNewReport(ctx, diagnostics, fileContentsTracker, documentURI);

        if (ctx.reportname != null) {
            registerViewInSymbolTable(ctx.reportname, documentURI);
        }

        if (ctx.formnme != null) {
            String formRef = ctx.formnme.getText();
            if (formRef.length() >= 2 && formRef.charAt(0) == '"' && formRef.charAt(formRef.length() - 1) == '"') {
                formRef = formRef.substring(1, formRef.length() - 1);
            }
            registerUsedLocation(formRef, documentURI);
        }
        return visitChildren(ctx);
    }

    private void registerViewInSymbolTable(
            com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ComponentNameContext nameCtx,
            URI docUri) {
        if (nameCtx == null) {
            return;
        }
        WorkspaceSymbolTable symbolTable = fileContentsTracker.getSymbolTable();
        if (symbolTable == null) {
            return;
        }
        String viewName = nameCtx.getText();
        if (viewName.length() >= 2 && viewName.charAt(0) == '"' && viewName.charAt(viewName.length() - 1) == '"') {
            viewName = viewName.substring(1, viewName.length() - 1);
        }
        if (viewName.isEmpty()) {
            return;
        }

        String formName = fileContentsTracker.getSymbolTable().getFormName(docUri);
        if (formName == null) {
            return;
        }

        AppSymbolTable appTable = symbolTable.getAppForDocument(docUri);
        if (appTable == null){
            return;
        }
        FormSymbol formSymbol = appTable.getForm(formName);
        if (formSymbol != null) {

            appTable.claimViewForUri(formSymbol, viewName, docUri);
        }

        appTable.recordFormReference(docUri, formName);
    }

    private void registerUsedLocation(String formName, URI fileUri) {
        if (formName == null || formName.isEmpty() || fileUri == null) {
            return;
        }
        WorkspaceSymbolTable symbolTable = fileContentsTracker.getSymbolTable();
        if (symbolTable == null) {
            return;
        }
        AppSymbolTable appTable = symbolTable.getAppForDocument(fileUri);
        if (appTable == null){
            return;
        }
        appTable.recordFormReference(fileUri, formName);
    }

    @Override
    public Void visitFormFields(FormFieldsContext ctx) {
        return visitChildren(ctx);
    }

    @Override
    public Void visitFieldDef(FieldDefContext ctx) {
        return visitChildren(ctx);
    }

    @Override
    public Void visitFormAttribute(FormAttributeContext ctx) {
        return visitChildren(ctx);
    }

    @Override
    public Void visitSection(SectionContext ctx) {

        if (ctx.name != null) {
            String pageName = extractComponentLinkName(ctx.name);
            if (!pageName.isEmpty()) {
                WorkspaceSymbolTable symbolTable = fileContentsTracker.getSymbolTable();
                if (symbolTable != null) {
                    AppSymbolTable appTable = symbolTable.getAppForDocument(documentURI);
                    if (appTable != null) {
                        URI existingUri = appTable.getPageUri(pageName);
                        if (existingUri != null && !documentURI.equals(existingUri)) {
                            org.antlr.v4.runtime.Token tok = ctx.name.getStart();
                            int sl = tok.getLine() - 1;
                            int si = tok.getCharPositionInLine();
                            diagnostics.add(createDiagnostic(sl, si, si + tok.getText().length(),
                                    "Page '" + pageName + "' already exists in the application",
                                    DiagnosticsCodeRegistry.PAGE_ALREADY_EXISTS.code()));
                        }

                        appTable.recordPageReference(documentURI, pageName);
                        String oldName = appTable.registerPage(documentURI, pageName);
                        if (oldName != null) {
                            renamedPageOldName = oldName;
                        }
                        renamedPageNewName = pageName;
                    }
                }
            }
        }
        return visitChildren(ctx);
    }

    @Override
    public Void visitFormAction(FormActionContext ctx) {
        AppSymbolTable appTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        FormSymbol formSymbol = appTable != null ? appTable.getFormByUri(documentURI) : null;
        FormActionValidator.validateFormAction(ctx, diagnostics, formSymbol, appTable, documentURI);
        return visitChildren(ctx);
    }

    @Override
    public Void visitFieldAction(FieldActionContext ctx) {
        AppSymbolTable appTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        FormSymbol formSymbol = appTable != null ? appTable.getFormByUri(documentURI) : null;

        String fieldName = getFieldActionOwnerName(ctx);
        if (fieldName != null && formSymbol != null) {
            FieldSymbol fieldSym = formSymbol.getField(fieldName);
            if (fieldSym != null && fieldSym.isClientActionRestricted()) {
                org.antlr.v4.runtime.Token tok = ctx.getStart();
                int sl = tok.getLine() - 1;
                int si = tok.getCharPositionInLine();
                diagnostics.add(createDiagnostic(sl, si, si + tok.getText().length(),
                        "Field '" + fieldName + "' is read-only and cannot have action handlers "
                                + "(formula, auto-number, and blueprint link fields do not support onUserInput / onUpdate)",
                        DiagnosticsCodeRegistry.FIELD_READ_ONLY_HAS_ACTIONS.code()));
            }
        }

        for (OnUserInputContext c : ctx.onUserInput()) {
            WorkflowScriptValidator.validateDelugeScript(c.workflow(), formSymbol, appTable,
                    WorkflowType.ON_CHANGE, diagnostics, documentURI);
        }
        for (OnUpdateContext c : ctx.onUpdate()) {
            WorkflowScriptValidator.validateDelugeScript(c.workflow(), formSymbol, appTable,
                    WorkflowType.ON_UPDATE, diagnostics, documentURI);
        }
        return visitChildren(ctx);
    }

    private static String getFieldActionOwnerName(FieldActionContext ctx) {
        org.antlr.v4.runtime.RuleContext parent = ctx.getParent();
        if (parent != null && parent.getParent() instanceof FieldDefContext) {
            FieldDefContext fieldDef = (FieldDefContext) parent.getParent();
            if (fieldDef.fieldName != null) {
                return fieldDef.fieldName.getText();
            }
        }
        return null;
    }

    @Override
    public Void visitSubFormAction(SubFormActionContext ctx) {
        AppSymbolTable appTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        FormSymbol formSymbol = appTable != null ? appTable.getFormByUri(documentURI) : null;

        String subFormFieldName = getSubFormFieldName(ctx);
        FormSymbol rowFormSymbol = resolveRowFormSymbol(subFormFieldName, formSymbol, appTable);

        for (OnAddRowContext c : ctx.onAddRow()) {
            WorkflowScriptValidator.validateDelugeScript(c.workflow(), formSymbol, appTable,
                    WorkflowType.ON_ADD_ROW, rowFormSymbol, diagnostics, documentURI);
        }
        for (OnDeleteRowContext c : ctx.onDeleteRow()) {
            WorkflowScriptValidator.validateDelugeScript(c.workflow(), formSymbol, appTable,
                    WorkflowType.ON_DELETE_ROW, rowFormSymbol, diagnostics, documentURI);
        }
        return visitChildren(ctx);
    }

    private static String getSubFormFieldName(SubFormActionContext ctx)
    {
        org.antlr.v4.runtime.RuleContext parent = ctx.getParent();
        if (parent != null && parent.getParent() instanceof FieldDefContext)
        {
            FieldDefContext fieldDef = (FieldDefContext) parent.getParent();
            if (fieldDef.fieldName != null)
            {
                return fieldDef.fieldName.getText();
            }
        }
        return null;
    }

    private static FormSymbol resolveRowFormSymbol(String subFormFieldName,
            FormSymbol formSymbol, AppSymbolTable appTable)
    {
        if (subFormFieldName == null || formSymbol == null || appTable == null)
        {
            return null;
        }
        FieldSymbol subFormField = formSymbol.getField(subFormFieldName);
        if (subFormField == null || !subFormField.isSubFormField())
        {
            return null;
        }
        String refFormName = subFormField.getLookupFormName();
        if (refFormName != null)
        {
            return appTable.getForm(refFormName);
        }

        if (!subFormField.hasInlineSubFormFields())
        {
            return null;
        }
        FormSymbol syntheticForm = new FormSymbol(null, subFormFieldName);
        syntheticForm.setFields(new HashMap<>(subFormField.getInlineSubFormFields()));
        return syntheticForm;
    }

    @Override
    public Void visitListGridSumView(ListGridSumViewContext ctx) {
        ViewValidation.validateListGridSumView(ctx, diagnostics, fileContentsTracker, documentURI);

        registerViewFormUsedLocation(ctx.dispDet);
        return visitChildren(ctx);
    }

    @Override
    public Void visitCalendarView(CalendarViewContext ctx) {
        ViewValidation.validateCalendarView(ctx, diagnostics, fileContentsTracker, documentURI);

        registerViewFormUsedLocation(ctx.dispDet);
        return visitChildren(ctx);
    }

    private void registerViewFormUsedLocation(
            com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ViewDisplaydetailsContext dispDet) {
        if (dispDet == null || dispDet.nme == null) {
            return;
        }
        var fp = dispDet.nme.formPath();
        if (fp == null) {
            return;
        }
        var ids = fp.identifier();
        if (ids == null || ids.isEmpty()) {
            return;
        }
        String formName = ids.get(ids.size() - 1).getText();
        registerUsedLocation(formName, documentURI);
    }

    @Override
    public Void visitChartView(ChartViewContext ctx) {
        ViewValidation.validateChartView(ctx, diagnostics, fileContentsTracker, documentURI);
        return visitChildren(ctx);
    }

    @Override
    public Void visitChat(ChatContext ctx) {
        if (ctx.name != null) {
            String chatName = ctx.name.getText();
            if (chatName.length() >= 2 && chatName.charAt(0) == '"'
                    && chatName.charAt(chatName.length() - 1) == '"') {
                chatName = chatName.substring(1, chatName.length() - 1);
            }
            if (!chatName.isEmpty()) {
                AppSymbolTable appTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
                if (appTable != null) {
                    appTable.registerChat(documentURI, chatName);
                }
            }
        }
        return null;
    }

    @Override
    public Void visitAppAttribute(AppAttributeContext ctx) {
        AppAttributeValidator.validateAppAttribute(ctx, diagnostics);
        return null;
    }

    @Override
    public Void visitCustomization(CustomizationContext ctx) {
        UiDeviceConfigValidator.validateDeviceCustomization(ctx, diagnostics, documentURI);
        return null;
    }

    @Override
    public Void visitRoles(RolesContext ctx) {

        AppSymbolTable appTable = fileContentsTracker.getSymbolTable()
                .getAppForDocument(documentURI);
        Set<String> oldRoles = appTable != null
                ? copyOfNames(appTable.getRoleNames())
                : java.util.Collections.emptySet();
        RolesValidator.validateRoles(ctx, diagnostics, fileContentsTracker, documentURI);
        if (appTable != null) {
            Set<String> newRoles = copyOfNames(appTable.getRoleNames());
            Set<String> diff = new HashSet<>();
            for (String r : newRoles) { if (!oldRoles.contains(r)) { diff.add(r); } }
            for (String r : oldRoles) { if (!newRoles.contains(r)) { diff.add(r); } }
            if (!diff.isEmpty()) {
                changedRoleNames = diff;
                permissionDefinitionChanged = true;
            }
        }
        return null;
    }

    @Override
    public Void visitConnections(ConnectionsContext ctx) {
        AppSymbolTable appTable = fileContentsTracker.getSymbolTable()
                .getAppForDocument(documentURI);
        if (appTable != null) {
            Set<String> names = new HashSet<>();
            for (ConnectionContext connCtx : ctx.connection()) {
                if (connCtx.componentName() != null) {
                    names.add(stripQuotes(connCtx.componentName().getText()));
                }
            }
            appTable.setConnectionsForFile(documentURI, names);
            registerConnectors(appTable, ctx.connection());
        }
        com.zoho.deluge.langserver.v1.compiler.library.ConnectionValidator.validate(
                ctx.connection(), appTable, documentURI, diagnostics);
        return visitChildren(ctx);
    }

    @Override
    public Void visitDatasourceDef(com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DatasourceDefContext ctx) {
        if (ctx.getParent() instanceof com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.DatasourcesContext) {
            return null;
        }
        AppSymbolTable appTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        com.zoho.deluge.langserver.v1.compiler.library.DatasourceValidator.validate(ctx, appTable, documentURI, diagnostics);
        return null;
    }

    private static void registerConnectors(AppSymbolTable appTable, java.util.List<ConnectionContext> connections) {
        for (ConnectionContext conn : connections) {
            if (conn.componentName() == null) {
                continue;
            }
            String connector = null;
            for (var attr : conn.attributeRule()) {
                StringBuilder key = new StringBuilder();
                attr.identifier().forEach(id -> key.append(id.getText().toLowerCase()));
                if ("connector".equals(key.toString()) && attr.labCon != null) {
                    connector = stripQuotes(attr.labCon.getText().trim());
                }
            }
            appTable.setConnectionConnector(stripQuotes(conn.componentName().getText()), connector);
        }
    }

    @Override
    public Void visitConnection(ConnectionContext connectionContext){
        AppSymbolTable appTable = fileContentsTracker.getSymbolTable()
                .getAppForDocument(documentURI);

        if (appTable == null || connectionContext.getParent() instanceof ConnectionsContext) {
            return null;
        }
        Set<String> names = new HashSet<>();
        if (connectionContext.componentName() != null) {
            names.add(stripQuotes(connectionContext.componentName().getText()));
        }
        appTable.setConnectionsForFile(documentURI, names);
        registerConnectors(appTable, java.util.List.of(connectionContext));
        com.zoho.deluge.langserver.v1.compiler.library.ConnectionValidator.validate(
                java.util.List.of(connectionContext), appTable, documentURI, diagnostics);
        return null;
    }

    @Override
    public Void visitShare(ShareContext ctx) {

        if (ctx.varProfiles != null && !ctx.varProfiles.isEmpty()) {
            ProfileValidator.validateProfileDuplicates(ctx.varProfiles, diagnostics);
        }

        if (ctx.sRules != null) {
            RolesValidator.validateSharingRules(ctx.sRules, diagnostics);
        }

        return super.visitShare(ctx);
    }

    @Override
    public Void visitProfile(ProfileContext ctx) {

        AppSymbolTable appTable = fileContentsTracker.getSymbolTable()
                .getAppForDocument(documentURI);
        String oldProfileName = appTable != null
                ? appTable.getProfileNameForUri(documentURI)
                : null;
        ProfileValidator.validateProfile(ctx, diagnostics, fileContentsTracker, documentURI);
        if (appTable != null) {
            String newProfileName = appTable.getProfileNameForUri(documentURI);
            if (!java.util.Objects.equals(oldProfileName, newProfileName)) {
                Set<String> affected = new HashSet<>();
                if (oldProfileName != null) { affected.add(oldProfileName); }
                if (newProfileName != null) { affected.add(newProfileName); }
                if (!affected.isEmpty()) {
                    changedProfileNames = affected;
                    permissionDefinitionChanged = true;
                }
            }
        }
        return null;
    }

    @Override
    public Void visitEachForm(com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.EachFormContext ctx) {
        com.zoho.deluge.langserver.v1.compiler.app.ContextualMessageValidator.validate(ctx, diagnostics);
        return null;
    }

    @Override
    public Void visitTranslation(TranslationContext ctx) {
        TranslationValidator.validateTranslation(ctx, diagnostics);
        return null;
    }

    @Override
    public Void visitDeviceSpecificComponentsConfig(DeviceSpecificComponentsConfigContext ctx) {
        UiDeviceConfigValidator.validateDeviceSpecificComponentsConfig(ctx, diagnostics, fileContentsTracker, documentURI);
        return null;
    }

    @Override
    public Void visitDeviceSpecificMenu(DeviceSpecificMenuContext ctx) {
        UiDeviceConfigValidator.validateDeviceSpecificMenu(ctx, diagnostics, fileContentsTracker, documentURI);
        return super.visitDeviceSpecificMenu(ctx);
    }

    @Override
    public Void visitDeviceSectionConfig(DeviceSectionConfigContext ctx) {
        UiDeviceConfigValidator.validateDeviceSectionConfig(ctx, diagnostics, fileContentsTracker, documentURI);
        return super.visitDeviceSectionConfig(ctx);
    }

    @Override
    public Void visitDeviceSpecificFormConfig(DeviceSpecificFormConfigContext ctx) {
        UiDeviceConfigValidator.validateMenuFormEntry(ctx, diagnostics, fileContentsTracker, documentURI);
        return null;
    }

    @Override
    public Void visitDeviceSpecificViewConfig(DeviceSpecificViewConfigContext ctx) {
        UiDeviceConfigValidator.validateDeviceSpecificViewConfig(ctx, diagnostics, fileContentsTracker, documentURI);
        return null;
    }

    @Override
    public Void visitDeviceSpecificPageConfig(DeviceSpecificPageConfigContext ctx) {
        UiDeviceConfigValidator.validateDeviceSpecificPageConfig(ctx, diagnostics, fileContentsTracker, documentURI);
        return null;
    }

    @Override
    public Void visitDeviceSpecificChatConfig(DeviceSpecificChatConfigContext ctx) {
        UiDeviceConfigValidator.validateDeviceSpecificChatConfig(ctx, diagnostics, fileContentsTracker, documentURI);
        return null;
    }

    @Override
    public Void visitDeviceSystemComponent(DeviceSystemComponentContext ctx) {
        UiDeviceConfigValidator.validateDeviceSystemComponent(ctx, diagnostics);
        return null;
    }

    @Override
    public Void visitDeviceCustomization(DeviceCustomizationContext ctx) {
        UiDeviceConfigValidator.validateDeviceCustomization(ctx, diagnostics, documentURI);
        return null;
    }

    @Override
    public Void visitAppVariables(AppVariablesContext ctx) {
        AppSymbolTable appSymbolTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        AppVariableValidator.validateAppVariables(ctx, appSymbolTable, diagnostics);
        return null;
    }

    @Override
    public Void visitApiDef(ApiDefContext ctx) {

        AppSymbolTable appSymbolTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        CustomApiValidator.validate(ctx, documentURI, appSymbolTable, diagnostics);
        return null;
    }

    @Override
    public Void visitAppWorkFlows(AppWorkFlowsContext ctx) {

        AppSymbolTable appSymbolTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        WorkflowValidator.validateAppWorkFlows(ctx, diagnostics, appSymbolTable,
                fileContentsTracker, documentURI);
        return null;
    }

    @Override
    public Void visitPages(PagesContext ctx) {
        PageValidation.validatePage(ctx, diagnostics);
        if (ctx.wf != null && ctx.wf.workflow() != null) {
            AppSymbolTable appSymbolTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
            WorkflowScriptValidator.validateDelugeScript(ctx.wf.workflow(), null, appSymbolTable,
                    WorkflowType.PAGE_SCRIPT, null, null, diagnostics, documentURI, PageValidation.pageVariables(ctx));
        }
        return null;
    }

    @Override
    public Void visitAppWorkFlow(AppWorkFlowContext ctx) {

        AppSymbolTable appSymbolTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        WorkflowValidator.validateAppWorkFlow(ctx, diagnostics, new HashSet<>(), appSymbolTable,
                fileContentsTracker, documentURI);
        return visitChildren(ctx);
    }

    @Override
    public Void visitBatchWorkflow(BatchWorkflowContext ctx) {

        AppSymbolTable appSymbolTable = fileContentsTracker.getSymbolTable().getAppForDocument(documentURI);
        BatchWorkflowValidator.validate(ctx, new HashSet<>(), appSymbolTable,
                fileContentsTracker, diagnostics, documentURI);
        return visitChildren(ctx);
    }

    @Override
    public Void visitUserDefinedFunctions(UserDefinedFunctionsContext ctx) {

        AppSymbolTable appTable = (fileContentsTracker != null && fileContentsTracker.getSymbolTable() != null)
                ? fileContentsTracker.getSymbolTable().getAppForDocument(documentURI)
                : null;
        Set<String> seenInBlock = new HashSet<>();

        for (FunctionDefinitionContext funDef : ctx.funDef) {
            if (funDef == null) { continue; }
            List<IdentifierContext> ids = funDef.identifier();
            if (ids == null || ids.isEmpty()) { continue; }
            IdentifierContext nameId = ids.get(0);
            String funcName = nameId.getText();
            if (funcName == null || funcName.isEmpty()) { continue; }
            String key = funcName.toLowerCase();
            if (appTable != null) {
                appTable.recordFunctionReference(documentURI, key);
            }
            if (seenInBlock.contains(key)
                    || (appTable != null && appTable.hasUserFunction(key))) {
                org.antlr.v4.runtime.Token tok = nameId.getStart();
                int sl = tok.getLine() - 1;
                int si = tok.getCharPositionInLine();
                diagnostics.add(createDiagnostic(sl, si, si + funcName.length(),
                        "Function '" + funcName + "' is already defined",
                        DiagnosticsCodeRegistry.FUNCTION_ALREADY_DEFINED.code()));
            } else {
                seenInBlock.add(key);
            }
        }

        for (UserDefinedCustomLanguageFunctionsContext langBlock : ctx.newFunctionDef) {
            if (langBlock == null) { continue; }
            String lang = langBlock.lang != null ? langBlock.lang.getText().toLowerCase() : "";
            for (FunctionDefinitionContext funDef : langBlock.functionDefinition()) {
                if (funDef == null) { continue; }
                List<IdentifierContext> ids = funDef.identifier();
                if (ids == null || ids.isEmpty()) { continue; }
                IdentifierContext nameId = ids.get(0);
                String funcName = nameId.getText();
                if (funcName == null || funcName.isEmpty()) { continue; }
                String qualifiedName = lang.isEmpty() ? funcName : lang + "." + funcName;
                String key = qualifiedName.toLowerCase();
                if (appTable != null) {
                    appTable.recordFunctionReference(documentURI, key);
                }
                if (seenInBlock.contains(key)
                        || (appTable != null && appTable.hasUserFunction(key))) {
                    org.antlr.v4.runtime.Token tok = nameId.getStart();
                    int sl = tok.getLine() - 1;
                    int si = tok.getCharPositionInLine();
                    diagnostics.add(createDiagnostic(sl, si, si + funcName.length(),
                            "Function '" + qualifiedName + "' is already defined",
                            DiagnosticsCodeRegistry.FUNCTION_ALREADY_DEFINED.code()));
                } else {
                    seenInBlock.add(key);
                }
            }
        }
        return visitChildren(ctx);
    }

    private static String extractComponentLinkName(
            com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.ComponentNameContext nameCtx) {
        if (nameCtx == null) { return ""; }
        String raw;
        if (nameCtx.identifier() != null) {
            raw = nameCtx.identifier().getText();
        } else if (nameCtx.DOUBLE_QOUTE_CONSTANT() != null) {
            raw = nameCtx.DOUBLE_QOUTE_CONSTANT().getText();
        } else {
            raw = nameCtx.getText();
        }
        if (raw == null) { return ""; }
        if (raw.length() >= 2 && raw.charAt(0) == '"' && raw.charAt(raw.length() - 1) == '"') {
            raw = raw.substring(1, raw.length() - 1);
        }
        return raw;
    }

    private static Diagnostic createDiagnostic(int startLine, int startIndex,
                                                int endIndex, String message,
                                                String code) {
        Diagnostic d = new Diagnostic(
                new Range(new Position(startLine, startIndex), new Position(startLine, endIndex)),
                message);
        d.setSeverity(DiagnosticSeverity.Error);
        d.setCode(code);
        return d;
    }

    private static void collectTemplateNames(org.antlr.v4.runtime.tree.ParseTree node,
                                             java.util.Set<String> sink) {
        if (node == null) {
            return;
        }
        if (node instanceof com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.TemplateContext) {
            var tCtx = (com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.TemplateContext) node;

            String name = null;
            if (tCtx.linkNameChange != null) {
                name = tCtx.linkNameChange.getText();
            } else if (tCtx.colName != null) {
                name = tCtx.colName.getText();
            }
            if (name != null) {
                if (name.length() >= 2 && name.charAt(0) == '"' && name.charAt(name.length() - 1) == '"') {
                    name = name.substring(1, name.length() - 1);
                }
                if (!name.isEmpty()) { sink.add(name.toLowerCase()); }
            }
            return;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            collectTemplateNames(node.getChild(i), sink);
        }
    }

    private static final java.util.regex.Pattern SPLIT_TEMPLATE_HEADER = java.util.regex.Pattern.compile(
            "^\\s*(?:record\\s+template\\s+)?\"?([A-Za-z_][\\w]*)\"?(?:\\s+as\\s+\"?([A-Za-z_][\\w]*)\"?)?\\s*\\{?\\s*$");

    private static void collectSplitTemplateNames(URI formUri, java.util.Set<String> sink) {
        if (formUri == null || !"file".equalsIgnoreCase(formUri.getScheme())) {
            return;
        }
        try {
            java.nio.file.Path formFile = java.nio.file.Paths.get(formUri);
            java.nio.file.Path dir = formFile.getParent() == null ? null
                    : formFile.getParent().resolve(com.zoho.deluge.langserver.CreatorApplicationDirectorySchema.RECORD_TEMPLATE_DIR);
            if (dir == null || !java.nio.file.Files.isDirectory(dir)) {
                return;
            }
            try (java.util.stream.Stream<java.nio.file.Path> files = java.nio.file.Files.list(dir)) {
                for (java.nio.file.Path file : (Iterable<java.nio.file.Path>) files::iterator) {
                    if (!file.getFileName().toString().endsWith(".ds")) {
                        continue;
                    }
                    for (String line : java.nio.file.Files.readAllLines(file)) {
                        if (line.trim().isEmpty()) {
                            continue;
                        }
                        java.util.regex.Matcher m = SPLIT_TEMPLATE_HEADER.matcher(line);
                        if (m.matches()) {
                            sink.add((m.group(2) != null ? m.group(2) : m.group(1)).toLowerCase());
                        }
                        break;
                    }
                }
            }
        } catch (Exception e) {

        }
    }

    private static Set<String> copyOfNames(Set<String> names) {
        Set<String> copy = com.zoho.deluge.langserver.v1.compiler.application.symboltable.LinkNameMap.newSet();
        copy.addAll(names);
        return copy;
    }

}
