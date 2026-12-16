/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.finance.entity.ClaimView;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceParty;
import dev.chojo.ember.feature.finance.entity.FinancePartyBooking;
import dev.chojo.ember.feature.finance.entity.FundDraft;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The finance panel of a member or an address book entry shows claims and bookings by the reader's reach, tells
 * whether bank details are stored and whether the reader may open them, and reads no IBAN, so it opens during a
 * transfer freeze too. Only bookkeepers and sorters reach it, and only for parties of their own station.
 */
class FinancePartyServiceTest extends RepositoryTestBase {
    private static final LocalDate DUE = LocalDate.of(2027, 3, 31);
    private static final long AMOUNT = 4200L;
    private static final FinanceAddressBookRepository book = new FinanceAddressBookRepository();
    private static final FinanceReimbursementService reimbursements = mock(FinanceReimbursementService.class);
    private static final FinanceDocumentService documents = mock(FinanceDocumentService.class);

    private static FinancePartyService parties;
    private static FinancePartyGuards guards;
    private static FinanceBookingService bookings;

    private static Station station;
    private static Station elsewhere;
    private static Account[] accounts;
    private static StationMember keeper;
    private static StationMember otherKeeper;
    private static StationMember payer;
    private static StationMember plain;
    private static StationMember stranger;
    private static StationMember warden;
    private static FinanceAccount kept;
    private static FinanceAccount other;
    private static Counterparty supplier;
    private static Counterparty foreignSupplier;

    @BeforeAll
    static void setup() {
        var financeAccounts = new FinanceAccountRepository();
        var fundRepo = new FinanceFundRepository();
        var bookingRepo = new FinanceBookingRepository();
        var categoryRepo = new FinanceCategoryRepository();
        var holders = new FinanceHolderRepository();
        var duesRepo = new FinanceDuesRepository();
        var access =
                new FinanceAccessService(financeAccounts, fundRepo, restrictionService, new FinanceBudgetRepository());
        var payees = new PayeeNames(book, stationMemberRepo, memberNameResolver);
        bookings = new FinanceBookingService(
                bookingRepo,
                financeAccounts,
                categoryRepo,
                new FinanceInvoiceRepository(),
                duesRepo,
                access,
                payees,
                fundRepo,
                stationRepo);
        var dues = new FinanceDuesService(
                duesRepo,
                new FinanceInvoiceRepository(),
                access,
                financeAccounts,
                holders,
                categoryRepo,
                bookings,
                payees,
                restrictionService,
                privateTags,
                new PaymentCodeService(),
                new GuardianPolicy(stationMemberRepo),
                new DomainEventBus(Set.of()));
        parties = new FinancePartyService(
                access,
                new FinanceClaimRepository(),
                bookingRepo,
                documents,
                reimbursements,
                book,
                financeBankReads(),
                payees);
        guards = new FinancePartyGuards(access, book, stationMemberRepo);
        var setup = new FinanceSetupService(
                holders,
                financeAccounts,
                bookingRepo,
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        var categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookingRepo,
                new FinanceInvoiceRepository(),
                duesRepo,
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        station = stationRepo.create("Finance Party Station");
        elsewhere = stationRepo.create("Finance Party Elsewhere");
        accounts = new Account[] {
            accountRepo.create("party-keeper@test.com", "Karla", "Keeper"),
            accountRepo.create("party-other@test.com", "Otto", "Other"),
            accountRepo.create("party-payer@test.com", "Paula", "Payer"),
            accountRepo.create("party-plain@test.com", "Pia", "Plain"),
            accountRepo.create("party-stranger@test.com", "Sami", "Stranger"),
            accountRepo.create("party-warden@test.com", "Wanda", "Warden")
        };
        keeper = stationMemberRepo.create(station.id(), accounts[0].id());
        otherKeeper = stationMemberRepo.create(station.id(), accounts[1].id());
        payer = stationMemberRepo.create(station.id(), accounts[2].id());
        plain = stationMemberRepo.create(station.id(), accounts[3].id());
        stranger = stationMemberRepo.create(elsewhere.id(), accounts[4].id());
        warden = stationMemberRepo.create(station.id(), accounts[5].id());
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Förderverein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        kept = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Girokonto", AccountKind.BANK, null, null, null, false),
                        audience(keeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        other = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Kasse", AccountKind.CASH, null, null, null, false),
                        audience(otherKeeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        FinanceCategory fees =
                categories.create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
        dues.create(
                stationSession(keeper),
                kept.id(),
                new DuesPlanDraft(fees.id(), "Beitrag", 2027, AMOUNT, DUE, List.of()),
                audience(payer));
        dues.create(
                stationSession(otherKeeper),
                other.id(),
                new DuesPlanDraft(fees.id(), "Kassenbeitrag", 2027, AMOUNT, DUE, List.of()),
                audience(payer));
        supplier = book.create(
                station.id(), new CounterpartyDraft("Lieferant", "DE89370400440532013000", null, "", null, ""));
        foreignSupplier = book.create(elsewhere.id(), new CounterpartyDraft("Fremd", null, null, "", null, ""));
        var today = LocalDate.now();
        bookings.create(
                new ReadableAccount(kept, AccountAccess.BOOKKEEPER),
                new BookingDraft(today, 1500L, fees.id(), null, payer.id(), null, "Spende", null),
                SYSTEM_ACTOR);
        bookings.create(
                new ReadableAccount(other, AccountAccess.BOOKKEEPER),
                new BookingDraft(today, 700L, fees.id(), null, payer.id(), null, "Kasse", null),
                SYSTEM_ACTOR);
        bookings.create(
                new ReadableAccount(kept, AccountAccess.BOOKKEEPER),
                new BookingDraft(today, 900L, fees.id(), supplier.id(), null, null, "Rückzahlung", null),
                SYSTEM_ACTOR);
        book.saveBank(payer.id(), "Paula Payer", "DE89370400440532013000", null);
        book.saveBank(plain.id(), "Pia Plain", "DE02120300000000202051", null);
        var youth = new FinanceFundService(
                        fundRepo, financeAccounts, holders, bookingRepo, access, restrictionService, financeChanges())
                .create(
                        kept,
                        new FundDraft("Jugend", holder.id(), null),
                        audience(warden),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .fund();
        bookings.create(
                new ReadableAccount(kept, AccountAccess.BOOKKEEPER),
                new BookingDraft(today, 300L, fees.id(), null, payer.id(), null, "Jugendlager", youth.id()),
                SYSTEM_ACTOR);
        dues.create(
                stationSession(keeper),
                kept.id(),
                new DuesPlanDraft(fees.id(), "Jugendbeitrag", 2027, AMOUNT, DUE, List.of(), false, youth.id()),
                audience(payer));
        when(reimbursements.handledOf(any(), anyInt())).thenReturn(List.of());
        when(documents.documentsOf(any(), anyInt(), any())).thenReturn(List.of());
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(elsewhere.id());
        Arrays.stream(accounts).forEach(account -> accountRepo.delete(account.id()));
    }

    /**
     * A member's panel shows only the claims and bookings on the accounts the reader reads, the member's name, and
     * that bank details are stored, which a keeper of a whole account may open.
     */
    @Test
    void memberPanelFollowsTheReadersReach() {
        var session = stationSession(keeper);
        var panel = parties.panel(session, guards.requireMember(session, payer.id()));

        assertEquals("Paula Payer", panel.name());
        assertEquals(
                List.of("Jugendbeitrag", "Beitrag"),
                panel.claims().stream().map(ClaimView::label).toList());
        var claim = panel.claims().getLast();
        assertEquals(ClaimState.OPEN, claim.state());
        assertEquals(Integer.valueOf(payer.id()), claim.memberId());
        assertTrue(claim.payments().isEmpty());
        assertTrue(claim.actions().isEmpty());
        assertEquals(
                List.of("Jugendlager", "Spende"),
                panel.bookings().stream().map(FinancePartyBooking::purpose).toList());
        assertEquals(kept.id(), panel.bookings().getFirst().accountId());
        assertEquals("Girokonto", panel.bookings().getFirst().accountName());
        assertTrue(panel.bankDetails());
        assertTrue(panel.bankReadable());
        verify(reimbursements, atLeastOnce()).handledOf(session, payer.id());

        var otherPanel = parties.panel(stationSession(otherKeeper), FinanceParty.member(payer.id()));
        assertEquals(
                List.of("Kassenbeitrag"),
                otherPanel.claims().stream().map(ClaimView::label).toList());
        assertEquals(
                List.of("Kasse"),
                otherPanel.bookings().stream().map(FinancePartyBooking::purpose).toList());
    }

    /** An address book entry's panel lists its bookings, asks for no reimbursements and knows it holds an IBAN. */
    @Test
    void counterpartyPanelListsItsBookings() {
        var session = stationSession(keeper);
        var panel = parties.panel(session, guards.requireCounterparty(session, supplier.id()));

        assertEquals("Lieferant", panel.name());
        assertTrue(panel.claims().isEmpty());
        assertTrue(panel.reimbursements().isEmpty());
        assertEquals(
                List.of("Rückzahlung"),
                panel.bookings().stream().map(FinancePartyBooking::purpose).toList());
        assertTrue(panel.bankDetails());
        verify(reimbursements, never()).handledOf(session, supplier.id());
    }

    /** A member without bank details shows none, and a sorter without books may not open anybody's. */
    @Test
    void sorterWithoutBooksSeesNoBankDetailsToOpen() {
        var sorter = stationSession(plain, StationPermission.FINANCE_MANAGER);
        var panel = parties.panel(sorter, guards.requireMember(sorter, keeper.id()));

        assertFalse(panel.bankDetails());
        assertFalse(panel.bankReadable());
        assertTrue(panel.claims().isEmpty());
        assertTrue(panel.bookings().isEmpty());
    }

    /**
     * A keeper of one fund sees the claims and bookings of that fund only, none of those on the account's other fund,
     * and may open the bank details of a payee of their fund but not of anybody else.
     */
    @Test
    void fundKeeperSeesTheirFundOnly() {
        var session = stationSession(warden);
        var panel = parties.panel(session, guards.requireMember(session, payer.id()));

        assertEquals(
                List.of("Jugendbeitrag"),
                panel.claims().stream().map(ClaimView::label).toList());
        assertEquals(
                List.of("Jugendlager"),
                panel.bookings().stream().map(FinancePartyBooking::purpose).toList());
        assertTrue(panel.bankReadable());

        var stranger = parties.panel(session, guards.requireMember(session, plain.id()));
        assertTrue(stranger.bankDetails());
        assertFalse(stranger.bankReadable());
    }

    /** The panel reads no bank details, so it opens while the station is frozen for a move. */
    @Test
    void panelOpensDuringATransferFreeze() {
        stationRepo.markReadOnlyForTransfer(station.id());
        try {
            var panel = parties.panel(stationSession(keeper), FinanceParty.member(payer.id()));
            assertTrue(panel.bankDetails());
        } finally {
            stationRepo.clearReadOnlyForTransfer(station.id());
        }
    }

    /** Nobody without books or sorting reaches a panel, and nobody reaches a party of another station. */
    @Test
    void guardsRefuseOutsidersAndOtherStations() {
        assertRefused(FinanceRefusal.KEEPS_NO_BOOKS, () -> guards.requireMember(stationSession(plain), payer.id()));
        var session = stationSession(keeper);
        assertRefused(FinanceRefusal.MEMBER_NOT_HERE, () -> guards.requireMember(session, stranger.id()));
        assertRefused(
                FinanceRefusal.COUNTERPARTY_NOT_HERE, () -> guards.requireCounterparty(session, foreignSupplier.id()));
    }

    private static RestrictionAudience audience(StationMember... members) {
        return new RestrictionAudience(
                List.of(),
                List.of(),
                List.of(),
                Arrays.stream(members).map(StationMember::id).toList(),
                RestrictionMode.OR);
    }
}
