package com.zoho.deluge.langserver.v1.provider;

import com.zoho.deluge.langserver.document.TextPositions;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;

import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.CompletionItem;
import org.eclipse.lsp4j.CompletionItemKind;
import org.eclipse.lsp4j.CompletionList;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;
import org.eclipse.lsp4j.jsonrpc.messages.Either;

import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.DelugeFunction;
import com.zoho.deluge.langserver.v1.compiler.DelugePackagedFunctionNode;
import com.zoho.deluge.langserver.v1.provider.SnippetProvider.snippetCompletions;
import com.zoho.deluge.langserver.v1.provider.script.ScriptAnalysis;
import com.zoho.deluge.langserver.v1.util.ProviderUtil;

public class CompletionProvider {

    private CompletionProvider() {
        throw new IllegalStateException("Utility class");
    }

	private static final TreeMap<String,CompletionItem> SNIPPET_COMPLETION_ITEMS = new TreeMap<>();

    private static final Logger LOGGER = Logger.getLogger(CompletionProvider.class.getName());

	static
	{
		for (snippetCompletions completion : snippetCompletions.values()) {
			SNIPPET_COMPLETION_ITEMS.put(completion.getLabel(),completion.getCompletionItem());
        }
	}

	public static CompletableFuture<Either<List<CompletionItem>, CompletionList>> provideCompletion(ScriptAnalysis analysis, Position position)
	{
		List<CompletionItem> completionItems = new ArrayList<>();
		try
		{
			TreeMap<String,DeclaredVariable> declaredVariables = analysis.declaredVariables();
			Position triggerPosition = analysis.block().toLocal(position);
			String delugeScript = analysis.block().text();
			int tokenIndex = triggerPosition != null ? analysis.tokenIndexAt(triggerPosition) : -1;
            Token token = tokenIndex >= 0 ? analysis.tokens().get(tokenIndex) : null;
            if(token != null&&!ProviderUtil.DISABLE_TOKEN.contains(token.getType()))
			{
				String triggerLine = TextPositions.getTriggerLine(delugeScript, triggerPosition);
				AppSymbolCompletion.addCriteriaFields(analysis, analysis.offset(triggerPosition), completionItems);
				AppSymbolCompletion.addClientTaskFields(analysis, analysis.offset(triggerPosition), completionItems);
				String triggerContext = "";
				if(triggerLine.trim().matches(ProviderUtil.IDENTIFIER_REGEX))
				{
					 completionItems.addAll(SNIPPET_COMPLETION_ITEMS.subMap(triggerContext, triggerContext+Character.MAX_VALUE).values());
				}
				Matcher matcher = ProviderUtil.TRIGGER_PATTERN.matcher(triggerLine);
				if(matcher.find())
				{
					triggerContext = matcher.group();
				}
				if(triggerContext.matches(ProviderUtil.IDENTIFIER_REGEX))
				{
					Map<String,DeclaredVariable> matchedDeclaredVariable= declaredVariables.subMap(triggerContext, triggerContext+Character.MAX_VALUE);
					completionItems.add(DelugeFunction.getPackagedFunctionNode().getCompletionItem());
					addVariableCompletionItems(completionItems,matchedDeclaredVariable,triggerPosition);
					AppSymbolCompletion.addFormNames(analysis, triggerContext, completionItems);
				}
				else if(triggerContext.matches(ProviderUtil.IDENTIFIER_DOT_REGEX))
				{
                    addIdentifierCompletion(triggerContext, completionItems, declaredVariables);
                    AppSymbolCompletion.addMembers(analysis, triggerContext.substring(0, triggerContext.length()-1), "", completionItems);
                }
				else if(triggerContext.matches(ProviderUtil.INCOMPLETE_IDENTIFIER_DOT_REGEX))
				{
                    addIncompleteIdentifiersCompletion(triggerContext, declaredVariables, completionItems);
                    int dot = triggerContext.lastIndexOf('.');
                    AppSymbolCompletion.addMembers(analysis, triggerContext.substring(0, dot), triggerContext.substring(dot+1), completionItems);
                }
				else if(triggerContext.matches(ProviderUtil.IDENTIFIER_FUNCTION_CALL_DOT_REGEX))
				{
                    addFunctionCallDotCompletion(triggerContext, declaredVariables, completionItems);
                }
			}
		}
		catch (Exception e)
		{
			LOGGER.log(Level.SEVERE,"Exception occurred in Completion Provider",e);
		}
		return CompletableFuture.completedFuture(Either.forLeft(completionItems));

	}

    private static void addFunctionCallDotCompletion(String triggerContext, TreeMap<String, DeclaredVariable> declaredVariables, List<CompletionItem> completionItems) {
        String[] identifiers = triggerContext.split("\\.");
        String identifier = identifiers[0];
        if(declaredVariables.containsKey(identifier))
        {
            addDeclaredVariableBuiltInFunctionCompletion(declaredVariables, identifier, identifiers, completionItems);
        }
        else if(DelugeFunction.getPackagedFunctionNode().getName().equals(identifier))
        {
            int index = 1;
            DelugePackagedFunctionNode packageFunctionNode = DelugeFunction.getPackagedFunctionNode();
            DataType datatype;

            for(; index<identifiers.length && !identifiers[index].matches(ProviderUtil.FUNCTION_CALL_REGEX) &&  packageFunctionNode!=null; index++)
            {
                packageFunctionNode = packageFunctionNode.getPackageFunctionNode(identifiers[index]);
            }
            String functionCall = identifiers[index];
            datatype = getFunctionDataType(functionCall, packageFunctionNode, index, identifiers);
            if(datatype!=null)
            {
                SortedMap<String,CompletionItem> builtInCompletionMap= DelugeFunction.getBuiltInCompletionItem(datatype);
                addBuiltInCompletionItems(completionItems, builtInCompletionMap,null);
            }

        }
    }

    private static DataType getFunctionDataType(String functionCall, DelugePackagedFunctionNode packageFunctionNode, int index, String[] identifiers) {
        DataType datatype = null;
        String identifier;
        if(functionCall.matches(ProviderUtil.FUNCTION_CALL_REGEX) && packageFunctionNode !=null)
        {
            identifier = functionCall.substring(0, functionCall.indexOf('('));
            packageFunctionNode = packageFunctionNode.getPackageFunctionNode(identifier);
            if(packageFunctionNode !=null)
            {
                DelugeFunction packageFunction= packageFunctionNode.getDelugeFunction();
                datatype = packageFunction!=null?packageFunction.getReturnType():null;
                index++;
            }

        }
        for(; index < identifiers.length && datatype !=null; index++)
        {
            functionCall = identifiers[index];
            if(functionCall.matches(ProviderUtil.FUNCTION_CALL_REGEX))
            {
                identifier = functionCall.substring(0, functionCall.indexOf('('));
                datatype = DelugeFunction.getBuiltInFunctionDatatype(identifier, datatype);
            }
            else
            {
                datatype =null;
                break;
            }
        }
        return datatype;
    }

    private static void addDeclaredVariableBuiltInFunctionCompletion(TreeMap<String, DeclaredVariable> declaredVariables, String identifier, String[] identifiers, List<CompletionItem> completionItems) {
        DataType datatype = declaredVariables.get(identifier).getDatatype();
        for(int index = 1; index< identifiers.length && datatype!=null; index++)
        {
            String functionCall = identifiers[index];

            if(functionCall.matches(ProviderUtil.FUNCTION_CALL_REGEX))
            {
                identifier = functionCall.substring(0, functionCall.indexOf('('));
                datatype = DelugeFunction.getBuiltInFunctionDatatype(identifier, datatype);
            }
            else
            {
                datatype =null;
                break;
            }
        }
        if(datatype!=null)
        {
            SortedMap<String,CompletionItem> builtInCompletionMap= DelugeFunction.getBuiltInCompletionItem(datatype);
            addBuiltInCompletionItems(completionItems, builtInCompletionMap,null);
        }
    }

    private static void addIncompleteIdentifiersCompletion(String triggerContext, TreeMap<String, DeclaredVariable> declaredVariables, List<CompletionItem> completionItems) {
        String[] identifiers = triggerContext.split("\\.");
        String identifierName = identifiers[0];
        String incompleteIdentifier = identifiers[identifiers.length-1];

        if(declaredVariables.containsKey(identifierName))
        {
            DataType datatype = declaredVariables.get(identifierName).getDatatype();
            SortedMap<String,CompletionItem> builtInCompletionMap= DelugeFunction.getBuiltInCompletionItem(datatype);
            addBuiltInCompletionItems(completionItems, builtInCompletionMap,incompleteIdentifier);

        }
        else if(DelugeFunction.getPackagedFunctionNode().getName().equals(identifierName))
        {
            DelugePackagedFunctionNode packageFunctionNode = DelugeFunction.getPackagedFunctionNode();
            for (int index = 0; index < identifiers.length-1 && packageFunctionNode!=null; index++)
            {
                packageFunctionNode = packageFunctionNode.getPackageFunctionNode(identifiers[index]);
            }
            if(packageFunctionNode!=null)
            {
                completionItems.addAll(packageFunctionNode.getCompletionItems(incompleteIdentifier));
            }
        }
    }

    private static void addIdentifierCompletion(String triggerContext, List<CompletionItem> completionItems, TreeMap<String, DeclaredVariable> declaredVariables) {
        String[] identifiers = triggerContext.split("\\.");
        String identifierName = identifiers[0];

        if(identifiers.length>1)
        {
            if(DelugeFunction.getPackagedFunctionNode().getName().equals(identifierName))
            {
                DelugePackagedFunctionNode packageFunctionNode = DelugeFunction.getPackagedFunctionNode();

                for (int index = 1; index < identifiers.length && packageFunctionNode!=null; index++) {
                    packageFunctionNode = packageFunctionNode.getPackageFunctionNode(identifiers[index]);
                }
                if(packageFunctionNode!=null)
                {
                    completionItems.addAll(packageFunctionNode.getCompletionItems());
                }
            }

        }
        else
        {
            addMultiIdentifierCompletionItem(completionItems, declaredVariables, identifierName);

        }
    }

    private static void addMultiIdentifierCompletionItem(List<CompletionItem> completionItems, TreeMap<String, DeclaredVariable> declaredVariables, String identifierName) {
        if(declaredVariables.containsKey(identifierName))
        {
            DataType datatype = declaredVariables.get(identifierName).getDatatype();
            SortedMap<String,CompletionItem> builtInCompletionMap = DelugeFunction.getBuiltInCompletionItem(datatype);
            addBuiltInCompletionItems(completionItems, builtInCompletionMap,null);
        }
        else if(DelugeFunction.getPackagedFunctionNode().getName().equals(identifierName))
        {
            DelugePackagedFunctionNode packageFunctionNode = DelugeFunction.getPackagedFunctionNode();
            completionItems.addAll(packageFunctionNode.getCompletionItems());
        }
        if(DelugeFunction.getDelugeConstantCompletionItem().containsKey(identifierName))
        {
            completionItems.addAll(DelugeFunction.getDelugeConstantCompletionItem().get(identifierName));
        }
    }

    private static void addVariableCompletionItems(List<CompletionItem> completionItems,Map<String,DeclaredVariable> declaredVariables,Position triggerPosition)
	{
		for (Entry<String, DeclaredVariable> entry : declaredVariables.entrySet()) {
		    DeclaredVariable variable = entry.getValue();
		    int triggeredLine = triggerPosition.getLine();
		    Range variableScopeRange = variable.getScopeRange();
		    if (variableScopeRange!=null)
		    {
		    	int startLine = variableScopeRange.getStart().getLine();
		    	int endLine = variableScopeRange.getEnd().getLine();
		    	if(startLine < triggeredLine &&  triggeredLine< endLine)
		    	{
		    		CompletionItem variableCompletionItem = new CompletionItem(entry.getKey());
			    	variableCompletionItem.setKind(CompletionItemKind.Variable);
			    	completionItems.add(variableCompletionItem);
		    	}
		    }
		    else
		    {
		    	CompletionItem variableCompletionItem = new CompletionItem(entry.getKey());
		    	variableCompletionItem.setKind(CompletionItemKind.Variable);
		    	completionItems.add(variableCompletionItem);
		    }
		}

	}

	private static void addBuiltInCompletionItems(List<CompletionItem> completionItems,SortedMap<String,CompletionItem> builtInCompletionMap,String incompleteIdentifier)
	{
		if(builtInCompletionMap!=null)
		{
			if(incompleteIdentifier!=null)
			{
				 builtInCompletionMap= builtInCompletionMap.subMap(incompleteIdentifier, incompleteIdentifier+Character.MAX_VALUE);
			}
			completionItems.addAll(builtInCompletionMap.values());
		}
	}

}
