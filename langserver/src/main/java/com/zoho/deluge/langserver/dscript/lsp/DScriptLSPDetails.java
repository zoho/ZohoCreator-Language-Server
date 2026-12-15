package com.zoho.deluge.langserver.dscript.lsp;

import com.zoho.deluge.langserver.dscript.model.ComponentNode;
import com.zoho.deluge.langserver.dscript.model.PageComponentBean;
import com.zoho.deluge.langserver.dscript.model.PageParameter;
import com.zoho.deluge.langserver.dscript.model.ScriptReference;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DScriptLSPDetails
{
	private final List<ComponentNode> components;
	private final List<DScriptDiagnostic> diagnostics;
	private Map<String, PageComponentBean> pageElements = Collections.emptyMap();
	private List<PageParameter> pageParameters = Collections.emptyList();
	private List<ScriptReference> scriptReferences = Collections.emptyList();

	public DScriptLSPDetails(List<ComponentNode> components, List<DScriptDiagnostic> diagnostics)
	{
		this.components  = components  != null ? components  : new ArrayList<>();
		this.diagnostics = diagnostics != null ? diagnostics : new ArrayList<>();
	}

	public List<ComponentNode> getComponents()  { return components; }
	public List<DScriptDiagnostic> getDiagnostics() { return diagnostics; }

	public void setPageElements(Map<String, PageComponentBean> pageElements)
	{
		this.pageElements = pageElements != null
				? Collections.unmodifiableMap(new LinkedHashMap<>(pageElements))
				: Collections.emptyMap();
	}

	public Map<String, PageComponentBean> getPageElements() { return pageElements; }

	public void setPageParameters(List<PageParameter> pageParameters)
	{
		this.pageParameters = pageParameters != null
				? Collections.unmodifiableList(new ArrayList<>(pageParameters))
				: Collections.emptyList();
	}

	public List<PageParameter> getPageParameters() { return pageParameters; }

	public void setScriptReferences(List<ScriptReference> scriptReferences)
	{
		this.scriptReferences = scriptReferences != null
				? Collections.unmodifiableList(new ArrayList<>(scriptReferences))
				: Collections.emptyList();
	}

	public List<ScriptReference> getScriptReferences() { return scriptReferences; }

	public boolean hasErrors()
	{
		return diagnostics.stream().anyMatch(d -> d.getSeverity() == DScriptDiagnostic.Severity.ERROR);
	}

	public boolean isValid() { return !hasErrors(); }
}
