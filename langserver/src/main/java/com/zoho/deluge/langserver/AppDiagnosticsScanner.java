package com.zoho.deluge.langserver;

import com.zoho.deluge.langserver.util.ContentSource;
import com.zoho.deluge.langserver.util.FileContentsTracker;
import org.eclipse.lsp4j.Diagnostic;

import java.io.File;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

class AppDiagnosticsScanner {

    private static final Logger LOGGER = Logger.getLogger(AppDiagnosticsScanner.class.getName());
    private static final long MAX_FILE_SIZE = 50_000_000L;

    private static final long FILE_WARN_THRESHOLD_MS = 500L;

    private final Map<String, Long> passTimings = new LinkedHashMap<>();

    private final FileContentsTracker           fileContentsTracker;
    private final AppFileValidator              appFileValidator;
    private final CrossFileRevalidationTracker  revalidationTracker;
    private final FileValidationPipeline        pipeline;
    private final ValidationResultSink          sink;
    private final DelugeLanguageServer          langServer;

    AppDiagnosticsScanner(FileContentsTracker fileContentsTracker,
                          AppFileValidator appFileValidator,
                          CrossFileRevalidationTracker revalidationTracker,
                          FileValidationPipeline pipeline,
                          ValidationResultSink sink,
                          DelugeLanguageServer langServer) {
        this.fileContentsTracker = fileContentsTracker;
        this.appFileValidator    = appFileValidator;
        this.revalidationTracker = revalidationTracker;
        this.pipeline            = pipeline;
        this.sink                = sink;
        this.langServer          = langServer;
    }

    record ScanPolicy(Set<URI> skip, ContentSource source, Set<URI> mcpOnly) {

        static ScanPolicy editorAware(Set<URI> openUris) {
            return new ScanPolicy(openUris, ContentSource.EDITOR_THEN_DISK, Collections.emptySet());
        }

        static ScanPolicy diskSnapshot(Set<URI> openUris) {
            return new ScanPolicy(Collections.emptySet(), ContentSource.DISK_ONLY, openUris);
        }

        boolean skips(URI uri) { return skip.contains(uri); }

        DiagnosticChannel channelFor(URI uri) {
            return mcpOnly.contains(uri) ? DiagnosticChannel.MCP : DiagnosticChannel.ALL;
        }
    }

    Map<String, Long> getPassTimings() { return Collections.unmodifiableMap(passTimings); }

    List<Diagnostic> validate(URI fileUri, ContentSource source) {
        FileValidationPipeline.Result result = validateResult(fileUri, source);
        return result == null ? null : result.diagnostics();
    }

    FileValidationPipeline.Result validateResult(URI fileUri, ContentSource source) {

        boolean fromDisk = source == ContentSource.DISK_ONLY
                || fileContentsTracker.documents().getContents(fileUri) == null;
        File file = DiskDiagnosticsCache.asFile(fileUri);
        DiskDiagnosticsCache.Stamp stamp = fromDisk && file != null && file.isFile()
                ? DiskDiagnosticsCache.Stamp.of(file) : null;
        String content = readContentIfValid(fileUri, source);
        if (content == null) {
            return null;
        }
        FileValidationPipeline.Result result =
                pipeline.validate(fileUri, content, FileValidationPipeline.Options.closed(source));
        if (result.failed()) {

            return null;
        }
        sink.record(fileUri, result);
        if (stamp != null) {
            sink.recordDisk(fileUri, stamp, result.diagnostics());
        }
        return result;
    }

    static Map<String, DiskDiagnosticsCache.Stamp> listAppFiles(java.nio.file.Path appDir) {
        Map<String, DiskDiagnosticsCache.Stamp> out = new java.util.TreeMap<>();
        File root = appDir.toAbsolutePath().normalize().toFile();
        for (String top : CreatorApplicationDirectorySchema.APP_TOP_LEVEL_DIRS) {
            listFiles(new File(root, top), out);
        }
        return out;
    }

    private static void listFiles(File dir, Map<String, DiskDiagnosticsCache.Stamp> out) {
        File[] entries = dir.listFiles();
        if (entries == null) {
            return;
        }
        for (File entry : entries) {
            if (entry.isDirectory()) {
                if (!".zcreator".equals(entry.getName())) {
                    listFiles(entry, out);
                }
            } else if (entry.isFile() && isSupportedScriptFile(entry.getName()) && entry.length() <= MAX_FILE_SIZE) {
                out.put(entry.getAbsolutePath(), DiskDiagnosticsCache.Stamp.of(entry));
            }
        }
    }

    List<Diagnostic> validateAndPublish(URI fileUri, ContentSource source, DiagnosticChannel channel) {
        List<Diagnostic> diagnostics = validate(fileUri, source);
        if (diagnostics == null) {
            return null;
        }
        sink.publish(fileUri, diagnostics, false, channel);
        return diagnostics;
    }

    List<Diagnostic> validateAndPublish(URI fileUri) {
        return validateAndPublish(fileUri, ContentSource.EDITOR_THEN_DISK, DiagnosticChannel.ALL);
    }

    void publish(URI fileUri, List<Diagnostic> diagnostics) {
        sink.publish(fileUri, diagnostics, false, DiagnosticChannel.ALL);
    }

    private String readContentIfValid(URI fileUri, ContentSource source) {
        try {
            if (!langServer.getEditor().fileExists(fileUri)
                    || langServer.getEditor().fileSize(fileUri) > MAX_FILE_SIZE) {
                return null;
            }
            return fileContentsTracker.documents().readContents(fileUri, source,
                    u -> langServer.getEditor().readFileContent(u));
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to read: {0}", fileUri);
            return null;
        }
    }

    private void preParsePermissionsFile(URI fileUri, ContentSource source) {
        String content = readContentIfValid(fileUri, source);
        if (content != null) {
            pipeline.validate(fileUri, content, FileValidationPipeline.Options.closed(source));
        }
    }

    void scanAppDirectory(Path appDir, ScanPolicy policy) {
        passTimings.clear();
        File componentsDir = appDir.resolve(CreatorApplicationDirectorySchema.COMPONENTS_DIR).toFile();
        long t;

        t = System.currentTimeMillis();
        if (componentsDir.isDirectory()) {
            File[] formDirs = componentsDir.listFiles(File::isDirectory);
            if (formDirs != null) {
                for (File formDir : formDirs) {
                    File dsFile = WorkspaceFileScanner.findDsFileInFormDir(formDir);
                    if (dsFile == null) { continue; }
                    URI formUri = dsFile.toURI();
                    if (!policy.skips(formUri)) {
                        LOGGER.log(Level.FINE, "[appScan/1a-forms] Pre-parsing: {0}", formUri);
                        appFileValidator.preParseFormFile(formUri, policy.source());
                    }
                }
            }
        }
        recordPass("1a-forms", t);

        t = System.currentTimeMillis();
        File functionsDir = appDir.resolve(CreatorApplicationDirectorySchema.LIBRARY_FUNCTIONS_DIR).toFile();
        if (functionsDir.isDirectory()) {
            preParseFunctions(functionsDir, policy);
        }
        recordPass("1b-functions", t);

        t = System.currentTimeMillis();
        File pagesDir = appDir.resolve(CreatorApplicationDirectorySchema.PAGES_DIR).toFile();
        if (pagesDir.isDirectory()) {
            preParsePages(pagesDir, policy);
        }
        recordPass("1c-pages", t);

        t = System.currentTimeMillis();
        File connectorsDir = appDir.resolve(CreatorApplicationDirectorySchema.LIBRARY_CONNECTORS_DIR).toFile();
        if (connectorsDir.isDirectory()) {
            File[] connectorFiles = connectorsDir.listFiles(
                    f -> f.isFile() && f.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION));
            if (connectorFiles != null) {
                for (File connectorFile : connectorFiles) {
                    URI connectorUri = connectorFile.toURI();
                    if (!policy.skips(connectorUri)) {
                        appFileValidator.preParseConnectorFile(connectorUri, policy.source());
                    }
                }
            }
        }
        recordPass("1c2-connectors", t);

        t = System.currentTimeMillis();
        File connectionsDir = appDir.resolve(CreatorApplicationDirectorySchema.LIBRARY_CONNECTIONS_DIR).toFile();
        if (connectionsDir.isDirectory()) {
            File[] connectionFiles = connectionsDir.listFiles(
                    f -> f.isFile() && f.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION));
            if (connectionFiles != null) {
                for (File connectionFile : connectionFiles) {
                    URI connectionsUri = connectionFile.toURI();
                    if (!policy.skips(connectionsUri)) {
                        LOGGER.log(Level.FINE, "[appScan/1d-connections] Pre-parsing: {0}", connectionsUri);
                        appFileValidator.preParseConnectionsFile(connectionsUri, policy.source());
                    }
                }
            }
        }
        recordPass("1d-connections", t);

        t = System.currentTimeMillis();
        File datasourcesDir = appDir.resolve(CreatorApplicationDirectorySchema.LIBRARY_DATASOURCES_DIR).toFile();
        if (datasourcesDir.isDirectory()) {
            File[] datasourceFiles = datasourcesDir.listFiles(
                    f -> f.isFile() && f.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION));
            if (datasourceFiles != null) {
                for (File datasourceFile : datasourceFiles) {
                    URI datasourceUri = datasourceFile.toURI();
                    if (!policy.skips(datasourceUri)) {
                        LOGGER.log(Level.FINE, "[appScan/1d2-datasources] Pre-parsing: {0}", datasourceUri);
                        appFileValidator.preParseDatasourceFile(datasourceUri, policy.source());
                    }
                }
            }
        }
        recordPass("1d2-datasources", t);

        t = System.currentTimeMillis();
        File variablesDsFile = new File(appDir.toFile(), CreatorApplicationDirectorySchema.LIBRARY_APP_VARIABLES_PATH);
        if (variablesDsFile.isFile()) {
            URI variablesUri = variablesDsFile.toURI();
            if (!policy.skips(variablesUri)) {
                LOGGER.log(Level.FINE, "[appScan/1e-variables] Pre-parsing: {0}", variablesUri);
                appFileValidator.preParseAppVariablesFile(variablesUri, policy.source());
            }
        }
        recordPass("1e-variables", t);

        t = System.currentTimeMillis();
        File preParsedPermissionsDir = appDir.resolve(CreatorApplicationDirectorySchema.PERMISSIONS_DIR).toFile();
        if (preParsedPermissionsDir.isDirectory()) {
            File rolesFile = new File(preParsedPermissionsDir, CreatorApplicationDirectorySchema.ROLES_DS_FILENAME);
            if (rolesFile.isFile()) {
                URI rolesUri = rolesFile.toURI();
                if (!policy.skips(rolesUri)) {
                    LOGGER.log(Level.FINE, "[appScan/1f-permissions] Pre-parsing roles.ds: {0}", rolesUri);
                    preParsePermissionsFile(rolesUri, policy.source());
                }
            }

            preParsePermissions(preParsedPermissionsDir, policy);
        }
        recordPass("1f-permissions", t);

        t = System.currentTimeMillis();
        WorkspaceFileScanner.refreshReportWorkflowRefs(
                componentsDir, fileContentsTracker.getSymbolTable());
        WorkspaceFileScanner.refreshFormViewNames(
                componentsDir, fileContentsTracker.getSymbolTable());
        WorkspaceFileScanner.refreshDeviceUiViewNames(
                componentsDir, fileContentsTracker.getSymbolTable());
        if (componentsDir.isDirectory()) {
            LOGGER.log(Level.INFO, "[appScan/2.1] Validating components/");
            List<File> deviceUiReportFiles = new ArrayList<>();
            scanDirSkippingDeviceUI(componentsDir, policy, deviceUiReportFiles);
            LOGGER.log(Level.INFO, "[appScan/2.1b] Validating deferred DeviceUI report files ({0})",
                    deviceUiReportFiles.size());
            for (File f : deviceUiReportFiles) {
                scanFile(f, policy);
            }
        }
        recordPass("2.1-components", t);

        t = System.currentTimeMillis();
        if (pagesDir.isDirectory()) {
            LOGGER.log(Level.INFO, "[appScan/2.2] Validating pages/");
            scanDir(pagesDir, policy);
        }
        recordPass("2.2-pages", t);

        t = System.currentTimeMillis();
        File uiDir = appDir.resolve(CreatorApplicationDirectorySchema.DEVICES_DIR).toFile();
        if (uiDir.isDirectory()) {
            LOGGER.log(Level.INFO, "[appScan/2.3] Validating devices/");
            scanDir(uiDir, policy);
        }
        recordPass("2.3-ui", t);

        t = System.currentTimeMillis();
        File permissionsDir = appDir.resolve(CreatorApplicationDirectorySchema.PERMISSIONS_DIR).toFile();
        if (permissionsDir.isDirectory()) {
            LOGGER.log(Level.INFO, "[appScan/2.4] Validating permissions/ (roles then profiles)");
            File rolesFile = new File(permissionsDir, CreatorApplicationDirectorySchema.ROLES_DS_FILENAME);
            if (rolesFile.isFile()) {
                scanFile(rolesFile, policy);
            }
            scanDir(permissionsDir, policy);
        }
        recordPass("2.4-permissions", t);

        t = System.currentTimeMillis();
        File libraryDir = appDir.resolve(CreatorApplicationDirectorySchema.LIBRARY_DIR).toFile();
        if (libraryDir.isDirectory()) {
            LOGGER.log(Level.INFO, "[appScan/2.5] Validating library/");
            scanDir(libraryDir, policy);
        }
        recordPass("2.5-library", t);

        t = System.currentTimeMillis();
        for (String dirName : new String[]{
                CreatorApplicationDirectorySchema.COMMON_DIR,
                CreatorApplicationDirectorySchema.CUSTOMIZATION_DIR}) {
            File dir = appDir.resolve(dirName).toFile();
            if (dir.isDirectory()) {
                LOGGER.log(Level.INFO, "[appScan/2.6] Validating {0}/", dirName);
                scanDir(dir, policy);
            }
        }
        recordPass("2.6-config", t);

        t = System.currentTimeMillis();
        revalidateCrossFileDirty(appDir, policy);
        recordPass("revalidation", t);

        LOGGER.log(Level.INFO, "[appScan] Scan complete for: {0}", appDir);
    }

    private void recordPass(String name, long startMs) {
        long elapsed = System.currentTimeMillis() - startMs;
        passTimings.put(name, elapsed);
        LOGGER.log(Level.INFO, "[appScan/{0}] {1} ms", new Object[]{name, elapsed});
    }

    private void scanDir(File dir, ScanPolicy policy) {
        File[] entries = dir.listFiles();
        if (entries == null) { return; }
        for (File entry : entries) {
            if (entry.isDirectory()) {
                if (".zcreator".equals(entry.getName())) { continue; }
                scanDir(entry, policy);
            } else if (entry.isFile() && isSupportedScriptFile(entry.getName())) {
                scanFile(entry, policy);
            }
        }
    }

    private void scanDirSkippingDeviceUI(File dir, ScanPolicy policy, List<File> deferred) {
        File[] entries = dir.listFiles();
        if (entries == null) { return; }
        for (File entry : entries) {
            if (entry.isDirectory()) {
                String name = entry.getName();
                if (".zcreator".equals(name)) { continue; }
                if (CreatorApplicationDirectorySchema.REPORT_DEVICES_SUBDIR.equalsIgnoreCase(name)) {
                    collectSupportedFiles(entry, deferred);
                    continue;
                }
                scanDirSkippingDeviceUI(entry, policy, deferred);
            } else if (entry.isFile() && isSupportedScriptFile(entry.getName())) {
                scanFile(entry, policy);
            }
        }
    }

    private static void collectSupportedFiles(File dir, List<File> result) {
        File[] entries = dir.listFiles();
        if (entries == null) { return; }
        for (File entry : entries) {
            if (entry.isDirectory()) {
                collectSupportedFiles(entry, result);
            } else if (entry.isFile() && isSupportedScriptFile(entry.getName())) {
                result.add(entry);
            }
        }
    }

    private void scanFile(File file, ScanPolicy policy) {
        URI fileUri = file.toURI();
        long t0 = System.currentTimeMillis();
        validateAndPublish(fileUri, policy.source(), policy.channelFor(fileUri));
        long elapsed = System.currentTimeMillis() - t0;
        if (elapsed >= FILE_WARN_THRESHOLD_MS) {
            LOGGER.log(Level.WARNING, "[appScan] SLOW {0} ms  {1}", new Object[]{elapsed, fileUri});
        } else {
            LOGGER.log(Level.FINE, "[appScan] {0} ms  {1}", new Object[]{elapsed, fileUri});
        }
    }

    private void preParseFunctions(File dir, ScanPolicy policy) {
        File[] entries = dir.listFiles();
        if (entries == null) { return; }
        for (File entry : entries) {
            if (entry.isDirectory()) {
                preParseFunctions(entry, policy);
            } else if (entry.isFile() && entry.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
                URI fnUri = entry.toURI();
                if (!policy.skips(fnUri) && entry.length() <= MAX_FILE_SIZE) {
                    LOGGER.log(Level.INFO, "[appScan/1b-fns] Pre-parsing function: {0}", fnUri);
                    appFileValidator.preParseFunctionFile(fnUri, policy.source());
                }
            }
        }
    }

    private void preParsePages(File dir, ScanPolicy policy) {
        File[] entries = dir.listFiles();
        if (entries == null) { return; }
        for (File entry : entries) {
            if (entry.isDirectory()) {
                preParsePages(entry, policy);
            } else if (entry.isFile() && (entry.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)
                    || (entry.getName().endsWith(CreatorApplicationDirectorySchema.ZML_EXTENSION)
                        && WorkspaceFileScanner.pageNameOfMainFile(entry.toURI()) != null))) {

                URI pageUri = entry.toURI();
                if (!policy.skips(pageUri) && entry.length() <= MAX_FILE_SIZE) {
                    LOGGER.log(Level.INFO, "[appScan/1c-pages] Pre-parsing page: {0}", pageUri);
                    appFileValidator.preParsePageFile(pageUri, policy.source());
                }
            } else if (entry.isFile() && entry.getName().endsWith(CreatorApplicationDirectorySchema.DSCRIPT_EXTENSION)) {
                URI pageUri = entry.toURI();
                if (entry.length() <= MAX_FILE_SIZE) {
                    LOGGER.log(Level.INFO, "[appScan/1c-pages] Pre-parsing Design Studio page: {0}", pageUri);
                    appFileValidator.preParseDscriptPageFile(pageUri, policy.source());
                }
            }
        }
    }

    private void preParsePermissions(File dir, ScanPolicy policy) {
        File[] entries = dir.listFiles();
        if (entries == null) { return; }
        for (File entry : entries) {
            if (entry.isDirectory()) {
                preParsePermissions(entry, policy);
            } else if (entry.isFile() && entry.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
                URI fileUri = entry.toURI();
                if (!policy.skips(fileUri) && entry.length() <= MAX_FILE_SIZE) {
                    LOGGER.log(Level.INFO, "[appScan/1f-permissions] Pre-parsing profile: {0}", fileUri);
                    preParsePermissionsFile(fileUri, policy.source());
                }
            }
        }
    }

    private void revalidateCrossFileDirty(Path appDir, ScanPolicy policy) {
        Set<URI> dirty = revalidationTracker.getCrossFileDirtyFiles();
        if (dirty.isEmpty()) { return; }
        int count = 0;
        for (URI fileUri : new HashSet<>(dirty)) {
            if (policy.skips(fileUri)) { continue; }
            if (!isUnder(fileUri, appDir)) { continue; }
            LOGGER.log(Level.INFO, "[appScan/revalidate] Re-validating cross-file dirty: {0}", fileUri);
            if (validateAndPublish(fileUri, policy.source(), policy.channelFor(fileUri)) != null) {
                count++;
            }
        }
        if (count > 0) {
            LOGGER.log(Level.INFO, "[appScan/revalidate] Re-validated {0} cross-file dirty file(s)", count);
        }
    }

    static boolean isUnder(URI uri, Path dir) {
        String path = uri.getPath();
        return path != null && java.nio.file.Paths.get(path).startsWith(dir.toAbsolutePath());
    }

    private static boolean isSupportedScriptFile(String name) {
        return CreatorApplicationDirectorySchema.isApplicationFile(name);
    }
}
