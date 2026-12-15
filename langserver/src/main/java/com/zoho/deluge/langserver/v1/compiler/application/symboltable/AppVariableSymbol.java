package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;
import org.eclipse.lsp4j.Range;

public class AppVariableSymbol {

    public static final String DEFAULT_GROUP = "$default";

    private final String variableName;
    private final String groupName;
    private final DataType dataType;
    private final Range declarationRange;

    public AppVariableSymbol(String variableName, String groupName,
                             DataType dataType, Range declarationRange) {
        this.variableName     = variableName;
        this.groupName        = groupName != null ? groupName : DEFAULT_GROUP;
        this.dataType         = dataType  != null ? dataType  : DataType.OBJECT;
        this.declarationRange = declarationRange;
    }

    public String getVariableName() {
        return variableName;
    }

    public String getGroupName() {
        return groupName;
    }

    public DataType getDataType() {
        return dataType;
    }

    public Range getDeclarationRange() {
        return declarationRange;
    }

    public boolean isCollection() {
        return dataType == DataType.LIST || dataType == DataType.MAP;
    }

    @Override
    public String toString() {
        return "AppVariableSymbol{group='" + groupName + "', name='" + variableName
                + "', type=" + dataType + '}';
    }
}
