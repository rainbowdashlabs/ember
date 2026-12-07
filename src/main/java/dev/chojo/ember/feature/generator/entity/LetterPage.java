/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import dev.chojo.ember.feature.question.QuestionConfigs;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.stream.Stream;

/**
 * The page a letter is set on. The paper is always A4.
 *
 * <p>The top margin reaches from the paper's edge to the header and the bottom margin from the footer to
 * the paper's edge. The body starts the header's gap below the header and ends the footer's gap above the
 * footer, however tall the two are, so neither leaves the paper nor runs into the text. The body, the header and
 * the footer each print in the default font, Liberation Sans, or in a family of uploaded fonts the
 * station reaches.
 *
 * @param marginTopMm    the distance from the paper's top edge to the header, in millimetres
 * @param marginBottomMm the distance from the footer to the paper's bottom edge, in millimetres
 * @param marginLeftMm   the left margin in millimetres
 * @param marginRightMm  the right margin in millimetres
 * @param fontSizePt     the size of the body text in points
 * @param bodyFont       the family the body prints in, or null for the default font
 * @param headerFont     the family the header prints in, or null for the default font
 * @param footerFont     the family the footer prints in, or null for the default font
 * @param headerGapMm    the space between the header and the body, in millimetres
 * @param footerGapMm    the space between the body and the footer, in millimetres
 */
public record LetterPage(
        int marginTopMm,
        int marginBottomMm,
        int marginLeftMm,
        int marginRightMm,
        int fontSizePt,
        @Nullable String bodyFont,
        @Nullable String headerFont,
        @Nullable String footerFont,
        int headerGapMm,
        int footerGapMm) {

    /** The smallest margin a letter may have, in millimetres. */
    public static final int MIN_MARGIN_MM = 5;

    /** The largest margin a letter may have, in millimetres. */
    public static final int MAX_MARGIN_MM = 80;

    /** The smallest body text, in points. */
    public static final int MIN_FONT_SIZE_PT = 8;

    /** The largest body text, in points. */
    public static final int MAX_FONT_SIZE_PT = 16;

    /** The smallest space between the body and its header or footer, in millimetres. */
    public static final int MIN_GAP_MM = 0;

    /** The largest space between the body and its header or footer, in millimetres. */
    public static final int MAX_GAP_MM = 40;

    /** The space between the body and its header or footer a page has where nothing else is set, in millimetres. */
    public static final int DEFAULT_GAP_MM = 8;

    private static final LetterPage DEFAULT = new LetterPage(15, 12, 20, 20, 10, null, null, null);

    /**
     * A page with the default space between the body and its header and footer.
     *
     * @param marginTopMm    the distance from the paper's top edge to the header, in millimetres
     * @param marginBottomMm the distance from the footer to the paper's bottom edge, in millimetres
     * @param marginLeftMm   the left margin in millimetres
     * @param marginRightMm  the right margin in millimetres
     * @param fontSizePt     the size of the body text in points
     * @param bodyFont       the family the body prints in, or null for the default font
     * @param headerFont     the family the header prints in, or null for the default font
     * @param footerFont     the family the footer prints in, or null for the default font
     */
    public LetterPage(
            int marginTopMm,
            int marginBottomMm,
            int marginLeftMm,
            int marginRightMm,
            int fontSizePt,
            @Nullable String bodyFont,
            @Nullable String headerFont,
            @Nullable String footerFont) {
        this(
                marginTopMm,
                marginBottomMm,
                marginLeftMm,
                marginRightMm,
                fontSizePt,
                bodyFont,
                headerFont,
                footerFont,
                DEFAULT_GAP_MM,
                DEFAULT_GAP_MM);
    }

    /** The page a new template starts with. */
    public static LetterPage defaults() {
        return DEFAULT;
    }

    /**
     * Whether every margin and the font size lie within what a letter may have.
     */
    public boolean withinBounds() {
        return margin(marginTopMm)
                && margin(marginBottomMm)
                && margin(marginLeftMm)
                && margin(marginRightMm)
                && fontSizePt >= MIN_FONT_SIZE_PT
                && fontSizePt <= MAX_FONT_SIZE_PT
                && gap(headerGapMm)
                && gap(footerGapMm);
    }

    /** @return the families the letter names, the default font left out */
    public Stream<String> fontFamilies() {
        return Stream.of(bodyFont, headerFont, footerFont)
                .filter(Objects::nonNull)
                .filter(family -> !family.isBlank());
    }

    /** @return the page with its family names stripped, a blank one taken as the default font */
    public LetterPage tidied() {
        return new LetterPage(
                marginTopMm,
                marginBottomMm,
                marginLeftMm,
                marginRightMm,
                fontSizePt,
                tidy(bodyFont),
                tidy(headerFont),
                tidy(footerFont),
                headerGapMm,
                footerGapMm);
    }

    /**
     * @param part   a part printed from a shared variant
     * @param family the variant's family, or null for the default font
     * @return the page printing that part in the family
     */
    public LetterPage withEdgeFont(LetterEdgePart part, @Nullable String family) {
        return part == LetterEdgePart.HEADER
                ? new LetterPage(
                        marginTopMm,
                        marginBottomMm,
                        marginLeftMm,
                        marginRightMm,
                        fontSizePt,
                        bodyFont,
                        family,
                        footerFont,
                        headerGapMm,
                        footerGapMm)
                : new LetterPage(
                        marginTopMm,
                        marginBottomMm,
                        marginLeftMm,
                        marginRightMm,
                        fontSizePt,
                        bodyFont,
                        headerFont,
                        family,
                        headerGapMm,
                        footerGapMm);
    }

    private static @Nullable String tidy(@Nullable String family) {
        return family == null || family.isBlank() ? null : family.strip();
    }

    private static boolean gap(int millimetres) {
        return millimetres >= MIN_GAP_MM && millimetres <= MAX_GAP_MM;
    }

    private static boolean margin(int millimetres) {
        return millimetres >= MIN_MARGIN_MM && millimetres <= MAX_MARGIN_MM;
    }

    /**
     * Reads the stored column, answering the defaults where it holds nothing readable.
     *
     * @param json the column
     * @return the page
     */
    public static LetterPage parse(String json) {
        return QuestionConfigs.parse(json, LetterPage.class, DEFAULT);
    }

    /**
     * Reads a page as JSON, stored or sent. A page written before the gaps could be set holds none, and an
     * editor loaded before then sends none; both read with the default gaps, never with none at all.
     */
    @JsonCreator
    static LetterPage fromJson(
            @JsonProperty("marginTopMm") int marginTopMm,
            @JsonProperty("marginBottomMm") int marginBottomMm,
            @JsonProperty("marginLeftMm") int marginLeftMm,
            @JsonProperty("marginRightMm") int marginRightMm,
            @JsonProperty("fontSizePt") int fontSizePt,
            @JsonProperty("bodyFont") @Nullable String bodyFont,
            @JsonProperty("headerFont") @Nullable String headerFont,
            @JsonProperty("footerFont") @Nullable String footerFont,
            @JsonProperty("headerGapMm") @Nullable Integer headerGapMm,
            @JsonProperty("footerGapMm") @Nullable Integer footerGapMm) {
        return new LetterPage(
                marginTopMm,
                marginBottomMm,
                marginLeftMm,
                marginRightMm,
                fontSizePt,
                bodyFont,
                headerFont,
                footerFont,
                Objects.requireNonNullElse(headerGapMm, DEFAULT_GAP_MM),
                Objects.requireNonNullElse(footerGapMm, DEFAULT_GAP_MM));
    }

    /**
     * @return the page as it is stored
     */
    public String toJson() {
        return QuestionConfigs.toJson(this);
    }
}
