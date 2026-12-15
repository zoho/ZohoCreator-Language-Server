package com.zoho.deluge.langserver.v1.compiler.report;

import java.io.StringReader;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.sax.SAXSource;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXParseException;
import org.xml.sax.XMLReader;

public final class CustomLayoutZml {

    private static final Logger LOGGER = Logger.getLogger(CustomLayoutZml.class.getName());

    private static final String SCHEMA = "/creator-zml/schema-pageelemzml.xsd";

    private static volatile Schema schema;
    private static volatile boolean schemaFailed;

    private CustomLayoutZml() {
    }

    public static String contentOf(String rawValue) {
        String value = rawValue == null ? "" : rawValue.trim();
        if (value.startsWith("\"") || value.startsWith("'")) {
            value = value.substring(1, value.length() - 1);
        }
        return value.replace("\\n", "");
    }

    public static String validate(String content) {
        Schema s = schema();
        if (s == null) {
            return null;
        }
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            XMLReader reader = factory.newSAXParser().getXMLReader();
            s.newValidator().validate(new SAXSource(reader, new InputSource(new StringReader(content))));
            return null;
        } catch (SAXParseException e) {
            String msg = e.getMessage() != null ? e.getMessage() : "";
            return msg.replaceAll("cvc[a-zA-Z_0-9-\\.]*:", "").trim();
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "ZML validation skipped", e);
            return null;
        }
    }

    public static List<String> usedFields(String content) {
        List<String> fields = new ArrayList<>();
        Document doc;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(null);
            doc = builder.parse(new InputSource(new StringReader(content)));
        } catch (Exception e) {
            return fields;
        }
        NodeList texts = doc.getElementsByTagName("text");
        for (int i = 0; i < texts.getLength(); i++) {
            Element elem = (Element) texts.item(i);
            if (!elem.getAttribute("value").equals("None")
                    && !elem.getAttribute("type").equalsIgnoreCase("Text")) {
                fields.add(elem.getAttribute("value"));
            }
        }
        NodeList images = doc.getElementsByTagName("image");
        for (int i = 0; i < images.getLength(); i++) {
            Element elem = (Element) images.item(i);
            if (elem.getAttribute("type").equalsIgnoreCase("field")
                    && !elem.getAttribute("value").equals("None")) {
                fields.add(elem.getAttribute("value"));
            }
        }
        return fields;
    }

    private static Schema schema() {
        Schema s = schema;
        if (s != null || schemaFailed) {
            return s;
        }
        synchronized (CustomLayoutZml.class) {
            if (schema == null && !schemaFailed) {
                try {
                    URL url = CustomLayoutZml.class.getResource(SCHEMA);
                    if (url == null) {
                        schemaFailed = true;
                        return null;
                    }
                    schema = SchemaFactory.newDefaultInstance().newSchema(new StreamSource(url.toExternalForm()));
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "Custom layout ZML schema could not be loaded", e);
                    schemaFailed = true;
                }
            }
            return schema;
        }
    }
}
