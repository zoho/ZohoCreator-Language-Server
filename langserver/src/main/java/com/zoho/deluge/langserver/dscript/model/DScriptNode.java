package com.zoho.deluge.langserver.dscript.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class DScriptNode
{
	private final String tagName;
	private final String nameAttr;
	private final String rawData;
	private final String rawStyle;
	private final boolean selfClosing;
	private final List<DScriptNode> children = new ArrayList<>();
	private final Map<String, String> handlers = new HashMap<>();
	private final int line;
	private final int column;

	public DScriptNode(String tagName, String nameAttr, String rawData, String rawStyle,
					   boolean selfClosing, int line, int column)
	{
		this.tagName = Objects.requireNonNull(tagName, "tagName");
		this.nameAttr = nameAttr;
		this.rawData = rawData;
		this.rawStyle = rawStyle;
		this.selfClosing = selfClosing;
		this.line = line;
		this.column = column;
	}

	public String getTagName()    { return tagName; }
	public String getNameAttr()   { return nameAttr; }
	public String getRawData()    { return rawData; }
	public String getRawStyle()   { return rawStyle; }
	public boolean isSelfClosing(){ return selfClosing; }
	public List<DScriptNode> getChildren() { return children; }
	public void addChild(DScriptNode child) { if (child != null) { children.add(child); } }
	public void addHandler(String trigger, String rawContent) { handlers.put(trigger, rawContent); }
	public Map<String, String> getHandlers() { return Collections.unmodifiableMap(handlers); }
	public int getLine()   { return line; }
	public int getColumn() { return column; }
}
