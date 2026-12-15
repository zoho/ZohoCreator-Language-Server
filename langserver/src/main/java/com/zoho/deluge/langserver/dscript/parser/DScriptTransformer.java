package com.zoho.deluge.langserver.dscript.parser;

import com.zoho.deluge.langserver.dscript.model.ComponentNode;
import com.zoho.deluge.langserver.dscript.model.DScriptNode;

import java.util.ArrayList;
import java.util.List;

public final class DScriptTransformer
{
	private static final int MAX_DEPTH = 50;

	private DScriptTransformer() {}

	public static List<ComponentNode> convertNodesToComponents(List<DScriptNode> nodes, List<String> ignored)
	{
		List<ComponentNode> result = new ArrayList<>();
		for (DScriptNode node : nodes)
		{
			result.add(convertNode(node, 0));
		}
		return result;
	}

	private static ComponentNode convertNode(DScriptNode node, int depth)
	{
		if (depth > MAX_DEPTH) { return null; }

		String name = node.getNameAttr() != null ? node.getNameAttr() : "";
		ComponentNode comp = new ComponentNode(node.getTagName(), name);

		for (DScriptNode child : node.getChildren())
		{
			comp.addChild(convertNode(child, depth + 1));
		}

		return comp;
	}
}
