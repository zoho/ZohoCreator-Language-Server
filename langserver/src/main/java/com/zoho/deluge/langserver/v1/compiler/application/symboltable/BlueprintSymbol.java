package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import java.net.URI;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class BlueprintSymbol {

    private final String linkName;
    private final String formName;
    private final Set<String> stageNames;
    private final Set<String> transitionNames;
    private final URI sourceUri;

    public BlueprintSymbol(String linkName, String formName,
                           Set<String> stageNames, Set<String> transitionNames) {
        this(linkName, formName, stageNames, transitionNames, null);
    }

    public BlueprintSymbol(String linkName, String formName,
                           Set<String> stageNames, Set<String> transitionNames, URI sourceUri) {
        this.linkName = linkName != null ? linkName.toLowerCase() : "";
        this.formName = formName != null ? formName.toLowerCase() : "";
        this.stageNames = toLowerCaseSet(stageNames);
        this.transitionNames = toLowerCaseSet(transitionNames);
        this.sourceUri = sourceUri;
    }

    private static Set<String> toLowerCaseSet(Set<String> values) {
        Set<String> result = new HashSet<>();
        if (values != null) {
            for (String v : values) {
                if (v != null) { result.add(v.toLowerCase()); }
            }
        }
        return Collections.unmodifiableSet(result);
    }

    public String getLinkName() { return linkName; }
    public String getFormName() { return formName; }
    public Set<String> getStageNames() { return stageNames; }
    public Set<String> getTransitionNames() { return transitionNames; }
    public URI getSourceUri() { return sourceUri; }

    public boolean hasStage(String stageName) {
        return stageName != null && stageNames.contains(stageName.toLowerCase());
    }

    public boolean hasTransition(String transitionName) {
        return transitionName != null && transitionNames.contains(transitionName.toLowerCase());
    }

    @Override
    public String toString() {
        return "BlueprintSymbol{" + linkName + " on " + formName
                + ", stages=" + stageNames.size() + ", transitions=" + transitionNames.size() + '}';
    }
}
