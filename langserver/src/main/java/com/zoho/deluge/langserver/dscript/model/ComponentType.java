package com.zoho.deluge.langserver.dscript.model;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public enum ComponentType
{

	DSCRIPT("DScript"),

	PAGE("Page"),
	CANVAS("Canvas"),
	VFLEX("VFlex"),
	HFLEX("HFlex"),
	XY_CONTAINER("XYContainer"),
	TEXT("Text"),
	IMAGE("Image"),
	ICON("Icon"),
	BUTTON("Button"),

	DASHBOARD("Dashboard"),
	TAB("Tab"),
	ITERATOR("Iterator"),
	ITEM("Item"),
	REPORT_EMBED("ReportEmbed"),
	BAR_CHART("BarChart"),
	COLUMN_CHART("ColumnChart"),
	LINE_CHART("LineChart"),
	AREA_CHART("AreaChart"),
	SCATTER_CHART("ScatterChart"),
	PIE_CHART("PieChart"),
	DONUT_CHART("DonutChart"),
	SEMI_DONUT_CHART("SemiDonutChart"),
	FUNNEL_CHART("FunnelChart"),
	WEB_CHART("WebChart"),
	STACKED_BAR_CHART("StackedBarChart"),
	STACKED_COLUMN_CHART("StackedColumnChart"),
	STACKED_AREA_CHART("StackedAreaChart"),
	STACKED_PERCENTAGE_BAR_CHART("StackedPercentageBarChart"),
	STACKED_PERCENTAGE_COLUMN_CHART("StackedPercentageColumnChart"),
	STACKED_WEB_CHART("StackedWebChart"),
	DIAL_GAUGE("DialGauge"),
	LINEAR_GAUGE("LinearGauge"),
	RING_GAUGE("RingGauge"),
	ZONE_GAUGE("ZoneGauge"),
	FORM_EMBED("FormEmbed"),
	EMBED("Embed"),
	WIDGET("Widget"),
	HTML_SNIPPET("HTMLSnippet"),

	STACK_CONTAINER("StackContainer"),
	MENU("Menu"),
	SIGN_IN_FORM("SignInForm"),
	SIGN_UP_FORM("SignUpForm"),
	RESET_PASSWORD_FORM("ResetPasswordForm"),
	CREATE_PASSWORD_FORM("CreatePasswordForm"),
	SET_PASSWORD_FORM("SetPasswordForm"),

	INPUT_BOX("InputBox"),
	DROPDOWN("Dropdown");

	private final String tagName;

	private static final Map<String, ComponentType> BY_TAG = new HashMap<>();

	static
	{
		for (ComponentType ct : values())
		{
			BY_TAG.put(ct.tagName, ct);
		}
	}

	ComponentType(String tagName)
	{
		this.tagName = tagName;
	}

	public String getTagName() { return tagName; }

	public static ComponentType forTag(String tag)
	{
		return BY_TAG.get(tag);
	}

	public static Set<String> allTagNames()
	{
		return BY_TAG.keySet();
	}
}
