package com.zoho.deluge.langserver.v1.util;

import java.util.List;
import java.util.regex.Pattern;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;
import org.antlr.v4.runtime.Token;

public class ProviderUtil {

    private ProviderUtil() {
        throw new IllegalStateException("Utility class");
    }

	public static final String IDENTIFIER_REGEX = "^[A-Za-z_0-9]+$";
	public static final String IDENTIFIER_DOT_REGEX =  "^[A-Za-z_0-9\\.]+[.]$";
	public static final String INCOMPLETE_IDENTIFIER_DOT_REGEX = "^[A-Za-z_0-9\\.]+[A-Za-z_0-9]$";
	public static final String IDENTIFIER_FUNCTION_CALL_DOT_REGEX ="^[A-Za-z_0-9]+(\\.[A-Za-z_0-9.]+\\(.*\\))+\\.$";
	public static final String IDENTIFIER_FUNCTION_CALL_DOT_IDENTIFIER_REGEX = "^[A-Za-z_0-9]+(\\.[A-Za-z_0-9.]+\\(.*\\))+\\.[A-Za-z_0-9]+$";

	public static final String TRIGGER_REGEX = "\\w+(\\.?[A-Za-z_0-9\\.]+(\\(.*\\)\\.)?)?(\\w+)?$";

	public static final String FUNCTION_CALL_REGEX = "^[A-Za-z_0-9.]+\\(.*\\)$";

	public static final Pattern TRIGGER_PATTERN = Pattern.compile(TRIGGER_REGEX, Pattern.MULTILINE);

	public static final List<Integer> DISABLE_TOKEN = List.of(
            DelugeV1Parser.EOL_COMMENT,
			DelugeV1Parser.DOUBLE_QOUTE_CONSTANT,
			DelugeV1Parser.SINGLE_QOUTE_CONSTANT,
			DelugeV1Parser.BLOCK_COMMENT
    );

	public static final String GLOBAL_VARIABLE_CLIENT = "globalvariables";

	public static final String ZOHO_CREATOR = "ZohoCreator";

	public static String getMarkUpContent(String content)
	{
		return "```\n" + content + "\n```";
	}

	public static int findTokenIndexAtOffset(List<Token> tokens, int offset) {
		int lo = 0, hi = tokens.size() - 1;
		int result = hi;
		while (lo <= hi) {
			int mid = (lo + hi) >>> 1;
			if (tokens.get(mid).getStopIndex() >= offset - 1) {
				result = mid;
				hi = mid - 1;
			} else {
				lo = mid + 1;
			}
		}
		return result;
	}

}
