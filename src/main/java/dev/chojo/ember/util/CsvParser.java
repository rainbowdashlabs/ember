/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

public final class CsvParser {
    private static final char BYTE_ORDER_MARK = 0xFEFF;

    private CsvParser() {}

    /**
     * Parses a CSV document, taking its first line as the header.
     *
     * @param content   the whole document, with or without a leading byte order mark
     * @param delimiter the character separating the fields of a record
     * @return the header names and every record below them
     * @throws IOException if the document cannot be read as CSV
     */
    public static ParsedCsv parse(String content, char delimiter) throws IOException {
        var format = format(delimiter).setHeader().setSkipHeaderRecord(true).get();

        try (var parser = CSVParser.parse(new StringReader(stripByteOrderMark(content)), format)) {
            var headers = new ArrayList<>(parser.getHeaderNames());
            var rows = new ArrayList<List<String>>();
            for (var record : parser) {
                var row = new ArrayList<String>();
                for (int i = 0; i < headers.size(); i++) {
                    row.add(i < record.size() ? record.get(i) : "");
                }
                rows.add(row);
            }
            return new ParsedCsv(headers, rows);
        }
    }

    /** The reading both methods share: quoted with {@code "}, empty lines skipped, every cell trimmed. */
    private static CSVFormat.Builder format(char delimiter) {
        return CSVFormat.Builder.create()
                .setDelimiter(delimiter)
                .setQuote('"')
                .setRecordSeparator('\n')
                .setIgnoreEmptyLines(true)
                .setTrim(true);
    }

    /**
     * Removes a leading byte order mark, which spreadsheet software writes in front of a UTF-8
     * export. Left in place it becomes part of the first header name, so every lookup of that
     * column misses and the import drops it.
     */
    private static String stripByteOrderMark(String content) {
        return !content.isEmpty() && content.charAt(0) == BYTE_ORDER_MARK ? content.substring(1) : content;
    }

    /**
     * Reads every record of a CSV document, the first one included, each cell trimmed. Unlike
     * {@link #parse(String, char)} it puts no demand on the first line: a heading may be empty or
     * repeat another, which a caller that names columns itself can make sense of.
     *
     * <p>A cell in double quotes may hold the delimiter and line breaks, and two double quotes inside it
     * stand for one. Lines with nothing on them are skipped.
     *
     * @param content   the whole document, with or without a leading byte order mark
     * @param delimiter the character separating the fields of a record
     * @return every record in the order of the document
     * @throws IOException if the document cannot be read as CSV, such as for a quote that never closes
     */
    public static List<List<String>> records(String content, char delimiter) throws IOException {
        try (var parser = CSVParser.parse(
                new StringReader(stripByteOrderMark(content)), format(delimiter).get())) {
            var records = new ArrayList<List<String>>();
            for (var record : parser) records.add(record.toList());
            return records;
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
    }

    public record ParsedCsv(List<String> headers, List<List<String>> rows) {}
}
