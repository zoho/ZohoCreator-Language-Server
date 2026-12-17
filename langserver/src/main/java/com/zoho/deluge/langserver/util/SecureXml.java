package com.zoho.deluge.langserver.util;

import java.nio.file.Path;

import javax.xml.XMLConstants;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;

import org.xml.sax.SAXException;

/**
 * XML parsing and path helpers for content that comes from workspace files.
 * Workspace files may come from an untrusted repository, so DOCTYPEs and
 * external entities are rejected and file references stay inside their base directory.
 */
public final class SecureXml {

    private SecureXml() {}

    /** Returns a SAX parser that rejects DOCTYPE declarations and never resolves external entities or DTDs. */
    public static SAXParser newSaxParser(boolean namespaceAware)
            throws ParserConfigurationException, SAXException {
        SAXParserFactory factory = SAXParserFactory.newInstance();
        factory.setNamespaceAware(namespaceAware);
        factory.setValidating(false);
        factory.setXIncludeAware(false);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        SAXParser parser = factory.newSAXParser();
        parser.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        parser.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        return parser;
    }

    /**
     * Resolves {@code name} against {@code baseDir}. Returns {@code null} when the name is
     * absolute, contains a backslash or a {@code ..} segment, or otherwise lands outside {@code baseDir}.
     */
    public static Path resolveWithin(Path baseDir, String name) {
        if (baseDir == null || name == null || name.isEmpty() || name.indexOf('\\') >= 0) {
            return null;
        }
        Path relative;
        try {
            relative = Path.of(name);
        } catch (RuntimeException e) {
            return null;
        }
        if (relative.isAbsolute() || relative.getRoot() != null) {
            return null;
        }
        for (Path part : relative) {
            if ("..".equals(part.toString())) {
                return null;
            }
        }
        Path base = baseDir.toAbsolutePath().normalize();
        Path resolved = base.resolve(relative).normalize();
        return resolved.startsWith(base) ? resolved : null;
    }
}
