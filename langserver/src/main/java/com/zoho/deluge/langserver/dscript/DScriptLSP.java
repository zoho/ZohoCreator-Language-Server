package com.zoho.deluge.langserver.dscript;

import com.zoho.deluge.langserver.dscript.exception.DScriptParseException;
import com.zoho.deluge.langserver.dscript.lsp.DScriptDiagnostic;
import com.zoho.deluge.langserver.dscript.lsp.DScriptLSPDetails;
import com.zoho.deluge.langserver.dscript.lsp.DScriptValidator;
import com.zoho.deluge.langserver.dscript.model.ComponentNode;
import com.zoho.deluge.langserver.dscript.model.DScriptNode;
import com.zoho.deluge.langserver.dscript.model.PageComponentBean;
import com.zoho.deluge.langserver.dscript.model.PageParameter;
import com.zoho.deluge.langserver.dscript.model.ScriptReference;
import com.zoho.deluge.langserver.dscript.parser.DScriptParser;
import com.zoho.deluge.langserver.dscript.parser.DScriptTransformer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class DScriptLSP
{
	private static final Logger LOGGER = Logger.getLogger(DScriptLSP.class.getName());

	private DScriptLSP() {}

	public static DScriptLSPDetails analyze(String content)
	{
		if (content == null || content.isBlank())
		{
			List<DScriptDiagnostic> diag = new ArrayList<>();
			diag.add(new DScriptDiagnostic(DScriptDiagnostic.Severity.ERROR, "File is empty", 1, 0));
			return new DScriptLSPDetails(Collections.emptyList(), diag);
		}

		List<DScriptDiagnostic> diagnostics = new ArrayList<>();

		if (content.contains("{/*"))
		{
			diagnostics.add(new DScriptDiagnostic(DScriptDiagnostic.Severity.ERROR,
					"JSX comments ({/* */}) are forbidden in DScript files — a single comment fails the entire render", 1, 0));
		}
		if (content.contains("<!--"))
		{
			diagnostics.add(new DScriptDiagnostic(DScriptDiagnostic.Severity.ERROR,
					"HTML comments (<!-- -->) are forbidden in DScript files — a single comment fails the entire render", 1, 0));
		}

		if (content.replace("{/*", "").contains("/*"))
		{
			diagnostics.add(new DScriptDiagnostic(DScriptDiagnostic.Severity.ERROR,
					"Block comments (/* */) are forbidden in DScript files — a single comment fails the entire render", 1, 0));
		}

		List<DScriptNode> nodes;
		try
		{
			nodes = new DScriptParser(content).parse();
		}
		catch (DScriptParseException e)
		{
			LOGGER.log(Level.WARNING, "DScript parse error", e);
			diagnostics.add(new DScriptDiagnostic(DScriptDiagnostic.Severity.ERROR, e.getMessage(), 1, 0));
			return new DScriptLSPDetails(Collections.emptyList(), diagnostics);
		}

		List<PageParameter> pageParams = new ArrayList<>();
		List<ScriptReference> scriptRefs = new ArrayList<>();
		Map<String, PageComponentBean> elementMap = DScriptValidator.validate(nodes, diagnostics, pageParams, scriptRefs);

		List<ComponentNode> components;
		try
		{
			components = DScriptTransformer.convertNodesToComponents(nodes, Collections.emptyList());
		}
		catch (Exception e)
		{
			LOGGER.log(Level.WARNING, "DScript transform error", e);
			components = Collections.emptyList();
		}

		DScriptLSPDetails details = new DScriptLSPDetails(components, diagnostics);
		details.setPageElements(elementMap);
		details.setPageParameters(pageParams);
		details.setScriptReferences(scriptRefs);
		return details;
	}
}
