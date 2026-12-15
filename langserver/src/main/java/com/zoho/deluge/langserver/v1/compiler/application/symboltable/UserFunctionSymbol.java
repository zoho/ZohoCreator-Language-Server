package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import com.zoho.deluge.langserver.v1.compiler.DelugeDataTypes.DataType;

import org.eclipse.lsp4j.Range;

import java.net.URI;
import java.util.Collections;
import java.util.List;

public class UserFunctionSymbol {

    public static final class FunctionParam {
        private final String name;
        private final DataType type;

        private final String formName;

        private final String typeName;

        public FunctionParam(String name, DataType type) {
            this(name, type, null);
        }

        public FunctionParam(String name, DataType type, String formName) {
            this(name, type, formName, null);
        }

        public FunctionParam(String name, DataType type, String formName, String typeName) {
            this.name = name;
            this.type = (type != null) ? type : DataType.OBJECT;
            this.formName = formName;
            this.typeName = typeName;
        }

        public String getName() { return name; }
        public DataType getType() { return type; }
        public String getFormName() { return formName; }
        public String getTypeName() { return typeName; }

        @Override
        public String toString() {
            return (formName != null ? formName : (type == DataType.NVIEW ? "form" : type.name().toLowerCase())) + " " + name;
        }
    }

    private final String   linkName;
    private final DataType returnType;
    private final List<FunctionParam> params;
    private final URI      sourceUri;

    public UserFunctionSymbol(String linkName, DataType returnType,
                              List<FunctionParam> params, URI sourceUri) {
        this.linkName   = linkName;
        this.returnType = (returnType != null) ? returnType : DataType.OBJECT;
        this.params     = (params != null) ? Collections.unmodifiableList(params)
                                           : Collections.emptyList();
        this.sourceUri  = sourceUri;
    }

    public String getLinkName()          { return linkName; }
    public DataType getReturnType()      { return returnType; }
    public List<FunctionParam> getParams() { return params; }
    public URI getSourceUri()            { return sourceUri; }

    private volatile URI duplicateOf;

    public URI getDuplicateOf()          { return duplicateOf; }
    public void setDuplicateOf(URI uri)  { this.duplicateOf = uri; }

    private volatile Range declarationRange;

    public Range getDeclarationRange()             { return declarationRange; }
    public void setDeclarationRange(Range range)   { this.declarationRange = range; }

    @Override
    public String toString() {
        return "UserFunctionSymbol{" + linkName + " -> " + returnType + '}';
    }
}
