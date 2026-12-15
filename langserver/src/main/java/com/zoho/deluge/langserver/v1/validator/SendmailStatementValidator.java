package com.zoho.deluge.langserver.v1.validator;

import java.util.List;
import java.util.Set;

import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.DelugeScriptAnalyser;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.AppSymbolTable;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.CallOrAccessContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.ExpressionContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.IdentifierContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendMailAttachementAssignemntContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendMailBCCAssignemntContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendMailCCAssignemntContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendMailFromAssignemntContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendMailMessageAssignemntContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendMailReplyToAssignemntContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendMailSubjectAssignemntContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendMailToAssignemntContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendmailAssignmentContext;
import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1Parser.SendmailStatementContext;

public class SendmailStatementValidator {

    private SendmailStatementValidator() {
        throw new IllegalStateException("Utility class");
    }

	private static final String SYSTEM_LOGIN_USER_EMAIL_ID = "zoho.loginuserid";
	private static final String SYSTEM_ADMIN_USER_EMAIL_ID = "zoho.adminuserid";

	private static final List<String> SYSTEM_EMAIL_FIELDS = List.of(SYSTEM_LOGIN_USER_EMAIL_ID, SYSTEM_ADMIN_USER_EMAIL_ID);

	public static DataType validate(SendmailStatementContext ctx, DelugeScriptAnalyser scriptAnalyser)
	{
		SendMailFromAssignemntContext fromContext=null;
		SendMailToAssignemntContext toContext=null;
		SendMailCCAssignemntContext ccContext=null;
		SendMailBCCAssignemntContext bccContext=null;
		SendMailReplyToAssignemntContext replyToContext=null;
		SendMailSubjectAssignemntContext subjectContext=null;
		SendMailMessageAssignemntContext messageContext = null;
		SendMailAttachementAssignemntContext attachementContext=null;

        for (SendmailAssignmentContext assignmentContext : ctx.sendmailAssignment()) {
            if (assignmentContext.sendMailFromAssignemnt() != null) {
                fromContext = assignmentContext.sendMailFromAssignemnt();
            } else if (assignmentContext.sendMailToAssignemnt() != null) {
                toContext = assignmentContext.sendMailToAssignemnt();
            } else if (assignmentContext.sendMailCCAssignemnt() != null) {
                ccContext = assignmentContext.sendMailCCAssignemnt();
            } else if (assignmentContext.sendMailBCCAssignemnt() != null) {
                bccContext = assignmentContext.sendMailBCCAssignemnt();
            } else if (assignmentContext.sendMailReplyToAssignemnt() != null) {
                replyToContext = assignmentContext.sendMailReplyToAssignemnt();
            } else if (assignmentContext.sendMailSubjectAssignemnt() != null) {
                subjectContext = assignmentContext.sendMailSubjectAssignemnt();
            } else if (assignmentContext.sendMailMessageAssignemnt() != null) {
                messageContext = assignmentContext.sendMailMessageAssignemnt();
            } else if (assignmentContext.sendMailAttachementAssignemnt() != null) {
                attachementContext = assignmentContext.sendMailAttachementAssignemnt();
            } else {
                scriptAnalyser.visitSendmailAssignment(assignmentContext);
            }
        }
        validateFromMailAddress(ctx, scriptAnalyser, fromContext);

		if(toContext==null)
		{
			scriptAnalyser.addDiagnostics( ctx, "'TO' message is missing for sendmail task");
		}
		else
		{
			List<ExpressionContext> toExpression = toContext.expression();
			validateMailAssignmentExpression(scriptAnalyser, toExpression);
		}

        validateOptionalEmailFields(scriptAnalyser, ccContext, bccContext, replyToContext);
        validateMessageAndSubjectFields(ctx, scriptAnalyser, messageContext, subjectContext);

        if(attachementContext!=null)
		{
            validateMailAttachment(scriptAnalyser, attachementContext);
        }

		return DataType.OBJECT;
	}

    private static void validateMessageAndSubjectFields(SendmailStatementContext ctx, DelugeScriptAnalyser scriptAnalyser, SendMailMessageAssignemntContext messageContext, SendMailSubjectAssignemntContext subjectContext) {
            if(messageContext ==null)
            {
                scriptAnalyser.addDiagnostics(ctx, "'MESSAGE' is missing for sendmail task");
            }
            else
            {
                scriptAnalyser.visit(messageContext.expression());
            }
            if(subjectContext == null)
            {
                scriptAnalyser.addDiagnostics(ctx, "'SUBJECT' message is missing for sendmail task");
            }
            else
            {
            scriptAnalyser.visit(subjectContext.expression());
            }
    }

    private static void validateOptionalEmailFields(DelugeScriptAnalyser scriptAnalyser, SendMailCCAssignemntContext ccContext, SendMailBCCAssignemntContext bccContext, SendMailReplyToAssignemntContext replyToContext) {
        if(ccContext !=null)
        {
            validateMailAssignmentExpression(scriptAnalyser, ccContext.expression());
        }
        if(bccContext !=null)
        {
            validateMailAssignmentExpression(scriptAnalyser, bccContext.expression());
        }
        if(replyToContext !=null)
        {
            validateMailAssignmentExpression(scriptAnalyser, replyToContext.expression());
        }
    }

    private static void validateFromMailAddress(SendmailStatementContext ctx, DelugeScriptAnalyser scriptAnalyser, SendMailFromAssignemntContext fromContext) {
        if(fromContext ==null)
        {
            scriptAnalyser.addDiagnostics(ctx, "'FROM' message is missing for sendmail task");
        }
        else
        {
            DataType fromDataType = scriptAnalyser.visit(fromContext);

            ExpressionContext fromExpression = fromContext.expression();

            if(fromDataType != DataType.STRING && fromDataType != DataType.OBJECT)
            {
                scriptAnalyser.addDiagnostics(fromExpression, "Invalid email address found");
                return;
            }

            if(SYSTEM_EMAIL_FIELDS.contains(fromExpression.getText()))
            {
                return;
            }

            String fromText = fromExpression.getText();
            if(fromText.startsWith("\"") || fromText.startsWith("'"))
            {
                scriptAnalyser.addDiagnostics(fromExpression,
                        "The \"from\" address can only be zoho.adminuserid, zoho.loginuserid, or a verified email address for this script. \"" + fromText.replaceAll("^\"|\"$|^'|'$", "") + "\" may not be accepted at runtime.");
                return;
            }

        }
    }

    private static void validateMailAttachment(DelugeScriptAnalyser scriptAnalyser,
            SendMailAttachementAssignemntContext ctx) {
        List<ParseTree> children = ctx.children;
        if (children == null) {
            return;
        }
        int i = 2;
        while (i < children.size()) {
            ParseTree child = children.get(i);
            if (!(child instanceof TerminalNode)) {
                i++;
                continue;
            }
            int tokenType = ((TerminalNode) child).getSymbol().getType();
            if (tokenType == DelugeV1Parser.COMMA_SYMBOL) {
                i++;
                continue;
            }
            if (tokenType == DelugeV1Parser.VIEW || tokenType == DelugeV1Parser.REPORT) {
                i += 2;
                if (i < children.size() && children.get(i) instanceof ExpressionContext) {
                    ExpressionContext nameExpr = (ExpressionContext) children.get(i++);
                    validateViewOrReportName(scriptAnalyser, nameExpr);
                }
                i += 2;
            } else if (tokenType == DelugeV1Parser.FILE) {
                i += 2;
                if (i < children.size() && children.get(i) instanceof ExpressionContext) {
                    ExpressionContext fileExpr = (ExpressionContext) children.get(i++);
                    DataType dt = scriptAnalyser.visit(fileExpr);
                    if (dt != DataType.STRING && dt != DataType.OBJECT
                            && dt != DataType.LIST && dt != DataType.FILE) {
                        scriptAnalyser.addDiagnostics(fileExpr,
                                "'" + fileExpr.getText() + "' is not a valid file attachment expression");
                    }
                }
            } else if (tokenType == DelugeV1Parser.TEMPLATE) {
                i += 2;

                if (i < children.size() && children.get(i) instanceof IdentifierContext) {
                    i++;
                }

                if (i < children.size() && children.get(i) instanceof TerminalNode
                        && ((TerminalNode) children.get(i)).getSymbol().getType() == DelugeV1Parser.COLON_SYMBOL) {
                    i++;
                    if (i < children.size() && children.get(i) instanceof IdentifierContext) {
                        IdentifierContext formCtx = (IdentifierContext) children.get(i++);
                        validateTemplateFormName(scriptAnalyser, formCtx);
                    }

                    if (i < children.size() && children.get(i) instanceof IdentifierContext) {
                        IdentifierContext recordIdCtx = (IdentifierContext) children.get(i++);
                        DataType dt = scriptAnalyser.visit(recordIdCtx);
                        if (dt != DataType.NUMBER && dt != DataType.OBJECT) {
                            scriptAnalyser.addDiagnostics(recordIdCtx,
                                    "Template record ID must be a numeric expression");
                        }
                    }
                }

                if (i < children.size() && children.get(i) instanceof TerminalNode
                        && ((TerminalNode) children.get(i)).getSymbol().getType() == DelugeV1Parser.AS) {
                    i += 2;
                }
            } else {
                i++;
            }
        }
    }

    private static void validateViewOrReportName(DelugeScriptAnalyser scriptAnalyser, ExpressionContext nameExpr) {
        AppSymbolTable symTable = scriptAnalyser.getAppSymbolTable();
        if (symTable == null) {
            return;
        }
        String name = extractViewOrReportName(nameExpr);
        if (scriptAnalyser.getDocumentURI() != null) {
            symTable.recordViewReference(scriptAnalyser.getDocumentURI(), null, name);
        }
        Set<String> allViewNames = symTable.getAllViewNames();
        if (allViewNames.isEmpty()) {
            return;
        }

        if (!allViewNames.contains(name)) {
            scriptAnalyser.addDiagnostics(nameExpr,
                    "View/report '" + name + "' not found in the application");
        }
    }

    private static String extractViewOrReportName(ExpressionContext nameExpr) {
        if (nameExpr.callOrAccess() != null) {
            CallOrAccessContext callOrAccess = nameExpr.callOrAccess();
            if (callOrAccess.fetchStatement() != null
                    && callOrAccess.fetchStatement().fetchData() != null
                    && callOrAccess.fetchStatement().fetchData().fetchDataSimple() != null
                    && callOrAccess.fetchStatement().fetchData().fetchDataSimple().myFetchEndless() != null) {
                return callOrAccess.fetchStatement().fetchData().fetchDataSimple().myFetchEndless().getText();
            }
            if (callOrAccess.myFetchEndless() != null) {
                return callOrAccess.myFetchEndless().getText();
            }
        }
        return nameExpr.getText();
    }

    private static void validateTemplateFormName(DelugeScriptAnalyser scriptAnalyser, IdentifierContext formCtx) {
        AppSymbolTable symTable = scriptAnalyser.getAppSymbolTable();
        if (symTable == null) {
            return;
        }
        String formName = formCtx.getText();
        scriptAnalyser.recordFormReference(formName);
        if (symTable.getForm(formName) == null) {
            scriptAnalyser.addDiagnostics(formCtx,
                    "Form '" + formName + "' not found in the application");
        }
    }

    private static void validateMailAssignmentExpression(DelugeScriptAnalyser scriptAnalyser,List<ExpressionContext> expression)
	{
        for (ExpressionContext expressionContext : expression) {
            DataType datatype = scriptAnalyser.visit(expressionContext);

            if (ExpressionValidator.isTypedListExpression(expressionContext, scriptAnalyser)) {
                scriptAnalyser.addDiagnostics(expressionContext, "Invalid email address found");
                continue;
            }

            if (datatype == DataType.NUMBER || datatype == DataType.DECIMAL || datatype == DataType.BOOLEAN
                    || datatype == DataType.TIMESTAMP || datatype == DataType.DATE || datatype == DataType.MAP) {
                scriptAnalyser.addDiagnostics(expressionContext, "Invalid email address found");
            }
        }
	}

}
