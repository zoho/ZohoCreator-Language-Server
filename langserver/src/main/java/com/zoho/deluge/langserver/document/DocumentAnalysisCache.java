package com.zoho.deluge.langserver.document;

import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.Range;
import org.eclipse.lsp4j.TextDocumentContentChangeEvent;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class DocumentAnalysisCache {

	private final Map<URI, List<Token>> tokens = new ConcurrentHashMap<>();
	private final Map<URI, Map<String, DeclaredVariable>> declaredVariables = new ConcurrentHashMap<>();
	private final Map<URI, Diagnostic> semanticDiagnostics = new ConcurrentHashMap<>();

	public List<Token> getTokens(URI uri) {
		return tokens.get(uri);
	}

	public void setTokens(URI uri, List<Token> value) {
		tokens.put(uri, value);
	}

	public Map<String, DeclaredVariable> getDeclaredVariables(URI uri) {
		return declaredVariables.get(uri);
	}

	public void setDeclaredVariables(URI uri, Map<String, DeclaredVariable> value) {
		declaredVariables.put(uri, value);
	}

	public Diagnostic getSemanticDiagnostic(URI uri) {
		return semanticDiagnostics.get(uri);
	}

	public void putSemanticDiagnostic(URI uri, Diagnostic diagnostic) {
		semanticDiagnostics.put(uri, diagnostic);
	}

	public void invalidateSemanticOnEdit(URI uri, List<TextDocumentContentChangeEvent> changes) {
		Diagnostic existing = semanticDiagnostics.get(uri);
		if (existing == null) {
			return;
		}
		Range diagRange = existing.getRange();
		for (TextDocumentContentChangeEvent change : changes) {
			Range range = change.getRange();
			if (range != null
					&& range.getStart().getLine() <= diagRange.getStart().getLine()
					&& range.getEnd().getLine() >= diagRange.getEnd().getLine()) {
				semanticDiagnostics.remove(uri);
				return;
			}
		}
	}

	public void evict(URI uri) {
		tokens.remove(uri);
		declaredVariables.remove(uri);
		semanticDiagnostics.remove(uri);
	}
}
