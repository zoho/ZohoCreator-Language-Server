package com.zoho.deluge.langserver.v1.compiler;

import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.eclipse.lsp4j.CompletionItem;
import org.eclipse.lsp4j.CompletionItemKind;
import org.eclipse.lsp4j.InsertTextFormat;
import org.eclipse.lsp4j.MarkupContent;
import org.eclipse.lsp4j.MarkupKind;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.util.ProviderUtil;

public class DelugeFunction {

	private static final Logger LOGGER = Logger.getLogger(DelugeFunction.class.getName());
	private static final Map<DataType,TreeMap<String,DelugeFunction>> BUILT_IN_FUNCTIONS_VS_APPLIED_TYPE = new TreeMap<>();
	private static final Map<DataType,TreeMap<String,CompletionItem>> BUILT_IN_COMPLETION_ITEM_VS_APPLIED_TYPE = new TreeMap<>();

	private static final Map<String, DelugeFunction> STATIC_BUILTIN_BY_LOWERCASE = new HashMap<>();

	private static final Map<String, DelugeFunction> STATIC_ONLY_BUILTINS = new HashMap<>();

	private static final Map<String, ArrayList<CompletionItem>> PACKAGE_NAME_VS_DELUGE_CONSTANTS = new HashMap<>();
	private static final Map<String,DelugeConstant> DELUGE_CONSTANTS = new HashMap<>();

	private static final DelugePackagedFunctionNode PACKAGED_FUNCTION_NODE = new DelugePackagedFunctionNode();

	private static final Set<String> TASK_FUNCTIONS = new HashSet<>();
	private static final String FUNCTION_FILE_NAME = "BuiltInFunction.json";
	private static final String TASK_FILE_NAME = "BuiltInTask.json";

	private static final String APPLIED_TYPE = "appliedType";
	private static final String FUNCTIONS = "functions";
	private static final String ARGS = "args";
	private static final String MODULE = "module";
	private static final String MANDATORY = "mandatory";
	private static final String DEPRECATED = "deprecated";
	private static final String PACKAGE = "package";
	private static final String ZOHO_CONSTANT = "zoho";
	private static final String CONSTANTS = "constants";
	private static final String STATIC = "STATIC";
	private static final String NAME = "name";
	private static final String TYPE = "type";
	private static final String DEFINITION = "definition";
	private static final String DATATYPE = "dataType";
	private static final String KEY = "key";
	private static final String RETURN_TYPE = "returnType";
	private static final String DESCRIPTION = "description";
	private static final String EXAMPLE = "example";
	private static final String ARG_TOOL_TIP = "argToolTip";
	public static final String FUNCTION_NAME = "functionName";

	private String functionName;
	private DataType returnType;
	private String functionDescription;
	private String functionExample;
	private String functionDefinition;
	private String argToolTip;
	private boolean deprecatedFunction = false;
	private List<DelugeFunctionArg> arguments;
	private List<CompletionItem> completionItems;

	public DelugeFunction(String functionName, DataType returnType, String functionDescription, String functionExample, String functionDefinition, String argToolTip, List<DelugeFunctionArg> arguments) {
		super();
		this.functionName = functionName;
		this.returnType = returnType;
		this.functionDescription = functionDescription;
		this.functionExample = functionExample;
		this.functionDefinition = functionDefinition;
		this.argToolTip = argToolTip;
		this.arguments = arguments;
	}

	public String getFunctionName() {
		return functionName;
	}

	public void setFunctionName(String functionName) {
		this.functionName = functionName;
	}

	public DataType getReturnType() {
		return returnType;
	}

	public void setReturnType(DataType returnType) {
		this.returnType = returnType;
	}

	public String getFunctionDescription() {
		return functionDescription;
	}

	public void setFunctionDescription(String functionDescription) {
		this.functionDescription = functionDescription;
	}

	public String getFunctionExample() {
		return functionExample;
	}

	public void setFunctionExample(String functionExample) {
		this.functionExample = functionExample;
	}

	public String getFunctionDefinition() {
		return functionDefinition;
	}

	public void setFunctionDefinition(String functionDefinition) {
		this.functionDefinition = functionDefinition;
	}

	public String getArgToolTip() {
		return argToolTip;
	}

	public void setArgToolTip(String argToolTip) {
		this.argToolTip = argToolTip;
	}

	public List<DelugeFunctionArg> getArguments() {
		return arguments;
	}

	public void setArguments(List<DelugeFunctionArg> arguments) {
		this.arguments = arguments;
	}

	public void setCompletionItems(List<CompletionItem> completionItems)
	{
		this.completionItems = completionItems;
	}

	public List<CompletionItem> getCompletionItems()
	{
		return completionItems;
	}

	public boolean isDeprecatedFunction() {
		return deprecatedFunction;
	}

	public void setDeprecatedFunction(boolean deprecatedFunction) {
		this.deprecatedFunction = deprecatedFunction;
	}

	public static void loadDelugeFunctions()
	{
		try
		{
			loadDelugeFunctions(new JSONArray(readResource(FUNCTION_FILE_NAME)));
		}
		catch (Exception e)
		{
			LOGGER.log(Level.SEVERE, "Error Occurred while loading DelugeFunction {0}",new Object[]{e});
		}

		try
		{
			JSONArray names = new JSONArray(readResource(TASK_FILE_NAME));
			for (int i = 0; i < names.length(); i++)
			{
				TASK_FUNCTIONS.add(names.getString(i).toLowerCase(Locale.ROOT));
			}
		}
		catch (Exception e)
		{
			LOGGER.log(Level.SEVERE, "Error Occurred while loading built-in tasks {0}", new Object[]{e});
		}
	}

	private static String readResource(String name) throws java.io.IOException
	{
		try (java.io.InputStream in = DelugeFunction.class.getResourceAsStream("/" + name))
		{
			if (in == null)
			{
				throw new java.io.FileNotFoundException(name);
			}
			return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
		}
	}

	private static void addInternalIntegrationFunctions(JSONObject zohoPackageFunctionJson) throws JSONException
	{
		if (zohoPackageFunctionJson.has("pushNotification"))
		{
			return;
		}
		JSONArray args = new JSONArray();
		String[][] params = {{"OBJECT", "sendTo"}, {"STRING", "title"}, {"STRING", "message"},
				{"STRING", "viewToshow"}, {"BIGINT", "recordId"}};
		for (String[] param : params)
		{
			args.put(new JSONObject().put(DATATYPE, param[0]).put(NAME, param[1]).put(MANDATORY, true)
					.put(KEY, "").put("modules", new JSONArray()));
		}
		zohoPackageFunctionJson.put("pushNotification", new JSONObject()
				.put(ARGS, args)
				.put(FUNCTION_NAME, "zoho.pushNotification")
				.put(DEFINITION, "(<OBJECT>, <STRING>, <STRING>, <STRING>, <BIGINT>)")
				.put("tooltipDefinition", "(OBJECT  , STRING  , STRING  , STRING  , BIGINT  )")
				.put(ARG_TOOL_TIP, "(OBJECT sendTo , STRING title , STRING message , STRING viewToshow , BIGINT recordId )")
				.put(RETURN_TYPE, "MAP")
				.put("description", "Sends a push notification to the Zoho Creator mobile app users"));
	}

	public static boolean hasTaskFunctions()
	{
		return !TASK_FUNCTIONS.isEmpty();
	}

	public static boolean isTaskFunction(String name)
	{
		return name != null && TASK_FUNCTIONS.contains(name.toLowerCase(Locale.ROOT));
	}

	public static void loadDelugeFunctions(JSONArray jsonFunctionsArray)
	{

		try {

			 for (int iterator = 0; iterator < jsonFunctionsArray.length(); iterator++)
			 {
				 JSONObject functionsJSON= jsonFunctionsArray.getJSONObject(iterator);

				 JSONArray appliedTypes = functionsJSON.getJSONArray(APPLIED_TYPE);
				 String appliedType = appliedTypes.getString(0);

				 if(appliedType.equals(PACKAGE))
				 {
					 JSONObject zohoPackageFunctionJson = functionsJSON.getJSONObject(FUNCTIONS).getJSONObject(ZOHO_CONSTANT);
					 addInternalIntegrationFunctions(zohoPackageFunctionJson);
					 PACKAGED_FUNCTION_NODE.setName(ZOHO_CONSTANT);
					 CompletionItem packageCompletionItem = new CompletionItem(ZOHO_CONSTANT);
					 packageCompletionItem.setKind(CompletionItemKind.Constant);
					 PACKAGED_FUNCTION_NODE.setCompletionItem(packageCompletionItem);
					 PACKAGED_FUNCTION_NODE.addPackageFunctionNode(ZOHO_CONSTANT,zohoPackageFunctionJson);

				 }
				 else if(appliedType.equals(CONSTANTS))
				 {
                     loadDelugeConstants(functionsJSON);
                     loadSystemConstants();
                 }
				 else
				 {
					 JSONArray functionsArray = functionsJSON.getJSONArray(FUNCTIONS);

					 TreeMap<String,DelugeFunction> builtInFunctions = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
					 TreeMap<String,CompletionItem> builtInCompletionItems = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
					 for(int index =0; index < functionsArray.length();index++)
					 {
						 JSONObject functionJSON = functionsArray.getJSONObject(index);
						 String functionName = functionJSON.getString(FUNCTION_NAME);
						 CompletionItem completionItem = new CompletionItem(functionName);
						 builtInFunctions.put(functionName, getDelugeFunction(functionJSON,functionName,completionItem));
						 builtInCompletionItems.put(functionName, completionItem);
					 }
					 if (STATIC.equalsIgnoreCase(appliedType) && appliedTypes.length() == 1)
					 {
						 builtInFunctions.forEach((name, fn) -> STATIC_ONLY_BUILTINS.putIfAbsent(name.toLowerCase(), fn));
						 continue;
					 }

					 for (int typeIndex = 0; typeIndex < appliedTypes.length(); typeIndex++)
					 {
						 DataType bucket = appliedTypeBucket(appliedTypes.getString(typeIndex));

						 if (bucket == null || (bucket == DataType.OBJECT && appliedTypes.length() > 1))
						 {
							 continue;
						 }
						 TreeMap<String,DelugeFunction> functions = BUILT_IN_FUNCTIONS_VS_APPLIED_TYPE
								 .computeIfAbsent(bucket, k -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER));
						 TreeMap<String,CompletionItem> completions = BUILT_IN_COMPLETION_ITEM_VS_APPLIED_TYPE
								 .computeIfAbsent(bucket, k -> new TreeMap<>(String.CASE_INSENSITIVE_ORDER));
						 builtInFunctions.forEach(functions::putIfAbsent);
						 builtInCompletionItems.forEach(completions::putIfAbsent);
					 }
				 }

			 }

             mergeObjectFunctionsToAllTypes();
             mergeNviewCriteriaFunctions();

             STATIC_ONLY_BUILTINS.forEach(STATIC_BUILTIN_BY_LOWERCASE::putIfAbsent);
		}
		catch (Exception e)
		{
			LOGGER.log(Level.SEVERE, "Error Occurred while loading DelugeFunction {0}", new Object[]{e});
		}
	}

    private static DataType appliedTypeBucket(String appliedType)
    {
        DataType dataType = DataType.getDataType(appliedType);
        if (dataType == DataType.OBJECT && !"OBJECT".equalsIgnoreCase(appliedType)
                && !DelugeDataTypes.OBJECT.equalsIgnoreCase(appliedType))
        {
            LOGGER.log(Level.INFO, "Skipping built-in functions of applied type {0}", appliedType);
            return null;
        }
        return dataType == DataType.DECIMAL ? DataType.NUMBER : dataType;
    }

    private static void mergeObjectFunctionsToAllTypes() {
        TreeMap<String, DelugeFunction> objectFunctions =
                BUILT_IN_FUNCTIONS_VS_APPLIED_TYPE.get(DataType.OBJECT);
        TreeMap<String, CompletionItem> objectCompletionItems =
                BUILT_IN_COMPLETION_ITEM_VS_APPLIED_TYPE.get(DataType.OBJECT);

        if (objectFunctions == null || objectFunctions.isEmpty()) {
            return;
        }

        for (DataType dataType : BUILT_IN_FUNCTIONS_VS_APPLIED_TYPE.keySet()) {
            if (dataType == DataType.OBJECT) {
                continue;
            }
            TreeMap<String, DelugeFunction> typeFunctions =
                    BUILT_IN_FUNCTIONS_VS_APPLIED_TYPE.get(dataType);
            objectFunctions.forEach(typeFunctions::putIfAbsent);

            if (objectCompletionItems != null) {
                TreeMap<String, CompletionItem> typeCompletionItems =
                        BUILT_IN_COMPLETION_ITEM_VS_APPLIED_TYPE.get(dataType);
                if (typeCompletionItems != null) {
                    objectCompletionItems.forEach(typeCompletionItems::putIfAbsent);
                }
            }
        }

        TreeMap<String, DelugeFunction> stringFns = BUILT_IN_FUNCTIONS_VS_APPLIED_TYPE.get(DataType.STRING);
        if (stringFns != null) {
            stringFns.forEach((name, fn) -> STATIC_BUILTIN_BY_LOWERCASE.putIfAbsent(name.toLowerCase(), fn));
        }
        for (Map.Entry<DataType, TreeMap<String, DelugeFunction>> entry
                : BUILT_IN_FUNCTIONS_VS_APPLIED_TYPE.entrySet()) {
            if (entry.getKey() == DataType.STRING){
				continue;
			}
            TreeMap<String, DelugeFunction> fnMap = entry.getValue();
            if (fnMap != null) {
                fnMap.forEach((name, fn) -> STATIC_BUILTIN_BY_LOWERCASE.putIfAbsent(name.toLowerCase(), fn));
            }
        }
    }

    private static void mergeNviewCriteriaFunctions() {
        TreeMap<String, DelugeFunction> stringFunctions =
                BUILT_IN_FUNCTIONS_VS_APPLIED_TYPE.get(DataType.STRING);
        TreeMap<String, CompletionItem> stringCompletions =
                BUILT_IN_COMPLETION_ITEM_VS_APPLIED_TYPE.get(DataType.STRING);
        if (stringFunctions == null) {
            return;
        }

        String[] criteriaFunctions = { "startsWith", "endsWith", "contains", "isEmpty" };

        DataType[] targetTypes = { DataType.LIST, DataType.NVIEW };
        for (DataType targetType : targetTypes) {
            TreeMap<String, DelugeFunction> targetFunctions =
                    BUILT_IN_FUNCTIONS_VS_APPLIED_TYPE.get(targetType);
            TreeMap<String, CompletionItem> targetCompletions =
                    BUILT_IN_COMPLETION_ITEM_VS_APPLIED_TYPE.get(targetType);
            if (targetFunctions == null) {
                continue;
            }
            for (String fnName : criteriaFunctions) {
                targetFunctions.putIfAbsent(fnName, stringFunctions.get(fnName));
                if (targetCompletions != null && stringCompletions != null) {
                    targetCompletions.putIfAbsent(fnName, stringCompletions.get(fnName));
                }
            }
        }
    }
	private static void loadDelugeConstants(JSONObject functionsJSON) {
        JSONArray functionConstantArray = functionsJSON.getJSONArray(FUNCTIONS);
        for(int index =0; index < functionConstantArray.length();index++)
        {
            JSONObject functionConstantJson = functionConstantArray.getJSONObject(index);
            String fullName = functionConstantJson.getString(NAME);
            String []  identifiers = fullName.split("\\.");
            String type = functionConstantJson.getString(TYPE);
            DELUGE_CONSTANTS.put(fullName, new DelugeConstant(identifiers[0], DataType.getDataType(type)));

            if (identifiers.length < 2) {
                continue;
            }
            String packageName  = identifiers[0];
            String constantName = identifiers[1];
            if(PACKAGE_NAME_VS_DELUGE_CONSTANTS.containsKey(packageName))
            {
                List<CompletionItem> completionItems= PACKAGE_NAME_VS_DELUGE_CONSTANTS.get(packageName);
                CompletionItem completionItem = new CompletionItem(constantName);
                completionItem.setKind(CompletionItemKind.Constant);
                completionItems.add(completionItem);
            }
            else
            {
                PACKAGE_NAME_VS_DELUGE_CONSTANTS.put(packageName, new ArrayList<>());
                List<CompletionItem> completionItems= PACKAGE_NAME_VS_DELUGE_CONSTANTS.get(packageName);
                CompletionItem completionItem = new CompletionItem(constantName);
                completionItem.setKind(CompletionItemKind.Constant);
                completionItems.add(completionItem);

            }
        }
    }

    public static DelugeFunction getDelugeFunction(JSONObject functionJSON,String label,CompletionItem completionItem) throws JSONException
	{
		String functionName = null;
	    String returnType = null;
		String description = "";
		String example = null;
		String argToolTip =null;
		boolean deprecated = false;
		String definition = functionJSON.getString(DEFINITION);
		StringBuilder argumentString = new StringBuilder("(");
		completionItem.setKind(CompletionItemKind.Method);
		List<DelugeFunctionArg> argSet = new ArrayList<>();
	    if(functionJSON.has(ARGS))
	    {
            getFunctionArgument(functionJSON, argumentString, argSet);
        }
	    argumentString.append(')');
	    if(functionJSON.has(FUNCTION_NAME))
	    {
	    	functionName = functionJSON.getString(FUNCTION_NAME);
	    }
		if(functionJSON.has(RETURN_TYPE))
	    {
			returnType = functionJSON.getString(RETURN_TYPE);
	    }
		if(functionJSON.has(ARG_TOOL_TIP))
	    {
			argToolTip = functionJSON.getString(ARG_TOOL_TIP);
			if(!argToolTip.isEmpty())
			{

			}

	    }
		if(functionJSON.has(DEPRECATED))
		{
			deprecated = functionJSON.getBoolean(DEPRECATED);
			completionItem.setDeprecated(deprecated);
		}
		if(functionJSON.has(DESCRIPTION))
	    {
			description += functionJSON.getString(DESCRIPTION);
	    }
		if(functionJSON.has(EXAMPLE))
	    {
			example = functionJSON.getString(EXAMPLE);

	    }

		MarkupContent markUpContent = new MarkupContent(MarkupKind.MARKDOWN, ProviderUtil.getMarkUpContent(description));
		completionItem.setDocumentation(markUpContent);
		completionItem.setInsertText(label + argumentString);
		completionItem.setInsertTextFormat(InsertTextFormat.Snippet);
	    DelugeFunction delugeFunction =  new DelugeFunction(functionName,DataType.getDataType(returnType), description, example, definition, argToolTip, argSet);
        delugeFunction.setDeprecatedFunction(deprecated);
        return delugeFunction;
	}

    private static void getFunctionArgument(JSONObject functionJSON, StringBuilder argumentString, List<DelugeFunctionArg> argSet) {
        JSONArray args = functionJSON.getJSONArray(ARGS);
        for(int argIndex=0; argIndex<args.length();argIndex++)
        {

           JSONObject argJson = args.getJSONObject(argIndex);
           String dataType = argJson.getString(DATATYPE);
           Boolean mandatory = argJson.getBoolean(MANDATORY);

           if(Boolean.TRUE.equals(mandatory))
           {
                appendMandatoryArgument(argIndex, argumentString, argJson, dataType);
           }
           String name = argJson.getString(NAME);

           String key = null;
           if(argJson.has(KEY))
           {
               key =  argJson.getString(KEY);
           }
           argSet.add(new DelugeFunctionArg(dataType, name, mandatory, key));
        }
    }

    private static void appendMandatoryArgument(int argIndex, StringBuilder argumentString, JSONObject argJson, String dataType) {
        if(argIndex !=0)
        {
              argumentString.append(",");
        }
        argumentString.append("${").append(argIndex + 1);

        if(argJson.has(MODULE))
        {
            argumentString.append("|");
            JSONArray modulesJsonArray = argJson.getJSONArray(MODULE);
            for(int moduleIterator = 0; moduleIterator < modulesJsonArray.length(); moduleIterator++)
            {
                if(moduleIterator!=0)
                {
                    argumentString.append(',');
                }
                String module = modulesJsonArray.getString(moduleIterator);
                argumentString.append("\"").append(module).append("\"");

            }
            argumentString.append("|}");

        }
        else
        {
            argumentString.append(":<").append(dataType).append(">}");
        }
    }

    public static SortedMap<String,CompletionItem> getBuiltInCompletionItem(DataType appliedType)
	{
		return BUILT_IN_COMPLETION_ITEM_VS_APPLIED_TYPE.get(appliedType);
	}

	public static Map<String, ArrayList<CompletionItem>> getDelugeConstantCompletionItem()
	{
			return PACKAGE_NAME_VS_DELUGE_CONSTANTS;
	}

	public static DataType getBuiltInFunctionDatatype(String identifier,DataType datatype)
	{
		if(datatype == DataType.DECIMAL)
		{
			datatype = DataType.NUMBER;
		}
		TreeMap<String,DelugeFunction> builtInFunctions =  BUILT_IN_FUNCTIONS_VS_APPLIED_TYPE.get(datatype);

		if(builtInFunctions!=null && builtInFunctions.containsKey(identifier))
		{
			return builtInFunctions.get(identifier).getReturnType();
		}
		builtInFunctions =  BUILT_IN_FUNCTIONS_VS_APPLIED_TYPE.get(DataType.OBJECT);
		if(builtInFunctions.containsKey(identifier))
		{
			return builtInFunctions.get(identifier).getReturnType();
		}
		return DataType.OBJECT;

	}
	public static DelugeFunction getBuiltInFunction(String identifier,DataType datatype)
	{
		TreeMap<String,DelugeFunction> builtInFunctions =  BUILT_IN_FUNCTIONS_VS_APPLIED_TYPE.get(datatype);

		if(builtInFunctions!=null && builtInFunctions.containsKey(identifier))
		{
			return builtInFunctions.get(identifier);
		}
		return null;
	}

	public static DelugeFunction getBuiltInFunctionAnyType(String identifier)
	{
		if (identifier == null) {
			return null;
		}
		for (TreeMap<String, DelugeFunction> fnMap : BUILT_IN_FUNCTIONS_VS_APPLIED_TYPE.values())
		{
			if (fnMap != null && fnMap.containsKey(identifier))
			{
				return fnMap.get(identifier);
			}
		}
		return null;
	}

	public static DataType getBuiltInFunctionRegisteredType(String identifier)
	{
		if (identifier == null) {
			return null;
		}
		for (Map.Entry<DataType, TreeMap<String, DelugeFunction>> entry
				: BUILT_IN_FUNCTIONS_VS_APPLIED_TYPE.entrySet())
		{
			if (entry.getValue() != null && entry.getValue().containsKey(identifier))
			{
				return entry.getKey();
			}
		}
		return null;
	}

    public static DelugeFunction getStaticBuiltInFunction(String identifier)
    {
        if (identifier == null) {
            return null;
        }
        return STATIC_BUILTIN_BY_LOWERCASE.get(identifier.toLowerCase());
    }

	public static DelugePackagedFunctionNode getPackagedFunctionNode()
	{
		return PACKAGED_FUNCTION_NODE;
	}

    public static Map<String,DelugeConstant> getDelugeConstants()
    {
        return DELUGE_CONSTANTS;
    }

    static void loadSystemConstants() {

        DELUGE_CONSTANTS.put("today",     new DelugeConstant("today",     DataType.TIMESTAMP));
        DELUGE_CONSTANTS.put("tomorrow",  new DelugeConstant("tomorrow",  DataType.TIMESTAMP));
        DELUGE_CONSTANTS.put("yesterday", new DelugeConstant("yesterday", DataType.TIMESTAMP));
        DELUGE_CONSTANTS.put("now",       new DelugeConstant("now",       DataType.TIMESTAMP));

        DELUGE_CONSTANTS.putIfAbsent("zoho.domain",     new DelugeConstant("domain",     DataType.STRING));
        DELUGE_CONSTANTS.putIfAbsent("zoho.datacenter", new DelugeConstant("datacenter", DataType.STRING));
        DELUGE_CONSTANTS.putIfAbsent("zoho.device",     new DelugeConstant("device",     DataType.STRING));

        for (String[] subVariable : SYSTEM_SUB_VARIABLES)
        {
            DELUGE_CONSTANTS.putIfAbsent("zoho." + subVariable[0] + "." + subVariable[1],
                    new DelugeConstant(subVariable[0], DataType.STRING));
        }
    }

    private static final String[][] SYSTEM_SUB_VARIABLES = {
        {"device", "type"},
        {"loginuser", "display_name"}, {"loginuser", "user_name"}, {"loginuser", "first_name"},
        {"loginuser", "last_name"}, {"loginuser", "email"}, {"loginuser", "mobilenumber"},
        {"loginuser", "name"},
    };

    public static boolean hasSystemSubVariables(String zohoVariable)
    {
        for (String[] subVariable : SYSTEM_SUB_VARIABLES)
        {
            if (subVariable[0].equalsIgnoreCase(zohoVariable))
            {
                return true;
            }
        }
        return false;
    }
}
