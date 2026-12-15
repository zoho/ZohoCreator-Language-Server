package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class AppSymbolTable {

    private final String appName;

    private final Map<String, FormSymbol> forms = new LinkNameMap<>();

    private final Map<URI, String> uriToFormName = new ConcurrentHashMap<>();

    private final Map<String, WorkflowEntry> workflows = new LinkNameMap<>();

    private final Set<String> roleNames = LinkNameMap.newSet();

    private final Set<String> pageNames = LinkNameMap.newSet();

    private final Set<String> chatNames = LinkNameMap.newSet();

    private final Set<String> reportWorkflowNames = LinkNameMap.newSet();

    private final ConcurrentHashMap<URI, Set<String>> workflowRefsByReport = new ConcurrentHashMap<>();

    private final Map<String, Set<String>> reverseDeps = new ConcurrentHashMap<>();

    private final SymbolReferenceIndex referenceIndex = new SymbolReferenceIndex();

    private static String depKey(String formName) {
        return formName.toLowerCase();
    }

    public AppSymbolTable(String appName) {
        this.appName = appName != null ? appName.toLowerCase() : "";
    }

    public String getAppName() {
        return appName;
    }

    public FormSymbol putForm(FormSymbol formSymbol) {
        if (formSymbol == null || formSymbol.getLinkName() == null) {
            return null;
        }
        String key = formSymbol.getLinkName();

        FormSymbol old = forms.get(key);
        if (old != null) {
            for (String oldTarget : old.getLookupTargets()) {
                Set<String> deps = reverseDeps.get(depKey(oldTarget));
                if (deps != null) {
                    deps.remove(key);
                }
            }
        }

        uriToFormName.put(formSymbol.getSourceUri(), key);
        FormSymbol previous = forms.put(key, formSymbol);

        for (String target : formSymbol.getLookupTargets()) {
            reverseDeps.computeIfAbsent(depKey(target), k -> ConcurrentHashMap.newKeySet()).add(key);
        }

        return previous;
    }

    public FormSymbol removeForm(String formLinkName) {
        if (formLinkName == null) {
            return null;
        }
        String key = formLinkName;
        FormSymbol removed = forms.remove(key);
        if (removed != null) {
            uriToFormName.remove(removed.getSourceUri());

            for (String target : removed.getLookupTargets()) {
                Set<String> deps = reverseDeps.get(depKey(target));
                if (deps != null) {
                    deps.remove(key);
                }
            }
        }
        return removed;
    }

    public FormSymbol removeFormByUri(URI uri) {
        String formName = uriToFormName.remove(uri);
        FormSymbol removed = formName != null ? forms.remove(formName) : null;
        if (removed != null) {
            dropReverseDeps(removed, formName);
        }
        if (uri != null) {
            for (Map.Entry<String, FormSymbol> e : new HashMap<>(forms).entrySet()) {
                if (uri.equals(e.getValue().getSourceUri()) && forms.remove(e.getKey(), e.getValue())) {
                    dropReverseDeps(e.getValue(), e.getKey());
                    if (removed == null) {
                        removed = e.getValue();
                    }
                }
            }
        }
        return removed;
    }

    private void dropReverseDeps(FormSymbol form, String key) {
        for (String target : form.getLookupTargets()) {
            Set<String> deps = reverseDeps.get(depKey(target));
            if (deps != null) {
                deps.remove(key);
            }
        }
    }

    public FormSymbol getForm(String formLinkName) {
        return formLinkName != null ? forms.get(formLinkName) : null;
    }

    public FormSymbol getFormByUri(URI uri) {
        String name = uriToFormName.get(uri);
        return name != null ? forms.get(name) : null;
    }

    public boolean hasForm(String formLinkName) {
        return formLinkName != null && forms.containsKey(formLinkName);
    }

    public Set<String> getFormNames() {
        return Collections.unmodifiableSet(forms.keySet());
    }

    public Map<String, FormSymbol> getForms() {
        return Collections.unmodifiableMap(forms);
    }

    public Set<String> getFormFieldNames(String formLinkName) {
        FormSymbol form = getForm(formLinkName);
        return form != null ? form.getFieldNames() : null;
    }

    public Set<URI> getAllUsedLocations(String formLinkName) {
        Set<URI> result = new HashSet<>(referenceIndex.getFormReferrers(formLinkName));
        Set<String> depForms = getFormsReferencingForm(formLinkName);
        for (String depName : depForms) {
            FormSymbol dep = getForm(depName);
            if (dep != null) {
                result.add(dep.getSourceUri());
            }
        }
        return result;
    }

    public WorkflowEntry putWorkflow(WorkflowEntry workflowEntry) {
        if (workflowEntry == null || workflowEntry.getWorkflowLinkName() == null) {
            return null;
        }
        String key = workflowEntry.getWorkflowLinkName().toLowerCase();
        WorkflowEntry existing = workflows.get(key);
        if (existing != null && existing.getSourceUri() != null
                && !existing.getSourceUri().equals(workflowEntry.getSourceUri())) {
            return existing;
        }
        return workflows.put(key, workflowEntry);
    }

    public WorkflowEntry getWorkflow(String workflowLinkName) {
        return workflowLinkName != null ? workflows.get(workflowLinkName.toLowerCase()) : null;
    }

    public Set<String> removeWorkflowsByUri(URI uri) {
        Set<String> removed = new java.util.TreeSet<>();
        if (uri == null) {
            return removed;
        }
        workflows.entrySet().removeIf(e -> {
            boolean mine = uri.equals(e.getValue().getSourceUri());
            if (mine) { removed.add(e.getKey()); }
            return mine;
        });
        for (FormSymbol f : forms.values()) {
            f.removeWorkflowEntriesFrom(uri);
        }
        return removed;
    }

    public SymbolReferenceIndex getReferenceIndex() { return referenceIndex; }

    public void recordFormReference(URI from, String formName) {
        referenceIndex.recordFormReference(from, formName);
    }

    public void recordFieldReference(URI from, String formName, String fieldName) {
        referenceIndex.recordFieldReference(from, formName, fieldName);
    }

    public void recordViewReference(URI from, String formName, String viewName) {
        referenceIndex.recordViewReference(from, formName, viewName);
    }

    public void recordPageReference(URI from, String pageName) {
        referenceIndex.recordPageReference(from, pageName);
    }

    public void recordRoleReference(URI from, String roleName) {
        referenceIndex.recordRoleReference(from, roleName);
    }

    public void recordProfileReference(URI from, String profileName) {
        referenceIndex.recordProfileReference(from, profileName);
    }

    public void recordFunctionReference(URI from, String functionName) {
        referenceIndex.recordFunctionReference(from, functionName);
    }

    public void clearReferencesFrom(URI from) {
        referenceIndex.clearReferencesFrom(from);
    }

    public Set<URI> getReferrersOfForm(String formName) {
        return referenceIndex.getFormReferrers(formName);
    }

    public Set<URI> getReferrersOfField(String formName, String fieldName) {
        return referenceIndex.getFieldReferrers(formName, fieldName);
    }

    public Set<URI> getReferrersOfView(String formName, String viewName) {
        return referenceIndex.getViewReferrers(formName, viewName);
    }

    public Set<URI> getReferrersOfPage(String pageName) {
        return referenceIndex.getPageReferrers(pageName);
    }

    public Set<URI> getReferrersOfRole(String roleName) {
        return referenceIndex.getRoleReferrers(roleName);
    }

    public Set<URI> getReferrersOfProfile(String profileName) {
        return referenceIndex.getProfileReferrers(profileName);
    }

    public Set<URI> getReferrersOfFunction(String functionName) {
        return referenceIndex.getFunctionReferrers(functionName);
    }

    public void recordReference(SymbolReferenceIndex.Kind kind, URI from, String key) {
        referenceIndex.record(kind, from, key);
    }

    public Set<URI> getReferrers(SymbolReferenceIndex.Kind kind, String key) {
        return referenceIndex.getReferrers(kind, key);
    }

    public Map<String, String> symbolSignature(SymbolReferenceIndex.Kind kind) {
        Map<String, String> sig = new java.util.TreeMap<>();
        switch (kind) {
            case CONNECTION:
                for (String c : connectionNames) { sig.put(c, String.valueOf(connectionConnectors.get(c))); }
                break;
            case DATASOURCE:
                for (DatasourceSymbol d : datasourcesByFile.values()) {
                    sig.merge(d.getLinkName().toLowerCase(), d.getLinkName() + d.signature(), (a, b) -> a + "+" + b);
                }
                for (FormSymbol f : forms.values()) {
                    if (f.getDatasourceName() != null) {
                        sig.merge(f.getDatasourceName().toLowerCase(), "form:" + f.getLinkName(), (a, b) -> a + "+" + b);
                    }
                }
                break;
            case CUSTOM_CONNECTOR:
                for (List<CustomConnectorSymbol> list : customConnectorsByFile.values()) {
                    for (CustomConnectorSymbol c : list) {
                        sig.merge(c.getLinkName().toLowerCase(), c.signature(), (a, b) -> a + "+" + b);
                        if (c.getDisplayName() != null) {
                            sig.merge(CUSTOM_CONNECTOR_DISPLAY_KEY + c.getDisplayName().toLowerCase(), c.getLinkName(),
                                    (a, b) -> a + "+" + b);
                        }
                    }
                }
                break;
            case APP_VARIABLE:
                for (Map.Entry<String, Map<String, AppVariableSymbol>> g : appVariables.entrySet()) {
                    sig.put(g.getKey(), "");
                    for (Map.Entry<String, AppVariableSymbol> v : g.getValue().entrySet()) {
                        sig.put(g.getKey() + "." + v.getKey(),
                                String.valueOf(v.getValue().getDataType()) + (v.getValue().isCollection() ? "[]" : ""));
                    }
                }
                break;
            case BLUEPRINT:
                for (BlueprintSymbol b : blueprints.values()) {
                    String key = (b.getFormName() != null ? b.getFormName().toLowerCase() : "")
                            + "." + b.getLinkName().toLowerCase();
                    sig.put(key, new java.util.TreeSet<>(b.getStageNames()) + "|"
                            + new java.util.TreeSet<>(b.getTransitionNames()));
                }
                break;
            case REPORT_WORKFLOW:
                for (String w : reportWorkflowNames) { sig.put(w, "defined"); }
                for (Set<String> refs : workflowRefsByReport.values()) {
                    for (String w : refs) { sig.merge(w, "referenced", (a, b) -> a + "+" + b); }
                }
                break;
            case CHAT:
                for (String c : chatNames) { sig.put(c, ""); }
                break;
            case PAGE_PARAMETERS:
                for (Map.Entry<String, Map<String, DataType>> p : pageParameters.entrySet()) {
                    sig.put(p.getKey().toLowerCase(), new java.util.TreeMap<>(p.getValue()).toString());
                }
                break;
            case DEVICE_MENU:
                for (Map.Entry<String, Set<String>> d : deviceUnusedFormsMap.entrySet()) {
                    sig.put(d.getKey().toLowerCase(),
                            d.getValue() != null ? new java.util.TreeSet<>(d.getValue()).toString() : "");
                }
                break;
            case WORKFLOW:
                for (Map.Entry<String, WorkflowEntry> w : workflows.entrySet()) {
                    sig.put(w.getKey(), String.valueOf(w.getValue().getSourceUri()));
                }
                break;
            case DEVICE_UI:
                for (FormSymbol f : forms.values()) {
                    if (f.isDeviceUiScanDone()) {
                        for (String v : f.getDeviceUiViewNames()) {
                            sig.put(deviceUiKey(f.getLinkName(), v), "");
                        }
                    }
                }
                break;
            default:
                break;
        }
        return sig;
    }

    public static String deviceUiKey(String formName, String viewName) {
        return (formName != null ? formName.toLowerCase() : "") + "."
                + (viewName != null ? viewName.toLowerCase() : "");
    }

    public static Set<String> changedKeys(Map<String, String> before, Map<String, String> after) {
        Set<String> changed = new java.util.TreeSet<>();
        for (Map.Entry<String, String> e : after.entrySet()) {
            if (!e.getValue().equals(before.get(e.getKey()))) { changed.add(e.getKey()); }
        }
        for (String k : before.keySet()) {
            if (!after.containsKey(k)) { changed.add(k); }
        }
        return changed;
    }

    public Map<String, Set<String>> getReferencesFromFile(URI from) {
        return referenceIndex.getReferencesFromFile(from);
    }

    public Map<SymbolReferenceIndex.Kind, Set<String>> declaredKeysByUri(URI uri) {
        Map<SymbolReferenceIndex.Kind, Set<String>> out = new java.util.EnumMap<>(SymbolReferenceIndex.Kind.class);
        if (uri == null) {
            return out;
        }
        java.util.function.BiConsumer<SymbolReferenceIndex.Kind, String> add = (k, v) ->
                out.computeIfAbsent(k, x -> new java.util.TreeSet<>()).add(v.toLowerCase());
        for (FormSymbol form : forms.values()) {
            if (uri.equals(form.getSourceUri())) {
                add.accept(SymbolReferenceIndex.Kind.FORM, form.getLinkName());
                for (String field : form.getFieldNames()) {
                    add.accept(SymbolReferenceIndex.Kind.FIELD, form.getLinkName() + "." + field);
                }
            }
            for (String view : form.getViewNamesForUri(uri)) {
                add.accept(SymbolReferenceIndex.Kind.VIEW, form.getLinkName() + "." + view);
            }
        }
        String page = uriToPageName.get(uri);
        if (page != null) {
            add.accept(SymbolReferenceIndex.Kind.PAGE, page);
        }
        for (Map.Entry<String, UserFunctionSymbol> f : userFunctions.entrySet()) {
            if (uri.equals(f.getValue().getSourceUri())) {
                add.accept(SymbolReferenceIndex.Kind.FUNCTION, f.getKey());
            }
        }
        for (ProfileSymbol p : profiles.values()) {
            if (uri.equals(p.getSourceUri())) {
                add.accept(SymbolReferenceIndex.Kind.PROFILE, p.getProfileLinkName());
            }
        }
        for (BlueprintSymbol b : blueprints.values()) {
            if (uri.equals(b.getSourceUri())) {
                add.accept(SymbolReferenceIndex.Kind.BLUEPRINT,
                        (b.getFormName() != null ? b.getFormName() : "") + "." + b.getLinkName());
            }
        }
        for (Map.Entry<String, WorkflowEntry> w : workflows.entrySet()) {
            if (uri.equals(w.getValue().getSourceUri())) {
                add.accept(SymbolReferenceIndex.Kind.WORKFLOW, w.getKey());
            }
        }
        Set<String> conns = connectionsByFile.get(uri);
        if (conns != null) {
            for (String c : conns) {
                add.accept(SymbolReferenceIndex.Kind.CONNECTION, c);
            }
        }
        String chat = uriToChatName.get(uri);
        if (chat != null) {
            add.accept(SymbolReferenceIndex.Kind.CHAT, chat);
        }
        DatasourceSymbol ds = datasourcesByFile.get(uri);
        if (ds != null) {
            add.accept(SymbolReferenceIndex.Kind.DATASOURCE, ds.getLinkName());
        }
        for (CustomConnectorSymbol c : customConnectorsByFile.getOrDefault(uri, List.of())) {
            add.accept(SymbolReferenceIndex.Kind.CUSTOM_CONNECTOR, c.getLinkName());
        }
        return out;
    }

    public Map<SymbolReferenceIndex.Kind, Set<String>> getReferencedKeys(URI from) {
        return referenceIndex.getReferencedKeys(from);
    }

    public Set<URI> getAllReferringFiles() {
        return referenceIndex.getAllReferringFiles();
    }

    public URI getFormUri(String formLinkName) {
        FormSymbol form = getForm(formLinkName);
        return form != null ? form.getSourceUri() : null;
    }

    public Map<String, URI> getAllFormUris() {
        Map<String, URI> result = new java.util.HashMap<>();
        for (Map.Entry<String, FormSymbol> entry : forms.entrySet()) {
            URI uri = entry.getValue().getSourceUri();
            if (uri != null) {
                result.put(entry.getKey(), uri);
            }
        }
        return result;
    }

    public Set<String> getFormsReferencingForm(String formLinkName) {
        if (formLinkName == null) {
            return Collections.emptySet();
        }
        Set<String> deps = reverseDeps.get(depKey(formLinkName));
        return deps != null ? Collections.unmodifiableSet(deps) : Collections.emptySet();
    }

    public Set<String> getFormViewNames(String formLinkName) {
        FormSymbol form = getForm(formLinkName);
        return form != null ? form.getViewNames() : null;
    }

    public void setRoleNames(Set<String> roles) {
        setRoleNamesWithDiff(roles);
    }

    public Set<String> setRoleNamesWithDiff(Set<String> roles) {
        Set<String> incoming = new HashSet<>();
        if (roles != null) {
            for (String r : roles) {
                if (r != null) { incoming.add(r); }
            }
        }
        Set<String> diff = new HashSet<>();
        for (String r : incoming) {
            if (!roleNames.contains(r)) { diff.add(r); }
        }
        for (String r : roleNames) {
            if (!incoming.contains(r)) { diff.add(r); }
        }
        roleNames.clear();
        roleNames.addAll(incoming);
        return diff;
    }

    public Set<String> getRoleNames() {
        return Collections.unmodifiableSet(roleNames);
    }

    public boolean hasRole(String roleName) {
        return roleName != null && roleNames.contains(roleName.toLowerCase());
    }

    private final Set<String> connectionNames = LinkNameMap.newSet();

    public void setConnectionNames(Set<String> connections) {
        Set<String> incoming = new HashSet<>();
        if (connections != null) {
            for (String c : connections) {
                if (c != null) { incoming.add(c.toLowerCase()); }
            }
        }
        connectionNames.clear();
        connectionNames.addAll(incoming);
    }

    private final Map<URI, Set<String>> connectionsByFile = new ConcurrentHashMap<>();

    public void setConnectionsForFile(URI uri, Set<String> connections) {
        if (uri == null) {
            addConnectionNames(connections);
            return;
        }
        Set<String> lower = new HashSet<>();
        if (connections != null) {
            for (String c : connections) {
                if (c != null) { lower.add(c.toLowerCase()); }
            }
        }
        connectionsByFile.put(uri, lower);
        rebuildConnectionNames();
    }

    public Set<String> removeConnectionsByUri(URI uri) {
        Set<String> before = new HashSet<>(connectionNames);
        if (uri != null && connectionsByFile.remove(uri) != null) {
            rebuildConnectionNames();
        }
        before.removeAll(connectionNames);
        return before;
    }

    private void rebuildConnectionNames() {
        Set<String> all = new HashSet<>();
        for (Set<String> s : connectionsByFile.values()) {
            all.addAll(s);
        }
        connectionNames.retainAll(all);
        connectionNames.addAll(all);
    }

    public void addConnectionNames(Set<String> connections) {
        if (connections != null) {
            for (String c : connections) {
                if (c != null) { connectionNames.add(c.toLowerCase()); }
            }
        }
    }

    public Set<String> getConnectionNames() {
        return Collections.unmodifiableSet(connectionNames);
    }

    public boolean isConnectionDeclaredElsewhere(String name, URI uri) {
        if (name == null) {
            return false;
        }
        for (Map.Entry<URI, Set<String>> e : connectionsByFile.entrySet()) {
            if (!e.getKey().equals(uri) && e.getValue().contains(name.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    public URI getConnectionUri(String name) {
        if (name == null) {
            return null;
        }
        for (Map.Entry<URI, Set<String>> e : connectionsByFile.entrySet()) {
            for (String c : e.getValue()) {
                if (c.equalsIgnoreCase(name)) {
                    return e.getKey();
                }
            }
        }
        return null;
    }

    public boolean hasConnection(String connectionName) {
        return connectionName != null && connectionNames.contains(connectionName.toLowerCase());
    }

    private final Map<String, String> connectionConnectors = new ConcurrentHashMap<>();

    public void setConnectionConnector(String name, String connector) {
        if (name == null) {
            return;
        }
        if (connector == null) {
            connectionConnectors.remove(name.toLowerCase());
        } else {
            connectionConnectors.put(name.toLowerCase(), connector);
        }
    }

    public String getConnectionConnector(String name) {
        return name != null ? connectionConnectors.get(name.toLowerCase()) : null;
    }

    public static final String CUSTOM_CONNECTOR_DISPLAY_KEY = "display:";

    private final Map<URI, List<CustomConnectorSymbol>> customConnectorsByFile = new ConcurrentHashMap<>();

    public void setCustomConnectorsForFile(URI uri, List<CustomConnectorSymbol> connectors) {
        if (uri == null) {
            return;
        }
        if (connectors == null || connectors.isEmpty()) {
            customConnectorsByFile.remove(uri);
        } else {
            customConnectorsByFile.put(uri, List.copyOf(connectors));
        }
    }

    public Set<String> removeCustomConnectorsByUri(URI uri) {
        List<CustomConnectorSymbol> removed = uri != null ? customConnectorsByFile.remove(uri) : null;
        Set<String> out = new HashSet<>();
        if (removed != null) {
            for (CustomConnectorSymbol c : removed) {
                out.add(c.getLinkName().toLowerCase());
                if (c.getDisplayName() != null) {
                    out.add(CUSTOM_CONNECTOR_DISPLAY_KEY + c.getDisplayName().toLowerCase());
                }
            }
        }
        return out;
    }

    public CustomConnectorSymbol getCustomConnector(String linkName) {
        if (linkName == null) {
            return null;
        }
        CustomConnectorSymbol found = null;
        for (Map.Entry<URI, List<CustomConnectorSymbol>> e : customConnectorsByFile.entrySet()) {
            for (CustomConnectorSymbol c : e.getValue()) {
                if (linkName.equals(c.getLinkName())
                        && (found == null || String.valueOf(e.getKey()).compareTo(String.valueOf(found.getSourceUri())) < 0)) {
                    found = c;
                }
            }
        }
        return found;
    }

    public List<CustomConnectorSymbol> getCustomConnectorsOutside(URI uri) {
        List<CustomConnectorSymbol> out = new ArrayList<>();
        for (Map.Entry<URI, List<CustomConnectorSymbol>> e : customConnectorsByFile.entrySet()) {
            if (!e.getKey().equals(uri)) {
                out.addAll(e.getValue());
            }
        }
        return out;
    }

    private final Map<URI, DatasourceSymbol> datasourcesByFile = new ConcurrentHashMap<>();

    public void setDatasourceForFile(URI uri, DatasourceSymbol datasource) {
        if (uri == null) {
            return;
        }
        if (datasource == null) {
            datasourcesByFile.remove(uri);
        } else {
            datasourcesByFile.put(uri, datasource);

            for (FormSymbol f : forms.values()) {
                if (datasource.getLinkName().equals(f.getDatasourceName())) {
                    Map<String, FieldSymbol> fields = new HashMap<>(f.getFields());
                    datasource.addHiddenFieldsTo(fields);
                    f.setFields(fields);
                }
            }
        }
    }

    public String removeDatasourceByUri(URI uri) {
        DatasourceSymbol removed = uri != null ? datasourcesByFile.remove(uri) : null;
        return removed != null ? removed.getLinkName() : null;
    }

    public DatasourceSymbol getDatasource(String name) {
        if (name == null) {
            return null;
        }
        DatasourceSymbol found = null;
        for (DatasourceSymbol d : datasourcesByFile.values()) {
            if (name.equals(d.getLinkName())
                    && (found == null || String.valueOf(d.getSourceUri()).compareTo(String.valueOf(found.getSourceUri())) < 0)) {
                found = d;
            }
        }
        return found;
    }

    public DatasourceSymbol getDatasourceByUri(URI uri) {
        return uri != null ? datasourcesByFile.get(uri) : null;
    }

    public boolean isDatasourceDeclaredElsewhere(String name, URI uri) {
        for (Map.Entry<URI, DatasourceSymbol> e : datasourcesByFile.entrySet()) {
            if (!e.getKey().equals(uri) && e.getValue().getLinkName().equals(name)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasDatasources() {
        return !datasourcesByFile.isEmpty();
    }

    public List<String> getIntegrationFormsOf(String name) {
        List<String> out = new ArrayList<>();
        if (name != null) {
            for (FormSymbol f : forms.values()) {
                if (name.equals(f.getDatasourceName())) {
                    out.add(f.getLinkName());
                }
            }
        }
        java.util.Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    private final Map<String, BlueprintSymbol> blueprints = new LinkNameMap<>();

    private static String blueprintKey(String formName, String linkName) {
        return (formName != null ? formName.toLowerCase() : "") + ' '
                + (linkName != null ? linkName.toLowerCase() : "");
    }

    public void putBlueprint(BlueprintSymbol blueprint) {
        if (blueprint == null || blueprint.getLinkName().isEmpty()) {
            return;
        }
        blueprints.put(blueprintKey(blueprint.getFormName(), blueprint.getLinkName()), blueprint);
    }

    public BlueprintSymbol getBlueprint(String formName, String linkName) {
        return linkName != null ? blueprints.get(blueprintKey(formName, linkName)) : null;
    }

    public Set<String> removeBlueprintsByUri(URI uri) {
        Set<String> removed = new HashSet<>();
        if (uri == null) {
            return removed;
        }
        blueprints.entrySet().removeIf(e -> {
            BlueprintSymbol b = e.getValue();
            if (uri.equals(b.getSourceUri())) {
                removed.add((b.getFormName() != null ? b.getFormName().toLowerCase() : "")
                        + "." + b.getLinkName().toLowerCase());
                return true;
            }
            return false;
        });
        return removed;
    }

    private final Map<String, ProfileSymbol> profiles = new LinkNameMap<>();

    private final Map<URI, String> uriToProfileName = new ConcurrentHashMap<>();

    public void putProfile(ProfileSymbol profile) {
        if (profile == null || profile.getProfileLinkName().isEmpty()) {
            return;
        }
        String key = profile.getProfileLinkName().toLowerCase();

        URI sourceUri = profile.getSourceUri();
        if (sourceUri != null) {
            String priorKey = uriToProfileName.get(sourceUri);
            if (priorKey != null && !priorKey.equals(key)) {
                profiles.remove(priorKey);
            }
        }

        ProfileSymbol old = profiles.get(key);
        if (old != null && old.getSourceUri() != null
                && !old.getSourceUri().equals(sourceUri)) {
            uriToProfileName.remove(old.getSourceUri());
        }
        profiles.put(key, profile);
        if (sourceUri != null) {
            uriToProfileName.put(sourceUri, key);
        }
    }

    public String getProfileNameForUri(URI uri) {
        return uri != null ? uriToProfileName.get(uri) : null;
    }

    public ProfileSymbol getProfile(String profileLinkName) {
        return profileLinkName != null ? profiles.get(profileLinkName.toLowerCase()) : null;
    }

    public ProfileSymbol removeProfileByUri(URI uri) {
        if (uri == null) {
            return null;
        }
        String key = uriToProfileName.remove(uri);
        return key != null ? profiles.remove(key) : null;
    }

    public Map<String, ProfileSymbol> getProfiles() {
        return Collections.unmodifiableMap(profiles);
    }

    private final Map<String, Set<String>> deviceUnusedFormsMap = new ConcurrentHashMap<>();

    public void setDeviceUnusedForms(String deviceDir, Set<String> formNames) {
        if (deviceDir != null) {
            Set<String> byName = LinkNameMap.newSet();
            byName.addAll(formNames);
            deviceUnusedFormsMap.put(deviceDir, byName);
        }
    }

    public void removeDeviceUnusedForms(String deviceDir) {
        if (deviceDir != null) {
            deviceUnusedFormsMap.remove(deviceDir);
        }
    }

    public Set<String> getDeviceUnusedForms(String deviceDir) {
        return deviceDir != null ? deviceUnusedFormsMap.get(deviceDir) : null;
    }

    private final Map<String, UserFunctionSymbol> userFunctions = new LinkNameMap<>();

    private final Map<URI, String> uriToFunctionName = new ConcurrentHashMap<>();

    public void putUserFunction(UserFunctionSymbol fn) {
        if (fn == null || fn.getLinkName() == null || fn.getLinkName().isEmpty()) {
            return;
        }
        String key = fn.getLinkName().toLowerCase();

        UserFunctionSymbol old = userFunctions.get(key);
        if (old != null && old.getSourceUri() != null) {
            uriToFunctionName.remove(old.getSourceUri());
        }
        userFunctions.put(key, fn);
        if (fn.getSourceUri() != null) {
            uriToFunctionName.put(fn.getSourceUri(), key);
        }
    }

    public Map<String, UserFunctionSymbol> getUserFunctions() {
        return Collections.unmodifiableMap(userFunctions);
    }

    public UserFunctionSymbol getUserFunction(String linkName) {
        return linkName != null ? userFunctions.get(linkName.toLowerCase()) : null;
    }

    public boolean hasUserFunction(String linkName) {
        return linkName != null && userFunctions.containsKey(linkName.toLowerCase());
    }

    public boolean hasNamespace(String namespace) {
        if (namespace == null || namespace.isEmpty()) { return false; }
        String prefix = namespace.toLowerCase() + ".";
        for (String key : userFunctions.keySet()) {
            if (key.startsWith(prefix)) { return true; }
        }
        return false;
    }

    public UserFunctionSymbol getUserFunctionByUri(URI uri) {
        String key = uri != null ? uriToFunctionName.get(uri) : null;
        return key != null ? userFunctions.get(key) : null;
    }

    public UserFunctionSymbol removeUserFunctionByUri(URI uri) {
        if (uri == null) {
            return null;
        }
        String key = uriToFunctionName.remove(uri);
        return key != null ? userFunctions.remove(key) : null;
    }

    private volatile Map<String, Map<String, AppVariableSymbol>> appVariables = new HashMap<>();

    public void setAppVariables(Map<String, Map<String, AppVariableSymbol>> variables) {
        this.appVariables = variables != null ? variables : new HashMap<>();
    }

    public boolean hasAppVariableGroup(String groupName) {
        if (groupName == null) { return false; }
        return appVariables.containsKey(groupName.toLowerCase());
    }

    public boolean hasAppVariable(String groupName, String varName) {
        if (groupName == null || varName == null) { return false; }
        Map<String, AppVariableSymbol> group = appVariables.get(groupName.toLowerCase());
        return group != null && group.containsKey(varName.toLowerCase());
    }

    public AppVariableSymbol getAppVariable(String groupName, String varName) {
        if (groupName == null || varName == null) { return null; }
        Map<String, AppVariableSymbol> group = appVariables.get(groupName.toLowerCase());
        return group != null ? group.get(varName.toLowerCase()) : null;
    }

    private final Map<String, URI> pageUris = new LinkNameMap<>();

    private final Map<URI, String> uriToPageName = new ConcurrentHashMap<>();

    public void addReportWorkflowName(String workflowLinkName) {
        if (workflowLinkName != null && !workflowLinkName.isEmpty()) {
            reportWorkflowNames.add(workflowLinkName.toLowerCase());
        }
    }

    public boolean removeReportWorkflowName(String workflowLinkName) {
        return workflowLinkName != null && reportWorkflowNames.remove(workflowLinkName.toLowerCase());
    }

    public boolean hasReportWorkflow(String workflowLinkName) {
        return workflowLinkName != null
                && reportWorkflowNames.contains(workflowLinkName.toLowerCase());
    }

    public Set<String> getReportWorkflowNames() {
        return Collections.unmodifiableSet(reportWorkflowNames);
    }

    public void setReferencedWorkflowsForReport(URI reportUri, Set<String> refs) {
        if (reportUri == null) {
            return;
        }
        if (refs == null || refs.isEmpty()) {
            workflowRefsByReport.remove(reportUri);
        } else {
            Set<String> lower = new HashSet<>(refs.size());
            for (String name : refs) {
                if (name != null && !name.isEmpty()) {
                    lower.add(name.toLowerCase());
                }
            }
            workflowRefsByReport.put(reportUri, lower);
        }
    }

    public boolean isReportWorkflowReferenced(String workflowLinkName) {
        if (workflowLinkName == null) {
            return false;
        }
        String lower = workflowLinkName.toLowerCase();
        for (Set<String> refs : workflowRefsByReport.values()) {
            if (refs.contains(lower)) {
                return true;
            }
        }
        return false;
    }

    private volatile boolean reportWorkflowScanDone;

    public void markReportWorkflowScanDone() {
        reportWorkflowScanDone = true;
    }

    public boolean isReportWorkflowScanDone() {
        return reportWorkflowScanDone || !reportWorkflowNames.isEmpty();
    }

    public void addPageName(String pageName) {
        if (pageName != null && !pageName.isEmpty()) {
            pageNames.add(pageName);
        }
    }

    public String getPageNameForUri(URI uri) {
        return uri != null ? uriToPageName.get(uri) : null;
    }

    public URI getPageUri(String pageName) {
        return pageName != null ? pageUris.get(pageName.toLowerCase()) : null;
    }

    public Map<String, URI> getPageUris() {
        return Collections.unmodifiableMap(pageUris);
    }

    public String registerPage(URI uri, String pageName) {
        if (uri == null || pageName == null || pageName.isEmpty()) {
            return null;
        }
        String newKey = pageName;
        String oldKey = uriToPageName.get(uri);
        if (oldKey != null && !oldKey.equalsIgnoreCase(newKey)) {

            pageNames.remove(oldKey);
            pageUris.remove(oldKey);
        }
        pageNames.add(newKey);
        pageUris.put(newKey, uri);
        uriToPageName.put(uri, newKey);
        return (oldKey != null && !oldKey.equalsIgnoreCase(newKey)) ? oldKey : null;
    }

    public boolean pageExists(String pageName) {
        return pageName != null && pageNames.contains(pageName);
    }

    public boolean removePageName(String pageName) {
        return pageName != null && pageNames.remove(pageName);
    }

    public String unregisterPageByUri(URI uri) {
        String name = uri != null ? uriToPageName.remove(uri) : null;
        if (name == null) {
            return null;
        }
        if (uri.equals(pageUris.get(name))) {
            pageUris.remove(name);
            pageNames.remove(name);
            pageParameters.remove(name.toLowerCase());
        }
        return name;
    }

    public String pageNameForFolder(String folder) {
        if (folder == null) {
            return null;
        }
        for (Map.Entry<URI, String> e : uriToPageName.entrySet()) {
            String path = e.getKey().getPath();
            if (path == null) {
                continue;
            }
            int slash = path.lastIndexOf('/');
            String dir = slash > 0 ? path.substring(0, slash) : "";
            if (dir.substring(dir.lastIndexOf('/') + 1).equalsIgnoreCase(folder)) {
                return e.getValue();
            }
        }
        return folder;
    }

    public void addChatName(String chatName) {
        if (chatName != null && !chatName.isEmpty()) {
            chatNames.add(chatName.toLowerCase());
        }
    }

    private final Map<URI, String> uriToChatName = new ConcurrentHashMap<>();

    public void registerChat(URI uri, String chatName) {
        if (chatName == null || chatName.isEmpty()) {
            return;
        }
        String lower = chatName.toLowerCase();
        if (uri != null) {
            String previous = uriToChatName.put(uri, lower);
            if (previous != null && !previous.equals(lower)) {
                chatNames.remove(previous);
            }
        }
        chatNames.add(lower);
    }

    public String removeChatByUri(URI uri) {
        String name = uri != null ? uriToChatName.remove(uri) : null;
        if (name != null) {
            chatNames.remove(name);
        }
        return name;
    }

    public boolean hasChatName(String chatName) {
        return chatName != null && chatNames.contains(chatName.toLowerCase());
    }

    public Set<String> getChatNames() {
        return Collections.unmodifiableSet(chatNames);
    }

    public URI getChatUri(String name) {
        if (name == null) {
            return null;
        }
        for (Map.Entry<URI, String> e : uriToChatName.entrySet()) {
            if (name.equalsIgnoreCase(e.getValue())) {
                return e.getKey();
            }
        }
        return null;
    }

    private final Map<String, Map<String, DataType>> pageParameters = new LinkNameMap<>();

    public void setPageParameters(String pageName, Map<String, DataType> params) {
        if (pageName == null || pageName.isEmpty()) { return; }
        String key = pageName.toLowerCase();
        if (params == null || params.isEmpty()) {
            pageParameters.remove(key);
        } else {
            Map<String, DataType> lower = new LinkNameMap<>();
            for (Map.Entry<String, DataType> e : params.entrySet()) {
                if (e.getKey() != null) { lower.put(e.getKey(), e.getValue()); }
            }
            pageParameters.put(key, lower);
        }
    }

    public Map<String, DataType> getPageParameters(String pageName) {
        if (pageName == null) { return java.util.Collections.emptyMap(); }
        Map<String, DataType> m = pageParameters.get(pageName.toLowerCase());
        return m != null ? java.util.Collections.unmodifiableMap(m) : java.util.Collections.emptyMap();
    }

    public Set<String> getPageNames() {
        return Collections.unmodifiableSet(pageNames);
    }

    public Set<String> getAllViewNames() {
        Set<String> result = LinkNameMap.newSet();
        for (FormSymbol form : forms.values()) {
            Set<String> views = form.getViewNames();
            if (views != null) {
                result.addAll(views);
            }
        }
        return result;
    }

    public Map<String, Set<String>> viewNamesByUri(URI uri) {
        Map<String, Set<String>> out = new LinkNameMap<>();
        if (uri == null) {
            return out;
        }
        for (FormSymbol form : forms.values()) {
            Set<String> names = form.getViewNamesForUri(uri);
            if (!names.isEmpty()) {
                out.put(form.getLinkName(), names);
            }
        }
        return out;
    }

    public Map<String, Set<String>> claimViewForUri(FormSymbol owner, String viewName, URI uri) {
        Map<String, Set<String>> dropped = new LinkNameMap<>();
        if (owner == null || viewName == null || viewName.isEmpty()) {
            return dropped;
        }
        if (uri != null) {
            for (FormSymbol form : forms.values()) {
                for (String name : form.getViewNamesForUri(uri)) {
                    if (form == owner && name.equalsIgnoreCase(viewName)) {
                        continue;
                    }
                    form.removeViewName(name);
                    dropped.computeIfAbsent(form.getLinkName(), k -> LinkNameMap.newSet()).add(name);
                }
            }
        }
        owner.addViewName(viewName, uri);
        return dropped;
    }

    public Map<String, Set<String>> removeViewsByUri(URI uri) {
        Map<String, Set<String>> removed = viewNamesByUri(uri);
        for (Map.Entry<String, Set<String>> e : removed.entrySet()) {
            FormSymbol form = forms.get(e.getKey());
            if (form != null) {
                for (String name : e.getValue()) {
                    form.removeViewName(name);
                }
            }
        }
        return removed;
    }

    public FormSymbol getFormForView(String viewLinkName) {
        if (viewLinkName == null || viewLinkName.isEmpty()) {
            return null;
        }
        for (FormSymbol form : forms.values()) {
            Set<String> views = form.getViewNames();
            if (views != null && views.contains(viewLinkName)) {
                return form;
            }
        }
        return null;
    }

    public boolean renameForm(URI formUri, String oldName, String newName) {
        if (oldName == null || newName == null) {
            return false;
        }
        String oldKey = oldName;
        String newKey = newName;
        FormSymbol symbol = forms.remove(oldKey);
        if (symbol == null) {
            return false;
        }
        symbol.setLinkName(newName);
        forms.put(newKey, symbol);
        uriToFormName.put(formUri, newKey);
        referenceIndex.renameFormKeys(oldName, newName);

        for (Set<String> dependents : reverseDeps.values()) {
            if (dependents.remove(oldKey)) {
                dependents.add(newKey);
            }
        }
        return true;
    }

    @Override
    public String toString() {
        return "AppSymbolTable{" +
                "app='" + appName + '\'' +
                ", forms=" + forms.size() +
                ", roles=" + roleNames.size() +
                ", profiles=" + profiles.size() +
                '}';
    }
}
