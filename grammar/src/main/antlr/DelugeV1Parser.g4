parser grammar DelugeV1Parser;

import DelugeV1ExpressionParser;

options {
	tokenVocab=DelugeV1Lexer;
	}

delugefunction : functionReturnDatatype (functionNamespace DOT_SYMBOL)? functionName OPEN_PARANTHESIS_SYMBOL parameters? CLOSE_PARANTHESIS_SYMBOL statementBlock EOF
|functionReturnDatatype (functionNamespace DOT_SYMBOL)? functionName OPEN_PARANTHESIS_SYMBOL parameters? CLOSE_PARANTHESIS_SYMBOL {notifyErrorListeners("Missing {} following function declaration");}
;

functionNamespace : fetchEndless;

functionName: identifier;

functionReturnDatatype : identifier;

parameters : parameter (COMMA_SYMBOL parameter)*;

parameter : parameterDatatype identifier ((EQUALS_SYMBOL|AS) expression)?;

parameterDatatype
	: collectiveDatatypes COLON_SYMBOL primitiveDatatypes
	| identifier
	;

statementBlock : OPEN_CURLY_BRACE_SYMBOL statement* (cancelSubmitStatement (breakStatement | continueStatement)?)? CLOSE_CURLY_BRACE_SYMBOL

               ;

statements:statement* cancelSubmitStatement? EOF;

workflow : statement* cancelSubmitStatement?;

statement
	: assignmentStatement
	| sendmailStatement
	| sendsmsStatement
	| pushnotificationStatement
	| invokeurlStatement
	| invokeIntegrationStatement
	| debuggerStatement
	| throwsStatement
	| throwStatement
	| ifStatement
	| forEachStatement
	| tryCatchStatement
	| breakStatement
	| continueStatement
	| returnStatement
	| functionCallStatement
	| executeshellscriptStatement
    | invokeapiStatement
	| ziaStatement
	| mcpStatement
    | queueStatement
    | clientTasks
    | shareUnShareTask
    | insertTaskStatement
    | deleteStatement
    | fetchStatement
    | updateMultiColumnStatement
    | ftpStatement
    | sftpStatement
    | comment
	;

comment : EOL_COMMENT | BLOCK_COMMENT | VISUAL_COMMENT;

assignableTask
	: insertTask
	| invokeurlTask
	| invokeapiTask
	| invokeIntegrationStatement
	| deleteStatement
	| clientTasks
	| ftpTask
	| sftpTask
	| ziaTask
	| mcpTask
  	| encryptionTask
  	| decryptionTask
	;

insertTaskStatement : insertTask SEMICOLON_SYMBOL?;

insertTask : INSERT INTO fetchEndless OPEN_SQUARE_BRACE_SYMBOL addRecordTask+ CLOSE_SQUARE_BRACE_SYMBOL;

addRecordTask : fetchEndless EQUALS_SYMBOL expression ;

assignmentStatement
    : fetchEndless shortHandOperations? EQUALS_SYMBOL (assignableTask|expression) (SEMICOLON_SYMBOL | {notifyErrorListeners($start,"Expecting ';' at the end of statement",new DelugeRecognitionException());})
    | error=fetchEndless shortHandOperations? EQUALS_SYMBOL (SEMICOLON_SYMBOL | CLOSE_CURLY_BRACE_SYMBOL | EOF) {notifyErrorListeners($start,"Expecting an expression to be assigned to the variable",new DelugeRecognitionException());}
    ;

shortHandOperations
	: ADDITION_SYMBOL
	| SUBTRACTION_SYMBOL
	| MULTIPLICATION_SYMBOL
	| DIVISION_SYMBOL
	| MODULO_SYMBOL
	;

sendmailStatement : SENDMAIL OPEN_SQUARE_BRACE_SYMBOL sendmailAssignment+ CLOSE_SQUARE_BRACE_SYMBOL SEMICOLON_SYMBOL? |
                    SENDMAIL OPEN_PARANTHESIS_SYMBOL sendmailAssignment+ CLOSE_PARANTHESIS_SYMBOL SEMICOLON_SYMBOL? ;

sendmailAssignment
	: sendMailFromAssignemnt
	| sendMailToAssignemnt
	| sendMailCCAssignemnt
	| sendMailBCCAssignemnt
	| sendMailReplyToAssignemnt
	| sendMailSubjectAssignemnt
	| sendMailMessageAssignemnt
	| sendMailAttachementAssignemnt
	| sendMailLanguageAssignemnt
	| sendMailContentTypeAssignemnt
	| sendMailTrimTagAssignemnt
	| sendMailInvalidAssignemt
	;

sendMailFromAssignemnt	: FROM COLON_SYMBOL expression;

sendMailToAssignemnt	: TO COLON_SYMBOL expression (COMMA_SYMBOL expression)*;

sendMailCCAssignemnt	: CC COLON_SYMBOL expression (COMMA_SYMBOL expression)*;

sendMailBCCAssignemnt	: BCC COLON_SYMBOL expression (COMMA_SYMBOL expression)*;

sendMailReplyToAssignemnt	: REPLY TO COLON_SYMBOL expression (COMMA_SYMBOL expression)*;

sendMailSubjectAssignemnt	: SUBJECT COLON_SYMBOL expression;

sendMailMessageAssignemnt	: MESSAGE COLON_SYMBOL expression;

sendMailAttachementAssignemnt	: ATTACHMENTS COLON_SYMBOL (((((VIEW|REPORT) COLON_SYMBOL  expression AS FILE_TYPES) | (FILE COLON_SYMBOL expression) | (TEMPLATE COLON_SYMBOL identifier (COLON_SYMBOL  identifier identifier)? AS FILE_TYPES))
		(COMMA_SYMBOL (((VIEW|REPORT) COLON_SYMBOL  expression AS FILE_TYPES) | (FILE COLON_SYMBOL expression)| (TEMPLATE COLON_SYMBOL identifier (COLON_SYMBOL  identifier identifier)? AS FILE_TYPES)))*));

sendMailLanguageAssignemnt	: LANGUAGE COLON_SYMBOL identifier;

sendMailContentTypeAssignemnt	: CONTENT TYPE COLON_SYMBOL identifier identifier?;

sendMailTrimTagAssignemnt	: TRIM TAGS COLON_SYMBOL BOOLEAN_CONSTANT;

sendMailInvalidAssignemt : IDENTIFIER (COLON_SYMBOL expression)? {notifyErrorListeners($start,"Invalid Field '{0}', Expecting values for one or more parameters",new DelugeRecognitionException(DelugeRecognitionException.ErrorReference.SENDMAIL));}
                         ;

sendsmsStatement : SENDSMS OPEN_SQUARE_BRACE_SYMBOL sendsmsAssignment+ CLOSE_SQUARE_BRACE_SYMBOL SEMICOLON_SYMBOL?;

sendsmsAssignment
	: sendsmsFromAssigment
	| sendsmsToAssignment
	| sendsmsMessageAssignment
	| sendsmsConnectionAssignment
	;

sendsmsFromAssigment : FROM COLON_SYMBOL expression;

sendsmsToAssignment	: TO COLON_SYMBOL expression (COMMA_SYMBOL expression)*;

sendsmsMessageAssignment : MESSAGE COLON_SYMBOL expression;

sendsmsConnectionAssignment : CONNECTION COLON_SYMBOL (connectionExpression);

invokeurlStatement : invokeurlTask SEMICOLON_SYMBOL?;

invokeurlTask :(fetchEndless DOT_SYMBOL)? INVOKEURL OPEN_SQUARE_BRACE_SYMBOL invokeurlAssignment+ CLOSE_SQUARE_BRACE_SYMBOL;

invokeurlAssignment
	: urlContent
	| invokeurlTypeAssignment
	| invokeurlParametersAssignment
	| invokeurlHeaderAssignment
	| invokeurlDetailedAssignment
	| invokeurlFilesAssignment
	| invokeurlResponseFormatAssignment
	| invokeurlContentTypeAssignment
	| invokeurlResponseDecodingAssignment
	| invokeurlConnectionAssignment
	| invokeurlBodyAssignment
	| invokeurlUseraccessAssignment
	| invokeurlCommentAssignment

	;

invokeurlCommentAssignment : comment {notifyErrorListeners($start,"Comments are not supported inside invokeurl blocks. Found '{0}'",new DelugeRecognitionException(DelugeRecognitionException.ErrorReference.INVOKE_URL));}
;
httpMethods
    : GET
    | POST
    | PUT
    | DELETE
    | PATCH
    | HEAD
    | OPTIONS
    ;

invokeurlUrlAssignment :URL COLON_SYMBOL expression;

invokeurlTypeAssignment : TYPE COLON_SYMBOL (httpMethods | IDENTIFIER {notifyErrorListeners($start,"Invalid HTTP method '{0}' detected. Supported methods: GET, PUT, POST, HEAD, OPTIONS, DELETE.",new DelugeRecognitionException(DelugeRecognitionException.ErrorReference.INVOKE_URL));})
                        ;

invokeurlParametersAssignment : PARAMETERS COLON_SYMBOL expression;

invokeurlHeaderAssignment : HEADERS COLON_SYMBOL expression;

invokeurlDetailedAssignment : DETAILED COLON_SYMBOL expression;

invokeurlFilesAssignment : FILES COLON_SYMBOL expression;

invokeurlConnectionAssignment : CONNECTION COLON_SYMBOL connectionExpression;

invokeurlUseraccessAssignment : USERACCESS COLON_SYMBOL BOOLEAN_CONSTANT;

invokeurlUserAssignment : USER  COLON_SYMBOL INVOKEAPI_USER;

invokeurlContentTypeAssignment : CONTENT SUBTRACTION_SYMBOL TYPE COLON_SYMBOL expression;

invokeurlResponseDecodingAssignment : RESPONSE SUBTRACTION_SYMBOL DECODING COLON_SYMBOL expression;

invokeurlResponseFormatAssignment : RESPONSE SUBTRACTION_SYMBOL FORMAT COLON_SYMBOL expression;

invokeurlBodyAssignment :BODY COLON_SYMBOL expression;

invokeurlInvalidAssignment: identifier COLON_SYMBOL expression  {notifyErrorListeners($start,"Invalid InvokeUrl Assignment, Found '{0}' ",new DelugeRecognitionException(DelugeRecognitionException.ErrorReference.INVOKE_URL));}
;
invokeapiInvalidAssignment: identifier COLON_SYMBOL expression  {notifyErrorListeners($start,"Invalid InvokeApi Assignment, Found '{0}' ",new DelugeRecognitionException(DelugeRecognitionException.ErrorReference.INVOKE_API));}
;

invokeIntegrationStatement : invokeIntegrationTask SEMICOLON_SYMBOL?;

invokeIntegrationTask : INVOKEINTEGRATION OPEN_SQUARE_BRACE_SYMBOL invokeIntegrationAssignment+ CLOSE_SQUARE_BRACE_SYMBOL;

invokeIntegrationAssignment
	: urlContent
	| invokeurlTypeAssignment
	| invokeurlParametersAssignment
	| invokeurlHeaderAssignment
	| invokeIntegrationBodyDetails
	| invokeurlResponseFormatAssignment
	| invokeurlConnectionAssignment
	| invokeurlInvalidAssignment
	;

urlContent : invokeurlUrlAssignment | serviceAndPathAssignment;

serviceAndPathAssignment :invokeIntegrationServiceAssignment invokeIntegrationPathAssignment?;

invokeIntegrationServiceAssignment :SERVICE COLON_SYMBOL expression;

invokeIntegrationPathAssignment :PATH COLON_SYMBOL expression;

invokeIntegrationBodyDetails :invokeIntegrationBodyTypeAssignment | invokeIntegrationBodyAssignment ;

invokeIntegrationBodyTypeAssignment :BODY SUBTRACTION_SYMBOL TYPE COLON_SYMBOL expression;

invokeIntegrationBodyAssignment :BODY COLON_SYMBOL expression;

pushnotificationStatement
	:PUSHNOTIFICATION OPEN_SQUARE_BRACE_SYMBOL pushnotificationAssignment+ CLOSE_SQUARE_BRACE_SYMBOL SEMICOLON_SYMBOL?;

pushnotificationAssignment
	: pushnotificationToAssignment
	| pushnotificationTitleAssingment
	| pushnotificationMessageAssignment
	| pushnotificationViewAssingment
	;

pushnotificationToAssignment : TO COLON_SYMBOL expression (COMMA_SYMBOL expression)*;

pushnotificationTitleAssingment : TITLE COLON_SYMBOL expression;

pushnotificationMessageAssignment : MESSAGE COLON_SYMBOL expression;

pushnotificationViewAssingment : VIEW COLON_SYMBOL expression;

executeshellscriptStatement : executeshellscriptTask SEMICOLON_SYMBOL?;

executeshellscriptTask :(fetchEndless DOT_SYMBOL)? EXECUTESHELLSCRIPT OPEN_SQUARE_BRACE_SYMBOL executeshellscriptAssignment+ CLOSE_SQUARE_BRACE_SYMBOL;

executeshellscriptAssignment
	: executeshellscriptFileAssignment
	| executeshellscriptArgumentsAssignment
	;

executeshellscriptFileAssignment :FILE COLON_SYMBOL expression;

executeshellscriptArgumentsAssignment : ARGUMENTS COLON_SYMBOL expression;

connectionExpression : identifier|DOUBLE_QOUTE_CONSTANT;

fetchEndless : identifier (DOT_SYMBOL memberIdentifier)*;

debuggerStatement : (INFO|ALERT) (assignableTask | expression) SEMICOLON_SYMBOL;

throwsStatement : THROWS expression SEMICOLON_SYMBOL;

throwStatement : THROW expression SEMICOLON_SYMBOL;

cancelSubmitStatement : CANCEL (SUBMIT|DELETE) SEMICOLON_SYMBOL;

ifStatement : IF OPEN_PARANTHESIS_SYMBOL expression CLOSE_PARANTHESIS_SYMBOL statementBlock comment* (ELSE comment* (ifStatement | statementBlock))?;

forEachStatement : FOR EACH INDEX? identifier IN (assignableTask|expression) statementBlock;

tryCatchStatement : TRY statementBlock CATCH OPEN_PARANTHESIS_SYMBOL identifier CLOSE_PARANTHESIS_SYMBOL statementBlock
                  | TRY statementBlock
                  ;

breakStatement : BREAK SEMICOLON_SYMBOL;

continueStatement : CONTINUE SEMICOLON_SYMBOL;

returnStatement : RETURN (expression|returnStreamTask)? SEMICOLON_SYMBOL;

functionCallStatement : (fetchEndless DOT_SYMBOL )? functionCall SEMICOLON_SYMBOL;

invokeapiServiceAssignment :SERVICE COLON_SYMBOL expression;

deleteStatement: DELETE_STATEMENT fetchDataSimple SEMICOLON_SYMBOL;

invokeapiPathAssignment :PATH COLON_SYMBOL expression;

invokeapiBodyAssignment :BODY COLON_SYMBOL expression;

invokeapiStatement : invokeapiTask SEMICOLON_SYMBOL?;

invokeapiTask : INVOKEAPI OPEN_SQUARE_BRACE_SYMBOL invokeapiAssignment+ CLOSE_SQUARE_BRACE_SYMBOL;

invokeapiAssignment
     : invokeapiServiceAssignment
     | invokeapiPathAssignment
     | invokeurlTypeAssignment
     | invokeurlParametersAssignment
     | invokeapiBodyAssignment
     | invokeurlHeaderAssignment
     | invokeurlConnectionAssignment
     | invokeurlResponseFormatAssignment
     | invokeurlResponseDecodingAssignment
     | invokeurlUserAssignment
     | invokeapiInvalidAssignment
;

ftpHostAssignment : HOST COLON_SYMBOL expression;

ftpPortAssignment : PORT COLON_SYMBOL expression;

ftpActionAssignment : ACTION COLON_SYMBOL (ACTION_TYPES | DISPLAY);

ftpPathAssignment : PATH COLON_SYMBOL expression;

ftpOffSetAssignment : OFFSET COLON_SYMBOL expression;

ftpLimitAssignment : LIMIT COLON_SYMBOL expression;

ftpFileAssignment : FILES COLON_SYMBOL expression;

ftpConnectionAssignment : CONNECTION COLON_SYMBOL connectionExpression;

ftpStatement : ftpTask SEMICOLON_SYMBOL?;

ftpTask : FTP OPEN_SQUARE_BRACE_SYMBOL ftpAssignment+ CLOSE_SQUARE_BRACE_SYMBOL;

ftpAssignment
     : ftpHostAssignment
     | ftpPortAssignment
     | ftpActionAssignment
     | ftpPathAssignment
     | ftpFileAssignment
     | ftpConnectionAssignment
;

sftpStatement : sftpTask SEMICOLON_SYMBOL?;

sftpTask : SFTP OPEN_SQUARE_BRACE_SYMBOL sftpAssignment+ CLOSE_SQUARE_BRACE_SYMBOL;

sftpAssignment
     : ftpHostAssignment
     | ftpPortAssignment
     | ftpActionAssignment
     | ftpPathAssignment
     | ftpOffSetAssignment
     | ftpLimitAssignment
     | ftpFileAssignment
     | ftpConnectionAssignment
 ;

queueTagAssignment : TAG COLON_SYMBOL expression;

queueDelayAssignment : DELAY COLON_SYMBOL expression;

queueFunctionAssignment : FUNCTION COLON_SYMBOL (fetchEndless DOT_SYMBOL )? functionCall;

queueStatement : ASYNC OPEN_SQUARE_BRACE_SYMBOL queueAssignment+ CLOSE_SQUARE_BRACE_SYMBOL SEMICOLON_SYMBOL?;

queueAssignment
     : queueFunctionAssignment
     | queueTagAssignment
     | queueDelayAssignment
;

ziaMessageAssignment : MESSAGE COLON_SYMBOL expression;

ziaFilesAssignment : FILES COLON_SYMBOL expression;

ziaContextAssignment : CONTEXT COLON_SYMBOL expression;

ziaParametersAssignment : PARAMETERS COLON_SYMBOL expression;

ziaModelAssignment : MODEL COLON_SYMBOL expression;

ziaVendorAssignment : VENDOR COLON_SYMBOL expression;

ziaStatement : ziaTask SEMICOLON_SYMBOL?;

ziaTask : ZIA OPEN_SQUARE_BRACE_SYMBOL ziaAssignment+ CLOSE_SQUARE_BRACE_SYMBOL;

ziaAssignment
     : ziaMessageAssignment
     | ziaFilesAssignment
     | ziaContextAssignment
     | ziaParametersAssignment
     | ziaModelAssignment
     | ziaVendorAssignment
     ;

mcpNameAssignment : NAME COLON_SYMBOL expression;

mcpArgumentsAssignment : ARGUMENTS COLON_SYMBOL expression;

mcpMethodAssignment : METHOD COLON_SYMBOL expression;

mcpConnectionAssignment : CONNECTION COLON_SYMBOL connectionExpression;

mcpStatement : mcpTask SEMICOLON_SYMBOL?;

mcpTask : MCP OPEN_SQUARE_BRACE_SYMBOL mcpAssignment* CLOSE_SQUARE_BRACE_SYMBOL;

mcpAssignment
     : mcpNameAssignment
     | mcpArgumentsAssignment
     | mcpMethodAssignment
     | mcpConnectionAssignment
     ;

algorithmAssignment : ALGORITHM COLON_SYMBOL ALGORITHM_TYPES;

dataAssignment : DATA COLON_SYMBOL expression;

keyAssignment : KEY COLON_SYMBOL expression;

modeAssignment : MODE COLON_SYMBOL MODE_TYPES;

bitsAssignment : BITS COLON_SYMBOL expression;

paddingAssignment : PADDING COLON_SYMBOL expression;

encryptionStatement : encryptionTask SEMICOLON_SYMBOL?;

encryptionTask : ENCRYPTION OPEN_SQUARE_BRACE_SYMBOL encryptionAssignment+ CLOSE_SQUARE_BRACE_SYMBOL;

encryptionAssignment
     : algorithmAssignment
     | dataAssignment
     | keyAssignment
     | modeAssignment
     | bitsAssignment
     | paddingAssignment
     ;

decryptionStatement : decryptionTask SEMICOLON_SYMBOL?;

decryptionTask : DECRYPTION OPEN_SQUARE_BRACE_SYMBOL decryptionAssignment+ CLOSE_SQUARE_BRACE_SYMBOL;

decryptionAssignment
     : algorithmAssignment
     | dataAssignment
     | keyAssignment
     | modeAssignment
     | bitsAssignment
     | paddingAssignment
     ;

returnStreamTask : STREAM_DATATYPE OPEN_SQUARE_BRACE_SYMBOL invokeurlAssignment+ CLOSE_SQUARE_BRACE_SYMBOL;

updateMultiColumnStatement : UPDATE fetchEndless  (OPEN_SQUARE_BRACE_SYMBOL expression CLOSE_SQUARE_BRACE_SYMBOL)?  OPEN_SQUARE_BRACE_SYMBOL addRecordTask+ CLOSE_SQUARE_BRACE_SYMBOL SEMICOLON_SYMBOL?;

clientTasks: (jsArgTask|addPickListItem|setValueItem|applyStyleItem|openUrlTask|messageTask|reloadTask) SEMICOLON_SYMBOL;

jsArgTask: (CLEAR|ENABLE|DISABLE|HIDE|SHOW|FOCUS) myFetchEndless (COMMA_SYMBOL myFetchEndless)*;

addPickListItem: myFetchEndless COLON_SYMBOL PICKLISTOPERATOR DOT_SYMBOL (ADD_TEXT|APPEND) OPEN_PARANTHESIS_SYMBOL expression CLOSE_PARANTHESIS_SYMBOL;

setValueItem: myFetchEndless COLON_SYMBOL PICKLISTOPERATOR DOT_SYMBOL SETVALUE OPEN_PARANTHESIS_SYMBOL expression CLOSE_PARANTHESIS_SYMBOL;

applyStyleItem: myFetchEndless COLON_SYMBOL PICKLISTOPERATOR DOT_SYMBOL APPLYSTYLE_TEXT OPEN_PARANTHESIS_SYMBOL expression CLOSE_PARANTHESIS_SYMBOL;

openUrlTask: OPENURL OPEN_PARANTHESIS_SYMBOL expression COMMA_SYMBOL expression (COMMA_SYMBOL expression)? CLOSE_PARANTHESIS_SYMBOL;

messageTask: SUCCESS MESSAGE expression (COMMA_SYMBOL expression)*;

reloadTask: RELOAD myFetchEndless?;

shareUnShareTask: (SHARE|UNSHARE) (componentShare|profileShare) SEMICOLON_SYMBOL;

componentShare :(APPLICATION_TEXT|SECTION_TEXT|FORM_TEXT|VIEW|REPORT) OPEN_PARANTHESIS_SYMBOL (shareComp COMMA_SYMBOL)? expression CLOSE_PARANTHESIS_SYMBOL;

shareComp: constantExpression | SPECIAL_IDENTIFIER;

profileShare: OPEN_PARANTHESIS_SYMBOL expression (COMMA_SYMBOL shareComp)? (COMMA_SYMBOL shareComp)? OPEN_PARANTHESIS_SYMBOL;
