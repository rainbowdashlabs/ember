/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.QuoteMode;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Reads the sheets of a spreadsheet as the CSV text every import of rows and columns already takes,
 * so an import reads a workbook without learning what one is.
 *
 * <p>LibreOffice does the reading. What it writes is tidied up for an import: rows without a single
 * filled cell are dropped, so the blank lines between blocks of a list do not read as people without
 * a name; the columns right of the last one anybody filled are cut; and a line break inside a cell
 * becomes a space, since an import that reads line by line would otherwise take the rest of the cell
 * for a row of its own. A sheet left without a row is left out.
 */
public final class Spreadsheets {
    /** The kinds of spreadsheet read, by extension. */
    public static final Set<String> EXTENSIONS = Set.of("xlsx", "xls", "ods");

    /** The most CSV all sheets of one spreadsheet together are read to. */
    public static final long MAX_CSV_BYTES = 32L * 1024 * 1024;

    /** What separates the cells of the CSV the sheets are given as. */
    public static final char SEPARATOR = ';';

    private static final Pattern LINE_BREAK = Pattern.compile("\\R");

    private static final CSVFormat FORMAT = CSVFormat.Builder.create()
            .setDelimiter(SEPARATOR)
            .setQuote('"')
            .setQuoteMode(QuoteMode.MINIMAL)
            .setRecordSeparator('\n')
            .get();

    private Spreadsheets() {}

    /**
     * The extension of a file name when it names a spreadsheet that is read.
     *
     * @param fileName the name the file was uploaded under
     * @return the extension in lower case, or empty where it is none of {@link #EXTENSIONS}
     */
    public static Optional<String> extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0) return Optional.empty();
        String extension = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        return EXTENSIONS.contains(extension) ? Optional.of(extension) : Optional.empty();
    }

    /**
     * Every sheet of a spreadsheet that holds a row, in the order of the workbook.
     *
     * @param data      the bytes of the spreadsheet
     * @param extension one of {@link #EXTENSIONS}, or any other kind LibreOffice reads as a spreadsheet
     * @return the sheets, each as CSV separated by {@link #SEPARATOR}; may be empty
     * @throws LibreOffice.TooMuchContent where the sheets come to more than {@link #MAX_CSV_BYTES}
     * @throws IOException                where LibreOffice cannot read the spreadsheet
     */
    public static List<LibreOffice.CsvSheet> sheets(byte[] data, String extension) throws IOException {
        var sheets = new ArrayList<LibreOffice.CsvSheet>();
        for (var sheet : LibreOffice.toCsvSheets(data, extension, MAX_CSV_BYTES)) {
            String tidied = tidy(sheet.csv());
            if (!tidied.isEmpty()) sheets.add(new LibreOffice.CsvSheet(sheet.name(), tidied));
        }
        return sheets;
    }

    /**
     * One sheet's CSV tidied up for an import, as the class describes.
     *
     * @param csv the CSV as LibreOffice wrote it, separated by {@link #SEPARATOR}
     * @return the tidied CSV, empty where no cell holds anything
     * @throws IOException where the CSV cannot be read
     */
    static String tidy(String csv) throws IOException {
        var rows = new ArrayList<List<String>>();
        try (var parser = CSVParser.parse(new StringReader(csv), FORMAT)) {
            for (var record : parser) {
                var cells = record.stream()
                        .map(cell -> LINE_BREAK.matcher(cell).replaceAll(" ").strip())
                        .toList();
                if (cells.stream().anyMatch(cell -> !cell.isEmpty())) rows.add(cells);
            }
        }
        int width = rows.stream().mapToInt(Spreadsheets::filledWidth).max().orElse(0);
        var out = new StringWriter();
        try (var printer = new CSVPrinter(out, FORMAT)) {
            for (var row : rows) {
                var cells = new ArrayList<>(row.subList(0, Math.min(width, row.size())));
                while (cells.size() < width) cells.add("");
                printer.printRecord(cells);
            }
        }
        return out.toString();
    }

    private static int filledWidth(List<String> row) {
        for (int i = row.size() - 1; i >= 0; i--) {
            if (!row.get(i).isEmpty()) return i + 1;
        }
        return 0;
    }
}
