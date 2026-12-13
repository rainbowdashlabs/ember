/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingNotice;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingRequest;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingStatus;
import dev.chojo.ember.feature.federation.service.FederatedLendingService;
import dev.chojo.ember.feature.federation.service.FederationHttpClient;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.lending.TestLending;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.LoanLine;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.entity.SenderKind;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.tracking.engine.GenericGdprDeleter;
import dev.chojo.ember.util.TestFederationServices;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Loans to a member or a guest: opened, moved on and written on at the lending station alone, never seen
 * by a partner, and kept in the history once the member is deleted.
 */
class LoanServiceBorrowerTest extends RepositoryTestBase {

    private static final LocalDate FIRST = LocalDate.now().plusDays(3);
    private static final LocalDate LAST = FIRST.plusDays(2);

    private static LoanService loans;
    private static FederatedLendingService federated;
    private static LendingRepository lendingRepo;
    private static FederationRepository federationRepo;
    private static FederationService federationService;
    private static FederationHttpClient httpClient;

    private static Station lender;
    private static Station partner;
    private static Account account;
    private static StationMember borrower;
    private static StationMember manager;
    private static int inventoryId;
    private static int pieceId;
    private static int foreignInventoryId;

    @BeforeAll
    static void setup() {
        lendingRepo = new LendingRepository();
        federationRepo = new FederationRepository();
        federationService = TestFederationServices.of(federationRepo, stationRepo);
        httpClient = mock(FederationHttpClient.class);
        var wired = newLendingWithCatalog(
                new DomainEventBus(Set.of()),
                new EquipmentAvailabilityService(
                        new EquipmentAvailabilityRepository(),
                        new EquipmentNeedRepository(),
                        eventRepo,
                        occurrenceCalendar),
                httpClient);
        loans = wired.lending();
        federated = wired.federated();

        lender = stationRepo.create("BorrowerLoanLender");
        partner = stationRepo.create("BorrowerLoanPartner");
        onTheTestClock(lender, partner);
        account = accountRepo.create("borrower-loan@test.com", "Borrow", "Er");
        borrower = stationMemberRepo.create(lender.id(), account.id());
        var managerAccount = accountRepo.create("borrower-loan-manager@test.com", "Lend", "Er");
        manager = stationMemberRepo.create(lender.id(), managerAccount.id());

        inventoryId = inventoryRepo
                .create(lender.id(), "Tents", InventoryType.INTERNAL, false)
                .id();
        pieceId = inventoryRepo
                .createItem(inventoryId, "T-1", "Tent one", null, null)
                .id();
        foreignInventoryId = inventoryRepo
                .create(partner.id(), "Benches", InventoryType.INTERNAL, false)
                .id();

        var keyPair = federationService.generateKeyPair();
        federationService.acceptInvite(
                partner.id(), lender.id(), federationService.encodePublicKey(keyPair), null, null);
    }

    @AfterAll
    static void cleanup() {
        for (var p : federationService.findPartners(lender.id())) federationRepo.deletePartner(p.id());
        for (var p : federationService.findPartners(partner.id())) federationRepo.deletePartner(p.id());
        query("DELETE FROM lending_request WHERE owning_station_uid = :uid::uuid;")
                .single(call().bind("uid", lender.uid().toString()))
                .delete();
        stationRepo.delete(lender.id());
        stationRepo.delete(partner.id());
        accountRepo.delete(account.id());
    }

    @BeforeEach
    void forgetCalls() {
        clearInvocations(httpClient);
    }

    private static LoanLine tent(LinePrice price) {
        return new LoanLine(inventoryId, pieceId, null, 1, price, null);
    }

    private static LendingRequest openForMember(boolean approved) {
        return openForMember(approved, FIRST);
    }

    /** A loan of the tent to the member from a day on, for three days, each test on days of its own. */
    private static LendingRequest openForMember(boolean approved, LocalDate first) {
        return loans.openBorrowerLoan(
                lender.id(),
                new LoanBorrower.Member(borrower.id(), "Mia Muster"),
                first,
                first.plusDays(2),
                "Zeltlager",
                manager.id(),
                List.of(tent(LinePrice.of(PriceUnit.PER_DAY, 1500, "Kaution 50 EUR"))),
                4500,
                approved);
    }

    private static @Nullable Integer custodyLoanOf(int itemId) {
        return query("SELECT custody_loan_id FROM inventory_item WHERE id = :id;")
                .single(call().bind("id", itemId))
                .map(row -> row.getObject("custody_loan_id", Integer.class))
                .first()
                .orElse(null);
    }

    private static int guestId(String mail) {
        return new LendingGuestRepository()
                .saveConfirmed(lender.id(), "Gast", mail, null, "[]")
                .id();
    }

    private static void refusedWith(FederationRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    /**
     * A loan to a member fixes its deposit when it is opened, from what one piece asks; a loan whose lines ask none has
     * no deposit.
     */
    @Test
    void aMemberLoanFixesItsDepositWhenOpened() {
        var deposits = TestLending.deposits();
        var asking = loans.openBorrowerLoan(
                lender.id(),
                new LoanBorrower.Member(borrower.id(), "Mia Muster"),
                FIRST.plusDays(40),
                FIRST.plusDays(41),
                "Kaution",
                manager.id(),
                List.of(new LoanLine(inventoryId, pieceId, null, 1, null, 5000)),
                null,
                false);
        var deposit = deposits.of(asking.id()).orElseThrow();
        assertEquals(5000, deposit.cents());
        assertNull(deposit.receivedAt());

        assertTrue(deposits.of(openForMember(false, FIRST.plusDays(50)).id()).isEmpty());
    }

    /**
     * The loan keeps the name it was opened with, while the borrower's name shown to the lender is the member's
     * current one.
     */
    @Test
    void aMemberLoanNamesTheMemberAndNoStation() {
        var loan = openForMember(false);

        assertEquals(BorrowerKind.MEMBER, loan.borrowerKind());
        assertEquals(borrower.id(), loan.borrowerMemberId());
        assertEquals("Mia Muster", loan.borrowerName());
        assertNull(loan.requestingStationUid());
        assertNull(loan.borrowerGuestId());
        assertEquals(lender.uid(), loan.owningStationUid());
        assertEquals(LendingStatus.REQUESTED, loan.status());
        assertEquals(4500, loan.estimateCents());
        assertFalse(loan.isStationLoan());
        assertTrue(loan.isParty(lender.uid()));
        assertNull(loan.otherParty(lender.uid()));
        assertEquals("Borrow Er", loans.borrowerName(loan, lender.id()));
        verifyNoInteractions(httpClient);
    }

    @Test
    void theLinesKeepThePriceTheyWereLentAt() {
        var loan = openForMember(false);

        var price = query("""
                        SELECT price_day_cents, price_weekend_cents, price_week_cents, price_rental_cents, price_note
                        FROM lending_request_item
                        WHERE request_id = :id;""")
                .single(call().bind("id", loan.id()))
                .map(row -> new LinePrice(
                        row.getObject("price_day_cents", Integer.class),
                        row.getObject("price_weekend_cents", Integer.class),
                        row.getObject("price_week_cents", Integer.class),
                        row.getObject("price_rental_cents", Integer.class),
                        row.getString("price_note")))
                .first()
                .orElseThrow();
        assertEquals(LinePrice.of(PriceUnit.PER_DAY, 1500, "Kaution 50 EUR"), price);
    }

    @Test
    void aLoanMadeByTheStationIsApprovedAtOnceWithItsPieceSetAside() {
        var loan = openForMember(true, FIRST.plusDays(20));

        assertEquals(LendingStatus.APPROVED, loan.status());
        var line = loans.findRequestItems(loan.id()).getFirst();
        assertEquals(List.of(pieceId), lendingRepo.findAssignedItems(line.id()));
        loans.markLent(loan.id(), lender.id());
        var lent = inventoryRepo.findItemById(pieceId).orElseThrow();
        assertEquals(ItemCustody.ON_LOAN, lent.custody());
        assertEquals(lender.id(), lent.custodyStationId(), "the lender keeps it in its own lists");
        assertEquals(loan.id(), custodyLoanOf(pieceId));
        loans.markReturned(loan.id(), lender.id());
        var back = inventoryRepo.findItemById(pieceId).orElseThrow();
        assertEquals(ItemCustody.WITH_OWNER, back.custody());
        assertNull(custodyLoanOf(pieceId));
        loans.closeRequest(loan.id(), lender.id());

        assertEquals(
                LendingStatus.CLOSED, loans.findRequest(loan.id()).orElseThrow().status());
        verifyNoInteractions(httpClient);
    }

    @Test
    void theStepsOfTheStationAreWrittenInItsName() {
        var loan = openForMember(true, FIRST.plusDays(40));

        var messages = loans.getMessages(loan.id(), lender.id());
        assertFalse(messages.isEmpty());
        assertTrue(messages.stream().allMatch(message -> lender.uid().equals(message.senderStationUid())));
        verifyNoInteractions(httpClient);
    }

    @Test
    void aGuestLoanNamesTheGuest() {
        var loan = loans.openBorrowerLoan(
                lender.id(),
                new LoanBorrower.Guest(guestId("verein@example.test"), "Verein Musterstadt"),
                FIRST,
                LAST,
                "",
                null,
                List.of(new LoanLine(inventoryId, null, null, 1, null, null)),
                null,
                false);

        assertEquals(BorrowerKind.GUEST, loan.borrowerKind());
        assertEquals(guestId("verein@example.test"), loan.borrowerGuestId());
        assertNull(loan.borrowerMemberId());
        assertEquals("Verein Musterstadt", loan.borrowerName());
        assertNull(loan.estimateCents());
    }

    @Test
    void aLoanOfAnotherStationsGearIsRefused() {
        refusedWith(
                FederationRefusal.LENDING_LINE_NAMES_FOREIGN_GEAR,
                () -> loans.openBorrowerLoan(
                        lender.id(),
                        new LoanBorrower.Member(borrower.id(), "Mia Muster"),
                        FIRST,
                        LAST,
                        "",
                        null,
                        List.of(new LoanLine(foreignInventoryId, null, null, 1, null, null)),
                        null,
                        false));
    }

    @Test
    void aWindowRunningBackwardsIsRefused() {
        refusedWith(
                FederationRefusal.LENDING_WINDOW_BACKWARDS,
                () -> loans.openBorrowerLoan(
                        lender.id(),
                        new LoanBorrower.Member(borrower.id(), "Mia Muster"),
                        LAST,
                        FIRST,
                        "",
                        null,
                        List.of(tent(null)),
                        null,
                        false));
    }

    @Test
    void aLoanWithoutLinesIsRefused() {
        refusedWith(
                FederationRefusal.LENDING_LOAN_WITHOUT_LINES,
                () -> loans.openBorrowerLoan(
                        lender.id(),
                        new LoanBorrower.Member(borrower.id(), "Mia Muster"),
                        FIRST,
                        LAST,
                        "",
                        null,
                        List.of(),
                        null,
                        false));
    }

    @Test
    void aLineAskingForNothingIsRefused() {
        refusedWith(
                FederationRefusal.LENDING_LINE_QUANTITY_TOO_SMALL,
                () -> loans.openBorrowerLoan(
                        lender.id(),
                        new LoanBorrower.Member(borrower.id(), "Mia Muster"),
                        FIRST,
                        LAST,
                        "",
                        null,
                        List.of(new LoanLine(inventoryId, null, null, 0, null, null)),
                        null,
                        false));
    }

    /** A member of another station cannot be made the borrower of this station's gear. */
    @Test
    void aMemberOfAnotherStationIsRefused() {
        var elsewhere = stationMemberRepo.create(partner.id(), account.id());

        refusedWith(
                FederationRefusal.LENDING_BORROWER_NOT_A_MEMBER_HERE,
                () -> loans.openBorrowerLoan(
                        lender.id(),
                        new LoanBorrower.Member(elsewhere.id(), "Mia Muster"),
                        FIRST,
                        LAST,
                        "",
                        null,
                        List.of(tent(null)),
                        null,
                        false));
        refusedWith(
                FederationRefusal.LENDING_BORROWER_NOT_A_MEMBER_HERE,
                () -> loans.openBorrowerLoan(
                        lender.id(),
                        new LoanBorrower.Member(Integer.MAX_VALUE, "Niemand"),
                        FIRST,
                        LAST,
                        "",
                        null,
                        List.of(tent(null)),
                        null,
                        false));
    }

    @Test
    void theBorrowerWritesInTheirOwnNameAndNoStations() {
        var loan = openForMember(false);

        var written = loans.sendBorrowerMessage(loan.id(), borrower.id(), "Ich hole es am Freitag ab.");

        assertEquals(SenderKind.MEMBER, written.senderKind());
        assertNull(written.senderStationUid());
        assertEquals(borrower.id(), written.senderMemberId());
        assertTrue(loans.loanMessages(loan.id()).contains(written));
        assertTrue(
                loans.getMessages(loan.id(), lender.id()).stream().noneMatch(message -> message.id() == written.id()),
                "the partners' message never carries a borrower's");
        verifyNoInteractions(httpClient);
    }

    @Test
    void aGuestWritesWithoutAMember() {
        var loan = loans.openBorrowerLoan(
                lender.id(),
                new LoanBorrower.Guest(guestId("gast@example.test"), "Gast"),
                FIRST,
                LAST,
                "",
                null,
                List.of(tent(null)),
                null,
                false);

        var written = loans.sendBorrowerMessage(loan.id(), borrower.id(), "Danke!");

        assertEquals(SenderKind.GUEST, written.senderKind());
        assertNull(written.senderMemberId());
    }

    @Test
    void aBorrowerCannotWriteOnALoanBetweenStations() {
        var stationLoan =
                lendingRepo.createRequest(partner.uid(), lender.uid(), FIRST, LAST, manager.id(), null, null, "Fest");

        refusedWith(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> loans.sendBorrowerMessage(stationLoan.id(), borrower.id(), "Hallo"));
    }

    /**
     * A partner asking about a loan to a member by its uid learns nothing: it is refused as though there
     * were no such loan.
     */
    @Test
    void aPartnerNeverReachesALoanToAMember() {
        var loan = openForMember(false);
        var serving = new ServingPartner(
                federationRepo
                        .findPartnerByStationAndRemoteUid(lender.id(), partner.uid())
                        .orElseThrow(),
                partner.uid());

        refusedWith(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> federated.serveMessages(serving, loan.uid()));
        refusedWith(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> federated.serveStatus(
                        serving, loan.uid(), new RemoteLendingStatus(LendingStatus.DECLINED, null)));
        refusedWith(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> federated.serveNotice(serving, loan.uid(), new RemoteLendingNotice("Somebody")));
        refusedWith(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> federated.serveRequest(
                        serving, new RemoteLendingRequest(loan.uid(), FIRST, LAST, "Fest", List.of())));
        assertEquals(
                LendingStatus.REQUESTED,
                loans.findRequest(loan.id()).orElseThrow().status());
    }

    @Test
    void aDeletedMemberLeavesTheLoanWithAPlaceholder() {
        var otherAccount = accountRepo.create("borrower-loan-gone@test.com", "Gone", "Soon");
        var leaving = stationMemberRepo.create(lender.id(), otherAccount.id());
        var loan = loans.openBorrowerLoan(
                lender.id(),
                new LoanBorrower.Member(leaving.id(), "Gone Soon"),
                FIRST,
                LAST,
                "",
                null,
                List.of(tent(null)),
                null,
                false);

        assertEquals(1, new LoanBorrowers(lendingRepo).memberDeleted(leaving.id()));

        var kept = loans.findRequest(loan.id()).orElseThrow();
        assertNull(kept.borrowerMemberId());
        assertEquals(GenericGdprDeleter.ANONYMIZE_TEXT, kept.borrowerName());
        assertEquals(BorrowerKind.MEMBER, kept.borrowerKind());
        accountRepo.delete(otherAccount.id());
    }
}
