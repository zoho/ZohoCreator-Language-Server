package com.zoho.deluge.langserver.v1.compiler;

import org.eclipse.lsp4j.Range;

import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import com.zoho.deluge.langserver.v1.compiler.application.symboltable.FormSymbol;

public class DeclaredVariable{

	private final Range declaredRange;
	private DataType datatype;
	private Range scopeRange;

	private FormSymbol fetchedFormSymbol;

	private boolean untypedLoopElement;

	public boolean isUntypedLoopElement() {
		return untypedLoopElement;
	}

	public void setUntypedLoopElement(boolean untypedLoopElement) {
		this.untypedLoopElement = untypedLoopElement;
	}

	private boolean exceptionVariable;

	private boolean lookupValue;

	public boolean isLookupValue() {
		return lookupValue;
	}

	public void setLookupValue(boolean lookupValue) {
		this.lookupValue = lookupValue;
	}

	private boolean lookupElement;

	public boolean isLookupElement() {
		return lookupElement;
	}

	public void setLookupElement(boolean lookupElement) {
		this.lookupElement = lookupElement;
	}

	public DeclaredVariable(Range declaredRange, DataType datatype) {
		super();
		this.declaredRange = declaredRange;
		this.datatype = datatype;
	}

	public Range getDeclaredRange() {
		return declaredRange;
	}

	public DataType getDatatype() {
		return datatype;
	}

	public void setDatatype(DataType datatype) {
		this.datatype = datatype;
	}

	public Range getScopeRange() {
		return scopeRange;
	}

	public void setScopeRange(Range scopeRange) {
		this.scopeRange = scopeRange;
	}

	public FormSymbol getFetchedFormSymbol() {
		return fetchedFormSymbol;
	}

	public void setFetchedFormSymbol(FormSymbol fetchedFormSymbol) {
		this.fetchedFormSymbol = fetchedFormSymbol;
	}

	public boolean isExceptionVariable() {
		return exceptionVariable;
	}

	public void setExceptionVariable(boolean exceptionVariable) {
		this.exceptionVariable = exceptionVariable;
	}
}
