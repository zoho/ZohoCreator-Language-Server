package com.zoho.deluge.langserver.v1.provider.navigation;

import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.eclipse.lsp4j.Location;
import org.eclipse.lsp4j.Position;

import com.zoho.deluge.langserver.util.ContentSource;
import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable;

public final class SymbolNavigation {

    private SymbolNavigation() {
    }

    public static List<Location> declaration(FileContentsTracker tracker, URI uri, Position position) {
        Context ctx = Context.of(tracker, uri);
        if (ctx == null) {
            return List.of();
        }
        Map<String, Location> out = new LinkedHashMap<>();
        for (SymbolRef ref : SymbolResolver.resolve(ctx.app, ctx.aliases, ctx.content, position)) {
            for (Location l : SymbolLocator.declaration(ctx.app, ref, ctx.appRoot, ctx.reader)) {
                out.putIfAbsent(l.getUri() + "#" + l.getRange().getStart(), l);
            }
        }
        return new ArrayList<>(out.values());
    }

    public static List<Location> references(FileContentsTracker tracker, URI uri, Position position,
                                            boolean includeDeclaration) {
        Context ctx = Context.of(tracker, uri);
        if (ctx == null) {
            return List.of();
        }
        List<Location> out = new ArrayList<>();
        for (SymbolRef ref : SymbolResolver.resolve(ctx.app, ctx.aliases, ctx.content, position)) {
            for (Location l : SymbolUsageFinder.references(ctx.app, ref, includeDeclaration, ctx.appRoot, ctx.reader)) {
                if (!out.contains(l)) {
                    out.add(l);
                }
            }
        }
        return out;
    }

    record Context(AppSymbolTable app, List<URI> aliases, String content, File appRoot,
                           Function<File, String> reader) {

        static Context of(FileContentsTracker tracker, URI uri) {
            if (tracker == null || uri == null) {
                return null;
            }
            WorkspaceSymbolTable ws = tracker.getSymbolTable();
            AppSymbolTable app = ws != null ? ws.getAppForDocument(uri) : null;
            File file = asFile(uri);
            if (app == null || file == null) {
                return null;
            }
            Function<File, String> reader = f -> tracker.documents().readFileContents(f, ContentSource.EDITOR_THEN_DISK);
            String content = reader.apply(file);
            if (content == null) {
                return null;
            }
            String root = WorkspaceSymbolTable.deriveAppRootPathFromPath(uri);
            return new Context(app, SymbolNavigation.aliases(uri), content, root != null ? new File(root) : null, reader);
        }
    }

    static List<URI> aliases(URI uri) {
        List<URI> out = new ArrayList<>();
        out.add(uri);
        File file = asFile(uri);
        if (file != null) {
            for (URI alt : new URI[]{file.toURI(), file.toPath().toUri()}) {
                if (!out.contains(alt)) {
                    out.add(alt);
                }
            }
        }
        return out;
    }

    static File asFile(URI uri) {
        try {
            return uri != null && "file".equalsIgnoreCase(uri.getScheme()) ? new File(uri).getAbsoluteFile() : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static String editorUri(URI uri) {
        File file = asFile(uri);
        return file != null ? file.toPath().toUri().toString() : uri.toString();
    }
}
