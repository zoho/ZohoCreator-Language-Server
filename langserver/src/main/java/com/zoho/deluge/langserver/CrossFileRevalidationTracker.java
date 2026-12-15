package com.zoho.deluge.langserver;

import org.eclipse.lsp4j.Diagnostic;

import java.net.URI;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

class CrossFileRevalidationTracker {

    static final Set<String> CROSS_FILE_ERROR_CODES =
            DiagnosticsCodeRegistry.codesWith(DiagnosticsCodeRegistry.CrossFile.SYMBOL_DEPENDENT);

    static final Pattern FORM_NAME = Pattern.compile(
            "(?i)\\b(?:form|component) '([^']+)'|'([^']+)' referenced by field");

    static final Pattern VIEW_NAME = Pattern.compile(
            "(?i)\\b(?:report or view|report/view|view/report|view|report|component) '([^']+)'");

    static final Pattern PAGE_NAME = Pattern.compile(
            "(?i)\\b(?:page|component) '([^']+)'");

    private final Map<URI, Set<String>> crossFormErrorFiles = new ConcurrentHashMap<>();
    private final Map<URI, Set<String>> crossViewErrorFiles = new ConcurrentHashMap<>();
    private final Map<URI, Set<String>> crossPageErrorFiles = new ConcurrentHashMap<>();
    private final Set<URI>              crossFileDirtyFiles = ConcurrentHashMap.newKeySet();

    void track(URI fileUri, List<Diagnostic> diagnostics) {
        boolean dirty = false;
        Set<String> forms = new HashSet<>();
        Set<String> views = new HashSet<>();
        Set<String> pages = new HashSet<>();
        for (Diagnostic d : diagnostics) {
            if (!isCrossFile(d)) {
                continue;
            }
            dirty = true;
            String msg = d.getMessage();
            if (msg != null) {
                collect(FORM_NAME, msg, forms);
                collect(VIEW_NAME, msg, views);
                collect(PAGE_NAME, msg, pages);
            }
        }
        if (dirty) { crossFileDirtyFiles.add(fileUri); } else { crossFileDirtyFiles.remove(fileUri); }
        put(crossFormErrorFiles, fileUri, forms);
        put(crossViewErrorFiles, fileUri, views);
        put(crossPageErrorFiles, fileUri, pages);
    }

    static boolean isCrossFile(Diagnostic d) {
        Object code = d.getCode() != null ? d.getCode().getLeft() : null;
        return code != null && CROSS_FILE_ERROR_CODES.contains(code.toString());
    }

    static void collect(Pattern pattern, String msg, Set<String> out) {
        Matcher m = pattern.matcher(msg);
        while (m.find()) {
            for (int g = 1; g <= m.groupCount(); g++) {
                if (m.group(g) != null) {
                    out.add(m.group(g).toLowerCase());
                }
            }
        }
    }

    private static void put(Map<URI, Set<String>> map, URI uri, Set<String> names) {
        if (names.isEmpty()) { map.remove(uri); } else { map.put(uri, names); }
    }

    void remove(URI fileUri) {
        crossFormErrorFiles.remove(fileUri);
        crossViewErrorFiles.remove(fileUri);
        crossPageErrorFiles.remove(fileUri);

    }

    Map<URI, Set<String>> getCrossFormErrorFiles() { return crossFormErrorFiles; }
    Map<URI, Set<String>> getCrossViewErrorFiles()  { return crossViewErrorFiles; }
    Map<URI, Set<String>> getCrossPageErrorFiles()  { return crossPageErrorFiles; }
    Set<URI>              getCrossFileDirtyFiles() { return crossFileDirtyFiles; }
}
