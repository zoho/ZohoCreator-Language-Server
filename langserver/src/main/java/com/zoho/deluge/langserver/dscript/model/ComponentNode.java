package com.zoho.deluge.langserver.dscript.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class ComponentNode
{
	private final String type;
	private final String name;
	private final List<ComponentNode> children = new ArrayList<>();

	public ComponentNode(String type, String name)
	{
		this.type = Objects.requireNonNull(type, "type");
		this.name = name;
	}

	public String getType() { return type; }
	public String getName() { return name; }
	public List<ComponentNode> getChildren() { return children; }
	public void addChild(ComponentNode child) { if (child != null) { children.add(child); } }

	@Override
	public String toString()
	{
		return "ComponentNode{type='" + type + "', name='" + name + "', children=" + children.size() + '}';
	}
}
