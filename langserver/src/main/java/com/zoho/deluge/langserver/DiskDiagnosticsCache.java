package com.zoho.deluge.langserver;

import java.io.File;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.eclipse.lsp4j.Diagnostic;

final class DiskDiagnosticsCache {

    record Entry(URI uri, long size, long modified, List<Diagnostic> diagnostics) {

        boolean matches(Stamp stamp) {
            return stamp != null && stamp.size() == size && stamp.modified() == modified;
        }
    }

    record Stamp(long size, long modified) {

        static Stamp of(File file) {
            return new Stamp(file.length(), file.lastModified());
        }
    }

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    void put(URI uri, Stamp stamp, List<Diagnostic> diagnostics) {
        File file = asFile(uri);
        if (file != null && stamp != null) {
            entries.put(file.getPath(), new Entry(uri, stamp.size(), stamp.modified(), List.copyOf(diagnostics)));
        }
    }

    Entry get(File file) {
        return file != null ? entries.get(file.getAbsoluteFile().getPath()) : null;
    }

    void remove(URI uri) {
        File file = asFile(uri);
        if (file != null) {
            entries.remove(file.getPath());
        }
    }

    Map<String, Entry> entriesUnder(Path dir) {
        String prefix = dir.toAbsolutePath().normalize().toString() + File.separator;
        Map<String, Entry> out = new java.util.TreeMap<>();
        for (Map.Entry<String, Entry> e : entries.entrySet()) {
            if (e.getKey().startsWith(prefix)) {
                out.put(e.getKey(), e.getValue());
            }
        }
        return out;
    }

    void clear() {
        entries.clear();
    }

    static File asFile(URI uri) {
        try {
            return uri != null && "file".equalsIgnoreCase(uri.getScheme()) ? new File(uri).getAbsoluteFile() : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
