/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountSummary;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FinanceReach;
import dev.chojo.ember.feature.finance.entity.FinancialYear;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository.LateChange;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.StationLogoService;
import dev.chojo.ember.util.DocumentName;
import dev.chojo.ember.util.ExportedDocument;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The year report of a holder: one section per account the holder holds, with only the funds the holder holds on it,
 * and one section per fund the holder holds on another holder's account, then the holder's sums and the bookings of
 * all sections removed or changed after their day.
 *
 * <p>The report is drawn only for a reader who reads every section, as a whole account or as the fund, so the
 * holder's sums never show money of a section the reader does not see. A section whose account has not closed the
 * year is marked as provisional.
 */
@Singleton
public class FinanceHolderReportService {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final FinanceBookingService bookingService;
    private final FinanceYearRepository years;
    private final FinanceAccessService access;
    private final FinanceBookingRepository bookings;
    private final FinanceCategoryRepository categories;
    private final FinanceHolderRepository holders;
    private final FinanceAccountRepository accounts;
    private final FinanceFundRepository funds;
    private final FinanceChangeRepository changes;
    private final StationRepository stations;
    private final StationLogoService logos;
    private final Api api;

    @Inject
    public FinanceHolderReportService(
            FinanceBookingService bookingService,
            FinanceYearRepository years,
            FinanceAccessService access,
            FinanceBookingRepository bookings,
            FinanceCategoryRepository categories,
            FinanceHolderRepository holders,
            FinanceAccountRepository accounts,
            FinanceFundRepository funds,
            FinanceChangeRepository changes,
            StationRepository stations,
            StationLogoService logos,
            Api api) {
        this.bookingService = bookingService;
        this.years = years;
        this.access = access;
        this.bookings = bookings;
        this.categories = categories;
        this.holders = holders;
        this.accounts = accounts;
        this.funds = funds;
        this.changes = changes;
        this.stations = stations;
        this.logos = logos;
        this.api = api;
    }

    /**
     * A holder whose year report the reader may draw.
     *
     * @param id   the holder
     * @param name its name
     */
    public record ReportableHolder(int id, String name) {}

    /**
     * One section of a holder's report: an account of the holder with the funds the holder holds on it, or one fund
     * the holder holds on another holder's account.
     *
     * @param account the account
     * @param funds   the holder's funds on it
     * @param own     whether the holder holds the account itself
     * @param shared  whether the account also carries funds of other holders
     */
    private record Section(FinanceAccount account, List<FinanceFund> funds, boolean own, boolean shared) {
        String title() {
            if (own) return account.name();
            return FinanceFund.labelOn(account.name(), funds.getFirst().name());
        }

        boolean readBy(FinanceReach reach) {
            return funds.stream().allMatch(fund -> reach.reads(account.id(), fund.id()));
        }
    }

    /**
     * The holders of the caller's station whose year report the caller may draw: those of whose sections they read
     * every one.
     *
     * @param session the caller
     * @return the holders, by name
     */
    public List<ReportableHolder> reportable(StationSession session) {
        var reach = access.reachOf(session);
        var sections = sectionsByHolder(session.stationId());
        return holders.findByStation(session.stationId()).stream()
                .filter(holder -> readsAll(reach, sections.getOrDefault(holder.id(), List.of())))
                .map(holder -> new ReportableHolder(holder.id(), holder.name()))
                .sorted(Comparator.comparing(ReportableHolder::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * The year report of a holder as a PDF.
     *
     * @param session     the caller, who reads every section of the holder
     * @param holderId    the holder
     * @param year        the financial year
     * @param generatedBy the name the report is made out by
     * @return the PDF
     */
    public ExportedDocument report(StationSession session, int holderId, int year, String generatedBy) {
        var holder = holders.findById(holderId)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.HOLDER_NOT_HERE::raise);
        var sections = sectionsByHolder(session.stationId()).getOrDefault(holder.id(), List.of());
        if (!readsAll(access.reachOf(session), sections)) throw FinanceRefusal.HOLDER_REPORT_NOT_YOURS.raise();
        var station = stations.findById(session.stationId()).orElseThrow(FinanceRefusal.HOLDER_NOT_HERE::raise);
        var span = categories.settings(session.stationId()).yearNamed(year);
        var data = dataOf(station, holder, contentOf(session.stationId(), sections, year), span, generatedBy);
        byte[] pdf = FinanceYearReportService.render(
                logos, station, data, "finance-holder-report.typ", "finance holder " + holder.id());
        boolean english = "en".equals(StationFormat.languageOf(station));
        String label =
                FinancialYear.label(span.start().getMonthValue(), span.start().getYear(), '-');
        return new ExportedDocument(
                pdf,
                DocumentName.of(
                        "pdf", DocumentName.part(holder.name()), english ? "Year report" : "Jahresbericht", label));
    }

    private static boolean readsAll(FinanceReach reach, List<Section> sections) {
        return !sections.isEmpty() && sections.stream().allMatch(section -> section.readBy(reach));
    }

    /**
     * The sections of every holder of a station: the accounts each holds with its funds there first, by name, then
     * its funds on accounts of other holders.
     */
    private Map<Integer, List<Section>> sectionsByHolder(int stationId) {
        Map<Integer, FinanceAccount> accountById = accounts.findByStation(stationId).stream()
                .collect(Collectors.toMap(FinanceAccount::id, Function.identity()));
        Map<Integer, List<FinanceFund>> fundsByAccount = funds.findByStation(stationId).stream()
                .collect(Collectors.groupingBy(FinanceFund::accountId, LinkedHashMap::new, Collectors.toList()));
        var byHolder = new HashMap<Integer, List<Section>>();
        accountById.values().stream()
                .sorted(Comparator.comparing(FinanceAccount::name, String.CASE_INSENSITIVE_ORDER))
                .forEach(account -> {
                    var onAccount = fundsByAccount.getOrDefault(account.id(), List.of());
                    onAccount.stream()
                            .collect(Collectors.groupingBy(
                                    FinanceFund::holderId, LinkedHashMap::new, Collectors.toList()))
                            .forEach((holderId, held) -> {
                                boolean shared = held.size() < onAccount.size();
                                var sections = byHolder.computeIfAbsent(holderId, id -> new ArrayList<>());
                                if (holderId == account.holderId()) {
                                    sections.add(new Section(account, held, true, shared));
                                } else {
                                    held.forEach(
                                            fund -> sections.add(new Section(account, List.of(fund), false, true)));
                                }
                            });
                });
        byHolder.values().forEach(sections -> sections.sort(Comparator.comparing(section -> !section.own())));
        return byHolder;
    }

    /**
     * What a holder's report shows of one section in a year.
     *
     * @param title    the account, or the account with the fund for a fund on another holder's account
     * @param funds    the names of the holder's funds on an account that also carries funds of other holders, else
     *                 empty
     * @param iban     the account's IBAN, or null
     * @param closed   whether the account closed the year
     * @param sums     what the section held and moved
     * @param byCategory income and spending per category, by category id
     * @param late     the bookings of the year removed or changed after their day, by booking number
     */
    record SectionContent(
            String title,
            String funds,
            @Nullable String iban,
            boolean closed,
            Sums sums,
            Map<Integer, long[]> byCategory,
            List<LateChange> late) {}

    /**
     * What a section, or the holder as a whole, held and moved in a year, in cents.
     *
     * @param opening   what it held at the start
     * @param income    what came in, transfers left out
     * @param expense   what went out, transfers left out
     * @param transfers what transfers moved in and out, in minus out
     * @param closing   what it held at the end
     */
    record Sums(long opening, long income, long expense, long transfers, long closing) {
        static final Sums NONE = new Sums(0, 0, 0, 0, 0);

        Sums plus(Sums other) {
            return new Sums(
                    opening + other.opening,
                    income + other.income,
                    expense + other.expense,
                    transfers + other.transfers,
                    closing + other.closing);
        }

        static Sums of(AccountSummary summary) {
            return new Sums(
                    summary.openingCents(),
                    summary.incomeCents(),
                    summary.expenseCents(),
                    summary.transferCents(),
                    summary.closingCents());
        }
    }

    /**
     * What a holder's report shows: its sections in order and the holder's sums over them.
     *
     * @param sections the sections with books in the year
     * @param totals   the holder's sums
     */
    record HolderContent(List<SectionContent> sections, Sums totals) {
        boolean provisional() {
            return sections.stream().anyMatch(section -> !section.closed());
        }
    }

    /**
     * What the report of a holder shows for a year, without asking who reads it.
     *
     * @param stationId the station
     * @param holderId  the holder
     * @param year      the financial year
     * @return the content
     */
    HolderContent contentOf(int stationId, int holderId, int year) {
        return contentOf(stationId, sectionsByHolder(stationId).getOrDefault(holderId, List.of()), year);
    }

    /**
     * The sections with books in the year and the holder's sums over them. A fund is left out where the account's
     * books start only after the year, or where it is archived or never started and held and moved nothing in the
     * year, since such a year is never closed. A section left without funds is left out.
     */
    private HolderContent contentOf(int stationId, List<Section> sections, int year) {
        ZoneId zone = StationFormat.timezoneOf(stations.findById(stationId).orElse(null));
        var contents = new ArrayList<SectionContent>();
        var totals = Sums.NONE;
        for (var section : sections) {
            var account = section.account();
            var included = new ArrayList<FinanceFund>();
            var sums = Sums.NONE;
            var byCategory = new LinkedHashMap<Integer, long[]>();
            var late = new ArrayList<LateChange>();
            for (var fund : section.funds()) {
                AccountSummary summary =
                        bookingService.summary(new ReadableAccount(account, AccountAccess.VIEWER, fund.id()), year);
                if (outsideBooks(account, fund, summary)) continue;
                included.add(fund);
                sums = sums.plus(Sums.of(summary));
                bookings.totalsByCategory(List.of(account.id()), fund.id(), summary.start(), summary.end())
                        .forEach(total -> {
                            var pair = byCategory.computeIfAbsent(total.categoryId(), id -> new long[2]);
                            pair[0] += total.incomeCents();
                            pair[1] += total.expenseCents();
                        });
                late.addAll(changes.lateBookingChanges(account.id(), fund.id(), year, zone));
            }
            if (included.isEmpty()) continue;
            late.sort(Comparator.comparing(
                    change -> Objects.requireNonNullElse(change.change().bookingReference(), "")));
            totals = totals.plus(sums);
            contents.add(new SectionContent(
                    section.title(),
                    section.own() && section.shared()
                            ? included.stream().map(FinanceFund::name).collect(Collectors.joining(", "))
                            : "",
                    account.iban(),
                    years.findClosing(account.id(), year).isPresent(),
                    sums,
                    byCategory,
                    List.copyOf(late)));
        }
        return new HolderContent(List.copyOf(contents), totals);
    }

    /** Whether a fund had no books in a year: they start only after it, or it is idle and archived or never started. */
    private static boolean outsideBooks(FinanceAccount account, FinanceFund fund, AccountSummary summary) {
        LocalDate openingOn = summary.openingOn();
        if (openingOn != null && !summary.end().isAfter(openingOn)) return true;
        boolean idle = summary.openingCents() == 0
                && summary.incomeCents() == 0
                && summary.expenseCents() == 0
                && summary.transferCents() == 0;
        return idle && (openingOn == null || account.archived() || fund.archived());
    }

    private Map<String, Object> dataOf(
            Station station, FinanceHolder holder, HolderContent content, FinancialYear span, String generatedBy) {
        var money = FinanceYearReportService.moneyOf(station);
        ZoneId zone = StationFormat.timezoneOf(station);
        boolean english = "en".equals(StationFormat.languageOf(station));
        var categoryById = new HashMap<Integer, FinanceCategory>();
        categories.findByStation(station.id()).forEach(category -> categoryById.put(category.id(), category));
        var data = FinanceYearReportService.frameOf(station, generatedBy, api.baseUrl());
        data.put("holderName", holder.name());
        data.put(
                "year",
                FinancialYear.label(span.start().getMonthValue(), span.start().getYear(), '-'));
        data.put("from", DAY.format(span.start()));
        data.put("until", DAY.format(span.end().minusDays(1)));
        var sectionRows = new ArrayList<Map<String, Object>>();
        var changeRows = new ArrayList<Map<String, Object>>();
        for (var section : content.sections()) {
            var row = sumsOf(section.sums(), money);
            row.put("title", section.title());
            row.put("provisional", !section.closed());
            row.put("funds", section.funds());
            String iban = section.iban();
            row.put(
                    "iban",
                    iban == null ? "" : Iban.parse(iban).map(Iban::grouped).orElse(iban));
            row.put("categories", categoryRows(section.byCategory(), categoryById, money));
            sectionRows.add(row);
            for (var late : section.late()) {
                var change = FinanceYearReportService.changeRow(late, money, zone, english);
                change.put("section", section.title());
                changeRows.add(change);
            }
        }
        data.put("provisional", content.provisional());
        data.put("totals", sumsOf(content.totals(), money));
        data.put("sections", sectionRows);
        data.put("changes", changeRows);
        return data;
    }

    private static Map<String, Object> sumsOf(Sums sums, NumberFormat money) {
        var row = new LinkedHashMap<String, Object>();
        row.put("opening", format(sums.opening(), money));
        row.put("income", format(sums.income(), money));
        row.put("expense", format(sums.expense(), money));
        row.put("transfers", format(sums.transfers(), money));
        row.put("closing", format(sums.closing(), money));
        return row;
    }

    private static List<Map<String, Object>> categoryRows(
            Map<Integer, long[]> byCategory, Map<Integer, FinanceCategory> categoryById, NumberFormat money) {
        var rows = new ArrayList<Map<String, Object>>();
        byCategory.forEach((categoryId, sums) -> {
            var row = new LinkedHashMap<String, Object>();
            row.put("name", FinanceYearReportService.nameOf(categoryById, categoryId));
            row.put("income", format(sums[0], money));
            row.put("expense", format(sums[1], money));
            rows.add(row);
        });
        rows.sort((left, right) ->
                String.valueOf(left.get("name")).compareToIgnoreCase(String.valueOf(right.get("name"))));
        return rows;
    }

    private static String format(long cents, NumberFormat money) {
        return money.format(BigDecimal.valueOf(cents, 2));
    }
}
