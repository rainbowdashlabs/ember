/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEvent;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.FinanceInvoiceApproved;
import dev.chojo.ember.event.events.FinanceInvoicePaid;
import dev.chojo.ember.event.events.ReimbursementRejected;
import dev.chojo.ember.event.events.ReimbursementSubmitted;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.ReimbursementOutcome;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Reimbursements: filed with a receipt kept as an incoming invoice, changed and withdrawn by the member, approved,
 * paid and rejected by the bookkeepers, read by nobody else, and their status following the receipt.
 */
class FinanceReimbursementServiceTest extends RepositoryTestBase {
    private static final byte[] PDF = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
    private static final List<DomainEvent> published = new ArrayList<>();
    private static final FinanceInvoiceRepository invoiceRepo = new FinanceInvoiceRepository();
    private static ReimbursementClosing closing;
    private static FinanceReimbursementService reimbursements;
    private static FinanceReimbursementGuards reimbursementGuards;
    private static FinanceInvoiceService invoices;
    private static FinanceInvoiceGuards invoiceGuards;
    private static FinanceInvoicePaymentService payments;
    private static FinanceSetupService setup;
    private static FinanceCategoryService categories;

    private static Station station;
    private static Station elsewhere;
    private static final List<Account> people = new ArrayList<>();
    private static StationMember keeper;
    private static StationMember second;
    private static StationMember member;
    private static StationMember other;
    private static StationMember viewer;
    private static StationMember stranger;
    private static FinanceAccount account;
    private static FinanceAccount shared;
    private static FinanceAccount loose;
    private static FinanceAccount foreign;
    private static FinanceCategory gear;
    private static FinanceCategory dues;

    @BeforeAll
    static void setup() {
        var eventBus = new DomainEventBus(Set.of(
                recorder(ReimbursementSubmitted.class),
                recorder(ReimbursementRejected.class),
                recorder(FinanceInvoiceApproved.class),
                recorder(FinanceInvoicePaid.class)));
        var accounts = new FinanceAccountRepository();
        var bookings = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var reimbursementRepo = new FinanceReimbursementRepository();
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        var handlers = new ReimbursementHandlers(accounts, restrictionService);
        var payees = new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver);
        var documents = newDocumentService();
        var intake = newDocumentIntake();
        var inbox = new InvoiceInbox(
                invoiceRepo,
                accounts,
                categoryRepo,
                documents,
                new InvoiceFileReader(),
                new FinanceAddressBookRepository());
        invoices = new FinanceInvoiceService(
                invoiceRepo,
                categoryRepo,
                access,
                payees,
                memberDocumentRepo,
                documents,
                intake,
                stationRepo,
                inbox,
                reimbursementRepo,
                handlers,
                eventBus,
                financeChanges());
        invoiceGuards = new FinanceInvoiceGuards(invoices, financeAccess());
        var bookingService = new FinanceBookingService(
                bookings,
                accounts,
                categoryRepo,
                invoiceRepo,
                new FinanceDuesRepository(),
                access,
                payees,
                new FinanceFundRepository(),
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
                reimbursementRepo,
                eventBus,
                claimService(bookingService));
        closing = new ReimbursementClosing(reimbursementRepo, invoiceRepo, memberDocumentRepo, documents);
        reimbursements = new FinanceReimbursementService(
                reimbursementRepo,
                invoiceRepo,
                payments,
                access,
                categoryRepo,
                payees,
                closing,
                intake,
                inbox,
                handlers,
                eventBus,
                financeChanges());
        reimbursementGuards = new FinanceReimbursementGuards(reimbursements, new FinanceReimbursementRepository());
        setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                accounts,
                bookings,
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookings,
                invoiceRepo,
                new FinanceDuesRepository(),
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        station = stationRepo.create("Finance Reimbursement Station");
        elsewhere = stationRepo.create("Finance Reimbursement Elsewhere");
        keeper = person(station, "keeper", "Rita");
        second = person(station, "second", "Sven");
        member = person(station, "member", "Rolf");
        other = person(station, "other", "Rosa");
        viewer = person(station, "viewer", "Vera");
        stranger = person(elsewhere, "stranger", "Sina");
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        account = account(station.id(), holder.id(), "Kasse", false, audience(keeper, second), audience(viewer));
        shared = account(
                station.id(), holder.id(), "Offen", true, audience(keeper, second), RestrictionAudience.empty());
        loose = account(
                station.id(), holder.id(), "Lose", true, RestrictionAudience.empty(), RestrictionAudience.empty());
        var foreignHolder = setup.createHolder(
                elsewhere.id(),
                new HolderDraft("Anderer", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        foreign = account(
                elsewhere.id(),
                foreignHolder.id(),
                "Fremd",
                true,
                RestrictionAudience.empty(),
                RestrictionAudience.empty());
        gear = categories.create(station.id(), new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
        dues = categories.create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
        people.forEach(person -> accountRepo.delete(person.id()));
    }

    @BeforeEach
    void forgetEvents() {
        published.clear();
    }

    /** The receipt becomes an incoming invoice with the member as payee, read by the member and the bookkeepers only. */
    @Test
    void aReimbursementKeepsItsReceiptAsAnInvoice() {
        var filed = file(shared.id());

        assertEquals(ReimbursementStatus.SUBMITTED, filed.status());
        var invoice = invoiceRepo.findById(filed.invoiceId()).orElseThrow();
        assertEquals(InvoiceDirection.INCOMING, invoice.direction());
        assertEquals(member.id(), invoice.memberId());
        assertEquals(4590L, invoice.amountCents());
        assertEquals(shared.id(), invoice.accountId());
        assertArrayEquals(PDF, reimbursements.receipt(filed).orElseThrow().data());
        assertEquals(
                filed.id(),
                reimbursementGuards
                        .requireReimbursement(session(keeper), filed.id())
                        .id());
        assertTrue(reimbursements.handled(session(keeper)).stream().anyMatch(found -> found.id() == filed.id()));
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                () -> reimbursementGuards.requireReimbursement(session(other), filed.id()));
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                () -> reimbursementGuards.requireReimbursement(session(stranger), filed.id()));
        assertTrue(published.stream()
                .anyMatch(event -> event instanceof ReimbursementSubmitted submitted
                        && submitted.reimbursementId() == filed.id()
                        && Integer.valueOf(shared.id()).equals(submitted.accountId())));
    }

    /** A reimbursement needs a text and an amount within bounds, and suggests only an account the member reads. */
    @Test
    void submittingChecksWhatIsAskedFor() {
        assertRefused(FinanceRefusal.REIMBURSEMENT_DESCRIPTION_MISSING, () -> file(" ", 4590, null));
        assertRefused(FinanceRefusal.INVOICE_AMOUNT_NOT_POSITIVE, () -> file("Stiefel", 0, null));
        assertRefused(FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH, () -> file("Stiefel", 100_000_000_000L, null));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_HERE, () -> file(foreign.id()));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_HERE, () -> file(account.id()));
    }

    /**
     * A viewer of the receipt's account and a member of an open account read neither the reimbursement nor its
     * receipt invoice; the bookkeepers read both.
     */
    @Test
    void onlyThoseWhoHandleItReadIt() {
        var onAccount = fileAs(keeper, account.id());
        var onShared = file(shared.id());

        for (var reader : List.of(viewer, other)) {
            var filed = reader == viewer ? onAccount : onShared;
            assertRefused(
                    FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                    () -> reimbursementGuards.requireReimbursement(session(reader), filed.id()));
            assertFalse(reimbursements.handled(session(reader)).stream().anyMatch(found -> found.id() == filed.id()));
            assertFalse(invoices.invoices(session(reader)).stream()
                    .anyMatch(view -> view.invoice().id() == filed.invoiceId()));
            assertRefused(
                    FinanceRefusal.INVOICE_NOT_HERE,
                    () -> invoiceGuards.requireInvoice(session(reader), filed.invoiceId()));
        }
        assertEquals(
                onAccount.invoiceId(),
                invoiceGuards
                        .requireInvoice(session(second), onAccount.invoiceId())
                        .invoice()
                        .id());
        assertTrue(invoices.invoices(session(second)).stream()
                .anyMatch(view -> view.invoice().id() == onShared.invoiceId()));
    }

    /** On an account nobody keeps the books of, whoever sorts the inbox handles the reimbursement. */
    @Test
    void anAccountWithoutBookkeepersFallsBackToTheSorters() {
        var filed = file(loose.id());

        assertEquals(
                filed.id(),
                reimbursementGuards
                        .requireReimbursement(session(keeper), filed.id())
                        .id());
        assertTrue(reimbursements.handled(session(keeper)).stream().anyMatch(found -> found.id() == filed.id()));
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_HERE,
                () -> reimbursementGuards.requireReimbursement(session(other), filed.id()));
        reimbursements.reject(session(keeper), filed, "Falsches Konto");
        assertEquals(
                ReimbursementStatus.REJECTED,
                reimbursementGuards
                        .requireReimbursement(session(member), filed.id())
                        .status());
    }

    /**
     * On an account only the member who asked keeps the books of, the inbox sorters take the reimbursement over,
     * and read its receipt although they do not read the account.
     */
    @Test
    void anAccountKeptOnlyByTheMemberFallsBackToTheSorters() {
        var solo =
                account(station.id(), account.holderId(), "Solo", false, audience(member), RestrictionAudience.empty());
        var filed = file(solo.id());

        assertTrue(reimbursements.handled(session(keeper)).stream().anyMatch(found -> found.id() == filed.id()));
        assertEquals(
                filed.invoiceId(),
                invoiceGuards
                        .requireInvoice(session(keeper), filed.invoiceId())
                        .invoice()
                        .id());
        assertTrue(invoices.invoices(session(keeper)).stream()
                .anyMatch(view -> view.invoice().id() == filed.invoiceId()));
        assertRefused(
                FinanceRefusal.INVOICE_NOT_HERE, () -> invoiceGuards.requireInvoice(session(other), filed.invoiceId()));
        reimbursements.reject(session(keeper), filed, "Bitte anderes Konto");
    }

    /** The member changes a submitted reimbursement and its receipt with it, and withdraws it; the receipt goes. */
    @Test
    void theMemberChangesAndWithdrawsWhileSubmitted() {
        var filed = file(null);
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_NOT_YOURS,
                () -> reimbursements.update(session(keeper), filed, "Andere", 100, null));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> reimbursements.update(session(member), filed, "Andere", 100, account.id()));

        var changed = reimbursements.update(session(member), filed, "Handschuhe", 1250, shared.id());
        assertEquals("Handschuhe", changed.description());
        assertEquals(1250, changed.amountCents());
        assertEquals(shared.id(), receipt(filed).accountId());

        int documentId = receipt(filed).documentId();
        reimbursements.withdraw(session(member), changed);
        var withdrawn = reimbursementGuards.requireReimbursement(session(member), filed.id());
        assertEquals(ReimbursementStatus.WITHDRAWN, withdrawn.status());
        assertNull(withdrawn.invoiceId());
        assertTrue(memberDocumentRepo.findById(documentId).isEmpty());
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED, () -> reimbursements.withdraw(session(member), withdrawn));
    }

    /** An account somebody sorting the inbox chose stays when the member changes their suggestion. */
    @Test
    void theMembersEditKeepsTheAccountASorterChose() {
        var filed = file(shared.id());
        var sorted = receipt(filed);
        invoiceRepo
                .update(
                        sorted.id(),
                        InvoiceStatus.INBOX,
                        draftOf(sorted, account.id(), null),
                        sorted.counterpartyName())
                .orElseThrow();

        reimbursements.update(session(member), filed, "Stiefel", 4590, loose.id());
        assertEquals(account.id(), receipt(filed).accountId());

        var unsorted = file(shared.id());
        reimbursements.update(session(member), unsorted, "Stiefel", 4590, loose.id());
        assertEquals(loose.id(), receipt(unsorted).accountId());
    }

    /**
     * Approving puts the receipt on an account and opens it; paying pays the receipt; undoing that payment brings
     * the reimbursement back to approved, and rejecting then keeps the reason and lets the receipt go.
     */
    @Test
    void aReimbursementIsApprovedPaidAndRejected() {
        var filed = file(null);
        assertRefused(
                FinanceRefusal.INVOICE_CATEGORY_DIRECTION,
                () -> reimbursements.approve(session(keeper), filed, account.id(), dues.id(), 4590));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> reimbursements.approve(session(other), filed, account.id(), gear.id(), 4590));

        var approved = reimbursements.approve(session(keeper), filed, account.id(), gear.id(), 4590);
        assertEquals(ReimbursementStatus.APPROVED, approved.status());
        assertEquals(InvoiceStatus.OPEN, receipt(filed).status());
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> reimbursements.update(session(member), approved, "Mehr", 9999, null));
        assertTrue(published.stream().anyMatch(event -> event instanceof FinanceInvoiceApproved));

        var booking = reimbursements.pay(session(keeper), approved, LocalDate.now(), null, null);
        assertEquals(-4590, booking.amountCents());
        assertEquals("Stiefel", booking.purpose());
        var paid = reimbursementGuards.requireReimbursement(session(member), filed.id());
        assertEquals(ReimbursementStatus.PAID, paid.status());
        assertTrue(published.stream().anyMatch(event -> event instanceof FinanceInvoicePaid));

        var receipt = invoiceRepo.findView(station.id(), filed.invoiceId()).orElseThrow();
        assertRefused(FinanceRefusal.INVOICE_IS_RECEIPT, () -> invoices.delete(financeActor(session(keeper)), receipt));
        payments.undo(session(keeper), receipt, receipt.invoice().bookingId());
        var approvedAgain = reimbursementGuards.requireReimbursement(session(member), filed.id());
        assertEquals(ReimbursementStatus.APPROVED, approvedAgain.status());

        var part = reimbursements.pay(session(keeper), approvedAgain, LocalDate.now(), 1000L, null);
        var partly = reimbursementGuards.requireReimbursement(session(member), filed.id());
        assertEquals(ReimbursementStatus.APPROVED, partly.status());
        assertEquals(1000L, partly.paidCents());
        assertRefused(
                FinanceRefusal.CLAIM_HAS_PAYMENTS, () -> reimbursements.reject(session(keeper), partly, "Doppelt"));
        assertRefused(
                FinanceRefusal.CLAIM_HAS_PAYMENTS,
                () -> closing.close(
                        partly, ReimbursementOutcome.WITHDRAWN, "", Set.of(InvoiceStatus.INBOX, InvoiceStatus.OPEN)));
        payments.undo(
                session(keeper),
                invoiceRepo.findView(station.id(), filed.invoiceId()).orElseThrow(),
                part.id());
        var open = invoiceRepo.findView(station.id(), filed.invoiceId()).orElseThrow();
        assertRefused(
                FinanceRefusal.INVOICE_IS_RECEIPT,
                () -> invoices.setCancelled(financeActor(session(keeper)), open, true));

        assertRefused(
                FinanceRefusal.REJECT_REASON_MISSING, () -> reimbursements.reject(session(keeper), approvedAgain, " "));
        reimbursements.reject(session(keeper), approvedAgain, "Doppelt eingereicht");
        var rejected = reimbursementGuards.requireReimbursement(session(member), filed.id());
        assertEquals(ReimbursementStatus.REJECTED, rejected.status());
        assertEquals("Doppelt eingereicht", rejected.rejectReason());
        assertNull(rejected.invoiceId());
        assertTrue(published.stream().anyMatch(event -> event instanceof ReimbursementRejected));
    }

    /** Approving refuses an archived account or category, even one the receipt is already on. */
    @Test
    void approvingRefusesWhatIsArchived() {
        var filed = file(shared.id());
        var closed =
                account(station.id(), shared.holderId(), "Alt", false, audience(keeper), RestrictionAudience.empty());
        var old = categories.create(station.id(), new CategoryDraft(null, "Alt", CategoryDirection.EXPENSE));
        setup.setArchived(closed.id(), true, SYSTEM_ACTOR);
        categories.setArchived(old.id(), true);
        setup.setArchived(shared.id(), true, SYSTEM_ACTOR);
        try {
            assertRefused(
                    FinanceRefusal.ACCOUNT_ARCHIVED,
                    () -> reimbursements.approve(session(keeper), filed, closed.id(), gear.id(), 4590));
            assertRefused(
                    FinanceRefusal.ACCOUNT_ARCHIVED,
                    () -> reimbursements.approve(session(keeper), filed, shared.id(), gear.id(), 4590));
            assertRefused(
                    FinanceRefusal.BOOKING_CATEGORY_ARCHIVED,
                    () -> reimbursements.approve(session(keeper), filed, account.id(), old.id(), 4590));
        } finally {
            setup.setArchived(shared.id(), false, SYSTEM_ACTOR);
        }
    }

    /** Approval is refused when the member changed the amount after the bookkeeper looked at it. */
    @Test
    void approvingRefusesAnAmountThatChanged() {
        var filed = file(null);
        reimbursements.update(session(member), filed, "Stiefel", 5000, null);

        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> reimbursements.approve(session(keeper), filed, account.id(), gear.id(), 4590));
        assertEquals(InvoiceStatus.INBOX, receipt(filed).status());
        reimbursements.approve(session(keeper), filed, account.id(), gear.id(), 5000);
    }

    /** A withdrawal read before the approval, or a rejection read before the payment, is refused and keeps the receipt. */
    @Test
    void closingRefusesAReceiptThatMovedOn() {
        var filed = file(null);
        reimbursements.approve(session(keeper), filed, account.id(), gear.id(), 4590);
        assertRefused(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED, () -> reimbursements.withdraw(session(member), filed));
        assertEquals(InvoiceStatus.OPEN, receipt(filed).status());

        var approved = reimbursementGuards.requireReimbursement(session(keeper), filed.id());
        reimbursements.pay(session(second), approved, LocalDate.now(), null, null);
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_STATE_LOCKED,
                () -> reimbursements.reject(session(keeper), approved, "Doppelt"));
        assertEquals(InvoiceStatus.PAID, receipt(filed).status());
        assertEquals(
                ReimbursementStatus.PAID,
                reimbursementGuards
                        .requireReimbursement(session(member), filed.id())
                        .status());
    }

    /**
     * Nobody approves, pays or rejects their own reimbursement, neither on the reimbursements page nor on its
     * receipt invoice; another bookkeeper does.
     */
    @Test
    void aSecondPersonActsOnOnesOwnReimbursement() {
        var filed = fileAs(keeper, account.id());
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_OWN,
                () -> reimbursements.approve(session(keeper), filed, account.id(), gear.id(), 4590));
        assertRefused(FinanceRefusal.REIMBURSEMENT_OWN, () -> reimbursements.reject(session(keeper), filed, "Nein"));
        var complete = receipt(filed);
        invoiceRepo
                .update(
                        complete.id(),
                        InvoiceStatus.INBOX,
                        draftOf(complete, account.id(), gear.id()),
                        complete.counterpartyName())
                .orElseThrow();
        var inbox = invoiceRepo.findView(station.id(), filed.invoiceId()).orElseThrow();
        assertRefused(FinanceRefusal.REIMBURSEMENT_OWN, () -> invoices.approve(financeActor(session(keeper)), inbox));

        var approved = reimbursements.approve(session(second), filed, account.id(), gear.id(), 4590);
        var approvedReceipt =
                invoiceRepo.findView(station.id(), filed.invoiceId()).orElseThrow();
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_OWN,
                () -> invoices.update(
                        financeActor(session(keeper)),
                        approvedReceipt,
                        draftOf(approvedReceipt.invoice(), account.id(), gear.id())));
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_OWN,
                () -> reimbursements.pay(session(keeper), approved, LocalDate.now(), null, null));
        var open = invoiceRepo.findView(station.id(), filed.invoiceId()).orElseThrow();
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_OWN,
                () -> payments.pay(session(keeper), open, LocalDate.now(), null, null));

        payments.pay(session(second), open, LocalDate.now(), null, null);
        var paidReceipt = invoiceRepo.findView(station.id(), filed.invoiceId()).orElseThrow();
        assertRefused(
                FinanceRefusal.REIMBURSEMENT_OWN,
                () -> payments.undo(
                        session(keeper), paidReceipt, paidReceipt.invoice().bookingId()));
        assertEquals(
                filed.invoiceId(),
                invoiceGuards
                        .requireInvoice(session(keeper), filed.invoiceId())
                        .invoice()
                        .id());
        assertTrue(
                invoiceGuards.requireInvoice(session(keeper), filed.invoiceId()).ownReceipt());
        assertEquals(
                ReimbursementStatus.PAID,
                reimbursementGuards
                        .requireReimbursement(session(keeper), filed.id())
                        .status());
    }

    /** The overview counts the running reimbursements the caller handles, the ones filed first listed first. */
    @Test
    void theOverviewCountsOpenReimbursements() {
        var before = reimbursements.open(session(second));
        file(shared.id());
        file(shared.id());

        var open = reimbursements.open(session(second));
        assertEquals(before.count() + 2, open.count());
        assertEquals(before.totalCents() + 2 * 4590, open.totalCents());
        assertEquals(Math.min(5, open.count()), open.first().size());
        var filedAt = open.first().stream().map(FinanceReimbursement::createdAt).toList();
        assertEquals(filedAt.stream().sorted().toList(), filedAt);
        assertEquals(0, reimbursements.open(session(other)).count());
    }

    private static FinanceReimbursement file(Integer accountId) {
        return fileAs(member, accountId);
    }

    private static FinanceReimbursement fileAs(StationMember who, Integer accountId) {
        return reimbursements.submit(
                session(who), TestUploads.of("beleg.pdf", "application/pdf", PDF), "Stiefel", 4590, accountId);
    }

    private static FinanceReimbursement file(String description, long amountCents, Integer accountId) {
        return reimbursements.submit(
                session(member),
                TestUploads.of("beleg.pdf", "application/pdf", PDF),
                description,
                amountCents,
                accountId);
    }

    private static FinanceInvoice receipt(FinanceReimbursement reimbursement) {
        return invoiceRepo.findById(reimbursement.invoiceId()).orElseThrow();
    }

    private static InvoiceDraft draftOf(FinanceInvoice invoice, Integer accountId, Integer categoryId) {
        return new InvoiceDraft(
                invoice.direction(),
                accountId,
                categoryId,
                null,
                invoice.memberId(),
                null,
                invoice.invoiceNumber(),
                invoice.invoiceDate(),
                invoice.dueDate(),
                invoice.amountCents(),
                invoice.vatRatePermille(),
                invoice.vatCents(),
                invoice.note());
    }

    private static StationMember person(Station at, String key, String firstName) {
        var person = accountRepo.create("reimburse-" + key + "@test.com", firstName, "Test");
        people.add(person);
        return stationMemberRepo.create(at.id(), person.id());
    }

    private static FinanceAccount account(
            int stationId,
            int holderId,
            String name,
            boolean open,
            RestrictionAudience bookkeepers,
            RestrictionAudience viewers) {
        return setup.createAccount(
                        stationId,
                        new AccountDraft(holderId, name, AccountKind.CASH, null, null, null, open),
                        bookkeepers,
                        viewers,
                        SYSTEM_ACTOR)
                .account();
    }

    private static StationSession session(StationMember who) {
        return stationSession(who);
    }

    private static RestrictionAudience audience(StationMember... who) {
        return new RestrictionAudience(
                List.of(),
                List.of(),
                List.of(),
                List.of(who).stream().map(StationMember::id).toList(),
                RestrictionMode.AND);
    }

    private static <T extends DomainEvent> DomainEventHandler<T> recorder(Class<T> type) {
        return new DomainEventHandler<>() {
            @Override
            public Class<T> eventType() {
                return type;
            }

            @Override
            public void handle(T event) {
                published.add(event);
            }
        };
    }
}
