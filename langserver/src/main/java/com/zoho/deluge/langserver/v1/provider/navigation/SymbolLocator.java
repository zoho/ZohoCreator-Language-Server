package com.zoho.deluge.langserver.v1.provider.navigation;

import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.eclipse.lsp4j.Location;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppVariableSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.BlueprintSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FieldSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.ProfileSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.UserFunctionSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkflowEntry;

public final class SymbolLocator {

    private SymbolLocator() {
    }

    public static List<Location> declaration(AppSymbolTable app, SymbolRef ref, File appRoot,
                                             Function<File, String> reader) {
        List<Location> out = new ArrayList<>();
        if (app == null || ref == null) {
            return out;
        }
        switch (ref.kind()) {
            case FORM -> {
                FormSymbol form = app.getForm(ref.key());
                if (form != null) {
                    add(out, form.getSourceUri(), form.getDeclarationRange(), ref.name(), reader);
                }
            }
            case FIELD -> {
                FormSymbol form = app.getForm(ref.owner());
                FieldSymbol field = form != null ? form.getField(ref.member()) : null;
                if (field != null) {
                    add(out, form.getSourceUri(), field.getDeclarationRange(), ref.name(), reader);
                }
            }
            case VIEW -> {
                FormSymbol form = app.getForm(ref.owner());
                URI uri = form != null ? form.getViewUri(ref.member()) : null;
                if (uri == null) {
                    FormSymbol byName = app.getFormForView(ref.member());
                    uri = byName != null ? byName.getViewUri(ref.member()) : null;
                }
                add(out, uri, null, ref.name(), reader);
            }
            case VIEW_BY_NAME -> {
                FormSymbol form = app.getFormForView(ref.key());
                add(out, form != null ? form.getViewUri(ref.key()) : null, null, ref.name(), reader);
            }
            case PAGE, PAGE_PARAMETERS, DSCRIPT_PAGE -> add(out, app.getPageUri(ref.key()), null, ref.name(), reader);
            case FUNCTION -> {
                UserFunctionSymbol fn = app.getUserFunction(ref.key());
                add(out, fn != null ? fn.getSourceUri() : null, fn != null ? fn.getDeclarationRange() : null, ref.name(), reader);
            }
            case PROFILE -> {
                ProfileSymbol profile = app.getProfile(ref.key());
                add(out, profile != null ? profile.getSourceUri() : null, null, ref.name(), reader);
            }
            case ROLE -> add(out, fileUri(appRoot, CreatorApplicationDirectorySchema.PERMISSIONS_DIR + "/"
                    + CreatorApplicationDirectorySchema.ROLES_DS_FILENAME), null, ref.name(), reader);
            case APP_VARIABLE -> {
                AppVariableSymbol var = ref.owner() != null ? app.getAppVariable(ref.owner(), ref.member()) : null;
                add(out, fileUri(appRoot, CreatorApplicationDirectorySchema.LIBRARY_APP_VARIABLES_PATH),
                        var != null ? var.getDeclarationRange() : null, ref.name(), reader);
            }
            case BLUEPRINT -> {
                BlueprintSymbol bp = app.getBlueprint(ref.owner(), ref.member());
                add(out, bp != null ? bp.getSourceUri() : null, null, ref.name(), reader);
            }
            case WORKFLOW -> {
                WorkflowEntry wf = app.getWorkflow(ref.key());
                add(out, wf != null ? wf.getSourceUri() : null, null, ref.name(), reader);
            }
            case REPORT_WORKFLOW -> {
                for (File f : reportWorkflowFiles(appRoot, ref.key())) {
                    add(out, f.toURI(), null, ref.name(), reader);
                }
            }
            case REPORT_COLUMN -> {

                FormSymbol form = app.getFormForView(ref.owner());
                add(out, form != null ? form.getViewUri(ref.owner()) : null, null, ref.name(), reader);
            }
            case CONNECTION -> add(out, app.getConnectionUri(ref.key()), null, ref.name(), reader);
            case CHAT -> add(out, app.getChatUri(ref.key()), null, ref.name(), reader);
            default -> {

            }
        }
        return out;
    }

    private static List<File> reportWorkflowFiles(File appRoot, String name) {
        List<File> out = new ArrayList<>();
        File[] forms = appRoot != null ? new File(appRoot, CreatorApplicationDirectorySchema.COMPONENTS_DIR)
                .listFiles(File::isDirectory) : null;
        if (forms == null) {
            return out;
        }
        String fileName = name + CreatorApplicationDirectorySchema.DS_EXTENSION;
        for (File form : forms) {
            File[] reports = new File(form, CreatorApplicationDirectorySchema.REPORTS_DIR).listFiles(File::isDirectory);
            if (reports == null) {
                continue;
            }
            for (File report : reports) {
                File[] wfs = new File(report, CreatorApplicationDirectorySchema.REPORT_BUTTON_WORKFLOWS_DIR)
                        .listFiles(f -> f.isFile() && f.getName().equalsIgnoreCase(fileName));
                if (wfs != null) {
                    out.addAll(List.of(wfs));
                }
            }
        }
        return out;
    }

    private static URI fileUri(File appRoot, String relative) {
        if (appRoot == null) {
            return null;
        }
        File f = new File(appRoot, relative);
        return f.isFile() ? f.toURI() : null;
    }

    private static void add(List<Location> out, URI uri, Range stored, String name, Function<File, String> reader) {
        if (uri == null) {
            return;
        }
        Range range = stored;
        if (range == null) {
            File file = SymbolNavigation.asFile(uri);
            String text = file != null ? reader.apply(file) : null;
            List<Range> hits = NameOccurrenceScanner.find(text, name);
            range = hits.isEmpty() ? new Range(new Position(0, 0), new Position(0, 0)) : hits.get(0);
        }
        out.add(new Location(SymbolNavigation.editorUri(uri), range));
    }
}
