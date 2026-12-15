package com.zoho.deluge.v1.generator.antlr4.grammar.error;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CommonToken;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.TokenStream;
import org.antlr.v4.runtime.atn.ATNState;
import org.antlr.v4.runtime.atn.AtomTransition;
import org.antlr.v4.runtime.atn.RuleTransition;
import org.antlr.v4.runtime.atn.Transition;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Lexer;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;

public class DelugeParserSyntaxErrorListener extends BaseErrorListener {
	private final static Map<Integer, String> EXPECTED_PARSER_TOKENS = new HashMap<>();
	public  final static Map<Integer, String> EXPECTED_LEXER_TOKENS = new HashMap<>();
	private final static Set<Integer> NEW_LINE_RULES = new HashSet<>();
	static
	{
		NEW_LINE_RULES.add(DelugeV1Parser.RULE_statement);
		NEW_LINE_RULES.add(DelugeV1Parser.RULE_invokeurlAssignment);
		NEW_LINE_RULES.add(DelugeV1Parser.RULE_pushnotificationAssignment);
		NEW_LINE_RULES.add(DelugeV1Parser.RULE_sendmailAssignment);
		NEW_LINE_RULES.add(DelugeV1Parser.RULE_sendsmsAssignment);
		NEW_LINE_RULES.add(DelugeV1Parser.RULE_executeshellscriptAssignment);
		NEW_LINE_RULES.add(DelugeV1Parser.RULE_invokeapiAssignment);
		NEW_LINE_RULES.add(DelugeV1Parser.RULE_queueAssignment);
		NEW_LINE_RULES.add(DelugeV1Parser.RULE_ziaAssignment);

		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_delugefunction ,"deluge function");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_functionNamespace ,"namespace");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_functionName ,"function name");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_functionReturnDatatype ,"return datatype");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_parameters ,"parameters");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_parameter ,"parameter");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_parameterDatatype ,"parameter datatype");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_statementBlock ,"statement block");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_statement ,"statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_assignmentStatement ,"assignment statement ");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_shortHandOperations ,"short hand operator");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendmailStatement ,"sendmail statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendmailAssignment ,"sendmail parameter values");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendMailFromAssignemnt ,"from value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendMailToAssignemnt ,"to value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendMailCCAssignemnt ,"cc value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendMailBCCAssignemnt ,"bcc value ");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendMailReplyToAssignemnt ,"reply to value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendMailSubjectAssignemnt ," subject value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendMailMessageAssignemnt ,"message value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendMailAttachementAssignemnt ,"attachement value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendMailLanguageAssignemnt ,"language value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendMailContentTypeAssignemnt ,"content type value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendMailTrimTagAssignemnt ,"trim tags value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendsmsStatement ,"sendsms statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendsmsAssignment ,"sendsms parameter values ");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendsmsToAssignment ,"to value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendsmsMessageAssignment ,"message value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_sendsmsConnectionAssignment ,"connection value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeurlStatement ,"invokeurl statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeurlTask ,"invokeurl task");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeurlAssignment ,"invokeurl parameter values");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeurlUrlAssignment ,"url value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeurlTypeAssignment ,"type value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeurlParametersAssignment ,"parameters value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeurlHeaderAssignment ,"headers value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeurlDetailedAssignment ,"detailed value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeurlFilesAssignment ,"files value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeurlConnectionAssignment ,"connection value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeurlContentTypeAssignment ,"content-type value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeurlResponseDecodingAssignment ,"response-decoding value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeurlResponseFormatAssignment ,"response-format value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeurlUseraccessAssignment ,"useraccess value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeIntegrationAssignment ,"invokeintegration parameter values");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeIntegrationStatement ,"invokeintegration statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeIntegrationTask ,"invokeintegration task");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_urlContent ,"url content");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeIntegrationServiceAssignment ,"service value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeIntegrationPathAssignment ,"path value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeIntegrationBodyDetails ,"body details");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeIntegrationBodyAssignment ,"body value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeIntegrationBodyTypeAssignment ,"body-type value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_pushnotificationStatement ,"pushnotification statement ");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_pushnotificationAssignment ,"pushnotification parameter values");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_pushnotificationToAssignment ,"to value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_pushnotificationTitleAssingment ,"title");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_pushnotificationMessageAssignment ,"message value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_connectionExpression ,"connection name");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_fetchEndless ,"dotted identifier");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_debuggerStatement ,"debugger statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_throwsStatement ,"throws statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_cancelSubmitStatement ,"cancel submit statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_ifStatement ,"if statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_forEachStatement ,"for statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_tryCatchStatement ,"try catch statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_breakStatement ,"break statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_continueStatement ,"continue statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_returnStatement ,"return statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_functionCallStatement ,"function call statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_executeshellscriptStatement ,"executeshellscript statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_executeshellscriptTask ,"executeshellscript task");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_executeshellscriptAssignment ,"executeshellscript parameter values");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_executeshellscriptFileAssignment ,"file value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_executeshellscriptArgumentsAssignment ,"arguments value");

		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_expression,"expression");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_bracketExpression,"expression");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_constantExpression,"constant expression");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_collectionExpression,"collection expression");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_identifier,"identifier");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_functionCall,"function call");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_nfsFunctionCall,"function call");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_boundaryPhrase,"expression");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_datatypes,"datatype");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_datatypes,"collective datatype");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_datatypes,"primitive datatype");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_duration,"'week','month','year'");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_durations,"'days','weeks','months','years'");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_period,"'next','last'");

		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeapiStatement, "invokeapi statement");
        EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeapiTask, "invokeapi task");
        EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeapiAssignment, "invokeapi parameter values");
        EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeapiServiceAssignment, "service value");
        EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeapiPathAssignment, "path value");
        EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_invokeapiBodyAssignment, "body value");

		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_ziaStatement, "zia statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_ziaTask, "zia task");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_ziaAssignment, "zia parameter values");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_ziaMessageAssignment, "message value");

		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_queueFunctionAssignment, "function value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_queueTagAssignment, "tag value");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_queueStatement, "queue statement");
		EXPECTED_PARSER_TOKENS.put(DelugeV1Parser.RULE_queueAssignment, "queue parameter values");

		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.NULL_CONSTANT,"'null'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.BOOLEAN_CONSTANT,"'true'/'false'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.DOUBLE_QOUTE_CONSTANT,"text");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.SINGLE_QOUTE_CONSTANT,"date/date-time");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.DECIMAL_NUMBER_CONSTANT,"decimal number");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.WHOLE_NUMBER_CONSTANT,"number");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.VOID_DATATYPE,"'void'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.INT_DATATYPE,"'int'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.FLOAT_DATATYPE,"'float'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.STRING_DATATYPE,"'string'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.BOOLEAN_DATATYPE,"'bool'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.MAP_DATATYPE,"'map'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.LIST_DATATYPE,"'list'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.DATE_DATATYPE,"'date'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.DATETIME_DATATYPE,"'datetime'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.COLLECTION_DATATYPE,"'collection'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.SENDMAIL,"'sendmail'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.SENDSMS,"'sendsms'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.INVOKEURL,"'invokeurl'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.INVOKEAPI, "'invokeapi'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.PUSHNOTIFICATION,"'pushnotification'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.FROM,"'from'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.TO,"'to'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.CC,"'cc'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.BCC,"'bcc'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.REPLY,"'reply'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.SUBJECT,"'subject'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.MESSAGE,"'message'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.ATTACHMENTS,"'attachements'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.LANGUAGE,"'language'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.CONTENT,"'content'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.CONNECTION,"'connection'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.TYPE,"'type'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.TRIM,"'trim'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.TAGS,"'tags'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.URL,"'url'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.FILES,"'files'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.PARAMETERS,"'parameters'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.HEADERS,"'headers'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.DETAILED,"'detailed'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.RESPONSE,"'response'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.FORMAT,"'format'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.DECODING,"'decoding'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.VIEW,"'view'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.REPORT,"'report'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.FILE_TYPES,"file type");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.GET,"get method");
        EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.POST,"post method");
        EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.PUT,"put method");
        EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.DELETE,"delete method");
        EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.PATCH,"patch method");
        EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.HEAD,"head method");
        EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.OPTIONS,"options method");
        EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.FILE,"'file'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.THROWS,"'throws'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.INFO,"'info'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.ALERT,"'alert'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.CANCEL,"'cancel'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.SUBMIT,"'submit'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.IF,"'if'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.ELSE,"'else'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.FOR,"'for'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.EACH,"'each'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.INDEX,"'index'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.TRY,"'try'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.CATCH,"'catch'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.RETURN,"'return'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.BREAK,"'break'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.CONTINUE,"'continue'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.IN,"'in'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.AS,"'as'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.IS,"'is'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.NOT,"'not'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.AGO,"'ago'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.THIS,"'this'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.WEEK,"'week'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.MONTH,"'month'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.YEAR,"'year'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.DAYS,"'days'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.WEEKS,"'weeks'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.MONTHS,"'months'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.YEARS,"'years'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.NEXT,"'next'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.LAST,"'last'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.IDENTIFIER,"identifier");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.NOT_SYMBOL,"'!'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.ADDITION_SYMBOL,"'+'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.SUBTRACTION_SYMBOL,"'-'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.MULTIPLICATION_SYMBOL,"'*'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.DIVISION_SYMBOL,"'/'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.MODULO_SYMBOL,"'%'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.DOUBLE_OR_SYMBOL,"'||'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.DOUBLE_AND_SYMBOL,"'&&'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.GREATER_THAN_EQUALS_SYMBOL,"'>='");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.LESSER_THAN_EQUALS_SYMBOL,"'<='");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.GREATER_THAN_SYMBOL,"'>'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.LESSER_THAN_SYMBOL,"'<'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.NOT_EQUALS_SYMBOL,"'!='");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.DOUBLE_EQUALS_SYMBOL,"'=='");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.EQUALS_SYMBOL,"'='");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.DOT_SYMBOL,"'.'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.COMMA_SYMBOL,"','");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.COLON_SYMBOL,"':'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.SEMICOLON_SYMBOL,"';'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.OPEN_PARANTHESIS_SYMBOL,"'('");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.CLOSE_PARANTHESIS_SYMBOL,"')'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.OPEN_CURLY_BRACE_SYMBOL,"'{'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.CLOSE_CURLY_BRACE_SYMBOL,"'}'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.OPEN_SQUARE_BRACE_SYMBOL,"'['");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.CLOSE_SQUARE_BRACE_SYMBOL,"']'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.BLOCK_COMMENT,"'block comment'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.EOL_COMMENT,"'comment'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Lexer.EXECUTESHELLSCRIPT,"'executeshellscript'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Parser.INVOKEINTEGRATION, "'invokeintegration'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Parser.SERVICE, "'service'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Parser.PATH, "'path'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Parser.BODY, "'body'");
		EXPECTED_LEXER_TOKENS.put(DelugeV1Parser.USERACCESS, "'useraccess'");
	}
	public static class DelugeExceptionMessageDetails
	{
		int line=-1;
		int charPosition=-1;
		Set<String> expectedTokens = new HashSet<>();
		String foundToken;
		public void addExpectedToken(String token)
		{
			if(token!=null)
			{
				expectedTokens.add(token);
			}
		}
		public String getMessage()
		{
			String message="Syntax error. ";

			if (!expectedTokens.isEmpty()) {
				String[] expectedGrammarRulesArray = expectedTokens.toArray(new String[0]);
				int i = 0;
				StringBuilder listString = new StringBuilder(expectedGrammarRulesArray[i++]);
				if (expectedGrammarRulesArray.length > 1) {
					while (i < expectedGrammarRulesArray.length - 1) {
						listString.append(',');
						listString.append(expectedGrammarRulesArray[i++]);
					}
					listString.append(" or ");
					listString.append(expectedGrammarRulesArray[i]);
				}
				message += String.format("Expecting %s. ", listString.toString());
			}

			if(foundToken!=null)
			{
				message+=String.format("Found '%s'.",foundToken);
			}
			return message;
		}
		public String toString()
		{
			return this.line+"::"+this.charPosition+"::"+this.expectedTokens+"::"+this.foundToken;
		}
	}
	public static int i=0;
	public void addExpectedTransitionTokens(ATNState currentState,Set<ATNState> visitedState,DelugeExceptionMessageDetails exceptionMessageDetails, boolean throwErrorIfNonTokenTransitionOccures)
	{
		i=i+1;
		if(visitedState.add(currentState))
		{
			for (int i = 0; i < currentState.getNumberOfTransitions(); i++)
			{
				Transition transition = currentState.transition(i);

				if (transition instanceof RuleTransition)
				{
					if(throwErrorIfNonTokenTransitionOccures)
					{
						throw new RuntimeException();
					}
					try
					{
						addExpectedTransitionTokens(transition.target, visitedState,exceptionMessageDetails, true);
					}
					catch(RuntimeException ex)
					{
						exceptionMessageDetails.addExpectedToken(EXPECTED_PARSER_TOKENS.get(((RuleTransition) transition).ruleIndex));
					}
				}
				else if (transition instanceof AtomTransition)
				{
					exceptionMessageDetails.addExpectedToken(EXPECTED_LEXER_TOKENS.get(((AtomTransition) transition).label));
				}
				else if (transition.isEpsilon())
				{
					addExpectedTransitionTokens(transition.target, visitedState,exceptionMessageDetails, throwErrorIfNonTokenTransitionOccures);
				}
			}
		}
		i=i-1;
	}
	public void calculateErrorPosition(DelugeExceptionMessageDetails exceptionMessageDetails,DelugeV1Parser DelugeV1Parser)
	{
		if(exceptionMessageDetails.expectedTokens.contains("';'") && DelugeV1Parser.getCurrentToken()!=null)
		{
			int previousTokenIndex=DelugeV1Parser.getCurrentToken().getTokenIndex()-1;
			TokenStream tokenStream = DelugeV1Parser.getTokenStream();
			while(previousTokenIndex>=0)
			{
				Token previousToken = tokenStream.get(previousTokenIndex);
				if(previousToken.getChannel()!=Token.HIDDEN_CHANNEL)
				{
					exceptionMessageDetails.charPosition=previousToken.getCharPositionInLine();
					exceptionMessageDetails.line=(previousToken.getLine());
					break;
				}
				previousTokenIndex--;
			}
		}
	}

	@Override
	public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line, int charPositionInLine, String msg, RecognitionException e)
	{
		DelugeExceptionMessageDetails exceptionMessageDetails=new DelugeExceptionMessageDetails();
		exceptionMessageDetails.charPosition=charPositionInLine;
		exceptionMessageDetails.line=line;
		exceptionMessageDetails.foundToken=(offendingSymbol!=null)?((CommonToken)offendingSymbol).getText():null;
		addExpectedTransitionTokens(recognizer.getATN().states.get(recognizer.getState()),new HashSet<>(),exceptionMessageDetails,false);

		calculateErrorPosition(exceptionMessageDetails, (DelugeV1Parser) recognizer);
		throw new DelugeSyntaxError(exceptionMessageDetails.getMessage(), exceptionMessageDetails.line, exceptionMessageDetails.charPosition,exceptionMessageDetails.line,exceptionMessageDetails.charPosition);
	}
}
