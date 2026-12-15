package com.zoho.deluge.langserver.dscript.exception;

public class DScriptParseException extends RuntimeException
{
	private static final long serialVersionUID = 1L;

	public DScriptParseException(String message)
	{
		super(message);
	}

	public DScriptParseException(String message, Throwable cause)
	{
		super(message, cause);
	}
}
