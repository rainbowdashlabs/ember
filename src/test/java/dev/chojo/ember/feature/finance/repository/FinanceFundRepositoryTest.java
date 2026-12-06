/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Funds as they are stored, and the payments a partner station expects on an account. */
class FinanceFundRepositoryTest extends RepositoryTestBase {
    private static final FinanceHolderRepository holders = new FinanceHolderRepository();
    private static final FinanceAccountRepository accounts = new FinanceAccountRepository();
    private static final FinanceFundRepository funds = new FinanceFundRepository();
    private static final FinanceBookingRepository bookings = new FinanceBookingRepository();
    private static final FinanceCategoryRepository categories = new FinanceCategoryRepository();
    private static final FinanceExpectedRepository expected = new FinanceExpectedRepository();
    private static final FinanceDuesRepository dues = new FinanceDuesRepository();
    private static final FinancePartnerRepository partners = new FinancePartnerRepository();

    private static Station station;
    private static Account keeperAccount;
    private static StationMember keeper;
    private static FinanceAccount account;
    private static int holderId;
    private static FinanceCategory category;
    private static int bookingNumber;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("Finance Fund Station");
        keeperAccount = accountRepo.create("finance-fund-keeper@test.com", "Fred", "Fund");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        holderId = holders.create(
                        station.id(),
                        new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null, null))
                .id();
        account = accounts.create(
                station.id(), new AccountDraft(holderId, "Girokonto", AccountKind.CASH, null, null, null, false));
        category = categories.create(station.id(), new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(keeperAccount.id());
    }

    /** A fund keeps its values, can be archived, and is removed only while nothing is booked on it. */
    @Test
    void aFundIsStoredChangedAndRemoved() {
        var fund = funds.create(account.id(), holderId, "Zeltlager", 5000);
        assertEquals(5000, fund.openingBalanceCents());
        assertTrue(funds.findByAccount(account.id()).stream().anyMatch(found -> found.id() == fund.id()));
        assertTrue(funds.findByStation(station.id()).stream().anyMatch(found -> found.id() == fund.id()));

        funds.update(fund.id(), holderId, "Jugend", 700);
        funds.setArchived(fund.id(), true);
        var changed = funds.findById(fund.id()).orElseThrow();
        assertEquals("Jugend", changed.name());
        assertEquals(700, changed.openingBalanceCents());
        assertTrue(changed.archived());

        var booking = book(fund.id(), 100);
        assertFalse(funds.delete(fund.id()), "a fund with bookings stays");
        bookings.delete(booking.id(), station.id());
        assertTrue(funds.delete(fund.id()));
        assertTrue(funds.findById(fund.id()).isEmpty());
    }

    /** A booking naming no fund lands in its account's first fund, and chosen bookings move between funds. */
    @Test
    void bookingsLandInTheFirstFundAndMoveBetweenFunds() {
        var first = funds.findByAccount(account.id()).getFirst();
        var second = funds.create(account.id(), holderId, "Zweiter", 0);
        var loose = book(null, 200);

        assertEquals(first.id(), bookings.findById(loose.id()).orElseThrow().fundId());
        assertEquals(0, funds.moveBookings(account.id(), List.of(), second.id()));
        assertEquals(1, funds.moveBookings(account.id(), List.of(loose.id()), second.id()));
        assertEquals(0, funds.moveBookings(account.id(), List.of(loose.id()), second.id()));
        assertEquals(second.id(), bookings.findById(loose.id()).orElseThrow().fundId());

        bookings.delete(loose.id(), station.id());
        funds.delete(second.id());
    }

    /** A fund is read by those named among its bookkeepers or viewers. */
    @Test
    void aFundIsReadByItsAudiences() {
        var kept = funds.create(account.id(), holderId, "Gehalten", 0);
        var viewed = funds.create(account.id(), holderId, "Gesehen", 0);
        restrictionService.setAudience(RestrictionType.FINANCE_FUND_BOOKKEEPERS, kept.id(), only(keeper));
        restrictionService.setAudience(RestrictionType.FINANCE_FUND_VIEWERS, viewed.id(), only(keeper));

        Map<Integer, AccountAccess> access = new HashMap<>();
        funds.findAccessBy(station.id(), keeper.id())
                .forEach(entry -> access.put(entry.fund().id(), entry.access()));

        assertEquals(AccountAccess.BOOKKEEPER, access.get(kept.id()));
        assertEquals(AccountAccess.VIEWER, access.get(viewed.id()));
        funds.delete(kept.id());
        funds.delete(viewed.id());
    }

    /**
     * A payment a partner expects is stored, updated, paid by bookings, reported, withdrawn once the partner no longer
     * lists it, and its undo waits until it is sent.
     */
    @Test
    void anExpectedPaymentFollowsItsPartner() {
        var partner = new FederationRepository().createPartner(station.id(), UUID.randomUUID(), null, null, null);
        expected.upsert(partner.id(), account.id(), null, category.id(), 7, 70, "Zeltlager", "ZL-1", 3000, "Anna");
        expected.upsert(partner.id(), account.id(), null, category.id(), 7, 71, "Zeltlager", "ZL-2", 3000, "Ben");
        expected.upsert(partner.id(), account.id(), null, category.id(), 7, 70, "Zeltlager", "ZL-1", 3500, "Anna");

        var anna = expected.findByEntry(partner.id(), 70).orElseThrow();
        assertEquals(3500, anna.amountCents());
        assertEquals(anna, expected.findById(anna.id()).orElseThrow());
        assertEquals(2, expected.findOn(account.id()).size());
        assertEquals(
                List.of(anna.id()),
                expected.findOpenByReferences(account.id(), List.of("ZL-1")).stream()
                        .map(found -> found.id())
                        .toList());
        assertTrue(expected.findOpenByReferences(account.id(), List.of()).isEmpty());
        assertTrue(expected.referenceTaken(account.id(), "ZL-1", partner.id(), 71));
        assertFalse(expected.referenceTaken(account.id(), "ZL-1", partner.id(), 70));

        var booking = book(null, 3500);
        expected.addBooking(booking.id(), anna.id());
        assertEquals(anna.id(), expected.expectedPaidBy(booking.id()).orElseThrow());
        assertEquals(Map.of(booking.id(), anna.id()), expected.expectedPaidBy(List.of(booking.id())));
        assertTrue(expected.expectedPaidBy(List.of()).isEmpty());
        assertEquals(3500, expected.findById(anna.id()).orElseThrow().paidCents());
        assertTrue(expected.unreported().stream().anyMatch(paid -> paid.bookingId() == booking.id()));
        assertEquals(3500, expected.booking(booking.id()).orElseThrow().amountCents());
        expected.markReported(booking.id());
        assertFalse(expected.unreported().stream().anyMatch(paid -> paid.bookingId() == booking.id()));

        expected.dropAllBut(partner.id(), 7, List.of());
        assertFalse(expected.findById(anna.id()).orElseThrow().open(), "a paid one stays, closed");
        assertTrue(expected.findByEntry(partner.id(), 71).isEmpty(), "an unpaid one goes");

        int undo = expected.recordUndo(partner.id(), 70, booking.id());
        assertTrue(expected.pendingUndos().stream().anyMatch(pending -> pending.id() == undo));
        expected.forgetUndo(undo);
        assertFalse(expected.pendingUndos().stream().anyMatch(pending -> pending.id() == undo));
        bookings.delete(booking.id(), station.id());
    }

    /** A plan collected on a partner's account waits for its sync until it is marked done. */
    @Test
    void aPlanCollectedElsewhereWaitsForItsSync() {
        var partner = new FederationRepository().createPartner(station.id(), UUID.randomUUID(), null, null, null);
        var remote = partners.noteAccount(
                station.id(), partner.id(), UUID.randomUUID(), "Partnerkonto", FinanceShareLevel.MANAGER);
        int plan = dues.createPlan(
                station.id(), null, null, "Zeltlager", 2026, 3000, LocalDate.of(2026, 6, 1), keeper.id());

        dues.setPartnerTarget(plan, remote.id(), 1);
        assertTrue(dues.pendingSyncs().stream()
                .anyMatch(sync -> sync.planId() == plan && sync.stationId() == station.id()));
        dues.setSyncPending(plan, false);
        assertFalse(dues.pendingSyncs().stream().anyMatch(sync -> sync.planId() == plan));
        dues.deletePlan(plan);
    }

    private static FinanceBooking book(Integer fundId, long cents) {
        return bookings.create(new FinanceBooking(
                0,
                station.id(),
                account.id(),
                fundId,
                2026,
                ++bookingNumber,
                LocalDate.of(2026, 3, 1),
                cents,
                category.id(),
                null,
                null,
                "",
                "",
                null,
                null,
                Instant.now(),
                Instant.now()));
    }

    private static RestrictionAudience only(StationMember member) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(member.id()), RestrictionMode.AND);
    }
}
