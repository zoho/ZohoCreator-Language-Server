package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import java.net.URI;
import com.zoho.deluge.langserver.v1.compiler.WorkflowType;

public class WorkflowEntry {

    private final String workflowLinkName;
    private final String workflowDisplayName;
    private final WorkflowType eventType;
    private final boolean hasScript;
    private final URI sourceUri;

    private final String recordEvent;

    public WorkflowEntry(String workflowLinkName, String workflowDisplayName,
                         WorkflowType eventType, boolean hasScript) {
        this(workflowLinkName, workflowDisplayName, eventType, hasScript, null, null);
    }

    public WorkflowEntry(String workflowLinkName, String workflowDisplayName,
                         WorkflowType eventType, boolean hasScript, String recordEvent) {
        this(workflowLinkName, workflowDisplayName, eventType, hasScript, recordEvent, null);
    }

    public WorkflowEntry(String workflowLinkName, String workflowDisplayName,
                         WorkflowType eventType, boolean hasScript, String recordEvent, URI sourceUri) {
        this.workflowLinkName = workflowLinkName != null ? workflowLinkName : "";
        this.workflowDisplayName = workflowDisplayName != null ? workflowDisplayName : "";
        this.eventType = eventType != null ? eventType : WorkflowType.DEFAULT;
        this.hasScript = hasScript;
        this.recordEvent = recordEvent;
        this.sourceUri = sourceUri;
    }

    public String getWorkflowLinkName() {
        return workflowLinkName;
    }

    public String getWorkflowDisplayName() {
        return workflowDisplayName;
    }

    public WorkflowType getEventType() {
        return eventType;
    }

    public boolean isHasScript() {
        return hasScript;
    }

    public String getRecordEvent() {
        return recordEvent;
    }

    public URI getSourceUri() {
        return sourceUri;
    }

    @Override
    public String toString() {
        return "WorkflowEntry{" +
                "wf='" + workflowLinkName + '\'' +
                ", recordEvent='" + recordEvent + '\'' +
                ", event=" + eventType +
                ", hasScript=" + hasScript +
                '}';
    }
}
