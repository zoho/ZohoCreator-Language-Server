lexer grammar DelugeV1Lexer;

NULL_CONSTANT : [nN][uU][lL][lL];

BOOLEAN_CONSTANT : [tT][rR][uU][eE] | [fF][aA][lL][sS][eE];

DOUBLE_QOUTE_CONSTANT : '"' (~[\n\r"\\] | ESCAPE_SEQUENCE)*? '"';

SINGLE_QOUTE_CONSTANT : '\'' (~[\n\r'])*? '\'';

ESCAPE_SEQUENCE : '\\'(~[\t\b\n\r\f]);

DECIMAL_NUMBER_CONSTANT : WHOLE_NUMBER_CONSTANT? DOT_SYMBOL WHOLE_NUMBER_CONSTANT;

WHOLE_NUMBER_CONSTANT : [0-9]+;

VOID_DATATYPE : [vV][oO][iI][dD];

INT_DATATYPE : [iI][nN][tT]|[bB][iI][gG][iI][nN][tT];

FLOAT_DATATYPE : [fF][lL][oO][aA][tT]|[dD][eE][cC][iI][mM][aA][lL];

STRING_DATATYPE : [sS][tT][rR][iI][nN][gG];

BOOLEAN_DATATYPE
	: [bB][oO][oO][lL][eE][aA][nN]
	| [bB][oO][oO][lL];

MAP_DATATYPE : [mM][aA][pP];

ACTION_TYPES
	: [uU][pP][lL][oO][aA][dD]
	| [dD][oO][wW][nN][lL][oO][aA][dD]
	;

LIST_DATATYPE : [lL][iI][sS][tT];

DATE_DATATYPE : [dD][aA][tT][eE];

DATETIME_DATATYPE : [dD][aA][tT][eE][tT][iI][mM][eE];

COLLECTION_DATATYPE :[cC][oO][lL][lL][eE][cC][tT][iI][oO][nN];

STREAM_DATATYPE :[sS][tT][rR][eE][aA][mM];

SENDMAIL : [sS][eE][nN][dD][mM][aA][iI][lL];

SENDSMS : [sS][eE][nN][dD][sS][mM][sS];

INVOKEURL : [iI][nN][vV][oO][kK][eE][uU][rR][lL];

INVOKEINTEGRATION : [iI][nN][vV][oO][kK][eE][iI][nN][tT][eE][gG][rR][aA][tT][iI][oO][nN];

PUSHNOTIFICATION : [pP][uU][sS][hH][nN][oO][tT][iI][fF][iI][cC][aA][tT][iI][oO][nN];

EXECUTESHELLSCRIPT : [eE][xX][eE][cC][uU][tT][eE][sS][hH][eE][lL][lL][sS][cC][rR][iI][pP][tT];

INVOKEAPI : [iI][nN][vV][oO][kK][eE][aA][pP][iI];

ZIA : [zZ][iI][aA];

MCP : [mM][cC][pP];

METHOD : [mM][eE][tT][hH][oO][dD];

NAME : [nN][aA][mM][eE];

ACTION : [Aa][cC][tT][iI][oO][nN];

CONTEXT : [cC][oO][nN][tT][eE][xX][tT];

VENDOR : [vV][eE][nN][dD][oO][rR];

MODEL : [mM][oO][dD][eE][lL];

ASYNC : [aA][sS][yY][nN][cC];

FTP : [fF][tT][pP];

SFTP : [sS][fF][tT][pP];

ENCRYPTION : [eE][nN][cC][rR][yY][pP][tT][iI][oO][nN];

DECRYPTION : [dD][eE][cC][rR][yY][pP][tT][iI][oO][nN];

FROM : [fF][rR][oO][mM];

TO : [tT][oO];

CC : [cC][cC];

BCC : [bB][cC][cC];

REPLY : [rR][eE][pP][lL][yY];

SUBJECT : [sS][uU][bB][jJ][eE][cC][tT];

MESSAGE : [mM][eE][sS][sS][aA][gG][eE];

ATTACHMENTS : [aA][tT][tT][aA][cC][hH][mM][eE][nN][tT][sS];

LANGUAGE : [lL][aA][nN][gG][uU][aA][gG][eE];

CONTENT : [cC][oO][nN][tT][eE][nN][tT];

CONNECTION : [cC][oO][nN][nN][eE][cC][tT][iI][oO][nN];

TYPE : [tT][yY][pP][eE];

HOST : [hH][oO][sS][tT];

PORT : [pP][oO][rR][tT];

TRIM : [tT][rR][iI][mM];

TAGS : [tT][aA][gG][sS];

URL : [uU][rR][lL];

SERVICE : [sS][eE][rR][vV][iI][cC][eE];

PATH : [pP][aA][tT][hH];

OFFSET : [oO][fF][fF][sS][eE][tT];

LIMIT : [lL][iI][mM][iI][tT];

BODY : [bB][oO][dD][yY];

FILES : [fF][iI][lL][eE][sS];

PARAMETERS : [pP][aA][rR][aA][mM][eE][tT][eE][rR][sS];

HEADERS : [hH][eE][aA][dD][eE][rR][sS];

DETAILED : [dD][eE][tT][aA][iI][lL][eE][dD];

RESPONSE : [rR][eE][sS][pP][oO][nN][sS][eE];

USERACCESS : [uU][sS][eE][rR][aA][cC][cC][eE][sS][sS];

FORMAT : [fF][oO][rR][mM][aA][tT];

DECODING: [dD][eE][cC][oO][dD][iI][nN][gG];

VIEW : [vV][iI][eE][wW];

TITLE : [tT][iI][tT][lL][eE];

REPORT : [rR][eE][pP][oO][rR][tT];

TEMPLATE : [tT][eE][mM][pP][lL][aA][tT][eE];

FILE_TYPES
	: [pP][dD][fF]
	| [cC][sS][vV]
	| [tT][sS][vV]
	| [xX][lL][sS]
	| [iI][nN][lL][iI][nN][eE]
	;

GET :[gG][eE][tT];
POST: [pP][oO][sS][tT];
PUT : [pP][uU][tT];
DELETE : [dD][eE][lL][eE][tT][eE];
PATCH : [pP][aA][tT][cC][hH];
HEAD: [hH][eE][aA][dD];
OPTIONS: [oO][pP][tT][iI][oO][nN][sS];

ALGORITHM_TYPES
  : [aA][eE][sS]
  | [rR][sS][aA]
  ;

MODE_TYPES
  : [eE][cC][bB]
  ;

FILE : [fF][iI][lL][eE];

ARGUMENTS : [aA][rR][gG][uU][mM][eE][nN][tT][sS];

FUNCTION : [fF][uU][nN][cC][tT][iI][oO][nN];

TAG : [tT][aA][gG];

DELAY : [dD][eE][lL][aA][yY];

PROMPT : [pP][rR][oO][mM][pP][tT];

ALGORITHM : [aA][lL][gG][oO][rR][iI][tT][hH][mM];

DATA : [dD][aA][tT][aA];

KEY : [kK][eE][yY];

MODE : [mM][oO][dD][eE];

BITS : [bB][iI][tT][sS];

PADDING : [pP][aA][dD][dD][iI][nN][gG];

INFO :[iI][nN][fF][oO];

ALERT : [aA][lL][eE][rR][tT];

CANCEL : [cC][aA][nN][cC][eE][lL];

SUBMIT : [sS][uU][bB][mM][iI][tT];

SORT_BY : [sS][oO][rR][tT][ \t]+[bB][yY];

RANGE_FROM : [rR][aA][nN][gG][eE][ \t]+[fF][rR][oO][mM];

DESC
    : [dD][eE][sS][cC]
    | [dD][eE][sS][cC][eE][nN][dD][iI][nN][gG]
    ;

ASC
    : [aA][sS][cC]
    | [aA][sS][cC][eE][nN][dD][iI][nN][gG]
    ;

IF : [iI][fF];

ELSE : [eE][lL][sS][eE];

FOR : [fF][oO][rR];

EACH : [eE][aA][cC][hH];

INDEX : [iI][nN][dD][eE][xX];

TRY : [tT][rR][yY];

CATCH :[cC][aA][tT][cC][hH];

THROWS : [tT][hH][rR][oO][wW][sS];

THROW : [tT][hH][rR][oO][wW];

CLEAR : [cC][lL][eE][aA][rR];

ENABLE : [eE][nN][aA][bB][lL][eE];

DISABLE : [dD][iI][sS][aA][bB][lL][eE];

HIDE : [hH][iI][dD][eE];

SHOW : [sS][hH][oO][wW];

FOCUS : [fF][oO][cC][uU][sS];

PICKLISTOPERATOR : [uU][iI];

ADD_TEXT : [aA][dD][dD];

APPEND : [aA][pP][pP][eE][nN][dD];

SUCCESS : [sS][uU][cC][cC][eE][sS][sS];

RELOAD: [rR][eE][lL][oO][aA][dD];

SETVALUE : [sS][eE][tT][vV][aA][lL][uU][eE];

APPLYSTYLE_TEXT : [aA][pP][pP][lL][yY][sS][tT][yY][lL][eE];

OPENURL : [oO][pP][eE][nN][uU][rR][lL];

SHARE : [sS][hH][aA][rR][eE];

UNSHARE :[uU][nN][sS][hH][aA][rR][eE];

APPLICATION_TEXT: [aA][pP][pP][lL][iI][cC][aA][tT][iI][oO][nN];

SECTION_TEXT : [sS][eE][cC][tT][iI][oO][nN];

FORM_TEXT : [fF][oO][rR][mM];

INSERTHTML : [iI][nN][sS][eE][rR][tT][hH][tT][mM][lL];

EDITORTYPE: [eE][dD][iI][tT][oO][rR][tT][yY][pP][eE];

RETURN : [rR][eE][tT][uU][rR][nN];

BREAK : [bB][rR][eE][aA][kK];

CONTINUE : [cC][oO][nN][tT][iI][nN][uU][eE];

UPDATE : [uU][pP][dD][aA][tT][eE];

NOT_IN : NOT [ \t]+ IN;

IS_NOT : IS [ \t]+ NOT;

IN : [iI][nN];

AS : [aA][sS];

IS : [iI][sS];

NOT : [nN][oO][tT];

AGO : [aA][gG][oO];

THIS : [tT][hH][iI][sS];

WEEK : [wW][eE][eE][kK];

MONTH : [mM][oO][nN][tT][hH];

YEAR : [yY][eE][aA][rR];

DAYS : [dD][aA][yY][sS];

WEEKS :  [wW][eE][eE][kK][sS];

MONTHS : [mM][oO][nN][tT][hH][sS];

YEARS : [yY][eE][aA][rR][sS];

NEXT : [nN][eE][xX][tT];

LAST : [lL][aA][sS][tT];

INVOKEAPI_USER
	: [lL][oO][gG][iI][nN][uU][sS][eE][rR];

USER : [uU][sS][eE][rR];

INSERT : [iI][nN][sS][eE][rR][tT];

INTO : [iI][nN][tT][oO];

DELETE_STATEMENT : DELETE [ ]+ FROM;

SPECIAL_IDENTIFIER : '-|-'WHOLE_NUMBER_CONSTANT'-|-';

PX : [pP][xX];
KMS : [kK][mM][sS];
MILES : [mM][iI][lL][eE][sS];

FIELDSIZE : [sS][mM][aA][lL][lL];
MEDIUM_TEXT : [mM][eE][dD][iI][uU][mM];
LARGE_TEXT : [lL][aA][rR][gG][eE];

INITIAL_TEXT : [iI][nN][iI][tT][iI][aA][lL];
VALUE : [vV][aA][lL][uU][eE];

TIME_TEXT : [tT][iI][mM][eE];
ZONE : [zZ][oO][nN][eE];

ALLOW : [aA][lL][lL][oO][wW];
HTML : [hH][tT][mM][lL];

FEATURE : [fF][eE][aA][tT][uU][rR][eE];
PROPERTY : [pP][rR][oO][pP][eE][rR][tT][yY];

OLDPOPULATION : [oO][lL][dD][pP][oO][pP][uU][lL][aA][tT][iI][oO][nN];

APP : [aA][pP][pP];
ZOHOCRM : [zZ][oO][hH][oO][cC][rR][mM];

SIGN_IN_TEXT : [sS][iI][gG][nN][iI][nN];
USING_TEXT : [uU][sS][iI][nN][gG];
DOMAIN_TEXT : [dD][oO][mM][aA][iI][nN];
SIGN_IN_USING_OPTIONS : [gG][oO][oO][gG][lL][eE][aA][pP][pP][sS] | [yY][aA][hH][oO][oO] | [gG][oO][oO][gG][lL][eE] | [zZ][oO][hH][oO] | [fF][aA][cC][eE][bB][oO][oO][kK];

PUBLIC : [pP][uU][bB][lL][iI][cC];
SECURED : [sS][eE][cC][uU][rR][eE][dD];

DELUGE : [dD][eE][lL][uU][gG][eE];
VERSION : [vV][eE][rR][sS][iI][oO][nN];

PAGE : [pP][aA][gG][eE];

DISPLAYNAME : [dD][iI][sS][pP][lL][aA][yY][nN][aA][mM][eE];

FIELD_TEXT : [fF][iI][eE][lL][dD];
ALIGNMENT : [aA][lL][iI][gG][nN][mM][eE][nN][tT];
LEFT : [lL][eE][fF][tT];
RIGHT : [rR][iI][gG][hH][tT];
TOP : [tT][oO][pP];
BOTTOM : [bB][oO][tT][tT][oO][mM];

CAPTCHA : [cC][aA][pP][tT][cC][hH][aA];

ZIA_DEFINITION_TEXT : [aA][iI]'_'[pP][rR][oO][pP][eE][rR][tT][iI][eE][sS];

FIELDTYPES : [tT][eE][xX][tT] | [tT][eE][xX][tT][aA][rR][eE][aA] | [fF][oO][rR][mM][uU][lL][aA] | [cC][hH][eE][cC][kK][bB][oO][xX] | [cC][hH][eE][cC][kK][bB][oO][xX][eE][sS] | [pP][iI][cC][kK][lL][iI][sS][tT] | [pP][eE][rR][cC][eE][nN][tT][aA][gG][eE] | [rR][iI][cC][hH][tT][eE][xX][tT] | [iI][mM][aA][gG][eE] | [dD][aA][tT][eE][tT][iI][mM][eE] | [pP][lL][aA][iI][nN][tT][eE][xX][tT] | [nN][uU][mM][bB][eE][rR] | [dD][eE][cC][iI][mM][aA][lL] | [rR][aA][dD][iI][oO][bB][uU][tT][tT][oO][nN][sS];
CURRENCY : [cC][uU][rR][rR][eE][nN][cC][yY];
ALL : [aA][lL][lL];
GRID : [gG][rR][iI][dD];
UPLOAD : [uU][pP][lL][oO][aA][dD];
SDPOD : [sS][dD][pP][oO][dD];
EMAIL_TEXT : [eE][mM][aA][iI][lL];
USERS : [uU][sS][eE][rR][sS];
UPLOAD_FILE : [uU][pP][lL][oO][aA][dD][ \t]+[fF][iI][lL][eE];

RENAMED : [rR][eE][nN][aA][mM][eE][dD];
VALUES : [vV][aA][lL][uU][eE][sS];

STAGES : [sS][tT][aA][gG][eE][sS];

HEIGHT : [hH][eE][iI][gG][hH][tT];
WIDTH : [wW][iI][dD][tT][hH];

TOOLTIP : [tT][oO][oO][lL][tT][iI][pP];

TARGET : [tT][aA][rR][gG][eE][tT];
SAME : [sS][aA][mM][eE];
NEW : [nN][eE][wW];
WINDOW : [wW][iI][nN][dD][oO][wW];

ENABLEATTRIVALUE : [lL][iI][nN][kK][nN][aA][mM][eE] | [aA][lL][tT]'-'[tT][eE][xX][tT];
LINK : [lL][iI][nN][kK];

BROWSE : [bB][rR][oO][wW][sS][eE];
BROWSE_OPT : [lL][oO][cC][aA][lL]'_'[dD][rR][iI][vV][eE] | [gG][oO][oO][gG][lL][eE]'_'[dD][oO][cC][sS] | [zZ][oO][hH][oO]'_'[dD][oO][cC][sS] | [oO][nN][eE]'_'[dD][rR][iI][vV][eE] | [dD][rR][oO][pP][bB][oO][xX] | [bB][oO][xX];
SOURCE : [sS][oO][uU][rR][cC][eE];
PUBLIC_URL : [pP][uU][bB][lL][iI][cC]'_'[uU][rR][lL];
CAMERA : [cC][aA][mM][eE][rR][aA];

ASPECT : [aA][sS][pP][eE][cC][tT];
RATIO : [rR][aA][tT][iI][oO];

ENTRIES : [eE][nN][tT][rR][iI][eE][sS];

SET : [sS][eE][tT];

CODE_TEXT: [cC][oO][dD][eE];
TOOLBARCUST : [sS][tT][yY][lL][eE] | [sS][tT][rR][iI][kK][eE]'-'[tT][hH][rR][oO][uU][gG][hH] | [iI][nN][dD][eE][nN][tT] | [rR][eE][mM][oO][vV][eE]'-'[fF][oO][rR][mM][aA][tT][tT][iI][nN][gG] | [tT][aA][bB][lL][eE] | [rR][uU][lL][eE][rR] | [sS][cC][rR][iI][pP][tT]'-'[tT][eE][xX][tT] | [qQ][uU][oO][tT][eE] | [bB][uU][lL][lL][eE][tT][sS]'-'[aA][nN][dD]'-'[nN][uU][mM][bB][eE][rR][iI][nN][gG];
BACKGROUND : [bB][aA][cC][kK][gG][rR][oO][uU][nN][dD];
COLOR : [cC][oO][lL][oO][rR];
DESCRIPTION : [dD][eE][sS][cC][rR][iI][pP][tT][iI][oO][nN];
FONT : [fF][oO][nN][tT];
TOOLBAR : [tT][oO][oO][lL][bB][aA][rR];
SIZE : [sS][iI][zZ][eE];
FAMILY : [fF][aA][mM][iI][lL][yY];

DISPLAYFORMAT : [dD][iI][sS][pP][lL][aA][yY][fF][oO][rR][mM][aA][tT];
PHONE_FORMAT : [pP][hH][oO][nN][eE][fF][oO][rR][mM][aA][tT];

ALLOWEDDAYS : [aA][lL][lL][oO][wW][eE][dD][dD][aA][yY][sS];
ALLOWEDHOURS : [aA][lL][lL][oO][wW][eE][dD][hH][oO][uU][rR][sS];
MERIDIEMFORMATS : [aA][mM] | [pP][mM];

MUST : [mM][uU][sS][tT];
HAVE : [hH][aA][vV][eE];
UNIQUE : [uU][nN][iI][qQ][uU][eE];

COLUMN_TEXT : [cC][oO][lL][uU][mM][nN];

PAYMENT_TEXT : [pP][aA][yY][mM][eE][nN][tT];
PAYMENT_TYPE : [sS][eE][lL][lL][iI][nN][gG] | [dD][oO][nN][aA][tT][iI][oO][nN];
PAYPALACCOUNT : [pP][aA][yY][pP][aA][lL][aA][cC][cC][oO][uU][nN][tT];
ENVIRONMENT : [eE][nN][vV][iI][rR][oO][nN][mM][eE][nN][tT];
PAYPAL_ENV_TYPE : [sS][aA][nN][dD][bB][oO][xX] | [lL][iI][vV][eE];
PAYMENT_ADDR : [nN][eE][eE][dD][pP][aA][yY][eE][rR][aA][dD][dD][rR][eE][sS][sS];
BOOLEAN_OPTIONS : [yY][eE][sS] | [nN][oO];
PAYPAL_LANG : [pP][aA][yY][pP][aA][lL][lL][aA][nN][gG][uU][aA][gG][eE];
PAYMENT_RECURRDURATION : [rR][eE][cC][uU][rR][dD][uU][rR][aA][tT][iI][oO][nN];
DAY : [dD][aA][yY];
AMOUNT : [aA][mM][oO][uU][nN][tT];
QUANTITY : [qQ][uU][aA][nN][tT][iI][tT][yY];

FORMS : [fF][oO][rR][mM][sS];
REPORTS_TEXT : [rR][eE][pP][oO][rR][tT][sS];
PAGE_TEXT : [pP][aA][gG][eE][sS];

ACTIONS_TEXT : [aA][cC][tT][iI][oO][nN][sS];
ON : [oO][nN];
EDIT_TEXT : [eE][dD][iI][tT];
LOAD_TEXT : [lL][oO][aA][dD];
VALIDATE_TEXT : [vV][aA][lL][iI][dD][aA][tT][eE];
CLICK_TEXT : [cC][lL][iI][cC][kK];
INPUT : [iI][nN][pP][uU][tT];

PRESUBMIT : [pP][rR][eE][sS][uU][bB][mM][iI][tT];
RESET : [rR][eE][sS][eE][tT];
BUTTON_TEXT : [bB][uU][tT][tT][oO][nN];

ROW : [rR][oO][wW];

SPREADSHEET : [sS][pP][rR][eE][aA][dD][sS][hH][eE][eE][tT];
SUMMARY : [sS][uU][mM][mM][aA][rR][yY];
CUSTOM : [cC][uU][sS][tT][oO][mM];
CALENDAR : [cC][aA][lL][eE][nN][dD][aA][rR];
TIMELINE : [tT][iI][mM][eE][lL][iI][nN][eE];
KANBAN : [kK][aA][nN][bB][aA][nN];
DEFAULT : [dD][eE][fF][aA][uU][lL][tT];

ROWS : [rR][oO][wW][sS];
DISPLAY : [dD][iI][sS][pP][lL][aA][yY];
TOTAL : [tT][oO][tT][aA][lL];

FIRST : [fF][iI][rR][sS][tT];
CHARACTERS : [cC][hH][aA][rR][aA][cC][tT][eE][rR][sS];

ISLINKENABLED : [iI][sS][lL][iI][nN][kK][eE][nN][aA][bB][lL][eE][dD];

SELECT : [sS][eE][lL][eE][cC][tT];
UNSELECT : [uU][nN][sS][eE][lL][eE][cC][tT];

AVERAGE : [aA][vV][eE][rR][aA][gG][eE];
MIN : [mM][iI][nN];
MAX : [mM][aA][xX];

PRINT : [pP][rR][iI][nN][tT];

FILTERS : [fF][iI][lL][tT][eE][rR][sS];
SORT_ORDER_TYPES :  ASC | DESC;

RECORD_TEXT : [rR][eE][cC][oO][rR][dD];
COUNT_FUNC : [cC][oO][uU][nN][tT];
PROPERTIES : [pP][rR][oO][pP][eE][rR][tT][iI][eE][sS];
GROUP_TEXT : [gG][rR][oO][uU][pP];
BY : [bB][yY];
SORT_TEXT : [sS][oO][rR][tT];

AND : [aA][nN][dD];
MENU_TEXT : [mM][eE][nN][uU];
RECORDS_TEXT : [rR][eE][cC][oO][rR][dD][sS];
PER : [pP][eE][rR];
LABEL : [lL][aA][bB][eE][lL];

APPROVAL_TEXT : [aA][pP][pP][rR][oO][vV][aA][lL];
PROCESS_TEXT : [pP][rR][oO][cC][eE][sS][sS];

START : [sS][tT][aA][rR][tT];
WEEKDAYS : [mM][oO][nN][dD][aA][yY] | [tT][uU][eE][sS][dD][aA][yY] | [wW][eE][dD][nN][eE][sS][dD][aA][yY] | [tT][hH][uU][rR][sS][dD][aA][yY] | [fF][rR][iI][dD][aA][yY] | [sS][aA][tT][uU][rR][dD][aA][yY] | [sS][uU][nN][dD][aA][yY] | [tT][uU][eE][dD][aA][yY];
END : [eE][nN][dD];

ALLOWED : [aA][lL][lL][oO][wW][eE][dD];
VIEWS : [vV][iI][eE][wW][sS];

LOCATION : [lL][oO][cC][aA][tT][iI][oO][nN];

BASED : [bB][aA][sS][eE][dD];

FIELDS_CONFIG_TEXT : [fF][iI][eE][lL][dD][sS]'_'[cC][oO][nN][fF][iI][gG];
SELECTED_TEXT : [sS][eE][lL][eE][cC][tT][eE][dD];
DEFAULT_ID_TEXT : [dD][eE][fF][aA][uU][lL][tT]'_'[iI][dD];
TEMPLATE_CONFIG_TEXT : [tT][eE][mM][pP][lL][aA][tT][eE]'_'[cC][oO][nN][fF][iI][gG];

DUPLICATE_TEXT : [dD][uU][pP][lL][iI][cC][aA][tT][eE];
BULK_TEXT : [bB][uU][lL][kK];

PERMISSION : [pP][eE][rR][mM][iI][sS][sS][iI][oO][nN];

CHART : [cC][hH][aA][rR][tT];
CHARTVIEWTYPES : [cC][oO][lL][uU][mM][nN][3][dD] | [sS][tT][aA][cC][kK][eE][dD][cC][oO][lL][uU][mM][nN] | [cC][oO][lL][uU][mM][nN] | [sS][tT][aA][cC][kK][eE][dD][cC][oO][lL][uU][mM][nN][3][dD] | [bB][aA][rR] | [bB][aA][rR][3][dD] | [sS][tT][aA][cC][kK][eE][dD][bB][aA][rR] | [sS][tT][aA][cC][kK][eE][dD][bB][aA][rR][3][dD] | [pP][iI][eE] | [pP][iI][eE][3][dD] | [xX][yY][lL][iI][nN][eE] | [sS][tT][eE][pP][cC][hH][aA][rR][tT] | [xX][yY][aA][rR][eE][aA] | [xX][yY][sS][tT][aA][cC][kK][eE][dD][aA][rR][eE][aA] | [sS][pP][iI][dD][eE][rR][wW][eE][bB];

FIELDS_TEXT : [fF][iI][eE][lL][dD][sS];
LEGEND : [lL][eE][gG][eE][nN][dD];
HEADER_TEXT : [hH][eE][aA][dD][eE][rR];

CONFIGURATION : [cC][oO][nN][fF][iI][gG][uU][rR][aA][tT][iI][oO][nN];

REPORTTYPES : [pP][iI][vV][oO][tT][tT][aA][bB][lL][eE] | [pP][iI][vV][oO][tT][cC][hH][aA][rR][tT];

SCHEDULES_TEXT : [sS][cC][hH][eE][dD][uU][lL][eE][sS];
FORMSCHEDULE_TEXT : [fF][oO][rR][mM][sS][cC][hH][eE][dD][uU][lL][eE];
VIEWSCHEDULE_TEXT : [vV][iI][eE][wW][sS][cC][hH][eE][dD][uU][lL][eE];
CUSTOMSCHEDULE_TEXT : [cC][uU][sS][tT][oO][mM][sS][cC][hH][eE][dD][uU][lL][eE];
SCHEDULE_TEXT : [sS][cC][hH][eE][dD][uU][lL][eE];
DETAIL : [dD][eE][tT][aA][iI][lL];
EXECUTE_TEXT : [eE][xX][eE][cC][uU][tT][eE];
EVENT_TEXT : [eE][vV][eE][nN][tT];
AT : [aA][tT];

DAILY_TEXT : [dD][aA][iI][lL][yY];
WEEKLY_TEXT : [wW][eE][eE][kK][lL][yY];
EVERY : [eE][vV][eE][rR][yY];
MONTHLY_TEXT : [mM][oO][nN][tT][hH][lL][yY];
REPEAT : [rR][eE][pP][eE][aA][tT];
YEARLY_TEXT : [yY][eE][aA][rR][lL][yY];

HOURS : [hH][oO][uU][rR][sS];
MINUTES : [mM][iI][nN][uU][tT][eE][sS];
DELAY_UNIT : [aA][fF][tT][eE][rR] | [bB][eE][fF][oO][rR][eE];
OF : [oO][fF];
THE : [tT][hH][eE];
TILL : [tT][iI][lL][lL];

SYNTAX : [sS][yY][nN][tT][aA][xX];
SYNTAXTYPES : [vV][eE][rR][bB][oO][sS][eE] | [cC][oO][nN][cC][iI][sS][eE];

FUNCTIONS_TEXT : [fF][uU][nN][cC][tT][iI][oO][nN][sS];

CUSTOMIZE : [cC][uU][sS][tT][oO][mM][iI][zZ][eE];
LAYOUT : [lL][aA][yY][oO][uU][tT];

THEME : [tT][hH][eE][mM][eE];
BASE : [bB][aA][sS][eE];

ICONS_TEXT : [iI][cC][oO][nN][sS];
ICON_TEXT : [iI][cC][oO][nN];

CSS : [cC][sS][sS];
LOGO : [lL][oO][gG][oO];

PROFILETYPES : [uU][sS][eE][rR][sS]'_'[pP][eE][rR][mM][iI][sS][sS][iI][oO][nN][sS] | [cC][uU][sS][tT][oO][mM][eE][rR]'_'[pP][oO][rR][tT][aA][lL] | [dD][eE][vV][eE][lL][oO][pP][eE][rR];
PERMISSIONS : [pP][eE][rR][mM][iI][sS][sS][iI][oO][nN][sS];

TAB_TEXT : [tT][aA][bB];
ENABLEDPERMISSIONS : [cC][rR][eE][aA][tT][eE] | [vV][iI][eE][wW][aA][lL][lL] | [mM][oO][dD][iI][fF][yY][aA][lL][lL] | [sS][eE][aA][rR][cC][hH] | [rR][eE][aA][dD]'_'[cC][oO][mM][mM] | [wW][rR][iI][tT][eE]'_'[cC][oO][mM][mM] | [cC][rR][eE][aA][tT][eE]'_'[nN][eE][wW]'_'[rR][eE][pP][oO][rR][tT];
IMPORT_TEXT : [iI][mM][pP][oO][rR][tT];
EXPORT_TEXT : [eE][xX][pP][oO][rR][tT];
ALLFIELDVISIBILITY : [aA][lL][lL][fF][iI][eE][lL][dD][sS][vV][iI][sS][iI][bB][lL][eE];
ENABLED : [eE][nN][aA][bB][lL][eE][dD];

FIELDPERMISSIONS : [fF][iI][eE][lL][dD][pP][eE][rR][mM][iI][sS][sS][iI][oO][nN][sS];
REPORTPERMISSIONS : [rR][eE][pP][oO][rR][tT][pP][eE][rR][mM][iI][sS][sS][iI][oO][nN][sS];
MODULEPERMISSIONS : [mM][oO][dD][uU][lL][eE][pP][eE][rR][mM][iI][sS][sS][iI][oO][nN][sS];

SHARE_SETTINGS : [sS][hH][aA][rR][eE]'_'[sS][eE][tT][tT][iI][nN][gG][sS];
ROLES_TEXT : [rR][oO][lL][eE][sS];
SHARING_RULES : [sS][hH][aA][rR][iI][nN][gG]'_'[rR][uU][lL][eE][sS];
PORTAL_SETTINGS : [pP][oO][rR][tT][aA][lL]'_'[sS][eE][tT][tT][iI][nN][gG][sS];

FEATURES : [fF][eE][aA][tT][uU][rR][eE][sS];
FEATURE_CODE_TEXT : [fF][eE][aA][tT][uU][rR][eE]'_'[cC][oO][dD][eE];

EXPIRATION : [eE][xX][pP][iI][rR][aA][tT][iI][oO][nN];
EXCEED : [eE][xX][cC][eE][eE][dD];
IP : [iI][pP];

GEOFENCING : [gG][eE][oO][fF][eE][nN][cC][iI][nN][gG];
BLUEPRINT : [bB][lL][uU][eE][pP][rR][iI][nN][tT];
COMPONENTS_TEXT : [cC][oO][mM][pP][oO][nN][eE][nN][tT][sS];

INTEGRATION_TEXT : [iI][nN][tT][eE][gG][rR][aA][tT][iI][oO][nN];

ADDUPDATE_TEXT : [aA][dD][dD][uU][pP][dD][aA][tT][eE];
VALUES_TEXT : [fF][iI][eE][lL][dD][vV][aA][lL][uU][eE][sS];
ITEM : [iI][tT][eE][mM];
SENDER : [sS][eE][nN][dD][eE][rR];
WORKFLOW_TEXT : [wW][oO][rR][kK][fF][lL][oO][wW];

HIDE_FIELDS : [hH][iI][dD][eE][fF][iI][eE][lL][dD][sS];
SHOW_FIELDS : [sS][hH][oO][wW][fF][iI][eE][lL][dD][sS];
ENABLE_FIELDS : [eE][nN][aA][bB][lL][eE][fF][iI][eE][lL][dD][sS];
DISABLE_FIELDS : [dD][iI][sS][aA][bB][lL][eE][fF][iI][eE][lL][dD][sS];
SUCCESS_MESSAGE_TEXT : [sS][uU][cC][cC][eE][sS][sS][mM][eE][sS][sS][aA][gG][eE];
URL_REDIRECTION : [uU][rR][lL][rR][eE][dD][iI][rR][eE][cC][tT][iI][oO][nN];
SMS_TEXT : [sS][mM][sS];
HIDE_ADD_ENTRY : [hH][iI][dD][eE][aA][dD][dD][eE][nN][tT][rR][yY];
HIDE_DELETE_ENTRY : [hH][iI][dD][eE][dD][eE][lL][eE][tT][eE][eE][nN][tT][rR][yY];
SHOW_ADD_ENTRY : [sS][hH][oO][wW][aA][dD][dD][eE][nN][tT][rR][yY];
SHOW_DELETE_ENTRY : [sS][hH][oO][wW][dD][eE][lL][eE][tT][eE][eE][nN][tT][rR][yY];
SET_FIELD_VALUE : [sS][eE][tT][fF][iI][eE][lL][dD][vV][aA][lL][uU][eE];
ADD_RECORD : [aA][dD][dD][rR][eE][cC][oO][rR][dD];
UPDATE_RECORD : [uU][pP][dD][aA][tT][eE][rR][eE][cC][oO][rR][dD];
DELETE_RECORD : [dD][eE][lL][eE][tT][eE][rR][eE][cC][oO][rR][dD];
CONNECT_TEXT : [cC][oO][nN][nN][eE][cC][tT];
PUSH_TEXT : [pP][uU][sS][hH];

TASKS_TEXT : [tT][aA][sS][kK][sS];
CONDITION : [cC][oO][nN][dD][iI][tT][iI][oO][nN];
EXECUTEON : [eE][xX][eE][cC][uU][tT][eE][oO][nN];
STATUS_TEXT : [sS][tT][aA][tT][uU][sS];
RULES_TEXT : [rR][uU][lL][eE][sS];
AUTOMATION_TEXT : [aA][uU][tT][oO][mM][aA][tT][iI][oO][nN];

CONDITIONAL_TEXT : [cC][oO][nN][dD][iI][tT][iI][oO][nN][aA][lL];
FORMATTING_TEXT : [fF][oO][rR][mM][aA][tT][tT][iI][nN][gG];
RELATEDGROUPS_TEXT : [rR][eE][lL][aA][tT][eE][dD][gG][rR][oO][uU][pP][sS];
RELATEDGROUP_TEXT : [rR][eE][lL][aA][tT][eE][dD][gG][rR][oO][uU][pP];
RELATEDLIST_TEXT : [rR][eE][lL][aA][tT][eE][dD][lL][iI][sS][tT];
CUSTOMRELATEDLIST_TEXT : [cC][uU][sS][tT][oO][mM][rR][eE][lL][aA][tT][eE][dD][lL][iI][sS][tT];

LONG_TEXT : [lL][oO][nN][gG];
PRESS_TEXT : [pP][rR][eE][sS][sS];

WEB_TEXT : [wW][eE][bB];
PHONE_TEXT : [pP][hH][oO][nN][eE];
TABLET_TEXT : [tT][aA][bB][lL][eE][tT];
PREFERENCE_TEXT : [pP][rR][eE][fF][eE][rR][eE][nN][cC][eE];

QUICK_VIEW_TEXT : [qQ][uU][iI][cC][kK][vV][iI][eE][wW];
DETAIL_VIEW_TEXT : [dD][eE][tT][aA][iI][lL][vV][iI][eE][wW];
SYSTEMCOMPONENT_TEXT : [sS][yY][sS][tT][eE][mM][cC][oO][mM][pP][oO][nN][eE][nN][tT];
DESIGNCOMPONENT_TEXT : [dD][eE][sS][iI][gG][nN][cC][oO][mM][pP][oO][nN][eE][nN][tT];
SPACE_TEXT : [sS][pP][aA][cC][eE];
UNUSED_TEXT : [uU][nN][uU][sS][eE][dD];
CUSTOMLAYOUTS_TEXT : [cC][uU][sS][tT][oO][mM][lL][aA][yY][oO][uU][tT][sS];
ZML_TEXT : [zZ][mM][lL];

SWIPE_TEXT : [sS][wW][iI][pP][eE];
TAP_TEXT : [tT][aA][pP];

CONFIRMATION_TEXT : [cC][oO][nN][fF][iI][rR][mM][aA][tT][iI][oO][nN];
EXECUTION_TEXT : [eE][xX][eE][cC][uU][tT][iI][oO][nN];

FREQUENCY_TEXT : [fF][rR][eE][qQ][uU][eE][nN][cC][yY];
OR_TEXT : [oO][rR];

VARIABLES_TEXT : [vV][aA][rR][iI][aA][bB][lL][eE][sS];
APPROVERS_TEXT : [aA][pP][pP][rR][oO][vV][eE][rR][sS];
LEVEL_TEXT : [lL][eE][vV][eE][lL];

FAILURE : [fF][aA][iI][lL][uU][rR][eE];
APAPPROVE_TEXT : [aA][pP][pP][rR][oO][vV][eE];
APDENIAL_TEXT : [rR][eE][jJ][eE][cC][tT];
API_EXECUTION_TEXT : [aA][pP][iI]'_'[eE][xX][eE][cC][uU][tT][iI][oO][nN];
SCRIPT : [sS][cC][rR][iI][pP][tT];

CLOSE : [cC][lL][oO][sS][eE];

STAGE_TEXT : [sS][tT][aA][gG][eE];
TRANSITION_TEXT : [tT][rR][aA][nN][sS][iI][tT][iI][oO][nN];
OWNER_TEXT : [oO][wW][nN][eE][rR];
DURING_TEXT : [dD][uU][rR][iI][nN][gG];
TRANSITIONS_TEXT : [tT][rR][aA][nN][sS][iI][tT][iI][oO][nN][sS];
BRANCHES_TEXT : [bB][rR][aA][nN][cC][hH][eE][sS];

TRANSLATION_TEXT : [tT][rR][aA][nN][sS][lL][aA][tT][iI][oO][nN];

CONNECTIONS_TEXT : [cC][oO][nN][nN][eE][cC][tT][iI][oO][nN][sS];
CONNECTORS_TEXT : [cC][oO][nN][nN][eE][cC][tT][oO][rR][sS];
CONFIGURATIONS_TEXT : [cC][oO][nN][fF][iI][gG][uU][rR][aA][tT][iI][oO][nN][sS];
DATASOURCES_TEXT : [dD][aA][tT][aA][sS][oO][uU][rR][cC][eE][sS];

CONTEXTUAL_MESSAGE_TEXT : [cC][oO][nN][tT][eE][xX][tT][uU][aA][lL]'_'[mM][eE][sS][sS][aA][gG][eE][sS];
CONTEXTUAL_MESSAGE_CONTENTS_TEXT : [cC][oO][nN][tT][eE][nN][tT][sS];

UDS_TEXT : [uU][dD][sS];

HANDLERS_TEXT : [hH][aA][nN][dD][lL][eE][rR][sS];

PRESETS_TEXT : [pP][rR][eE][sS][eE][tT][sS];

API_TEXT: [aA][pP][iI];

AUTHENTICATION_TEXT
    : [aA][uU][tT][hH][eE][nN][tT][iI][cC][aA][tT][iI][oO][nN]
    ;

AUTH_TYPE
    : [oO][aA][uU][tT][hH] [2]
    | [pP][uU][bB][lL][iI][cC] '_' [kK][eE][yY]
    ;

SCOPE_TEXT
    : [sS][cC][oO][pP][eE]
    ;

CODES_TEXT
    : [cC][oO][dD][eE][sS]
    ;

ARGUMENT_TEXT
    : [aA][rR][gG][uU][mM][eE][nN][tT]
    ;

JSON_TEXT
    : [jJ][sS][oO][nN]
    ;

FORM_DATA_TEXT
    : [fF][oO][rR][mM] '-' [dD][aA][tT][aA]
    ;

KEY_VALUE_TEXT
    : [kK][eE][yY] '_' [vV][aA][lL][uU][eE]
    ;

STANDARD_TEXT
    : [sS][tT][aA][nN][dD][aA][rR][dD]
    ;

CHATS_TEXT : [cC][hH][aA][tT][sS];
CHAT_TEXT : [cC][hH][aA][tT];
INSTRUCTIONS_TEXT : [iI][nN][sS][tT][rR][uU][cC][tT][iI][oO][nN][sS];
PERSONALIZATION_TEXT : [pP][eE][rR][sS][oO][nN][aA][lL][iI][zZ][aA][tT][iI][oO][nN];
EXTENSIONS_TEXT : [eE][xX][tT][eE][nN][sS][iI][oO][nN][sS];
GUARDRAILS_TEXT : [gG][uU][aA][rR][dD][rR][aA][iI][lL][sS];

IDENTIFIER : ('$'|'_'|'a'..'z'|'A'..'Z'|'\u0B80'..'\u0BFF'|'\u30A0'..'\u30FF')('_'|'a'..'z'|'A'..'Z'|'0'..'9'|'\u0B80'..'\u0BFF'|'\u30A0'..'\u30FF')*;

NOT_SYMBOL : '!';

ADDITION_SYMBOL : '+';

SUBTRACTION_SYMBOL : '-';

MULTIPLICATION_SYMBOL : '*';

DIVISION_SYMBOL : '/';

MODULO_SYMBOL : '%';

DOUBLE_OR_SYMBOL : '||';

DOUBLE_AND_SYMBOL : '&&';

GREATER_THAN_EQUALS_SYMBOL : '>=';

LESSER_THAN_EQUALS_SYMBOL : '<=';

GREATER_THAN_SYMBOL : '>';

LESSER_THAN_SYMBOL : '<';

NOT_EQUALS_SYMBOL :'!=';

DOUBLE_EQUALS_SYMBOL : '==';

EQUALS_SYMBOL : '=';

DOT_SYMBOL : '.';

COMMA_SYMBOL : ',';

COLON_SYMBOL : ':';

SEMICOLON_SYMBOL : ';';

OPEN_PARANTHESIS_SYMBOL : '(';

CLOSE_PARANTHESIS_SYMBOL : ')';

OPEN_CURLY_BRACE_SYMBOL : '{';

CLOSE_CURLY_BRACE_SYMBOL : '}';

OPEN_SQUARE_BRACE_SYMBOL : '[';

CLOSE_SQUARE_BRACE_SYMBOL : ']';

BLOCK_COMMENT : '/*' .*? '*/';

EOL_COMMENT : '//' ~[\r\n]*;

VISUAL_COMMENT : '###' .*? '###';

WS : [ \t\r\n]+ -> channel(HIDDEN);
