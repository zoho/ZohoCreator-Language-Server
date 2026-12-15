package com.zoho.deluge.langserver;

import org.eclipse.lsp4j.ApplyWorkspaceEditParams;
import org.eclipse.lsp4j.ApplyWorkspaceEditResponse;
import org.eclipse.lsp4j.ConfigurationParams;
import org.eclipse.lsp4j.MessageActionItem;
import org.eclipse.lsp4j.MessageParams;
import org.eclipse.lsp4j.PublishDiagnosticsParams;
import org.eclipse.lsp4j.RegistrationParams;
import org.eclipse.lsp4j.ShowMessageRequestParams;
import org.eclipse.lsp4j.UnregistrationParams;
import org.eclipse.lsp4j.WorkspaceFolder;
import org.eclipse.lsp4j.services.LanguageClient;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public class CompositeLanguageClient implements LanguageClient {

    private final LanguageClient primary;
    private final LanguageClient secondary;

    public CompositeLanguageClient(LanguageClient primary, LanguageClient secondary) {
        this.primary = primary;
        this.secondary = secondary;
    }

    @Override
    public void publishDiagnostics(PublishDiagnosticsParams params) {
        primary.publishDiagnostics(params);
        secondary.publishDiagnostics(params);
    }

    LanguageClient getPrimary() { return primary; }

    LanguageClient getSecondary() { return secondary; }

    @Override
    public void telemetryEvent(Object object) {
        primary.telemetryEvent(object);
    }

    @Override
    public void showMessage(MessageParams messageParams) {
        primary.showMessage(messageParams);
    }

    @Override
    public CompletableFuture<MessageActionItem> showMessageRequest(ShowMessageRequestParams params) {
        return primary.showMessageRequest(params);
    }

    @Override
    public void logMessage(MessageParams message) {
        primary.logMessage(message);
    }

    @Override
    public CompletableFuture<Void> registerCapability(RegistrationParams params) {
        return primary.registerCapability(params);
    }

    @Override
    public CompletableFuture<Void> unregisterCapability(UnregistrationParams params) {
        return primary.unregisterCapability(params);
    }

    @Override
    public CompletableFuture<ApplyWorkspaceEditResponse> applyEdit(ApplyWorkspaceEditParams params) {
        return primary.applyEdit(params);
    }

    @Override
    public CompletableFuture<List<WorkspaceFolder>> workspaceFolders() {
        return primary.workspaceFolders();
    }

    @Override
    public CompletableFuture<List<Object>> configuration(ConfigurationParams configurationParams) {
        return primary.configuration(configurationParams);
    }
}
