package com.zoho.deluge.extension;

import com.zoho.deluge.langserver.CompositeLanguageClient;
import com.zoho.deluge.langserver.DelugeLanguageServer;
import com.zoho.deluge.langserver.v1.compiler.DelugeFunction;
import com.zoho.deluge.mcp.CreatorMCPServer;
import com.zoho.deluge.mcp.MCPLanguageClient;
import org.eclipse.lsp4j.jsonrpc.Launcher;
import org.eclipse.lsp4j.launch.LSPLauncher;
import org.eclipse.lsp4j.services.LanguageClient;

import java.io.*;
import java.util.logging.Logger;

public class DelugeLanguageMergedLauncher {

    private static final Logger LOGGER = Logger.getLogger(DelugeLanguageMergedLauncher.class.getName());

    public static void main(String[] args) throws IOException {

        final InputStream rawStdin = System.in;
        final OutputStream rawStdout = System.out;

        System.setOut(new PrintStream(System.err, true));

        DelugeFunction.loadDelugeFunctions();

        PerThreadBufferedOutputStream sharedOut = new PerThreadBufferedOutputStream(rawStdout);

        DelugeLanguageServer server = new DelugeLanguageServer(ExtensionClient.getInstance());

        MCPLanguageClient mcpLangClient = new MCPLanguageClient();

        PipedOutputStream lspPipeOut = new PipedOutputStream();
        PipedInputStream lspPipeIn = new PipedInputStream(lspPipeOut, 65536);

        Launcher<LanguageClient> lspLauncher = LSPLauncher.createServerLauncher(server, lspPipeIn, sharedOut);

        server.connect(new CompositeLanguageClient(lspLauncher.getRemoteProxy(), mcpLangClient));

        CreatorMCPServer mcpServer = new CreatorMCPServer(server, mcpLangClient);

        StdioMultiplexer mux = new StdioMultiplexer(rawStdin, sharedOut, lspPipeOut, mcpServer);
        Thread muxThread = new Thread(mux, "stdio-multiplexer");
        muxThread.setDaemon(true);
        muxThread.start();

        LOGGER.info("LSP+MCP server starting on multiplexed stdio");

        lspLauncher.startListening();
    }
}
