/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The text colours and highlights of a Word document reach the markdown the way the editor stores them. */
class PandocDocxColoursTest {
    private static final String W = "xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"";

    private static final String CONTENT_TYPES = """
            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">\
            <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>\
            <Default Extension="xml" ContentType="application/xml"/></Types>""";

    private static final String ROOT_RELATIONS = """
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">\
            <Relationship Id="rId1" Target="word/document.xml" \
            Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument"/>\
            </Relationships>""";

    private static final String DOCUMENT_RELATIONS = """
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">\
            <Relationship Id="rId1" Target="styles.xml" \
            Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles"/>\
            <Relationship Id="rId2" Target="https://example.org" TargetMode="External" \
            Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink"/>\
            </Relationships>""";

    private static final String STYLES = """
            <w:styles %s>
            <w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>
            <w:style w:type="paragraph" w:styleId="berschrift1"><w:name w:val="heading 1"/>
            <w:basedOn w:val="Normal"/><w:pPr><w:outlineLvl w:val="0"/></w:pPr>
            <w:rPr><w:color w:val="2F5496"/></w:rPr></w:style>
            <w:style w:type="paragraph" w:styleId="Warnung"><w:name w:val="Warnung"/>
            <w:rPr><w:color w:val="FF6421"/></w:rPr></w:style>
            <w:style w:type="paragraph" w:styleId="Achtung"><w:name w:val="Achtung"/>
            <w:basedOn w:val="Warnung"/></w:style>
            <w:style w:type="character" w:styleId="Link"><w:name w:val="Hyperlink"/>
            <w:rPr><w:color w:val="0563C1"/></w:rPr></w:style>
            <w:style w:type="paragraph" w:styleId="SourceCode"><w:name w:val="Source Code"/></w:style>
            </w:styles>""".formatted(W);

    private static String imported(String body) throws IOException {
        var parts = new LinkedHashMap<String, String>();
        parts.put("[Content_Types].xml", CONTENT_TYPES);
        parts.put("_rels/.rels", ROOT_RELATIONS);
        parts.put("word/_rels/document.xml.rels", DOCUMENT_RELATIONS);
        parts.put("word/styles.xml", STYLES);
        parts.put("word/document.xml", """
                <w:document %s xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">\
                <w:body>%s</w:body></w:document>""".formatted(W, body));
        return PandocConverter.toMarkdown(ZippedParts.of(parts), "docx").strip();
    }

    private static String run(String properties, String text) {
        return "<w:r><w:rPr>" + properties + "</w:rPr><w:t xml:space=\"preserve\">" + text + "</w:t></w:r>";
    }

    private static String paragraph(String style, String content) {
        return "<w:p><w:pPr><w:pStyle w:val=\"" + style + "\"/></w:pPr>" + content + "</w:p>";
    }

    @Test
    void colouredWordsKeepTheirColourAroundBoldText() throws IOException {
        assertEquals(
                "Vor dem Einsatz <span style=\"color: #c00000\">**Atemschutz** prüfen</span>, dann los.",
                imported("<w:p>" + run("", "Vor dem Einsatz ") + run("<w:b/><w:color w:val=\"C00000\"/>", "Atemschutz")
                        + "<w:proofErr w:type=\"spellStart\"/>" + run("<w:color w:val=\"C00000\"/>", " prüfen")
                        + run("<w:color w:val=\"auto\"/>", ", dann los.") + "</w:p>"));
    }

    @Test
    void theHighlighterAndAShadingBecomeAHighlight() throws IOException {
        assertEquals(
                "<mark data-color=\"#ffff00\" style=\"background-color: #ffff00\">gelb</mark> und "
                        + "<mark data-color=\"#ffcc99\" style=\"background-color: #ffcc99\">"
                        + "<span style=\"color: #0070c0\">beides</span></mark>",
                imported("<w:p>" + run("<w:highlight w:val=\"yellow\"/>", "gelb") + run("", " und ")
                        + run("<w:color w:val=\"0070C0\"/><w:shd w:val=\"clear\" w:fill=\"FFCC99\"/>", "beides")
                        + "</w:p>"));
    }

    @Test
    void blackAndWhiteStayPlainText() throws IOException {
        assertEquals(
                "eins zwei drei",
                imported("<w:p>" + run("<w:color w:val=\"000000\"/>", "eins ")
                        + run("<w:color w:val=\"FFFFFF\"/>", "zwei ") + run("<w:highlight w:val=\"white\"/>", "drei")
                        + "</w:p>"));
    }

    @Test
    void aParagraphTakesTheColourOfTheStyleItsOwnBuildsOn() throws IOException {
        assertEquals(
                "<span style=\"color: #ff6421\">Achtung</span>", imported(paragraph("Achtung", run("", "Achtung"))));
    }

    /** Word colours every heading by its style, so only a colour picked by hand is one. */
    @Test
    void aHeadingKeepsOnlyAColourSetByHand() throws IOException {
        assertEquals("# Titel", imported(paragraph("berschrift1", run("", "Titel"))));
        assertEquals(
                "# <span style=\"color: #ff0000\">Titel</span>",
                imported(paragraph("berschrift1", run("<w:color w:val=\"FF0000\"/>", "Titel"))));
    }

    @Test
    void linksKeepTheColourOfLinks() throws IOException {
        assertEquals(
                "Zur [Seite](https://example.org)",
                imported("<w:p>" + run("", "Zur ") + "<w:hyperlink r:id=\"rId2\">"
                        + run("<w:rStyle w:val=\"Link\"/>", "Seite") + "</w:hyperlink></w:p>"));
    }

    @Test
    void insertedTextKeepsItsColour() throws IOException {
        assertEquals(
                "Neu: <span style=\"color: #ff0000\">rot</span>",
                imported(
                        "<w:p>" + run("", "Neu: ") + "<w:ins w:id=\"1\" w:author=\"x\" w:date=\"2026-01-01T00:00:00Z\">"
                                + run("<w:color w:val=\"FF0000\"/>", "rot") + "</w:ins></w:p>"));
    }

    @Test
    void codeKeepsItsWordsWithoutColour() throws IOException {
        assertEquals(
                "Code:\n\n    a = 1",
                imported("<w:p>" + run("", "Code:") + "</w:p>"
                        + paragraph("SourceCode", run("<w:color w:val=\"FF0000\"/>", "a = 1"))));
    }
}
