package com.zoho.deluge.mcp;

import org.eclipse.lsp4j.*;
import org.eclipse.lsp4j.services.LanguageClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class MCPLanguageClient implements LanguageClient {

    private final Map<String, List<Diagnostic>> diagnosticsMap = new ConcurrentHashMap<>();

    @Override
    public void telemetryEvent(Object object) {

    }

    @Override
    public void publishDiagnostics(PublishDiagnosticsParams params) {
        String uri = params.getUri();

        int idx = uri.indexOf('?');
        String key = idx > 0 ? uri.substring(0, idx) : uri;
        diagnosticsMap.put(normalizeFileUri(key), params.getDiagnostics() != null
                ? params.getDiagnostics()
                : new ArrayList<>());
    }

    @Override
    public void showMessage(MessageParams messageParams) {

    }

    @Override
    public CompletableFuture<MessageActionItem> showMessageRequest(ShowMessageRequestParams params) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public void logMessage(MessageParams message) {

    }

    static String normalizeFileUri(String uri) {
        if (uri == null) {
            return null;
        }
        if (uri.startsWith("file:///")) {
            return uri;
        }
        if (uri.startsWith("file://")) {
            return "file:///" + uri.substring(7);
        }
        if (uri.startsWith("file:/")) {
            return "file:///" + uri.substring(6);
        }
        return uri;
    }

    public List<Diagnostic> getDiagnostics(String uri) {
        int idx = uri.indexOf('?');
        String key = idx > 0 ? uri.substring(0, idx) : uri;
        return diagnosticsMap.getOrDefault(normalizeFileUri(key), new ArrayList<>());
    }

    public void clearDiagnostics(String uri) {
        int idx = uri.indexOf('?');
        String key = idx > 0 ? uri.substring(0, idx) : uri;
        diagnosticsMap.remove(normalizeFileUri(key));
    }

    public void clearDiagnosticsForApp(String appDirUriPrefix) {
        String normalizedPrefix = normalizeFileUri(appDirUriPrefix);
        diagnosticsMap.keySet().removeIf(key -> key.startsWith(normalizedPrefix));
    }

    public Map<String, List<Diagnostic>> getAllDiagnostics() {
        return diagnosticsMap;
    }
}
