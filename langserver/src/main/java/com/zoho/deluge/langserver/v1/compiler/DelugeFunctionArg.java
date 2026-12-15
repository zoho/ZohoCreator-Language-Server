package com.zoho.deluge.langserver.v1.compiler;

public class DelugeFunctionArg
{
	public DelugeFunctionArg(String dataType, String name, Boolean mandatory, String key) {
		super();
		this.dataType = dataType;
		this.name = name;
		this.mandatory = mandatory;
		this.key = key;
	}
	private String dataType;
	private String name;
	private Boolean mandatory;
	private String key;

	public String getDataType() {
		return dataType;
	}
	public void setDataType(String dataType) {
		this.dataType = dataType;
	}
	public String getName() {
		return name;
	}
	public void setName(String name) {
		this.name = name;
	}
	public Boolean getMandatory() {
		return mandatory;
	}
	public void setMandatory(Boolean mandatory) {
		this.mandatory = mandatory;
	}
	public String getKey() {
		return key;
	}
	public void setKey(String key) {
		this.key = key;
	}
}
