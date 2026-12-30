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

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The colours and highlights of a Word document. A text looks the way it is formatted itself, else the way
 * its character style sets it, else its paragraph style.
 *
 * <p>The colours of Word's own heading and title styles are left out: every heading has one without anybody
 * having picked it, and an imported heading is to look like the others. A heading coloured by hand keeps its
 * colour.
 *
 * <p>Word's highlighter is taken off the text once it is marked, because Pandoc writes it as a span nothing
 * here shows.
 */
final class DocxColours extends DocumentColours {
    private static final String BODY = "word/document.xml";
    private static final String STYLES = "word/styles.xml";
    private static final List<String> TEXTS = List.of(BODY, "word/footnotes.xml", "word/endnotes.xml");

    private static final String W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";

    private static final Set<String> GROUPS = Set.of("ins", "moveTo", "smartTag", "sdt", "sdtContent");

    private static final Set<String> NEUTRAL = Set.of(
            "pPr",
            "sdtPr",
            "sdtEndPr",
            "smartTagPr",
            "bookmarkStart",
            "bookmarkEnd",
            "proofErr",
            "commentRangeStart",
            "commentRangeEnd");

    /** What a run of text holds. A run with anything else, such as a picture, is left alone. */
    private static final Set<String> RUN_TEXT =
            Set.of("rPr", "t", "tab", "br", "cr", "sym", "noBreakHyphen", "softHyphen", "lastRenderedPageBreak");

    private static final Pattern HEADING_STYLE = Pattern.compile("(heading \\d|title|subtitle)( char)?");
    private static final Set<String> LINK_STYLES = Set.of("hyperlink", "followedhyperlink");

    /** The colours of Word's highlighter, which the file names instead of writing their code. */
    private static final Map<String, String> HIGHLIGHTER = Map.ofEntries(
            Map.entry("none", TextLook.NONE),
            Map.entry("black", "#000000"),
            Map.entry("blue", "#0000ff"),
            Map.entry("cyan", "#00ffff"),
            Map.entry("darkBlue", "#000080"),
            Map.entry("darkCyan", "#008080"),
            Map.entry("darkGray", "#808080"),
            Map.entry("darkGreen", "#008000"),
            Map.entry("darkMagenta", "#800080"),
            Map.entry("darkRed", "#800000"),
            Map.entry("darkYellow", "#808000"),
            Map.entry("green", "#00ff00"),
            Map.entry("lightGray", "#c0c0c0"),
            Map.entry("magenta", "#ff00ff"),
            Map.entry("red", "#ff0000"),
            Map.entry("white", "#ffffff"),
            Map.entry("yellow", "#ffff00"));

    private String defaultParagraphStyle = "";

    private DocxColours() {}

    /**
     * Frames the coloured text of a document with the markers.
     *
     * @param docx the bytes of a Word document
     * @return the document with its coloured text marked
     * @throws IOException where the document cannot be read or written
     */
    static byte[] marked(byte[] docx) throws IOException {
        var document = new OfficePackage(docx, BODY);
        var colours = new DocxColours();
        var styleSheet = document.xml(STYLES);
        if (styleSheet.isPresent()) colours.collect(styleSheet.get());
        for (String name : TEXTS) {
            var text = document.xml(name);
            if (text.isEmpty()) continue;
            colours.markAll(text.get());
            document.replace(name, text.get());
        }
        return document.bytes();
    }

    private void collect(Document styleSheet) {
        for (Element style : elements(styleSheet, W, "style")) {
            String id = attribute(style, "styleId");
            if ("paragraph".equals(attribute(style, "type")) && isOn(attribute(style, "default"))) {
                defaultParagraphStyle = id;
            }
            Element properties = SafeXml.child(style, "rPr");
            String name = attribute(SafeXml.child(style, "name"), "val").toLowerCase(Locale.ROOT);
            styles.add(
                    id,
                    styleColour(name, properties),
                    highlightSetBy(properties),
                    attribute(SafeXml.child(style, "basedOn"), "val"));
        }
    }

    private static boolean isOn(String value) {
        return "1".equals(value) || "true".equals(value);
    }

    private static @Nullable String styleColour(String name, @Nullable Element properties) {
        if (LINK_STYLES.contains(name)) return TextLook.NONE;
        return HEADING_STYLE.matcher(name).matches() ? null : colourSetBy(properties);
    }

    private static @Nullable String colourSetBy(@Nullable Element properties) {
        return colour(attribute(SafeXml.child(properties, "color"), "val"));
    }

    private static @Nullable String highlightSetBy(@Nullable Element properties) {
        String highlighter = HIGHLIGHTER.get(attribute(SafeXml.child(properties, "highlight"), "val"));
        return highlighter != null ? highlighter : colour(attribute(SafeXml.child(properties, "shd"), "fill"));
    }

    private static @Nullable String colour(String value) {
        return "auto".equals(value) ? TextLook.NONE : TextLook.hex(value);
    }

    private static String attribute(@Nullable Element element, String name) {
        return element == null ? "" : element.getAttributeNS(W, name);
    }

    private void markAll(Document text) {
        for (Element paragraph : elements(text, W, "p")) {
            String style = attribute(SafeXml.child(SafeXml.child(paragraph, "pPr"), "pStyle"), "val");
            mark(paragraph, styles.look(style.isEmpty() ? defaultParagraphStyle : style, TextLook.PLAIN));
        }
        for (Element highlighter : elements(text, W, "highlight")) {
            highlighter.getParentNode().removeChild(highlighter);
        }
    }

    @Override
    protected boolean isNeutral(Node node) {
        return !(node instanceof Element) || isNamed(node, NEUTRAL);
    }

    @Override
    protected boolean isGroup(Node node) {
        return isNamed(node, GROUPS);
    }

    @Override
    protected TextLook lookOfGroup(Element group, TextLook inherited) {
        return inherited;
    }

    @Override
    protected @Nullable TextLook lookOfText(Node node, TextLook inherited) {
        if (!isNamed(node, Set.of("r"))) return null;
        boolean onlyText =
                childrenOf(node).stream().allMatch(child -> !(child instanceof Element) || isNamed(child, RUN_TEXT));
        if (!onlyText) return null;
        Element properties = SafeXml.child((Element) node, "rPr");
        String style = attribute(SafeXml.child(properties, "rStyle"), "val");
        return styles.look(style, inherited).with(colourSetBy(properties), highlightSetBy(properties));
    }

    private static boolean isNamed(Node node, Set<String> names) {
        return W.equals(node.getNamespaceURI()) && names.contains(node.getLocalName());
    }

    @Override
    protected Node marker(Node beside, String marker) {
        Document document = beside.getOwnerDocument();
        String prefix = beside.getPrefix() == null ? "" : beside.getPrefix() + ":";
        var run = document.createElementNS(W, prefix + "r");
        var text = document.createElementNS(W, prefix + "t");
        text.setTextContent(marker);
        run.appendChild(text);
        return run;
    }
}
