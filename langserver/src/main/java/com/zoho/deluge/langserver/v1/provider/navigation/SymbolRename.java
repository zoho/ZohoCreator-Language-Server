package com.zoho.deluge.langserver.v1.provider.navigation;

import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.lsp4j.Location;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;
import org.eclipse.lsp4j.RenameFile;
import org.eclipse.lsp4j.ResourceOperation;
import org.eclipse.lsp4j.TextDocumentEdit;
import org.eclipse.lsp4j.TextEdit;
import org.eclipse.lsp4j.VersionedTextDocumentIdentifier;
import org.eclipse.lsp4j.WorkspaceEdit;
import org.eclipse.lsp4j.jsonrpc.messages.Either;

import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex.Kind;

public final class SymbolRename {

    private static final Set<Kind> RENAMEABLE = EnumSet.of(Kind.FUNCTION, Kind.FIELD, Kind.FORM);

    private static final String IDENTIFIER = "[A-Za-z_][A-Za-z0-9_]*";

    private SymbolRename() {
    }

    public static final class RenameRejected extends RuntimeException {
        public RenameRejected(String message) {
            super(message);
        }
    }

    public static Range nameRange(FileContentsTracker tracker, URI uri, Position position) {
        SymbolNavigation.Context ctx = SymbolNavigation.Context.of(tracker, uri);
        if (ctx == null || target(ctx, position) == null) {
            return null;
        }
        NameOccurrenceScanner.Word word = NameOccurrenceScanner.wordAt(ctx.content(), position);
        return word != null ? word.range() : null;
    }

    public static WorkspaceEdit rename(FileContentsTracker tracker, URI uri, Position position, String newName,
                                       boolean resourceOperations) {
        SymbolNavigation.Context ctx = SymbolNavigation.Context.of(tracker, uri);
        SymbolRef ref = ctx != null ? target(ctx, position) : null;
        if (ref == null) {
            return null;
        }
        if (newName == null || !newName.matches(IDENTIFIER)) {
            throw new RenameRejected("'" + newName + "' is not a valid link name");
        }
        FormSymbol form = ref.kind() == Kind.FORM ? ctx.app().getForm(ref.key()) : null;
        if (ref.kind() == Kind.FORM && ctx.app().getForm(newName) != null && !newName.equalsIgnoreCase(ref.name())) {
            throw new RenameRejected("A form named '" + newName + "' already exists");
        }
        if (ref.kind() == Kind.FUNCTION && !newName.equalsIgnoreCase(ref.name())) {
            String renamed = ref.owner() != null ? ref.key().substring(0, ref.key().lastIndexOf('.') + 1) + newName : newName;
            if (ctx.app().getUserFunction(renamed) != null) {
                throw new RenameRejected("A function named '" + renamed + "' already exists");
            }
        }
        if (ref.kind() == Kind.FIELD && !newName.equalsIgnoreCase(ref.name())) {
            FormSymbol owner = ctx.app().getForm(ref.owner());
            if (owner != null && owner.hasField(newName)) {
                throw new RenameRejected("Form '" + owner.getLinkName() + "' already has a field '" + newName + "'");
            }
        }
        if (ref.kind() == Kind.FORM && !resourceOperations) {
            throw new RenameRejected("Renaming a form renames its folder, which this editor can't do");
        }

        Map<String, List<TextEdit>> edits = new LinkedHashMap<>();
        for (Location l : SymbolUsageFinder.references(ctx.app(), ref, true, ctx.appRoot(), ctx.reader())) {
            Range r = l.getRange();
            if (!r.getStart().equals(r.getEnd())) {
                edits.computeIfAbsent(l.getUri(), k -> new ArrayList<>()).add(new TextEdit(r, newName));
            }
        }
        if (!resourceOperations) {
            return new WorkspaceEdit(edits);
        }
        List<Either<TextDocumentEdit, ResourceOperation>> changes = new ArrayList<>();
        for (Map.Entry<String, List<TextEdit>> e : edits.entrySet()) {
            changes.add(Either.forLeft(new TextDocumentEdit(new VersionedTextDocumentIdentifier(e.getKey(), null), e.getValue())));
        }
        if (form != null) {
            changes.addAll(formRenames(form, ref.name(), newName));
        }
        return new WorkspaceEdit(changes);
    }

    private static SymbolRef target(SymbolNavigation.Context ctx, Position position) {
        for (SymbolRef ref : SymbolResolver.resolve(ctx.app(), ctx.aliases(), ctx.content(), position)) {
            if (RENAMEABLE.contains(ref.kind())) {
                return ref;
            }
        }
        return null;
    }

    private static List<Either<TextDocumentEdit, ResourceOperation>> formRenames(FormSymbol form, String oldName, String newName) {
        List<Either<TextDocumentEdit, ResourceOperation>> out = new ArrayList<>();
        File file = SymbolNavigation.asFile(form.getSourceUri());
        if (file == null) {
            return out;
        }
        File formDir = file.getParentFile();
        File folder = formDir != null ? formDir.getParentFile() : null;
        if (file.getName().equalsIgnoreCase(oldName + ".ds")) {
            out.add(Either.forRight(new RenameFile(uri(file), uri(new File(formDir, newName + ".ds")))));
        }
        if (folder != null && folder.getName().equalsIgnoreCase(oldName)) {
            out.add(Either.forRight(new RenameFile(uri(folder), uri(new File(folder.getParentFile(), newName)))));
        }
        return out;
    }

    private static String uri(File f) {
        return f.toPath().toUri().toString();
    }
}
