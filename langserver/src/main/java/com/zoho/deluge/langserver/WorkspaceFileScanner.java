package com.zoho.deluge.langserver;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable;

public class WorkspaceFileScanner {

    private static final Logger LOGGER = Logger.getLogger(WorkspaceFileScanner.class.getName());

    private static final Pattern DEVICE_UI_LINK_NAME =
            Pattern.compile("(?s)^.*?(\"[^\"]*\"|[A-Za-z_]\\w*)\\s*\\{");

    private static final Pattern CHAT_FILE_HEAD =
            Pattern.compile("(?im)^\\s*chat(\\s+\\w|s\\s*\\{)");

    private final WorkspaceSymbolTable symbolTable;
    private volatile String workspaceRootPath;

    public WorkspaceFileScanner(WorkspaceSymbolTable symbolTable) {
        this.symbolTable = symbolTable;
    }

    public String getWorkspaceRootPath() {
        return workspaceRootPath;
    }

    public void initialScan(String workspaceRootPath) {
        if (workspaceRootPath == null || workspaceRootPath.isEmpty()) {
            return;
        }
        this.workspaceRootPath = workspaceRootPath;
        symbolTable.clear();
        File workspaceRoot = new File(workspaceRootPath);
        if (!workspaceRoot.isDirectory()) {
            return;
        }
        File[] appDirs = workspaceRoot.listFiles(File::isDirectory);
        if (appDirs == null) {
            return;
        }
        int appCount = 0;
        for (File appDir : appDirs) {
            if (seedApp(appDir)) {
                appCount++;
            }
        }
        LOGGER.log(Level.INFO, "Workspace scanned: {0} app(s) found in {1}",
                new Object[]{appCount, workspaceRootPath});
    }

    void resetApp(File appDir) {
        symbolTable.removeApp(appDir.getName());
        seedApp(appDir);
    }

    private boolean seedApp(File appDir) {
        boolean hasForms = false;
        {
            String appName = appDir.getName().toLowerCase();
            File componentsDir = new File(appDir, CreatorApplicationDirectorySchema.COMPONENTS_DIR);
            if (componentsDir.isDirectory()) {
                File[] formDirs = componentsDir.listFiles(File::isDirectory);
                if (formDirs != null) {
                    AppSymbolTable appSymTable =
                            symbolTable.getOrCreateApp(appName);
                    for (File formDir : formDirs) {
                        File dsFile = findDsFileInFormDir(formDir);
                        if (dsFile != null) {
                            URI formFileUri = dsFile.toURI();

                            if (isChatDsFile(dsFile)) {
                                continue;
                            }

                            FormSymbol formSymbol =
                                    new FormSymbol(formFileUri, formDir.getName());
                            formSymbol.setFromWorkspaceScan(true);
                            appSymTable.putForm(formSymbol);

                            scanFormViewNames(formDir, formSymbol, appSymTable);

                            scanReportWorkflowNames(formDir, appSymTable);
                            appSymTable.markReportWorkflowScanDone();

                            scanReportWorkflowRefs(formDir, appSymTable);
                        } else {
                            LOGGER.log(Level.WARNING, "[initialScan] No .ds file found in form dir ''{0}'' — form will NOT be registered",
                                    formDir.getAbsolutePath());
                        }
                    }
                    hasForms = true;
                }
            }

            File pagesDir = new File(appDir, CreatorApplicationDirectorySchema.PAGES_DIR);
            if (pagesDir.isDirectory()) {
                AppSymbolTable appSymTable =
                        symbolTable.getOrCreateApp(appName);
                File[] pageEntries = pagesDir.listFiles();
                if (pageEntries != null) {
                    for (File pageEntry : pageEntries) {
                        String pageName;
                        URI pageUri;
                        if (pageEntry.isDirectory()) {

                            pageName = pageEntry.getName();
                            File inDir = findPageMainFile(pageEntry);
                            if (inDir == null) { continue; }
                            pageUri = inDir.toURI();
                        } else {
                            continue;
                        }

                        appSymTable.registerPage(pageUri, pageName);
                    }
                }
            }

            if (!componentsDir.isDirectory() && !pagesDir.isDirectory()) {
                for (String dirName : new String[]{
                        CreatorApplicationDirectorySchema.LIBRARY_DIR,
                        CreatorApplicationDirectorySchema.COMMON_DIR,
                        CreatorApplicationDirectorySchema.DEVICES_DIR,
                        CreatorApplicationDirectorySchema.PERMISSIONS_DIR,
                        CreatorApplicationDirectorySchema.CUSTOMIZATION_DIR}) {
                    if (new File(appDir, dirName).isDirectory()) {
                        symbolTable.getOrCreateApp(appName);
                        break;
                    }
                }
            }
        }
        return hasForms;
    }

    public void registerExternalFile(URI fileUri) {
        String appName = deriveAppNameFromUri(fileUri);
        if (appName == null) {
            return;
        }
        String appLower = appName.toLowerCase();
        String path = fileUri.getPath();
        if (path == null) {
            return;
        }

        String lowerPath = path.toLowerCase(Locale.ROOT);
        if (path.contains("/" + CreatorApplicationDirectorySchema.FORM_SUBDIR + "/")) {
            String formName = deriveFormNameFromUri(fileUri);
            if (formName == null) {
                return;
            }
            AppSymbolTable appSymTable = symbolTable.getOrCreateApp(appLower);
            if (appSymTable.getForm(formName) == null) {
                FormSymbol formSymbol = new FormSymbol(fileUri, formName);
                formSymbol.setFromWorkspaceScan(true);
                appSymTable.putForm(formSymbol);
            }
        } else if (viewNameOfMainFile(fileUri) != null) {

            String formName = deriveFormNameFromUri(fileUri);
            String viewName = deriveComponentNameAfterSegment(path, "/" + CreatorApplicationDirectorySchema.REPORTS_DIR + "/");
            if (formName != null && viewName != null) {
                AppSymbolTable appSymTable = symbolTable.getOrCreateApp(appLower);
                FormSymbol form = appSymTable.getForm(formName);
                if (form != null) {
                    addViewPlaceholder(appSymTable, form, viewName, fileUri);
                }
            }
        } else {
            String pageName = pageNameOfMainFile(fileUri);
            if (pageName != null) {
                AppSymbolTable appSymTable = symbolTable.getOrCreateApp(appLower);
                appSymTable.registerPage(fileUri, pageName);
            }
        }
    }

    public void onDocumentClosed(URI uri) {
        FormSymbol closedForm = symbolTable.getFormByUri(uri);
        if (closedForm == null) {
            return;
        }

        boolean knownOnDisk = symbolTable.findAppForUri(uri) != null;
        if (knownOnDisk) {
            return;
        }
        boolean fileGone = !"file".equals(uri.getScheme()) || !new File(uri).exists();
        if (fileGone) {
            String appName = symbolTable.findAppForUri(uri);
            if (appName != null) {
                AppSymbolTable appTable = symbolTable.getApp(appName);
                if (appTable != null) {
                    appTable.removeFormByUri(uri);
                }
            }
        }
    }

    public void removeExternalFile(URI fileUri) {
        String path = fileUri.getPath();
        String lowerPath = path != null ? path.toLowerCase(Locale.ROOT) : "";

        String appName = deriveAppNameFromUri(fileUri);
        if (appName != null) {
            AppSymbolTable appTable = symbolTable.getApp(appName);
            if (appTable != null) {
                if (path != null && path.contains("/" + CreatorApplicationDirectorySchema.FORM_SUBDIR + "/")) {
                    appTable.removeFormByUri(fileUri);
                } else if (viewNameOfMainFile(fileUri) != null) {
                    String formName = deriveFormNameFromUri(fileUri);
                    String viewName = deriveComponentNameAfterSegment(path, "/" + CreatorApplicationDirectorySchema.REPORTS_DIR + "/");

                    appTable.removeViewsByUri(fileUri);
                    if (formName != null && viewName != null) {
                        FormSymbol form = appTable.getForm(formName);
                        URI owner = form != null ? form.getViewUri(viewName) : null;
                        if (form != null && (owner == null || owner.equals(fileUri))) {
                            form.removeViewName(viewName);
                        }
                    }

                    appTable.clearReferencesFrom(fileUri);
                } else if (appTable.getPageNameForUri(fileUri) != null || pageNameOfMainFile(fileUri) != null) {

                    if (appTable.unregisterPageByUri(fileUri) == null) {
                        appTable.removePageName(pageNameOfMainFile(fileUri));
                    }
                } else if (appTable.getProfileNameForUri(fileUri) != null) {

                    appTable.removeProfileByUri(fileUri);
                    appTable.clearReferencesFrom(fileUri);
                } else if (path != null && lowerPath.endsWith("/" + CreatorApplicationDirectorySchema.PERMISSIONS_DIR + "/" + CreatorApplicationDirectorySchema.ROLES_DS_FILENAME)) {

                    appTable.setRoleNames(java.util.Collections.emptySet());
                    appTable.clearReferencesFrom(fileUri);
                }
            }
        }
    }

    public static String viewNameOfMainFile(URI fileUri) {
        String path = fileUri != null ? fileUri.getPath() : null;
        if (path == null || !path.toLowerCase(Locale.ROOT).endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
            return null;
        }
        String[] parts = path.replace('\\', '/').split("/");
        for (int i = 2; i < parts.length; i++) {
            if (CreatorApplicationDirectorySchema.REPORTS_DIR.equalsIgnoreCase(parts[i])
                    && CreatorApplicationDirectorySchema.COMPONENTS_DIR.equalsIgnoreCase(parts[i - 2])) {
                return (parts.length == i + 3 && !parts[i + 1].isEmpty()) ? parts[i + 1] : null;
            }
        }
        return null;
    }

    public static File findPageMainFile(File pageDir) {
        File[] files = pageDir.listFiles(f -> f.isFile()
                && CreatorApplicationDirectorySchema.isPageMainFileName(f.getName()));
        if (files == null || files.length == 0) {
            return null;
        }
        String folder = pageDir.getName().toLowerCase(Locale.ROOT);
        java.util.Arrays.sort(files, java.util.Comparator
                .comparing((File f) -> !f.getName().toLowerCase(Locale.ROOT).startsWith(folder))
                .thenComparing(f -> !f.getName().toLowerCase(Locale.ROOT)
                        .endsWith(CreatorApplicationDirectorySchema.ZML_EXTENSION))
                .thenComparing(f -> f.getName().toLowerCase(Locale.ROOT)
                        .endsWith(CreatorApplicationDirectorySchema.DSCRIPT_EXTENSION))
                .thenComparing(f -> f.getName().toLowerCase(Locale.ROOT)));
        return files[0];
    }

    static String dscriptPageFolder(URI uri) {
        String path = uri != null ? uri.getPath() : null;
        if (path == null || !path.endsWith(CreatorApplicationDirectorySchema.DSCRIPT_EXTENSION)) {
            return null;
        }
        String[] parts = path.split("/");
        return parts.length >= 3 && CreatorApplicationDirectorySchema.PAGES_DIR.equalsIgnoreCase(parts[parts.length - 3])
                ? parts[parts.length - 2] : null;
    }

    public static String pageNameOfMainFile(URI fileUri) {
        String path = fileUri.getPath();
        if (path == null) {
            return null;
        }
        String marker = "/" + CreatorApplicationDirectorySchema.PAGES_DIR + "/";
        int pagesIdx = path.toLowerCase(Locale.ROOT).lastIndexOf(marker);
        if (pagesIdx < 0) {
            return null;
        }
        String[] rest = path.substring(pagesIdx + marker.length()).split("/");
        if (rest.length != 2 || rest[0].isEmpty()) {
            return null;
        }
        return CreatorApplicationDirectorySchema.isPageMainFileName(rest[1]) ? rest[0] : null;
    }

    private static boolean isChatDsFile(File dsFile) {
        try {
            byte[] buf = new byte[256];
            int read;
            try (java.io.FileInputStream in = new java.io.FileInputStream(dsFile)) {
                read = in.read(buf);
            }
            if (read <= 0) { return false; }
            String head = new String(buf, 0, read, StandardCharsets.UTF_8);
            return CHAT_FILE_HEAD.matcher(head).find();
        } catch (Exception e) {
            return false;
        }
    }

    static File findDsFileInFormDir(File formDir) {

        File formsSubDir = new File(formDir, CreatorApplicationDirectorySchema.FORM_SUBDIR);
        if (formsSubDir.isDirectory()) {
            File named = new File(formsSubDir, formDir.getName() + CreatorApplicationDirectorySchema.DS_EXTENSION);
            if (named.isFile()) {
                return named;
            }
            File[] files = formsSubDir.listFiles(f -> f.isFile() && f.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION));
            if (files != null && files.length > 0) {
                return files[0];
            }
        }

        File named = new File(formDir, formDir.getName() + CreatorApplicationDirectorySchema.DS_EXTENSION);
        if (named.isFile()) {
            return named;
        }
        File[] files = formDir.listFiles(f -> f.isFile() && f.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION));
        if (files != null && files.length > 0) {
            return files[0];
        }
        return null;
    }

    private static void addViewPlaceholder(AppSymbolTable appSymTable, FormSymbol form,
                                           String folderName, URI viewFileUri) {
        if (viewFileUri != null && appSymTable != null && !appSymTable.viewNamesByUri(viewFileUri).isEmpty()) {
            return;
        }
        if (hasOnlyComments(viewFileUri)) {

            return;
        }
        form.addViewName(folderName, viewFileUri);
    }

    static boolean hasOnlyComments(URI fileUri) {
        if (fileUri == null) {
            return false;
        }
        try {
            String content = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(fileUri)),
                    java.nio.charset.StandardCharsets.UTF_8);
            return stripComments(content).isBlank();
        } catch (Exception e) {
            return false;
        }
    }

    static String stripComments(String content) {
        return content.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
    }

    private static File findDsFileInViewDir(File viewDir) {
        File[] files = viewDir.listFiles(f -> f.isFile() && f.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION));
        if (files != null && files.length > 0) {
            return files[0];
        }
        return null;
    }

    private static void scanFormViewNames(File formDir,
                                          FormSymbol formSymbol,
                                          AppSymbolTable appSymTable) {
        File reportsDir = new File(formDir, CreatorApplicationDirectorySchema.REPORTS_DIR);
        if (!reportsDir.isDirectory()) {
            return;
        }
        File[] entries = reportsDir.listFiles();
        if (entries == null || entries.length == 0) {
            return;
        }
        String formName = formSymbol.getLinkName();
        for (File entry : entries) {
            String entryName = entry.getName();
            if (entry.isDirectory()) {

                File devicesDir = new File(entry, CreatorApplicationDirectorySchema.REPORT_DEVICES_SUBDIR);
                if (devicesDir.isDirectory()) {

                    File dsInDir = findDsFileInViewDir(entry);
                    if (dsInDir != null) {
                        addViewPlaceholder(appSymTable, formSymbol, entryName, dsInDir.toURI());
                    }
                    if (dsInDir != null) {
                        appSymTable.recordFormReference(dsInDir.toURI(), formName);
                    }

                    File[] deviceFiles = devicesDir.listFiles(f -> f.isFile() && f.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION));
                    if (deviceFiles != null) {
                        for (File duiFile : deviceFiles) {
                            appSymTable.recordFormReference(duiFile.toURI(), formName);
                            formSymbol.addDeviceUiViewName(resolveDeviceUiViewName(duiFile));
                        }
                    }
                } else {

                    File dsInDir = findDsFileInViewDir(entry);
                    if (dsInDir != null) {
                        addViewPlaceholder(appSymTable, formSymbol, entryName, dsInDir.toURI());
                    }
                    if (dsInDir != null) {
                        appSymTable.recordFormReference(dsInDir.toURI(), formName);
                    }
                }
            }

        }
        formSymbol.markDeviceUiScanDone();
    }

    private static final Pattern FUNCTIONS_WORKFLOW_HEAD = Pattern.compile(
            "(?m)^\\s*(\\w+)\\s+as\\s+\"[^\"]*\"\\s*\\{\\s*type\\s*=\\s*functions\\b");

    private static void scanFunctionWorkflowsInFormWorkflows(File formDir, AppSymbolTable appSymTable) {
        File dir = new File(formDir, CreatorApplicationDirectorySchema.WORKFLOWS_FORM_DIR);
        File[] entries = dir.isDirectory() ? dir.listFiles() : null;
        if (entries == null) {
            return;
        }
        for (File entry : entries) {
            if (!entry.isFile() || !entry.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
                continue;
            }
            try {
                Matcher m = FUNCTIONS_WORKFLOW_HEAD.matcher(stripComments(Files.readString(entry.toPath(), StandardCharsets.UTF_8)));
                while (m.find()) {
                    appSymTable.addReportWorkflowName(m.group(1));
                }
            } catch (IOException e) {
                LOGGER.log(Level.FINE, "Unable to read " + entry, e);
            }
        }
    }

    private static void scanReportWorkflowNames(File formDir, AppSymbolTable appSymTable) {
        scanFunctionWorkflowsInFormWorkflows(formDir, appSymTable);
        File reportsDir = new File(formDir, CreatorApplicationDirectorySchema.REPORTS_DIR);
        if (!reportsDir.isDirectory()) {
            return;
        }
        File[] reportDirs = reportsDir.listFiles(File::isDirectory);
        if (reportDirs == null) {
            return;
        }
        for (File reportDir : reportDirs) {
            File rwDir = new File(reportDir, CreatorApplicationDirectorySchema.REPORT_BUTTON_WORKFLOWS_DIR);
            if (!rwDir.isDirectory()) {
                continue;
            }
            File[] entries = rwDir.listFiles();
            if (entries == null) {
                continue;
            }
            for (File entry : entries) {
                String name = entry.getName();
                if (entry.isFile() && name.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
                    appSymTable.addReportWorkflowName(name.substring(0, name.length() - 3));
                }
            }
        }
    }

    private static final Pattern REPORT_WORKFLOW_REF_PATTERN =
            Pattern.compile("(?i)\\bworkflow\\s*=\\s*([A-Za-z_][A-Za-z0-9_]*)");

    private static void scanReportWorkflowRefs(File formDir, AppSymbolTable appSymTable) {
        File reportsDir = new File(formDir, CreatorApplicationDirectorySchema.REPORTS_DIR);
        if (!reportsDir.isDirectory()) {
            return;
        }
        File[] reportDirs = reportsDir.listFiles(File::isDirectory);
        if (reportDirs == null || reportDirs.length == 0) {
            return;
        }
        for (File reportDir : reportDirs) {
            File[] reportFiles = reportDir.listFiles(
                    f -> f.isFile() && f.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION));
            if (reportFiles == null || reportFiles.length == 0) {
                continue;
            }
            for (File reportFile : reportFiles) {
                try {
                    String content = new String(Files.readAllBytes(reportFile.toPath()), StandardCharsets.UTF_8);
                    Set<String> refs = new HashSet<>();
                    Matcher m = REPORT_WORKFLOW_REF_PATTERN.matcher(content);
                    while (m.find()) {
                        refs.add(m.group(1));
                    }
                    appSymTable.setReferencedWorkflowsForReport(reportFile.toURI(), refs);
                } catch (IOException e) {
                    LOGGER.log(Level.WARNING, "[scanReportWorkflowRefs] Could not read {0}: {1}",
                            new Object[]{reportFile.getAbsolutePath(), e.getMessage()});
                }
            }
        }
    }

    static void refreshReportWorkflowRefs(File componentsDir,
                                           com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable wsSymTable) {
        if (componentsDir == null || !componentsDir.isDirectory() || wsSymTable == null) {
            return;
        }

        String appName = componentsDir.getParentFile() != null
                ? componentsDir.getParentFile().getName() : null;
        if (appName == null) {
            return;
        }
        AppSymbolTable appSymTable = wsSymTable.getApp(appName);
        if (appSymTable == null) {
            return;
        }
        File[] formDirs = componentsDir.listFiles(File::isDirectory);
        if (formDirs == null) {
            return;
        }
        for (File formDir : formDirs) {

            scanReportWorkflowNames(formDir, appSymTable);
            scanReportWorkflowRefs(formDir, appSymTable);
        }
    }

    public static String resolveDeviceUiViewName(File duiFile) {
        return resolveDeviceUiViewName(duiFile, WorkspaceFileScanner::readFromDisk);
    }

    public static String resolveDeviceUiViewName(File duiFile, java.util.function.Function<File, String> reader) {
        String fileBase = duiFile.getName().substring(0, duiFile.getName().length() - 3);
        String linkName = readDeviceUiLinkName(duiFile, reader);
        return (linkName != null && !linkName.isEmpty()) ? linkName : fileBase;
    }

    private static String readFromDisk(File file) {
        try {
            return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    static String readDeviceUiLinkName(File duiFile) {
        return readDeviceUiLinkName(duiFile, WorkspaceFileScanner::readFromDisk);
    }

    static String readDeviceUiLinkName(File duiFile, java.util.function.Function<File, String> reader) {
        if (duiFile == null || !duiFile.isFile()) {
            return null;
        }
        String content = reader.apply(duiFile);
        if (content == null) {
            return null;
        }

        String stripped = content
                .replaceAll("(?s)/\\*.*?\\*/", " ")
                .replaceAll("(?m)//[^\\n]*", " ");
        Matcher m = DEVICE_UI_LINK_NAME.matcher(stripped);
        if (!m.find()) {
            return null;
        }
        String name = m.group(1);
        if (name.length() >= 2 && name.charAt(0) == '"' && name.charAt(name.length() - 1) == '"') {
            name = name.substring(1, name.length() - 1);
        }
        return name;
    }

    static void refreshFormViewNames(File componentsDir,
                                     com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable wsSymTable) {
        if (componentsDir == null || !componentsDir.isDirectory() || wsSymTable == null) {
            return;
        }
        String appName = componentsDir.getParentFile() != null
                ? componentsDir.getParentFile().getName() : null;
        if (appName == null) {
            return;
        }
        AppSymbolTable appSymTable = wsSymTable.getApp(appName);
        if (appSymTable == null) {
            return;
        }
        File[] formDirs = componentsDir.listFiles(File::isDirectory);
        if (formDirs == null) {
            return;
        }
        for (File formDir : formDirs) {
            FormSymbol formSymbol = appSymTable.getForm(formDir.getName());
            if (formSymbol == null) {
                continue;
            }
            File reportsDir = new File(formDir, CreatorApplicationDirectorySchema.REPORTS_DIR);
            if (!reportsDir.isDirectory()) {
                continue;
            }
            File[] entries = reportsDir.listFiles();
            if (entries == null || entries.length == 0) {
                continue;
            }
            String formName = formSymbol.getLinkName();

            java.util.Map<String, URI> folderFiles = new com.zoho.deluge.langserver.v1.compiler.application.symboltable.LinkNameMap<>();
            for (File entry : entries) {
                if (entry.isDirectory()) {
                    File dsInDir = findDsFileInViewDir(entry);
                    if (dsInDir != null) {
                        appSymTable.recordFormReference(dsInDir.toURI(), formName);
                        folderFiles.put(entry.getName(), dsInDir.toURI());
                    }
                }
            }

            for (String name : new java.util.ArrayList<>(formSymbol.getViewNames())) {
                URI viewUri = formSymbol.getViewUri(name);
                boolean live = viewUri != null ? isExistingFile(viewUri) : folderFiles.containsKey(name);
                if (!live) {
                    formSymbol.removeViewName(name);
                }
            }

            for (java.util.Map.Entry<String, URI> folder : folderFiles.entrySet()) {
                addViewPlaceholder(appSymTable, formSymbol, folder.getKey(), folder.getValue());
            }
        }
    }

    private static boolean isExistingFile(URI uri) {
        try {
            return "file".equalsIgnoreCase(uri.getScheme()) && new File(uri).isFile();
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    static void refreshDeviceUiViewNames(File componentsDir,
                                          com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable wsSymTable) {
        if (componentsDir == null || !componentsDir.isDirectory() || wsSymTable == null) {
            return;
        }
        String appName = componentsDir.getParentFile() != null
                ? componentsDir.getParentFile().getName() : null;
        if (appName == null) {
            return;
        }
        AppSymbolTable appSymTable = wsSymTable.getApp(appName);
        if (appSymTable == null) {
            return;
        }
        File[] formDirs = componentsDir.listFiles(File::isDirectory);
        if (formDirs == null) {
            return;
        }
        for (File formDir : formDirs) {
            FormSymbol formSymbol = appSymTable.getForm(formDir.getName());
            if (formSymbol == null) {
                continue;
            }
            rescanDeviceUi(formSymbol, formDir, WorkspaceFileScanner::readFromDisk);
        }
    }

    private static void rescanDeviceUi(FormSymbol formSymbol, File formDir,
                                       java.util.function.Function<File, String> reader) {
        formSymbol.clearDeviceUiViewNames();
        File reportsDir = new File(formDir, CreatorApplicationDirectorySchema.REPORTS_DIR);
        if (reportsDir.isDirectory()) {
            File[] reportDirs = reportsDir.listFiles(File::isDirectory);
            if (reportDirs != null) {
                for (File reportDir : reportDirs) {
                    File devicesDir = new File(reportDir, CreatorApplicationDirectorySchema.REPORT_DEVICES_SUBDIR);
                    if (devicesDir.isDirectory()) {
                        File[] duiFiles = devicesDir.listFiles(f -> f.isFile() && f.getName().endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION));
                        if (duiFiles != null) {
                            for (File duiFile : duiFiles) {
                                formSymbol.addDeviceUiViewName(resolveDeviceUiViewName(duiFile, reader));
                            }
                        }
                    }
                }
            }
        }
        formSymbol.markDeviceUiScanDone();
    }

    static void refreshDeviceUiForFile(URI uri, AppSymbolTable appTable) {
        refreshDeviceUiForFile(uri, appTable, WorkspaceFileScanner::readFromDisk);
    }

    static void refreshDeviceUiForFile(URI uri, AppSymbolTable appTable,
                                       java.util.function.Function<File, String> reader) {
        if (uri == null || appTable == null || !"file".equalsIgnoreCase(uri.getScheme())) {
            return;
        }
        File devicesDir = new File(uri).getParentFile();
        if (devicesDir == null || !CreatorApplicationDirectorySchema.REPORT_DEVICES_SUBDIR.equalsIgnoreCase(devicesDir.getName())) {
            return;
        }
        File reportsDir = devicesDir.getParentFile() != null ? devicesDir.getParentFile().getParentFile() : null;
        if (reportsDir == null || !CreatorApplicationDirectorySchema.REPORTS_DIR.equalsIgnoreCase(reportsDir.getName())) {
            return;
        }
        File formDir = reportsDir.getParentFile();
        if (formDir == null || formDir.getParentFile() == null
                || !CreatorApplicationDirectorySchema.COMPONENTS_DIR.equalsIgnoreCase(formDir.getParentFile().getName())) {
            return;
        }
        FormSymbol formSymbol = appTable.getForm(formDir.getName());
        if (formSymbol != null) {
            rescanDeviceUi(formSymbol, formDir, reader);
        }
    }

    private static String deriveAppNameFromUri(URI uri) {
        String path = uri.getPath();
        if (path == null) {
            return null;
        }
        String[] parts = path.replace('\\', '/').split("/");
        for (int i = 1; i < parts.length; i++) {
            if (CreatorApplicationDirectorySchema.isAppTopLevelDir(parts[i])) {
                return parts[i - 1].toLowerCase();
            }
        }
        return null;
    }

    private static String deriveComponentNameAfterSegment(String path, String segment) {
        int idx = path.toLowerCase(Locale.ROOT).lastIndexOf(segment.toLowerCase(Locale.ROOT));
        if (idx < 0) {
            return null;
        }
        String afterSegment = path.substring(idx + segment.length());
        int slashIdx = afterSegment.indexOf('/');
        String name = slashIdx >= 0 ? afterSegment.substring(0, slashIdx) : afterSegment;
        if (name.toLowerCase(Locale.ROOT).endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
            name = name.substring(0, name.length() - 3);
        }
        return name.isEmpty() ? null : name;
    }

    private static String deriveFormNameFromUri(URI uri) {
        String path = uri.getPath();
        if (path == null) {
            return null;
        }
        String[] parts = path.replace('\\', '/').split("/");
        for (int i = 1; i < parts.length; i++) {
            if (CreatorApplicationDirectorySchema.COMPONENTS_DIR.equalsIgnoreCase(parts[i]) && i + 1 < parts.length) {
                return parts[i + 1];
            }
        }
        return null;
    }
}
