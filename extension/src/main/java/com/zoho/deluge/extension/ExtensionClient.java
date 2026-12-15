package com.zoho.deluge.extension;

import com.zoho.deluge.langserver.v1.client.EditorInterface;
import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.v1.compiler.DelugeFunction;
import com.zoho.deluge.langserver.v1.compiler.DelugeFunctionArg;
import com.zoho.deluge.langserver.util.DelugeLanguageServerException;
import com.zoho.deluge.langserver.v1.util.ProviderUtil;
import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.MarkupContent;
import org.eclipse.lsp4j.MarkupKind;
import org.json.JSONObject;

import com.zoho.deluge.mcp.CreatorMCPServer;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ExtensionClient implements EditorInterface {

    private static final Logger LOGGER = Logger.getLogger(ExtensionClient.class.getName());

    private ExtensionClient()
    {

    }
    public static EditorInterface getInstance() {
        return new ExtensionClient();
    }

    public static void startMCPTCPServer(CreatorMCPServer mcpServer, int port) {
        Thread serverThread = new Thread(() -> {
            try (ServerSocket serverSocket = new ServerSocket(port)) {
                LOGGER.log(Level.INFO, "MCP TCP server listening on port {0}", port);
                while (mcpServer.isRunning()) {
                    try {
                        Socket socket = serverSocket.accept();
                        LOGGER.log(Level.INFO, "MCP client connected from {0}", socket.getRemoteSocketAddress());
                        new Thread(() -> {
                            try (BufferedReader reader = new BufferedReader(
                                         new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                                 OutputStream out = new BufferedOutputStream(socket.getOutputStream())) {
                                mcpServer.runLoop(reader, out);
                            } catch (IOException e) {
                                LOGGER.log(Level.WARNING, "MCP client disconnected: {0}", e.getMessage());
                            }
                        }, "mcp-client-handler").start();
                    } catch (IOException e) {
                        if (mcpServer.isRunning()) {
                            LOGGER.log(Level.WARNING, "MCP accept error", e);
                        }
                    }
                }
            } catch (IOException e) {
                LOGGER.log(Level.SEVERE, "MCP TCP server failed to bind on port " + port, e);
            }
        }, "mcp-tcp-server");
        serverThread.setDaemon(true);
        serverThread.start();
    }

    @Override
    public void close(DelugeLanguageServerException dEx) {
        System.exit(0);
    }

    @Override
    public String validate(String scopeId, String delugeScript, String serviceName) throws Exception {
        return new JSONObject().toString();
    }

    @Override
    public MarkupContent getVariableMarkUpContent(DeclaredVariable variable, String triggerContext, Token token) {
        return 	 new MarkupContent(MarkupKind.MARKDOWN, ProviderUtil.getMarkUpContent(variable.getDatatype()+"  "+triggerContext));
    }

    @Override
    public MarkupContent getMethodMarkUpContent(DelugeFunction function, Token token) {
        StringBuilder markUpStringBuilder = new StringBuilder(function.getFunctionName() + "\nReturns:" + function.getReturnType() + "\n\n");

        if(!function.getArguments().isEmpty())
        {
            markUpStringBuilder.append("Params:\n");
            for (DelugeFunctionArg argument : function.getArguments()) {
                markUpStringBuilder.append(argument.getDataType()).append("  ").append(argument.getName());
                if (Boolean.FALSE.equals(argument.getMandatory())) {
                    markUpStringBuilder.append("(Optional)");
                }
                markUpStringBuilder.append("\n");
            }
            markUpStringBuilder.append("\n");
        }
        if(function.getFunctionExample()!=null)
        {
            markUpStringBuilder.append("Example:\n").append(function.getFunctionExample());
        }
        return new MarkupContent(MarkupKind.MARKDOWN,ProviderUtil.getMarkUpContent(markUpStringBuilder.toString()));
    }

    @Override
    public boolean fileExists(URI uri) {
        return new File(uri).isFile();
    }

    @Override
    public long fileSize(URI uri) {
        return new File(uri).length();
    }

    @Override
    public long fileLastModified(URI uri) {
        return new File(uri).lastModified();
    }

    @Override
    public String readFileContent(URI uri) throws IOException {
        return Files.readString(Paths.get(uri), StandardCharsets.UTF_8);
    }
}
