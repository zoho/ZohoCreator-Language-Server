package com.zoho.deluge.langserver.util;

import java.net.URI;

@FunctionalInterface
public interface IOReader {
    String read(URI uri) throws Exception;
}
