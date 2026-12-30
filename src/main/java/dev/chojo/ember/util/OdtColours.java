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
import org.w3c.dom.Text;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Carries the text colours of an OpenDocument text through Pandoc, whose reader drops them.
 *
 * <p>Coloured text is framed by marker characters no document uses, which reach Pandoc as part of the
 * text: {@code U+FDD0}, the six digits of the colour and {@code U+FDD1} before it, {@code U+FDD2} after
 * it. The filter {@code templates/pandoc/import-colours.lua} turns them into the spans the editor writes.
 *
 * <p>The colour of a text is the one its character style sets, else the one of its paragraph style, each
 * looked up through the styles it builds on. Black and white are left out: they are the colours of plain
 * text on paper and on a dark background, and set for good they would be unreadable in one of the two
 * themes. The text of a link keeps the colour links have.
 */
final class OdtColours {
    private static final String CONTENT = "content.xml";
    private static final String STYLES = "styles.xml";

    private static final String OFFICE = "urn:oasis:names:tc:opendocument:xmlns:office:1.0";
    private static final String STYLE = "urn:oasis:names:tc:opendocument:xmlns:style:1.0";
    private static final String TEXT = "urn:oasis:names:tc:opendocument:xmlns:text:1.0";
    private static final String FO = "urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0";

    private static final char OPEN = '﷐';
    private static final char OPENED = '﷑';
    private static final char CLOSE = '﷒';

    /** The colour of text that is to be left as plain text. */
    private static final String PLAIN = "";

    private static final Pattern HEX = Pattern.compile("#[0-9a-f]{6}");
    private static final Set<String> PAPER_COLOURS = Set.of("#000000", "#ffffff");

    /** What stands between words without being text, and takes the colour of the text around it. */
    private static final Set<String> SPACING = Set.of("s", "tab", "line-break", "soft-page-break");

    /** More styles than any style builds on, so styles naming each other in a circle come to an end. */
    private static final int MAX_ANCESTORS = 32;

    private final Map<String, Style> styles = new HashMap<>();

    private OdtColours() {}

    /**
     * What one style sets.
     *
     * @param colour the colour, {@link #PLAIN} for plain text, or null where the style sets none
     * @param parent the key of the style it builds on, which may not exist
     */
    private record Style(@Nullable String colour, String parent) {}

    /**
     * Frames the coloured text of a document with the markers.
     *
     * @param odt the bytes of an OpenDocument text
     * @return the document with its coloured text marked
     * @throws IOException where the document cannot be read or written
     */
    static byte[] marked(byte[] odt) throws IOException {
        var document = new OfficePackage(odt, CONTENT);
        var content = document.xml(CONTENT).orElseThrow();
        var colours = new OdtColours();
        var shared = document.xml(STYLES);
        if (shared.isPresent()) colours.collect(shared.get(), "styles");
        colours.collect(content, "automatic-styles");
        for (String name : List.of("p", "h")) {
            for (Element paragraph : elements(content, TEXT, name)) {
                colours.mark(paragraph, colours.colourOf("paragraph", paragraph, PLAIN));
            }
        }
        document.replace(CONTENT, content);
        return document.bytes();
    }

    private static List<Element> elements(Document document, String namespace, String name) {
        var found = document.getElementsByTagNameNS(namespace, name);
        var elements = new ArrayList<Element>(found.getLength());
        for (int i = 0; i < found.getLength(); i++) elements.add((Element) found.item(i));
        return elements;
    }

    private void collect(Document document, String section) {
        for (Element holder : elements(document, OFFICE, section)) {
            for (Element style : SafeXml.children(holder, "style")) {
                String family = style.getAttributeNS(STYLE, "family");
                styles.put(
                        key(family, style.getAttributeNS(STYLE, "name")),
                        new Style(colourSetBy(style), key(family, style.getAttributeNS(STYLE, "parent-style-name"))));
            }
        }
    }

    private static String key(String family, String name) {
        return family + "/" + name;
    }

    private static @Nullable String colourSetBy(Element style) {
        Element properties = SafeXml.child(style, "text-properties");
        if (properties == null) return null;
        if ("true".equals(properties.getAttributeNS(STYLE, "use-window-font-color"))) return PLAIN;
        String colour = properties.getAttributeNS(FO, "color").toLowerCase(Locale.ROOT);
        if (!HEX.matcher(colour).matches()) return null;
        return PAPER_COLOURS.contains(colour) ? PLAIN : colour;
    }

    private String colourOf(String family, Element element, String inherited) {
        Style style = styles.get(key(family, element.getAttributeNS(TEXT, "style-name")));
        for (int i = 0; style != null && i < MAX_ANCESTORS; i++) {
            if (style.colour() != null) return style.colour();
            style = styles.get(style.parent());
        }
        return inherited;
    }

    /**
     * Marks the text inside an element. Neighbours of one colour share one pair of markers, set around
     * whole formatted passages rather than inside them, so bold text stays bold in markdown.
     */
    private void mark(Element parent, String inherited) {
        var run = new ArrayList<Node>();
        String runColour = PLAIN;
        for (Node child : childrenOf(parent)) {
            String colour = singleColour(child, inherited);
            if (colour == null || !colour.equals(runColour)) {
                frame(run, runColour);
                run.clear();
            }
            if (colour != null) {
                run.add(child);
                runColour = colour;
            } else if (isSpan(child)) {
                mark((Element) child, colourOf("text", (Element) child, inherited));
            }
        }
        frame(run, runColour);
    }

    private static List<Node> childrenOf(Node parent) {
        var children = new ArrayList<Node>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) children.add(node);
        return children;
    }

    /** The one colour everything in a node has, or null where it has several or holds more than text. */
    private @Nullable String singleColour(Node node, String inherited) {
        if (node instanceof Text) return inherited;
        if (!TEXT.equals(node.getNamespaceURI())) return null;
        if (SPACING.contains(node.getLocalName())) return inherited;
        if (!isSpan(node)) return null;
        String own = colourOf("text", (Element) node, inherited);
        for (Node child : childrenOf(node)) {
            if (!own.equals(singleColour(child, own))) return null;
        }
        return own;
    }

    private static boolean isSpan(Node node) {
        return TEXT.equals(node.getNamespaceURI()) && "span".equals(node.getLocalName());
    }

    private static void frame(List<Node> run, String colour) {
        if (colour.equals(PLAIN)
                || run.stream().allMatch(node -> node.getTextContent().isBlank())) return;
        Node first = run.getFirst();
        Node last = run.getLast();
        Node parent = first.getParentNode();
        Document document = first.getOwnerDocument();
        parent.insertBefore(document.createTextNode(OPEN + colour.substring(1) + OPENED), first);
        parent.insertBefore(document.createTextNode(String.valueOf(CLOSE)), last.getNextSibling());
    }
}
