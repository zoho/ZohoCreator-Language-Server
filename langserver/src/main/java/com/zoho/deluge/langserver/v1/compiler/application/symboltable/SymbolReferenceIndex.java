package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import java.net.URI;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class SymbolReferenceIndex {

    public static final String ANY = "*";

    private final Map<String, Set<URI>> formReferrers  = new LinkNameMap<>();

    private final Map<String, Set<URI>> fieldReferrers = new LinkNameMap<>();

    private final Map<String, Set<URI>> viewReferrers  = new LinkNameMap<>();

    private final Map<String, Set<URI>> viewByNameReferrers = new LinkNameMap<>();

    private final Map<String, Set<URI>> pageReferrers  = new LinkNameMap<>();

    private final Map<String, Set<URI>> roleReferrers  = new LinkNameMap<>();

    private final Map<String, Set<URI>> profileReferrers = new LinkNameMap<>();

    private final Map<String, Set<URI>> functionReferrers = new LinkNameMap<>();

    private final Map<Kind, Map<String, Set<URI>>> otherReferrers = new java.util.EnumMap<>(Kind.class);
    {
        for (Kind k : new Kind[]{Kind.CONNECTION, Kind.APP_VARIABLE, Kind.BLUEPRINT, Kind.REPORT_WORKFLOW,
                Kind.CHAT, Kind.PAGE_PARAMETERS, Kind.DSCRIPT_PAGE, Kind.DEVICE_MENU, Kind.DEVICE_UI, Kind.WORKFLOW, Kind.REPORT_COLUMN,
                Kind.DATASOURCE, Kind.CUSTOM_CONNECTOR}) {
            otherReferrers.put(k, new LinkNameMap<>());
        }
    }

    private final Map<URI, Set<RefKey>> referencesByFile = new ConcurrentHashMap<>();

    public void record(Kind kind, URI from, String key) {
        if (from == null || key == null || key.isEmpty()) {
            return;
        }
        Map<String, Set<URI>> bucket = bucketFor(kind);
        if (bucket == null) {
            return;
        }
        String k = key.toLowerCase();
        bucket.computeIfAbsent(k, x -> ConcurrentHashMap.newKeySet()).add(from);
        rememberKey(from, new RefKey(kind, k));
    }

    public Set<URI> getReferrers(Kind kind, String key) {
        Map<String, Set<URI>> bucket = bucketFor(kind);
        return bucket == null ? Collections.emptySet() : roSet(bucket, key);
    }

    public void recordFormReference(URI from, String formName) {
        if (from == null || formName == null || formName.isEmpty()) {
            return;
        }
        String key = formName.toLowerCase();
        formReferrers.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet()).add(from);
        rememberKey(from, RefKey.form(key));
    }

    public void recordFieldReference(URI from, String formName, String fieldName) {
        if (from == null || formName == null || formName.isEmpty()
                || fieldName == null || fieldName.isEmpty()) {
            return;
        }
        String key = formName.toLowerCase() + "." + fieldName.toLowerCase();
        fieldReferrers.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet()).add(from);
        rememberKey(from, RefKey.field(key));

        recordFormReference(from, formName);
    }

    public void recordViewReference(URI from, String formName, String viewName) {
        if (from == null || viewName == null || viewName.isEmpty()) {
            return;
        }
        String vn = viewName.toLowerCase();
        if (formName != null && !formName.isEmpty()) {
            String key = formName.toLowerCase() + "." + vn;
            viewReferrers.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet()).add(from);
            rememberKey(from, RefKey.view(key));
        } else {
            viewByNameReferrers.computeIfAbsent(vn, k -> ConcurrentHashMap.newKeySet()).add(from);
            rememberKey(from, RefKey.viewByName(vn));
        }
    }

    public void recordPageReference(URI from, String pageName) {
        if (from == null || pageName == null || pageName.isEmpty()) {
            return;
        }
        String key = pageName.toLowerCase();
        pageReferrers.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet()).add(from);
        rememberKey(from, RefKey.page(key));
    }

    public void recordRoleReference(URI from, String roleName) {
        if (from == null || roleName == null || roleName.isEmpty()) {
            return;
        }
        String key = roleName.toLowerCase();
        roleReferrers.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet()).add(from);
        rememberKey(from, RefKey.role(key));
    }

    public void recordProfileReference(URI from, String profileName) {
        if (from == null || profileName == null || profileName.isEmpty()) {
            return;
        }
        String key = profileName.toLowerCase();
        profileReferrers.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet()).add(from);
        rememberKey(from, RefKey.profile(key));
    }

    public void recordFunctionReference(URI from, String functionName) {
        if (from == null || functionName == null || functionName.isEmpty()) {
            return;
        }
        String key = functionName.toLowerCase();
        functionReferrers.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet()).add(from);
        rememberKey(from, RefKey.function(key));
    }

    private void rememberKey(URI from, RefKey key) {
        referencesByFile.computeIfAbsent(from, k -> ConcurrentHashMap.newKeySet()).add(key);
    }

    public void clearReferencesFrom(URI from) {
        if (from == null) {
            return;
        }
        Set<RefKey> keys = referencesByFile.remove(from);
        if (keys == null) {
            return;
        }
        for (RefKey key : keys) {
            Map<String, Set<URI>> bucket = bucketFor(key.kind);
            if (bucket == null) {
                continue;
            }
            Set<URI> uris = bucket.get(key.value);
            if (uris != null) {
                uris.remove(from);
                if (uris.isEmpty()) {
                    bucket.remove(key.value);
                }
            }
        }
    }

    public Set<URI> getFormReferrers(String formName) {
        return roSet(formReferrers, formName);
    }

    public Set<URI> getFieldReferrers(String formName, String fieldName) {
        if (formName == null || fieldName == null) {
            return Collections.emptySet();
        }
        return roSet(fieldReferrers,
                formName.toLowerCase() + "." + fieldName.toLowerCase());
    }

    public Set<URI> getViewReferrers(String formName, String viewName) {
        if (viewName == null || viewName.isEmpty()) {
            return Collections.emptySet();
        }
        String vn = viewName.toLowerCase();
        Set<URI> result = new HashSet<>();
        if (formName != null && !formName.isEmpty()) {
            Set<URI> formScoped = viewReferrers.get(formName.toLowerCase() + "." + vn);
            if (formScoped != null) { result.addAll(formScoped); }
        }
        Set<URI> nameOnly = viewByNameReferrers.get(vn);
        if (nameOnly != null) { result.addAll(nameOnly); }
        return result.isEmpty() ? Collections.emptySet() : Collections.unmodifiableSet(result);
    }

    public Set<URI> getPageReferrers(String pageName) {
        return roSet(pageReferrers, pageName);
    }

    public Set<URI> getRoleReferrers(String roleName) {
        return roSet(roleReferrers, roleName);
    }

    public Set<URI> getProfileReferrers(String profileName) {
        return roSet(profileReferrers, profileName);
    }

    public Set<URI> getFunctionReferrers(String functionName) {
        return roSet(functionReferrers, functionName);
    }

    public Map<String, Set<String>> getReferencesFromFile(URI from) {
        if (from == null) {
            return Collections.emptyMap();
        }
        Set<RefKey> keys = referencesByFile.get(from);
        if (keys == null || keys.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, Set<String>> grouped = new java.util.HashMap<>();
        for (RefKey key : keys) {
            grouped.computeIfAbsent(kindLabel(key.kind), k -> new java.util.HashSet<>())
                    .add(key.value);
        }
        return grouped;
    }

    public Map<Kind, Set<String>> getReferencedKeys(URI from) {
        Set<RefKey> keys = from != null ? referencesByFile.get(from) : null;
        if (keys == null || keys.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Kind, Set<String>> grouped = new java.util.EnumMap<>(Kind.class);
        for (RefKey key : keys) {
            grouped.computeIfAbsent(key.kind, k -> new java.util.TreeSet<>()).add(key.value);
        }
        return grouped;
    }

    public Set<URI> getAllReferringFiles() {
        return Collections.unmodifiableSet(referencesByFile.keySet());
    }

    private static String kindLabel(Kind k) {
        switch (k) {
            case FORM:         return "form";
            case FIELD:        return "field";
            case VIEW:         return "view";
            case VIEW_BY_NAME: return "viewByName";
            case PAGE:         return "page";
            case ROLE:         return "role";
            case PROFILE:      return "profile";
            case FUNCTION:     return "function";
            default:           return k.name().toLowerCase().replace('_', '-');
        }
    }

    public void renameFormKeys(String oldName, String newName) {
        if (oldName == null || newName == null
                || oldName.equalsIgnoreCase(newName)) {
            return;
        }
        String oldLower = oldName.toLowerCase();
        String newLower = newName.toLowerCase();
        rekeyForm(formReferrers, oldLower, newLower);
        rekeyDotted(fieldReferrers, oldLower, newLower);
        rekeyDotted(viewReferrers, oldLower, newLower);

        for (Map.Entry<URI, Set<RefKey>> e : referencesByFile.entrySet()) {
            Set<RefKey> rekeyed = ConcurrentHashMap.newKeySet();
            for (RefKey k : e.getValue()) {
                rekeyed.add(k.rename(oldLower, newLower));
            }
            e.setValue(rekeyed);
        }
    }

    private static void rekeyForm(Map<String, Set<URI>> bucket, String oldKey, String newKey) {
        Set<URI> uris = bucket.remove(oldKey);
        if (uris != null) {
            bucket.computeIfAbsent(newKey, k -> ConcurrentHashMap.newKeySet()).addAll(uris);
        }
    }

    private static void rekeyDotted(Map<String, Set<URI>> bucket, String oldFormLower, String newFormLower) {
        String prefix = oldFormLower + ".";
        for (String oldKey : new HashSet<>(bucket.keySet())) {
            if (oldKey.startsWith(prefix)) {
                String newKey = newFormLower + oldKey.substring(oldFormLower.length());
                Set<URI> uris = bucket.remove(oldKey);
                if (uris != null) {
                    bucket.computeIfAbsent(newKey, k -> ConcurrentHashMap.newKeySet()).addAll(uris);
                }
            }
        }
    }

    private Map<String, Set<URI>> bucketFor(Kind kind) {
        switch (kind) {
            case FORM:         return formReferrers;
            case FIELD:        return fieldReferrers;
            case VIEW:         return viewReferrers;
            case VIEW_BY_NAME: return viewByNameReferrers;
            case PAGE:         return pageReferrers;
            case ROLE:         return roleReferrers;
            case PROFILE:      return profileReferrers;
            case FUNCTION:     return functionReferrers;
            default:           return otherReferrers.get(kind);
        }
    }

    private static Set<URI> roSet(Map<String, Set<URI>> bucket, String key) {
        if (key == null) {
            return Collections.emptySet();
        }
        Set<URI> uris = bucket.get(key.toLowerCase());
        return uris != null ? Collections.unmodifiableSet(uris) : Collections.emptySet();
    }

    public enum Kind {
        FORM, FIELD, VIEW, VIEW_BY_NAME, PAGE, ROLE, PROFILE, FUNCTION,

        CONNECTION,

        APP_VARIABLE,

        BLUEPRINT,

        REPORT_WORKFLOW,

        CHAT,

        PAGE_PARAMETERS,

        DSCRIPT_PAGE,

        DEVICE_MENU,

        DEVICE_UI,

        WORKFLOW,

        REPORT_COLUMN,

        DATASOURCE,

        CUSTOM_CONNECTOR
    }

    private static final class RefKey {
        final Kind kind;
        final String value;

        private RefKey(Kind kind, String value) {
            this.kind = kind;
            this.value = value;
        }

        static RefKey form(String v)       { return new RefKey(Kind.FORM,         v); }
        static RefKey field(String v)      { return new RefKey(Kind.FIELD,        v); }
        static RefKey view(String v)       { return new RefKey(Kind.VIEW,         v); }
        static RefKey viewByName(String v) { return new RefKey(Kind.VIEW_BY_NAME, v); }
        static RefKey page(String v)       { return new RefKey(Kind.PAGE,         v); }
        static RefKey role(String v)       { return new RefKey(Kind.ROLE,         v); }
        static RefKey profile(String v)    { return new RefKey(Kind.PROFILE,      v); }
        static RefKey function(String v)   { return new RefKey(Kind.FUNCTION,     v); }

        RefKey rename(String oldFormLower, String newFormLower) {
            switch (kind) {
                case FORM:
                    return value.equals(oldFormLower) ? form(newFormLower) : this;
                case FIELD:
                case VIEW: {
                    String prefix = oldFormLower + ".";
                    if (value.startsWith(prefix)) {
                        String renamed = newFormLower + value.substring(oldFormLower.length());
                        return kind == Kind.FIELD ? field(renamed) : view(renamed);
                    }
                    return this;
                }
                default:

                    return this;
            }
        }

        @Override public boolean equals(Object o) {
            if (!(o instanceof RefKey)) { return false; }
            RefKey other = (RefKey) o;
            return kind == other.kind && value.equals(other.value);
        }

        @Override public int hashCode() {
            return kind.hashCode() * 31 + value.hashCode();
        }
    }
}
