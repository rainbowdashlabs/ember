/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.LendingCart;
import dev.chojo.ember.feature.federation.entity.LendingCartLine;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKind;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemotePiece;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteSet;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteSetPart;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.CartOwner;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LendingTerms;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.LoanLine;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.repository.LendingCartRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.lending.service.LendingTermsService.Resolved;
import dev.chojo.ember.feature.lending.service.MemberLoanService.MemberLoanDraft;
import dev.chojo.ember.feature.lending.service.MemberLoanService.MemberLoanLine;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.station.repository.StationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The prices and limits a loan to a member takes: a piece follows its own kind's terms, and only a member's own
 * request is held to the most one request may ask for.
 */
class MemberLoanPricingTest {
    private static final int STATION = 3;
    private static final int MEMBER = 11;
    private static final int TENTS = 7;
    private static final int TENT_KIND = 4;
    private static final int TENT = 21;
    private static final UUID OWN = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final LocalDate DAY = LocalDate.of(2030, 6, 12);
    private static final CartOwner MINE = CartOwner.member(STATION, MEMBER);

    private LendingCartRepository lists;
    private LoanService loans;
    private OwnCatalogService catalog;
    private StationMemberRepository members;
    private MemberLoanService service;

    @BeforeEach
    void setUp() {
        lists = mock(LendingCartRepository.class);
        loans = mock(LoanService.class);
        when(loans.memberName(anyInt())).thenReturn("Mia");
        catalog = mock(OwnCatalogService.class);
        members = mock(StationMemberRepository.class);
        var stations = mock(StationRepository.class);
        when(stations.requireUid(STATION)).thenReturn(OWN);
        var tents = new RemoteProduct(
                TENTS,
                "Zelte",
                "",
                null,
                null,
                null,
                null,
                List.of(new RemoteKind(
                        TENT_KIND,
                        "Zelt",
                        "",
                        null,
                        null,
                        null,
                        5,
                        null,
                        List.of(new RemotePiece(TENT, "Zelt groß", "", null, true)))),
                List.of(),
                List.of());
        when(catalog.productsOf(eq(STATION), anyList(), any(), any())).thenReturn(Map.of(TENTS, tents));
        when(catalog.membersTermsOf(STATION))
                .thenReturn(new Resolved(
                        Map.of(TENTS, terms(TENTS, null, 100, PriceUnit.PER_RENTAL, null)),
                        Map.of(TENT_KIND, terms(null, TENT_KIND, 1500, PriceUnit.PER_DAY, 2)),
                        Map.of()));
        when(catalog.kindOf(null, TENT)).thenReturn(TENT_KIND);
        when(catalog.kindOf(TENT_KIND, null)).thenReturn(TENT_KIND);
        when(catalog.termsOf(any(), any(), any(), any())).thenCallRealMethod();
        when(loans.openBorrowerLoan(anyInt(), any(), any(), any(), any(), any(), anyList(), any(), anyBoolean()))
                .thenReturn(loan());
        when(lists.claimSending(MINE)).thenReturn(true);
        when(lists.find(MINE)).thenReturn(Optional.of(new LendingCart(STATION, DAY, null, "", "")));
        when(members.findById(MEMBER))
                .thenReturn(Optional.of(new StationMember(
                        MEMBER, STATION, UUID.randomUUID(), 1, false, null, "Mia", StationUserType.MEMBER, DAY, null)));
        service = new MemberLoanService(
                lists,
                mock(LendingRepository.class),
                loans,
                catalog,
                stations,
                members,
                mock(LoanDocuments.class),
                mock(MediaLibraryService.class),
                new LendingPeriods(mock(LendingSettingsRepository.class)),
                uncappedDeposits());
    }

    private static LendingTerms terms(
            Integer inventoryId, Integer artId, Integer cents, PriceUnit unit, Integer maxPerRequest) {
        return new LendingTerms(
                1,
                STATION,
                LendingAudience.MEMBERS,
                inventoryId,
                artId,
                null,
                cents == null ? LinePrice.NONE : LinePrice.of(unit, cents, null),
                maxPerRequest,
                null,
                0,
                null);
    }

    private static LendingRequest loan() {
        return new LendingRequest(
                9,
                null,
                OWN,
                LendingStatus.REQUESTED,
                DAY,
                DAY,
                MEMBER,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "",
                UUID.randomUUID(),
                BorrowerKind.MEMBER,
                MEMBER,
                null,
                "Mia",
                1500);
    }

    private static LendingCartLine line(int id, Integer artId, Integer itemId, int quantity) {
        return new LendingCartLine(id, OWN, TENTS, artId, itemId, quantity, "Zelte", "", null, null);
    }

    @Test
    void aPieceSentFromTheListTakesItsKindsPrice() {
        when(lists.lines(MINE)).thenReturn(List.of(line(1, null, TENT, 1)));

        service.checkout(MINE);

        verify(loans)
                .openBorrowerLoan(
                        STATION,
                        new LoanBorrower.Member(MEMBER, "Mia"),
                        DAY,
                        DAY,
                        "",
                        MEMBER,
                        List.of(new LoanLine(TENTS, TENT, null, 1, LinePrice.of(PriceUnit.PER_DAY, 1500, null), null)),
                        1500,
                        false);
    }

    @Test
    void aPieceTheStationLendsTakesItsKindsPrice() {
        service.lendToMember(
                STATION,
                2,
                new MemberLoanDraft(
                        MEMBER, DAY, DAY.plusDays(1), null, List.of(new MemberLoanLine(TENTS, null, TENT, 1))));

        verify(loans)
                .openBorrowerLoan(
                        STATION,
                        new LoanBorrower.Member(MEMBER, "Mia"),
                        DAY,
                        DAY.plusDays(1),
                        "",
                        2,
                        List.of(new LoanLine(TENTS, TENT, null, 1, LinePrice.of(PriceUnit.PER_DAY, 1500, null), null)),
                        3000,
                        true);
    }

    /** A piece the station lends to a member carries the deposit its kind asks per piece onto its line. */
    @Test
    void aPieceTheStationLendsCarriesItsKindsDeposit() {
        var withDeposit = new LendingTerms(
                1,
                STATION,
                LendingAudience.MEMBERS,
                null,
                TENT_KIND,
                null,
                LinePrice.of(PriceUnit.PER_DAY, 1500, null),
                null,
                null,
                0,
                2000);
        when(catalog.membersTermsOf(STATION))
                .thenReturn(new Resolved(Map.of(), Map.of(TENT_KIND, withDeposit), Map.of()));

        service.lendToMember(
                STATION,
                2,
                new MemberLoanDraft(MEMBER, DAY, DAY, null, List.of(new MemberLoanLine(TENTS, null, TENT, 1))));

        verify(loans)
                .openBorrowerLoan(
                        STATION,
                        new LoanBorrower.Member(MEMBER, "Mia"),
                        DAY,
                        DAY,
                        "",
                        2,
                        List.of(new LoanLine(TENTS, TENT, null, 1, LinePrice.of(PriceUnit.PER_DAY, 1500, null), 2000)),
                        1500,
                        true);
    }

    @Test
    void onlyAMembersOwnRequestIsHeldToTheMostPerRequest() {
        when(lists.lines(MINE)).thenReturn(List.of(line(1, TENT_KIND, null, 3)));
        assertEquals(
                FederationRefusal.LENDING_OVER_MAXIMUM_PER_REQUEST,
                assertThrows(RefusalResponse.class, () -> service.checkout(MINE))
                        .refusal());
        verify(lists, never()).clear(MINE);
        verify(lists).releaseSending(MINE);

        service.lendToMember(
                STATION,
                2,
                new MemberLoanDraft(MEMBER, DAY, null, null, List.of(new MemberLoanLine(TENTS, TENT_KIND, null, 3))));
        verify(loans).openBorrowerLoan(anyInt(), any(), any(), any(), any(), any(), anyList(), any(), eq(true));
    }

    @Test
    void aDraftWithoutDayOrLinesIsRefusedPlainly() {
        assertEquals(
                FederationRefusal.LENDING_FIRST_DAY_MISSING,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.lendToMember(
                                        STATION, 2, new MemberLoanDraft(MEMBER, null, null, null, List.of())))
                        .refusal());
        assertEquals(
                FederationRefusal.LENDING_LOAN_WITHOUT_LINES,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.lendToMember(
                                        STATION, 2, new MemberLoanDraft(MEMBER, DAY, null, null, null)))
                        .refusal());
    }

    @Test
    void aLostFirstMessageLeavesTheLoanOpenAndTheListEmpty() {
        when(lists.lines(MINE)).thenReturn(List.of(line(1, null, TENT, 1)));
        when(lists.find(MINE)).thenReturn(Optional.of(new LendingCart(STATION, DAY, null, "", "Bitte früh")));
        when(loans.sendBorrowerMessage(anyInt(), any(), any())).thenThrow(new IllegalStateException("message lost"));

        assertEquals(9, service.checkout(MINE).id());
        verify(lists).clear(MINE);
        verify(lists).releaseSending(MINE);
    }

    @Test
    void theOwnListShowsEachLinesPriceAndTheEstimateOfItsDays() {
        var lines = List.of(line(1, TENT_KIND, null, 2), line(2, null, TENT, 1));

        var prices = service.listPrices(STATION, lines, DAY, DAY.plusDays(1));

        assertEquals(
                Map.of(
                        1, LinePrice.of(PriceUnit.PER_DAY, 1500, null),
                        2, LinePrice.of(PriceUnit.PER_DAY, 1500, null)),
                prices.byLine());
        assertEquals(9000, prices.estimateCents());
    }

    /** The own list shows the deposit its pieces ask together, with days and without. */
    @Test
    void theOwnListShowsTheDepositOfItsPieces() {
        var withDeposit = new LendingTerms(
                1,
                STATION,
                LendingAudience.MEMBERS,
                null,
                TENT_KIND,
                null,
                LinePrice.of(PriceUnit.PER_DAY, 1500, null),
                null,
                null,
                0,
                2000);
        when(catalog.membersTermsOf(STATION))
                .thenReturn(new Resolved(Map.of(), Map.of(TENT_KIND, withDeposit), Map.of()));
        var lines = List.of(line(1, TENT_KIND, null, 2), line(2, null, TENT, 1));

        assertEquals(
                6000, service.listPrices(STATION, lines, DAY, DAY.plusDays(1)).depositCents());
        assertEquals(6000, service.listPrices(STATION, lines, null, null).depositCents());
    }

    @Test
    void theOwnListWithoutDaysShowsPricesButNoEstimate() {
        var prices = service.listPrices(STATION, List.of(line(1, TENT_KIND, null, 1)), null, null);

        assertEquals(LinePrice.of(PriceUnit.PER_DAY, 1500, null), prices.of(1));
        assertNull(prices.estimateCents());
    }

    @Test
    void theOwnListWithoutPricedGearHasNoEstimate() {
        var unpriced = new LendingCartLine(1, OWN, 99, null, null, 1, "Bänke", "", null, null);

        var prices = service.listPrices(STATION, List.of(unpriced), DAY, null);

        assertEquals(Map.of(), prices.byLine());
        assertNull(prices.estimateCents());
    }

    @Test
    void theOwnListLastsNoLongerThanTheStationOrItsTightestOfferLets() {
        var lines = List.of(line(1, TENT_KIND, null, 1));

        assertEquals(
                LendingPeriods.DEFAULT_DAYS,
                service.listPrices(STATION, lines, null, null).longestDays());

        var shortKind = new LendingTerms(
                1,
                STATION,
                LendingAudience.MEMBERS,
                null,
                TENT_KIND,
                null,
                LinePrice.of(PriceUnit.PER_DAY, 1500, null),
                null,
                5,
                0,
                null);
        when(catalog.membersTermsOf(STATION))
                .thenReturn(new Resolved(Map.of(), Map.of(TENT_KIND, shortKind), Map.of()));

        assertEquals(5, service.listPrices(STATION, lines, DAY, null).longestDays());
    }

    /**
     * A set on the list is bounded by its parts the way sending the list bounds it, so a part without terms of its own
     * holds the list to the station's bound even next to a kind that allows longer.
     */
    @Test
    void aSetOnTheListHoldsItToItsPartsBound() {
        var longKind = new LendingTerms(
                1,
                STATION,
                LendingAudience.MEMBERS,
                null,
                TENT_KIND,
                null,
                LinePrice.of(PriceUnit.PER_DAY, 1500, null),
                null,
                30,
                0,
                null);
        when(catalog.membersTermsOf(STATION)).thenReturn(new Resolved(Map.of(), Map.of(TENT_KIND, longKind), Map.of()));
        var poles = new RemoteProduct(
                TENTS,
                "Zelte",
                "",
                null,
                null,
                null,
                null,
                List.of(),
                List.of(),
                List.of(new RemoteSet(5, "Zeltset", "", null, 1, List.of(new RemoteSetPart(99, null, 2, "Stange")))),
                null,
                null);
        when(catalog.productsOf(eq(STATION), anyList(), any(), any())).thenReturn(Map.of(TENTS, poles));
        var kind = line(1, TENT_KIND, null, 1);
        var set = new LendingCartLine(2, OWN, TENTS, null, null, 1, "Zelte", "Zeltset", null, 5);

        assertEquals(30, service.listPrices(STATION, List.of(kind), DAY, null).longestDays());
        assertEquals(
                LendingPeriods.DEFAULT_DAYS,
                service.listPrices(STATION, List.of(kind, set), DAY, null).longestDays());
        assertEquals(
                LendingPeriods.DEFAULT_DAYS,
                service.listPrices(STATION, List.of(kind, set), null, null).longestDays());
    }

    /** Deposits as a station without caps fixes them, read without a database. */
    private static LendingDeposits uncappedDeposits() {
        var deposits = mock(LendingDeposits.class);
        when(deposits.capped(anyInt(), any(), anyLong()))
                .thenAnswer(call -> call.<Long>getArgument(2) > 0 ? (int) (long) call.<Long>getArgument(2) : null);
        return deposits;
    }
}
