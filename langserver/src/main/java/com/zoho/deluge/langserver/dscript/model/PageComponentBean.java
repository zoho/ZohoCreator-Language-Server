package com.zoho.deluge.langserver.dscript.model;

import java.util.Objects;

public final class PageComponentBean
{
	private final String name;
	private final ComponentType componentType;

	public PageComponentBean(String name, ComponentType componentType)
	{
		this.name          = Objects.requireNonNull(name, "name");
		this.componentType = Objects.requireNonNull(componentType, "componentType");
	}

	public String getName()               { return name; }
	public ComponentType getComponentType() { return componentType; }

	@Override
	public String toString() { return name + "(" + componentType.getTagName() + ")"; }
}
