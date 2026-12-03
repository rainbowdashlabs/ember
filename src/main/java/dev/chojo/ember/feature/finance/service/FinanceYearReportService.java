/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.finance.entity.AccountSummary;
import dev.chojo.ember.feature.finance.entity.BookingLine;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FinanceYearState;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.StationLogoService;
import dev.chojo.ember.util.CsvWriter;
import dev.chojo.ember.util.DocumentName;
import dev.chojo.ember.util.ExportedDocument;
import dev.chojo.ember.util.TypstCompiler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * The year report of an account for its cash auditors: a PDF with the opening balance, income and spending per
 * category, the account's budgets against what was used, the closing balance and every booking; and a ZIP holding
 * that PDF, the bookings as CSV and the file of every invoice a booking paid, named after the booking.
 *
 * <p>Everybody who reads the account gets the report, so the auditors need no more than viewer access. The receipt
 * of a reimbursement is a member's own paper and goes into the ZIP only for a bookkeeper of the account; the
 * booking that paid it is listed for everybody, and the report marks a voucher only where the ZIP holds one. A year
 * that is not closed yet is marked as such in the report, so a draft is never taken for the final one. The other
 * side of a transfer is named only where the reader reads that account too, as everywhere else.
 */
@Singleton
public class FinanceYearReportService {
    private static final Logger log = LoggerFactory.getLogger(FinanceYearReportService.class);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final Currency EURO = Currency.getInstance("EUR");

    private final FinanceBookingService bookingService;
    private final FinanceYearService yearService;
    private final FinanceBookingRepository bookings;
    private final FinanceCategoryRepository categories;
    private final FinanceBudgetRepository budgets;
    private final FinanceHolderRepository holders;
    private final FinanceInvoiceRepository invoices;
    private final FinanceInvoicePaymentService payments;
    private final FinanceReimbursementRepository reimbursements;
    private final StationRepository stations;
    private final StationLogoService logos;
    private final Api api;

    @Inject
    public FinanceYearReportService(
            FinanceBookingService bookingService,
            FinanceYearService yearService,
            FinanceBookingRepository bookings,
            FinanceCategoryRepository categories,
            FinanceBudgetRepository budgets,
            FinanceHolderRepository holders,
            FinanceInvoiceRepository invoices,
            FinanceInvoicePaymentService payments,
            FinanceReimbursementRepository reimbursements,
            StationRepository stations,
            StationLogoService logos,
            Api api) {
        this.bookingService = bookingService;
        this.yearService = yearService;
        this.bookings = bookings;
        this.categories = categories;
        this.budgets = budgets;
        this.holders = holders;
        this.invoices = invoices;
        this.payments = payments;
        this.reimbursements = reimbursements;
        this.stations = stations;
        this.logos = logos;
        this.api = api;
    }

    /**
     * The year report of an account as a PDF.
     *
     * @param session     the caller, who reads the account
     * @param readable    the account, already checked by {@link FinanceBookingGuards}
     * @param year        the financial year
     * @param generatedBy the name the report is made out by
     * @return the PDF
     */
    public ExportedDocument report(StationSession session, ReadableAccount readable, int year, String generatedBy) {
        var content = contentOf(session, readable, year);
        var withVoucher = new HashSet<Integer>();
        candidatesOf(session, content)
                .forEach(candidate -> withVoucher.add(candidate.booking().id()));
        return new ExportedDocument(pdfOf(content, withVoucher, generatedBy), content.fileName("pdf"));
    }

    /**
     * The year report of an account with everything behind it, as a ZIP: the PDF, the bookings as CSV and the
     * file of every invoice a booking paid, its stamped copy where one is kept.
     *
     * @param session     the caller, who reads the account
     * @param readable    the account, already checked by {@link FinanceBookingGuards}
     * @param year        the financial year
     * @param generatedBy the name the report is made out by
     * @return the ZIP
     */
    public ExportedDocument archive(StationSession session, ReadableAccount readable, int year, String generatedBy) {
        var content = contentOf(session, readable, year);
        var out = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            var vouchers = vouchersOf(candidatesOf(session, content), content);
            var withVoucher = new HashSet<Integer>();
            vouchers.forEach(voucher -> withVoucher.add(voucher.bookingId()));
            put(zip, content.fileName("pdf"), pdfOf(content, withVoucher, generatedBy));
            put(
                    zip,
                    content.fileName("csv"),
                    ExportedDocument.ofText(csvOf(content, vouchers), "").bytes());
            for (var voucher : vouchers) put(zip, voucher.name(), voucher.data());
        } catch (IOException e) {
            throw new UncheckedIOException("Writing to memory failed", e);
        }
        log.info(
                "Exported financial year {} of finance account {}",
                year,
                readable.account().id());
        return new ExportedDocument(out.toByteArray(), content.fileName("zip"));
    }

    /** Everything a report of one year shows, read once for the PDF, the CSV and the files. */
    private record Content(
            Station station,
            ReadableAccount readable,
            @Nullable FinanceHolder holder,
            AccountSummary summary,
            FinanceYearState state,
            List<BookingLine> lines,
            Map<Integer, FinanceCategory> categories,
            List<YearBudgets.Line> budgets,
            Map<Integer, long[]> byCategory) {

        boolean english() {
            return "en".equals(StationFormat.languageOf(station));
        }

        String fileName(String extension) {
            return DocumentName.of(
                    extension,
                    DocumentName.part(readable.account().name()),
                    english() ? "Year report" : "Jahresbericht",
                    yearLabel(summary));
        }
    }

    private Content contentOf(StationSession session, ReadableAccount readable, int year) {
        var account = readable.account();
        var station = stations.findById(account.stationId()).orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
        var summary = bookingService.summary(readable, year);
        var lines = bookingService.bookings(session, readable, year);
        var categoryById = new HashMap<Integer, FinanceCategory>();
        categories.findByStation(account.stationId()).forEach(category -> categoryById.put(category.id(), category));
        var byCategory = new LinkedHashMap<Integer, long[]>();
        bookings.totalsByCategory(List.of(account.id()), summary.start(), summary.end())
                .forEach(total ->
                        byCategory.put(total.categoryId(), new long[] {total.incomeCents(), total.expenseCents()}));
        var span = categories.settings(account.stationId()).yearNamed(year);
        var budgetLines = YearBudgets.of(
                account.id(),
                span,
                budgets.findByStation(account.stationId()),
                categoryById,
                lines.stream().map(BookingLine::booking).toList());
        return new Content(
                station,
                readable,
                holders.findById(account.holderId()).orElse(null),
                summary,
                yearService.state(account, summary),
                lines,
                categoryById,
                budgetLines,
                byCategory);
    }

    private byte[] pdfOf(Content content, Set<Integer> withVoucher, String generatedBy) {
        var logo = logos.original(content.station().id()).orElse(null);
        try {
            return TypstCompiler.compileTemplate(
                    dataOf(content, withVoucher, generatedBy),
                    StationFormat.languageOf(content.station()) + "/finance-year-report.typ",
                    logo == null ? null : new TypstCompiler.StationLogo(logo.data(), logo.contentType()));
        } catch (IOException e) {
            log.error(
                    "Could not render the year report of finance account {}",
                    content.readable().account().id(),
                    e);
            throw FinanceRefusal.YEAR_REPORT_NOT_MADE.raise();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw FinanceRefusal.YEAR_REPORT_INTERRUPTED.raise();
        }
    }

    private Map<String, Object> dataOf(Content content, Set<Integer> withVoucher, String generatedBy) {
        var station = content.station();
        var account = content.readable().account();
        var summary = content.summary();
        var state = content.state();
        var money = moneyOf(station);
        ZoneId zone = StationFormat.timezoneOf(station);
        var data = new LinkedHashMap<String, Object>();
        data.put("stationName", station.name());
        data.put("generatedBy", generatedBy);
        data.put("generatedAt", MOMENT.format(Instant.now().atZone(zone)));
        data.put("baseUrl", api.baseUrl());
        data.put("showInstanceUrl", StationFormat.showsInstanceUrl(station));
        data.put("hasLogo", false);
        data.put("accountName", account.name());
        data.put("holderName", content.holder() == null ? "" : content.holder().name());
        data.put(
                "iban",
                account.iban() == null
                        ? ""
                        : Iban.parse(account.iban()).map(Iban::grouped).orElse(account.iban()));
        data.put("year", yearLabel(summary));
        data.put("from", DAY.format(summary.start()));
        data.put("until", DAY.format(summary.end().minusDays(1)));
        data.put("closed", state.closed());
        data.put(
                "closedAt",
                state.closedAt() == null ? "" : MOMENT.format(state.closedAt().atZone(zone)));
        data.put("closedBy", state.closedBy() == null ? "" : state.closedBy());
        data.put(
                "counted",
                state.countedCents() == null ? "" : money.format(BigDecimal.valueOf(state.countedCents(), 2)));
        data.put("opening", money.format(BigDecimal.valueOf(summary.openingCents(), 2)));
        data.put("income", money.format(BigDecimal.valueOf(summary.incomeCents(), 2)));
        data.put("expense", money.format(BigDecimal.valueOf(summary.expenseCents(), 2)));
        data.put("transfers", money.format(BigDecimal.valueOf(summary.transferCents(), 2)));
        data.put("closing", money.format(BigDecimal.valueOf(summary.closingCents(), 2)));
        data.put("categories", categoryRows(content, money));
        data.put("budgets", budgetRows(content, money));
        data.put("bookings", bookingRows(content, withVoucher, money));
        return data;
    }

    private static List<Map<String, Object>> categoryRows(Content content, NumberFormat money) {
        var rows = new ArrayList<Map<String, Object>>();
        content.byCategory().forEach((categoryId, sums) -> {
            var row = new LinkedHashMap<String, Object>();
            row.put("name", nameOf(content.categories(), categoryId));
            row.put("income", money.format(BigDecimal.valueOf(sums[0], 2)));
            row.put("expense", money.format(BigDecimal.valueOf(sums[1], 2)));
            rows.add(row);
        });
        rows.sort((left, right) ->
                String.valueOf(left.get("name")).compareToIgnoreCase(String.valueOf(right.get("name"))));
        return rows;
    }

    private static List<Map<String, Object>> budgetRows(Content content, NumberFormat money) {
        var rows = new ArrayList<Map<String, Object>>();
        for (var line : content.budgets()) {
            var budget = line.budget();
            String category = nameOf(content.categories(), budget.categoryId());
            var row = new LinkedHashMap<String, Object>();
            row.put("name", budget.name().isBlank() ? category : category + " · " + budget.name());
            row.put("planned", money.format(BigDecimal.valueOf(line.plannedCents(), 2)));
            row.put("used", money.format(BigDecimal.valueOf(line.usedCents(), 2)));
            row.put("left", money.format(BigDecimal.valueOf((line.plannedCents() - line.usedCents()), 2)));
            rows.add(row);
        }
        return rows;
    }

    private static List<Map<String, Object>> bookingRows(
            Content content, Set<Integer> withVoucher, NumberFormat money) {
        var rows = new ArrayList<Map<String, Object>>();
        for (var line : content.lines()) {
            var booking = line.booking();
            var row = new LinkedHashMap<String, Object>();
            row.put("number", numberOf(booking.year(), booking.number()));
            row.put("day", DAY.format(booking.bookedOn()));
            row.put("category", categoryOf(content, line));
            row.put("party", booking.counterpartyName());
            row.put("purpose", booking.purpose());
            row.put("amount", money.format(BigDecimal.valueOf(booking.amountCents(), 2)));
            row.put("voucher", withVoucher.contains(booking.id()));
            rows.add(row);
        }
        return rows;
    }

    /** The bookings as CSV, one row each, with the name the paid invoice's file has in the ZIP. */
    private static String csvOf(Content content, List<Voucher> vouchers) {
        var voucherOf = new HashMap<Integer, String>();
        vouchers.forEach(voucher -> voucherOf.put(voucher.bookingId(), voucher.name()));
        boolean english = content.english();
        var headers = english
                ? List.of("Number", "Date", "Amount", "Category", "From or to", "Purpose", "Other account", "Invoice")
                : List.of("Nummer", "Datum", "Betrag", "Kategorie", "Von oder an", "Zweck", "Gegenkonto", "Beleg");
        var rows = new ArrayList<List<String>>();
        for (var line : content.lines()) {
            var booking = line.booking();
            rows.add(List.of(
                    numberOf(booking.year(), booking.number()),
                    booking.bookedOn().toString(),
                    plainAmount(booking.amountCents(), english),
                    categoryOf(content, line),
                    booking.counterpartyName(),
                    booking.purpose(),
                    line.otherAccountName() == null ? "" : line.otherAccountName(),
                    voucherOf.getOrDefault(booking.id(), "")));
        }
        return CsvWriter.write(headers, rows, CsvWriter.Separator.SEMICOLON);
    }

    /** A file of a paid invoice as it goes into the ZIP, with the booking that paid it. */
    private record Voucher(int bookingId, String name, byte[] data) {}

    /** An invoice a booking of the year paid, which goes into the ZIP when its file is there. */
    private record Candidate(FinanceBooking booking, InvoiceView view) {}

    /**
     * The invoices the year's bookings paid, as the reader gets them, without reading their files. The receipt of
     * a reimbursement goes only to a bookkeeper of the account; a viewer, such as a cash auditor, gets the booking
     * but not the member's receipt.
     */
    private List<Candidate> candidatesOf(StationSession session, Content content) {
        var receipts = content.readable().access().books()
                ? Set.<Integer>of()
                : reimbursements.receiptOwners(session.stationId()).keySet();
        var candidates = new ArrayList<Candidate>();
        for (var line : content.lines()) {
            Integer invoiceId = line.invoiceId();
            if (invoiceId == null || receipts.contains(invoiceId)) continue;
            invoices.findView(session.stationId(), invoiceId)
                    .ifPresent(view -> candidates.add(new Candidate(line.booking(), view)));
        }
        return candidates;
    }

    /** The files of the invoices, read for the ZIP; an invoice whose file is gone is left out. */
    private List<Voucher> vouchersOf(List<Candidate> candidates, Content content) {
        var vouchers = new ArrayList<Voucher>();
        for (var candidate : candidates) {
            var data = payments.file(candidate.view(), false).orElse(null);
            if (data == null) continue;
            var booking = candidate.booking();
            String number = numberOf(booking.year(), booking.number());
            vouchers.add(new Voucher(
                    booking.id(),
                    voucherPrefix(content)
                            + voucherName(number, candidate.view().fileName()),
                    data));
        }
        return vouchers;
    }

    private static String voucherPrefix(Content content) {
        return content.english() ? "Invoices/" : "Belege/";
    }

    /** A file named after the booking, keeping its own name and extension behind the number. */
    static String voucherName(String bookingNumber, String fileName) {
        int dot = fileName.lastIndexOf('.');
        String extension = dot > 0 && dot < fileName.length() - 1 ? fileName.substring(dot + 1) : "bin";
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        return DocumentName.of(
                DocumentName.part(extension).isEmpty() ? "bin" : DocumentName.part(extension),
                bookingNumber,
                DocumentName.part(base));
    }

    private static void put(ZipOutputStream zip, String name, byte[] data) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(data);
        zip.closeEntry();
    }

    private static String categoryOf(Content content, BookingLine line) {
        Integer categoryId = line.booking().categoryId();
        if (categoryId != null) return nameOf(content.categories(), categoryId);
        String other = line.otherAccountName();
        if (content.english()) return other == null ? "Transfer" : "Transfer · " + other;
        return other == null ? "Umbuchung" : "Umbuchung · " + other;
    }

    private static String nameOf(Map<Integer, FinanceCategory> categories, int categoryId) {
        var category = categories.get(categoryId);
        if (category == null) return "";
        Integer parentId = category.parentId();
        var parent = parentId == null ? null : categories.get(parentId);
        return parent == null ? category.name() : parent.name() + " / " + category.name();
    }

    /** A booking's number as it is printed: its year and its number within the year. */
    static String numberOf(int year, int number) {
        return String.format(Locale.ROOT, "%d-%04d", year, number);
    }

    /** The year as it is named: the calendar year, or both calendar years where it starts within one. */
    private static String yearLabel(AccountSummary summary) {
        LocalDate start = summary.start();
        if (start.getMonthValue() == 1) return String.valueOf(start.getYear());
        return start.getYear() + "-" + String.format(Locale.ROOT, "%02d", (start.getYear() + 1) % 100);
    }

    private static String plainAmount(long cents, boolean english) {
        String text = String.format(
                Locale.ROOT, "%s%d.%02d", cents < 0 ? "-" : "", Math.abs(cents) / 100, Math.abs(cents) % 100);
        return english ? text : text.replace('.', ',');
    }

    private static NumberFormat moneyOf(Station station) {
        var format = NumberFormat.getCurrencyInstance(StationFormat.localeOf(station));
        format.setCurrency(EURO);
        return format;
    }
}
