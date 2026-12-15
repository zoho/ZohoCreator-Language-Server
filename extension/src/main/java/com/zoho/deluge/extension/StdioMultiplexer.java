package com.zoho.deluge.extension;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.zoho.deluge.mcp.CreatorMCPServer;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;

public class StdioMultiplexer implements Runnable {

    private static final Logger LOGGER = Logger.getLogger(StdioMultiplexer.class.getName());
    private static final Gson GSON = new Gson();

    private final InputStream source;
    private final OutputStream sharedOutput;
    private final OutputStream lspSink;
    private final CreatorMCPServer mcpServer;

    public StdioMultiplexer(InputStream source, OutputStream sharedOutput,
                            OutputStream lspSink, CreatorMCPServer mcpServer) {
        this.source = source;
        this.sharedOutput = sharedOutput;
        this.lspSink = lspSink;
        this.mcpServer = mcpServer;
    }

    @Override
    public void run() {
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(source))) {
            while (true) {
                int contentLength = readHeaders(dis);
                if (contentLength < 0) {
                    LOGGER.info("StdioMultiplexer: EOF on stdin");
                    break;
                }

                byte[] body = new byte[contentLength];
                dis.readFully(body);
                String json = new String(body, StandardCharsets.UTF_8);

                if (isMcpMessage(json)) {
                    LOGGER.fine("StdioMultiplexer → MCP");
                    dispatchToMcp(json);
                } else {
                    LOGGER.fine("StdioMultiplexer → LSP");
                    forwardToLsp(body);
                }
            }
        } catch (EOFException e) {
            LOGGER.info("StdioMultiplexer: stdin closed (EOF)");
        } catch (IOException e) {
            LOGGER.log(Level.INFO, "StdioMultiplexer: stdin closed: {0}", e.getMessage());
        }
    }

    private int readHeaders(DataInputStream dis) throws IOException {
        int contentLength = -1;
        StringBuilder line = new StringBuilder();
        int prev = -1;

        while (true) {
            int b = dis.read();
            if (b == -1) {
                return -1;
            }

            if (b == '\n' && prev == '\r') {
                String header = line.toString().trim();
                if (header.isEmpty()) {

                    return contentLength;
                }
                if (header.toLowerCase().startsWith("content-length:")) {
                    try {
                        contentLength = Integer.parseInt(header.substring(15).trim());
                    } catch (NumberFormatException ignore) {}
                }
                line = new StringBuilder();
            } else if (b != '\r') {
                line.append((char) b);
            }
            prev = b;
        }
    }

    private void forwardToLsp(byte[] body) throws IOException {
        byte[] header = ("Content-Length: " + body.length + "\r\n\r\n")
                .getBytes(StandardCharsets.UTF_8);
        synchronized (lspSink) {
            lspSink.write(header);
            lspSink.write(body);
            lspSink.flush();
        }
    }

    private void dispatchToMcp(String json) {
        try {
            String response = mcpServer.handleMessage(json);
            if (response != null) {
                byte[] body = response.getBytes(StandardCharsets.UTF_8);
                byte[] header = ("Content-Length: " + body.length + "\r\n\r\n")
                        .getBytes(StandardCharsets.UTF_8);
                sharedOutput.write(header);
                sharedOutput.write(body);
                sharedOutput.flush();
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "MCP dispatch error", e);
        }
    }

    static boolean isMcpMessage(String json) {

        if (json.contains("\"tools/") || json.contains("\"resources/")
                || json.contains("\"prompts/")) {
            return true;
        }

        if (json.contains("\"ping\"")) {
            return true;
        }

        if (json.contains("\"initialize\"") && json.contains("\"protocolVersion\"")) {
            try {
                JsonObject msg = GSON.fromJson(json, JsonObject.class);
                String method = msg.has("method") ? msg.get("method").getAsString() : "";
                if ("initialize".equals(method) && msg.has("params")) {
                    return msg.getAsJsonObject("params").has("protocolVersion");
                }
            } catch (Exception ignore) {}
        }
        return false;
    }
}
