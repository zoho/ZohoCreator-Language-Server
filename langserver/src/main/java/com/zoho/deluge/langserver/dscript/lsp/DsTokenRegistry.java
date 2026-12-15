package com.zoho.deluge.langserver.dscript.lsp;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class DsTokenRegistry
{
	private static final Logger LOGGER = Logger.getLogger(DsTokenRegistry.class.getName());
	private static final String TOKEN_FILE = "/ds-token-library.json";

	private static final Set<String> VALID_TOKENS = loadTokens();

	private DsTokenRegistry() {}

	public static boolean isValidToken(String tokenName)
	{
		return VALID_TOKENS.contains(tokenName);
	}

	public static Set<String> allTokens()
	{
		return VALID_TOKENS;
	}

	private static Set<String> loadTokens()
	{
		try (InputStream is = DsTokenRegistry.class.getResourceAsStream(TOKEN_FILE))
		{
			if (is == null)
			{
				LOGGER.warning("DS token library not found on classpath: " + TOKEN_FILE);
				return Collections.emptySet();
			}
			StringBuilder sb = new StringBuilder();
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8)))
			{
				String line;
				while ((line = reader.readLine()) != null) { sb.append(line); }
			}
			return parseTokens(new JSONObject(sb.toString()));
		}
		catch (Exception e)
		{
			LOGGER.log(Level.WARNING, "Failed to load DS token library", e);
			return Collections.emptySet();
		}
	}

	private static Set<String> parseTokens(JSONObject root)
	{
		Set<String> tokens = new HashSet<>();
		try
		{
			JSONObject platforms = root.getJSONObject("theme")
					.getJSONObject("platforms")
					.getJSONObject("web")
					.getJSONObject("themes");

			for (String themeId : platforms.keySet())
			{
				JSONObject modes = platforms.getJSONObject(themeId).getJSONObject("modes");
				for (String modeId : modes.keySet())
				{
					JSONObject categoryMap = modes.getJSONObject(modeId).getJSONObject("tokens");
					for (String category : categoryMap.keySet())
					{
						JSONArray entries = categoryMap.getJSONArray(category);
						collectCategory("--ds-" + category, entries, tokens);
					}
				}
			}
		}
		catch (Exception e)
		{
			LOGGER.log(Level.WARNING, "Error parsing DS token library structure", e);
		}
		return Collections.unmodifiableSet(tokens);
	}

	private static void collectCategory(String prefix, JSONArray entries, Set<String> out)
	{
		for (int i = 0; i < entries.length(); i++)
		{
			JSONObject entry = entries.getJSONObject(i);
			String key = entry.optString("key", null);
			if (key == null || key.isBlank()) { continue; }

			if (entry.has("tokens"))
			{

				JSONObject nested = entry.getJSONObject("tokens");
				for (String state : nested.keySet())
				{
					out.add(prefix + "-" + key + "-" + state);
				}
			}
			else
			{

				out.add(prefix + "-" + key);
			}
		}
	}
}
