/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The colour of a text and of the highlight behind it, each as {@code #rrggbb} or {@link #NONE}.
 *
 * @param colour    the colour of the letters
 * @param highlight the colour behind the letters
 */
record TextLook(String colour, String highlight) {
    /** No colour of its own, which also overrides the colour of a style built on. */
    static final String NONE = "";

    /** Text without any colour. */
    static final TextLook PLAIN = new TextLook(NONE, NONE);

    private static final String BLACK = "#000000";
    private static final String WHITE = "#ffffff";
    private static final Pattern HEX = Pattern.compile("[0-9a-f]{6}");

    private static final char COLOUR = '﷐';
    private static final char OPENED = '﷑';
    private static final char COLOUR_END = '﷒';
    private static final char HIGHLIGHT = '﷓';
    private static final char HIGHLIGHT_END = '﷔';

    /**
     * @param digits six hex digits in either case, with or without the hash
     * @return the colour as it is kept, or null where the text is no such colour
     */
    static @Nullable String hex(String digits) {
        String plain = digits.toLowerCase(Locale.ROOT);
        if (plain.startsWith("#")) plain = plain.substring(1);
        return HEX.matcher(plain).matches() ? "#" + plain : null;
    }

    /**
     * This look without the colours that only stand for paper and ink. Set for good they would be
     * unreadable in the light or the dark theme: black letters, a white highlight, and white letters that
     * have no highlight behind them.
     */
    TextLook shown() {
        String behind = highlight.equals(WHITE) ? NONE : highlight;
        boolean ink = colour.equals(BLACK) || (colour.equals(WHITE) && behind.equals(NONE));
        return new TextLook(ink ? NONE : colour, behind);
    }

    /** What stands before text of this look on its way through Pandoc. */
    String opening() {
        return (highlight.equals(NONE) ? "" : HIGHLIGHT + highlight.substring(1) + OPENED)
                + (colour.equals(NONE) ? "" : COLOUR + colour.substring(1) + OPENED);
    }

    /** What stands after text of this look on its way through Pandoc. */
    String closing() {
        return (colour.equals(NONE) ? "" : String.valueOf(COLOUR_END))
                + (highlight.equals(NONE) ? "" : String.valueOf(HIGHLIGHT_END));
    }

    /** The colours the styles of a document set, each style looked up through the ones it builds on. */
    static final class Styles {
        /** More styles than any style builds on, so styles naming each other in a circle come to an end. */
        private static final int MAX_ANCESTORS = 32;

        private final Map<String, Style> styles = new HashMap<>();

        private record Style(
                @Nullable String colour, @Nullable String highlight, String parent) {}

        /**
         * @param key       what the style is found by
         * @param colour    the colour it sets, {@link #NONE} for none at all, or null where it leaves that open
         * @param highlight the highlight it sets, in the same way
         * @param parent    the key of the style it builds on, which may not exist
         */
        void add(String key, @Nullable String colour, @Nullable String highlight, String parent) {
            styles.put(key, new Style(colour, highlight, parent));
        }

        /**
         * @param key       the style of a text, which may not exist
         * @param inherited the look of what the text stands in
         * @return the look of the text
         */
        TextLook look(String key, TextLook inherited) {
            String colour = null;
            String highlight = null;
            Style style = styles.get(key);
            for (int i = 0; style != null && i < MAX_ANCESTORS; i++) {
                if (colour == null) colour = style.colour();
                if (highlight == null) highlight = style.highlight();
                style = styles.get(style.parent());
            }
            return inherited.with(colour, highlight);
        }
    }

    /**
     * @param ownColour    the colour set on top of this look, or null where none is
     * @param ownHighlight the highlight set on top of this look, or null where none is
     * @return the look of both together
     */
    TextLook with(@Nullable String ownColour, @Nullable String ownHighlight) {
        return new TextLook(ownColour == null ? colour : ownColour, ownHighlight == null ? highlight : ownHighlight);
    }
}
