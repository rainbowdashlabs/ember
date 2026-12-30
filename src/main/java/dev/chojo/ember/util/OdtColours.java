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
import java.util.List;
import java.util.Set;

/**
 * The colours and highlights of an OpenDocument text. A text looks the way its character style sets it,
 * else the way its paragraph style does.
 */
final class OdtColours extends DocumentColours {
    private static final String CONTENT = "content.xml";
    private static final String STYLES = "styles.xml";

    private static final String OFFICE = "urn:oasis:names:tc:opendocument:xmlns:office:1.0";
    private static final String STYLE = "urn:oasis:names:tc:opendocument:xmlns:style:1.0";
    private static final String TEXT = "urn:oasis:names:tc:opendocument:xmlns:text:1.0";
    private static final String FO = "urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0";

    /** What stands between words without being text, and looks like the text around it. */
    private static final Set<String> SPACING = Set.of("s", "tab", "line-break", "soft-page-break");

    private OdtColours() {}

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
                colours.mark(paragraph, colours.lookOf("paragraph", paragraph, TextLook.PLAIN));
            }
        }
        document.replace(CONTENT, content);
        return document.bytes();
    }

    private void collect(Document document, String section) {
        for (Element holder : elements(document, OFFICE, section)) {
            for (Element style : SafeXml.children(holder, "style")) {
                String family = style.getAttributeNS(STYLE, "family");
                Element properties = SafeXml.child(style, "text-properties");
                styles.add(
                        key(family, style.getAttributeNS(STYLE, "name")),
                        colourSetBy(properties),
                        highlightSetBy(properties),
                        key(family, style.getAttributeNS(STYLE, "parent-style-name")));
            }
        }
    }

    private static String key(String family, String name) {
        return family + "/" + name;
    }

    private static @Nullable String colourSetBy(@Nullable Element properties) {
        if (properties == null) return null;
        if ("true".equals(properties.getAttributeNS(STYLE, "use-window-font-color"))) return TextLook.NONE;
        return TextLook.hex(properties.getAttributeNS(FO, "color"));
    }

    private static @Nullable String highlightSetBy(@Nullable Element properties) {
        if (properties == null) return null;
        String background = properties.getAttributeNS(FO, "background-color");
        return "transparent".equals(background) ? TextLook.NONE : TextLook.hex(background);
    }

    private TextLook lookOf(String family, Element element, TextLook inherited) {
        return styles.look(key(family, element.getAttributeNS(TEXT, "style-name")), inherited);
    }

    @Override
    protected boolean isNeutral(Node node) {
        return false;
    }

    @Override
    protected boolean isGroup(Node node) {
        return TEXT.equals(node.getNamespaceURI()) && "span".equals(node.getLocalName());
    }

    @Override
    protected TextLook lookOfGroup(Element group, TextLook inherited) {
        return lookOf("text", group, inherited);
    }

    @Override
    protected @Nullable TextLook lookOfText(Node node, TextLook inherited) {
        boolean spacing = TEXT.equals(node.getNamespaceURI()) && SPACING.contains(node.getLocalName());
        return node instanceof Text || spacing ? inherited : null;
    }

    @Override
    protected Node marker(Node beside, String marker) {
        return beside.getOwnerDocument().createTextNode(marker);
    }
}
