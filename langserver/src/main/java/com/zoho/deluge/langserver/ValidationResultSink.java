package com.zoho.deluge.langserver;

import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.PublishDiagnosticsParams;
import org.eclipse.lsp4j.services.LanguageClient;

import java.net.URI;
import java.util.List;

final class ValidationResultSink {

    private final CrossFileRevalidationTracker revalidationTracker;
    private final DelugeLanguageServer         langServer;

    private final java.util.Set<URI> knownFiles = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private final DiskDiagnosticsCache diskCache = new DiskDiagnosticsCache();

    ValidationResultSink(CrossFileRevalidationTracker revalidationTracker,
                         DelugeLanguageServer langServer) {
        this.revalidationTracker = revalidationTracker;
        this.langServer          = langServer;
    }

    void record(URI uri, FileValidationPipeline.Result result) {
        knownFiles.add(uri);
        revalidationTracker.track(uri, result.diagnostics());
    }

    java.util.Set<URI> knownFilesUnder(java.nio.file.Path folder) {
        java.util.Set<URI> out = new java.util.HashSet<>();
        for (URI u : knownFiles) {
            if (AppDiagnosticsScanner.isUnder(u, folder)) {
                out.add(u);
            }
        }
        return out;
    }

    void forget(URI uri) {
        knownFiles.remove(uri);
        diskCache.remove(uri);
    }

    void recordDisk(URI uri, DiskDiagnosticsCache.Stamp stamp, List<Diagnostic> diagnostics) {
        diskCache.put(uri, stamp, diagnostics);
    }

    DiskDiagnosticsCache diskCache() {
        return diskCache;
    }

    void publish(URI uri, List<Diagnostic> diagnostics, boolean semantic, DiagnosticChannel channel) {
        PublishDiagnosticsParams params = new PublishDiagnosticsParams(
                uri.toString() + (semantic ? "?semantic=true" : ""), diagnostics);
        LanguageClient client = langServer.getLanguageClient();
        if (client == null) {
            return;
        }
        if (client instanceof CompositeLanguageClient composite) {
            if (channel != DiagnosticChannel.MCP) {
                composite.getPrimary().publishDiagnostics(params);
            }
            if (channel != DiagnosticChannel.EDITOR) {
                composite.getSecondary().publishDiagnostics(params);
            }
            return;
        }

        if (channel != DiagnosticChannel.MCP) {
            client.publishDiagnostics(params);
        }
    }
}
