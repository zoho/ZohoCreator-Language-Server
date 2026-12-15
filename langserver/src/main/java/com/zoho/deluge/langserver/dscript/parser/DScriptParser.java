package com.zoho.deluge.langserver.dscript.parser;

import com.zoho.deluge.langserver.dscript.exception.DScriptParseException;
import com.zoho.deluge.langserver.dscript.model.DScriptNode;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class DScriptParser
{
	private static final int MAX_INPUT_LENGTH = 200_000;
	private static final int MAX_DEPTH = 100;

	private static final Set<String> TRIGGER_ATTRS = Set.of(
			"onClick", "onDblClick", "onDoubleClick", "onChange", "onSubmit", "onTabChange", "onLoad");

	private final String input;
	private int pos = 0;
	private int line = 1;
	private int col = 0;

	public DScriptParser(String input)
	{
		Objects.requireNonNull(input, "DScript input must not be null");

		input = input.replace("\r\n", "\n").replace("\r", "\n");
		if (input.length() > MAX_INPUT_LENGTH)
		{
			throw new DScriptParseException("DScript file too large (max " + MAX_INPUT_LENGTH + " characters)");
		}
		this.input = input;
	}

	public List<DScriptNode> parse()
	{
		List<DScriptNode> roots = new ArrayList<>();
		Deque<DScriptNode> stack = new ArrayDeque<>();

		while (pos < input.length())
		{

			while (pos < input.length() && input.charAt(pos) != '<')
			{
				advance();
			}
			if (pos >= input.length()) { break; }

			int tagLine = line;
			int tagCol  = col;
			advance();

			if (pos >= input.length()) { break; }

			char first = input.charAt(pos);

			if (first == '\\')
			{

				throw new DScriptParseException("Line " + tagLine + ": '<\\' is not a valid tag start;"
						+ " write '</Tag>' without the backslash");
			}

			if (first == '/')
			{

				advance();
				skipWhitespace();
				readName();
				skipToChar('>');
				if (pos < input.length()) { advance(); }

				if (!stack.isEmpty())
				{
					DScriptNode closed = stack.pop();
					if (!stack.isEmpty()) { stack.peek().addChild(closed); }
					else { roots.add(closed); }
				}
			}
			else if (first == '!')
			{

				advance();
				if (pos < input.length() && input.charAt(pos) == '-')
				{
					advance();
					if (pos < input.length() && input.charAt(pos) == '-')
					{
						advance();
						skipHtmlComment();
					}
				}
			}
			else if (Character.isLetter(first))
			{

				String tagName = readName();
				skipWhitespace();

				String nameAttr  = null;
				String rawData   = null;
				String rawStyle  = null;
				boolean selfClosing = false;
				Map<String, String> capturedHandlers = new HashMap<>();

				outer:
				while (pos < input.length())
				{
					skipWhitespace();
					if (pos >= input.length()) { break; }

					char c = input.charAt(pos);

					if (c == '>')
					{
						advance();
						break;
					}
					if (c == '/')
					{
						advance();
						if (pos < input.length() && input.charAt(pos) == '>')
						{
							advance();
							selfClosing = true;
						}
						break;
					}
					if (Character.isLetter(c))
					{
						String attrName = readName();
						skipWhitespace();

						if (pos < input.length() && input.charAt(pos) == '=')
						{
							advance();
							skipWhitespace();

							if (pos >= input.length()) { break outer; }

							char v = input.charAt(pos);
							if (v == '"')
							{
								String val = readDoubleQuotedString();
								if ("name".equals(attrName)) { nameAttr = val; }
							}
							else if (v == '{')
							{
								advance();
								if (pos < input.length() && input.charAt(pos) == '{')
								{

									advance();
									String raw = readObjectContent();
									if ("data".equals(attrName))             { rawData  = raw; }
									else if ("style".equals(attrName))       { rawStyle = raw; }
									else if (TRIGGER_ATTRS.contains(attrName)) { capturedHandlers.put(attrName, raw); }
								}
								else
								{

									if (TRIGGER_ATTRS.contains(attrName))
									{
										capturedHandlers.put(attrName, readExpressionContent());
									}
									else
									{
										skipExpressionContent();
									}
								}
							}
							else if (v == '<')
							{

								advance();
								if (TRIGGER_ATTRS.contains(attrName))
								{
									String fileRef = readFileRef();
									if (fileRef != null)
									{
										capturedHandlers.put(attrName + ":file", fileRef);
									}
								}
								else
								{
									skipToChar('>');
									if (pos < input.length()) { advance(); }
								}
							}
						}

					}
					else
					{
						advance();
					}
				}

				if (stack.size() >= MAX_DEPTH)
				{
					throw new DScriptParseException("Nesting depth exceeded at line " + tagLine);
				}

				DScriptNode node = new DScriptNode(tagName, nameAttr, rawData, rawStyle, selfClosing, tagLine, tagCol);
				capturedHandlers.forEach(node::addHandler);

				if (selfClosing)
				{
					if (!stack.isEmpty()) { stack.peek().addChild(node); }
					else { roots.add(node); }
				}
				else
				{
					stack.push(node);
				}
			}

		}

		while (!stack.isEmpty())
		{
			DScriptNode unclosed = stack.pop();
			if (!stack.isEmpty()) { stack.peek().addChild(unclosed); }
			else { roots.add(unclosed); }
		}

		return roots;
	}

	private String readDoubleQuotedString()
	{
		advance();
		StringBuilder sb = new StringBuilder();
		while (pos < input.length() && input.charAt(pos) != '"')
		{
			if (input.charAt(pos) == '\\')
			{
				advance();
				if (pos < input.length()) { sb.append(input.charAt(pos)); advance(); }
				continue;
			}
			sb.append(input.charAt(pos));
			advance();
		}
		if (pos < input.length()) { advance(); }
		return sb.toString();
	}

	private String readObjectContent()
	{
		StringBuilder sb = new StringBuilder();
		int depth = 0;
		boolean inString = false;
		char stringChar = 0;

		while (pos < input.length())
		{
			char c = input.charAt(pos);

			if (inString)
			{
				if (c == '\\')
				{
					sb.append(c);
					advance();
					if (pos < input.length()) { sb.append(input.charAt(pos)); advance(); }
					continue;
				}
				if (c == stringChar) { inString = false; }
				sb.append(c);
				advance();
			}
			else if (c == '"' || c == '\'' || c == '`')
			{
				inString   = true;
				stringChar = c;
				sb.append(c);
				advance();
			}
			else if (c == '{')
			{
				depth++;
				sb.append(c);
				advance();
			}
			else if (c == '}')
			{
				if (depth > 0)
				{
					depth--;
					sb.append(c);
					advance();
				}
				else
				{

					advance();
					if (pos < input.length() && input.charAt(pos) == '}')
					{
						advance();
					}
					break;
				}
			}
			else
			{
				sb.append(c);
				advance();
			}
		}

		return sb.toString().trim();
	}

	private void skipExpressionContent()
	{
		readExpressionContent();
	}

	private String readExpressionContent()
	{
		StringBuilder sb = new StringBuilder();
		int depth = 1;
		boolean inString = false;
		char stringChar = 0;

		while (pos < input.length() && depth > 0)
		{
			char c = input.charAt(pos);

			if (inString)
			{
				if (c == '\\')
				{
					sb.append(c);
					advance();
					if (pos < input.length()) { sb.append(input.charAt(pos)); advance(); }
					continue;
				}
				if (c == stringChar) { inString = false; }
				sb.append(c);
			}
			else if (c == '"' || c == '\'' || c == '`')
			{
				inString   = true;
				stringChar = c;
				sb.append(c);
			}
			else if (c == '{')
			{
				depth++;
				sb.append(c);
			}
			else if (c == '}')
			{
				depth--;
				if (depth > 0) { sb.append(c); }
			}
			else
			{
				sb.append(c);
			}

			advance();
		}
		return sb.toString().trim();
	}

	private String readFileRef()
	{
		skipWhitespace();
		String kw = readName();
		if (!"file".equals(kw))
		{
			skipToChar('>');
			if (pos < input.length()) { advance(); }
			return null;
		}
		skipWhitespace();
		String attr = readName();
		if (!"name".equals(attr))
		{
			skipToChar('>');
			if (pos < input.length()) { advance(); }
			return null;
		}
		if (pos < input.length() && input.charAt(pos) == ':') { advance(); }
		skipWhitespace();
		StringBuilder sb = new StringBuilder();
		while (pos < input.length())
		{
			char c = input.charAt(pos);
			if (Character.isWhitespace(c) || c == '/' || c == '>') { break; }
			sb.append(c);
			advance();
		}
		skipToChar('>');
		if (pos < input.length()) { advance(); }
		return sb.length() > 0 ? sb.toString() : null;
	}

	private String readName()
	{
		StringBuilder sb = new StringBuilder();
		while (pos < input.length() && (Character.isLetterOrDigit(input.charAt(pos)) || input.charAt(pos) == '_'))
		{
			sb.append(input.charAt(pos));
			advance();
		}
		return sb.toString();
	}

	private void skipWhitespace()
	{
		while (pos < input.length() && Character.isWhitespace(input.charAt(pos))) { advance(); }
	}

	private void skipToChar(char target)
	{
		while (pos < input.length() && input.charAt(pos) != target) { advance(); }
	}

	private void skipHtmlComment()
	{
		while (pos + 2 < input.length())
		{
			if (input.charAt(pos) == '-' && input.charAt(pos + 1) == '-' && input.charAt(pos + 2) == '>')
			{
				advance(); advance(); advance();
				return;
			}
			advance();
		}

		while (pos < input.length()) { advance(); }
	}

	private void advance()
	{
		if (pos < input.length())
		{
			char c = input.charAt(pos);
			if (c == '\n') { line++; col = 0; } else { col++; }
			pos++;
		}
	}
}
