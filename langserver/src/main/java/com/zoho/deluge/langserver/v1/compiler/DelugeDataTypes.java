package com.zoho.deluge.langserver.v1.compiler;

public class DelugeDataTypes {

	public static final String OBJECT = "common";
	public static final String NUMBER = "number";
	public static final String BOOLEAN  = "bool";
	public static final String NULL = "null";
	public static final String MAP = "key-value";
	public static final String LIST = "list";
	public static final String COLLECTION = "collection";
	public static final String DECIMAL = "decimal";
    public static final String FILE = "file";
    public static final String TEXT = "text";
    public static final String DATE_TIME = "date-time";
	public static final String XML = "xml";
    public static final String NVIEW = "nview";

	public enum DataType
	{
		OBJECT(DelugeDataTypes.OBJECT),
		STRING(DelugeDataTypes.TEXT),
		NUMBER(DelugeDataTypes.NUMBER),
		BOOLEAN(DelugeDataTypes.BOOLEAN),
		NULL(DelugeDataTypes.NULL),
		MAP(DelugeDataTypes.MAP),
		LIST(DelugeDataTypes.LIST),
		COLLECTION(DelugeDataTypes.COLLECTION),
		DECIMAL(DelugeDataTypes.DECIMAL),
		FILE(DelugeDataTypes.FILE),
		TIMESTAMP(DelugeDataTypes.DATE_TIME),
		XML(DelugeDataTypes.XML),
		DATE(DelugeDataTypes.DATE_TIME),
        NVIEW(DelugeDataTypes.NVIEW),

        TIME("time"),

        COMPOSITE("composite");

		private final String value;

		DataType(String value)
		{
			this.value = value;
		}

		public static DataType getDataType(String value)
		{

			if (value != null)
			{
				switch (value.toUpperCase())
				{
					case "STRING":    return STRING;
					case "BIGINT":    return NUMBER;
					case "BOOLEAN":   return BOOLEAN;
					case "TIMESTAMP": return TIMESTAMP;
					case "DATE":      return TIMESTAMP;
					case "MAP":       return MAP;
					case "OBJECT":    return OBJECT;
					default:          break;
				}
			}
			for(DataType datatype : values())
			{
				if(datatype.value.equalsIgnoreCase(value))
				{
					return datatype;
				}
			}
			return DataType.OBJECT;

		}

		public String getValue()
		{
			return this.value;
		}

	}

}
