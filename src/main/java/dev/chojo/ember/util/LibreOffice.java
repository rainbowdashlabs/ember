/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/**
 * Turns office documents into PDFs, and spreadsheets into CSV, with LibreOffice in headless mode. The binary is the one
 * {@code LIBREOFFICE_BIN} names, {@code libreoffice} where it names none.
 *
 * <p>Each conversion runs in a directory of its own that is removed afterwards, with a LibreOffice profile
 * of its own inside it. LibreOffice cannot run two headless instances on one profile and fails without a
 * word when another process, such as a second server or test run on the machine, holds the shared one.
 * Conversions of one process still run one after the other.
 *
 * <p>Fonts a document names that the machine does not have can be handed in as directories: LibreOffice
 * finds them through a fontconfig file that adds the directories to the machine's own configuration, so
 * the document is drawn in them instead of a substitute.
 */
public final class LibreOffice {
    private static final Logger log = LoggerFactory.getLogger(LibreOffice.class);
    private static final String BIN = System.getenv().getOrDefault("LIBREOFFICE_BIN", "libreoffice");
    private static final ReentrantLock LOCK = new ReentrantLock();

    /** The longest a conversion may take before it is given up. */
    private static final long TIMEOUT_SECONDS = 120;

    /**
     * The CSV filter: separator {@code ;} (59), quote {@code "} (34), UTF-8 (76), cells as shown,
     * every sheet into a file of its own (-1).
     */
    private static final String CSV_EVERY_SHEET =
            "csv:Text - txt - csv (StarCalc):59,34,76,1,,0,false,true,true,false,false,-1";

    private static final String WRITING_SHEET = "Writing sheet ";

    /** A UTF-8 environment that every system has, so sheet names and the files named after them keep their umlauts. */
    private static final Map<String, String> UTF_8 = Map.of("LC_ALL", "C.UTF-8");

    /** The profile setting that has LibreOffice format as in Germany, whatever locale the system has installed. */
    private static final String GERMAN_PROFILE = """
            <?xml version="1.0" encoding="UTF-8"?>
            <oor:items xmlns:oor="http://openoffice.org/2001/registry" xmlns:xs="http://www.w3.org/2001/XMLSchema">
            <item oor:path="/org.openoffice.Setup/L10N"><prop oor:name="ooSetupSystemLocale" oor:op="fuse"><value>de-DE</value></prop></item>
            </oor:items>
            """;

    private LibreOffice() {}

    /**
     * Converts a document to PDF.
     *
     * @param data      the bytes of the document
     * @param extension the extension that shows LibreOffice what the document is, such as {@code docx}
     * @param filter    the PDF export filter with its options, such as
     *                  {@code pdf:writer_pdf_Export:{...}}, or null for the plain export
     * @param fonts     directories of fonts to draw with besides the machine's own, none for none
     * @return the PDF
     * @throws IOException where LibreOffice fails, takes too long or writes no PDF
     */
    public static byte[] toPdf(byte[] data, String extension, @Nullable String filter, List<Path> fonts)
            throws IOException {
        return convert(data, extension, filter == null ? "pdf" : filter, fonts, Map.of(), null, (dir, transcript) -> {
            Path pdf = dir.resolve("input.pdf");
            if (!Files.exists(pdf)) throw new IOException("LibreOffice did not produce a PDF");
            return Files.readAllBytes(pdf);
        });
    }

    /**
     * Exports every sheet of a spreadsheet as CSV in one run: separated by {@code ;}, quoted with
     * {@code "}, in UTF-8, and each cell as the spreadsheet shows it rather than the value behind it,
     * so a date reads as it is written there and a number keeps its format.
     *
     * <p>LibreOffice writes one file per sheet and logs each as {@code Writing sheet <name> -> <file>},
     * in the order of the workbook. The sheets are taken from those lines, so they keep both that order
     * and their names as written, whatever the file system made of the file names.
     *
     * <p>LibreOffice formats as in Germany here, set in its profile rather than through the system's
     * locale, which an image may not have installed. What a cell shows follows that locale wherever the
     * cell's format leaves it open: Excel's default short date comes out as {@code 12.3.10} rather than the
     * {@code 3/12/10} of the American default, which an import would read with day and month swapped.
     *
     * @param data      the bytes of the spreadsheet
     * @param extension the extension that shows LibreOffice what the spreadsheet is, such as {@code xlsx}
     * @param maxBytes  the most CSV all sheets together may come to; a compressed workbook can unfold
     *                  into far more than it weighs
     * @return every sheet LibreOffice wrote, in the order of the workbook
     * @throws TooMuchContent where the sheets come to more than {@code maxBytes}
     * @throws IOException    where LibreOffice fails, takes too long or writes no sheet
     */
    public static List<CsvSheet> toCsvSheets(byte[] data, String extension, long maxBytes) throws IOException {
        return convert(
                data,
                extension,
                CSV_EVERY_SHEET,
                List.of(),
                UTF_8,
                GERMAN_PROFILE,
                (dir, transcript) -> writtenSheets(dir, transcript, maxBytes));
    }

    /** A sheet that LibreOffice wrote larger than the caller takes. */
    public static final class TooMuchContent extends IOException {
        TooMuchContent(long maxBytes) {
            super("The sheets come to more than " + maxBytes + " bytes of CSV");
        }
    }

    /**
     * One sheet of a spreadsheet as CSV.
     *
     * @param name the sheet's name
     * @param csv  its cells
     */
    public record CsvSheet(String name, String csv) {}

    private static List<CsvSheet> writtenSheets(Path dir, String transcript, long maxBytes) throws IOException {
        var sheets = new ArrayList<CsvSheet>();
        long total = 0;
        String arrow = " -> " + dir;
        for (String line : transcript.lines().toList()) {
            if (!line.startsWith(WRITING_SHEET)) continue;
            int split = line.lastIndexOf(arrow);
            if (split < 0) continue;
            Path file = Path.of(line.substring(split + " -> ".length()).strip());
            if (!file.normalize().startsWith(dir) || !Files.isRegularFile(file)) continue;
            total += Files.size(file);
            if (total > maxBytes) throw new TooMuchContent(maxBytes);
            sheets.add(new CsvSheet(
                    line.substring(WRITING_SHEET.length(), split), Files.readString(file, StandardCharsets.UTF_8)));
        }
        if (sheets.isEmpty()) throw new IOException("LibreOffice did not produce a sheet");
        return sheets;
    }

    /** Reads what one conversion wrote into its directory, with what LibreOffice logged while it ran. */
    @FunctionalInterface
    private interface Output<T> {
        T read(Path dir, String transcript) throws IOException;
    }

    private static <T> T convert(
            byte[] data,
            String extension,
            String filter,
            List<Path> fonts,
            Map<String, String> environment,
            @Nullable String profileSettings,
            Output<T> output)
            throws IOException {
        LOCK.lock();
        Path dir = Files.createTempDirectory("libreoffice-convert-");
        try {
            if (profileSettings != null) {
                Path user = Files.createDirectories(dir.resolve("profile").resolve("user"));
                Files.writeString(user.resolve("registrymodifications.xcu"), profileSettings);
            }
            Path input = dir.resolve("input." + extension);
            Files.write(input, data);
            Path transcript = dir.resolve("conversion.log");
            var process = new ProcessBuilder(
                    BIN,
                    "-env:UserInstallation=" + dir.resolve("profile").toUri(),
                    "--headless",
                    "--convert-to",
                    filter,
                    "--outdir",
                    dir.toString(),
                    input.toString());
            process.redirectErrorStream(true).redirectOutput(transcript.toFile());
            process.environment().putAll(environment);
            if (!fonts.isEmpty()) {
                process.environment()
                        .put("FONTCONFIG_FILE", fontConfig(dir, fonts).toString());
            }
            var running = process.start();
            if (!running.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                running.destroyForcibly();
                throw new IOException("LibreOffice took longer than " + TIMEOUT_SECONDS + " seconds");
            }
            String transcribed = Files.readString(transcript, StandardCharsets.UTF_8);
            if (running.exitValue() != 0) {
                log.error("LibreOffice conversion failed (exit {}): {}", running.exitValue(), transcribed);
                throw new IOException("LibreOffice conversion failed: " + transcribed);
            }
            try {
                return output.read(dir, transcribed);
            } catch (TooMuchContent e) {
                throw e;
            } catch (IOException e) {
                throw new IOException(e.getMessage() + ": " + transcribed, e);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("LibreOffice conversion interrupted", e);
        } finally {
            remove(dir);
            LOCK.unlock();
        }
    }

    /**
     * A fontconfig file that reads the machine's configuration, the one named in the environment or the
     * system's, and adds the directories of fonts to it.
     */
    private static Path fontConfig(Path dir, List<Path> fonts) throws IOException {
        String machine = System.getenv().getOrDefault("FONTCONFIG_FILE", "/etc/fonts/fonts.conf");
        String directories = fonts.stream()
                .map(font -> "  <dir>" + escaped(font.toString()) + "</dir>")
                .collect(Collectors.joining("\n"));
        Path file = dir.resolve("fonts.conf");
        Files.writeString(file, """
                <?xml version="1.0"?>
                <!DOCTYPE fontconfig SYSTEM "fonts.dtd">
                <fontconfig>
                  <include ignore_missing="yes">%s</include>
                %s
                  <cachedir>%s</cachedir>
                </fontconfig>
                """.formatted(
                escaped(machine), directories, escaped(dir.resolve("fc-cache").toString())));
        return file;
    }

    private static String escaped(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static void remove(Path dir) {
        try (var walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException e) {
                    log.debug("A file of a LibreOffice conversion was left behind: {}", path, e);
                }
            });
        } catch (IOException e) {
            log.debug("The directory of a LibreOffice conversion was left behind: {}", dir, e);
        }
    }
}
