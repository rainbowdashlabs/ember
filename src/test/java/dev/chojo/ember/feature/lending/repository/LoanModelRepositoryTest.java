/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.entity.LentOutItem;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.SenderKind;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The one loan model at the table: who borrows, prices on the lines, and messages of every writer.
 */
class LoanModelRepositoryTest extends RepositoryTestBase {

    private static final LocalDate FIRST = LocalDate.of(2026, 12, 20);
    private static final LocalDate LAST = LocalDate.of(2026, 12, 22);

    private static LendingRepository lendingRepo;
    private static Station lender;
    private static Station borrowing;
    private static Account account;
    private static StationMember member;
    private static int inventoryId;

    @BeforeAll
    static void setup() {
        lendingRepo = new LendingRepository();
        lender = stationRepo.create("LoanModelLender");
        borrowing = stationRepo.create("LoanModelBorrower");
        account = accountRepo.create("loan-model@test.com", "Loan", "Model");
        member = stationMemberRepo.create(lender.id(), account.id());
        inventoryId = inventoryRepo
                .create(lender.id(), "LoanModelInventory", InventoryType.INTERNAL, false)
                .id();
    }

    @AfterAll
    static void cleanup() throws SQLException {
        execute("DELETE FROM lending_request WHERE owning_station_uid = '%s';".formatted(lender.uid()));
        stationRepo.delete(lender.id());
        stationRepo.delete(borrowing.id());
        accountRepo.delete(account.id());
    }

    private static void execute(String sql) throws SQLException {
        try (var connection = dataSource.getConnection();
                var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static LendingRequest memberLoan(StationMember borrower) {
        return lendingRepo.createBorrowerLoan(
                lender.uid(), new LoanBorrower.Member(borrower.id(), "Mia Muster"), FIRST, LAST, null, "", 1200);
    }

    @Test
    void aLoanBetweenStationsIsAStationLoan() {
        var loan =
                lendingRepo.createRequest(borrowing.uid(), lender.uid(), FIRST, LAST, member.id(), null, null, "Fest");

        assertEquals(BorrowerKind.STATION, loan.borrowerKind());
        assertEquals(borrowing.uid(), loan.requestingStationUid());
        assertNull(loan.borrowerName());
        assertNull(loan.estimateCents());
    }

    @Test
    void aMemberLoanIsReadBackAsWritten() {
        var loan = memberLoan(member);

        var read = lendingRepo.findRequestById(loan.id()).orElseThrow();
        assertEquals(BorrowerKind.MEMBER, read.borrowerKind());
        assertEquals(member.id(), read.borrowerMemberId());
        assertEquals("Mia Muster", read.borrowerName());
        assertEquals(1200, read.estimateCents());
        assertNull(read.requestingStationUid());
        assertTrue(lendingRepo.findRequestsByStation(lender.uid()).contains(read));
    }

    @Test
    void aGuestLoanNamesItsGuest() {
        int guestId = new LendingGuestRepository()
                .saveConfirmed(lender.id(), "Gast", "gast@example.test", null, "[]")
                .id();
        var loan = lendingRepo.createBorrowerLoan(
                lender.uid(), new LoanBorrower.Guest(guestId, "Gast"), FIRST, LAST, member.id(), "Sommerfest", null);

        assertEquals(BorrowerKind.GUEST, loan.borrowerKind());
        assertEquals(guestId, loan.borrowerGuestId());
        assertEquals(member.id(), loan.createdBy());
        assertEquals("Sommerfest", loan.occasion());
    }

    @Test
    void theBorrowerHasToFitTheKind() {
        assertThrows(
                SQLException.class,
                () -> execute("""
                        INSERT INTO lending_request(owning_station_uid, status, requested_date_from, requested_date_to)
                        VALUES ('%s', 'REQUESTED', '2026-12-20', '2026-12-21');""".formatted(lender.uid())),
                "a loan between stations names the borrowing station");
        assertThrows(
                SQLException.class,
                () -> execute("""
                        INSERT INTO lending_request(owning_station_uid, requesting_station_uid, borrower_kind, borrower_name,
                                                    status, requested_date_from, requested_date_to)
                        VALUES ('%s', '%s', 'MEMBER', 'Mia', 'REQUESTED', '2026-12-20', '2026-12-21');""".formatted(lender.uid(), borrowing.uid())),
                "a loan to a member names no station");
        assertThrows(SQLException.class, () -> execute("""
                        INSERT INTO lending_request(owning_station_uid, borrower_kind, status, requested_date_from,
                                                    requested_date_to)
                        VALUES ('%s', 'GUEST', 'REQUESTED', '2026-12-20', '2026-12-21');""".formatted(lender.uid())), "a loan to a guest keeps a name");
        assertThrows(
                SQLException.class,
                () -> execute("""
                        INSERT INTO lending_request(owning_station_uid, borrower_kind, borrower_member_id, borrower_name,
                                                    status, requested_date_from, requested_date_to)
                        VALUES ('%s', 'GUEST', %d, 'Gast', 'REQUESTED', '2026-12-20', '2026-12-21');""".formatted(lender.uid(), member.id())),
                "a loan to a guest names no member");
    }

    @Test
    void aLineKeepsItsPricesAndNoPriceIsBelowZero() {
        var loan = memberLoan(member);

        var line = lendingRepo.addRequestItem(
                loan.id(),
                inventoryId,
                null,
                null,
                2,
                null,
                new LendingRepository.OfferedIds(inventoryId, null, null),
                new LinePrice(250, 800, 1500, null, "Kaution"));

        assertEquals(loan.id(), line.requestId());
        assertEquals(
                new LinePrice(250, 800, 1500, null, "Kaution"),
                lendingRepo.findLinePrices(loan.id()).get(line.id()));
        assertThrows(
                SQLException.class,
                () -> execute(
                        "UPDATE lending_request_item SET price_week_cents = -1 WHERE id = %d;".formatted(line.id())));
    }

    /**
     * The current names of the kinds and pieces lines ask for are read at once, and a line whose kind was deleted is
     * found as one whose gear is gone, while it keeps the name it was made with.
     */
    @Test
    void theNamesOfALinesGearAreReadAndGoneGearIsFound() {
        var loan = memberLoan(member);
        int bench = artRepo.create(inventoryId, "Bierbank", "", 0).id();
        int table = inventoryRepo
                .createItem(inventoryId, "BT-01", "Biertisch", null, null)
                .id();
        var benches = lendingRepo.addRequestItem(
                loan.id(),
                inventoryId,
                null,
                bench,
                6,
                null,
                new LendingRepository.OfferedIds(inventoryId, bench, null));
        var whole = lendingRepo.addRequestItem(
                loan.id(), inventoryId, null, null, 1, null, new LendingRepository.OfferedIds(inventoryId, null, null));

        assertEquals(Map.of(bench, "Bierbank"), artRepo.findNamesByIds(List.of(bench)));
        assertEquals(Map.of(table, "Biertisch"), inventoryRepo.findItemNamesByIds(List.of(table)));
        assertEquals(Set.of(), lendingRepo.findLinesWhoseGearIsGone(List.of(benches.id(), whole.id())));

        artRepo.delete(bench);

        assertEquals(Set.of(benches.id()), lendingRepo.findLinesWhoseGearIsGone(List.of(benches.id(), whole.id())));
        assertEquals(
                "Bierbank",
                lendingRepo.findItemsByRequest(loan.id()).stream()
                        .filter(line -> line.id() == benches.id())
                        .findFirst()
                        .orElseThrow()
                        .label());
    }

    @Test
    void messagesOfEveryWriterAreKeptAndOnlyStationsReachTheContract() {
        var loan = memberLoan(member);

        var station = lendingRepo.createMessage(loan.id(), lender.uid(), null, "Genehmigt", true);
        var own = lendingRepo.createLoanMessage(loan.id(), SenderKind.MEMBER, null, member.id(), "Danke", false);

        assertEquals(
                List.of(station.id(), own.id()),
                lendingRepo.findLoanMessages(loan.id()).stream()
                        .map(message -> message.id())
                        .toList());
        assertEquals(
                List.of(station.id()),
                lendingRepo.findMessagesByRequest(loan.id()).stream()
                        .map(message -> message.id())
                        .toList());
        assertEquals(
                List.of(station.id()),
                lendingRepo.findLocalMessages(loan.id(), lender.uid()).stream()
                        .map(message -> message.id())
                        .toList());
        assertThrows(
                SQLException.class,
                () -> execute(
                        "UPDATE lending_message SET sender_station_uid = NULL WHERE id = %d;".formatted(station.id())),
                "a station's message names the station");
    }

    /** What is out of an inventory names the member who has it, as a loan to a station names the station. */
    @Test
    void gearLentToAMemberIsShownWithTheirName() {
        var loan = memberLoan(member);
        lendingRepo.addRequestItem(loan.id(), inventoryId, null, null, 1, null);
        lendingRepo.updateRequestStatus(loan.id(), LendingStatus.LENT);

        var out = lendingRepo.findLentOutByInventory(inventoryId, lender.uid()).stream()
                .filter(line -> line.requestId() == loan.id())
                .toList();

        assertEquals(
                List.of("Mia Muster"),
                out.stream().map(LentOutItem::requestingStationName).toList());
    }

    /** The claims the availability counts name the member a loan goes to. */
    @Test
    void aClaimOfALoanToAMemberNamesTheMember() {
        var loan = memberLoan(member);
        lendingRepo.addRequestItem(loan.id(), inventoryId, null, null, 1, null);
        lendingRepo.updateRequestStatus(loan.id(), LendingStatus.APPROVED);

        var claims = new EquipmentAvailabilityRepository().loanClaims(lender.id(), FIRST, LAST, null);

        assertTrue(claims.stream().anyMatch(claim -> "Mia Muster".equals(claim.partnerName())));
    }

    @Test
    void aDeletedMemberIsTakenOffTheLoanAndTheNameReplaced() {
        var otherAccount = accountRepo.create("loan-model-gone@test.com", "Gone", "Soon");
        var leaving = stationMemberRepo.create(lender.id(), otherAccount.id());
        var loan = memberLoan(leaving);
        lendingRepo.setBillingAddress(loan.id(), "Weg 1");

        assertEquals(1, lendingRepo.forgetBorrowingMember(leaving.id(), "Gelöscht"));
        stationMemberRepo.delete(leaving.id());

        var kept = lendingRepo.findRequestById(loan.id()).orElseThrow();
        assertNull(kept.borrowerMemberId());
        assertEquals("Gelöscht", kept.borrowerName());
        assertTrue(lendingRepo.billingAddress(loan.id()).isEmpty());
        accountRepo.delete(otherAccount.id());
    }

    @Test
    void aMemberDeletedWithoutBeingForgottenLeavesTheLoanStanding() {
        var otherAccount = accountRepo.create("loan-model-dropped@test.com", "Dropped", "Member");
        var leaving = stationMemberRepo.create(lender.id(), otherAccount.id());
        var loan = memberLoan(leaving);

        stationMemberRepo.delete(leaving.id());

        var kept = lendingRepo.findRequestById(loan.id()).orElseThrow();
        assertNull(kept.borrowerMemberId());
        assertEquals("Mia Muster", kept.borrowerName());
        accountRepo.delete(otherAccount.id());
    }
}
