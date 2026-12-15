package com.zoho.deluge.langserver.document;

import com.zoho.deluge.langserver.util.ContentSource;
import com.zoho.deluge.langserver.util.DelugeLanguageServerException;
import com.zoho.deluge.langserver.util.DelugeLanguageServerException.RPC_ERROR;
import com.zoho.deluge.langserver.util.IOReader;
import org.eclipse.lsp4j.DidChangeTextDocumentParams;
import org.eclipse.lsp4j.DidOpenTextDocumentParams;
import org.eclipse.lsp4j.Range;
import org.eclipse.lsp4j.TextDocumentContentChangeEvent;

import java.net.URI;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class DocumentStore {

	private static final long CHARACTER_LIMIT = 50_000_000;

	private final Map<URI, String> openFiles = new ConcurrentHashMap<>();

	public static URI parseDocumentUri(String url) {
		int queryIdx = url.indexOf('?');
		return canonical(URI.create(queryIdx > 0 ? url.substring(0, queryIdx) : url));
	}

	public static URI canonical(URI uri) {
		if (uri == null || !"file".equalsIgnoreCase(uri.getScheme())) {
			return uri;
		}
		try {
			return java.nio.file.Path.of(uri).toAbsolutePath().normalize().toUri();
		} catch (IllegalArgumentException | java.nio.file.FileSystemNotFoundException | SecurityException e) {
			return uri;
		}
	}

	public void open(DidOpenTextDocumentParams params) throws DelugeLanguageServerException {
		URI uri = parseDocumentUri(params.getTextDocument().getUri());
		if (params.getTextDocument().getText().length() > CHARACTER_LIMIT) {
			throw new DelugeLanguageServerException(RPC_ERROR.CHARACTER_LIMIT);
		}
		openFiles.put(uri, params.getTextDocument().getText());
	}

	public void change(DidChangeTextDocumentParams params) throws DelugeLanguageServerException {
		URI uri = parseDocumentUri(params.getTextDocument().getUri());
		String text = openFiles.get(uri);
		for (TextDocumentContentChangeEvent change : params.getContentChanges()) {
			Range range = change.getRange();
			if (range == null) {
				text = change.getText();
			} else {
				int offsetStart = TextPositions.getOffset(text, range.getStart());
				int offsetEnd = TextPositions.getOffset(text, range.getEnd());
				String newText = change.getText();

				int newLength = offsetStart + newText.length() + (text.length() - offsetEnd);
				StringBuilder builder = new StringBuilder(newLength);
				builder.append(text, 0, offsetStart);
				builder.append(newText);

				builder.append(text, offsetEnd, text.length());
				text = builder.toString();
			}
		}
		if (text.length() > CHARACTER_LIMIT) {
			throw new DelugeLanguageServerException(RPC_ERROR.FILE_LIMIT);
		}
		openFiles.put(uri, text);
	}

	public void close(URI uri) {
		openFiles.remove(uri);
	}

	public boolean isOpen(URI uri) {
		return openFiles.containsKey(uri);
	}

	public Set<URI> getOpenURIs() {
		return Collections.unmodifiableSet(openFiles.keySet());
	}

	public String getContents(URI uri) {
		return openFiles.get(uri);
	}

	public String readContents(URI uri, IOReader reader) {
		return readContents(uri, ContentSource.EDITOR_THEN_DISK, reader);
	}

	public String readContents(URI uri, ContentSource source, IOReader reader) {
		String tracked = source == ContentSource.DISK_ONLY ? null : openFiles.get(uri);
		if (tracked != null) {
			return tracked;
		}
		try {
			return reader.read(uri);
		} catch (Exception e) {
			return null;
		}
	}

	public String readFileContents(java.io.File file, ContentSource source) {
		if (file == null) {
			return null;
		}
		if (source != ContentSource.DISK_ONLY) {
			String open = openFiles.get(canonical(file.toURI()));
			if (open != null) {
				return open;
			}
		}
		try {
			return java.nio.file.Files.readString(file.toPath(), java.nio.charset.StandardCharsets.UTF_8);
		} catch (Exception e) {
			return null;
		}
	}
}
