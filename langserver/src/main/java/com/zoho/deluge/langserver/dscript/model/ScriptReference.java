package com.zoho.deluge.langserver.dscript.model;

import java.util.Objects;

public final class ScriptReference
{
	private final String tagName;
	private final String elementName;
	private final String trigger;
	private final String fileName;
	private final int line;
	private final int column;

	public ScriptReference(String tagName, String elementName, String trigger, String fileName, int line, int column)
	{
		this.tagName     = Objects.requireNonNull(tagName, "tagName");
		this.elementName = elementName;
		this.trigger     = Objects.requireNonNull(trigger, "trigger");
		this.fileName    = Objects.requireNonNull(fileName, "fileName");
		this.line        = line;
		this.column      = column;
	}

	public String getTagName()     { return tagName; }
	public String getElementName() { return elementName; }
	public String getTrigger()     { return trigger; }
	public String getFileName()    { return fileName; }
	public int getLine()           { return line; }
	public int getColumn()         { return column; }

	@Override
	public String toString() { return trigger + " -> " + fileName; }
}
