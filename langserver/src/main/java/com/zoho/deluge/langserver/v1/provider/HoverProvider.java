package com.zoho.deluge.langserver.v1.provider;

import com.zoho.deluge.langserver.document.TextPositions;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;

import com.zoho.deluge.langserver.v1.client.EditorInterface;
import org.antlr.v4.runtime.Token;
import org.eclipse.lsp4j.Hover;
import org.eclipse.lsp4j.HoverParams;
import org.eclipse.lsp4j.MarkupContent;
import org.eclipse.lsp4j.MarkupKind;
import org.eclipse.lsp4j.Position;

import com.google.gson.JsonObject;
import com.zoho.deluge.langserver.v1.compiler.DeclaredVariable;
import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.DelugeFunction;
import com.zoho.deluge.langserver.v1.compiler.DelugePackagedFunctionNode;
import com.zoho.deluge.langserver.v1.provider.script.ScriptAnalysis;
import com.zoho.deluge.langserver.v1.util.ProviderUtil;

public class HoverProvider {

    private static final Logger LOGGER = Logger.getLogger(HoverProvider.class.getName());

    private HoverProvider()
    {
        throw new IllegalStateException("Utility class");
    }

	public static CompletableFuture<Hover> provideHover(ScriptAnalysis analysis, HoverParams params, String client, EditorInterface editor)
	{
		Hover hover = new Hover();
		try
		{
			Position triggerPosition = analysis.block().toLocal(params.getPosition());
			String delugeScript = analysis.block().text();
			Map<String,DeclaredVariable> declaredVariables = analysis.declaredVariables();

			if (triggerPosition != null && client!=null && client.equals(ProviderUtil.GLOBAL_VARIABLE_CLIENT))
			{
                handleGlobalVariableHover(declaredVariables, triggerPosition, hover);
            }
			else if (triggerPosition != null)
			{
				int tokenIndex = analysis.tokenIndexAt(triggerPosition);
                Token token = tokenIndex >= 0 ? analysis.tokens().get(tokenIndex) : null;
                if (token != null)
                {
                    triggerPosition.setCharacter(token.getCharPositionInLine()+token.getText().length());
                    handleHover(editor, token, delugeScript, triggerPosition, declaredVariables, hover);
                }
                if (hover.getContents() == null)
                {
                    MarkupContent appSymbol = AppSymbolHover.hover(analysis, params.getPosition());
                    if (appSymbol != null)
                    {
                        hover.setContents(appSymbol);
                    }
                }
            }
		}
		catch(Exception ex)
		{
            LOGGER.log(Level.SEVERE,"Exception occurred in Hover Provider ",ex);
		}
		if(hover.getContents()==null)
		{
			MarkupContent markUpContent = new MarkupContent(MarkupKind.PLAINTEXT,"");
			hover.setContents(markUpContent);
		}
		return CompletableFuture.completedFuture(hover);
	}

    private static void handleHover(EditorInterface editor, Token token, String delugeScript, Position triggerPosition, Map<String, DeclaredVariable> declaredVariables, Hover hover) {
        if(!ProviderUtil.DISABLE_TOKEN.contains(token.getType()))
        {
            String triggerLine = TextPositions.getTriggerLine(delugeScript, triggerPosition);
            String triggerContext = "";
            Matcher matcher = ProviderUtil.TRIGGER_PATTERN.matcher(triggerLine);
            if(matcher.find())
            {
                triggerContext = matcher.group();
            }
            if(triggerContext.matches(ProviderUtil.IDENTIFIER_REGEX))
            {
                if(declaredVariables.containsKey(triggerContext))
                {
                    DeclaredVariable variable = declaredVariables.get(triggerContext);
                    MarkupContent variableContent = editor.getVariableMarkUpContent(variable, triggerContext, token);
                    hover.setContents(variableContent);
                }
            }
            else if(triggerContext.matches(ProviderUtil.INCOMPLETE_IDENTIFIER_DOT_REGEX))
            {
                handleIdentifierHover(editor, triggerContext, declaredVariables, hover, token);
            }
            else if(triggerContext.matches(ProviderUtil.IDENTIFIER_FUNCTION_CALL_DOT_IDENTIFIER_REGEX))
            {
                String[] identifiers = triggerContext.split("\\.");
                String identifier = identifiers[0];
                String  endIdentifier= identifiers[identifiers.length-1];
                if(declaredVariables.containsKey(identifier))
                {
                        handleDeclaredVariableHover(editor, declaredVariables, identifier, identifiers, endIdentifier, hover, token);
                }
                else if(DelugeFunction.getPackagedFunctionNode().getName().equals(identifier))
                {
                    handlePackageFunctionHover(editor, identifiers, endIdentifier, hover, token);
                }
            }
        }
    }

    private static void handleDeclaredVariableHover(EditorInterface editor, Map<String, DeclaredVariable> declaredVariables, String identifier, String[] identifiers, String endIdentifier, Hover hover, Token token) {
        DataType datatype = declaredVariables.get(identifier).getDatatype();
        for(int index = 1; index< identifiers.length-1 && datatype!=null; index++)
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
            DelugeFunction builtInFunction= DelugeFunction.getBuiltInFunction(endIdentifier, datatype);
            setHover(builtInFunction, hover, token, editor);
        }
    }

    private static void handleIdentifierHover(EditorInterface editor, String triggerContext, Map<String, DeclaredVariable> declaredVariables, Hover hover, Token token) {
        String[] identifiers = triggerContext.split("\\.");
        String identifier = identifiers[0];
        String  endIdentifier= identifiers[identifiers.length-1];

        if(declaredVariables.containsKey(identifier))
        {
            DataType datatype = declaredVariables.get(identifier).getDatatype();
            DelugeFunction function = DelugeFunction.getBuiltInFunction(endIdentifier, datatype);
            setHover(function, hover, token, editor);

        }
        else if(DelugeFunction.getPackagedFunctionNode().getName().equals(identifier))
        {
            DelugePackagedFunctionNode packageFunctionNode = DelugeFunction.getPackagedFunctionNode();

            for (int index = 1; index < identifiers.length; index++) {
                packageFunctionNode = packageFunctionNode.getPackageFunctionNode(identifiers[index]);
            }
            if(packageFunctionNode!=null && packageFunctionNode.getDelugeFunction()!=null)
            {
                setHover(packageFunctionNode.getDelugeFunction(), hover, token, editor);
            }

        }
    }

    private static void handlePackageFunctionHover(EditorInterface editor, String[] identifiers, String endIdentifier, Hover hover, Token token) {
        String identifier;
        int index = 1;
        DelugePackagedFunctionNode packageFunctionNode = DelugeFunction.getPackagedFunctionNode();
        DataType datatype = null;

        for(; index< identifiers.length && !identifiers[index].matches(ProviderUtil.FUNCTION_CALL_REGEX); index++)
        {
            packageFunctionNode = packageFunctionNode.getPackageFunctionNode(identifiers[index]);
        }
        String functionCall = identifiers[index];
        if(functionCall.matches(ProviderUtil.FUNCTION_CALL_REGEX)&& packageFunctionNode!=null)
            {
                identifier = functionCall.substring(0, functionCall.indexOf('('));
                packageFunctionNode = packageFunctionNode.getPackageFunctionNode(identifier);
                if(packageFunctionNode!=null&&packageFunctionNode.getDelugeFunction()!=null)
                {
                    DelugeFunction packageFunction = packageFunctionNode.getDelugeFunction();
                    datatype = packageFunction.getReturnType();
                    index++;
                }
        }
        for(; index< identifiers.length-1 && datatype!=null; index++)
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
        if(datatype!=null)
        {
            DelugeFunction builtInFunction= DelugeFunction.getBuiltInFunction(endIdentifier, datatype);
            setHover(builtInFunction, hover, token, editor);
        }
    }

    private static void handleGlobalVariableHover(Map<String, DeclaredVariable> declaredVariables, Position triggerPosition, Hover hover) {
        for(var entry : declaredVariables.entrySet()) {
            DeclaredVariable declaredVariable = entry.getValue();
            if(declaredVariable.getDeclaredRange().getStart().getLine() == triggerPosition.getLine())
            {
                JsonObject variableMarkup = new JsonObject();
                variableMarkup.addProperty("type", "variable");
                variableMarkup.addProperty("dataType", declaredVariable.getDatatype().getValue());
                variableMarkup.addProperty("name", entry.getKey());
                JsonObject range = getRangeJsonFromDeclaredVariable(declaredVariable);

                variableMarkup.add("range", range);
                MarkupContent variableContent = new MarkupContent(MarkupKind.PLAINTEXT,variableMarkup.toString());
                hover.setContents(variableContent);
                break;
            }
        }
    }

    private static JsonObject getRangeJsonFromDeclaredVariable(DeclaredVariable declaredVariable) {
        JsonObject startPosition = new JsonObject();
        startPosition.addProperty("line", declaredVariable.getDeclaredRange().getStart().getLine());
        startPosition.addProperty("ch", declaredVariable.getDeclaredRange().getStart().getCharacter());

        JsonObject endPosition = new JsonObject();
        endPosition.addProperty("line", declaredVariable.getDeclaredRange().getEnd().getLine());
        endPosition.addProperty("ch", declaredVariable.getDeclaredRange().getEnd().getCharacter());

        JsonObject range = new JsonObject();
        range.add("start", startPosition);
        range.add("end", endPosition);
        return range;
    }

    private static void setHover( DelugeFunction function, Hover hover,Token token,EditorInterface editor)
	{
		if(function!=null)
        {
            hover.setContents( editor.getMethodMarkUpContent(function, token));
		}
	}

}
