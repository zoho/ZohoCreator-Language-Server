package com.zoho.deluge.langserver.v1.provider.navigation;

import com.zoho.deluge.langserver.v1.compiler.application.symboltable.SymbolReferenceIndex;

public record SymbolRef(SymbolReferenceIndex.Kind kind, String key, String name) {

    public static SymbolRef of(SymbolReferenceIndex.Kind kind, String key) {
        String k = key.toLowerCase();
        return new SymbolRef(kind, k, k.substring(k.lastIndexOf('.') + 1));
    }

    public String owner() {
        int dot = key.indexOf('.');
        return dot > 0 ? key.substring(0, dot) : null;
    }

    public String member() {
        int dot = key.indexOf('.');
        return dot >= 0 ? key.substring(dot + 1) : key;
    }
}
