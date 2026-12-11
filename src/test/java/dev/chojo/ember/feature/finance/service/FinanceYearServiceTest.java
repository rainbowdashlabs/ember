/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.feature.finance.entity.FinanceClosedYear;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
import dev.chojo.ember.feature.finance.entity.FinancialYear;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.TransferDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Closing a financial year of an account, reopening it, and the year report for the cash auditors. The years are
 * counted back from today at the station, since only a year that is over can be closed.
 */
class FinanceYearServiceTest extends RepositoryTestBase {
    private static final byte[] PDF = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final FinanceBookingRepository bookingRepo = new FinanceBookingRepository();
    private static final FinanceAccountRepository accounts = new FinanceAccountRepository();
    private static final FinanceCategoryRepository categoryRepo = new FinanceCategoryRepository();
    private static final FinanceInvoiceRepository invoiceRepo = new FinanceInvoiceRepository();
    private static final FinanceDuesRepository duesRepo = new FinanceDuesRepository();

    private static FinanceBookingService bookings;
    private static FinanceBookingGuards guards;
    private static FinanceSetupService setup;
    private static FinanceInvoiceService invoices;
    private static FinanceInvoicePaymentService payments;
    private static FinanceYearService years;
    private static FinanceYearReportService reports;
    private static FinanceReimbursementService reimbursements;
    private static FinanceReimbursementGuards reimbursementGuards;
    private static FinanceDuesService duesService;

    private static Station station;
    private static Account keeperAccount;
    private static Account viewerAccount;
    private static Account filerAccount;
    private static StationMember keeper;
    private static StationMember viewer;
    private static StationMember filer;
    private static FinanceHolder holder;
    private static FinanceCategory dues;
    private static FinanceCategory gear;
    private static int lastYear;

    @BeforeAll
    static void setup() {
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var payees = new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver);
        DocumentService documents = newDocumentService();
        var reimbursementRepo = new FinanceReimbursementRepository();
        var handlers = new ReimbursementHandlers(accounts, new FinanceFundRepository(), restrictionService);
        var eventBus = new DomainEventBus(Set.of());
        var inbox = new InvoiceInbox(
                invoiceRepo,
                accounts,
                categoryRepo,
                documents,
                new InvoiceFileReader(),
                new FinanceAddressBookRepository());
        bookings = new FinanceBookingService(
                bookingRepo,
                accounts,
                categoryRepo,
                invoiceRepo,
                duesRepo,
                access,
                payees,
                new FinanceFundRepository(),
                stationRepo);
        guards = new FinanceBookingGuards(
                access, new FinanceBookingRepository(), new FinanceAccountRepository(), new FinanceFundRepository());
        duesService = new FinanceDuesService(
                duesRepo,
                invoiceRepo,
                access,
                accounts,
                new FinanceHolderRepository(),
                categoryRepo,
                bookings,
                payees,
                restrictionService,
                privateTags,
                new PaymentCodeService(),
                new GuardianPolicy(stationMemberRepo),
                eventBus);
        setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                accounts,
                bookingRepo,
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        invoices = new FinanceInvoiceService(
                invoiceRepo,
                categoryRepo,
                access,
                payees,
                memberDocumentRepo,
                documents,
                newDocumentIntake(),
                stationRepo,
                inbox,
                reimbursementRepo,
                handlers,
                eventBus,
                financeChanges(),
                new FinanceBookingRepository());
        payments = new FinanceInvoicePaymentService(
                invoiceRepo,
                bookings,
                access,
                memberDocumentRepo,
                documents,
                new PaidStamp(),
                stationRepo,
                reimbursementRepo,
                eventBus,
                claimService(bookings));
        reimbursements = new FinanceReimbursementService(
                reimbursementRepo,
                invoiceRepo,
                payments,
                access,
                new FinanceAccountRepository(),
                new FinanceFundRepository(),
                categoryRepo,
                payees,
                new ReimbursementClosing(reimbursementRepo, invoiceRepo, memberDocumentRepo, documents),
                newDocumentIntake(),
                inbox,
                handlers,
                eventBus,
                financeChanges(),
                mock(ForwardedReimbursements.class),
                mock(FinancePartnerService.class),
                financeBankReads(),
                mock(FinanceEventBudgetService.class));
        reimbursementGuards = new FinanceReimbursementGuards(reimbursements, new FinanceReimbursementRepository());
        var yearRepo = new FinanceYearRepository();
        years = new FinanceYearService(
                yearRepo, bookingRepo, accounts, bookings, categoryRepo, access, stationRepo, memberNameResolver);
        reports = new FinanceYearReportService(
                bookings,
                years,
                bookingRepo,
                categoryRepo,
                new FinanceBudgetRepository(),
                new FinanceHolderRepository(),
                invoiceRepo,
                payments,
                reimbursementRepo,
                new FinanceDocumentRepository(),
                mock(FinanceDocumentService.class),
                stationRepo,
                newStationLogoService(),
                new Api(),
                new FinanceChangeRepository());
        var categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookingRepo,
                invoiceRepo,
                duesRepo,
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        station = stationRepo.create("Finance Year Station");
        keeperAccount = accountRepo.create("year-keeper@test.com", "Kai", "Kasse");
        viewerAccount = accountRepo.create("year-viewer@test.com", "Vera", "Prüferin");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        viewer = stationMemberRepo.create(station.id(), viewerAccount.id());
        filerAccount = accountRepo.create("year-filer@test.com", "Finn", "Feuer");
        filer = stationMemberRepo.create(station.id(), filerAccount.id());
        holder = setup.createHolder(
                station.id(),
                new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        dues = categories.create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
        gear = categories.create(station.id(), new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
        lastYear = StationFormat.today(station).getYear() - 1;
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(keeperAccount.id());
        accountRepo.delete(viewerAccount.id());
        accountRepo.delete(filerAccount.id());
    }

    /**
     * A year is closed once the balance counted is the one the bookings show; it takes no more bookings, and the
     * next year starts where it ended.
     */
    @Test
    void aClosedYearIsLockedAndTheNextStartsWhereItEnded() {
        var account = opened("Kasse Abschluss", lastYear, 10_000);
        bookings.create(session(keeper), account, booking(lastYear, 3, 5_000, dues));

        var closed = years.close(session(keeper), account, lastYear, 15_000L);

        assertTrue(closed.closed());
        assertEquals(15_000L, closed.countedCents());
        assertEquals("Kai Kasse", closed.closedBy());
        assertRefused(
                FinanceRefusal.YEAR_CLOSED,
                () -> bookings.create(session(keeper), account, booking(lastYear, 4, 100, dues)));
        assertEquals(15_000, bookings.summary(account, lastYear + 1).openingCents());
        assertRefused(
                FinanceRefusal.YEAR_ALREADY_CLOSED, () -> years.close(session(keeper), account, lastYear, 15_000L));
    }

    /**
     * A year is not closed while it runs, while the balance differs, while an earlier year is open, while invoices
     * of it wait in the inbox, or by somebody who does not keep the account's books.
     */
    @Test
    void aYearIsClosedOnlyWhenNothingStandsInTheWay() {
        var account = opened("Kasse Prüfung", lastYear - 1, 0);
        bookings.create(session(keeper), account, booking(lastYear - 1, 6, 2_000, dues));
        bookings.create(session(keeper), account, booking(lastYear, 6, -500, gear));

        assertRefused(FinanceRefusal.YEAR_NOT_OVER, () -> years.close(session(keeper), account, lastYear + 1, 1_500L));
        assertRefused(FinanceRefusal.EARLIER_YEAR_OPEN, () -> years.close(session(keeper), account, lastYear, 1_500L));
        assertRefused(
                FinanceRefusal.YEAR_BALANCE_DIFFERS, () -> years.close(session(keeper), account, lastYear - 1, 1_999L));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> years.close(session(viewer), readable(viewer, account.account()), lastYear - 1, 2_000L));
        years.close(session(keeper), account, lastYear - 1, 2_000L);

        var inbox = invoices.upload(
                financeActor(session(keeper)),
                null,
                null,
                invoices.requestFile(
                        session(keeper).stationId(), TestUploads.of("rechnung.pdf", "application/pdf", PDF)),
                null,
                InvoiceDirection.INCOMING);
        invoices.update(
                financeActor(session(keeper)), inbox, invoice(account.account().id(), LocalDate.of(lastYear, 11, 2)));
        var state = years.state(account, lastYear);
        assertEquals(1, state.inboxInvoices());
        assertNull(state.earlierOpenYear());
        assertRefused(
                FinanceRefusal.YEAR_INBOX_NOT_EMPTY, () -> years.close(session(keeper), account, lastYear, 1_500L));
    }

    /**
     * Reopening needs a reason and only takes the latest closed year; it is kept on record, and the year takes
     * bookings again.
     */
    @Test
    void reopeningIsRecordedAndTakesTheLatestClosedYearOnly() {
        var account = opened("Kasse Wiederöffnen", lastYear - 1, 1_000);
        var managed = years.requireManaged(station.id(), account.account().id());
        var manager = stationSession(keeper, StationPermission.FINANCE_MANAGER);
        years.close(session(keeper), account, lastYear - 1, 1_000L);
        years.close(session(keeper), account, lastYear, 1_000L);

        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> years.requireManaged(-1, account.account().id()));
        assertRefused(FinanceRefusal.REOPEN_REASON_MISSING, () -> years.reopen(manager, managed, lastYear, "  "));
        assertRefused(FinanceRefusal.LATER_YEAR_CLOSED, () -> years.reopen(manager, managed, lastYear - 1, "Fehler"));
        assertRefused(FinanceRefusal.YEAR_NOT_CLOSED, () -> years.reopen(manager, managed, lastYear + 1, "Fehler"));
        years.reopen(manager, managed, lastYear, "Beleg vergessen");

        var state = years.state(account, lastYear);
        assertFalse(state.closed());
        assertTrue(state.over());
        assertEquals(1, state.reopenings().size());
        assertEquals("Beleg vergessen", state.reopenings().getFirst().reason());
        assertEquals("Kai Kasse", state.reopenings().getFirst().reopenedBy());
        bookings.create(session(keeper), account, booking(lastYear, 12, 300, dues));
        assertFalse(years.state(account, lastYear - 1).laterClosed());
    }

    /**
     * The report is a PDF, marked as a draft until the year is closed; the archive holds it, the bookings as CSV
     * and the file of every invoice a booking paid, once and named after its first booking, which every booking
     * paying on it names.
     */
    @Test
    void theArchiveHoldsTheReportTheBookingsAndThePaidInvoices() throws IOException {
        var account = opened("Girokonto", lastYear, 50_000);
        bookings.create(session(keeper), account, booking(lastYear, 2, 12_000, dues));
        var upload = invoices.upload(
                financeActor(session(keeper)),
                null,
                null,
                invoices.requestFile(
                        session(keeper).stationId(), TestUploads.of("Stiefel.pdf", "application/pdf", PDF)),
                null,
                InvoiceDirection.INCOMING);
        var checked = invoices.update(
                financeActor(session(keeper)), upload, invoice(account.account().id(), LocalDate.of(lastYear, 5, 1)));
        var open = invoices.approve(financeActor(session(keeper)), checked);
        var paid = payments.pay(session(keeper), open, LocalDate.of(lastYear, 5, 20), 1_000L, "Stiefel");
        payments.pay(
                session(keeper),
                new FinanceInvoiceRepository()
                        .findView(session(keeper).stationId(), open.invoice().id())
                        .orElseThrow(),
                LocalDate.of(lastYear, 5, 21),
                null,
                "Stiefel Rest");

        var report = reports.report(session(viewer), readable(viewer, account.account()), lastYear, "Vera Prüferin");
        var archive = reports.archive(session(viewer), readable(viewer, account.account()), lastYear, "Vera Prüferin");

        assertTrue(new String(report.bytes(), 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF"));
        assertTrue(report.filename().endsWith(".pdf"));
        var entries = entriesOf(archive.bytes());
        String voucher = "Belege/" + FinanceYearReportService.voucherName(paid.fileReference(1), "Stiefel.pdf");
        assertTrue(entries.containsKey(voucher), () -> "archive holds " + entries.keySet());
        assertTrue(entries.keySet().stream().anyMatch(name -> name.endsWith(".pdf") && !name.startsWith("Belege/")));
        String csv = entries.entrySet().stream()
                .filter(entry -> entry.getKey().endsWith(".csv"))
                .map(entry -> new String(entry.getValue(), StandardCharsets.UTF_8))
                .findFirst()
                .orElseThrow();
        assertEquals(2, csv.split(Pattern.quote(voucher), -1).length - 1);
        assertEquals(
                1,
                entries.keySet().stream()
                        .filter(name -> name.startsWith("Belege/"))
                        .count());
        assertTrue(csv.contains("120,00"));

        years.close(session(keeper), account, lastYear, 53_100L);
        var closed = reports.report(session(viewer), readable(viewer, account.account()), lastYear, "Vera Prüferin");
        assertTrue(new String(closed.bytes(), 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF"));
    }

    /**
     * Bookings of the year changed or removed after their day show in the report's section of changes, and the
     * archive carries them as a CSV of their own with who changed what.
     */
    @Test
    void theReportListsBookingsChangedAfterTheirDay() throws IOException {
        var account = opened("Girokonto Änderungen", lastYear, 10_000);
        var changed = bookings.create(session(keeper), account, booking(lastYear, 3, 2_500, dues));
        var removed = bookings.create(session(keeper), account, booking(lastYear, 4, 700, dues));
        bookings.update(
                session(keeper),
                changed,
                new BookingDraft(changed.bookedOn(), 2_500, dues.id(), null, null, null, "Beitrag Familie Weber"));
        bookings.delete(session(keeper), removed);

        var report = reports.report(session(viewer), readable(viewer, account.account()), lastYear, "Vera Prüferin");
        var archive = entriesOf(
                reports.archive(session(viewer), readable(viewer, account.account()), lastYear, "Vera Prüferin")
                        .bytes());

        assertTrue(new String(report.bytes(), 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF"));
        String changes = archive.entrySet().stream()
                .filter(entry ->
                        entry.getKey().contains("Änderungen") && entry.getKey().endsWith(".csv"))
                .map(entry -> new String(entry.getValue(), StandardCharsets.UTF_8))
                .findFirst()
                .orElseThrow(() -> new AssertionError("archive holds " + archive.keySet()));
        assertTrue(changes.contains(changed.reference(1)), changes);
        assertTrue(changes.contains(removed.reference(1)), changes);
        assertTrue(changes.contains("Beitrag Familie Weber"), changes);
        assertTrue(changes.contains("Gelöscht"), changes);
    }

    /**
     * With financial years starting in July, a booking is printed with both calendar years its year spans: in its
     * list, on the invoice it paid, in the report's CSV and changes, in the gap it leaves, and, without the slash, in the
     * name of its voucher in the archive.
     */
    @Test
    void aYearStartingInJulyNamesBookingsByBothYears() throws IOException {
        categoryRepo.saveSettings(station.id(), new FinanceSettings(7, FinanceSettings.DEFAULTS.budgetVisibility()));
        try {
            var account = opened("Girokonto Juli", lastYear, 10_000);
            var kept = bookings.create(session(keeper), account, booking(lastYear, 8, 2_500, dues));
            var removed = bookings.create(session(keeper), account, booking(lastYear, 9, 700, dues));
            bookings.delete(session(keeper), removed);
            var upload = invoices.upload(
                    financeActor(session(keeper)),
                    null,
                    null,
                    invoices.requestFile(
                            session(keeper).stationId(), TestUploads.of("Helm.pdf", "application/pdf", PDF)),
                    null,
                    InvoiceDirection.INCOMING);
            var open = invoices.approve(
                    financeActor(session(keeper)),
                    invoices.update(
                            financeActor(session(keeper)),
                            upload,
                            invoice(account.account().id(), LocalDate.of(lastYear, 10, 1))));
            var paid = payments.pay(session(keeper), open, LocalDate.of(lastYear, 10, 5), null, "Helm");
            String reference = FinancialYear.label(7, lastYear, '/') + "-0001";

            assertEquals(reference, kept.reference(7));
            assertEquals(
                    reference,
                    bookings.bookingsFor(Set.of(account.account().id()), account, lastYear).stream()
                            .filter(line -> line.booking().id() == kept.id())
                            .findFirst()
                            .orElseThrow()
                            .reference());
            var view = invoiceRepo.findView(station.id(), open.invoice().id()).orElseThrow();
            assertEquals(paid.reference(7), view.bookingReference());
            assertEquals(paid.reference(7), view.payments().getFirst().reference());
            var gaps = new FinanceChangeRepository()
                    .deletedBookings(account.account().id(), null, lastYear);
            assertEquals(
                    List.of(removed.reference(7)),
                    gaps.stream().map(FinanceChange::bookingReference).toList());
            assertTrue(
                    gaps.getFirst().label().startsWith(removed.reference(7) + ", "),
                    gaps.getFirst().label());

            var archive = entriesOf(
                    reports.archive(session(viewer), readable(viewer, account.account()), lastYear, "Vera Prüferin")
                            .bytes());
            String voucher = "Belege/" + FinanceYearReportService.voucherName(paid.fileReference(7), "Helm.pdf");
            assertTrue(paid.fileReference(7).startsWith(FinancialYear.label(7, lastYear, '-') + "-"));
            assertTrue(archive.containsKey(voucher), () -> "archive holds " + archive.keySet());
            String csv = archive.entrySet().stream()
                    .filter(entry ->
                            entry.getKey().endsWith(".csv") && !entry.getKey().contains("Änderungen"))
                    .map(entry -> new String(entry.getValue(), StandardCharsets.UTF_8))
                    .findFirst()
                    .orElseThrow();
            assertTrue(csv.contains(reference), csv);
            String changes = archive.entrySet().stream()
                    .filter(entry -> entry.getKey().contains("Änderungen"))
                    .map(entry -> new String(entry.getValue(), StandardCharsets.UTF_8))
                    .findFirst()
                    .orElseThrow();
            assertTrue(changes.contains(removed.reference(7)), changes);
        } finally {
            categoryRepo.saveSettings(station.id(), FinanceSettings.DEFAULTS);
        }
    }

    /**
     * An assigned reimbursement whose receipt is dated in the year blocks the close like any invoice in the inbox;
     * withdrawn, it no longer does.
     */
    @Test
    void aSubmittedReimbursementOfTheYearBlocksTheClose() {
        var account = opened("Kasse Erstattung", lastYear, 0);
        var filed = reimbursements.assign(
                session(keeper),
                reimbursements.submit(
                        session(filer), TestUploads.of("beleg.pdf", "application/pdf", PDF), "Getränke", 1_200, null),
                account.account().id(),
                null,
                null);
        var receipt = invoiceRepo.findById(filed.invoiceId()).orElseThrow();
        invoiceRepo
                .update(
                        receipt.id(),
                        InvoiceStatus.INBOX,
                        new InvoiceDraft(
                                InvoiceDirection.INCOMING,
                                account.account().id(),
                                null,
                                null,
                                filer.id(),
                                null,
                                "",
                                LocalDate.of(lastYear, 12, 20),
                                null,
                                1_200L,
                                null,
                                null,
                                "Getränke"),
                        receipt.counterpartyName())
                .orElseThrow();

        assertEquals(1, years.state(account, lastYear).inboxInvoices());
        assertRefused(FinanceRefusal.YEAR_INBOX_NOT_EMPTY, () -> years.close(session(keeper), account, lastYear, 0L));

        reimbursements.withdraw(session(filer), reimbursementGuards.requireReimbursement(session(filer), filed.id()));
        assertTrue(years.close(session(keeper), account, lastYear, 0L).closed());
    }

    /**
     * A paid reimbursement is booked like any paid invoice, but its receipt is a member's own paper: the archive
     * holds it for a bookkeeper of the account, while the auditor, who only views the account, gets the booking
     * without the receipt.
     */
    @Test
    void theArchiveHoldsAPaidReimbursementsReceiptForBookkeepersOnly() throws IOException {
        var account = opened("Kasse Belege", lastYear, 10_000);
        var filed = reimbursements.assign(
                session(keeper),
                reimbursements.submit(
                        session(filer),
                        TestUploads.of("Quittung.pdf", "application/pdf", PDF),
                        "Getränke",
                        1_200,
                        null),
                account.account().id(),
                null,
                null);
        reimbursements.approve(session(keeper), filed, null, gear.id(), 1_200);
        var approved = reimbursementGuards.requireReimbursement(session(keeper), filed.id());
        var paid = reimbursements.pay(session(keeper), approved, LocalDate.of(lastYear, 6, 3), null, null);
        String number = paid.reference(1);
        String voucher = "Belege/" + FinanceYearReportService.voucherName(number, "Quittung.pdf");

        var kept = entriesOf(
                reports.archive(session(keeper), account, lastYear, "Kai Kasse").bytes());
        assertTrue(kept.containsKey(voucher), () -> "archive holds " + kept.keySet());

        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                () -> reimbursementGuards.requireReimbursement(session(viewer), filed.id()));
        var audited = entriesOf(
                reports.archive(session(viewer), readable(viewer, account.account()), lastYear, "Vera Prüferin")
                        .bytes());
        assertFalse(
                audited.keySet().stream().anyMatch(name -> name.startsWith("Belege/")),
                () -> "archive holds " + audited.keySet());
        String csv = csvOf(audited);
        assertTrue(csv.contains(number), csv);
        assertFalse(csv.contains(voucher), csv);
    }

    /**
     * Closing needs a counted balance, and a year that ends before the account's books start has nothing to close.
     */
    @Test
    void aCloseNeedsACountAndAYearWithBooks() {
        var account = opened("Kasse Zählung", lastYear, 0);

        assertRefused(FinanceRefusal.YEAR_COUNT_MISSING, () -> years.close(session(keeper), account, lastYear, null));
        assertRefused(FinanceRefusal.YEAR_BEFORE_BOOKS, () -> years.close(session(keeper), account, lastYear - 1, 0L));
    }

    /**
     * A booking dated before the latest closed year is refused even where its own year is open and empty, since it
     * would change where the closed year started.
     */
    @Test
    void aBookingBeforeAClosedYearIsRefused() {
        var account = opened("Kasse Gesperrt", lastYear - 1, 0);
        years.close(session(keeper), account, lastYear, 0L);

        assertFalse(years.state(account, lastYear - 1).closed());
        assertRefused(
                FinanceRefusal.YEAR_CLOSED,
                () -> bookings.create(
                        session(keeper),
                        account,
                        new BookingDraft(LocalDate.of(lastYear - 1, 12, 30), 500, dues.id(), null, null, null, null)));
    }

    /**
     * Whoever sets up the finances lists the closed years of an account for reopening, latest first, with when and
     * by whom each was closed.
     */
    @Test
    void theClosedYearsAreListedForReopening() {
        var account = opened("Kasse Liste", lastYear - 1, 0);
        years.close(session(keeper), account, lastYear - 1, 0L);
        years.close(session(keeper), account, lastYear, 0L);

        var closed = years.closedYears(
                years.requireManaged(station.id(), account.account().id()));

        assertEquals(
                List.of(lastYear, lastYear - 1),
                closed.stream().map(FinanceClosedYear::year).toList());
        assertTrue(closed.getFirst().latest());
        assertFalse(closed.getLast().latest());
        assertEquals("Kai Kasse", closed.getFirst().closedBy());
    }

    /**
     * A payment of dues is a booking of the year like any other: the report and the archive list it, and the year
     * closes on the balance it leaves. Dues still owed carry over as dues and do not hold the close up.
     */
    @Test
    void duesPaymentsAreBookingsOfTheYearAndOpenDuesDoNotBlockTheClose() throws IOException {
        var account = opened("Kasse Beiträge", lastYear, 0);
        var plan = duesService.create(
                session(keeper),
                account.account().id(),
                new DuesPlanDraft(
                        dues.id(), "Beitrag " + lastYear, lastYear, 3_000L, LocalDate.of(lastYear, 3, 1), List.of()),
                only(filer));
        var entry = duesService.entries(session(keeper), plan).getFirst();
        var payment = duesService.pay(session(keeper), entry, LocalDate.of(lastYear, 4, 1), 1_000L, null);

        var archive = reports.archive(session(viewer), readable(viewer, account.account()), lastYear, "Vera Prüferin");
        String csv = entriesOf(archive.bytes()).entrySet().stream()
                .filter(found -> found.getKey().endsWith(".csv"))
                .map(found -> new String(found.getValue(), StandardCharsets.UTF_8))
                .findFirst()
                .orElseThrow();
        assertTrue(csv.contains(payment.reference(1)), csv);
        assertTrue(csv.contains("10,00"), csv);

        assertEquals(0, years.state(account, lastYear).inboxInvoices());
        assertTrue(years.close(session(keeper), account, lastYear, 1_000L).closed());
    }

    /**
     * A transfer to an account the auditor does not read shows as a transfer without the other account, as
     * everywhere else; the keeper, who reads both, sees where it went.
     */
    @Test
    void aTransferToAnUnreadAccountKeepsItsOtherSideEmpty() throws IOException {
        var account = opened("Girokonto Prüfung", lastYear, 5_000);
        var hidden = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Sparbuch Geheim", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        bookings.setOpening(readable(keeper, hidden), LocalDate.of(lastYear, 1, 1), 0L, SYSTEM_ACTOR);
        bookings.transfer(
                session(keeper),
                new TransferDraft(
                        account.account().id(), hidden.id(), LocalDate.of(lastYear, 7, 1), 1_000, "Rücklage"));

        String audited = csvOf(entriesOf(
                reports.archive(session(viewer), readable(viewer, account.account()), lastYear, "Vera Prüferin")
                        .bytes()));
        String kept = csvOf(entriesOf(
                reports.archive(session(keeper), account, lastYear, "Kai Kasse").bytes()));

        assertFalse(audited.contains("Sparbuch Geheim"), audited);
        assertTrue(audited.contains("Umbuchung"), audited);
        assertTrue(kept.contains("Sparbuch Geheim"), kept);
    }

    /**
     * A holder's year report covers its own accounts and its funds on accounts of other holders. It is drawn for
     * whoever reads every one of them, as a whole account or as the fund, and refused to whoever misses one.
     */
    @Test
    void aHoldersReportIsForWhoeverReadsEverySection() {
        var holderReports = holderReports();
        var association = setup.createHolder(
                station.id(),
                new HolderDraft("Förderverein Bericht", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var own = setup.createAccount(
                        station.id(),
                        new AccountDraft(association.id(), "Förderkonto", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        new RestrictionAudience(
                                List.of(), List.of(), List.of(), List.of(viewer.id(), filer.id()), RestrictionMode.OR),
                        SYSTEM_ACTOR)
                .account();
        var hosted = opened("Girokonto Gastgeber", lastYear, 0);
        var guestFund =
                new FinanceFundRepository().create(hosted.account().id(), association.id(), "Förderverein Topf", 0);
        bookings.create(session(keeper), readable(keeper, own), booking(lastYear, 3, 4_000, dues));

        var report = holderReports.report(session(viewer), association.id(), lastYear, "Vera Prüferin");
        assertTrue(new String(report.bytes(), 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF"));
        assertTrue(report.filename().contains("Jahresbericht"), report.filename());
        assertTrue(
                holderReports.reportable(session(viewer)).stream().anyMatch(found -> found.id() == association.id()));

        assertRefused(
                FinanceRefusal.HOLDER_REPORT_NOT_YOURS,
                () -> holderReports.report(session(filer), association.id(), lastYear, "Finn Feuer"));
        assertTrue(
                holderReports.reportable(session(filer)).stream().noneMatch(found -> found.id() == association.id()));

        restrictionService.setAudience(RestrictionType.FINANCE_FUND_VIEWERS, guestFund.id(), only(filer));
        assertTrue(holderReports.reportable(session(filer)).stream().anyMatch(found -> found.id() == association.id()));
        assertTrue(new String(
                        holderReports
                                .report(session(filer), association.id(), lastYear, "Finn Feuer")
                                .bytes(),
                        0,
                        5,
                        StandardCharsets.US_ASCII)
                .startsWith("%PDF"));
        assertRefused(
                FinanceRefusal.HOLDER_NOT_HERE,
                () -> holderReports.report(session(viewer), Integer.MAX_VALUE, lastYear, "Vera Prüferin"));
    }

    /**
     * A holder's report shows its own accounts with only its funds on them and its fund on another holder's account,
     * each as a section. A transfer between two of its sections nets to nothing in its sums, a section whose account
     * did not close the year is provisional, and late changes stay with their section. An archived account that held
     * and moved nothing and an account whose books start after the year are left out.
     */
    @Test
    void aHoldersReportShowsItsSectionsAndSums() {
        var holderReports = holderReports();
        var association = setup.createHolder(
                station.id(),
                new HolderDraft("Förderverein Inhalt", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var other = setup.createHolder(
                station.id(),
                new HolderDraft("Anderer Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var giro = openedFor(association, "Förderkonto", lastYear, 10_000);
        new FinanceFundRepository().create(giro.account().id(), other.id(), "Fremder Topf", 0);
        var cash = openedFor(association, "Förderkasse", lastYear, 5_000);
        var host = opened("Gastgeberkonto", lastYear, 0);
        new FinanceFundRepository().create(host.account().id(), association.id(), "Förderverein Topf", 0);
        var archived = setup.createAccount(
                        station.id(),
                        new AccountDraft(association.id(), "Altkonto", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        only(viewer),
                        SYSTEM_ACTOR)
                .account();
        accounts.setArchived(archived.id(), true);
        openedFor(association, "Neukonto", lastYear + 1, 1_000);

        var changed = bookings.create(session(keeper), giro, booking(lastYear, 3, 2_500, dues));
        bookings.update(
                session(keeper),
                changed,
                new BookingDraft(changed.bookedOn(), 2_600, dues.id(), null, null, null, "Beitrag später berichtigt"));
        bookings.transfer(
                session(keeper),
                new TransferDraft(giro.account().id(), cash.account().id(), LocalDate.of(lastYear, 5, 2), 1_000, null));
        years.close(
                session(keeper),
                readable(keeper, cash.account()),
                lastYear,
                bookings.summary(readable(keeper, cash.account()), lastYear).closingCents());

        var content = holderReports.contentOf(station.id(), association.id(), lastYear);

        assertEquals(
                List.of("Förderkasse", "Förderkonto", "Gastgeberkonto · Förderverein Topf"),
                content.sections().stream()
                        .map(FinanceHolderReportService.SectionContent::title)
                        .toList());
        var giroSection = content.sections().get(1);
        assertFalse(giroSection.funds().contains("Fremder Topf"), giroSection.funds());
        assertEquals(new FinanceHolderReportService.Sums(10_000, 2_600, 0, -1_000, 11_600), giroSection.sums());
        assertEquals(1_000, content.sections().getFirst().sums().transfers());
        assertEquals(0, content.totals().transfers());
        assertEquals(15_000, content.totals().opening());
        assertEquals(17_600, content.totals().closing());
        assertTrue(content.sections().getFirst().closed());
        assertFalse(giroSection.closed());
        assertTrue(content.provisional());
        assertEquals(1, giroSection.late().size());
        assertTrue(content.sections().getFirst().late().isEmpty());

        stationRepo.updateLocale(station.id(), "en-GB");
        try {
            var english = holderReports.report(session(viewer), association.id(), lastYear, "Vera Prüferin");
            assertTrue(new String(english.bytes(), 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF"));
            assertTrue(english.filename().contains("Year"), english.filename());
        } finally {
            stationRepo.updateLocale(station.id(), "de-DE");
        }
    }

    private static FinanceHolderReportService holderReports() {
        return new FinanceHolderReportService(
                bookings,
                new FinanceYearRepository(),
                new FinanceAccessService(
                        accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository()),
                bookingRepo,
                categoryRepo,
                new FinanceHolderRepository(),
                accounts,
                new FinanceFundRepository(),
                new FinanceChangeRepository(),
                stationRepo,
                newStationLogoService(),
                new Api());
    }

    private static ReadableAccount openedFor(FinanceHolder owner, String name, int fromYear, long cents) {
        var account = setup.createAccount(
                        station.id(),
                        new AccountDraft(owner.id(), name, AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        only(viewer),
                        SYSTEM_ACTOR)
                .account();
        var readable = readable(keeper, account);
        bookings.setOpening(readable, LocalDate.of(fromYear, 1, 1), cents, SYSTEM_ACTOR);
        return readable;
    }

    private static String csvOf(Map<String, byte[]> entries) {
        return entries.entrySet().stream()
                .filter(entry -> entry.getKey().endsWith(".csv"))
                .map(entry -> new String(entry.getValue(), StandardCharsets.UTF_8))
                .findFirst()
                .orElseThrow();
    }

    private static Map<String, byte[]> entriesOf(byte[] zip) throws IOException {
        var entries = new HashMap<String, byte[]>();
        try (var in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (var entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                entries.put(entry.getName(), in.readAllBytes());
            }
        }
        return entries;
    }

    private static ReadableAccount opened(String name, int fromYear, long cents) {
        var account = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), name, AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        only(viewer),
                        SYSTEM_ACTOR)
                .account();
        var readable = readable(keeper, account);
        bookings.setOpening(readable, LocalDate.of(fromYear, 1, 1), cents, SYSTEM_ACTOR);
        return readable;
    }

    private static BookingDraft booking(int year, int month, long cents, FinanceCategory category) {
        return new BookingDraft(LocalDate.of(year, month, 10), cents, category.id(), null, null, null, null);
    }

    private static InvoiceDraft invoice(int accountId, LocalDate day) {
        return new InvoiceDraft(
                InvoiceDirection.INCOMING,
                accountId,
                gear.id(),
                null,
                null,
                "Ausrüster",
                "R-1",
                day,
                null,
                8_900L,
                null,
                null,
                null);
    }

    private static ReadableAccount readable(StationMember member, FinanceAccount account) {
        return guards.requireAccount(session(member), account.id());
    }

    private static StationSession session(StationMember member) {
        return stationSession(member);
    }

    private static RestrictionAudience only(StationMember member) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(member.id()), RestrictionMode.AND);
    }
}
