package com.zoho.deluge.langserver;

import com.zoho.deluge.langserver.document.DocumentStore;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable;

import java.net.URI;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class DependencyResolver {

    private final DocumentStore                documents;
    private final WorkspaceSymbolTable         symbolTable;
    private final CrossFileRevalidationTracker revalidationTracker;
    private final AppFileValidator             appFileValidator;

    DependencyResolver(DocumentStore documents,
                       WorkspaceSymbolTable symbolTable,
                       CrossFileRevalidationTracker revalidationTracker,
                       AppFileValidator appFileValidator) {
        this.documents           = documents;
        this.symbolTable         = symbolTable;
        this.revalidationTracker = revalidationTracker;
        this.appFileValidator    = appFileValidator;
    }

    Set<URI> resolve(Collection<ChangeEvent> events) {
        Set<URI> result = new HashSet<>();
        for (ChangeEvent e : events) {
            result.addAll(resolve(e));
        }
        return result;
    }

    Set<URI> resolve(ChangeEvent event) {
        Set<URI> result = new HashSet<>();
        AppSymbolTable app = appTableFor(event.source());
        Set<URI> open = new HashSet<>(documents.getOpenURIs());

        switch (event) {
            case ChangeEvent.FormDefinitionChanged e -> resolveFormDefinitionChanged(e, app, open, result);
            case ChangeEvent.PermissionsChanged e -> {
                if (app != null) {
                    addPermissionReferrers(app, e.roles(), e.profiles(), result);
                }
            }
            case ChangeEvent.SymbolsChanged e -> {
                if (app != null) {
                    for (String key : e.keys()) {
                        result.addAll(app.getReferrers(e.kind(), key));
                    }
                    result.addAll(app.getReferrers(e.kind(), SymbolReferenceIndex.ANY));
                }
            }
            case ChangeEvent.FunctionChanged e -> {
                if (app != null) {
                    result.addAll(app.getReferrersOfFunction(e.functionName()));
                }
            }
            case ChangeEvent.ViewEdited e -> {
                if (app != null) {
                    result.addAll(app.getReferrersOfView(e.formName(), e.viewName()));

                    result.addAll(app.getReferrersOfView(null, SymbolReferenceIndex.ANY));
                }
            }
            case ChangeEvent.PageNamed e -> {
                if (app != null) {
                    if (e.oldName() != null && e.newName() != null && !e.newName().equalsIgnoreCase(e.oldName())) {
                        result.addAll(app.getReferrersOfPage(SymbolReferenceIndex.ANY));
                    }
                    if (e.oldName() != null) {
                        result.addAll(app.getReferrersOfPage(e.oldName()));
                    }
                    if (e.newName() != null && !e.newName().equalsIgnoreCase(e.oldName())) {
                        result.addAll(app.getReferrersOfPage(e.newName()));
                    }
                }
            }
            case ChangeEvent.FormCreated e -> {
                addOpenWithStaleError(revalidationTracker.getCrossFormErrorFiles(), e.formName(), open, result);
                if (app != null) {
                    addClosedDirty(app.getAllUsedLocations(e.formName()), open, result);
                    result.addAll(app.getReferrersOfForm(SymbolReferenceIndex.ANY));
                }
            }
            case ChangeEvent.FormDeleted e -> {
                result.addAll(e.referrers());

                addOpenWithStaleError(revalidationTracker.getCrossFormErrorFiles(), e.formName(), open, result);
                if (app != null) {
                    result.addAll(app.getReferrersOfForm(SymbolReferenceIndex.ANY));
                }
            }
            case ChangeEvent.ViewCreated e -> {
                addOpenWithStaleError(revalidationTracker.getCrossViewErrorFiles(), e.viewName(), open, result);
                String formName = ExternalFileEventHandler.deriveFormNameFromViewPath(e.source());
                if (app != null && formName != null) {
                    addClosedDirty(app.getReferrersOfView(formName, e.viewName()), open, result);
                }
                if (app != null) {
                    result.addAll(app.getReferrersOfView(null, SymbolReferenceIndex.ANY));
                }
            }
            case ChangeEvent.ViewDeleted e -> {
                if (app == null) {

                    addOpenOfType(open, result, DelugeFileType.VIEW, DelugeFileType.REPORT,
                            DelugeFileType.NEW_REPORT, DelugeFileType.UI_DEVICE_CONFIG,
                            DelugeFileType.WORKFLOW);
                } else {
                    String formName = e.formName() != null ? e.formName()
                            : ExternalFileEventHandler.deriveFormNameFromViewPath(e.source());
                    result.addAll(app.getReferrersOfView(formName, e.viewName()));
                    result.addAll(app.getReferrersOfView(null, SymbolReferenceIndex.ANY));
                }
            }
            case ChangeEvent.PageCreated e -> {
                addOpenWithStaleError(revalidationTracker.getCrossPageErrorFiles(), e.pageName(), open, result);
                if (app != null) {
                    addClosedDirty(app.getReferrersOfPage(e.pageName()), open, result);
                    result.addAll(app.getReferrersOfPage(SymbolReferenceIndex.ANY));
                }
            }
            case ChangeEvent.PageDeleted e -> {
                if (app == null) {
                    addOpenOfType(open, result, DelugeFileType.UI_DEVICE_CONFIG, DelugeFileType.WORKFLOW);
                } else {
                    result.addAll(app.getReferrersOfPage(e.pageName()));
                    result.addAll(app.getReferrersOfPage(SymbolReferenceIndex.ANY));
                }
            }
        }
        result.remove(event.source());
        return result;
    }

    private void resolveFormDefinitionChanged(ChangeEvent.FormDefinitionChanged e, AppSymbolTable app,
                                              Set<URI> open, Set<URI> result) {
        boolean renamed = e.nameChanged() && e.oldFormName() != null;
        if (app != null && e.formName() != null && e.oldFormName() == null) {

            result.addAll(app.getReferrersOfForm(SymbolReferenceIndex.ANY));
        }
        if (e.formName() != null) {
            if (app != null) {
                Set<URI> used = new HashSet<>(app.getAllUsedLocations(e.formName()));
                if (renamed) {
                    used.addAll(app.getAllUsedLocations(e.oldFormName()));
                }
                Set<URI> dirty = revalidationTracker.getCrossFileDirtyFiles();
                for (URI u : used) {

                    if (open.contains(u) || e.nameChanged() || dirty.contains(u)) {
                        result.add(u);
                    }
                }
            }
            addOpenWithStaleError(revalidationTracker.getCrossFormErrorFiles(), e.formName(), open, result);
            if (renamed) {
                addOpenWithStaleError(revalidationTracker.getCrossFormErrorFiles(), e.oldFormName(), open, result);
                if (app != null) {
                    result.addAll(app.getReferrersOfForm(SymbolReferenceIndex.ANY));
                }
            }
        }
        if (app != null && e.changedForm() != null) {
            for (String field : e.changedFields()) {
                result.addAll(app.getReferrersOfField(e.changedForm(), field));
            }
        }
    }

    private static void addPermissionReferrers(AppSymbolTable app, Set<String> roles,
                                               Set<String> profiles, Set<URI> result) {
        if (roles != null) {
            for (String r : roles) { result.addAll(app.getReferrersOfRole(r)); }
        }
        if (profiles != null) {
            for (String p : profiles) { result.addAll(app.getReferrersOfProfile(p)); }
        }
    }

    private static void addOpenWithStaleError(Map<URI, Set<String>> errorFiles, String name,
                                              Set<URI> open, Set<URI> result) {
        if (name == null) {
            return;
        }
        String lower = name.toLowerCase();
        for (Map.Entry<URI, Set<String>> entry : errorFiles.entrySet()) {
            if (entry.getValue().contains(lower) && open.contains(entry.getKey())) {
                result.add(entry.getKey());
            }
        }
    }

    private void addClosedDirty(Collection<URI> candidates, Set<URI> open, Set<URI> result) {
        Set<URI> dirty = revalidationTracker.getCrossFileDirtyFiles();
        for (URI u : candidates) {
            if (!open.contains(u) && dirty.contains(u)) {
                result.add(u);
            }
        }
    }

    private void addOpenOfType(Set<URI> open, Set<URI> result, DelugeFileType... types) {
        Set<DelugeFileType> candidates = new HashSet<>(Arrays.asList(types));
        for (URI u : open) {
            if (candidates.contains(appFileValidator.cachedFileType(u))) {
                result.add(u);
            }
        }
    }

    private AppSymbolTable appTableFor(URI uri) {
        return symbolTable.isLoaded() ? symbolTable.getAppForDocument(uri) : null;
    }
}
