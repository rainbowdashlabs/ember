/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The text colours of an OpenDocument text reach the markdown as the spans the editor stores colours as. */
class PandocOdtColoursTest {
    private static final String NAMESPACES = """
            xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" \
            xmlns:style="urn:oasis:names:tc:opendocument:xmlns:style:1.0" \
            xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0" \
            xmlns:xlink="http://www.w3.org/1999/xlink" \
            xmlns:fo="urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0\"""";

    private static final String SHARED = """
            <office:document-styles %s office:version="1.2"><office:styles>
            <style:style style:name="Warning" style:family="paragraph">
            <style:text-properties fo:color="#FF6421"/></style:style>
            <style:style style:name="Loop" style:family="text" style:parent-style-name="Loop"/>
            </office:styles></office:document-styles>""".formatted(NAMESPACES);

    private static final String AUTOMATIC = """
            <style:style style:name="Red" style:family="text"><style:text-properties fo:color="#ff0000"/></style:style>
            <style:style style:name="Bold" style:family="text"><style:text-properties fo:font-weight="bold"/></style:style>
            <style:style style:name="BlueBold" style:family="text">
            <style:text-properties fo:color="#0000ff" fo:font-weight="bold"/></style:style>
            <style:style style:name="Black" style:family="text"><style:text-properties fo:color="#000000"/></style:style>
            <style:style style:name="White" style:family="text"><style:text-properties fo:color="#ffffff"/></style:style>
            <style:style style:name="Marked" style:family="text">
            <style:text-properties fo:background-color="#FFFF00"/></style:style>
            <style:style style:name="Inverted" style:family="text">
            <style:text-properties fo:color="#ffffff" fo:background-color="#000080"/></style:style>
            <style:style style:name="Unmarked" style:family="text">
            <style:text-properties fo:background-color="transparent"/></style:style>
            <style:style style:name="Paper" style:family="text">
            <style:text-properties fo:background-color="#ffffff"/></style:style>
            <style:style style:name="Automatic" style:family="text">
            <style:text-properties fo:color="#ff0000" style:use-window-font-color="true"/></style:style>
            <style:style style:name="P1" style:family="paragraph" style:parent-style-name="Warning"/>
            """;

    private static String imported(String body) throws IOException {
        var parts = new LinkedHashMap<String, String>();
        parts.put("mimetype", "application/vnd.oasis.opendocument.text");
        parts.put("styles.xml", SHARED);
        parts.put("content.xml", """
                <office:document-content %s office:version="1.2">\
                <office:automatic-styles>%s</office:automatic-styles>\
                <office:body><office:text>%s</office:text></office:body></office:document-content>""".formatted(NAMESPACES, AUTOMATIC, body));
        parts.put("META-INF/manifest.xml", """
                <manifest:manifest xmlns:manifest="urn:oasis:names:tc:opendocument:xmlns:manifest:1.0"/>""");
        return PandocConverter.toMarkdown(ZippedParts.of(parts), "odt").strip();
    }

    private static String span(String style, String text) {
        return "<text:span text:style-name=\"" + style + "\">" + text + "</text:span>";
    }

    @Test
    void aDocumentWrittenByLibreOfficeKeepsItsColours() throws IOException {
        byte[] document;
        try (var in = PandocOdtColoursTest.class.getResourceAsStream("/pandoc/coloured.odt")) {
            document = Objects.requireNonNull(in).readAllBytes();
        }

        assertEquals("""
                # <span style="color: #1f4e79">Einsatzregeln</span>

                Vor dem Einsatz <span style="color: #c00000">**Atemschutz** prüfen</span>, danach melden.

                <span style="color: #00b050">Ganzer Absatz in Grün.</span>

                - Funk <span style="color: #0070c0">Kanal 4</span>

                |                                         |           |
                |-----------------------------------------|-----------|
                | Farbe                                   | Bedeutung |
                | <span style="color: #ff0000">Rot</span> | Gefahr    |

                Mehr auf [der Seite](https://example.org/).""", PandocConverter.toMarkdown(document, "odt").strip());
    }

    @Test
    void colouredWordsKeepTheirColour() throws IOException {
        assertEquals(
                "Ein <span style=\"color: #ff0000\">rotes Wort</span> hier.",
                imported("<text:p>Ein " + span("Red", "rotes Wort") + " hier.</text:p>"));
    }

    @Test
    void colourStandsAroundBoldText() throws IOException {
        assertEquals(
                "Ein <span style=\"color: #0000ff\">**blaues**</span> Wort.",
                imported("<text:p>Ein " + span("BlueBold", "blaues") + " Wort.</text:p>"));
        assertEquals(
                "<span style=\"color: #ff0000\">rot **und fett**</span>",
                imported("<text:p>" + span("Red", "rot " + span("Bold", "und fett")) + "</text:p>"));
    }

    @Test
    void aParagraphTakesTheColourOfTheStyleItsOwnBuildsOn() throws IOException {
        assertEquals(
                "<span style=\"color: #ff6421\">Achtung </span><span style=\"color: #ff0000\">rot</span> schwarz",
                imported("<text:p text:style-name=\"P1\">Achtung " + span("Red", "rot") + span("Black", " schwarz")
                        + "</text:p>"));
    }

    @Test
    void headingsKeepTheirColour() throws IOException {
        assertEquals(
                "# <span style=\"color: #ff6421\">Titel</span>",
                imported("<text:h text:outline-level=\"1\" text:style-name=\"P1\">Titel</text:h>"));
    }

    @Test
    void blackWhiteAndAutomaticTextStaysPlain() throws IOException {
        assertEquals(
                "eins zwei drei vier",
                imported("<text:p>" + span("Black", "eins") + " " + span("White", "zwei") + " "
                        + span("Automatic", "drei") + " " + span("Loop", "vier") + "</text:p>"));
    }

    @Test
    void highlightedTextStaysHighlighted() throws IOException {
        assertEquals(
                "Ein <mark data-color=\"#ffff00\" style=\"background-color: #ffff00\">**wichtiges** Wort</mark>.",
                imported("<text:p>Ein " + span("Marked", span("Bold", "wichtiges") + " Wort") + ".</text:p>"));
        assertEquals(
                "ohne weiß",
                imported("<text:p>" + span("Marked", span("Unmarked", "ohne")) + " " + span("Paper", "weiß")
                        + "</text:p>"));
    }

    @Test
    void whiteTextKeepsItsColourOnAHighlight() throws IOException {
        assertEquals(
                "<mark data-color=\"#000080\" style=\"background-color: #000080\">"
                        + "<span style=\"color: #ffffff\">hell</span></mark>",
                imported("<text:p>" + span("Inverted", "hell") + "</text:p>"));
    }

    @Test
    void linksKeepTheColourOfLinks() throws IOException {
        assertEquals(
                "Zur [Seite](https://example.org)",
                imported("<text:p>Zur <text:a xlink:href=\"https://example.org\">" + span("Red", "Seite")
                        + "</text:a></text:p>"));
    }
}
