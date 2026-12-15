package com.zoho.deluge.langserver.util;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.zoho.deluge.langserver.WorkspaceFileScanner;
import com.zoho.deluge.langserver.document.DocumentAnalysisCache;
import com.zoho.deluge.langserver.document.DocumentStore;
import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.WorkspaceSymbolTable;
import org.antlr.v4.runtime.Token;

public class FileContentsTracker {

	private final DocumentStore documents = new DocumentStore();
	private final DocumentAnalysisCache analysis = new DocumentAnalysisCache();
	private final WorkspaceSymbolTable symbolTable = new WorkspaceSymbolTable();
	private final WorkspaceFileScanner scanner = new WorkspaceFileScanner(symbolTable);

	public DocumentStore documents() {
		return documents;
	}

	public DocumentAnalysisCache analysis() {
		return analysis;
	}

	public WorkspaceSymbolTable getSymbolTable() {
		return symbolTable;
	}

	public WorkspaceFileScanner getWorkspaceFileScanner() {
		return scanner;
	}

	public boolean isOpen(URI uri) {
		return documents.isOpen(uri);
	}

	public String getContents(URI uri) {
		return documents.getContents(uri);
	}

	public List<Token> getTokens(URI uri) {
		return analysis.getTokens(uri);
	}

	public Map<String, DeclaredVariable> getDeclaredVariables(URI uri) {
		return analysis.getDeclaredVariables(uri);
	}

	public boolean isWorkspaceLoaded() {
		return symbolTable.isLoaded();
	}

	public Map<String, Set<String>> getWorkspaceApps() {
		return symbolTable.getAppFormNames();
	}

	public Set<String> getFormNamesInApp(URI documentURI) {
		return symbolTable.getFormNamesInApp(documentURI);
	}

	public AppSymbolTable getAppSymbolTable(URI documentURI) {
		return symbolTable.getAppForDocument(documentURI);
	}
}
