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
import dev.chojo.ember.feature.finance.entity.BudgetSide;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FinanceYearState;
import dev.chojo.ember.feature.finance.entity.FinancialYear;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository.LateChange;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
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
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * The year report of an account for its cash auditors: a PDF with the opening balance, income and spending per
 * category, the account's budgets against what was used, the closing balance and every booking; and a ZIP holding
 * that PDF, the bookings as CSV and the file of every invoice a booking paid and every donation receipt confirming
 * one, named after the booking.
 *
 * <p>Everybody who reads the account gets the report, so the auditors need no more than viewer access. The receipt
 * of a reimbursement is a member's own paper and goes into the ZIP only for a bookkeeper of the account. The same
 * holds for the invoices and donation receipts the station issued, as they carry the recipient's postal address,
 * which no booking shows; the CSV lists their numbers for everybody. The booking behind each of them is listed for
 * everybody, and the report marks a voucher only where the ZIP holds one. A year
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
    private final FinanceDocumentRepository documents;
    private final FinanceDocumentService documentService;
    private final StationRepository stations;
    private final StationLogoService logos;
    private final Api api;
    private final FinanceChangeRepository changes;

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
            FinanceDocumentRepository documents,
            FinanceDocumentService documentService,
            StationRepository stations,
            StationLogoService logos,
            Api api,
            FinanceChangeRepository changes) {
        this.bookingService = bookingService;
        this.yearService = yearService;
        this.bookings = bookings;
        this.categories = categories;
        this.budgets = budgets;
        this.holders = holders;
        this.invoices = invoices;
        this.payments = payments;
        this.reimbursements = reimbursements;
        this.documents = documents;
        this.documentService = documentService;
        this.stations = stations;
        this.logos = logos;
        this.api = api;
        this.changes = changes;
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
        return reportFor(readableIds(session), documentService.bookkeptBy(session), readable, year, generatedBy, true);
    }

    /**
     * The year report of an account as a PDF, for a reader who reads a set of the station's accounts: a member of
     * the station, or the people of a partner station the account is shared with, who read that account only.
     *
     * @param readableIds the accounts the reader reads
     * @param bookkeptIds the accounts whose books the reader keeps, which decide on the issued receipts
     * @param readable    the account, read by the reader
     * @param year        the financial year
     * @param generatedBy the name the report is made out by
     * @param withChanges whether the report lists the bookings changed after their day with who changed them, which
     *                    names the station's own people and so is left out for a partner station
     * @return the PDF
     */
    public ExportedDocument reportFor(
            Set<Integer> readableIds,
            Set<Integer> bookkeptIds,
            ReadableAccount readable,
            int year,
            String generatedBy,
            boolean withChanges) {
        var content = contentOf(readableIds, readable, year, withChanges);
        var withVoucher = new HashSet<Integer>();
        candidatesOf(content)
                .forEach(candidate -> withVoucher.add(candidate.booking().id()));
        receiptsOf(bookkeptIds, content).forEach(issued -> withVoucher.add(issued.bookingId()));
        return new ExportedDocument(pdfOf(content, withVoucher, generatedBy), content.fileName("pdf"));
    }

    /**
     * The year report of an account with everything behind it, as a ZIP: the PDF, the bookings as CSV and the
     * file of every invoice a booking paid, its stamped copy where one is kept, and of every donation receipt
     * confirming one, a collective receipt once.
     *
     * @param session     the caller, who reads the account
     * @param readable    the account, already checked by {@link FinanceBookingGuards}
     * @param year        the financial year
     * @param generatedBy the name the report is made out by
     * @return the ZIP
     */
    public ExportedDocument archive(StationSession session, ReadableAccount readable, int year, String generatedBy) {
        return archiveFor(readableIds(session), documentService.bookkeptBy(session), readable, year, generatedBy, true);
    }

    /**
     * The year report of an account with everything behind it, as a ZIP, for a reader who reads a set of the
     * station's accounts. What a viewer gets and a bookkeeper gets differs as {@link #archive} describes.
     *
     * @param readableIds the accounts the reader reads
     * @param bookkeptIds the accounts whose books the reader keeps, which decide on the issued receipts
     * @param readable    the account, read by the reader
     * @param year        the financial year
     * @param generatedBy the name the report is made out by
     * @param withChanges whether the archive lists the bookings changed after their day with who changed them, which
     *                    names the station's own people and so is left out for a partner station
     * @return the ZIP
     */
    public ExportedDocument archiveFor(
            Set<Integer> readableIds,
            Set<Integer> bookkeptIds,
            ReadableAccount readable,
            int year,
            String generatedBy,
            boolean withChanges) {
        var content = contentOf(readableIds, readable, year, withChanges);
        var out = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            var vouchers = vouchersOf(candidatesOf(content), content);
            vouchers.addAll(receiptVouchersOf(bookkeptIds, content));
            var withVoucher = new HashSet<Integer>();
            vouchers.forEach(voucher -> withVoucher.add(voucher.bookingId()));
            put(zip, content.fileName("pdf"), pdfOf(content, withVoucher, generatedBy));
            put(
                    zip,
                    content.fileName("csv"),
                    ExportedDocument.ofText(csvOf(content, vouchers), "").bytes());
            if (!content.late().isEmpty()) {
                put(
                        zip,
                        content.changesFileName(),
                        ExportedDocument.ofText(changesCsvOf(content), "").bytes());
            }
            var written = new HashSet<String>();
            for (var voucher : vouchers) {
                if (written.add(voucher.name())) put(zip, voucher.name(), voucher.data());
            }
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
            @Nullable String fundName,
            AccountSummary summary,
            FinanceYearState state,
            List<BookingLine> lines,
            List<FinanceDocumentRepository.IssuedFor> issued,
            Map<Integer, FinanceCategory> categories,
            List<YearBudgets.Line> budgets,
            Map<Integer, long[]> byCategory,
            List<LateChange> late) {

        boolean english() {
            return "en".equals(StationFormat.languageOf(station));
        }

        String fileName(String extension) {
            return DocumentName.of(
                    extension,
                    DocumentName.part(
                            fundName == null
                                    ? readable.account().name()
                                    : readable.account().name() + " " + fundName),
                    english() ? "Year report" : "Jahresbericht",
                    yearLabel(summary));
        }

        String changesFileName() {
            return DocumentName.of(
                    "csv",
                    DocumentName.part(
                            fundName == null
                                    ? readable.account().name()
                                    : readable.account().name() + " " + fundName),
                    english() ? "Changes" : "Änderungen",
                    yearLabel(summary));
        }
    }

    private Set<Integer> readableIds(StationSession session) {
        return bookingService.readableIds(session);
    }

    private Content contentOf(Set<Integer> readableIds, ReadableAccount readable, int year, boolean withChanges) {
        var account = readable.account();
        var station = stations.findById(account.stationId()).orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
        var summary = bookingService.summary(readable, year);
        var lines = bookingService.bookingsFor(readableIds, readable, year);
        var fund = bookingService.fundOf(readable);
        var categoryById = new HashMap<Integer, FinanceCategory>();
        categories.findByStation(account.stationId()).forEach(category -> categoryById.put(category.id(), category));
        var byCategory = new LinkedHashMap<Integer, long[]>();
        bookings.totalsByCategory(List.of(account.id()), readable.fundId(), summary.start(), summary.end())
                .forEach(total ->
                        byCategory.put(total.categoryId(), new long[] {total.incomeCents(), total.expenseCents()}));
        var span = categories.settings(account.stationId()).yearNamed(year);
        Integer fundId = readable.fundId();
        var budgetLines = YearBudgets.of(
                account.id(),
                span,
                budgets.findByStation(account.stationId()).stream()
                        .filter(budget -> fundId == null || fundId.equals(budget.fundId()))
                        .toList(),
                categoryById,
                lines.stream().map(BookingLine::booking).toList());
        return new Content(
                station,
                readable,
                holders.findById(fund.map(FinanceFund::holderId).orElse(account.holderId()))
                        .orElse(null),
                fund.map(FinanceFund::name).orElse(null),
                summary,
                yearService.state(account, summary),
                lines,
                documents.issuedFor(
                        account.stationId(),
                        lines.stream().map(line -> line.booking().id()).toList()),
                categoryById,
                budgetLines,
                byCategory,
                withChanges
                        ? changes.lateBookingChanges(account.id(), fundId, year, StationFormat.timezoneOf(station))
                        : List.of());
    }

    private byte[] pdfOf(Content content, Set<Integer> withVoucher, String generatedBy) {
        return render(
                logos,
                content.station(),
                dataOf(content, withVoucher, generatedBy),
                "finance-year-report.typ",
                "finance account " + content.readable().account().id());
    }

    /**
     * Renders a report of a station's finances from its template in the station's language, with the station's logo.
     *
     * @param logos    where the station's logo is kept
     * @param station  the station
     * @param data     what the template reads
     * @param template the template's file name within the language
     * @param subject  what the report is of, for the log
     * @return the PDF
     */
    static byte[] render(
            StationLogoService logos, Station station, Map<String, Object> data, String template, String subject) {
        var logo = logos.original(station.id()).orElse(null);
        try {
            return TypstCompiler.compileTemplate(
                    data,
                    StationFormat.languageOf(station) + "/" + template,
                    logo == null ? null : new TypstCompiler.StationLogo(logo.data(), logo.contentType()));
        } catch (IOException e) {
            log.error("Could not render the year report of {}", subject, e);
            throw FinanceRefusal.YEAR_REPORT_NOT_MADE.raise();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw FinanceRefusal.YEAR_REPORT_INTERRUPTED.raise();
        }
    }

    /**
     * What the head and foot of every report of a station show: the station, who it is made out by and when, and the
     * address of the instance where the station shows it.
     *
     * @param station     the station
     * @param generatedBy the name the report is made out by
     * @param baseUrl     the address of the instance
     * @return the values, to which a report adds its own
     */
    static Map<String, Object> frameOf(Station station, String generatedBy, String baseUrl) {
        var data = new LinkedHashMap<String, Object>();
        data.put("stationName", station.name());
        data.put("generatedBy", generatedBy);
        data.put("generatedAt", MOMENT.format(Instant.now().atZone(StationFormat.timezoneOf(station))));
        data.put("baseUrl", baseUrl);
        data.put("showInstanceUrl", StationFormat.showsInstanceUrl(station));
        data.put("hasLogo", false);
        return data;
    }

    private Map<String, Object> dataOf(Content content, Set<Integer> withVoucher, String generatedBy) {
        var station = content.station();
        var account = content.readable().account();
        var summary = content.summary();
        var state = content.state();
        var money = moneyOf(station);
        ZoneId zone = StationFormat.timezoneOf(station);
        var data = frameOf(station, generatedBy, api.baseUrl());
        String fundName = content.fundName();
        data.put("accountName", fundName == null ? account.name() : FinanceFund.labelOn(account.name(), fundName));
        var holder = content.holder();
        data.put("holderName", holder == null ? "" : holder.name());
        String iban = account.iban();
        data.put("iban", iban == null ? "" : Iban.parse(iban).map(Iban::grouped).orElse(iban));
        data.put("year", yearLabel(summary));
        data.put("from", DAY.format(summary.start()));
        data.put("until", DAY.format(summary.end().minusDays(1)));
        data.put("closed", state.closed());
        var closedAt = state.closedAt();
        data.put("closedAt", closedAt == null ? "" : MOMENT.format(closedAt.atZone(zone)));
        data.put("closedBy", Objects.requireNonNullElse(state.closedBy(), ""));
        var counted = state.countedCents();
        data.put("counted", counted == null || fundName != null ? "" : money.format(BigDecimal.valueOf(counted, 2)));
        data.put("opening", money.format(BigDecimal.valueOf(summary.openingCents(), 2)));
        data.put("income", money.format(BigDecimal.valueOf(summary.incomeCents(), 2)));
        data.put("expense", money.format(BigDecimal.valueOf(summary.expenseCents(), 2)));
        data.put("transfers", money.format(BigDecimal.valueOf(summary.transferCents(), 2)));
        data.put("closing", money.format(BigDecimal.valueOf(summary.closingCents(), 2)));
        data.put("categories", categoryRows(content, money));
        data.put("budgets", budgetRows(content, money));
        data.put("bookings", bookingRows(content, withVoucher, money));
        data.put("changes", changeRows(content, money, zone));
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
            String name = budget.name().isBlank() ? category : category + " · " + budget.name();
            for (var side : BudgetSide.Kind.values()) {
                long planned = budget.plannedOn(side);
                long used = line.used().on(side);
                if (planned == 0 && used == 0) continue;
                var row = new LinkedHashMap<String, Object>();
                row.put("name", name);
                row.put("side", side.name());
                row.put("planned", money.format(BigDecimal.valueOf(planned, 2)));
                row.put("used", money.format(BigDecimal.valueOf(used, 2)));
                row.put("left", money.format(BigDecimal.valueOf(planned - used, 2)));
                rows.add(row);
            }
        }
        return rows;
    }

    private static List<Map<String, Object>> bookingRows(
            Content content, Set<Integer> withVoucher, NumberFormat money) {
        var rows = new ArrayList<Map<String, Object>>();
        for (var line : content.lines()) {
            var booking = line.booking();
            var row = new LinkedHashMap<String, Object>();
            row.put("number", line.reference());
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

    private static final Map<String, String> FIELDS_DE = Map.of(
            "year", "Jahr",
            "number", "Nummer",
            "bookedOn", "Datum",
            "amountCents", "Betrag",
            "category", "Kategorie",
            "fund", "Topf",
            "party", "Von oder an",
            "purpose", "Zweck");
    private static final Map<String, String> FIELDS_EN = Map.of(
            "year", "Year",
            "number", "Number",
            "bookedOn", "Date",
            "amountCents", "Amount",
            "category", "Category",
            "fund", "Fund",
            "party", "From or to",
            "purpose", "Purpose");

    /**
     * The bookings of the year removed or changed after their day, one row each: the number, the day, what was done,
     * when and by whom, and the removed booking or the fields changed.
     */
    private static List<Map<String, Object>> changeRows(Content content, NumberFormat money, ZoneId zone) {
        boolean english = content.english();
        var rows = new ArrayList<Map<String, Object>>();
        for (var late : content.late()) rows.add(changeRow(late, money, zone, english));
        return rows;
    }

    /**
     * One booking removed or changed after its day as a report lists it: the number, the day, what was done, when and
     * by whom, and the removed booking or the fields changed.
     *
     * @param late    the change
     * @param money   how amounts are written
     * @param zone    the station's time zone
     * @param english whether the report is in English
     * @return the row
     */
    static Map<String, Object> changeRow(LateChange late, NumberFormat money, ZoneId zone, boolean english) {
        var change = late.change();
        var row = new LinkedHashMap<String, Object>();
        row.put("number", bookingNumberOf(change));
        row.put("day", DAY.format(late.bookedOn()));
        row.put("action", actionOf(change, english));
        row.put("when", MOMENT.format(change.happenedAt().atZone(zone)));
        row.put("by", byOf(change, english));
        row.put("what", whatOf(change, money, english));
        return row;
    }

    /** The changes of the PDF's section as CSV, for the archive. */
    private static String changesCsvOf(Content content) {
        boolean english = content.english();
        var money = moneyOf(content.station());
        var headers = english
                ? List.of("Number", "Booked on", "Change", "When", "By", "What")
                : List.of("Nummer", "Buchungstag", "Änderung", "Wann", "Von", "Was");
        ZoneId zone = StationFormat.timezoneOf(content.station());
        var rows = new ArrayList<List<String>>();
        for (var late : content.late()) {
            var change = late.change();
            rows.add(List.of(
                    bookingNumberOf(change),
                    late.bookedOn().toString(),
                    actionOf(change, english),
                    MOMENT.format(change.happenedAt().atZone(zone)),
                    byOf(change, english),
                    whatOf(change, money, english)));
        }
        return CsvWriter.write(headers, rows, CsvWriter.Separator.SEMICOLON);
    }

    private static String bookingNumberOf(FinanceChange change) {
        return Objects.requireNonNullElse(change.bookingReference(), "");
    }

    private static String actionOf(FinanceChange change, boolean english) {
        if (change.action() == ChangeAction.DELETED) return english ? "Deleted" : "Gelöscht";
        return english ? "Changed" : "Geändert";
    }

    private static String byOf(FinanceChange change, boolean english) {
        return switch (change.actorKind()) {
            case MEMBER -> change.actorName();
            case PARTNER ->
                english
                        ? "%s (reported by %s)".formatted(change.actorName(), change.partnerName())
                        : "%s (gemeldet von %s)".formatted(change.actorName(), change.partnerName());
            case SYSTEM -> english ? "automatically" : "automatisch";
        };
    }

    private static String whatOf(FinanceChange change, NumberFormat money, boolean english) {
        var before = change.before();
        var after = change.after();
        if (change.action() == ChangeAction.DELETED || before == null || after == null) return change.label();
        var names = english ? FIELDS_EN : FIELDS_DE;
        var parts = new ArrayList<String>();
        for (var field : after.keySet()) {
            parts.add("%s: %s → %s"
                    .formatted(
                            names.getOrDefault(field, field),
                            fieldValue(field, before.get(field), money, english),
                            fieldValue(field, after.get(field), money, english)));
        }
        return String.join("; ", parts);
    }

    private static String fieldValue(String field, @Nullable Object value, NumberFormat money, boolean english) {
        if (value == null || value.toString().isBlank()) return english ? "(empty)" : "(leer)";
        if ("amountCents".equals(field) && value instanceof Number cents) {
            return money.format(BigDecimal.valueOf(cents.longValue(), 2));
        }
        if ("bookedOn".equals(field)) {
            try {
                return DAY.format(LocalDate.parse(value.toString()));
            } catch (DateTimeParseException unreadable) {
                return value.toString();
            }
        }
        return value.toString();
    }

    /**
     * The bookings as CSV, one row each, with the name the voucher's file has in the ZIP and the numbers of the
     * documents the station issued for the booking.
     */
    private static String csvOf(Content content, List<Voucher> vouchers) {
        var voucherOf = new HashMap<Integer, String>();
        vouchers.forEach(voucher -> voucherOf.put(voucher.bookingId(), voucher.name()));
        boolean english = content.english();
        var headers = english
                ? List.of(
                        "Number",
                        "Date",
                        "Amount",
                        "Category",
                        "From or to",
                        "Purpose",
                        "Other account",
                        "Invoice",
                        "Issued documents")
                : List.of(
                        "Nummer",
                        "Datum",
                        "Betrag",
                        "Kategorie",
                        "Von oder an",
                        "Zweck",
                        "Gegenkonto",
                        "Beleg",
                        "Ausgestellte Dokumente");
        var referencesOf = new HashMap<Integer, List<String>>();
        content.issued().forEach(issued -> referencesOf
                .computeIfAbsent(issued.bookingId(), id -> new ArrayList<>())
                .add(issued.document().reference()));
        var rows = new ArrayList<List<String>>();
        for (var line : content.lines()) {
            var booking = line.booking();
            rows.add(List.of(
                    line.reference(),
                    booking.bookedOn().toString(),
                    plainAmount(booking.amountCents(), english),
                    categoryOf(content, line),
                    booking.counterpartyName(),
                    booking.purpose(),
                    line.otherAccountName() == null ? "" : line.otherAccountName(),
                    voucherOf.getOrDefault(booking.id(), ""),
                    String.join(", ", referencesOf.getOrDefault(booking.id(), List.of()))));
        }
        return CsvWriter.write(headers, rows, CsvWriter.Separator.SEMICOLON);
    }

    /** A file of a paid invoice as it goes into the ZIP, with the booking that paid it. */
    private record Voucher(int bookingId, String name, byte[] data) {}

    /** An invoice a booking of the year paid, which goes into the ZIP when its file is there. */
    private record Candidate(FinanceBooking booking, InvoiceView view) {}

    /**
     * The invoices the year's bookings paid, as the reader gets them, without reading their files. The receipt of
     * a reimbursement and an invoice the station issued go only to a bookkeeper of the account; a viewer, such as a
     * cash auditor, gets the booking but not the file.
     */
    private List<Candidate> candidatesOf(Content content) {
        int stationId = content.readable().account().stationId();
        var receipts = new HashSet<Integer>();
        if (!content.readable().access().books()) {
            receipts.addAll(reimbursements.receipts(stationId).keySet());
            content.issued().stream()
                    .map(issued -> issued.document().invoiceId())
                    .filter(Objects::nonNull)
                    .forEach(receipts::add);
        }
        var candidates = new ArrayList<Candidate>();
        for (var line : content.lines()) {
            Integer invoiceId = line.invoiceId();
            if (invoiceId == null || receipts.contains(invoiceId)) continue;
            invoices.findView(stationId, invoiceId)
                    .ifPresent(view -> candidates.add(new Candidate(line.booking(), view)));
        }
        return candidates;
    }

    /**
     * The donation receipts confirming the year's bookings, for whoever keeps the books of every account a receipt
     * concerns. A collective receipt over donations on another account too goes only to whoever keeps those books
     * as well.
     */
    private List<FinanceDocumentRepository.IssuedFor> receiptsOf(Set<Integer> bookkeptIds, Content content) {
        if (!content.readable().access().books()) return List.of();
        var kept = new HashMap<Integer, Boolean>();
        return content.issued().stream()
                .filter(issued -> issued.document().kind().receipt())
                .filter(issued -> kept.computeIfAbsent(
                        issued.document().id(), id -> documentService.keepsBooksOf(bookkeptIds, issued.document())))
                .toList();
    }

    /**
     * The files of the donation receipts, one voucher per booking they confirm. A collective receipt goes under the
     * name of the first booking it confirms in the year, and is read once.
     */
    private List<Voucher> receiptVouchersOf(Set<Integer> bookkeptIds, Content content) {
        var numberOf = new HashMap<Integer, String>();
        content.lines().forEach(line -> numberOf.put(line.booking().id(), fileReferenceOf(content, line.booking())));
        var nameOf = new HashMap<Integer, String>();
        var dataOf = new HashMap<Integer, byte[]>();
        var vouchers = new ArrayList<Voucher>();
        for (var issued : receiptsOf(bookkeptIds, content)) {
            var document = issued.document();
            String name = nameOf.computeIfAbsent(
                    document.id(),
                    id -> voucherPrefix(content) + voucherName(numberOf.get(issued.bookingId()), document.fileName()));
            byte[] data = dataOf.computeIfAbsent(document.id(), id -> documentService.file(document));
            vouchers.add(new Voucher(issued.bookingId(), name, data));
        }
        return vouchers;
    }

    /** The files of the invoices, read for the ZIP; an invoice whose file is gone is left out. */
    private List<Voucher> vouchersOf(List<Candidate> candidates, Content content) {
        var vouchers = new ArrayList<Voucher>();
        var nameOf = new HashMap<Integer, String>();
        var dataOf = new HashMap<Integer, Optional<byte[]>>();
        for (var candidate : candidates) {
            int invoiceId = candidate.view().invoice().id();
            var data = dataOf.computeIfAbsent(invoiceId, id -> payments.file(candidate.view(), false))
                    .orElse(null);
            if (data == null) continue;
            var booking = candidate.booking();
            String name = nameOf.computeIfAbsent(
                    invoiceId,
                    id -> voucherPrefix(content)
                            + voucherName(
                                    fileReferenceOf(content, booking),
                                    candidate.view().fileName()));
            vouchers.add(new Voucher(booking.id(), name, data));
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

    /**
     * A category as a report names it, with the category it sits below.
     *
     * @param categories the station's categories by id
     * @param categoryId the category
     * @return its name
     */
    static String nameOf(Map<Integer, FinanceCategory> categories, int categoryId) {
        var category = categories.get(categoryId);
        if (category == null) return "";
        Integer parentId = category.parentId();
        var parent = parentId == null ? null : categories.get(parentId);
        return parent == null ? category.name() : parent.name() + " / " + category.name();
    }

    /** A booking's number as a file in the archive is named after it. */
    private static String fileReferenceOf(Content content, FinanceBooking booking) {
        return booking.fileReference(content.summary().start().getMonthValue());
    }

    /** The year as it is named: the calendar year, or both calendar years where it starts within one. */
    private static String yearLabel(AccountSummary summary) {
        LocalDate start = summary.start();
        return FinancialYear.label(start.getMonthValue(), start.getYear(), '-');
    }

    private static String plainAmount(long cents, boolean english) {
        String text = String.format(
                Locale.ROOT, "%s%d.%02d", cents < 0 ? "-" : "", Math.abs(cents) / 100, Math.abs(cents) % 100);
        return english ? text : text.replace('.', ',');
    }

    /**
     * How a report of a station writes amounts: in euros, in the station's format.
     *
     * @param station the station
     * @return the format
     */
    static NumberFormat moneyOf(Station station) {
        var format = NumberFormat.getCurrencyInstance(StationFormat.localeOf(station));
        format.setCurrency(EURO);
        return format;
    }
}
