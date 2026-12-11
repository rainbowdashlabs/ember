/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.jspecify.annotations.Nullable;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

/**
 * XML from outside, read without what makes it dangerous: no document type, no external entities or schemas, no
 * includes. Namespaces are kept, and elements are found by their local name, so a file reads the same whatever
 * prefix it gives its namespace.
 */
public final class SafeXml {
    private SafeXml() {}

    /**
     * Reads a document.
     *
     * @param data the document's bytes
     * @return the document
     * @throws IOException where the bytes are no well-formed XML or name a document type
     */
    public static Document parse(byte[] data) throws IOException {
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler());
            return builder.parse(new ByteArrayInputStream(data));
        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException("The XML cannot be read", e);
        }
    }

    /**
     * The direct children of an element with a local name.
     *
     * @param parent    the element, or null
     * @param localName the name without its namespace prefix
     * @return the children, none for no element
     */
    public static List<Element> children(@Nullable Element parent, String localName) {
        var found = new ArrayList<Element>();
        if (parent == null) return found;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && localName.equals(element.getLocalName())) found.add(element);
        }
        return found;
    }

    /**
     * The first direct child of an element with a local name.
     *
     * @param parent    the element, or null
     * @param localName the name without its namespace prefix
     * @return the child, or null where there is none
     */
    public static @Nullable Element child(@Nullable Element parent, String localName) {
        if (parent == null) return null;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && localName.equals(element.getLocalName())) return element;
        }
        return null;
    }

    /**
     * The text of an element down a path of local names, stripped.
     *
     * @param parent the element to start from, or null
     * @param path   the local names to follow; none reads the element itself
     * @return the text, or null where an element is missing or holds only blanks
     */
    public static @Nullable String text(@Nullable Element parent, String... path) {
        Element current = parent;
        for (String name : path) current = child(current, name);
        if (current == null) return null;
        String content = current.getTextContent();
        return content == null || content.isBlank() ? null : content.strip();
    }
}
