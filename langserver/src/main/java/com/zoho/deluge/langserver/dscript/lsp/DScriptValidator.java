package com.zoho.deluge.langserver.dscript.lsp;

import com.zoho.deluge.langserver.CreatorApplicationDirectorySchema;
import com.zoho.deluge.langserver.dscript.model.ComponentType;
import com.zoho.deluge.langserver.dscript.model.DScriptNode;
import com.zoho.deluge.langserver.dscript.model.PageComponentBean;
import com.zoho.deluge.langserver.dscript.model.PageParameter;
import com.zoho.deluge.langserver.dscript.model.ScriptReference;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DScriptValidator
{

	private static final Set<String> CHART_TAGS = Set.of(
			"BarChart", "ColumnChart", "LineChart", "AreaChart", "ScatterChart",
			"PieChart", "DonutChart", "SemiDonutChart", "FunnelChart", "WebChart",
			"StackedBarChart", "StackedColumnChart", "StackedAreaChart",
			"StackedPercentageBarChart", "StackedPercentageColumnChart", "StackedWebChart");

	private static final Set<String> STACKED_CHART_TAGS = Set.of(
			"StackedBarChart", "StackedColumnChart", "StackedAreaChart",
			"StackedPercentageBarChart", "StackedPercentageColumnChart", "StackedWebChart");

	private static final Set<String> GAUGE_TAGS = Set.of(
			"DialGauge", "LinearGauge", "RingGauge", "ZoneGauge");

	private static final Set<String> ALL_TRIGGER_ATTRS = Set.of(
			"onClick", "onDblClick", "onDoubleClick", "onChange", "onSubmit", "onTabChange", "onLoad");

	private static final Set<String> CLICK_HOSTS;
	static
	{
		Set<String> s = new HashSet<>();
		s.addAll(Set.of("Text", "Image", "Icon", "VFlex", "HFlex", "XYContainer", "Canvas", "Button", "Item"));
		s.addAll(Set.of(
				"BarChart", "ColumnChart", "LineChart", "AreaChart", "ScatterChart",
				"PieChart", "DonutChart", "SemiDonutChart", "FunnelChart", "WebChart",
				"StackedBarChart", "StackedColumnChart", "StackedAreaChart",
				"StackedPercentageBarChart", "StackedPercentageColumnChart", "StackedWebChart",
				"DialGauge", "LinearGauge", "RingGauge", "ZoneGauge"));
		CLICK_HOSTS = Set.copyOf(s);
	}

	private static final Set<String> NO_HANDLER_TAGS = Set.of(
			"Iterator", "Menu", "SignInForm", "SignUpForm", "ResetPasswordForm",
			"CreatePasswordForm", "Embed", "Widget", "HTMLSnippet", "ReportEmbed");

	private static final Set<String> VALID_FONTS = Set.of(
			"Lato", "Barlow", "Comfortaa", "Montserrat", "Nunito",
			"Open Sans", "Poppins", "Quicksand", "Raleway", "Rubik", "Source Sans Pro");

	private static final Set<Integer> VALID_FONT_SIZES = new HashSet<>(Arrays.asList(
			8, 9, 10, 11, 12, 13, 14, 15, 16,
			18, 20, 22, 24, 26, 28, 30, 32, 36,
			40, 48, 56, 64, 72, 150));

	private static final Set<String> VALID_FONT_WEIGHTS = Set.of(
			"regular", "medium", "semibold", "bold");

	private static final Pattern HEX_COLOR =
			Pattern.compile("^#([A-Fa-f0-9]{3}|[A-Fa-f0-9]{6})$");

	private static final Set<String> VALID_PARAM_TYPES = Set.of(
			"collection", "int", "long", "float", "double", "decimal",
			"string", "bool", "boolean", "date", "datetime", "list", "map", "file");

	private static final Pattern PARAM_IDENTIFIER =
			Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");

	private DScriptValidator() {}

	public static Map<String, PageComponentBean> validate(List<DScriptNode> roots, List<DScriptDiagnostic> diagnostics)
	{
		return validate(roots, diagnostics, new ArrayList<>());
	}

	public static Map<String, PageComponentBean> validate(List<DScriptNode> roots, List<DScriptDiagnostic> diagnostics,
														   List<PageParameter> pageParamsOut)
	{
		return validate(roots, diagnostics, pageParamsOut, new ArrayList<>());
	}

	public static Map<String, PageComponentBean> validate(List<DScriptNode> roots, List<DScriptDiagnostic> diagnostics,
														   List<PageParameter> pageParamsOut,
														   List<ScriptReference> scriptRefsOut)
	{
		long dscriptCount = roots.stream()
				.filter(n -> "DScript".equals(n.getTagName()))
				.count();

		if (dscriptCount == 0)
		{
			diagnostics.add(err("Missing <DScript> root element", 1, 0));
			return new LinkedHashMap<>();
		}
		if (dscriptCount > 1)
		{
			diagnostics.add(err("Only one <DScript> root element is allowed", 1, 0));
		}

		Set<String> seenNames = new HashSet<>();
		Map<String, PageComponentBean> elementMap = new LinkedHashMap<>();
		for (DScriptNode root : roots)
		{
			validateNode(root, seenNames, elementMap, diagnostics, null, pageParamsOut, scriptRefsOut);
		}
		return elementMap;
	}

	private static void validateNode(DScriptNode node, Set<String> seenNames,
									 Map<String, PageComponentBean> elementMap,
									 List<DScriptDiagnostic> diags, String parentTag,
									 List<PageParameter> pageParamsOut,
									 List<ScriptReference> scriptRefsOut)
	{
		String tag = node.getTagName();
		int ln     = node.getLine();
		int col    = node.getColumn();

		if (ComponentType.forTag(tag) == null)
		{
			diags.add(err("Unknown tag <" + tag + "> — the DScript element set is closed", ln, col));
			return;
		}

		checkName(node, seenNames, elementMap, diags);

		if ("Item".equals(tag) && !"Iterator".equals(parentTag) && !"Menu".equals(parentTag))
		{
			diags.add(err("<Item> may only appear as a direct child of <Iterator> or <Menu>", ln, col));
		}

		if ("Button".equals(tag) && node.isSelfClosing())
		{
			diags.add(err("<Button> must use an open tag (</Button>), never self-closing (<Button />)", ln, col));
		}
		if ("Tab".equals(tag) && node.isSelfClosing())
		{
			diags.add(err("<Tab> must use an open tag (</Tab>), never self-closing (<Tab />)", ln, col));
		}

		if ("DScript".equals(tag))  { checkDScriptChildren(node, diags); }
		if ("Page".equals(tag))     { checkPageChildren(node, diags); }

		if ("Page".equals(tag))     { validatePageParams(node, diags, pageParamsOut); }
		if ("Canvas".equals(tag))   { checkCanvasChildren(node, diags); }
		if ("Iterator".equals(tag)) { checkExactlyOneItem(node, "Iterator", diags); }
		if ("Menu".equals(tag))     { checkExactlyOneItem(node, "Menu", diags); }

		validateHandlers(node, diags, scriptRefsOut);

		validateData(node, diags);

		validateStyle(node, diags);

		for (DScriptNode child : node.getChildren())
		{
			validateNode(child, seenNames, elementMap, diags, tag, pageParamsOut, scriptRefsOut);
		}
	}

	private static void checkDScriptChildren(DScriptNode dscript, List<DScriptDiagnostic> diags)
	{
		long pageCount = dscript.getChildren().stream()
				.filter(c -> "Page".equals(c.getTagName()))
				.count();

		if (pageCount == 0)
		{
			diags.add(err("<DScript> must contain exactly one <Page> child", dscript.getLine(), dscript.getColumn()));
		}
		else if (pageCount > 1)
		{
			diags.add(err("<DScript> must contain exactly one <Page>", dscript.getLine(), dscript.getColumn()));
		}
	}

	private static void checkPageChildren(DScriptNode page, List<DScriptDiagnostic> diags)
	{
		long canvasCount = page.getChildren().stream()
				.filter(c -> "Canvas".equals(c.getTagName()))
				.count();

		if (canvasCount == 0)
		{
			diags.add(err("<Page> must contain exactly one <Canvas> child", page.getLine(), page.getColumn()));
		}
		else if (canvasCount > 1)
		{
			diags.add(err("<Page> must contain exactly one <Canvas>", page.getLine(), page.getColumn()));
		}
	}

	private static void checkCanvasChildren(DScriptNode canvas, List<DScriptDiagnostic> diags)
	{
		long dashboardCount = canvas.getChildren().stream()
				.filter(c -> "Dashboard".equals(c.getTagName()))
				.count();

		if (dashboardCount == 0)
		{
			diags.add(err("<Canvas> must contain exactly one <Dashboard> child", canvas.getLine(), canvas.getColumn()));
		}
		else if (dashboardCount > 1)
		{
			diags.add(err("<Canvas> must contain exactly one <Dashboard>", canvas.getLine(), canvas.getColumn()));
		}
	}

	private static void validatePageParams(DScriptNode page, List<DScriptDiagnostic> diags, List<PageParameter> out)
	{
		String rawData = page.getRawData();
		int    ln      = page.getLine();
		int    col     = page.getColumn();

		if (rawData == null) { return; }

		Matcher paramsBlock = Pattern.compile("\\bparams\\s*:\\s*\\[([^\\]]*)\\]").matcher(rawData);
		if (!paramsBlock.find()) { return; }

		Matcher entry = Pattern.compile("\"([^\"]*)\"").matcher(paramsBlock.group(1));
		Set<String> seenParamNames = new HashSet<>();
		while (entry.find())
		{
			String raw = entry.group(1).trim();
			String[] parts = raw.split("\\s+", 2);
			if (parts.length != 2)
			{
				diags.add(err("<Page> param \"" + raw + "\" must be of the form \"type name\"", ln, col));
				continue;
			}

			String type = parts[0];
			String name = parts[1];

			if (!VALID_PARAM_TYPES.contains(type.toLowerCase()))
			{
				diags.add(err("<Page> param \"" + raw + "\" has an unknown type \"" + type
						+ "\" — expected one of " + VALID_PARAM_TYPES, ln, col));
				continue;
			}
			if (!PARAM_IDENTIFIER.matcher(name).matches())
			{
				diags.add(err("<Page> param \"" + raw + "\" has an invalid name \"" + name + "\"", ln, col));
				continue;
			}
			if (!seenParamNames.add(name))
			{
				diags.add(err("<Page> has a duplicate param name \"" + name + "\"", ln, col));
				continue;
			}

			out.add(new PageParameter(name, type));
		}
	}

	private static final Pattern HANDLER_ACTION = Pattern.compile("\\baction\\s*:\\s*\"([^\"]*)\"");
	private static final Pattern HANDLER_SCRIPT = Pattern.compile("\\bscript\\s*:\\s*\"([^\"]*)\"");

	private static void validateHandlers(DScriptNode node, List<DScriptDiagnostic> diags, List<ScriptReference> scriptRefsOut)
	{
		Map<String, String> handlers = node.getHandlers();
		if (handlers.isEmpty()) { return; }

		String tag = node.getTagName();
		String elemName = node.getNameAttr();
		int ln     = node.getLine();
		int col    = node.getColumn();

		for (Map.Entry<String, String> entry : handlers.entrySet())
		{
			String key     = entry.getKey();
			String raw     = entry.getValue();

			boolean isFileRef = key.endsWith(":file");
			String trigger = isFileRef ? key.substring(0, key.length() - ":file".length()) : key;

			if (!ALL_TRIGGER_ATTRS.contains(trigger))
			{
				diags.add(err("Unknown trigger attribute \"" + trigger + "\" on <" + tag + ">", ln, col));
				continue;
			}

			if (NO_HANDLER_TAGS.contains(tag))
			{
				diags.add(warn("<" + tag + "> does not support the \"" + trigger + "\" handler", ln, col));
				continue;
			}

			boolean triggerAllowed = isTriggerAllowed(tag, trigger);
			if (!triggerAllowed)
			{
				diags.add(warn("\"" + trigger + "\" is not supported on <" + tag + ">", ln, col));
				continue;
			}

			if (!isFileRef)
			{
				validateExecuteScriptHandler(tag, elemName, trigger, raw, ln, col, diags, scriptRefsOut);
			}
		}
	}

	private static void validateExecuteScriptHandler(String tag, String elemName, String trigger, String raw,
													  int ln, int col, List<DScriptDiagnostic> diags,
													  List<ScriptReference> scriptRefsOut)
	{
		Matcher actionMatcher = HANDLER_ACTION.matcher(raw);
		if (!actionMatcher.find()) { return; }

		String action = actionMatcher.group(1);
		if (!"executeScript".equals(action)) { return; }

		Matcher scriptMatcher = HANDLER_SCRIPT.matcher(raw);
		if (!scriptMatcher.find() || scriptMatcher.group(1).isBlank())
		{
			diags.add(err("\"" + trigger + "\" on <" + tag + "> uses action \"executeScript\" but is missing params.script", ln, col));
			return;
		}

		String fileName = scriptMatcher.group(1).trim();
		if (!fileName.endsWith(CreatorApplicationDirectorySchema.DS_EXTENSION))
		{
			diags.add(err("\"" + trigger + "\" on <" + tag + "> params.script \"" + fileName + "\" must end with \".ds\"", ln, col));
			return;
		}

		scriptRefsOut.add(new ScriptReference(tag, elemName, trigger, fileName, ln, col));
	}

	private static boolean isTriggerAllowed(String tag, String trigger)
	{
		switch (trigger)
		{
			case "onClick":
			case "onDblClick":
			case "onDoubleClick":
				return CLICK_HOSTS.contains(tag);
			case "onChange":
				return "InputBox".equals(tag) || "Dropdown".equals(tag);
			case "onSubmit":
				return "FormEmbed".equals(tag);
			case "onTabChange":
				return "Tab".equals(tag);
			case "onLoad":
				return "Page".equals(tag);
			default:
				return false;
		}
	}

	private static void checkExactlyOneItem(DScriptNode parent, String parentName,
											List<DScriptDiagnostic> diags)
	{
		long itemCount = parent.getChildren().stream()
				.filter(c -> "Item".equals(c.getTagName()))
				.count();

		if (itemCount == 0)
		{
			diags.add(err("<" + parentName + "> must contain exactly one <Item> child",
					parent.getLine(), parent.getColumn()));
		}
		else if (itemCount > 1)
		{
			diags.add(err("<" + parentName + "> must contain exactly one <Item> child, found " + itemCount,
					parent.getLine(), parent.getColumn()));
		}
	}

	private static void checkName(DScriptNode node, Set<String> seenNames,
								  Map<String, PageComponentBean> elementMap,
								  List<DScriptDiagnostic> diags)
	{
		String tag     = node.getTagName();
		String nameVal = node.getNameAttr();
		int    ln      = node.getLine();
		int    col     = node.getColumn();

		if ("DScript".equals(tag) || "Page".equals(tag)) { return; }

		if (nameVal == null || nameVal.isBlank())
		{
			diags.add(warn("<" + tag + "> is missing a required name attribute", ln, col));
		}
		else if (!seenNames.add(nameVal))
		{
			diags.add(err("Duplicate name \"" + nameVal + "\" on <" + tag + ">", ln, col));
		}
		else
		{
			ComponentType ct = ComponentType.forTag(tag);
			if (ct != null)
			{
				elementMap.put(nameVal, new PageComponentBean(nameVal, ct));
			}
		}
	}

	private static void validateData(DScriptNode node, List<DScriptDiagnostic> diags)
	{
		String tag     = node.getTagName();
		String rawData = node.getRawData();
		int    ln      = node.getLine();
		int    col     = node.getColumn();

		if (CHART_TAGS.contains(tag))
		{
			if (!hasKey(rawData, "form") && !hasKey(rawData, "collection"))
			{
				diags.add(err("<" + tag + "> data requires dataSource with form or collection", ln, col));
			}
			if (!hasKey(rawData, "xAxis"))
			{
				diags.add(err("<" + tag + "> data requires xAxis", ln, col));
			}
			if (!hasKey(rawData, "yAxis"))
			{
				diags.add(err("<" + tag + "> data requires yAxis", ln, col));
			}
			if (STACKED_CHART_TAGS.contains(tag) && !hasKey(rawData, "stackByField"))
			{
				diags.add(err("<" + tag + "> yAxis requires stackByField", ln, col));
			}
			return;
		}

		if (GAUGE_TAGS.contains(tag))
		{
			if (!hasKey(rawData, "form") && !hasKey(rawData, "collection"))
			{
				diags.add(err("<" + tag + "> data requires dataSource with form or collection", ln, col));
			}
			if (!hasKey(rawData, "value"))
			{
				diags.add(err("<" + tag + "> data requires value (aggregate expression)", ln, col));
			}
			if (!hasKey(rawData, "max"))
			{
				diags.add(err("<" + tag + "> data requires max", ln, col));
			}
			if ("ZoneGauge".equals(tag) && !hasKey(rawData, "zones"))
			{
				diags.add(err("<ZoneGauge> data requires zones", ln, col));
			}
			return;
		}

		switch (tag)
		{
			case "FormEmbed":
				if (!hasKey(rawData, "form"))
				{
					diags.add(err("<FormEmbed> data requires form", ln, col));
				}
				break;
			case "Embed":
				if (!hasKey(rawData, "source"))
				{
					diags.add(err("<Embed> data requires source", ln, col));
				}
				if (!hasKey(rawData, "url"))
				{
					diags.add(err("<Embed> data requires url", ln, col));
				}
				break;
			case "Widget":
				if (!hasKey(rawData, "linkName"))
				{
					diags.add(err("<Widget> data requires linkName", ln, col));
				}
				break;
			case "Iterator":
				if (!hasKey(rawData, "form") && !hasKey(rawData, "collection"))
				{
					diags.add(err("<Iterator> data requires dataSource with form or collection", ln, col));
				}
				break;
			case "Menu":
				if (!hasKey(rawData, "menuList"))
				{
					diags.add(err("<Menu> data requires menuList", ln, col));
				}
				break;
			case "Tab":
				if (!hasKey(rawData, "tabList"))
				{
					diags.add(err("<Tab> data requires tabList", ln, col));
				}
				break;
			case "Button":
				if (!hasKey(rawData, "label"))
				{
					diags.add(warn("<Button> data should include label", ln, col));
				}
				break;
			case "Icon":
				if (!hasKey(rawData, "icon"))
				{
					diags.add(warn("<Icon> data should include icon (glyph id)", ln, col));
				}
				break;
			case "Image":
				if (!hasKey(rawData, "imageSource"))
				{
					diags.add(warn("<Image> data should include imageSource", ln, col));
				}
				break;
			case "Text":
				if (!hasKey(rawData, "value"))
				{
					diags.add(warn("<Text> data should include value", ln, col));
				}
				break;
			default:
				break;
		}
	}

	private static void validateStyle(DScriptNode node, List<DScriptDiagnostic> diags)
	{
		String rawStyle = node.getRawStyle();
		String tag      = node.getTagName();
		int    ln       = node.getLine();
		int    col      = node.getColumn();

		if ("Canvas".equals(tag))
		{
			if ("auto".equals(styleValue(rawStyle, "width")))
			{
				diags.add(err("<Canvas> width must not be \"auto\" — absolute children give no implicit content size", ln, col));
			}
			if ("auto".equals(styleValue(rawStyle, "height")))
			{
				diags.add(err("<Canvas> height must not be \"auto\" — absolute children give no implicit content size", ln, col));
			}
		}

		if (rawStyle == null) { return; }

		String bg = styleValue(rawStyle, "backgroundColor");
		if (bg != null && bg.toLowerCase().contains("gradient"))
		{
			diags.add(err("backgroundColor: gradients are not supported and will not render; use a solid hex color", ln, col));
		}
		else if (bg != null && !bg.isBlank() && !"transparent".equals(bg) && isCssVar(bg))
		{
			String tokenErr = validateCssVar(bg);
			if (tokenErr != null) { diags.add(warn("backgroundColor: " + tokenErr, ln, col)); }
		}
		else if (bg != null && !bg.isBlank() && !"transparent".equals(bg) && !HEX_COLOR.matcher(bg).matches())
		{
			diags.add(warn("backgroundColor: \"" + bg + "\" should be a hex color (#rrggbb)", ln, col));
		}

		String color = styleValue(rawStyle, "color");
		if (color != null && !color.isBlank() && isCssVar(color))
		{
			String tokenErr = validateCssVar(color);
			if (tokenErr != null) { diags.add(warn("color: " + tokenErr, ln, col)); }
		}
		else if (color != null && !color.isBlank() && !HEX_COLOR.matcher(color).matches())
		{
			diags.add(warn("color: \"" + color + "\" should be a hex color (#rrggbb)", ln, col));
		}

		String fontFamily = styleValue(rawStyle, "fontFamily");
		if (fontFamily != null && isCssVar(fontFamily))
		{
			String tokenErr = validateCssVar(fontFamily);
			if (tokenErr != null) { diags.add(warn("fontFamily: " + tokenErr, ln, col)); }
		}
		else if (fontFamily != null && !VALID_FONTS.contains(fontFamily))
		{
			diags.add(warn("fontFamily: \"" + fontFamily + "\" is not in the supported list; renders as Lato", ln, col));
		}

		String fontSize = styleValue(rawStyle, "fontSize");
		if (fontSize != null && fontSize.endsWith("px"))
		{
			try
			{
				int size = Integer.parseInt(fontSize.replace("px", "").trim());
				if (!VALID_FONT_SIZES.contains(size))
				{
					diags.add(warn("fontSize: \"" + fontSize + "\" is outside the size ladder; will snap to the nearest supported value", ln, col));
				}
			}
			catch (NumberFormatException ignored) {}
		}

		String fontWeight = styleValue(rawStyle, "fontWeight");
		if (fontWeight != null && !VALID_FONT_WEIGHTS.contains(fontWeight))
		{
			diags.add(warn("fontWeight: \"" + fontWeight + "\" is not valid; use regular | medium | semibold | bold", ln, col));
		}

		if ("Text".equals(tag))
		{
			if (styleValue(rawStyle, "fontFamily") == null)
			{
				diags.add(warn("<Text> style should always include fontFamily (default Lato is rarely the design's intent)", ln, col));
			}
			if (styleValue(rawStyle, "fontSize") == null)
			{
				diags.add(warn("<Text> style should always include fontSize (default 15px is rarely the design's intent)", ln, col));
			}
			if (styleValue(rawStyle, "color") == null)
			{
				diags.add(warn("<Text> style should always include color (default #000000 is rarely the design's intent)", ln, col));
			}
		}
	}

	private static boolean isCssVar(String value)
	{
		String v = value.trim();
		if (!v.startsWith("var(--") || !v.endsWith(")")) { return false; }
		return true;
	}

	private static String validateCssVar(String value)
	{
		String v = value.trim();
		if (!v.startsWith("var(--ds-")) { return null; }
		String tokenName = v.substring(4, v.length() - 1);
		if (!DsTokenRegistry.isValidToken(tokenName))
		{
			return "Unknown DS design token \"" + tokenName + "\" — check ds-token-library.json for valid tokens";
		}
		return null;
	}

	private static boolean hasKey(String rawContent, String key)
	{
		if (rawContent == null) { return false; }
		Pattern p = Pattern.compile("\\b" + Pattern.quote(key) + "\\s*:");
		return p.matcher(rawContent).find();
	}

	private static String styleValue(String rawStyle, String key)
	{
		if (rawStyle == null) { return null; }
		Pattern p = Pattern.compile("\\b" + Pattern.quote(key) + "\\s*:\\s*\"([^\"]+)\"");
		Matcher m = p.matcher(rawStyle);
		return m.find() ? m.group(1) : null;
	}

	private static DScriptDiagnostic err(String message, int line, int col)
	{
		return new DScriptDiagnostic(DScriptDiagnostic.Severity.ERROR, message, line, col);
	}

	private static DScriptDiagnostic warn(String message, int line, int col)
	{
		return new DScriptDiagnostic(DScriptDiagnostic.Severity.WARNING, message, line, col);
	}
}
