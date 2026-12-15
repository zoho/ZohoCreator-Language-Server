package com.zoho.deluge.langserver.dscript.model;

import java.util.Objects;

public final class PageParameter
{
	private final String name;
	private final String type;

	public PageParameter(String name, String type)
	{
		this.name = Objects.requireNonNull(name, "name");
		this.type = Objects.requireNonNull(type, "type");
	}

	public String getName() { return name; }
	public String getType() { return type; }

	@Override
	public String toString() { return type + " " + name; }
}
