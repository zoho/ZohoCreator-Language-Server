package com.zoho.deluge.langserver.v1.provider.navigation;

import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.eclipse.lsp4j.Location;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind;

public final class SymbolUsageFinder {

    private SymbolUsageFinder() {
    }

    public static List<Location> references(AppSymbolTable app, SymbolRef ref, boolean includeDeclaration,
                                            File appRoot, Function<File, String> reader) {
        if (app == null || ref == null) {
            return List.of();
        }
        List<Location> declarations = SymbolLocator.declaration(app, ref, appRoot, reader);
        Map<String, Location> out = new LinkedHashMap<>();
        for (URI uri : referrers(app, ref)) {
            File file = SymbolNavigation.asFile(uri);
            String text = file != null ? reader.apply(file) : null;
            if (text == null) {
                continue;
            }
            String target = SymbolNavigation.editorUri(uri);
            List<Range> hits;
            if (ref.kind() == Kind.FUNCTION) {

                hits = NameOccurrenceScanner.findFunction(text, ref.key());
            } else {
                hits = NameOccurrenceScanner.find(text, ref.name());
                if (hits.isEmpty()) {
                    hits = List.of(new Range(new Position(0, 0), new Position(0, 0)));
                }
            }
            for (Range r : hits) {
                Location loc = new Location(target, r);
                if (!declarations.contains(loc)) {
                    out.putIfAbsent(key(loc), loc);
                }
            }
        }
        if (includeDeclaration) {
            for (Location d : declarations) {
                out.putIfAbsent(key(d), d);
            }
        }
        List<Location> sorted = new ArrayList<>(out.values());
        sorted.sort(Comparator.comparing(Location::getUri)
                .thenComparing(l -> l.getRange().getStart().getLine())
                .thenComparing(l -> l.getRange().getStart().getCharacter()));
        return sorted;
    }

    private static Set<URI> referrers(AppSymbolTable app, SymbolRef ref) {
        return switch (ref.kind()) {
            case FORM -> app.getReferrersOfForm(ref.key());
            case FIELD -> fieldReferrers(app, ref);
            case VIEW -> app.getReferrersOfView(ref.owner(), ref.member());
            case VIEW_BY_NAME -> app.getReferrersOfView(null, ref.key());
            case PAGE -> app.getReferrersOfPage(ref.key());
            case ROLE -> app.getReferrersOfRole(ref.key());
            case PROFILE -> app.getReferrersOfProfile(ref.key());
            case FUNCTION -> app.getReferrersOfFunction(ref.key());
            default -> app.getReferrers(ref.kind(), ref.key());
        };
    }

    private static Set<URI> fieldReferrers(AppSymbolTable app, SymbolRef ref) {
        Set<URI> out = new java.util.LinkedHashSet<>(app.getReferrersOfField(ref.owner(), ref.member()));
        com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol form = app.getForm(ref.owner());
        if (form != null) {
            for (String view : form.getViewNames()) {
                out.addAll(app.getReferrers(com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind.REPORT_COLUMN,
                        view + "." + ref.member()));
            }
        }
        return out;
    }

    private static String key(Location l) {
        Position s = l.getRange().getStart();
        return l.getUri() + "#" + s.getLine() + ":" + s.getCharacter();
    }
}
