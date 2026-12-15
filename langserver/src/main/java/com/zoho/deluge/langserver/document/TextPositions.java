package com.zoho.deluge.langserver.document;

import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;

public final class TextPositions {

	private TextPositions() { }

	public static int getOffset(String string, Position position) {
		if (string == null) {
			return -1;
		}
		int line = position.getLine();
		int character = position.getCharacter();

		if (line == 0) {
			return Math.min(character, string.length());
		}

		int currentLine = 0;
		int idx = 0;
		int length = string.length();

		while (currentLine < line && idx < length) {
			char c = string.charAt(idx);
			idx++;
			if (c == '\n') {
				currentLine++;
			} else if (c == '\r') {
				currentLine++;

				if (idx < length && string.charAt(idx) == '\n') {
					idx++;
				}
			}
		}

		if (currentLine != line) {
			return -1;
		}

		return idx + character;
	}

	public static Range shift(Range range, int startLine, int startCol) {
		return new Range(shift(range.getStart(), startLine, startCol), shift(range.getEnd(), startLine, startCol));
	}

	private static Position shift(Position p, int startLine, int startCol) {
		return new Position(startLine + p.getLine(), p.getLine() == 0 ? startCol + p.getCharacter() : p.getCharacter());
	}

	public static String getTriggerLine(String fileContent, Position triggerPosition) {
		if (fileContent == null) {
			return "";
		}
		int targetLine = triggerPosition.getLine();
		int lineStart = 0;
		int currentLine = 0;
		int length = fileContent.length();

		while (currentLine < targetLine && lineStart < length) {
			char c = fileContent.charAt(lineStart);
			lineStart++;
			if (c == '\n') {
				currentLine++;
			} else if (c == '\r') {
				currentLine++;
				if (lineStart < length && fileContent.charAt(lineStart) == '\n') {
					lineStart++;
				}
			}
		}
		if (currentLine != targetLine) {
			return "";
		}
		int endIdx = Math.min(lineStart + triggerPosition.getCharacter(), length);
		return fileContent.substring(lineStart, endIdx);
	}
}
