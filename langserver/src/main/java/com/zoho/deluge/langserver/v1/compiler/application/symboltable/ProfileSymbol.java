package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import java.net.URI;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ProfileSymbol {

    private final String profileLinkName;

    private final String profileDisplayName;

    private final String profileType;

    private final URI sourceUri;

    private final Map<String, ProfileModuleEntry> modules = new LinkNameMap<>();

    public ProfileSymbol(String profileLinkName, String profileDisplayName,
                         String profileType, URI sourceUri) {
        this.profileLinkName = profileLinkName != null ? profileLinkName : "";
        this.profileDisplayName = profileDisplayName != null ? profileDisplayName : "";
        this.profileType = profileType != null ? profileType : "";
        this.sourceUri = sourceUri;
    }

    public String getProfileLinkName() {
        return profileLinkName;
    }

    public String getProfileDisplayName() {
        return profileDisplayName;
    }

    public String getProfileType() {
        return profileType;
    }

    public URI getSourceUri() {
        return sourceUri;
    }

    public void putModule(ProfileModuleEntry entry) {
        if (entry != null && !entry.getModuleLinkName().isEmpty()) {
            modules.put(entry.getModuleLinkName().toLowerCase(), entry);
        }
    }

    public ProfileModuleEntry getModule(String moduleLinkName) {
        return moduleLinkName != null ? modules.get(moduleLinkName.toLowerCase()) : null;
    }

    public Map<String, ProfileModuleEntry> getModules() {
        return Collections.unmodifiableMap(modules);
    }

    public ProfileFieldEntry getFieldEntry(String moduleLinkName, String fieldLinkName) {
        ProfileModuleEntry module = getModule(moduleLinkName);
        return module != null ? module.getField(fieldLinkName) : null;
    }

    @Override
    public String toString() {
        return "ProfileSymbol{link='" + profileLinkName +
                "', name='" + profileDisplayName +
                "', type='" + profileType +
                "', modules=" + modules.size() + '}';
    }
}
