package com.zoho.deluge.langserver.v1.provider;

import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;
import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.DeclarationParams;
import org.eclipse.lsp4j.Location;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.util.FileContentsTracker;
import com.zoho.deluge.langserver.v1.provider.script.ScriptAnalysis;
import com.zoho.deluge.langserver.v1.provider.script.ScriptBlock;
import com.zoho.deluge.langserver.v1.util.ProviderUtil;

public class DeclarationProvider {

    private DeclarationProvider() {
        throw new IllegalStateException("Utility class");
    }

	private static final Logger LOGGER = Logger.getLogger(DeclarationProvider.class.getName());

	public static List<Location> provideDeclaration(ScriptAnalysis analysis, URI fileURI, DeclarationParams declarationParam, String client)
	{
		List<Location> locationlist = new ArrayList<>();
		try
		{
			ScriptBlock block = analysis.block();
			Position local = block.toLocal(declarationParam.getPosition());
			if (local == null)
			{
				return locationlist;
			}
			if(client!=null && client.equals(ProviderUtil.GLOBAL_VARIABLE_CLIENT))
			{
                handleGlobalVariableDelcarationLocation(analysis, local, fileURI, locationlist);
            }
			else
			{
				List<Token> tokens = analysis.tokens();
				int idx = analysis.tokenIndexUnder(local);
				if (idx >= 0) {
					Token token = tokens.get(idx);
					boolean isAfterDot = idx > 0
					    && tokens.get(idx - 1).getType() == DelugeV1Parser.DOT_SYMBOL;
					boolean isDisabled = ProviderUtil.DISABLE_TOKEN.contains(token.getType());
					DeclaredVariable variable = isAfterDot || isDisabled ? null : analysis.variable(token.getText());
					if (variable != null && !isPlaceholder(variable.getDeclaredRange())) {
						locationlist.add(new Location(fileURI.toString(), block.toFile(variable.getDeclaredRange())));
					}
				}
			}
		}
		catch(Exception ex)
		{
			LOGGER.log(Level.SEVERE,"Exception In Declaration Provider " + declarationParam, ex);
		}
		return locationlist;
	}

	private static boolean isPlaceholder(Range range)
	{
		return range == null || range.getStart().equals(range.getEnd());
	}

    private static void handleGlobalVariableDelcarationLocation(ScriptAnalysis analysis, Position local, URI fileURI, List<Location> locationlist) {
        for(var entry : analysis.declaredVariables().entrySet()) {
            DeclaredVariable declaredVariable = entry.getValue();
            if(declaredVariable.getDeclaredRange().getStart().getLine() == local.getLine())
            {
                locationlist.add(new Location(fileURI.toString(), analysis.block().toFile(declaredVariable.getDeclaredRange())));
                break;
            }
        }
    }

    public static List<Location> providePageDsDeclaration(FileContentsTracker fileContentTracker,
                                                           DeclarationParams params, URI fileURI) {
        try {
            String content = fileContentTracker.getContents(fileURI);
            if (content == null) {
                return Collections.emptyList();
            }
            int line      = params.getPosition().getLine();
            int character = params.getPosition().getCharacter();
            String[] lines = content.split("\n", -1);
            if (line >= lines.length) {
                return Collections.emptyList();
            }
            Pattern fileRef = Pattern.compile("<file\\s+name:([^\\s/>]+)\\s*/>");
            Matcher m = fileRef.matcher(lines[line]);
            while (m.find()) {
                if (character >= m.start() && character <= m.end()) {
                    String fileName = m.group(1);
                    Path pageFile = Paths.get(fileURI);
                    Path pagesDir = pageFile.getParent();
                    if (pagesDir == null) {
                        break;
                    }
                    String pageName = pageFile.getFileName().toString();
                    if (pageName.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION)) {
                        pageName = pageName.substring(0, pageName.length() - 3);
                    }
                    Path componentFile = pagesDir.resolve(pageName).resolve(fileName);
                    if (Files.exists(componentFile)) {
                        Range start = new Range(new Position(0, 0), new Position(0, 0));
                        return Collections.singletonList(new Location(componentFile.toUri().toString(), start));
                    }
                    break;
                }
            }
        } catch (Exception ex) {
            LOGGER.log(Level.SEVERE, "Error in providePageDsDeclaration", ex);
        }
        return Collections.emptyList();
    }

}
