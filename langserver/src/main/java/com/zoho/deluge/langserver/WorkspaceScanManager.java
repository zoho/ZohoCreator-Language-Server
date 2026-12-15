package com.zoho.deluge.langserver;

import com.zoho.deluge.langserver.document.DocumentStore;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable;
import org.eclipse.lsp4j.Diagnostic;

import java.io.File;
import java.net.URI;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ScheduledFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

class WorkspaceScanManager {

    private static final Logger LOGGER = Logger.getLogger(WorkspaceScanManager.class.getName());
    private static final long SCAN_DEBOUNCE_MS = 2000L;

    private final DocumentStore                 documents;
    private final WorkspaceSymbolTable          symbolTable;
    private final WorkspaceFileScanner          fileScanner;
    private final CrossFileRevalidationTracker  revalidationTracker;
    private final AppDiagnosticsScanner         appDiagnosticsScanner;
    private final ValidationQueue               validationQueue;

    private volatile ScheduledFuture<?> pendingScan;

    private final Set<String> scannedAppRoots = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final Object appScanLock = new Object();

    WorkspaceScanManager(DocumentStore documents,
                         WorkspaceSymbolTable symbolTable,
                         WorkspaceFileScanner fileScanner,
                         CrossFileRevalidationTracker revalidationTracker,
                         AppDiagnosticsScanner appDiagnosticsScanner,
                         ValidationQueue validationQueue) {
        this.documents             = documents;
        this.symbolTable           = symbolTable;
        this.fileScanner           = fileScanner;
        this.revalidationTracker   = revalidationTracker;
        this.appDiagnosticsScanner = appDiagnosticsScanner;
        this.validationQueue       = validationQueue;
    }

    void execute(Runnable task) { validationQueue.execute(task); }

    void scheduleWorkspaceScan(boolean debounce) {
        if (!symbolTable.isLoaded()) {
            return;
        }
        synchronized (this) {
            if (pendingScan != null && !pendingScan.isDone()) {
                pendingScan.cancel(false);
            }
            long delay = debounce ? SCAN_DEBOUNCE_MS : 0L;
            pendingScan = validationQueue.schedule(this::runScheduledRescan, delay);
        }
    }

    void runScheduledRescan() {
        Set<URI> dirty = revalidationTracker.getCrossFileDirtyFiles();
        if (dirty.isEmpty()) {
            return;
        }
        Set<URI> openUris = new HashSet<>(documents.getOpenURIs());
        LOGGER.log(Level.INFO, "Scheduled rescan: {0} cross-file dirty file(s)", dirty.size());

        for (URI fileUri : new HashSet<>(dirty)) {
            if (openUris.contains(fileUri)) {
                continue;
            }
            appDiagnosticsScanner.validateAndPublish(fileUri);
        }
    }

    void ensureAppScanned(URI documentURI) {
        String appRootPath = com.zoho.deluge.langserver.v1.compiler.application.symboltable
                .WorkspaceSymbolTable.deriveAppRootPathFromPath(documentURI);
        if (appRootPath == null) {
            return;
        }
        File appRootDir = new File(appRootPath);
        String key = appRootDir.getAbsolutePath();
        if (scannedAppRoots.contains(key) || !appRootDir.isDirectory()) {
            return;
        }
        synchronized (appScanLock) {
            if (scannedAppRoots.contains(key)) {
                return;
            }
            LOGGER.log(Level.INFO, "On-demand app scan (standalone file open): {0}", key);
            Set<URI> openUris = new HashSet<>(documents.getOpenURIs());
            appDiagnosticsScanner.scanAppDirectory(appRootDir.toPath(),
                    AppDiagnosticsScanner.ScanPolicy.editorAware(openUris));
            scannedAppRoots.add(key);
        }
    }

    void markAppScanned(Path appDir) {
        scannedAppRoots.add(appDir.toFile().getAbsolutePath());
    }

    void runWorkspaceScan() {
        LOGGER.log(Level.INFO, "Workspace scan started");
        try {
            Set<URI> openUris = new HashSet<>(documents.getOpenURIs());

            String rootPath = fileScanner.getWorkspaceRootPath();
            if (rootPath != null) {
                File workspaceRoot = new File(rootPath);
                File[] appDirs = workspaceRoot.isDirectory()
                        ? workspaceRoot.listFiles(File::isDirectory) : null;
                if (appDirs != null) {
                    for (File appDir : appDirs) {
                        appDiagnosticsScanner.scanAppDirectory(appDir.toPath(),
                                AppDiagnosticsScanner.ScanPolicy.editorAware(openUris));
                        markAppScanned(appDir.toPath());
                    }
                }
            }

            revalidateOpenCrossFileDirtyFiles();

            LOGGER.log(Level.INFO, "Workspace scan complete");
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Exception during workspace scan", e);
        }
    }

    private void revalidateOpenCrossFileDirtyFiles() {
        Set<URI> openUris = documents.getOpenURIs();
        List<URI> openDirty = new ArrayList<>();
        for (URI fileUri : revalidationTracker.getCrossFileDirtyFiles()) {
            if (openUris.contains(fileUri)) {
                openDirty.add(fileUri);
            }
        }
        if (!openDirty.isEmpty()) {
            LOGGER.log(Level.INFO, "Post-scan: queueing {0} open file(s) with cross-file errors", openDirty.size());
            validationQueue.enqueue(openDirty);
        }
    }

    void validateDeferredRelatedForms() {
        if (!symbolTable.isLoaded()) {
            return;
        }
        LOGGER.log(Level.INFO, "Running deferred related-form validation");
        int count = 0;

        Set<URI> dirtySnapshot = new HashSet<>(revalidationTracker.getCrossFileDirtyFiles());
        for (var appEntry : symbolTable.getApps().entrySet()) {

            for (var formEntry : new HashMap<>(appEntry.getValue().getForms()).entrySet()) {
                var formSymbol = formEntry.getValue();
                if (formSymbol.getLookupTargets().isEmpty()) {
                    continue;
                }

                URI formUri = formSymbol.getSourceUri();
                if (formUri == null || documents.getOpenURIs().contains(formUri)) {
                    continue;
                }

                if (!dirtySnapshot.contains(formUri)) {
                    continue;
                }

                boolean hasResolved = formSymbol.getLookupTargets().stream()
                        .map(t -> appEntry.getValue().getForm(t))
                        .anyMatch(f -> f != null && !f.getFieldNames().isEmpty());
                if (!hasResolved) {
                    continue;
                }

                List<Diagnostic> diagnostics = appDiagnosticsScanner.validate(formUri,
                        com.zoho.deluge.langserver.util.ContentSource.EDITOR_THEN_DISK);
                if (diagnostics == null) { continue; }

                appDiagnosticsScanner.publish(formUri, diagnostics);
                count++;
            }
        }
        LOGGER.log(Level.INFO, "Deferred related-form validation complete: {0} form(s)", count);
    }

    void shutdown() { validationQueue.shutdown(); }
}
