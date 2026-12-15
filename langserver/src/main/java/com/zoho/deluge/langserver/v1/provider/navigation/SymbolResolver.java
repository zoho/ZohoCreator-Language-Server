package com.zoho.deluge.langserver.v1.provider.navigation;

import java.net.URI;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.eclipse.lsp4j.Position;

import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind;

public final class SymbolResolver {

    private static final Set<Kind> NOT_NAVIGABLE = EnumSet.of(
            Kind.PAGE_PARAMETERS, Kind.DSCRIPT_PAGE, Kind.DEVICE_MENU, Kind.DEVICE_UI);

    private SymbolResolver() {
    }

    public static List<SymbolRef> resolve(AppSymbolTable app, List<URI> uris, String content, Position position) {
        NameOccurrenceScanner.Word word = NameOccurrenceScanner.wordAt(content, position);
        if (app == null || word == null) {
            return List.of();
        }
        String name = word.name().toLowerCase(Locale.ROOT);
        String qualifier = word.qualifier() != null ? word.qualifier().toLowerCase(Locale.ROOT) : null;

        if (qualifier != null) {
            FormSymbol form = app.getForm(qualifier);
            if (form != null && form.hasField(name)) {
                return List.of(SymbolRef.of(Kind.FIELD, form.getLinkName() + "." + name));
            }
        }

        List<SymbolRef> declared = match(declaredKeys(app, uris), name, qualifier, word);
        if (!declared.isEmpty()) {
            return declared;
        }

        Map<Kind, Set<String>> referenced = new java.util.EnumMap<>(Kind.class);
        for (URI uri : uris) {
            app.getReferencedKeys(uri).forEach((k, v) -> referenced.computeIfAbsent(k, x -> new LinkedHashSet<>()).addAll(v));
        }
        List<SymbolRef> refs = match(referenced, name, qualifier, word);

        List<SymbolRef> known = refs.stream()
                .filter(r -> r.kind() != Kind.FUNCTION || app.getUserFunction(r.key()) != null)
                .toList();
        if (!known.isEmpty()) {
            return known;
        }

        List<SymbolRef> any = global(app, name, word);
        return any.isEmpty() ? refs : any;
    }

    static Map<Kind, Set<String>> declaredKeys(AppSymbolTable app, List<URI> uris) {
        Map<Kind, Set<String>> out = new java.util.EnumMap<>(Kind.class);
        for (URI uri : uris) {
            app.declaredKeysByUri(uri).forEach((k, v) -> out.computeIfAbsent(k, x -> new LinkedHashSet<>()).addAll(v));
            String path = uri.getPath() != null ? uri.getPath().toLowerCase(Locale.ROOT) : "";
            if (path.endsWith("/" + CreatorApplicationDirectorySchema.PERMISSIONS_DIR + "/"
                    + CreatorApplicationDirectorySchema.ROLES_DS_FILENAME)) {
                for (String role : app.getRoleNames()) {
                    out.computeIfAbsent(Kind.ROLE, x -> new LinkedHashSet<>()).add(role.toLowerCase(Locale.ROOT));
                }
            }
            if (path.endsWith("/" + CreatorApplicationDirectorySchema.LIBRARY_APP_VARIABLES_PATH.toLowerCase(Locale.ROOT))) {
                out.computeIfAbsent(Kind.APP_VARIABLE, x -> new LinkedHashSet<>())
                        .addAll(app.symbolSignature(Kind.APP_VARIABLE).keySet());
            }
        }
        return out;
    }

    private static List<SymbolRef> match(Map<Kind, Set<String>> keys, String name, String qualifier,
                                         NameOccurrenceScanner.Word word) {
        String chain = chain(word);
        List<SymbolRef> exact = new ArrayList<>();
        List<SymbolRef> qualified = new ArrayList<>();
        List<SymbolRef> leaf = new ArrayList<>();
        for (Map.Entry<Kind, Set<String>> e : keys.entrySet()) {
            if (NOT_NAVIGABLE.contains(e.getKey())) {
                continue;
            }
            for (String key : e.getValue()) {
                if (SymbolReferenceIndex.ANY.equals(key)) {
                    continue;
                }
                SymbolRef ref = SymbolRef.of(e.getKey(), key);
                if (!ref.name().equals(name)) {
                    continue;
                }
                if (chain != null && ref.key().equals(chain)) {
                    exact.add(ref);
                } else if (qualifier != null && qualifier.equals(ref.owner())) {
                    qualified.add(ref);
                } else {
                    leaf.add(ref);
                }
            }
        }
        return !exact.isEmpty() ? exact : !qualified.isEmpty() ? qualified : leaf;
    }

    private static String chain(NameOccurrenceScanner.Word word) {
        List<String> q = new ArrayList<>(word.qualifiers());
        if (!q.isEmpty() && "thisapp".equalsIgnoreCase(q.get(0))) {
            q.remove(0);
        }
        if (q.isEmpty()) {
            return null;
        }
        return (String.join(".", q) + "." + word.name()).toLowerCase(Locale.ROOT);
    }

    private static List<SymbolRef> global(AppSymbolTable app, String name, NameOccurrenceScanner.Word word) {
        List<SymbolRef> out = new ArrayList<>();
        if (app.getForm(name) != null) {
            out.add(SymbolRef.of(Kind.FORM, name));
        }
        FormSymbol viewForm = app.getFormForView(name);
        if (viewForm != null) {
            out.add(SymbolRef.of(Kind.VIEW, viewForm.getLinkName() + "." + name));
        }
        if (app.pageExists(name) || app.getPageUri(name) != null) {
            out.add(SymbolRef.of(Kind.PAGE, name));
        }
        String chain = chain(word);
        if (chain != null && app.getUserFunction(chain) != null) {
            out.add(SymbolRef.of(Kind.FUNCTION, chain));
        } else if (app.getUserFunction(name) != null) {
            out.add(SymbolRef.of(Kind.FUNCTION, name));
        }
        if (app.getProfile(name) != null) {
            out.add(SymbolRef.of(Kind.PROFILE, name));
        }
        if (app.hasRole(name)) {
            out.add(SymbolRef.of(Kind.ROLE, name));
        }
        if (app.hasConnection(name)) {
            out.add(SymbolRef.of(Kind.CONNECTION, name));
        }
        if (app.getChatUri(name) != null) {
            out.add(SymbolRef.of(Kind.CHAT, name));
        }
        if (app.getWorkflow(name) != null) {
            out.add(SymbolRef.of(Kind.WORKFLOW, name));
        }
        if (app.hasReportWorkflow(name)) {
            out.add(SymbolRef.of(Kind.REPORT_WORKFLOW, name));
        }
        return out;
    }
}
