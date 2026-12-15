package com.zoho.deluge.langserver.dscript.lsp;

public class DScriptDiagnostic
{
	public enum Severity { ERROR, WARNING, INFO }

	private final String message;
	private final Severity severity;
	private final int line;
	private final int column;

	public DScriptDiagnostic(Severity severity, String message, int line, int column)
	{
		this.severity = severity;
		this.message = message;
		this.line = line;
		this.column = column;
	}

	public String getMessage() { return message; }
	public Severity getSeverity() { return severity; }
	public int getLine() { return line; }
	public int getColumn() { return column; }

	@Override
	public String toString()
	{
		return severity + " [" + line + ":" + column + "] " + message;
	}
}
