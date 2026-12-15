package com.zoho.deluge.langserver.v1.compiler;

import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;

public class DelugeConstant
{
    private String name;
	private DataType dataType;
	public DelugeConstant(String name, DataType dataType) {
		super();
        this.name = name;
		this.dataType = dataType;
	}
	public String getName() {
		return name;
	}
	public void setName(String name) {
		this.name = name;
	}
	public DataType getDataType() {
		return dataType;
	}
	public void setDataType(DataType type) {
		this.dataType = type;
	}
}
