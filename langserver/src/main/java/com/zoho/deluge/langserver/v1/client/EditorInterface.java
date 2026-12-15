package com.zoho.deluge.langserver.v1.client;

import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.v1.compiler.DelugeFunction;
import com.zoho.deluge.langserver.util.DelugeLanguageServerException;
import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.MarkupContent;

import java.io.IOException;
import java.net.URI;

public interface EditorInterface {

    void close(DelugeLanguageServerException dEx);
    String validate(String scopeId, String delugeScript, String serviceName) throws Exception;

    MarkupContent getVariableMarkUpContent(DeclaredVariable variable, String triggerContext, Token token);

    MarkupContent getMethodMarkUpContent(DelugeFunction function, Token token);

    boolean fileExists(URI uri);
    long fileSize(URI uri);
    long fileLastModified(URI uri);
    String readFileContent(URI uri) throws IOException;
}
