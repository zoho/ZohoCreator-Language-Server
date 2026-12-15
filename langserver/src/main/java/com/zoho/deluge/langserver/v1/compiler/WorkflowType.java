package com.zoho.deluge.langserver.v1.compiler;

public enum WorkflowType {

    FORMULA,

    ON_LOAD,

    ON_SUBMIT,

    ON_COMMIT,

    ON_VALIDATE,

    ON_EDIT_VALIDATE,

    ON_ADD,

    ON_EDIT,

    ON_DELETE,

    ON_DELETE_VALIDATE,

    ON_CLICK,

    CUSTOM_ACTION,

    ON_SUCCESS,

    ON_UPDATE,

    ON_CHANGE,

    ON_ADD_ROW,

    ON_DELETE_ROW,

    ON_ROW_CHANGE,

    DEFAULT,

    ON_APPROVE,

    ON_REJECT,

    PAGE_SCRIPT,

    PAGE_SNIPPET,

    BATCH;

    public boolean isDeleteWorkflow() {
        return this == ON_DELETE || this == ON_DELETE_VALIDATE;
    }

    public boolean isCommitOrSubmitWorkflow() {
        return this == ON_COMMIT || this == ON_SUBMIT || this == ON_VALIDATE
                || this == ON_EDIT_VALIDATE || this == ON_DELETE_VALIDATE || this == ON_SUCCESS
                || this == ON_APPROVE || this == ON_REJECT;
    }

    public boolean isFormulaContext() {
        return this == FORMULA;
    }

    public boolean isCustomWorkflow() {
        return isStandalone();
    }

    public boolean isStandalone() {
        return this == DEFAULT || this == PAGE_SCRIPT || this == PAGE_SNIPPET || this == BATCH;
    }

    public boolean isSubFormAction() {
        return this == ON_ADD_ROW || this == ON_DELETE_ROW || this == ON_ROW_CHANGE;
    }

    public boolean isSubmitWorkflow() {
        return this == ON_SUBMIT || this == ON_VALIDATE || this == ON_EDIT_VALIDATE;
    }

    public boolean isFormWorkflow() {
        return !isStandalone() && this != FORMULA;
    }

    public boolean isAlertWorkflow() {
        return this == ON_LOAD || this == ON_SUBMIT || this == ON_VALIDATE
                || this == ON_EDIT_VALIDATE || this == ON_DELETE || this == ON_DELETE_VALIDATE
                || this == ON_ADD || this == ON_EDIT || this == ON_CHANGE
                || this == ON_CLICK
                || isSubFormAction();
    }

    public boolean isClientActionWorkflow() {
        return this == ON_LOAD || this == ON_CHANGE || isSubFormAction();
    }

    public boolean isReloadWorkflow() {
        return this == ON_LOAD || this == ON_COMMIT || this == ON_SUBMIT
                || this == ON_CLICK || this == ON_UPDATE || this == ON_VALIDATE
                || this == ON_EDIT_VALIDATE || this == ON_DELETE_VALIDATE
                || this == ON_SUCCESS || this == ON_CHANGE
                || this == ON_APPROVE || this == ON_REJECT;
    }

    public boolean isSuccessMessageWorkflow() {
        return this == ON_COMMIT || this == ON_SUCCESS || this == ON_CLICK || this == CUSTOM_ACTION;
    }

    public boolean isOldVariableAllowed() {
        return this == ON_EDIT || this == ON_EDIT_VALIDATE;
    }

    public boolean isApprovalWorkflow() {
        return this == ON_APPROVE || this == ON_REJECT;
    }

    public boolean isAsyncRestricted() {
        return this == ON_LOAD || this == ON_VALIDATE || this == ON_EDIT_VALIDATE
                || this == ON_DELETE_VALIDATE || this == ON_CHANGE || this == ON_UPDATE
                || this == ON_CLICK || this == CUSTOM_ACTION || this == FORMULA
                || this == PAGE_SCRIPT || this == PAGE_SNIPPET || this == BATCH
                || isSubFormAction();
    }

    public String displayName() {
        switch (this) {
            case ON_LOAD: return "On Load";
            case ON_VALIDATE: case ON_EDIT_VALIDATE: return "On Validate";
            case ON_DELETE_VALIDATE: return "On Delete - On Validate";
            case ON_SUCCESS: return "On Success";
            case ON_CHANGE: return "On User Input";
            case ON_UPDATE: return "On Update";
            case ON_CLICK: return "On Click";
            case CUSTOM_ACTION: return "Custom Action";
            case ON_ADD_ROW: return "On Add Row";
            case ON_DELETE_ROW: return "On Delete Row";
            case ON_ROW_CHANGE: return "Subform On User Input";
            case PAGE_SCRIPT: return "Page Script";
            case PAGE_SNIPPET: return "Page Snippet";
            case BATCH: return "Batch Workflow";
            case FORMULA: return "Formula";
            default: return name();
        }
    }
}
