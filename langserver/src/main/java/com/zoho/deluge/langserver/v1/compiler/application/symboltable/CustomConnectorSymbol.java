package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import java.net.URI;
import java.util.Collections;
import java.util.List;

public final class CustomConnectorSymbol {

    private final String linkName;
    private final String displayName;
    private final List<String> scopes;
    private final URI sourceUri;

    public CustomConnectorSymbol(String linkName, String displayName, List<String> scopes, URI sourceUri) {
        this.linkName = linkName;
        this.displayName = displayName;
        this.scopes = scopes != null ? Collections.unmodifiableList(scopes) : null;
        this.sourceUri = sourceUri;
    }

    public String getLinkName() {
        return linkName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public List<String> getScopes() {
        return scopes;
    }

    public URI getSourceUri() {
        return sourceUri;
    }

    public String signature() {
        return linkName + "|" + (scopes == null ? "-" : String.join(",", scopes));
    }
}
