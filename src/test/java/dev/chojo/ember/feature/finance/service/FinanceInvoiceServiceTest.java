/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.documents.entity.DocumentFilter;
import dev.chojo.ember.feature.documents.service.DocumentDoor;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReadingSource;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Invoices: the inbox, checking, cancelling, removing, who reads which, and staying out of the documents. */
class FinanceInvoiceServiceTest extends RepositoryTestBase {
    private static final String OTHER_STATION_IBAN = "DE02120300000000202051";
    private static final String TWICE_IBAN = "DE02500105170137075030";
    private static final String ARCHIVED_IBAN = "DE75512108001245126199";
    private static final byte[] PDF = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final FinanceInvoiceRepository invoiceRepo = new FinanceInvoiceRepository();
    private static FinanceInvoiceService invoices;
    private static FinanceInvoicePaymentService payments;
    private static FinanceBookingService bookingService;
    private static FinanceBookingGuards bookingGuards;
    private static FinanceBookingRepository bookingRepo;
    private static FinanceSetupService setup;
    private static FinanceCategoryService categories;
    private static DocumentService documents;

    private static Station station;
    private static Account keeperAccount;
    private static Account viewerAccount;
    private static Account managerAccount;
    private static Account memberAccount;
    private static StationMember keeper;
    private static StationMember viewer;
    private static StationMember manager;
    private static StationMember member;
    private static FinanceAccount account;
    private static FinanceCategory gear;
    private static FinanceCategory dues;

    @BeforeAll
    static void setup() {
        var accounts = new FinanceAccountRepository();
        var bookings = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var access = new FinanceAccessService(accounts, restrictionService);
        documents = newDocumentService();
        invoices = new FinanceInvoiceService(
                invoiceRepo,
                categoryRepo,
                access,
                new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver),
                memberDocumentRepo,
                documents,
                newDocumentIntake(),
                stationRepo,
                new InvoiceInbox(
                        invoiceRepo,
                        accounts,
                        categoryRepo,
                        documents,
                        new InvoiceFileReader(),
                        new FinanceAddressBookRepository()),
                new FinanceReimbursementRepository(),
                new ReimbursementHandlers(access, accounts, restrictionService),
                new DomainEventBus(Set.of()));
        var bookingService = new FinanceBookingService(
                bookings,
                accounts,
                categoryRepo,
                invoiceRepo,
                new FinanceDuesRepository(),
                access,
                new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver),
                stationRepo);
        payments = new FinanceInvoicePaymentService(
                invoiceRepo,
                bookingService,
                access,
                memberDocumentRepo,
                documents,
                new PaidStamp(),
                categoryRepo,
                stationRepo,
                new FinanceReimbursementRepository(),
                new DomainEventBus(Set.of()));
        bookingGuards = new FinanceBookingGuards(access, bookingService);
        bookingRepo = bookings;
        FinanceInvoiceServiceTest.bookingService = bookingService;
        setup = new FinanceSetupService(new FinanceHolderRepository(), accounts, bookings, restrictionService);
        categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookings,
                invoiceRepo,
                new FinanceDuesRepository(),
                stationRepo);
        station = stationRepo.create("Finance Invoice Station");
        keeperAccount = accountRepo.create("invoice-keeper@test.com", "Ines", "Keeper");
        viewerAccount = accountRepo.create("invoice-viewer@test.com", "Ivo", "Viewer");
        managerAccount = accountRepo.create("invoice-manager@test.com", "Ida", "Manager");
        memberAccount = accountRepo.create("invoice-member@test.com", "Ilse", "Member");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        viewer = stationMemberRepo.create(station.id(), viewerAccount.id());
        manager = stationMemberRepo.create(station.id(), managerAccount.id());
        member = stationMemberRepo.create(station.id(), memberAccount.id());
        var holder =
                setup.createHolder(station.id(), new HolderDraft("Verein", null, null, null, null, null, null, null));
        account = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Giro", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        only(viewer))
                .account();
        gear = categories.create(station.id(), new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
        dues = categories.create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(keeperAccount.id());
        accountRepo.delete(viewerAccount.id());
        accountRepo.delete(managerAccount.id());
        accountRepo.delete(memberAccount.id());
    }

    /** An invoice goes into the inbox, is checked onto an account and waits for payment; its file is kept. */
    @Test
    void anInvoiceIsCheckedOutOfTheInbox() {
        var inbox = upload(stationSession(manager, StationPermission.FINANCE_MANAGER));
        assertEquals(InvoiceStatus.INBOX, inbox.invoice().status());
        assertArrayEquals(PDF, payments.file(inbox, false).orElseThrow());
        assertRefused(FinanceRefusal.INVOICE_INCOMPLETE, () -> invoices.approve(stationSession(keeper), inbox));

        var filled = invoices.update(stationSession(keeper), inbox, draft(account.id(), gear.id(), 11_900L));
        assertEquals("Lieferant", filled.invoice().counterpartyName());
        assertEquals(InvoiceStatus.INBOX, filled.invoice().status());
        var open = invoices.approve(stationSession(keeper), filled);
        assertEquals(InvoiceStatus.OPEN, open.invoice().status());

        assertRefused(
                FinanceRefusal.INVOICE_INCOMPLETE,
                () -> invoices.update(stationSession(keeper), open, draft(null, gear.id(), 1L)));
        var cancelled = invoices.setCancelled(stationSession(keeper), open, true);
        assertEquals(InvoiceStatus.CANCELLED, cancelled.invoice().status());
        assertRefused(
                FinanceRefusal.INVOICE_STATE_LOCKED,
                () -> invoices.setCancelled(stationSession(keeper), cancelled, true));
        assertEquals(
                InvoiceStatus.OPEN,
                invoices.setCancelled(stationSession(keeper), cancelled, false)
                        .invoice()
                        .status());
        var spare =
                categories.create(station.id(), new CategoryDraft(null, "Nur Rechnungen", CategoryDirection.EXPENSE));
        invoices.update(stationSession(keeper), upload(stationSession(keeper)), draft(account.id(), spare.id(), 1L));
        assertRefused(FinanceRefusal.CATEGORY_USED_BY_INVOICES, () -> categories.delete(spare));
        assertRefused(FinanceRefusal.ACCOUNT_HAS_RECORDS, () -> setup.deleteAccount(account.id()));
        invoices.delete(stationSession(keeper), open);
        assertTrue(memberDocumentRepo.findById(open.invoice().documentId()).isEmpty());
    }

    /**
     * The inbox is for those who sort it, an invoice on an account for its readers; only its bookkeepers
     * handle it, and nobody else finds it.
     */
    @Test
    void invoicesAreReadByTheirAccountsReaders() {
        var inbox = upload(stationSession(keeper));
        var onAccount = invoices.update(stationSession(keeper), inbox, draft(account.id(), gear.id(), 500L));

        assertTrue(ids(stationSession(viewer)).contains(onAccount.invoice().id()));
        assertEquals(
                onAccount.invoice().id(),
                invoices.requireReadable(
                                stationSession(viewer), onAccount.invoice().id())
                        .invoice()
                        .id());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> invoices.update(stationSession(viewer), onAccount, draft(account.id(), gear.id(), 1L)));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> invoices.delete(stationSession(viewer), onAccount));
        assertRefused(
                FinanceRefusal.INVOICE_NOT_HERE,
                () -> invoices.requireReadable(
                        stationSession(member), onAccount.invoice().id()));
        assertRefused(
                FinanceRefusal.INVOICE_NOT_HERE,
                () -> invoices.requireReadable(
                        stationSession(manager, StationPermission.FINANCE_MANAGER),
                        onAccount.invoice().id()));
        assertRefused(FinanceRefusal.INVOICE_NOT_YOURS, () -> upload(stationSession(member)));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> invoices.update(
                        stationSession(manager, StationPermission.FINANCE_MANAGER),
                        upload(stationSession(manager, StationPermission.FINANCE_MANAGER)),
                        draft(account.id(), gear.id(), 1L)));
        assertFalse(ids(stationSession(member)).contains(onAccount.invoice().id()));
    }

    /** Amount, VAT, category direction and dates are checked. */
    @Test
    void anInvoiceIsChecked() {
        var inbox = upload(stationSession(keeper));
        var keeperSession = stationSession(keeper);

        assertRefused(
                FinanceRefusal.INVOICE_CATEGORY_DIRECTION,
                () -> invoices.update(keeperSession, inbox, draft(account.id(), dues.id(), 1L)));
        assertRefused(
                FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH,
                () -> invoices.update(keeperSession, inbox, draft(account.id(), gear.id(), 100_000_000_000L)));
        assertRefused(
                FinanceRefusal.INVOICE_VAT_INVALID,
                () -> invoices.update(
                        keeperSession,
                        inbox,
                        new InvoiceDraft(
                                InvoiceDirection.INCOMING,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                100L,
                                190,
                                200L,
                                null)));
        assertRefused(
                FinanceRefusal.INVOICE_VAT_INVALID,
                () -> invoices.update(
                        keeperSession,
                        inbox,
                        new InvoiceDraft(
                                InvoiceDirection.INCOMING,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                100L,
                                1001,
                                null,
                                null)));
        assertRefused(
                FinanceRefusal.BOOKING_DATE_OUT_OF_RANGE,
                () -> invoices.update(
                        keeperSession,
                        inbox,
                        new InvoiceDraft(
                                InvoiceDirection.INCOMING,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                LocalDate.of(3000, 1, 1),
                                null,
                                null,
                                null,
                                null,
                                null)));
        assertRefused(
                FinanceRefusal.FINANCE_TEXT_TOO_LONG,
                () -> invoices.update(
                        keeperSession,
                        inbox,
                        new InvoiceDraft(
                                InvoiceDirection.INCOMING,
                                null,
                                null,
                                null,
                                null,
                                null,
                                "x".repeat(101),
                                null,
                                null,
                                null,
                                null,
                                null,
                                null)));
        var outgoing = invoices.update(
                keeperSession,
                inbox,
                new InvoiceDraft(
                        InvoiceDirection.OUTGOING,
                        account.id(),
                        dues.id(),
                        null,
                        member.id(),
                        null,
                        "R-1",
                        LocalDate.of(2026, 3, 1),
                        LocalDate.of(2026, 3, 31),
                        2_500L,
                        0,
                        0L,
                        "Beitrag"));
        assertEquals(InvoiceDirection.OUTGOING, outgoing.invoice().direction());
        assertFalse(outgoing.invoice().counterpartyName().isBlank());
    }

    /** An invoice is kept out of every document list and every document route. */
    @Test
    void anInvoiceStaysOutOfTheDocuments() {
        var inbox = upload(stationSession(keeper));
        int documentId = inbox.invoice().documentId();

        var everything = new DocumentFilter(List.of(), null, true, false, false, false);
        assertFalse(memberDocumentRepo
                .idsByStation(station.id(), everything, "simple")
                .contains(documentId));
        assertTrue(memberDocumentRepo.findByStation(station.id(), everything, "simple", 100, 0).stream()
                .noneMatch(found -> found.id() == documentId));
        assertEquals(
                memberDocumentRepo
                        .idsByStation(station.id(), everything, "simple")
                        .size(),
                memberDocumentRepo.countByStation(station.id(), everything, "simple"));
        assertTrue(memberDocumentRepo.findByMember(station.id(), member.id(), true).stream()
                .noneMatch(found -> found.id() == documentId));
        var document = memberDocumentRepo.findById(documentId).orElseThrow();
        assertTrue(document.invoice());
        assertRefused(
                DocumentRefusal.DOCUMENT_NOT_YOURS_TO_CHANGE,
                () -> documents.remove(station.id(), List.of(document), DocumentDoor.STATION));
    }

    /** A paid invoice is part of the books: it is neither changed nor removed. */
    @Test
    void aPaidInvoiceIsKept() {
        var open = invoices.approve(
                stationSession(keeper),
                invoices.update(
                        stationSession(keeper), upload(stationSession(keeper)), draft(account.id(), gear.id(), 900L)));
        payments.pay(stationSession(keeper), open, LocalDate.of(2026, 2, 1), null);
        var paid =
                invoices.requireReadable(stationSession(keeper), open.invoice().id());

        assertRefused(
                FinanceRefusal.INVOICE_STATE_LOCKED,
                () -> invoices.update(stationSession(keeper), paid, draft(account.id(), gear.id(), 1L)));
        assertRefused(FinanceRefusal.INVOICE_RETAINED, () -> invoices.delete(stationSession(keeper), paid));
        assertRefused(
                FinanceRefusal.INVOICE_STATE_LOCKED, () -> invoices.setCancelled(stationSession(keeper), paid, true));
        assertRefused(
                FinanceRefusal.INVOICE_STATE_LOCKED,
                () -> invoices.update(stationSession(keeper), open, draft(account.id(), gear.id(), 1L)));
    }

    /**
     * An archived account or category takes no invoice newly; a missing direction, an amount of zero and an
     * account the caller keeps no books of are refused.
     */
    @Test
    void wrongPlacesAreRefused() {
        var keeperSession = stationSession(keeper);
        var holder = setup.createHolder(station.id(), new HolderDraft("Alt", null, null, null, null, null, null, null));
        var archived = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Alt", AccountKind.CASH, null, null, null, false),
                        only(keeper),
                        RestrictionAudience.empty())
                .account();
        setup.setArchived(archived.id(), true);
        var elsewhere = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Fremd", AccountKind.CASH, null, null, null, false),
                        only(manager),
                        only(keeper))
                .account();
        var oldCategory =
                categories.create(station.id(), new CategoryDraft(null, "Alte Kategorie", CategoryDirection.EXPENSE));
        categories.setArchived(oldCategory.id(), true);
        var inbox = upload(keeperSession);

        assertRefused(
                FinanceRefusal.ACCOUNT_ARCHIVED,
                () -> invoices.update(keeperSession, inbox, draft(archived.id(), gear.id(), 1L)));
        assertRefused(
                FinanceRefusal.BOOKING_CATEGORY_ARCHIVED,
                () -> invoices.update(keeperSession, inbox, draft(account.id(), oldCategory.id(), 1L)));
        assertRefused(
                FinanceRefusal.INVOICE_DIRECTION_INVALID,
                () -> invoices.update(
                        keeperSession,
                        inbox,
                        new InvoiceDraft(
                                null, null, null, null, null, null, null, null, null, null, null, null, null)));
        assertRefused(
                FinanceRefusal.INVOICE_AMOUNT_NOT_POSITIVE,
                () -> invoices.update(keeperSession, inbox, draft(account.id(), gear.id(), 0L)));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> invoices.update(keeperSession, inbox, draft(elsewhere.id(), gear.id(), 1L)));
    }

    /**
     * Paying books the amount as spending on the invoice's account, stamps a copy of a PDF and locks the booking
     * to the invoice; undoing removes both and opens the invoice again.
     */
    @Test
    void anInvoiceIsPaidAndThePaymentUndone() throws Exception {
        var keeperSession = stationSession(keeper);
        var uploaded = invoices.upload(
                keeperSession,
                TestUploads.of("echt.pdf", "application/pdf", realPdf()),
                null,
                InvoiceDirection.INCOMING);
        var open = invoices.approve(
                keeperSession, invoices.update(keeperSession, uploaded, draft(account.id(), gear.id(), 4_200L)));

        var booking = payments.pay(keeperSession, open, LocalDate.of(2026, 4, 2), null);

        assertEquals(-4_200, booking.amountCents());
        assertEquals("4711", booking.purpose());
        var paid = invoices.requireReadable(keeperSession, open.invoice().id());
        assertEquals(InvoiceStatus.PAID, paid.invoice().status());
        assertEquals(booking.id(), paid.invoice().bookingId());
        assertTrue(paid.invoice().paidCopy());
        assertFalse(Arrays.equals(realPdf(), payments.file(paid, false).orElseThrow()));
        assertTrue(payments.file(paid, true).orElseThrow().length > 0);
        assertRefused(
                FinanceRefusal.BOOKING_PAYS_INVOICE,
                () -> bookingService.delete(keeperSession, bookingGuards.requireBooking(keeperSession, booking.id())));
        assertRefused(
                FinanceRefusal.INVOICE_NOT_PAYABLE,
                () -> payments.pay(keeperSession, paid, LocalDate.of(2026, 4, 2), null));
        assertRefused(FinanceRefusal.INVOICE_RETAINED, () -> invoices.delete(keeperSession, paid));

        payments.undo(keeperSession, paid);

        var reopened = invoices.requireReadable(keeperSession, open.invoice().id());
        assertEquals(InvoiceStatus.OPEN, reopened.invoice().status());
        assertFalse(reopened.invoice().paidCopy());
        assertTrue(bookingRepo.findById(booking.id()).isEmpty());
        assertRefused(FinanceRefusal.INVOICE_NOT_PAYABLE, () -> payments.undo(keeperSession, reopened));
    }

    /** An outgoing invoice is paid as income; a closed year keeps its payment; viewers pay nothing. */
    @Test
    void paymentsFollowDirectionAndYears() {
        var keeperSession = stationSession(keeper);
        var outgoing = invoices.update(
                keeperSession,
                upload(keeperSession),
                new InvoiceDraft(
                        InvoiceDirection.OUTGOING,
                        account.id(),
                        dues.id(),
                        null,
                        null,
                        "Mitglied",
                        "R-7",
                        null,
                        null,
                        1_500L,
                        null,
                        null,
                        null));
        var open = invoices.approve(keeperSession, outgoing);
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU,
                () -> payments.pay(stationSession(viewer), open, LocalDate.of(2025, 5, 1), null));

        var booking = payments.pay(keeperSession, open, LocalDate.of(2025, 5, 1), "Beitrag");

        assertEquals(1_500, booking.amountCents());
        assertFalse(invoices.requireReadable(keeperSession, open.invoice().id())
                .invoice()
                .paidCopy());
        bookingRepo.close(account.id(), 2025, keeper.id());
        var paid = invoices.requireReadable(keeperSession, open.invoice().id());
        assertRefused(FinanceRefusal.YEAR_CLOSED, () -> payments.undo(keeperSession, paid));
    }

    /** Removing a paid invoice's document after its years removes the stamped copy with it. */
    @Test
    void theStampedCopyGoesWithTheDocument() throws Exception {
        var keeperSession = stationSession(keeper);
        var uploaded = invoices.upload(
                keeperSession,
                TestUploads.of("weg.pdf", "application/pdf", realPdf()),
                null,
                InvoiceDirection.INCOMING);
        var open = invoices.approve(
                keeperSession, invoices.update(keeperSession, uploaded, draft(account.id(), gear.id(), 77L)));
        payments.pay(keeperSession, open, LocalDate.of(2026, 3, 3), null);
        var paid = invoices.requireReadable(keeperSession, open.invoice().id());
        var document = memberDocumentRepo.findById(paid.invoice().documentId()).orElseThrow();
        assertTrue(documents.readPaidCopy(document).isPresent());

        documents.delete(document);

        assertTrue(documents.readPaidCopy(document).isEmpty());
    }

    /** A payment books the invoice as it was read: one changed in between is not marked paid. */
    @Test
    void aChangedInvoiceIsNotMarkedPaid() {
        var keeperSession = stationSession(keeper);
        var open = invoices.approve(
                keeperSession,
                invoices.update(keeperSession, upload(keeperSession), draft(account.id(), gear.id(), 300L)));
        invoices.update(keeperSession, open, draft(account.id(), gear.id(), 400L));

        assertRefused(
                FinanceRefusal.INVOICE_NOT_PAYABLE,
                () -> payments.pay(keeperSession, open, LocalDate.of(2026, 3, 3), null));
        assertEquals(
                InvoiceStatus.OPEN,
                invoices.requireReadable(keeperSession, open.invoice().id())
                        .invoice()
                        .status());
    }

    /** The booking of a paid invoice is not changed directly; a viewer does not undo the payment. */
    @Test
    void thePaymentStaysWithTheInvoice() {
        var keeperSession = stationSession(keeper);
        var open = invoices.approve(
                keeperSession,
                invoices.update(keeperSession, upload(keeperSession), draft(account.id(), gear.id(), 55L)));
        var booking = payments.pay(keeperSession, open, LocalDate.of(2026, 3, 4), null);
        var paid = invoices.requireReadable(keeperSession, open.invoice().id());

        assertRefused(
                FinanceRefusal.BOOKING_PAYS_INVOICE,
                () -> bookingService.update(
                        keeperSession,
                        bookingGuards.requireBooking(keeperSession, booking.id()),
                        new BookingDraft(LocalDate.of(2026, 3, 4), -55, gear.id(), null, null, null, null)));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> payments.undo(stationSession(viewer), paid));
        assertEquals("2026/27", FinanceInvoicePaymentService.yearLabel(7, 2026));
        assertEquals("2026", FinanceInvoicePaymentService.yearLabel(1, 2026));
    }

    /** A paid invoice is kept until ten years after the end of the financial year it was paid in. */
    @Test
    void aPaidInvoiceIsKeptTenYears() {
        var keeperSession = stationSession(keeper);
        var open = invoices.approve(
                keeperSession,
                invoices.update(keeperSession, upload(keeperSession), draft(account.id(), gear.id(), 10L)));
        payments.pay(keeperSession, open, LocalDate.of(2026, 6, 1), null);
        var paid = invoices.requireReadable(keeperSession, open.invoice().id()).invoice();

        assertTrue(invoices.retainedOn(paid, LocalDate.of(2036, 12, 31)));
        assertFalse(invoices.retainedOn(paid, LocalDate.of(2037, 1, 1)));
    }

    private static byte[] realPdf() throws IOException {
        try (var document = new PDDocument()) {
            document.addPage(new PDPage());
            var out = new ByteArrayOutputStream();
            document.save(out);
            return out.toByteArray();
        }
    }

    /**
     * A Factur-X invoice arrives prefilled from its embedded data and shows what was read. An IBAN the address book
     * knows picks that entry. What a person enters afterwards stays, whatever is read again.
     */
    @Test
    void anEInvoiceArrivesPrefilledAndKeepsWhatAPersonEnters() {
        var supplier = new FinanceAddressBookRepository()
                .create(
                        station.id(),
                        new CounterpartyDraft("Müller Lieferant", InvoiceSamples.IBAN, null, null, null, null));
        var keeperSession = stationSession(keeper);
        var arrived = invoices.upload(
                keeperSession,
                TestUploads.of(
                        "rechnung.pdf",
                        "application/pdf",
                        InvoiceSamples.facturX(InvoiceSamples.crossIndustry("EUR", "19"))),
                null,
                InvoiceDirection.INCOMING);

        var invoice = arrived.invoice();
        assertEquals("RE-2026-0815", invoice.invoiceNumber());
        assertEquals(LocalDate.of(2026, 11, 15), invoice.invoiceDate());
        assertEquals(LocalDate.of(2026, 12, 15), invoice.dueDate());
        assertEquals(11_900L, invoice.amountCents());
        assertEquals(1_900L, invoice.vatCents());
        assertEquals(190, invoice.vatRatePermille());
        assertEquals(supplier.id(), invoice.counterpartyId());
        assertEquals("Müller Lieferant", invoice.counterpartyName());
        assertEquals(ReadingSource.E_INVOICE, arrived.reading().source());
        assertEquals(InvoiceSamples.IBAN, arrived.reading().iban());

        var typed = invoices.update(keeperSession, arrived, draft(null, null, 5_000L));
        invoiceRepo.prefill(invoice.id(), arrived.reading(), null, "Jemand anderes");
        var kept = invoices.requireReadable(keeperSession, invoice.id()).invoice();
        assertEquals(5_000L, kept.amountCents());
        assertEquals("4711", kept.invoiceNumber());
        assertEquals(typed.invoice().counterpartyName(), kept.counterpartyName());

        var plain = upload(keeperSession);
        assertNull(plain.reading());
        assertEquals("", plain.invoice().invoiceNumber());
    }

    /**
     * An IBAN picks an address book entry only where exactly one entry in use at the station carries it: an entry
     * of another station, two entries, or an archived one pick nothing, and the name read is put in instead.
     */
    @Test
    void anIbanPicksOnlyTheOneEntryOfTheStationInUse() {
        var book = new FinanceAddressBookRepository();
        var keeperSession = stationSession(keeper);
        var elsewhere = stationRepo.create("Finance Invoice Elsewhere");
        try {
            book.create(
                    elsewhere.id(),
                    new CounterpartyDraft("Fremder Eintrag", OTHER_STATION_IBAN, null, null, null, null));
            book.create(station.id(), new CounterpartyDraft("Erster", TWICE_IBAN, null, null, null, null));
            book.create(station.id(), new CounterpartyDraft("Zweiter", TWICE_IBAN, null, null, null, null));
            var archived =
                    book.create(station.id(), new CounterpartyDraft("Alt", ARCHIVED_IBAN, null, null, null, null));
            book.setArchived(archived.id(), true);

            for (String iban : List.of(OTHER_STATION_IBAN, TWICE_IBAN, ARCHIVED_IBAN)) {
                var invoice = eInvoiceWith(keeperSession, iban).invoice();
                assertNull(invoice.counterpartyId(), iban);
                assertEquals("Feuerwehrbedarf Müller GmbH", invoice.counterpartyName(), iban);
            }
        } finally {
            stationRepo.delete(elsewhere.id());
        }
    }

    private static InvoiceView eInvoiceWith(StationSession session, String iban) {
        String xml = InvoiceSamples.crossIndustry("EUR", "19").replace(InvoiceSamples.IBAN, iban);
        return invoices.upload(
                session,
                TestUploads.of("rechnung.pdf", "application/pdf", InvoiceSamples.facturX(xml)),
                null,
                InvoiceDirection.INCOMING);
    }

    private static InvoiceView upload(StationSession session) {
        return invoices.upload(
                session, TestUploads.of("rechnung.pdf", "application/pdf", PDF), null, InvoiceDirection.INCOMING);
    }

    private static InvoiceDraft draft(Integer accountId, Integer categoryId, Long amount) {
        return new InvoiceDraft(
                InvoiceDirection.INCOMING,
                accountId,
                categoryId,
                null,
                null,
                "Lieferant",
                "4711",
                null,
                null,
                amount,
                null,
                null,
                null);
    }

    private static List<Integer> ids(StationSession session) {
        return invoices.invoices(session).stream()
                .map(view -> view.invoice().id())
                .toList();
    }

    private static RestrictionAudience only(StationMember who) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(who.id()), RestrictionMode.AND);
    }
}
