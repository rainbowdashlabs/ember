/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class SpreadsheetsTest {

    @Test
    void blankRowsAndEmptyColumnsOnTheRightAreDropped() throws IOException {
        assertEquals("Name;Größe\nHans;43\nErika;\n", Spreadsheets.tidy("Name;Größe;;\n;;;\nHans;43;;\n\nErika;;;\n"));
    }

    @Test
    void aLineBreakInACellBecomesASpaceAndQuotesSurvive() throws IOException {
        assertEquals(
                "Name;Notiz\nHans;\"sagt \"\"hallo\"\"; zweite Zeile\"\n",
                Spreadsheets.tidy("Name;Notiz\nHans;\"sagt \"\"hallo\"\"; zweite\nZeile\"\n"));
    }

    @Test
    void aSheetWithoutAFilledCellIsEmpty() throws IOException {
        assertEquals("", Spreadsheets.tidy(";;\n\n;\n"));
    }

    @Test
    void onlySpreadsheetsHaveAnExtensionThatIsRead() {
        assertEquals(Optional.of("xlsx"), Spreadsheets.extensionOf("Liste.XLSX"));
        assertEquals(Optional.of("ods"), Spreadsheets.extensionOf("mitglieder.2026.ods"));
        assertEquals(Optional.empty(), Spreadsheets.extensionOf("liste.fods"));
        assertEquals(Optional.empty(), Spreadsheets.extensionOf("liste.csv"));
        assertEquals(Optional.empty(), Spreadsheets.extensionOf("liste"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"fods", "ods", "xlsx", "xls"})
    void everySheetWithACellIsReadInTheOrderOfTheWorkbookAsItIsShown(String extension) throws IOException {
        var sheets = read(extension);

        assertEquals(
                List.of("Zweites Blatt", "Übungen & Kurse"),
                sheets.stream().map(LibreOffice.CsvSheet::name).toList());
        assertEquals("Name\nErika\n", sheets.get(0).csv());
        assertEquals("""
                Name;Schuhgröße;Geburtstag;Notiz
                Müller, Hans;43;12.03.2010;"sagt ""hallo""; zweite Zeile"
                Erika Mustermann;0049;;
                """, sheets.get(1).csv());
    }

    /**
     * A German Excel file keeps its short date as the built-in format that follows the locale, which
     * outside German would come out as 3/12/10 and be read with day and month swapped. A list with a
     * single sheet is the common case.
     */
    @Test
    void anOpenDateFormatAndDecimalsComeOutGermanFromASheetOfItsOwn() throws IOException {
        var sheets = read("spreadsheet/short-date.xlsx", "xlsx");

        assertEquals(
                List.of("Liste"),
                sheets.stream().map(LibreOffice.CsvSheet::name).toList());
        assertEquals("Name;Datum;Betrag\nHans;12.3.10;1,5\n", sheets.getFirst().csv());
    }

    @Test
    void sheetsThatUnfoldIntoMoreThanTheLimitAreNotRead() throws IOException {
        byte[] data = bytes("spreadsheet/sheets.xlsx");
        assertThrows(LibreOffice.TooMuchContent.class, () -> {
            try {
                LibreOffice.toCsvSheets(data, "xlsx", 10);
            } catch (IOException e) {
                assumeTrue(!e.getMessage().contains("Cannot run program"), "LibreOffice is not available");
                throw e;
            }
        });
    }

    private static List<LibreOffice.CsvSheet> read(String extension) throws IOException {
        return read("spreadsheet/sheets." + extension, extension);
    }

    private static List<LibreOffice.CsvSheet> read(String resource, String extension) throws IOException {
        byte[] data = bytes(resource);
        try {
            var sheets = Spreadsheets.sheets(data, extension);
            assertTrue(!sheets.isEmpty());
            return sheets;
        } catch (IOException e) {
            assumeTrue(!e.getMessage().contains("Cannot run program"), "LibreOffice is not available");
            throw e;
        }
    }

    private static byte[] bytes(String resource) throws IOException {
        try (var in =
                Objects.requireNonNull(SpreadsheetsTest.class.getClassLoader().getResourceAsStream(resource))) {
            return in.readAllBytes();
        }
    }
}
