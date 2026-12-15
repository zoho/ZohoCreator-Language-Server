package com.zoho.deluge.langserver;

import java.net.URI;
import java.util.Set;

sealed interface ChangeEvent {

    URI source();

    record FormDefinitionChanged(URI source, String formName, boolean nameChanged,
                                 String oldFormName, String changedForm,
                                 Set<String> changedFields) implements ChangeEvent {}

    record PermissionsChanged(URI source, Set<String> roles, Set<String> profiles)
            implements ChangeEvent {}

    record ViewEdited(URI source, String formName, String viewName) implements ChangeEvent {}

    record FunctionChanged(URI source, String functionName) implements ChangeEvent {}

    record SymbolsChanged(URI source,
                          com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind kind,
                          Set<String> keys) implements ChangeEvent {}

    record PageNamed(URI source, String oldName, String newName) implements ChangeEvent {}

    record FormCreated(URI source, String formName) implements ChangeEvent {}

    record FormDeleted(URI source, String formName, Set<URI> referrers) implements ChangeEvent {}

    record ViewCreated(URI source, String viewName) implements ChangeEvent {}

    record ViewDeleted(URI source, String formName, String viewName) implements ChangeEvent {}

    record PageCreated(URI source, String pageName) implements ChangeEvent {}

    record PageDeleted(URI source, String pageName) implements ChangeEvent {}
}
