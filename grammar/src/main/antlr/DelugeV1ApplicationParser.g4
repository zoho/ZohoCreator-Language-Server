parser grammar DelugeV1ApplicationParser;

import DelugeV1Parser;

options {
    tokenVocab=DelugeV1Lexer;
}

units : (PX | MODULO_SYMBOL | KMS | MILES);

labelcontent : ((FIELDSIZE | MEDIUM_TEXT | LARGE_TEXT)
              | scheduleAttrValue
              | (booleanExpression (units)? scheduleAttrTail?));

scheduleAttrValue
    : delaySpec=delayVal (FROM delayFromField=viewColumnName delayLapse=lapsefield?)? scheduleAttrTail?
    | DELAY_UNIT delayUnitField=viewColumnName scheduleAttrTail?
    | dateField=viewColumnName delayLapse=lapsefield scheduleAttrTail?
    ;

scheduleAttrTail : AT atTime=DOUBLE_QOUTE_CONSTANT;

attributeRule: identifier (identifier)* EQUALS_SYMBOL labCon=labelcontent;

attributeColonRule: identifier (identifier)* COLON_SYMBOL labCon=labelcontent;

negVal : (ADDITION_SYMBOL | SUBTRACTION_SYMBOL) (DECIMAL_NUMBER_CONSTANT | WHOLE_NUMBER_CONSTANT);

modRule : (WHOLE_NUMBER_CONSTANT | DECIMAL_NUMBER_CONSTANT | negVal) MODULO_SYMBOL;

initialValue : label+=INITIAL_TEXT label+=VALUE EQUALS_SYMBOL labCon=modRule;

appDateFormat : DATE_DATATYPE FORMAT EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

appTimeZone :  TIME_TEXT ZONE EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

appTimeFormat :  TIME_TEXT FORMAT EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

allowHtml :  ALLOW HTML EQUALS_SYMBOL BOOLEAN_CONSTANT;

featureProperty :  FEATURE PROPERTY EQUALS_SYMBOL WHOLE_NUMBER_CONSTANT;

oldPopulation : OLDPOPULATION EQUALS_SYMBOL BOOLEAN_CONSTANT;

appType :  APP TYPE EQUALS_SYMBOL ZOHOCRM;

signInUsingOpt : SIGN_IN_TEXT USING_TEXT
              | DOMAIN_TEXT NAME;

signInUsing : signOpt=signInUsingOpt EQUALS_SYMBOL (t=SIGN_IN_USING_OPTIONS | t=DOUBLE_QOUTE_CONSTANT);

typePublic :TYPE EQUALS_SYMBOL PUBLIC;

secureConn : SECURED CONNECTION EQUALS_SYMBOL BOOLEAN_CONSTANT;

delugeAppVersion : DELUGE APP VERSION EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

appAttribute :  (allowHtml | oldPopulation | featureProperty | appDateFormat | appTimeZone | appTimeFormat | delugeAppVersion | appType | signInUsing | typePublic | secureConn )+;

componentName :identifier | DOUBLE_QOUTE_CONSTANT;

section : (SECTION_TEXT |PAGE) name=componentName OPEN_CURLY_BRACE_SYMBOL componentDisplayName? componentHide? iconPath? components? CLOSE_CURLY_BRACE_SYMBOL;

components : (form | view | report | newreport | pages | chat)+;

componentHide: HIDE EQUALS_SYMBOL BOOLEAN_CONSTANT;

componentDisplayName : DISPLAYNAME EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

fieldAlignment : FIELD_TEXT ALIGNMENT EQUALS_SYMBOL (LEFT | RIGHT | TOP | BOTTOM);

formCaptcha : CAPTCHA EQUALS_SYMBOL BOOLEAN_CONSTANT;

formAttribute : ( frmatt+=attributeRule )+;

ziaDef : ZIA_DEFINITION_TEXT OPEN_PARANTHESIS_SYMBOL (ziafieldAttr)+ CLOSE_PARANTHESIS_SYMBOL;

ziafieldAttr : attributeRule;

fieldTypes : FIELDTYPES | CURRENCY | TRY | ALL |  DATE_DATATYPE | IDENTIFIER | ZOHOCRM | LIST_DATATYPE  | GRID | UPLOAD_FILE | SDPOD | EMAIL_TEXT | URL | NAME | USERS | SECTION_TEXT | TIME_TEXT;

fieldTypeDef : TYPE EQUALS_SYMBOL t=fieldTypes;

fieldDisplayName:  DISPLAYNAME EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

choice:choiceName=DOUBLE_QOUTE_CONSTANT AS newChoiceName=DOUBLE_QOUTE_CONSTANT;
renamedValues: RENAMED VALUES EQUALS_SYMBOL OPEN_CURLY_BRACE_SYMBOL val+=choice (COMMA_SYMBOL val+=choice)* CLOSE_CURLY_BRACE_SYMBOL;

picklistval: VALUES EQUALS_SYMBOL OPEN_CURLY_BRACE_SYMBOL val+=DOUBLE_QOUTE_CONSTANT (COMMA_SYMBOL val+=DOUBLE_QOUTE_CONSTANT)* CLOSE_CURLY_BRACE_SYMBOL;

blueprintstageval: STAGES EQUALS_SYMBOL OPEN_CURLY_BRACE_SYMBOL ((val+=DOUBLE_QOUTE_CONSTANT (COMMA_SYMBOL val+=DOUBLE_QOUTE_CONSTANT)*)?) CLOSE_CURLY_BRACE_SYMBOL;

dimension: (HEIGHT | WIDTH) EQUALS_SYMBOL ((WHOLE_NUMBER_CONSTANT PX? (COMMA_SYMBOL WHOLE_NUMBER_CONSTANT PX?)?) | (FIELDSIZE | MEDIUM_TEXT | LARGE_TEXT));

tooltip: TOOLTIP EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

target  : TARGET EQUALS_SYMBOL (SAME | NEW) WINDOW;

richTextEnableAttr:  ENABLE EQUALS_SYMBOL? (ENABLEATTRIVALUE | TITLE | LINK | TARGET ) (COMMA_SYMBOL (ENABLEATTRIVALUE | TITLE | LINK | TARGET))*;

compositeFieldsDisplayFormats :ENABLE EQUALS_SYMBOL identifier (COMMA_SYMBOL identifier)* ;

browseOption : BROWSE EQUALS_SYMBOL? (BROWSE_OPT | FILE) (COMMA_SYMBOL (BROWSE_OPT | FILE))*;

sourceOption : SOURCE EQUALS_SYMBOL? (PUBLIC_URL | FILE | CAMERA) (COMMA_SYMBOL (PUBLIC_URL | FILE | CAMERA))*;

aspectOption : ASPECT RATIO EQUALS_SYMBOL (t=aspectRatio);
aspectRatio: identifier | WHOLE_NUMBER_CONSTANT COLON_SYMBOL WHOLE_NUMBER_CONSTANT;

newentry : (ALLOW NEW ENTRIES (EQUALS_SYMBOL BOOLEAN_CONSTANT)?) newentryAttr?;

newentryAttr : OPEN_SQUARE_BRACE_SYMBOL (attributeRule | setvalues)+ CLOSE_SQUARE_BRACE_SYMBOL;

setvalues : SET VALUES OPEN_PARANTHESIS_SYMBOL (setvalueattr)+ CLOSE_PARANTHESIS_SYMBOL;

setvalueattr: identifier (DOT_SYMBOL identifier)* EQUALS_SYMBOL value+=identifier (DOT_SYMBOL value+=identifier)*;

richtextFieldProp : (TOOLBARCUST|CODE_TEXT) | ALIGNMENT | fontsize | fontfamily  | HTML | LINK | bgColor |  fntColor;

bgColor: BACKGROUND SUBTRACTION_SYMBOL COLOR;

fieldDescription : DESCRIPTION  OPEN_SQUARE_BRACE_SYMBOL (attributeRule)+ CLOSE_SQUARE_BRACE_SYMBOL;

fntColor :FONT SUBTRACTION_SYMBOL COLOR;

richtextFieldAttrDef : OPEN_SQUARE_BRACE_SYMBOL (richtextFieldProp (COMMA_SYMBOL richtextFieldProp)*) CLOSE_SQUARE_BRACE_SYMBOL;

richTextToolBar : TOOLBAR EQUALS_SYMBOL ( DISABLE | ENABLE richtextFieldAttrDef?);

lookupDefOpt : ((identifier DOT_SYMBOL formObj DOT_SYMBOL identifier) | (formObj DOT_SYMBOL identifier) | myFetchEndless);

subformval : VALUES EQUALS_SYMBOL lookupDefOpt;

fontsize: FONT SUBTRACTION_SYMBOL SIZE COLON_SYMBOL OPEN_CURLY_BRACE_SYMBOL fnt+=WHOLE_NUMBER_CONSTANT (COMMA_SYMBOL fnt+=WHOLE_NUMBER_CONSTANT)* CLOSE_CURLY_BRACE_SYMBOL;

fontfamily : FONT SUBTRACTION_SYMBOL FAMILY COLON_SYMBOL OPEN_CURLY_BRACE_SYMBOL fam+=DOUBLE_QOUTE_CONSTANT(COMMA_SYMBOL fam+=DOUBLE_QOUTE_CONSTANT)* CLOSE_CURLY_BRACE_SYMBOL;

lookupDisplayOptSingleEle : (identifier (DOT_SYMBOL identifier)?)  | DOUBLE_QOUTE_CONSTANT;

lookupDisplayOption : lookupDisplayOptSingleEle (ADDITION_SYMBOL lookupDisplayOptSingleEle)*;

lookupDisplayFormat : DISPLAYFORMAT EQUALS_SYMBOL OPEN_SQUARE_BRACE_SYMBOL dispOpt=lookupDisplayOption CLOSE_SQUARE_BRACE_SYMBOL;

phoneFormat : PHONE_FORMAT EQUALS_SYMBOL OPEN_SQUARE_BRACE_SYMBOL format=DOUBLE_QOUTE_CONSTANT CLOSE_SQUARE_BRACE_SYMBOL;

customAllowsDays : ALLOWEDDAYS EQUALS_SYMBOL WHOLE_NUMBER_CONSTANT (COMMA_SYMBOL WHOLE_NUMBER_CONSTANT)*;

customAllowHours : ALLOWEDHOURS EQUALS_SYMBOL customHourRange;

attributeContentListRule: identifier (identifier)* EQUALS_SYMBOL  val+=labelcontent (COMMA_SYMBOL val+=labelcontent)+;

customHourRange : hourFormat SUBTRACTION_SYMBOL hourFormat;

hourFormat : WHOLE_NUMBER_CONSTANT COLON_SYMBOL WHOLE_NUMBER_CONSTANT MERIDIEMFORMATS?;

fieldAttr: (fieldTypeDef | fieldAction | ziaDef | fieldDef | richTextToolBar | sourceOption| browseOption | target | richTextEnableAttr| customAllowsDays | customAllowHours | picklistval | subformval |renamedValues | lookupDisplayFormat| phoneFormat | subFormAction | newentry | initialValue | aspectOption | attributeRule | fieldDescription| viewSortBy);

changeFieldLinkName : AS compName=componentName;

fieldDef : (DELETE)? (MUST HAVE)? UNIQUE? fieldName=componentName changeFieldLinkName? OPEN_PARANTHESIS_SYMBOL fieldAttr+ CLOSE_PARANTHESIS_SYMBOL;

fieldDefAlone : fieldDef;

formFields: (COLUMN_TEXT OPEN_CURLY_BRACE_SYMBOL fld+=fieldDef+ CLOSE_CURLY_BRACE_SYMBOL | fld+=fieldDef+);

formDef_alone : form EOF ;
form : FORM_TEXT name=componentName OPEN_CURLY_BRACE_SYMBOL formTitle=title? frmAttr=formAttribute? (col+=formFields)? (col+=formFields)? formCust=formCustomizeDef? frmAct=formAction? (payConfig=payments | formProps=formProperties | geoProps=geoFencing | printsum=printtemplate |recSummary=recordSummary | atmn=automation| integForm=integFormProperties | blueprintStages=formBlueprintStages )* CLOSE_CURLY_BRACE_SYMBOL;

payments : (isEnb=ENABLE | isEnb=DISABLE) PAYMENT_TEXT OPEN_CURLY_BRACE_SYMBOL attr=paymentAttr CLOSE_CURLY_BRACE_SYMBOL;

paymentAttr : (paymentType | paypalAcc  | environment | paymentCurrencyType | paymentAddr | paypalLangType | paymentRecurrDuration | paymentDesc | paymentQty | paymentAmtField)+;

paymentType : TYPE COLON_SYMBOL PAYMENT_TYPE ;

paypalAcc : PAYPALACCOUNT COLON_SYMBOL DOUBLE_QOUTE_CONSTANT;

environment : ENVIRONMENT COLON_SYMBOL PAYPAL_ENV_TYPE;

paymentCurrencyType : CURRENCY COLON_SYMBOL identifier;

paymentAddr : PAYMENT_ADDR COLON_SYMBOL BOOLEAN_OPTIONS;

paypalLangType : PAYPAL_LANG COLON_SYMBOL identifier;

paymentRecurrDuration : PAYMENT_RECURRDURATION COLON_SYMBOL val=WHOLE_NUMBER_CONSTANT uni=paymentUnit;

paymentUnit : DAY | DAYS | WEEK | WEEKS | YEAR | YEARS | MONTH | MONTHS;

paymentAmtField : AMOUNT COLON_SYMBOL identifier;

paymentDesc : DESCRIPTION COLON_SYMBOL identifier;

paymentQty : QUANTITY COLON_SYMBOL identifier;

application : APPLICATION_TEXT appName=componentName OPEN_CURLY_BRACE_SYMBOL attr=appAttribute (forms+=allForms | reports+=allReports | pagesNew+=allPages | chats+=allChats |sections+=section | funcs+=userDefinedFunctions | handlers+=serviceHandlerFunctions | sch+=schedules | cus=customization | shre=share | cntr=connectors | con=connections | datasrc=datasources | deviceConf+=deviceConfig | appvariables=appVariables | appworkflows=appWorkFlows | langTrans=translation | customMsg=contextualMessages | presets+=panelPresets)+ repConfig=reportConfig?  CLOSE_CURLY_BRACE_SYMBOL;

allForms : FORMS OPEN_CURLY_BRACE_SYMBOL form* CLOSE_CURLY_BRACE_SYMBOL;

allReports : REPORTS_TEXT OPEN_CURLY_BRACE_SYMBOL (view | report | newreport)* CLOSE_CURLY_BRACE_SYMBOL;

allPages : PAGE_TEXT OPEN_CURLY_BRACE_SYMBOL pages* CLOSE_CURLY_BRACE_SYMBOL;

formAction : (ACTIONS_TEXT OPEN_CURLY_BRACE_SYMBOL (normalActions | statelessActions) CLOSE_CURLY_BRACE_SYMBOL)
      | (normalActions | statelessActions);

normalActions : (onAdd | onEdit | onDelete)+;

statelessActions : (onLoad | statelessOnEdit | customButton | resetAndCancel | statelessSubmit)+;

statelessOnEdit : ON EDIT_TEXT OPEN_CURLY_BRACE_SYMBOL (statelessSubmit | submit | resetAndCancel | customButton)+ CLOSE_CURLY_BRACE_SYMBOL;

onLoad : ON LOAD_TEXT OPEN_CURLY_BRACE_SYMBOL workflow? CLOSE_CURLY_BRACE_SYMBOL;

onValidate : ON VALIDATE_TEXT OPEN_CURLY_BRACE_SYMBOL wf=workflow? CLOSE_CURLY_BRACE_SYMBOL;

onSuccess : ON SUCCESS OPEN_CURLY_BRACE_SYMBOL wf=workflow? CLOSE_CURLY_BRACE_SYMBOL;

onClick : ON CLICK_TEXT OPEN_CURLY_BRACE_SYMBOL workflow? CLOSE_CURLY_BRACE_SYMBOL;

onUserInput : ON USER INPUT OPEN_CURLY_BRACE_SYMBOL workflow? CLOSE_CURLY_BRACE_SYMBOL;

onUpdate : ON UPDATE OPEN_CURLY_BRACE_SYMBOL workflow? CLOSE_CURLY_BRACE_SYMBOL;

onAdd: ON ADD_TEXT OPEN_CURLY_BRACE_SYMBOL ( onLoad | submit | resetAndCancel | withoutButton)+ CLOSE_CURLY_BRACE_SYMBOL;

onEdit: ON EDIT_TEXT OPEN_CURLY_BRACE_SYMBOL ( onLoad | submit | resetAndCancel | withoutButton)+ CLOSE_CURLY_BRACE_SYMBOL;

onDelete: ON DELETE OPEN_CURLY_BRACE_SYMBOL (onValidate | onSuccess)* CLOSE_CURLY_BRACE_SYMBOL;

withoutButton : onValidate | onSuccess;

submitType: TYPE EQUALS_SYMBOL SUBMIT;

submit : identifier rename+=changeFieldLinkName? OPEN_PARANTHESIS_SYMBOL (submitType | fieldDisplayName | tooltip | preSubmit)+ val=onValidate? suc=onSuccess? CLOSE_PARANTHESIS_SYMBOL;

statelessSubmit : identifier rename+=changeFieldLinkName? OPEN_PARANTHESIS_SYMBOL (submitType | fieldDisplayName | tooltip | preSubmit)+ act=onClick? CLOSE_PARANTHESIS_SYMBOL;

preSubmit : PRESUBMIT EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

resetAndCancelType: TYPE EQUALS_SYMBOL (CANCEL | RESET);

resetAndCancel : identifier rename+=changeFieldLinkName? OPEN_PARANTHESIS_SYMBOL (resetAndCancelType | fieldDisplayName | tooltip)+ CLOSE_PARANTHESIS_SYMBOL;

buttonType : TYPE EQUALS_SYMBOL BUTTON_TEXT;

customButton : butName=identifier rename+=changeFieldLinkName? OPEN_PARANTHESIS_SYMBOL (buttonType | fieldDisplayName | tooltip)+ onClick? CLOSE_PARANTHESIS_SYMBOL;

allButtonType: TYPE EQUALS_SYMBOL (CANCEL | RESET | SUBMIT | BUTTON_TEXT);

buttonDefAlone : identifier OPEN_PARANTHESIS_SYMBOL (allButtonType | fieldDisplayName | tooltip)+ CLOSE_PARANTHESIS_SYMBOL;

fieldAction: (onUserInput | onUpdate)+;

onAddRow : ON ADD_TEXT ROW OPEN_CURLY_BRACE_SYMBOL workflow? CLOSE_CURLY_BRACE_SYMBOL;

onDeleteRow : ON DELETE ROW OPEN_CURLY_BRACE_SYMBOL workflow? CLOSE_CURLY_BRACE_SYMBOL;

subFormAction : (onAddRow | onDeleteRow)+;

viewDef_alone : view EOF;
view : listGridSumView | calendarView  | chartView ;

listGridSumViewType : SPREADSHEET  | LIST_DATATYPE | GRID | SUMMARY | CUSTOM;

calendarViewType : CALENDAR  | TIMELINE | MAP_DATATYPE | MAP_DATATYPE | KANBAN;

listGridSumView : (defaultView=DEFAULT)? (viewType=listGridSumViewType) name=componentName OPEN_CURLY_BRACE_SYMBOL viewDisplayName? viewTemplateName? viewPrintTemplateName? componentHide? dispDet=viewDisplaydetails fil=filter? grpBy=viewGroupBy? srtBy=viewSortBy? viewProp=viewDisplayProp? perm=viewPermissions? cust+=viewCustomActions? conf+=conditionalFormat? rela+=relatedGroups? reportCustomLayout=customLayout? (viewSettings+=deviceSpecificViewType)* CLOSE_CURLY_BRACE_SYMBOL;

calendarView : (defaultView=DEFAULT)? (viewType=calendarViewType) name=componentName OPEN_CURLY_BRACE_SYMBOL viewDisplayName? viewTemplateName? viewPrintTemplateName? componentHide? dispDet=viewDisplaydetails fil=filter? grpBy=viewGroupBy? srtBy=viewSortBy? viewProp=calendarShowCalOption? perm=viewPermissions? cust+=viewCustomActions? conf+=conditionalFormat? rela+=relatedGroups? reportCustomLayout=customLayout?  (viewSettings+=deviceSpecificViewType)* CLOSE_CURLY_BRACE_SYMBOL;

viewDisplaydetails : SHOW ALL ROWS FROM nme=formObjOptCrit (OPEN_PARANTHESIS_SYMBOL (viewCustomActionComp | viewColumnDef)* CLOSE_PARANTHESIS_SYMBOL)?;

viewColName : (identifier | DOUBLE_QOUTE_CONSTANT);

viewColumnName : viewColName (DOT_SYMBOL viewColName)*;

viewColumnDef : colName=viewColumnName (viewDispName | viewSubDispName)? (COMMA_SYMBOL dispTot=DISPLAY TOTAL)? attr=viewColumnProp?;

viewDispName : AS dispName=DOUBLE_QOUTE_CONSTANT;

viewSubDispName : AS dispName+=fetchField (ADDITION_SYMBOL sep+=DOUBLE_QOUTE_CONSTANT ADDITION_SYMBOL dispName+=fetchField)*;

subfieldRename : colName=viewColumnName disp=viewDispName;

viewSubMergeFields : FIELD_TEXT EQUALS_SYMBOL dispName+=fetchField (ADDITION_SYMBOL sep+=DOUBLE_QOUTE_CONSTANT ADDITION_SYMBOL dispName+=fetchField)*;

viewColumnProp : OPEN_PARANTHESIS_SYMBOL (viewSubMergeFields | referenceView | selectDecision | unSelectDecision | viewColumnWidth | viewColumnHeight | viewAggregateProperties | isLinkEnabled | lookupDisplayFormat | subfieldRename |compositeFieldsDisplayFormats | encryptDispFormat | attributeRule)+ CLOSE_PARANTHESIS_SYMBOL;

encryptDispTypes : (SHOW | HIDE) (ALL | FIRST |  LAST);

encryptDispFormat : ENCRYPTION FORMAT EQUALS_SYMBOL disptype=encryptDispTypes? (n=WHOLE_NUMBER_CONSTANT)? (CHARACTERS)?;

isLinkEnabled : ISLINKENABLED EQUALS_SYMBOL BOOLEAN_CONSTANT;

viewColumnWidth : WIDTH EQUALS_SYMBOL wid=WHOLE_NUMBER_CONSTANT (unit=PX | unit=MODULO_SYMBOL)?;

viewColumnHeight : HEIGHT EQUALS_SYMBOL hgt=WHOLE_NUMBER_CONSTANT (unit=PX | unit=MODULO_SYMBOL)?;

selectDecision : SELECT EQUALS_SYMBOL customdecision=DOUBLE_QOUTE_CONSTANT;

unSelectDecision : UNSELECT EQUALS_SYMBOL customdecision=DOUBLE_QOUTE_CONSTANT;

viewAggFunc : TOTAL | AVERAGE | MIN | MAX;

viewAggregateProperties : DISPLAY EQUALS_SYMBOL (viewAggFunc) (COMMA_SYMBOL viewAggFunc)*;

referenceView : VIEW EQUALS_SYMBOL viewLinkName=identifier;

viewDisplayName : (DISPLAYNAME | TITLE) EQUALS_SYMBOL dispName=DOUBLE_QOUTE_CONSTANT;

viewTemplateName : TEMPLATE EQUALS_SYMBOL templateLinkName=identifier;

viewPrintTemplateName : PRINT TEMPLATE EQUALS_SYMBOL templateLinkName=identifier;

filter:FILTERS OPEN_PARANTHESIS_SYMBOL (identifier | customFilter)+ CLOSE_PARANTHESIS_SYMBOL;

customFilter: DOUBLE_QOUTE_CONSTANT COLON_SYMBOL booleanExpression;

sortColumn : fetchField | identifier;

customSortOderDef : OPEN_SQUARE_BRACE_SYMBOL fields+=DOUBLE_QOUTE_CONSTANT (COMMA_SYMBOL fields+=DOUBLE_QOUTE_CONSTANT)* CLOSE_SQUARE_BRACE_SYMBOL;

viewSortColumntypes : (ASC | DESC | CUSTOM | customSortOderDef);

viewSortColumn : col=sortColumn ordType=viewSortColumntypes;

groupPropKeys : (DISPLAY | ACTION_TYPES) RECORD_TEXT COUNT_FUNC;

groupProp : groupPropKeys EQUALS_SYMBOL varExpr;

viewGroupProp : PROPERTIES OPEN_PARANTHESIS_SYMBOL (lst=groupProp) CLOSE_PARANTHESIS_SYMBOL;

viewGroupBy : GROUP_TEXT BY OPEN_PARANTHESIS_SYMBOL (grpProp=viewGroupProp)? (srtCol+=viewSortColumn)* CLOSE_PARANTHESIS_SYMBOL;

viewSortBy : SORT_BY OPEN_PARANTHESIS_SYMBOL (lst+=viewSortColumn)+ CLOSE_PARANTHESIS_SYMBOL;

viewDisplayProp : OPTIONS OPEN_PARANTHESIS_SYMBOL (viewDisplayRows | viewMenuAlignment | viewDisplayRecRow | viewCustomizeWidth | iconPath | viewShowApprovalPro | template_config)+  CLOSE_PARANTHESIS_SYMBOL;

viewDisplayRows : DISPLAY ROWS EQUALS_SYMBOL WHOLE_NUMBER_CONSTANT;

viewColumnAlignment : LEFT (AND RIGHT)?;

viewMenuAlignment : MENU_TEXT ALIGNMENT EQUALS_SYMBOL viewColumnAlignment;

viewDisplayRecRow : DISPLAY RECORDS_TEXT PER ROW EQUALS_SYMBOL WHOLE_NUMBER_CONSTANT;

viewCustomizeWidth : LABEL WIDTH EQUALS_SYMBOL WHOLE_NUMBER_CONSTANT (PX | MODULO_SYMBOL);

viewShowApprovalPro : SHOW APPROVAL_TEXT PROCESS_TEXT EQUALS_SYMBOL BOOLEAN_CONSTANT;

displayType : DISPLAY TYPE EQUALS_SYMBOL (dispType=MONTH | dispType=WEEK | dispType=DAY);

startDateCal: START DATE_DATATYPE EQUALS_SYMBOL startVal=identifier;

weekStartDay : WEEK START DAY EQUALS_SYMBOL wkDay=WEEKDAYS;

displayField : DISPLAY FIELD_TEXT EQUALS_SYMBOL identifier;

endDateCal: END DATE_DATATYPE EQUALS_SYMBOL endVal=identifier;

allowedViews: ALLOWED VIEWS EQUALS_SYMBOL types+=componentName (COMMA_SYMBOL types+=componentName)*;

customlocation:  LOCATION OPEN_PARANTHESIS_SYMBOL value=formAttribute+ CLOSE_PARANTHESIS_SYMBOL;

defaultValue: DEFAULT DATE_DATATYPE OPEN_PARANTHESIS_SYMBOL value=formAttribute+ CLOSE_PARANTHESIS_SYMBOL;

calendarShowCalOption : calOpt=calendarViewDispProp;

calendarViewDispProp : OPTIONS OPEN_PARANTHESIS_SYMBOL ( displayType | startDateCal | weekStartDay | displayField | endDateCal | allowedViews | defaultValue| customlocation | viewMenuAlignment | calendarViewDispPropOld | iconPath | attributeRule)+ CLOSE_PARANTHESIS_SYMBOL;

calendarViewDispPropOld : SHOW CALENDAR BASED ON startVal=identifier;

tempAttr_placeholder_field : placeholder=DOUBLE_QOUTE_CONSTANT EQUALS_SYMBOL field=DOUBLE_QOUTE_CONSTANT;

tempAttr_fieldsconfig : FIELDS_CONFIG_TEXT EQUALS_SYMBOL OPEN_CURLY_BRACE_SYMBOL ( tempAttr_placeholder_field )+ CLOSE_CURLY_BRACE_SYMBOL;

tempAttr_selected : SELECTED_TEXT EQUALS_SYMBOL sts=BOOLEAN_CONSTANT;

tempAttr_defaultId : DEFAULT_ID_TEXT EQUALS_SYMBOL sts=WHOLE_NUMBER_CONSTANT;

tempAttr_default : DEFAULT EQUALS_SYMBOL sts=BOOLEAN_CONSTANT;

reportLayout : tName=identifier AS dname=DOUBLE_QOUTE_CONSTANT OPEN_CURLY_BRACE_SYMBOL ( tempAttr_default | tempAttr_defaultId | tempAttr_selected | tempAttr_fieldsconfig)+ CLOSE_CURLY_BRACE_SYMBOL;

template_config : TEMPLATE_CONFIG_TEXT OPEN_PARANTHESIS_SYMBOL (rlayout+=reportLayout)+ CLOSE_PARANTHESIS_SYMBOL;

viewPermType: perm=DUPLICATE_TEXT | perm=ADD_TEXT | perm=EDIT_TEXT | perm=DELETE
               | BULK_TEXT EDIT_TEXT;

viewPermissionTypes : ( perm=viewPermType) EQUALS_SYMBOL val=BOOLEAN_CONSTANT;

viewPermissions : PERMISSION OPEN_PARANTHESIS_SYMBOL (name+=viewPermissionTypes)+ CLOSE_PARANTHESIS_SYMBOL;

viewCustomActions : CUSTOM ACTIONS_TEXT OPEN_PARANTHESIS_SYMBOL (customFunc+=customActionFunc)+ CLOSE_PARANTHESIS_SYMBOL;

chartView : CHART name=componentName OPEN_CURLY_BRACE_SYMBOL disp = viewDisplayName? chttype = chartViewTypes? chartViewColumnTitle? prop=charViewDisplayProp filt=filter?  grpBy=viewGroupBy? srtBy=viewSortBy? viewprop=chartViewProp? permi=viewPermissions? cust = viewCustomActions? CLOSE_CURLY_BRACE_SYMBOL ;

chartViewTypes : TYPE EQUALS_SYMBOL CHARTVIEWTYPES;

charViewDisplayProp : SHOW ALL ROWS FROM nme=formObjOptCrit OPEN_PARANTHESIS_SYMBOL (lst+=chartViewColumnDef)+ CLOSE_PARANTHESIS_SYMBOL;

chartLinkName : identifier (SUBTRACTION_SYMBOL identifier)*;

chartViewColumnDef :  chartViewColumnTitle? chartViewColumnField | chartLinkName OPEN_PARANTHESIS_SYMBOL chartViewColumnTitle chartViewColumnField CLOSE_PARANTHESIS_SYMBOL | barChartColumnDef;

barChartColumnDef : GROUP_TEXT BY identifier BASED ON identifier;

chartViewColumnTitle : TITLE EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

chartViewColumnField : (FIELDS_TEXT | FIELD_TEXT) EQUALS_SYMBOL identifier (COMMA_SYMBOL identifier)*;

chartViewProp : OPTIONS OPEN_PARANTHESIS_SYMBOL (lst+=dimension)+ leg=chartLegend? CLOSE_PARANTHESIS_SYMBOL;

chartLegend : LEGEND EQUALS_SYMBOL BOOLEAN_CONSTANT;

customColumnHeader: COLUMN_TEXT HEADER_TEXT EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

customActionDisplayOptions : SHOW ACTION  ( FOR EACH RECORD_TEXT | IN VIEW HEADER_TEXT | IN EDIT_TEXT RECORD_TEXT MENU_TEXT) EQUALS_SYMBOL BOOLEAN_CONSTANT ;

customActionSuccessMess : SUCCESS MESSAGE EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

viewCustomActionComp : CUSTOM ACTION custFunc=customActionFunc;

reportDisplayName: DISPLAYNAME EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

reportBasedOn: BASED ON identifier;

reportProperties: REPORT PROPERTIES OPEN_PARANTHESIS_SYMBOL (reportprop+=formAttribute)+ CLOSE_PARANTHESIS_SYMBOL;

report : REPORT name=componentName OPEN_CURLY_BRACE_SYMBOL (reportDisplayName | reportBasedOn | iconPath | componentHide | attributeRule | repprop=reportProperties | reportCustomLayout=customLayout)+ CLOSE_CURLY_BRACE_SYMBOL;

reportConfig : REPORTS_TEXT CONFIGURATION OPEN_CURLY_BRACE_SYMBOL VERSION EQUALS_SYMBOL vers=WHOLE_NUMBER_CONSTANT KEY EQUALS_SYMBOL configKey=DOUBLE_QOUTE_CONSTANT CLOSE_CURLY_BRACE_SYMBOL;

newreport : REPORTTYPES reportname=componentName OPEN_CURLY_BRACE_SYMBOL reportdis=reportDisplayName (dispconf+=formAttribute)* (repprop=reportProperties)? BASED ON viewLinkname=componentName hideprop=componentHide? (icon+=iconPath)? SHOW ALL ROWS FROM formnme=componentName (OPEN_PARANTHESIS_SYMBOL (coldef+=viewColumnDef)+ CLOSE_PARANTHESIS_SYMBOL) + (icon+=iconPath)? CLOSE_CURLY_BRACE_SYMBOL;

pages : PAGE name=componentName (OPEN_PARANTHESIS_SYMBOL ((identifier | funcParams) (COMMA_SYMBOL (identifier | funcParams))*)? CLOSE_PARANTHESIS_SYMBOL)? OPEN_CURLY_BRACE_SYMBOL (prop+=formAttribute)  wf=appWorkFlowCustomProcessNew? CLOSE_CURLY_BRACE_SYMBOL;

schedules : SCHEDULES_TEXT OPEN_CURLY_BRACE_SYMBOL syn=scheduleSynType (formSchedule | reportSchedule | customSchedule)+ CLOSE_CURLY_BRACE_SYMBOL;

formSchedule: FORMSCHEDULE_TEXT name=DOUBLE_QOUTE_CONSTANT OPEN_CURLY_BRACE_SYMBOL attr=scheduleDetail workflowDet=scheduleActDetail CLOSE_CURLY_BRACE_SYMBOL;

reportSchedule: VIEWSCHEDULE_TEXT name=DOUBLE_QOUTE_CONSTANT OPEN_CURLY_BRACE_SYMBOL attr=reportSchExecDetails workflowDet=reportActDetail CLOSE_CURLY_BRACE_SYMBOL;

customSchedule: CUSTOMSCHEDULE_TEXT name=DOUBLE_QOUTE_CONSTANT OPEN_CURLY_BRACE_SYMBOL attr=reportSchExecDetails workflowDet=scheduleActDetail CLOSE_CURLY_BRACE_SYMBOL;

reportSchExecDetails: SCHEDULE_TEXT DETAIL OPEN_CURLY_BRACE_SYMBOL EXECUTE_TEXT EVENT_TEXT ( ON | FROM ) reportSchDateAndTime reportFreq? CLOSE_CURLY_BRACE_SYMBOL;

reportSchDateAndTime: dt=SINGLE_QOUTE_CONSTANT (AT tm=SINGLE_QOUTE_CONSTANT)?;

reportFreq : freq=reportFreqDetail;

reportFreqDetail: DAILY_TEXT
         | (ON weekday=WEEKDAYS WEEKLY_TEXT)
         | ON EVERY dt=WHOLE_NUMBER_CONSTANT identifier MONTHLY_TEXT
         | REPEAT EVERY mth=WHOLE_NUMBER_CONSTANT identifier mthText=MONTHS YEARLY_TEXT;

reportActDetail: ACTION DETAIL OPEN_CURLY_BRACE_SYMBOL sendmailStatement CLOSE_CURLY_BRACE_SYMBOL;

scheudleFormObj : identifier (ct=criteria)?;

scheduleDetail: SCHEDULE_TEXT DETAIL OPEN_CURLY_BRACE_SYMBOL EXECUTE_TEXT ON execDet=scheduleExecDetails? scheudleFormObj DOT_SYMBOL startDate=identifier time=scheduleTime? CLOSE_CURLY_BRACE_SYMBOL;

scheduleExecDetails: (val=WHOLE_NUMBER_CONSTANT (unit=DAYS | unit=HOURS | unit=MINUTES) (delayOn=DELAY_UNIT) OF)
         | (delayOn=DELAY_UNIT THE FIELD_TEXT VALUE refField=identifier OF);

scheduleFreqTypes : DAILY_TEXT | WEEKLY_TEXT | MONTHLY_TEXT | YEARLY_TEXT;

scheduleFreq : freq=scheduleFreqTypes (TILL (val=WHOLE_NUMBER_CONSTANT DAYS unit=DELAY_UNIT OF)? formName=identifier DOT_SYMBOL fieldName=identifier)?;

scheduleTime : AT hr=WHOLE_NUMBER_CONSTANT COLON_SYMBOL min=WHOLE_NUMBER_CONSTANT COLON_SYMBOL sec=WHOLE_NUMBER_CONSTANT freq=scheduleFreq?;

scheduleSynType : SYNTAX TYPE EQUALS_SYMBOL type=SYNTAXTYPES;

scheduleActDetail : ACTION DETAIL OPEN_CURLY_BRACE_SYMBOL wrkflow=workflow? CLOSE_CURLY_BRACE_SYMBOL;

userDefinedFunctions : FUNCTIONS_TEXT OPEN_CURLY_BRACE_SYMBOL (newFunctionDef+=userDefinedCustomLanguageFunctions+ | funDef+=functionDefinition+) CLOSE_CURLY_BRACE_SYMBOL;

userDefinedCustomLanguageFunctions : lang=identifier  OPEN_CURLY_BRACE_SYMBOL functionDefinition+ CLOSE_CURLY_BRACE_SYMBOL;

formCustomizeDef : CUSTOMIZE OPEN_PARANTHESIS_SYMBOL (formCustomizeWidth | iconPath)+ CLOSE_PARANTHESIS_SYMBOL;

formCustomizeWidth : LABEL WIDTH EQUALS_SYMBOL WHOLE_NUMBER_CONSTANT (widthUnit=PX | widthUnit=MODULO_SYMBOL);

customizeLayout : LAYOUT EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

customeThemePropperty : identifier (identifier)? EQUALS_SYMBOL  identifier (identifier)?;

customThemeDefinition : CUSTOM THEME EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT OPEN_CURLY_BRACE_SYMBOL (customeThemePropperty+) CLOSE_CURLY_BRACE_SYMBOL ;

customizeTheme : BASE THEME EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT customThemeDefinition?;

customizeLabel : LABEL WIDTH EQUALS_SYMBOL WHOLE_NUMBER_CONSTANT PX;

customizeColor : COLOR EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

screenWidth : LAYOUT WIDTH EQUALS_SYMBOL WHOLE_NUMBER_CONSTANT;

newLiveTheme : NEW THEME EQUALS_SYMBOL WHOLE_NUMBER_CONSTANT;

newThemeColor : NEW THEME COLOR EQUALS_SYMBOL WHOLE_NUMBER_CONSTANT;

isIconsUsed : ICONS_TEXT EQUALS_SYMBOL BOOLEAN_CONSTANT;

iconPath : ICON_TEXT EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;
customizeIconType : ICON_TEXT TYPE EQUALS_SYMBOL WHOLE_NUMBER_CONSTANT;

customizeIconName : ICON_TEXT NAME EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

customizeIconTheme : ICON_TEXT THEME EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

customCSS : CUSTOM CSS OPEN_CURLY_BRACE_SYMBOL attributeRule+ CLOSE_CURLY_BRACE_SYMBOL;

customIcon : ICON_TEXT OPEN_CURLY_BRACE_SYMBOL (attributeContentListRule | attributeRule)+ CLOSE_CURLY_BRACE_SYMBOL;

customLogo : LOGO OPEN_CURLY_BRACE_SYMBOL attributeRule+ CLOSE_CURLY_BRACE_SYMBOL;

colorOptions : COLOR OPTIONS OPEN_CURLY_BRACE_SYMBOL  attributeRule+ CLOSE_CURLY_BRACE_SYMBOL;

customIcons : ICONS_TEXT OPEN_CURLY_BRACE_SYMBOL  attributeRule+ CLOSE_CURLY_BRACE_SYMBOL;

layoutCustomization : LAYOUT OPEN_CURLY_BRACE_SYMBOL attributeRule+ CLOSE_CURLY_BRACE_SYMBOL;

customAttr : (screenWidth | customizeLayout | customizeTheme | customizeLabel | customizeColor | newLiveTheme | isIconsUsed | newThemeColor | customizeIconType | customizeIconName | customizeIconTheme | attributeRule | customCSS | customIcon | customLogo | colorOptions | layoutCustomization)+;

customization : CUSTOMIZE OPEN_CURLY_BRACE_SYMBOL customAttr CLOSE_CURLY_BRACE_SYMBOL;

profileName : NAME EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

profileType : TYPE EQUALS_SYMBOL PROFILETYPES;

profileDescription : DESCRIPTION EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

profilePermissions : PERMISSIONS EQUALS_SYMBOL jsonExpr;

enableProp : (TAB_TEXT | ENABLEDPERMISSIONS | VIEW  | EDIT_TEXT | DELETE | IMPORT_TEXT | EXPORT_TEXT );

allFieldVisbility : ALLFIELDVISIBILITY EQUALS_SYMBOL BOOLEAN_CONSTANT;

moduleEnabled :  ENABLED EQUALS_SYMBOL enableProp (COMMA_SYMBOL enableProp)*;

fieldPerm : name=componentName jsonExpr;

fieldPermissions : FIELDPERMISSIONS OPEN_CURLY_BRACE_SYMBOL fieldPerm+ CLOSE_CURLY_BRACE_SYMBOL;

reportPerm: name=componentName EQUALS_SYMBOL OPEN_CURLY_BRACE_SYMBOL val+=DOUBLE_QOUTE_CONSTANT (COMMA_SYMBOL val+=DOUBLE_QOUTE_CONSTANT)* CLOSE_CURLY_BRACE_SYMBOL;

reportPermissions : REPORTPERMISSIONS OPEN_CURLY_BRACE_SYMBOL reportPerm+ CLOSE_CURLY_BRACE_SYMBOL;

moduleAttr :  moduleEnabled | allFieldVisbility | fieldPermissions | reportPermissions ;

modulePerm : name=componentName OPEN_CURLY_BRACE_SYMBOL moduleAttr* CLOSE_CURLY_BRACE_SYMBOL;

modulePermissions : MODULEPERMISSIONS OPEN_CURLY_BRACE_SYMBOL modulePerm+ CLOSE_CURLY_BRACE_SYMBOL;

profileAttr : (profileName | profileType | profileDescription | profilePermissions)+ modulePermissions?;

profile : componentName OPEN_CURLY_BRACE_SYMBOL profileAttr CLOSE_CURLY_BRACE_SYMBOL;

share : SHARE_SETTINGS OPEN_CURLY_BRACE_SYMBOL varProfiles+=profile* varRoles=roles? rHierarchy=attributeRule? sRules=sharingRules? CLOSE_CURLY_BRACE_SYMBOL;

roles : ROLES_TEXT OPEN_CURLY_BRACE_SYMBOL role+ CLOSE_CURLY_BRACE_SYMBOL;

role : name=componentName OPEN_CURLY_BRACE_SYMBOL  attr=formAttribute? (rls+=role)* CLOSE_CURLY_BRACE_SYMBOL;

sharingRules : SHARING_RULES OPEN_CURLY_BRACE_SYMBOL sharingRule+ CLOSE_CURLY_BRACE_SYMBOL;

sharingRule : dispName=componentName OPEN_CURLY_BRACE_SYMBOL attr=formAttribute CLOSE_CURLY_BRACE_SYMBOL;

zcportal : PORTAL_SETTINGS OPEN_CURLY_BRACE_SYMBOL attributeRule+ CLOSE_CURLY_BRACE_SYMBOL;

features : FEATURES OPEN_CURLY_BRACE_SYMBOL feature+ CLOSE_CURLY_BRACE_SYMBOL;

feature : componentName OPEN_CURLY_BRACE_SYMBOL featureAttr CLOSE_CURLY_BRACE_SYMBOL;

featureAttr : (featureCode | description)+;

featureCode : FEATURE_CODE_TEXT EQUALS_SYMBOL WHOLE_NUMBER_CONSTANT;

description : DESCRIPTION EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

validationTime : TIME_TEXT EQUALS_SYMBOL (SINGLE_QOUTE_CONSTANT | DOUBLE_QOUTE_CONSTANT);

startMessage : START MESSAGE EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

endMessage : EXPIRATION MESSAGE EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

startTimeDefinition : START TIME_TEXT OPEN_CURLY_BRACE_SYMBOL (validationTime) (startMessage)? CLOSE_CURLY_BRACE_SYMBOL ;

endTimeDefinition : END TIME_TEXT OPEN_CURLY_BRACE_SYMBOL (validationTime) (endMessage)? CLOSE_CURLY_BRACE_SYMBOL ;

allowedCount : ALLOWED COUNT_FUNC EQUALS_SYMBOL WHOLE_NUMBER_CONSTANT;

exceedMessage : EXCEED MESSAGE EQUALS_SYMBOL DOUBLE_QOUTE_CONSTANT;

totalEntriesDefinition : TOTAL ENTRIES OPEN_CURLY_BRACE_SYMBOL (allowedCount) (exceedMessage)? CLOSE_CURLY_BRACE_SYMBOL ;

entriesPerUserDefinition : ENTRIES PER USER OPEN_CURLY_BRACE_SYMBOL (allowedCount) (exceedMessage)? CLOSE_CURLY_BRACE_SYMBOL ;

entriesPerIPDefinition : ENTRIES PER IP OPEN_CURLY_BRACE_SYMBOL (allowedCount) (exceedMessage)? CLOSE_CURLY_BRACE_SYMBOL ;

formPropertiesAttr : (formCaptcha | fieldAlignment | startTimeDefinition | endTimeDefinition | totalEntriesDefinition | entriesPerUserDefinition | entriesPerIPDefinition)+;

formProperties : PROPERTIES OPEN_CURLY_BRACE_SYMBOL formPropertiesAttr CLOSE_CURLY_BRACE_SYMBOL;

geoFencing : GEOFENCING OPEN_CURLY_BRACE_SYMBOL props=formAttribute CLOSE_CURLY_BRACE_SYMBOL;

formBlueprintStages : BLUEPRINT COMPONENTS_TEXT OPEN_CURLY_BRACE_SYMBOL (stages=blueprintstageval) (renamedstages=renamedValues)? CLOSE_CURLY_BRACE_SYMBOL;

title : TITLE OPEN_CURLY_BRACE_SYMBOL props=formAttribute CLOSE_CURLY_BRACE_SYMBOL;

integFormProperties : INTEGRATION_TEXT OPEN_CURLY_BRACE_SYMBOL  (formAttribute) CLOSE_CURLY_BRACE_SYMBOL;

templateContent : CONTENT EQUALS_SYMBOL jsonExpr;

templateAttr : (templateContent);

template : (DELETE)? colName=identifier  (AS linkNameChange=componentName)?  OPEN_CURLY_BRACE_SYMBOL  (templateProp=templateAttr)? (prop=formAttribute)? CLOSE_CURLY_BRACE_SYMBOL;

recordSummary :( RECORD_TEXT SUMMARY )OPEN_CURLY_BRACE_SYMBOL (templates+=template)+ CLOSE_CURLY_BRACE_SYMBOL;

printtemplate :( PRINT TEMPLATE )OPEN_CURLY_BRACE_SYMBOL (templates+=template)+ CLOSE_CURLY_BRACE_SYMBOL;

execute_prop : (ADD_TEXT | UPDATE | ADDUPDATE_TEXT);

fieldtasksattr : FIELDS_TEXT (COLON_SYMBOL | EQUALS_SYMBOL) OPEN_SQUARE_BRACE_SYMBOL flds+=identifier (COMMA_SYMBOL flds+=identifier)* CLOSE_SQUARE_BRACE_SYMBOL;

successmsgtaskattr : MESSAGE (COLON_SYMBOL | EQUALS_SYMBOL) msg+=expression;

urlredirtaskattr : URL (COLON_SYMBOL | EQUALS_SYMBOL) urlval+=expression (attr=formAttribute)?;

mailtaskattr : ((FROM (COLON_SYMBOL | EQUALS_SYMBOL) fromexpr=expression)  | (TO (COLON_SYMBOL | EQUALS_SYMBOL) toExpr+=expression(COMMA_SYMBOL toExpr+=expression)*) | (CC (COLON_SYMBOL | EQUALS_SYMBOL) ccExpr+=expression(COMMA_SYMBOL ccExpr+=expression)*) | (BCC (COLON_SYMBOL | EQUALS_SYMBOL) bccExpr+=expression(COMMA_SYMBOL bccExpr+=expression)*) | (REPLY TO (COLON_SYMBOL | EQUALS_SYMBOL) replyToExpr+=expression (COMMA_SYMBOL replyToExpr+=expression)* ) | SUBJECT (COLON_SYMBOL | EQUALS_SYMBOL) subjExpr=expression | MESSAGE (COLON_SYMBOL | EQUALS_SYMBOL) messExpr=expression | (ATTACHMENTS (COLON_SYMBOL | EQUALS_SYMBOL) attLi+=attachments (COMMA_SYMBOL attLi+=attachments)*) | (LANGUAGE (COLON_SYMBOL | EQUALS_SYMBOL) language=identifier) | (TEMPLATE (COLON_SYMBOL | EQUALS_SYMBOL) templateVal=identifier) | (CONTENT TYPE (COLON_SYMBOL | EQUALS_SYMBOL) conttype=contentType  (TRIM TAGS (COLON_SYMBOL | EQUALS_SYMBOL) trimTag=BOOLEAN_CONSTANT)?) )+;

smstaskattr : CONNECTION NAME (COLON_SYMBOL | EQUALS_SYMBOL) connectionExp=DOUBLE_QOUTE_CONSTANT  TO (COLON_SYMBOL | EQUALS_SYMBOL) toExp+=booleanExpression (COMMA_SYMBOL toExp+=booleanExpression)* MESSAGE (COLON_SYMBOL | EQUALS_SYMBOL) contentExp=expression;

setvaluetaskattr : VALUES_TEXT (COLON_SYMBOL | EQUALS_SYMBOL) OPEN_CURLY_BRACE_SYMBOL valuesExp+=mapKeyValPair (COMMA_SYMBOL valuesExp+=mapKeyValPair)* CLOSE_CURLY_BRACE_SYMBOL;

connecttaskattr : ACTION (COLON_SYMBOL | EQUALS_SYMBOL) actionExpr=expression ITEM NAME COLON_SYMBOL feedExpr=expression RECORD_TEXT TITLE COLON_SYMBOL recordTitleExpr=expression RECORD_TEXT DESCRIPTION COLON_SYMBOL recordDescExp=expression MESSAGE COLON_SYMBOL messageExpr=expression RECORD_TEXT SUMMARY COLON_SYMBOL recordSumExpr=expression;

pushtaskattr : SENDER TYPE (COLON_SYMBOL | EQUALS_SYMBOL) senderTypeExpr=expression TO (COLON_SYMBOL | EQUALS_SYMBOL) toExp+=booleanExpression (COMMA_SYMBOL toExp+=booleanExpression)* TITLE (COLON_SYMBOL | EQUALS_SYMBOL) titleExpr=expression MESSAGE (COLON_SYMBOL | EQUALS_SYMBOL) messageExpr=expression VIEW (COLON_SYMBOL | EQUALS_SYMBOL) viewExpr=expression;

customProcessWorkflow : WORKFLOW_TEXT OPEN_PARANTHESIS_SYMBOL script=workflow CLOSE_PARANTHESIS_SYMBOL;

customProcessAttr :  (eachAttr+=attributeRule)+ wf=customProcessWorkflow?
                  |  wf=customProcessWorkflow;

dataAccessAttrCriProp : identifier EQUALS_SYMBOL cri=criteria;

dataAccessAttributes : FIELDS_TEXT OPEN_PARANTHESIS_SYMBOL (attr+=attributeRule)+ CLOSE_PARANTHESIS_SYMBOL;

dataAccessAttr : (eachAttr=attributeRule) (cri=dataAccessAttrCriProp)? (attrs=dataAccessAttributes)?;

tasktype : (HIDE_FIELDS | SHOW_FIELDS | ENABLE_FIELDS | DISABLE_FIELDS | SUCCESS_MESSAGE_TEXT | URL_REDIRECTION | EMAIL_TEXT | SMS_TEXT | HIDE_ADD_ENTRY | HIDE_DELETE_ENTRY | SHOW_ADD_ENTRY | SHOW_DELETE_ENTRY | SET_FIELD_VALUE | ADD_RECORD | UPDATE_RECORD | DELETE_RECORD | CONNECT_TEXT | PUSH_TEXT | CUSTOM | INTEGRATION_TEXT);

taskconfig : (fieldtasksattr | successmsgtaskattr | urlredirtaskattr | mailtaskattr | smstaskattr | setvaluetaskattr | connecttaskattr | pushtaskattr | dataAccessAttr | customProcessAttr);

task : tName=identifier AS dname=DOUBLE_QOUTE_CONSTANT (OPEN_CURLY_BRACE_SYMBOL | OPEN_PARANTHESIS_SYMBOL)  TYPE (COLON_SYMBOL | EQUALS_SYMBOL) ttype=tasktype config=taskconfig?  (CLOSE_CURLY_BRACE_SYMBOL | CLOSE_PARANTHESIS_SYMBOL);

tasks : TASKS_TEXT OPEN_CURLY_BRACE_SYMBOL tsk+=task (tsk+=task)* CLOSE_CURLY_BRACE_SYMBOL;

rulestatus : (ENABLE | DISABLE);

ruleattr_desc : DESCRIPTION COLON_SYMBOL ruledesc=DOUBLE_QOUTE_CONSTANT;

ruleattr_cond : CONDITION (COLON_SYMBOL | EQUALS_SYMBOL) cond=booleanExpression;

ruleattr_executeon : EXECUTEON COLON_SYMBOL exeon=execute_prop;

ruleattr_tasks : TASKS_TEXT COLON_SYMBOL OPEN_SQUARE_BRACE_SYMBOL taskName+=identifier (COMMA_SYMBOL taskName+=identifier)* CLOSE_SQUARE_BRACE_SYMBOL;

ruleattr_status : STATUS_TEXT COLON_SYMBOL sts=rulestatus;

automationRule : rName=identifier AS dname=DOUBLE_QOUTE_CONSTANT OPEN_CURLY_BRACE_SYMBOL ( ruleattr_desc | ruleattr_cond | ruleattr_executeon | ruleattr_tasks | ruleattr_status )+ CLOSE_CURLY_BRACE_SYMBOL;

rules : RULES_TEXT OPEN_CURLY_BRACE_SYMBOL  rle+=automationRule (rle+=automationRule)* CLOSE_CURLY_BRACE_SYMBOL;

automation : AUTOMATION_TEXT OPEN_CURLY_BRACE_SYMBOL tsks=tasks (rls=rules)?  CLOSE_CURLY_BRACE_SYMBOL;

report_cond : CONDITION EQUALS_SYMBOL cond=booleanExpression;

report_fields : FIELDS_TEXT EQUALS_SYMBOL OPEN_SQUARE_BRACE_SYMBOL flds+=viewColumnName (COMMA_SYMBOL flds+=viewColumnName)* CLOSE_SQUARE_BRACE_SYMBOL;

report_format : FORMAT EQUALS_SYMBOL conformat=DOUBLE_QOUTE_CONSTANT;

conFormatOpt : cname=DOUBLE_QOUTE_CONSTANT OPEN_CURLY_BRACE_SYMBOL (report_cond)? (report_fields)? report_format CLOSE_CURLY_BRACE_SYMBOL;

conditionalFormat : CONDITIONAL_TEXT FORMATTING_TEXT OPEN_PARANTHESIS_SYMBOL conFormat+=conFormatOpt (conFormat+=conFormatOpt)* CLOSE_PARANTHESIS_SYMBOL;

relatedGroups : RELATEDGROUPS_TEXT OPEN_PARANTHESIS_SYMBOL relGroup+=relatedGroup (relGroup+=relatedGroup)* CLOSE_PARANTHESIS_SYMBOL;

relatedGroup : RELATEDGROUP_TEXT name=componentName OPEN_PARANTHESIS_SYMBOL viewDisplayName? (relatedList | customRelatedList)+ (relatedList)* CLOSE_PARANTHESIS_SYMBOL;

relatedList : RELATEDLIST_TEXT name=componentName OPEN_PARANTHESIS_SYMBOL viewDisplayName? BASED ON FIELD_TEXT fieldLinkName=viewColumnName SHOW ALL ROWS FROM formnme=componentName (OPEN_PARANTHESIS_SYMBOL (dispDet=viewColumnDef)+ CLOSE_PARANTHESIS_SYMBOL) fil=filter? CLOSE_PARANTHESIS_SYMBOL;

customRelatedList : CUSTOMRELATEDLIST_TEXT name=componentName OPEN_PARANTHESIS_SYMBOL viewDisplayName? FUNCTION EQUALS_SYMBOL fnc=simpleFunc CLOSE_PARANTHESIS_SYMBOL;

doubleWordActions : VIEW RECORD_TEXT
                           | LONG_TEXT PRESS_TEXT;

deviceConfig               : ( WEB_TEXT | PHONE_TEXT | TABLET_TEXT) OPEN_CURLY_BRACE_SYMBOL deviceSectionConfig* deviceSpecificComponentsConfig* deviceSpecificMenu? deviceCustomization? CLOSE_CURLY_BRACE_SYMBOL;

deviceCustomAttr           : (attributeRule | customLogo | colorOptions | customIcons | layoutCustomization | customCSS)+;

deviceCustomization        : CUSTOMIZE OPEN_CURLY_BRACE_SYMBOL deviceCustomAttr CLOSE_CURLY_BRACE_SYMBOL;

devicePreference           : PREFERENCE_TEXT OPEN_CURLY_BRACE_SYMBOL customIcon* CLOSE_CURLY_BRACE_SYMBOL ;

deviceSpecificMenu         : MENU_TEXT  OPEN_CURLY_BRACE_SYMBOL deviceUnused? deviceSpace* devicePreference? CLOSE_CURLY_BRACE_SYMBOL ;

deviceSectionConfig           : SECTION_TEXT name=componentName OPEN_CURLY_BRACE_SYMBOL (frmAttr=formAttribute)? (deviceSpecificFormConfig | deviceSpecificViewConfig | deviceSpecificPageConfig | deviceSpecificChatConfig | deviceSystemComponent | deviceDesignComponent )* CLOSE_CURLY_BRACE_SYMBOL;

deviceSpecificComponentsConfig      : (FORMS | REPORTS_TEXT) OPEN_CURLY_BRACE_SYMBOL deviceSpecificFormConfig* deviceSpecificViewConfig* CLOSE_CURLY_BRACE_SYMBOL;

deviceSpecificFormConfig        :  FORM_TEXT name=componentName OPEN_CURLY_BRACE_SYMBOL frmAttr=formAttribute? CLOSE_CURLY_BRACE_SYMBOL;

deviceSpecificViewCompType :   listGridSumViewType | calendarViewType | REPORTTYPES | VIEW | REPORT;

deviceSpecificViewConfig        :  viewType=deviceSpecificViewCompType  name=componentName OPEN_CURLY_BRACE_SYMBOL (viewProps=formAttribute)* (viewAttr+=deviceSpecificViewType)* CLOSE_CURLY_BRACE_SYMBOL;

deviceSpecificViewType         :  (viewType=QUICK_VIEW_TEXT | viewType=DETAIL_VIEW_TEXT) OPEN_PARANTHESIS_SYMBOL layout=deviceSpecificViewLayout menu=deviceSpecificViewMenu (actions=deviceSpecificViewAction)? CLOSE_PARANTHESIS_SYMBOL;

deviceSpecificPageConfig        :  PAGE name=componentName OPEN_CURLY_BRACE_SYMBOL (frmAttr=formAttribute)? CLOSE_CURLY_BRACE_SYMBOL;

deviceSpecificChatConfig        :  CHAT_TEXT name=componentName OPEN_CURLY_BRACE_SYMBOL (chatAttr=formAttribute)? CLOSE_CURLY_BRACE_SYMBOL;

deviceSystemComponent          : SYSTEMCOMPONENT_TEXT  OPEN_CURLY_BRACE_SYMBOL (systemCompProps+=formAttribute)* CLOSE_CURLY_BRACE_SYMBOL;

deviceDesignComponent          : DESIGNCOMPONENT_TEXT (designCompName=identifier)? OPEN_CURLY_BRACE_SYMBOL (designCompProps+=formAttribute)* CLOSE_CURLY_BRACE_SYMBOL;

deviceSpace                    : SPACE_TEXT spaceName=identifier OPEN_CURLY_BRACE_SYMBOL (spaceAttr+=formAttribute)? (deviceSpecificFormConfig | deviceSpecificViewConfig | deviceSpecificPageConfig | deviceSpecificChatConfig | deviceSystemComponent | deviceDesignComponent | deviceSectionConfig )* CLOSE_CURLY_BRACE_SYMBOL;

deviceUnused                   : UNUSED_TEXT OPEN_CURLY_BRACE_SYMBOL (deviceSpecificFormConfig | deviceSpecificViewConfig | deviceSpecificPageConfig | deviceSpecificChatConfig | deviceSystemComponent | deviceDesignComponent | deviceSectionConfig)* CLOSE_CURLY_BRACE_SYMBOL;

deviceSpecificViewLayout        : LAYOUT OPEN_PARANTHESIS_SYMBOL customLayout? formAttribute* deviceSpecificViewLayoutBlockMapping* deviceSpecificViewLayoutZMLConetnt? CLOSE_PARANTHESIS_SYMBOL;

customLayout					:  CUSTOMLAYOUTS_TEXT OPEN_PARANTHESIS_SYMBOL quickviewTemplates+ CLOSE_PARANTHESIS_SYMBOL;

quickviewTemplates			:  templateName=componentName OPEN_PARANTHESIS_SYMBOL (layoutconfig=formAttribute) CLOSE_PARANTHESIS_SYMBOL;

otherAppRelatedBockFieldWithCri : identifier (identifier)* EQUALS_SYMBOL (appLName=identifier DOT_SYMBOL formName=identifier DOT_SYMBOL lkpName=identifier) criteria;

deviceSpecificViewLayoutBlockMapping : blockname=componentName  OPEN_PARANTHESIS_SYMBOL ((attributeRule | otherAppRelatedBockFieldWithCri)+)?  (fieldMapping=deviceSpecificViewLayoutFieldMapping)? (fil=filter)? CLOSE_PARANTHESIS_SYMBOL;

deviceSpecificViewLayoutFieldMapping : FIELDS_TEXT OPEN_PARANTHESIS_SYMBOL (viewColumnDef)+ CLOSE_PARANTHESIS_SYMBOL;

deviceSpecificViewLayoutZMLConetnt  : ZML_TEXT OPEN_PARANTHESIS_SYMBOL content=DOUBLE_QOUTE_CONSTANT CLOSE_PARANTHESIS_SYMBOL;

deviceSpecificViewMenu         : MENU_TEXT OPEN_PARANTHESIS_SYMBOL deviceSpecificViewMenuHeader deviceSpecificViewMenuRecord? CLOSE_PARANTHESIS_SYMBOL;

deviceSpecificViewMenuHeader      : HEADER_TEXT OPEN_PARANTHESIS_SYMBOL deviceSpecificViewPermission* CLOSE_PARANTHESIS_SYMBOL;

deviceSpecificViewMenuRecord      : RECORD_TEXT OPEN_PARANTHESIS_SYMBOL deviceSpecificViewPermission+ CLOSE_PARANTHESIS_SYMBOL;

deviceSpecificViewAction         : ACTION OPEN_PARANTHESIS_SYMBOL (actions+=deviceSpecificViewActionTypes)+ CLOSE_PARANTHESIS_SYMBOL;

deviceSpecificViewActionTypes     : ON (position=RIGHT | position=LEFT )?  (act=SWIPE_TEXT | act=CLICK_TEXT | act=TAP_TEXT | act=PRESS_TEXT) OPEN_PARANTHESIS_SYMBOL (permissions+=deviceSpecificViewPermission)+ CLOSE_PARANTHESIS_SYMBOL
                                           | ON action=doubleWordActions OPEN_PARANTHESIS_SYMBOL (permissions+=deviceSpecificViewPermission)+ CLOSE_PARANTHESIS_SYMBOL;

deviceSpecificViewPermission      : per=doubleWordActions (AS dispName=DOUBLE_QOUTE_CONSTANT)?
                                           | perType=identifier (AS dispName=DOUBLE_QOUTE_CONSTANT)?
                                           | customActionAttribute;

customActionAttribute             : baseActName=DOUBLE_QOUTE_CONSTANT (AS dispName=DOUBLE_QOUTE_CONSTANT)?;

customActionAppFunction  : FUNCTION EQUALS_SYMBOL simpleFunc;

customActionAppWorkflow  :  WORKFLOW_TEXT EQUALS_SYMBOL identifier;

customActionWorkflow : customActionAppWorkflow | customActionAppFunction;

customActionFunc : DOUBLE_QOUTE_CONSTANT OPEN_PARANTHESIS_SYMBOL fnc=customActionWorkflow (disp+=customActionDisplayOptions disp+=customActionDisplayOptions?)? ( exc=EXECUTE_TEXT ACTION FOR COLLECTION_DATATYPE OF RECORDS_TEXT)?  (hed=customColumnHeader)? suc=customActionSuccessMess? con=report_cond? cnfMsg=customActionConfirmMessage? CLOSE_PARANTHESIS_SYMBOL;

customActionConfirmMessage : CONFIRMATION_TEXT bfr=DELAY_UNIT EXECUTION_TEXT OPEN_PARANTHESIS_SYMBOL (msgAttr=formAttribute)* CLOSE_PARANTHESIS_SYMBOL;

executeonAttr : scheduleStart |  scheduleEnd | frequency;

delayVal :  DELAY_UNIT WHOLE_NUMBER_CONSTANT (paymentUnit | MINUTES | HOURS);

lapsefield :  DELAY_UNIT viewColumnName;

scheduleProp : (delayValAttr=delayVal)? (FROM)? (fieldName=viewColumnName) (lapseAttr=lapsefield)? (AT lapseTime=DOUBLE_QOUTE_CONSTANT)?;

scheduleStart :  START EQUALS_SYMBOL (scheduleProp | DOUBLE_QOUTE_CONSTANT) ;

scheduleEnd  :  END EQUALS_SYMBOL scheduleProp;

frequency : FREQUENCY_TEXT EQUALS_SYMBOL  scheduleFreqTypes;

appWorkFlowActionsTypeDoubleWord  : ADD_TEXT OR_TEXT EDIT_TEXT;

recordEvent : RECORD_TEXT EVENT_TEXT EQUALS_SYMBOL wfScriptAction=appWorkFlowActionsType;

executionType : EXECUTION_TEXT TYPE EQUALS_SYMBOL (collectionRecord | eachRecord);

eachRecord : FOR EACH RECORD_TEXT;

collectionRecord : COLLECTION_DATATYPE OF RECORDS_TEXT;

appVariables : VARIABLES_TEXT OPEN_CURLY_BRACE_SYMBOL workflow CLOSE_CURLY_BRACE_SYMBOL;

appWorkFlows :  WORKFLOW_TEXT OPEN_CURLY_BRACE_SYMBOL (wfs+=appWorkFlow+ | gWfs+=appWorkFlowsByGroups+ ) CLOSE_CURLY_BRACE_SYMBOL;

appWorkFlowsByGroups :  wfType=identifier OPEN_CURLY_BRACE_SYMBOL (appWorkFlow+ | batchWorkflow+) CLOSE_CURLY_BRACE_SYMBOL;

 appWorkFlow :  linkName=identifier (AS dispName=DOUBLE_QOUTE_CONSTANT) OPEN_CURLY_BRACE_SYMBOL  ( recordEvent | executionType | props+=attributeRule | wfgroups+=appWorkFlowGroupNew | wfgroupsNew+=appWorkFlowGroupNewVersion| wflevels+=appWorkFlowGroupLevel | blueprintStart+=blueprintWfStart | blueprintStage+=blueprintWfStages | blueprintTransations+=blueprintWfTransitions)+  CLOSE_CURLY_BRACE_SYMBOL;

approvers : APPROVERS_TEXT OPEN_PARANTHESIS_SYMBOL formAttribute CLOSE_PARANTHESIS_SYMBOL;

appWorkFlowGroupLevel : ON (LEVEL_TEXT WHOLE_NUMBER_CONSTANT | PAYMENT_TEXT)  OPEN_CURLY_BRACE_SYMBOL approvers? appWorkFlowGroupNew* CLOSE_CURLY_BRACE_SYMBOL;

appWorkFlowGroupNewVersion : feType=appWorkFlowGroupNewVersionTypes OPEN_CURLY_BRACE_SYMBOL  (appWorkFlowActionsNew*) CLOSE_CURLY_BRACE_SYMBOL;

appWorkFlowGroupNewVersionTypes :
      ON? (LOAD_TEXT | VALIDATE_TEXT | USER | INPUT | UPDATE | ROW | FIELD_TEXT | RULES_TEXT | SCRIPT)
        (LOAD_TEXT | VALIDATE_TEXT | CLICK_TEXT | SUCCESS | USER | INPUT | UPDATE | ADD_TEXT | DELETE | ROW | FIELD_TEXT | RULES_TEXT | SCRIPT)*
        (OF field=sortColumn)?
    | ON (CLICK_TEXT | SUCCESS | ADD_TEXT | DELETE)
        (LOAD_TEXT | VALIDATE_TEXT | CLICK_TEXT | SUCCESS | USER | INPUT | UPDATE | ADD_TEXT | DELETE | ROW | FIELD_TEXT | RULES_TEXT | SCRIPT)+
        (OF field=sortColumn)?
    ;

appWorkFlowActionsType : ON ( appWorkFlowActionsTypeDoubleWord |ADD_TEXT | EDIT_TEXT | START | CLICK_TEXT | DELETE | SUCCESS | FAILURE | APAPPROVE_TEXT | APDENIAL_TEXT  | PAYMENT_TEXT | EXECUTE_TEXT | API_EXECUTION_TEXT);

appWorkFlowGroupNew : appWorkFlowActionsType OPEN_CURLY_BRACE_SYMBOL formAttribute? appWorkFlowActionsNew* CLOSE_CURLY_BRACE_SYMBOL;

appWorkFlowActionsNew : ACTIONS_TEXT  (OPEN_PARANTHESIS_SYMBOL cri=booleanExpression CLOSE_PARANTHESIS_SYMBOL)? OPEN_CURLY_BRACE_SYMBOL (appWorkFlowCustomProcessNew | appWorkFlowCustomProcess | supportedActionTypes | appWorkFlowScriptType | simpleFunc)* CLOSE_CURLY_BRACE_SYMBOL;

appWorkFlowScriptType : CUSTOM DELUGE SCRIPT OPEN_PARANTHESIS_SYMBOL wfScript=workflow CLOSE_PARANTHESIS_SYMBOL;

appWorkFlowCustomProcessTypes : ON? (LOAD_TEXT | VALIDATE_TEXT | CLICK_TEXT | SUCCESS | USER | INPUT | UPDATE | ADD_TEXT | DELETE | ROW | FIELD_TEXT | RULES_TEXT | SCRIPT)+  (OF field=sortColumn)?;

appWorkFlowCustomProcessNew : appWorkFlowCustomProcessTypes OPEN_CURLY_BRACE_SYMBOL workflow CLOSE_CURLY_BRACE_SYMBOL;

appWorkFlowCustomProcess : appWorkFlowCustomProcessTypes OPEN_PARANTHESIS_SYMBOL workflow CLOSE_PARANTHESIS_SYMBOL;

blueprintWfStart : START OPEN_CURLY_BRACE_SYMBOL  (START STAGE_TEXT EQUALS_SYMBOL startStage=DOUBLE_QOUTE_CONSTANT)? (chartData=blueprintWfChartData)? CLOSE_CURLY_BRACE_SYMBOL;

blueprintWfStages : STAGES OPEN_CURLY_BRACE_SYMBOL blueprintWfStage* CLOSE_CURLY_BRACE_SYMBOL;

blueprintWfStage : stageName=DOUBLE_QOUTE_CONSTANT OPEN_CURLY_BRACE_SYMBOL (chartData=blueprintWfChartData)? CLOSE_CURLY_BRACE_SYMBOL;

blueprintWfChartData : CHART DATA OPEN_CURLY_BRACE_SYMBOL props+=attributeColonRule+ CLOSE_CURLY_BRACE_SYMBOL;

blueprintWfTransitionBefore : DELAY_UNIT OPEN_CURLY_BRACE_SYMBOL (blueOwner+=blueprintWfTransitionOwner)? (transCri+=blueprintWfTransitionCriteria)? (tooltipMsg+=tooltip | prop+=attributeRule+ | confExecution+=blueprintWfTransitionBeforeConfExecution)*  CLOSE_CURLY_BRACE_SYMBOL;

blueprintWfTransitionCriteria : TRANSITION_TEXT identifier EQUALS_SYMBOL OPEN_PARANTHESIS_SYMBOL cri=booleanExpression CLOSE_PARANTHESIS_SYMBOL;

blueprintWfTransitionOwner : TRANSITION_TEXT OWNER_TEXT OPEN_PARANTHESIS_SYMBOL (prop+=attributeRule)* CLOSE_PARANTHESIS_SYMBOL;

blueprintWfTransitionBeforeConfExecution : CONFIRMATION_TEXT DELAY_UNIT EXECUTION_TEXT OPEN_PARANTHESIS_SYMBOL (prop+=attributeRule)+ CLOSE_PARANTHESIS_SYMBOL;

blueprintWfTransitionAfter : after=DELAY_UNIT OPEN_CURLY_BRACE_SYMBOL (blueprintAction+=appWorkFlowActionsNew)* CLOSE_CURLY_BRACE_SYMBOL;

blueprintWfDuring : DURING_TEXT OPEN_CURLY_BRACE_SYMBOL (attributeContentListRule | attributeRule)+ (setFields=setvalues)? CLOSE_CURLY_BRACE_SYMBOL;

blueprintWfTransitions : TRANSITIONS_TEXT OPEN_CURLY_BRACE_SYMBOL (blueprintWfTransitionParallel | blueprintWfTransitionNormal)* CLOSE_CURLY_BRACE_SYMBOL;

blueprintWfTransitionNormal : linkName=identifier (AS dispName=DOUBLE_QOUTE_CONSTANT) OPEN_CURLY_BRACE_SYMBOL ((TYPE EQUALS_SYMBOL wfType=identifier)|prop+=attributeRule)+  blueprintBefore=blueprintWfTransitionBefore (blueprintDuring=blueprintWfDuring)? blueprintAfter=blueprintWfTransitionAfter (chartData=blueprintWfChartData)? CLOSE_CURLY_BRACE_SYMBOL ;

blueprintWfTransitionParallel : linkName=identifier (AS dispName=DOUBLE_QOUTE_CONSTANT) OPEN_CURLY_BRACE_SYMBOL ((TYPE EQUALS_SYMBOL wfType=identifier)|prop+=attributeRule)+  BRANCHES_TEXT OPEN_CURLY_BRACE_SYMBOL (transNormal+=blueprintWfTransitionNormal)* CLOSE_CURLY_BRACE_SYMBOL CLOSE_CURLY_BRACE_SYMBOL;

setValueTaskNew  : (eachField+=defineVar)+;

subFormClientTask : (act=SHOW | act=HIDE) (tar=ADD_TEXT | tar=DELETE) ROW OF  comp+=identifier (COMMA_SYMBOL comp+=identifier)*  SEMICOLON_SYMBOL;

supportedActionTypes : (invokeurlStatement | setValueTaskNew | insertTaskStatement| updateMultiColumnStatement |assignmentStatement | clientTasks  | deleteStatement |  sendsmsStatement | pushnotificationStatement | sendmailStatement |  functionCallStatement | subFormClientTask);

userDefinedWorkFlows : (userDefinedFunctions | appWorkFlows)+;

appConfigOptions : (customization | reportConfig)+;

translation : TRANSLATION_TEXT OPEN_CURLY_BRACE_SYMBOL (eachLang=DOUBLE_QOUTE_CONSTANT | jsonStr=jsonExpr) CLOSE_CURLY_BRACE_SYMBOL;

batchVariables : VARIABLES_TEXT OPEN_PARANTHESIS_SYMBOL (funcParams (COMMA_SYMBOL funcParams)*) CLOSE_PARANTHESIS_SYMBOL;

batchWorkflow :  wfId=identifier OPEN_CURLY_BRACE_SYMBOL  ((TYPE EQUALS_SYMBOL wfType=identifier) | formAtt+=attributeRule)+ (batVar+=batchVariables)? (appWf+=appWorkFlowGroupNew)* CLOSE_CURLY_BRACE_SYMBOL;

connections : CONNECTIONS_TEXT OPEN_CURLY_BRACE_SYMBOL connection+ CLOSE_CURLY_BRACE_SYMBOL;

connection : componentName OPEN_PARANTHESIS_SYMBOL attributeRule+ CLOSE_PARANTHESIS_SYMBOL;

connectors : CONNECTORS_TEXT OPEN_CURLY_BRACE_SYMBOL connector+ CLOSE_CURLY_BRACE_SYMBOL;

connector : componentName OPEN_PARANTHESIS_SYMBOL attributeRule+ (connectorConfig)? attributeRule? CLOSE_PARANTHESIS_SYMBOL;

connectorConfig : CONFIGURATIONS_TEXT OPEN_PARANTHESIS_SYMBOL attributeRule+ CLOSE_PARANTHESIS_SYMBOL;

datasources : DATASOURCES_TEXT OPEN_CURLY_BRACE_SYMBOL datasourceDef+ CLOSE_CURLY_BRACE_SYMBOL;

datasourceDef : componentName OPEN_CURLY_BRACE_SYMBOL datasource+ CLOSE_CURLY_BRACE_SYMBOL;

datasource : attributeRule+ datasourceField+;

datasourceField : (MUST HAVE)? componentName OPEN_PARANTHESIS_SYMBOL fieldTypeDef attributeRule+ CLOSE_PARANTHESIS_SYMBOL;

contextualMessages : CONTEXTUAL_MESSAGE_TEXT OPEN_CURLY_BRACE_SYMBOL eachForm+ CLOSE_CURLY_BRACE_SYMBOL;

eachForm : componentName OPEN_CURLY_BRACE_SYMBOL eachContextualMessage+ CLOSE_CURLY_BRACE_SYMBOL;

eachContextualMessage : componentName OPEN_CURLY_BRACE_SYMBOL eachContextualMessageContents formAttribute CLOSE_CURLY_BRACE_SYMBOL;

eachContextualMessageContents : CONTEXTUAL_MESSAGE_CONTENTS_TEXT OPEN_CURLY_BRACE_SYMBOL (jsonStr=jsonExpr) CLOSE_CURLY_BRACE_SYMBOL;

uds :UDS_TEXT OPEN_CURLY_BRACE_SYMBOL (cntr=connectors | con=connections | datasrc=datasources)+ CLOSE_CURLY_BRACE_SYMBOL;

serviceHandlerFunctions : SERVICE HANDLERS_TEXT OPEN_CURLY_BRACE_SYMBOL servicehandlerGroup+ CLOSE_CURLY_BRACE_SYMBOL;
servicehandlerGroup : appWorkFlowActionsType OPEN_PARANTHESIS_SYMBOL (servicehandlerGroupAction | functionDefinition)* CLOSE_PARANTHESIS_SYMBOL;
servicehandlerGroupAction : identifier OPEN_PARANTHESIS_SYMBOL functionDefinition+ CLOSE_PARANTHESIS_SYMBOL;

panelPresets : PRESETS_TEXT OPEN_CURLY_BRACE_SYMBOL presetDefinition+ CLOSE_CURLY_BRACE_SYMBOL;

presetDefinition : presetName=identifier OPEN_CURLY_BRACE_SYMBOL attributeRule+ CLOSE_CURLY_BRACE_SYMBOL;

customAPI : CUSTOM API_TEXT OPEN_CURLY_BRACE_SYMBOL apiDef+ CLOSE_CURLY_BRACE_SYMBOL;

apiDef : API_TEXT name=componentName OPEN_CURLY_BRACE_SYMBOL
     (dispName=apiDisplayName)?
     (desc=apiDescription)?
     meth=apiMethod
     (contType=apiContentType)?
     (argType=apiArgumentType)?
     auth=apiAuthentication
     (scp=apiScope)?
     (respType=apiResponseType)?
     (statusCodes=apiStatusCodes)?
     act=apiActions
     CLOSE_CURLY_BRACE_SYMBOL
    ;

apiDisplayName : DISPLAY NAME EQUALS_SYMBOL val=DOUBLE_QOUTE_CONSTANT ;

apiDescription : DESCRIPTION EQUALS_SYMBOL val=DOUBLE_QOUTE_CONSTANT ;

apiMethod : METHOD EQUALS_SYMBOL typ=apiMethodType;
apiMethodType : POST | GET | PUT | DELETE;

apiContentType : CONTENT TYPE EQUALS_SYMBOL typ=apiContentTypeVal;
apiContentTypeVal : JSON_TEXT | FORM_DATA_TEXT;

apiArgumentType : ARGUMENT_TEXT TYPE EQUALS_SYMBOL typ=apiArgumentTypeVal;
apiArgumentTypeVal : KEY_VALUE_TEXT | JSON_TEXT;

apiAuthentication : AUTHENTICATION_TEXT EQUALS_SYMBOL typ=AUTH_TYPE;

apiScope : SCOPE_TEXT EQUALS_SYMBOL val=DOUBLE_QOUTE_CONSTANT;

apiResponseType : RESPONSE TYPE EQUALS_SYMBOL typ=apiResponseTypeVal;
apiResponseTypeVal : STANDARD_TEXT | CUSTOM;

apiStatusCodes : API_TEXT STATUS_TEXT CODES_TEXT OPEN_PARANTHESIS_SYMBOL cust+=apiStatusCodeCustom* CLOSE_PARANTHESIS_SYMBOL;

apiStatusCodeCustom : CUSTOM OPEN_PARANTHESIS_SYMBOL rc=apiResponseCodes sc=apiStatusCode CLOSE_PARANTHESIS_SYMBOL;

apiResponseCodes : RESPONSE CODES_TEXT EQUALS_SYMBOL val+=WHOLE_NUMBER_CONSTANT (COMMA_SYMBOL val+=WHOLE_NUMBER_CONSTANT)*;

apiStatusCode : STATUS_TEXT CODE_TEXT EQUALS_SYMBOL val=WHOLE_NUMBER_CONSTANT;

apiActions : ACTIONS_TEXT OPEN_PARANTHESIS_SYMBOL wf=workflow CLOSE_PARANTHESIS_SYMBOL;

allChats : CHATS_TEXT OPEN_CURLY_BRACE_SYMBOL chat* CLOSE_CURLY_BRACE_SYMBOL;

chatDef_alone : chat EOF;

chat : CHAT_TEXT name=componentName OPEN_CURLY_BRACE_SYMBOL
    (chatAttr+=chatAttribute)*
    CLOSE_CURLY_BRACE_SYMBOL;

chatAttribute : attributeRule | chatInstructions | chatPersonalization | chatFormsList | chatExtensions | chatGuardrails;

chatInstructions : INSTRUCTIONS_TEXT OPEN_CURLY_BRACE_SYMBOL (attr+=attributeRule)+ CLOSE_CURLY_BRACE_SYMBOL;

chatPersonalization : PERSONALIZATION_TEXT OPEN_CURLY_BRACE_SYMBOL (attr+=attributeRule)+ CLOSE_CURLY_BRACE_SYMBOL;

chatFormsList : FORMS OPEN_CURLY_BRACE_SYMBOL (frm+=identifier)+ CLOSE_CURLY_BRACE_SYMBOL;

chatExtensions : EXTENSIONS_TEXT OPEN_CURLY_BRACE_SYMBOL (ext+=chatExtensionAgent)+ CLOSE_CURLY_BRACE_SYMBOL;

chatExtensionAgent : agentType=componentName OPEN_CURLY_BRACE_SYMBOL (agt+=identifier)+ CLOSE_CURLY_BRACE_SYMBOL;

chatGuardrails : GUARDRAILS_TEXT OPEN_CURLY_BRACE_SYMBOL (attr+=attributeRule)+ CLOSE_CURLY_BRACE_SYMBOL;

appAttributeFile                   : appAttribute EOF;
formFile                           : form EOF;
viewFile                           : view EOF;
reportFile                         : report EOF;
newreportFile                      : newreport EOF;
pagesFile                          : pages EOF;
customizationFile                  : customization EOF;
profileFile                        : profile EOF;
rolesFile                          : roles EOF;
translationFile                    : translation EOF;
deviceCustomizationFile            : deviceCustomization EOF;
deviceSpecificMenuFile             : deviceSpecificMenu EOF;
deviceSpecificComponentsConfigFile : deviceSpecificComponentsConfig EOF;
deviceSpecificViewConfigFile       : deviceSpecificViewConfig EOF;
appWorkFlowFile                    : appWorkFlow EOF;
connectionFile                    : connection EOF;
batchWorkflowFile                  : batchWorkflow EOF;
appVariablesFile                   : appVariables EOF;
customAPIFile                      : customAPI EOF;

apiDefFile                         : apiDef EOF;
chatFile                           : chat EOF;
printTemplateFile                   : template EOF;
