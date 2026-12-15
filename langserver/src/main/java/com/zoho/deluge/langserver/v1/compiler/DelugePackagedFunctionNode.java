package com.zoho.deluge.langserver.v1.compiler;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.eclipse.lsp4j.CompletionItem;
import org.eclipse.lsp4j.CompletionItemKind;
import org.json.JSONException;
import org.json.JSONObject;

public class DelugePackagedFunctionNode {

	String name;
	CompletionItem completionItem;
	DelugeFunction delugeFunction;
	TreeMap<String,DelugePackagedFunctionNode> packagedFunctionNodeMap = new TreeMap<>();

	public String getName() {
		return name;
	}
	public void setName(String name) {
		this.name = name;
	}
	public CompletionItem getCompletionItem() {
		return completionItem;
	}
	public void setCompletionItem(CompletionItem completionItem) {
		this.completionItem = completionItem;
	}
	public DelugeFunction getDelugeFunction() {
		return delugeFunction;
	}
	public void setDelugeFunction(DelugeFunction delugeFunction) {
		this.delugeFunction = delugeFunction;
	}

	public void addPackageFunctionNode(String packageName,JSONObject packageFunctionJSON) throws JSONException
	{
		if(packageFunctionJSON.has(DelugeFunction.FUNCTION_NAME))
		{
			this.setDelugeFunction(DelugeFunction.getDelugeFunction(packageFunctionJSON, packageName, this.completionItem));
		}
		else
		{
			Iterator<String> packageFuntionIterator= packageFunctionJSON.keys();
			while (packageFuntionIterator.hasNext())
			{
				String subPackageName = packageFuntionIterator.next();
				DelugePackagedFunctionNode packageFunctionNode = new DelugePackagedFunctionNode();
				CompletionItem packageCompletionItem = new CompletionItem(subPackageName);
				packageCompletionItem.setKind(CompletionItemKind.Constant);
				packageFunctionNode.setName(subPackageName);
				packageFunctionNode.setCompletionItem(packageCompletionItem);
				packageFunctionNode.addPackageFunctionNode(subPackageName,packageFunctionJSON.getJSONObject(subPackageName));
				this.packagedFunctionNodeMap.put(subPackageName, packageFunctionNode);
			}
		}

	}

	public DelugePackagedFunctionNode getPackageFunctionNode(String packageName)
	{
		if(this.packagedFunctionNodeMap.containsKey(packageName))
		{
			return packagedFunctionNodeMap.get(packageName);
		}
		return null;
	}

	public List<CompletionItem>  getCompletionItems()
	{
		List<CompletionItem> completionItems = new ArrayList<>();
		if(!packagedFunctionNodeMap.isEmpty())
		{
			packagedFunctionNodeMap.values().forEach((DelugePackagedFunctionNode packageNode) ->
				completionItems.add(packageNode.getCompletionItem())
	        );
		}
		else
		{
			completionItems.add(getCompletionItem());
		}
		return completionItems;
	}

	public List<CompletionItem>  getCompletionItems(String incompleteIdentifier)
	{
		List<CompletionItem> completionItems = new ArrayList<>();
		if(!packagedFunctionNodeMap.isEmpty())
		{
			Map<String,DelugePackagedFunctionNode> matchedPackageFunctionNodeMap = packagedFunctionNodeMap.subMap(incompleteIdentifier, incompleteIdentifier+Character.MAX_VALUE);
			matchedPackageFunctionNodeMap.values().forEach((DelugePackagedFunctionNode packageNode) ->
				completionItems.add(packageNode.getCompletionItem())
	        );
		}
		else
		{
			completionItems.add(getCompletionItem());
		}
		return completionItems;
	}

}
