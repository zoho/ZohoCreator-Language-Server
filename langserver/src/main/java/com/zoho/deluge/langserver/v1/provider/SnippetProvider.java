package com.zoho.deluge.langserver.v1.provider;

import org.eclipse.lsp4j.CompletionItem;
import org.eclipse.lsp4j.CompletionItemKind;
import org.eclipse.lsp4j.InsertTextFormat;

public class SnippetProvider {

	public enum snippetCompletions
	{
		WEBHOOK("webhook","${1:<variable>} = invokeurl\n[\n\turl: ${2:<TEXT>}\n\ttype: ${3|GET,POST,PUT,DELETE|}\n\tparameters: ${4:<OBJECT>}\n\theaders: ${0:<KEY-VALUE>}\n];"),
		INVOKE_URL("invokeurl","${1:<variable>} = invokeurl\n[\n\turl: ${2:<TEXT>}\n\ttype: ${3|GET,POST,PUT,DELETE|}\n\tparameters: ${4:<OBJECT>}\n\theaders: ${0:<KEY-VALUE>}\n];"),
		SEND_MAIL("sendmail","sendmail\n[\n\tfrom: ${1:<expression>}\n\tto: ${2:<expression>}\n\tsubject: ${3:<expression>}\n\tmessage: ${0:<expression>}\n]"),

		INSERT_VALUE_INTO_COLLECTION("insert values into collection","${1:<collection>}.insert(${2:<expression>});"),
		UPDATE_VALUES_IN_COLLECTION("update values in collection","${1:<collection>}.update(${2:<key/index>},${3:<expression>});"),
		DELETE_VALUE_FROM_COLLECTION("delete value from collection","${1:<collection>}.delete(${2:<expression>})"),
		GET_VALUE_FROM_COLLECTION("get value from collection","${1:<collection>}.get(${2:<expression>});"),

		CREATE_COLLECTION("create Collection","${1:<variable>} = Collection();"),
		SET_VARIABLE("set variable","${1:<variable>} = ${2:<expression>};"),
		INFO("info","info ${1:<expression>};"),

		FOR_EACH_ELEMENT("for each element","for each ${1:<myVariable>} in ${2:<collection>}\n{\n}"),

		IF_STATEMENT("if","if ( ${1:<variable>} ${2:<opr>} ${3:<expression>} ) \n{\n\t$4\n}"),
		ELSEIF_STATEMENT("else if","else if ( ${1:<variable>} ${2:<opr>} ${3:<expression>} ) \n{\n\t$4\n}"),
		ELSE_STATEMENT("else","else \n{\n\t$1\n}");

		private final String label;
		private final String insertText;

        snippetCompletions(String label, String insertText) {
			this.label = label;
			this.insertText = insertText;
		}
		public String getLabel() {
			return label;
		}
		public CompletionItem getCompletionItem() {
			CompletionItem completionItem = new CompletionItem();
			completionItem.setLabel(label);
			completionItem.setInsertText(insertText);
			completionItem.setKind(CompletionItemKind.Snippet);
			completionItem.setInsertTextFormat(InsertTextFormat.Snippet);
			return completionItem;
		}
	}
}
