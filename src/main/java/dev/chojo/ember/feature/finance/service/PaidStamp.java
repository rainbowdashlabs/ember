/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.generator.service.pdf.FontChain;
import dev.chojo.ember.feature.generator.service.pdf.PdfFiles;
import jakarta.inject.Singleton;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Writes a paid stamp onto the first page of a copy of an invoice's file: a red box in the upper right corner
 * with the day it was paid, the account and the booking. The original file stays untouched; a file that is no
 * PDF, or one that cannot be read, gets no copy. A PDF that only restricts what may be done with it is stamped
 * on a copy without those restrictions; one that needs a password to open gets no copy. The box sits in the
 * upper right corner of the page as the file defines it, which a page turned by its own rotation shows
 * elsewhere.
 */
@Singleton
public class PaidStamp {
    private static final Logger log = LoggerFactory.getLogger(PaidStamp.class);
    private static final float FONT_SIZE = 11;
    private static final float LEADING = 14;
    private static final float PADDING = 6;
    private static final float MARGIN = 24;
    private static final Color RED = new Color(200, 30, 30);

    /**
     * Stamps a copy of a PDF.
     *
     * @param pdf   the invoice's file
     * @param lines the lines of the stamp, the first one written largest
     * @return the stamped copy, empty when the file cannot be stamped
     */
    public Optional<byte[]> stamp(byte[] pdf, List<String> lines) {
        var opened = PdfFiles.tryOpen(pdf);
        if (opened.isEmpty()) {
            log.warn("An invoice file could not be opened, it is served without a stamp");
            return Optional.empty();
        }
        try (PDDocument document = opened.get()) {
            if (document.getNumberOfPages() == 0) return Optional.empty();
            var page = document.getPage(0);
            var font = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            var printable = lines.stream().map(line -> printable(font, line)).toList();
            float width = 0;
            for (String line : printable) width = Math.max(width, font.getStringWidth(line) / 1000 * FONT_SIZE);
            float height = printable.size() * LEADING;
            var box = page.getCropBox();
            float left = box.getUpperRightX() - MARGIN - width - 2 * PADDING;
            float top = box.getUpperRightY() - MARGIN;
            try (var content =
                    new PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
                content.setStrokingColor(RED);
                content.setNonStrokingColor(RED);
                content.setLineWidth(1.5f);
                content.addRect(left, top - height - 2 * PADDING, width + 2 * PADDING, height + 2 * PADDING);
                content.stroke();
                content.beginText();
                content.setFont(font, FONT_SIZE);
                content.setLeading(LEADING);
                content.newLineAtOffset(left + PADDING, top - PADDING - FONT_SIZE);
                for (String line : printable) {
                    content.showText(line);
                    content.newLine();
                }
                content.endText();
            }
            var out = new ByteArrayOutputStream();
            document.save(out);
            return Optional.of(out.toByteArray());
        } catch (IOException | RuntimeException e) {
            log.warn("An invoice file could not be stamped, it is served without a stamp", e);
            return Optional.empty();
        }
    }

    /** Leaves out what the stamp font cannot write, so one odd letter in an account name costs no stamp. */
    private static String printable(PDType1Font font, String line) {
        var out = new StringBuilder();
        for (int i = 0; i < line.length(); ) {
            int codePoint = line.codePointAt(i);
            String character = new String(Character.toChars(codePoint));
            out.append(FontChain.prints(font, character) ? character : "?");
            i += Character.charCount(codePoint);
        }
        return out.toString();
    }
}
