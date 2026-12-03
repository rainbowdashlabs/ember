/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.feature.finance.entity.FinanceCsvMapping;
import dev.chojo.ember.feature.finance.entity.FinanceCsvPreset;
import dev.chojo.ember.feature.finance.entity.StatementEntry;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Reads a CSV statement by the columns a mapping names.
 *
 * <p>The heading line is the first line within the top of the file that holds every named column, so the lines
 * some banks put above the table, such as the account and the period, are passed over. Where no delimiter is
 * given, the semicolon, the comma and the tab are tried in that order. Below the heading, a line without a day
 * is passed over and a line with an amount of zero too; a line with a day or an amount that cannot be read
 * refuses the whole file, naming the line. A row keeps its first 200 values; a statement has far fewer columns.
 * The file is split once per delimiter, however many bank layouts are tried.
 */
final class CsvStatementReader {
    private static final int HEADING_SEARCH = 40;
    private static final List<Character> DELIMITERS = List.of(';', ',', '\t');
    private static final int PURPOSE_LIMIT = 1000;
    private static final int NAME_LIMIT = 200;
    private static final int REFERENCE_LIMIT = 200;
    private static final int CELL_LIMIT = 200;

    private CsvStatementReader() {}

    /**
     * What reading a file found: its lines and the layout they were read by.
     *
     * @param preset the bank layout used, or null when the columns were named
     */
    record Read(List<StatementEntry> entries, @Nullable FinanceCsvPreset preset) {}

    /**
     * Reads a file by the named columns, or by the first bank layout whose columns it has.
     *
     * @param text     the text of the file
     * @param mapping  the named columns, or null
     * @param preset   the bank layout chosen, or null
     * @param maxLines the most lines a file may hold
     * @return the lines and the layout
     */
    static Read read(
            String text, @Nullable FinanceCsvMapping mapping, @Nullable FinanceCsvPreset preset, int maxLines) {
        var split = new Split(text, maxLines + HEADING_SEARCH);
        if (mapping != null) return new Read(read(split, checked(mapping), maxLines), null);
        if (preset != null) return new Read(read(split, preset.mapping(), maxLines), preset);
        for (var candidate : FinanceCsvPreset.values()) {
            var table = findTable(split, candidate.mapping());
            if (table.isPresent()) return new Read(entriesOf(table.get(), candidate.mapping(), maxLines), candidate);
        }
        throw FinanceRefusal.STATEMENT_COLUMNS_UNKNOWN.raise();
    }

    private static FinanceCsvMapping checked(FinanceCsvMapping mapping) {
        if (blank(mapping.dateColumn()) || blank(mapping.amountColumn())) {
            throw FinanceRefusal.STATEMENT_MAPPING_INVALID.raise();
        }
        String delimiter = mapping.delimiter();
        if (delimiter != null && !delimiter.isEmpty() && delimiter.length() != 1 && !"\\t".equals(delimiter)) {
            throw FinanceRefusal.STATEMENT_MAPPING_INVALID.raise();
        }
        return mapping;
    }

    private static List<StatementEntry> read(Split split, FinanceCsvMapping mapping, int maxLines) {
        var table = findTable(split, mapping).orElseThrow(FinanceRefusal.STATEMENT_COLUMNS_UNKNOWN::raise);
        return entriesOf(table, mapping, maxLines);
    }

    private static List<StatementEntry> entriesOf(Table table, FinanceCsvMapping mapping, int maxLines) {
        var entries = new ArrayList<StatementEntry>();
        for (int at = table.headingRow() + 1; at < table.rows().size(); at++) {
            var row = table.rows().get(at);
            var entry = entryOf(row, table.columns(), mapping, at + 1);
            if (entry == null) continue;
            if (entries.size() >= maxLines) {
                throw FinanceRefusal.STATEMENT_TOO_MANY_LINES.raise(RefusalDetail.count(maxLines));
            }
            entries.add(entry);
        }
        return entries;
    }

    private static @Nullable StatementEntry entryOf(
            List<String> row, Map<String, Integer> columns, FinanceCsvMapping mapping, int lineNumber) {
        String dayText = cell(row, columns, mapping.dateColumn());
        if (dayText.isBlank()) return null;
        var day = StatementTexts.day(dayText, mapping.datePattern())
                .orElseThrow(() -> FinanceRefusal.STATEMENT_ROW_UNREADABLE.raise(RefusalDetail.count(lineNumber)));
        var parsed = StatementTexts.cents(cell(row, columns, mapping.amountColumn()));
        if (parsed.isEmpty()) throw FinanceRefusal.STATEMENT_ROW_UNREADABLE.raise(RefusalDetail.count(lineNumber));
        long amount = directed(parsed.getAsLong(), cell(row, columns, mapping.directionColumn()));
        if (amount == 0) return null;
        String currency = cell(row, columns, mapping.currencyColumn()).strip();
        if (!currency.isEmpty() && !"EUR".equalsIgnoreCase(currency) && !"€".equals(currency)) {
            throw FinanceRefusal.STATEMENT_CURRENCY.raise();
        }
        String name = mapping.nameColumn() != null
                ? cell(row, columns, mapping.nameColumn())
                : cell(row, columns, amount > 0 ? mapping.payerColumn() : mapping.payeeColumn());
        return new StatementEntry(
                day,
                amount,
                StatementTexts.tidy(cell(row, columns, mapping.purposeColumn()), PURPOSE_LIMIT),
                StatementTexts.tidy(name, NAME_LIMIT),
                StatementTexts.iban(cell(row, columns, mapping.ibanColumn())),
                StatementTexts.tidy(cell(row, columns, mapping.referenceColumn()), REFERENCE_LIMIT));
    }

    private static long directed(long amount, String direction) {
        String marked = direction.strip().toUpperCase(Locale.ROOT);
        if (marked.isEmpty()) return amount;
        boolean out = marked.startsWith("S") || marked.startsWith("D");
        return out ? -Math.abs(amount) : Math.abs(amount);
    }

    private static String cell(List<String> row, Map<String, Integer> columns, @Nullable String heading) {
        if (heading == null) return "";
        Integer index = columns.get(StatementTexts.heading(heading));
        if (index == null || index >= row.size()) return "";
        return row.get(index);
    }

    /** The rows of a file, where its heading line is and which column each heading stands in. */
    private record Table(List<List<String>> rows, int headingRow, Map<String, Integer> columns) {}

    /** The rows of a file per delimiter, split the first time a delimiter is asked for. */
    private static final class Split {
        private final String text;
        private final int maxRows;
        private final Map<Character, List<List<String>>> rows = new HashMap<>();

        Split(String text, int maxRows) {
            this.text = text;
            this.maxRows = maxRows;
        }

        List<List<String>> by(char delimiter) {
            return rows.computeIfAbsent(delimiter, each -> rowsOf(text, each, maxRows));
        }
    }

    private static Optional<Table> findTable(Split split, FinanceCsvMapping mapping) {
        var needed = Stream.of(
                        mapping.dateColumn(),
                        mapping.amountColumn(),
                        mapping.directionColumn(),
                        mapping.purposeColumn(),
                        mapping.nameColumn(),
                        mapping.payerColumn(),
                        mapping.payeeColumn(),
                        mapping.ibanColumn(),
                        mapping.referenceColumn(),
                        mapping.currencyColumn())
                .filter(heading -> !blank(heading))
                .map(StatementTexts::heading)
                .toList();
        for (char delimiter : delimitersOf(mapping)) {
            var rows = split.by(delimiter);
            for (int at = 0; at < Math.min(HEADING_SEARCH, rows.size()); at++) {
                var columns = new HashMap<String, Integer>();
                var row = rows.get(at);
                for (int index = 0; index < row.size(); index++) {
                    columns.putIfAbsent(StatementTexts.heading(row.get(index)), index);
                }
                if (columns.keySet().containsAll(needed)) return Optional.of(new Table(rows, at, columns));
            }
        }
        return Optional.empty();
    }

    private static List<Character> delimitersOf(FinanceCsvMapping mapping) {
        String delimiter = mapping.delimiter();
        if (delimiter == null || delimiter.isEmpty()) return DELIMITERS;
        return List.of("\\t".equals(delimiter) ? '\t' : delimiter.charAt(0));
    }

    /**
     * Splits a file into rows of values: values in double quotes may hold the delimiter, line breaks and doubled
     * quotes. More rows than the limit refuse the file.
     */
    static List<List<String>> rowsOf(String text, char delimiter, int maxRows) {
        var rows = new ArrayList<List<String>>();
        var row = new ArrayList<String>();
        var value = new StringBuilder();
        boolean quoted = false;
        for (int at = 0; at < text.length(); at++) {
            char c = text.charAt(at);
            if (quoted) {
                if (c == '"' && at + 1 < text.length() && text.charAt(at + 1) == '"') {
                    value.append('"');
                    at++;
                } else if (c == '"') {
                    quoted = false;
                } else {
                    value.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == delimiter) {
                if (row.size() < CELL_LIMIT) row.add(value.toString());
                value.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && at + 1 < text.length() && text.charAt(at + 1) == '\n') at++;
                if (row.size() < CELL_LIMIT) row.add(value.toString());
                value.setLength(0);
                rows.add(row);
                if (rows.size() > maxRows) {
                    throw FinanceRefusal.STATEMENT_TOO_MANY_LINES.raise(RefusalDetail.count(maxRows - HEADING_SEARCH));
                }
                row = new ArrayList<>();
            } else {
                value.append(c);
            }
        }
        if (!value.isEmpty() || !row.isEmpty()) {
            row.add(value.toString());
            rows.add(row);
        }
        return rows;
    }

    private static boolean blank(@Nullable String text) {
        return text == null || text.isBlank();
    }
}
