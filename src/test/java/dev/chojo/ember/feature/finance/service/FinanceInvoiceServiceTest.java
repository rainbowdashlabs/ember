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
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.documents.entity.DocumentFilter;
import dev.chojo.ember.feature.documents.service.DocumentDoor;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Invoices: the inbox, checking, cancelling, removing, who reads which, and staying out of the documents. */
class FinanceInvoiceServiceTest extends RepositoryTestBase {
    private static final byte[] PDF = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final FinanceInvoiceRepository invoiceRepo = new FinanceInvoiceRepository();
    private static FinanceInvoiceService invoices;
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
                newDocumentIntake());
        setup = new FinanceSetupService(new FinanceHolderRepository(), accounts, bookings, restrictionService);
        categories = new FinanceCategoryService(
                categoryRepo, new FinanceBudgetRepository(), bookings, invoiceRepo, stationRepo);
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
        assertArrayEquals(PDF, invoices.file(inbox).orElseThrow());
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
        assertRefused(FinanceRefusal.CATEGORY_USED_BY_INVOICES, () -> categories.delete(gear));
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
        invoiceRepo.setStatus(open.invoice().id(), InvoiceStatus.OPEN, InvoiceStatus.PAID);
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
