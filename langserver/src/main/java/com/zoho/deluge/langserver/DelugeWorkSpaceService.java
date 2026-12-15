package com.zoho.deluge.langserver;

import com.zoho.deluge.langserver.document.DocumentStore;
import org.eclipse.lsp4j.DidChangeConfigurationParams;
import org.eclipse.lsp4j.DidChangeWatchedFilesParams;
import org.eclipse.lsp4j.FileChangeType;
import org.eclipse.lsp4j.FileEvent;
import org.eclipse.lsp4j.services.WorkspaceService;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

public class DelugeWorkSpaceService implements WorkspaceService {

    private final DelugeTextDocumentService textDocumentService;

    public DelugeWorkSpaceService(DelugeTextDocumentService textDocumentService) {
        this.textDocumentService = textDocumentService;
    }

    @Override
    public void didChangeConfiguration(DidChangeConfigurationParams params) {
    }

    @Override
    public void didChangeWatchedFiles(DidChangeWatchedFilesParams params) {
        if (params.getChanges() == null || params.getChanges().isEmpty()) {
            return;
        }

        List<FileEvent> dsCreated = new ArrayList<>();
        List<FileEvent> dsChanged = new ArrayList<>();
        List<FileEvent> dsDeleted = new ArrayList<>();

        List<FileEvent> otherDeleted = new ArrayList<>();
        for (FileEvent event : params.getChanges()) {
            if (event.getUri() == null) {
                continue;
            }
            if (!isApplicationFile(event.getUri())) {

                if (event.getType() == FileChangeType.Deleted) {
                    otherDeleted.add(event);
                }
                continue;
            }
            if (event.getType() == FileChangeType.Created) {
                dsCreated.add(event);
            } else if (event.getType() == FileChangeType.Changed) {
                dsChanged.add(event);
            } else if (event.getType() == FileChangeType.Deleted) {
                dsDeleted.add(event);
            }
        }

        for (FileEvent event : dsDeleted) {
            textDocumentService.handleExternalFileDeleted(DocumentStore.parseDocumentUri(event.getUri()));
        }
        for (FileEvent event : otherDeleted) {
            textDocumentService.handleExternalFolderDeleted(DocumentStore.parseDocumentUri(event.getUri()));
        }
        for (FileEvent event : dsCreated) {
            textDocumentService.handleExternalFileCreated(DocumentStore.parseDocumentUri(event.getUri()));
            textDocumentService.handleExternalFileChanged(DocumentStore.parseDocumentUri(event.getUri()));
        }
        for (FileEvent event : dsChanged) {
            textDocumentService.handleExternalFileChanged(DocumentStore.parseDocumentUri(event.getUri()));
        }

        if (!dsChanged.isEmpty() || !dsCreated.isEmpty() || !dsDeleted.isEmpty() || !otherDeleted.isEmpty()) {
            textDocumentService.scheduleWorkspaceScan(true);
        }
    }

    private static boolean isApplicationFile(String uri) {
        return CreatorApplicationDirectorySchema.isApplicationFile(uri);
    }
}
