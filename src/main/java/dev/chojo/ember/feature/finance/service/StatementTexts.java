/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.Iban;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * Reading the values of a statement file: amounts into whole cents without ever passing through a floating point
 * number, days in the forms banks write them, headings without regard to how umlauts are spelt, and the text of a
 * file in whichever of the two encodings banks use.
 */
final class StatementTexts {
    private static final int MAX_WHOLE_DIGITS = 9;
    private static final List<DateTimeFormatter> USUAL_DAYS =
            List.of(day("dd.MM.uuuu"), day("d.M.uuuu"), day("dd.MM.uu"), day("uuuu-MM-dd"), day("dd/MM/uuuu"));
    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

    private StatementTexts() {}

    /**
     * Reads an amount as a bank writes it into cents: {@code -1.234,56}, {@code 1234.56}, {@code 12,5 €} or
     * {@code (40,00)}. The last comma or full stop followed by one or two digits separates the cents; every other
     * one groups thousands. An amount of more than nine whole digits is above what a booking takes and is not read.
     *
     * @param text the amount as written
     * @return the cents, empty when the text is not an amount or a larger one than a booking takes
     */
    static OptionalLong cents(@Nullable String text) {
        if (text == null) return OptionalLong.empty();
        String written = text.replaceAll("[\\s\\u00a0\\u20ac+]", "")
                .replaceAll("(?i)eur$", "")
                .replace('−', '-');
        boolean negative = false;
        if (written.startsWith("(") && written.endsWith(")")) {
            negative = true;
            written = written.substring(1, written.length() - 1);
        }
        if (written.startsWith("-")) {
            negative = !negative;
            written = written.substring(1);
        } else if (written.endsWith("-")) {
            negative = !negative;
            written = written.substring(0, written.length() - 1);
        }
        if (written.isEmpty()) return OptionalLong.empty();
        int separator = Math.max(written.lastIndexOf(','), written.lastIndexOf('.'));
        String whole = written;
        String fraction = "";
        if (separator >= 0) {
            int after = written.length() - separator - 1;
            if (after >= 1 && after <= 2) {
                whole = written.substring(0, separator);
                fraction = written.substring(separator + 1);
            }
        }
        whole = whole.replace(".", "").replace(",", "");
        if (!whole.matches("\\d*") || !fraction.matches("\\d*") || (whole + fraction).isEmpty()) {
            return OptionalLong.empty();
        }
        whole = whole.replaceFirst("^0+(?=\\d)", "");
        if (whole.length() > MAX_WHOLE_DIGITS) return OptionalLong.empty();
        long cents =
                Long.parseLong(whole.isEmpty() ? "0" : whole) * 100 + Long.parseLong((fraction + "00").substring(0, 2));
        return OptionalLong.of(negative ? -cents : cents);
    }

    /**
     * Reads a day as a bank writes it, with a time after it ignored.
     *
     * @param text    the day as written
     * @param pattern how it is written, or null to try the usual forms
     * @return the day, empty when the text is not one
     */
    static Optional<LocalDate> day(@Nullable String text, @Nullable String pattern) {
        if (text == null || text.isBlank()) return Optional.empty();
        String written = text.strip().split("[T ]", 2)[0];
        List<DateTimeFormatter> formats;
        try {
            formats = pattern == null || pattern.isBlank() ? USUAL_DAYS : List.of(day(pattern.replace('y', 'u')));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        for (var format : formats) {
            try {
                return Optional.of(LocalDate.parse(written, format));
            } catch (DateTimeParseException ignored) {
                continue;
            }
        }
        return Optional.empty();
    }

    /**
     * A heading in the form headings are compared in: lower case, umlauts and sharp s spelt out, surrounding
     * spaces and quotes taken off.
     *
     * @param heading the heading as written
     * @return the compared form
     */
    static String heading(String heading) {
        return heading.strip()
                .replace("\"", "")
                .toLowerCase(Locale.ROOT)
                .replace("ä", "ae")
                .replace("ö", "oe")
                .replace("ü", "ue")
                .replace("ß", "ss")
                .strip();
    }

    /**
     * A text of the statement with its runs of white space made single spaces, and cut to a length.
     *
     * @param text  the text as read, or null
     * @param limit the most characters kept
     * @return the tidied text, empty for null
     */
    static String tidy(@Nullable String text, int limit) {
        if (text == null) return "";
        String tidied = text.replaceAll("\\s+", " ").strip();
        return tidied.length() > limit ? tidied.substring(0, limit) : tidied;
    }

    /**
     * An IBAN as a statement lists it, in its electronic form.
     *
     * @param text the IBAN as written, or null
     * @return the IBAN, null when the text is none or its checksum fails
     */
    static @Nullable String iban(@Nullable String text) {
        if (text == null || text.isBlank()) return null;
        return Iban.parse(text).map(Iban::value).orElse(null);
    }

    /**
     * The text of a file: UTF-8 where it has a byte order mark or reads as UTF-8, otherwise the Windows code page
     * most banks still write their CSV files in.
     *
     * @param data the bytes of the file
     * @return the text, without a byte order mark
     */
    static String decode(byte[] data) {
        if (data.length >= 3 && (data[0] & 0xff) == 0xef && (data[1] & 0xff) == 0xbb && (data[2] & 0xff) == 0xbf) {
            return new String(data, 3, data.length - 3, StandardCharsets.UTF_8);
        }
        try {
            return StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data))
                    .toString();
        } catch (CharacterCodingException e) {
            return new String(data, WINDOWS_1252);
        }
    }

    private static DateTimeFormatter day(String pattern) {
        return DateTimeFormatter.ofPattern(pattern, Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
    }
}
