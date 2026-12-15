package com.zoho.deluge.extension;

import com.zoho.deluge.langserver.DelugeLanguageServer;
import org.eclipse.lsp4j.jsonrpc.Launcher;
import org.eclipse.lsp4j.launch.LSPLauncher;
import org.eclipse.lsp4j.services.LanguageClient;

import com.zoho.deluge.langserver.v1.compiler.DelugeFunction;

public class DelugeLanguageStdioLauncher {

	public static void main(String[] args)  {
		DelugeFunction.loadDelugeFunctions();
		DelugeLanguageServer server = new DelugeLanguageServer(ExtensionClient.getInstance());
		Launcher<LanguageClient> launcher = LSPLauncher.createServerLauncher(server, System.in, System.out);
		server.connect(launcher.getRemoteProxy());
		launcher.startListening();
	}

}
