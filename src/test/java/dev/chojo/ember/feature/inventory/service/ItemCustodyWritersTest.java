/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.inventory.entity.CheckItemRequest;
import dev.chojo.ember.feature.inventory.entity.CheckResult;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemCorrection;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.ItemMovement;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.entity.MovementPurpose;
import dev.chojo.ember.feature.inventory.entity.MovementState;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Every direct write on a piece asks the custody guard first, each with what it may find on the piece.
 */
class ItemCustodyWritersTest extends RepositoryTestBase {
    private static final AtomicInteger CODES = new AtomicInteger();
    private static final LendingRepository LENDING = new LendingRepository();

    private static Station station;
    private static Station partner;
    private static Account account;
    private static StationMember member;
    private static int inventoryId;
    private static int containerId;
    private static ItemMovementService.Actor team;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("WritersStation");
        partner = stationRepo.create("WritersPartner");
        account = accountRepo.create("writers@test.com", "Wri", "Ter");
        member = stationMemberRepo.create(station.id(), account.id());
        inventoryId = inventoryRepo
                .create(station.id(), "Helme", InventoryType.INTERNAL, false)
                .id();
        containerId = containerRepo
                .create(station.id(), null, null, "Regal", null, "", null)
                .id();
        team = new ItemMovementService.Actor(member.id(), true);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(partner.id());
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    private int piece() {
        return inventoryRepo
                .createItem(inventoryId, "W-" + CODES.incrementAndGet(), "Helm", null, null, ItemOwner.STATION, null)
                .id();
    }

    private int pieceWithMember() {
        int id = piece();
        itemCustodyService.assignToMember(id, member.id(), "Wri Ter");
        return id;
    }

    private int lostPiece() {
        int id = pieceWithMember();
        itemCustodyService.markLost(id, null, null);
        return id;
    }

    private ItemMovement exchange(int itemId) {
        return itemMovementService.create(
                station.id(),
                MovementPurpose.EXCHANGE,
                member.id(),
                "Wri Ter",
                itemId,
                inventoryId,
                null,
                null,
                "Kaputt",
                team,
                null);
    }

    private ItemMovement plannedHandOut(int itemId) {
        return itemMovementService.create(
                station.id(),
                MovementPurpose.ISSUE,
                member.id(),
                "Wri Ter",
                null,
                inventoryId,
                null,
                null,
                "Für den Dienst",
                team,
                itemId);
    }

    private void setAsideForALoan(int itemId) {
        var request = LENDING.createRequest(
                partner.uid(),
                station.uid(),
                LocalDate.now(),
                LocalDate.now().plusDays(5),
                member.id(),
                null,
                null,
                "");
        var line = LENDING.addRequestItem(request.id(), inventoryId, null, null, 1, null);
        LENDING.assignItem(line.id(), itemId);
        LENDING.updateRequestStatus(request.id(), LendingStatus.APPROVED);
    }

    private static void refusedWith(InventoryRefusal expected, Executable write) {
        assertEquals(expected, assertThrows(RefusalResponse.class, write).refusal());
    }

    private ItemCustody custodyOf(int itemId) {
        return inventoryRepo.findItemById(itemId).orElseThrow().custody();
    }

    @Test
    void aLossIsRefusedOnAPieceAMovementOrALoanHolds() {
        int settingOut = pieceWithMember();
        exchange(settingOut);
        int promised = piece();
        plannedHandOut(promised);
        int onLoan = piece();
        setAsideForALoan(onLoan);

        refusedWith(
                InventoryRefusal.MOVEMENT_PIECE_ALREADY_ON_A_MOVEMENT,
                () -> itemCustodyService.markLost(settingOut, null, null));
        refusedWith(InventoryRefusal.CUSTODY_PIECE_PROMISED, () -> itemCustodyService.markLost(promised, null, null));
        refusedWith(
                InventoryRefusal.CUSTODY_PIECE_SET_ASIDE_FOR_A_LOAN,
                () -> itemCustodyService.markLost(onLoan, null, null));
    }

    @Test
    void aLossIsWrittenOnAFreePieceAndAgainOnAMissingOne() {
        int free = pieceWithMember();
        itemCustodyService.markLost(free, "Weg", null);
        assertEquals(ItemCustody.LOST, custodyOf(free));

        assertDoesNotThrow(() -> itemCustodyService.markLost(free, "Immer noch weg", null));
    }

    @Test
    void unassigningIsRefusedForAPieceSettingOutAndAllowedOtherwise() {
        int settingOut = pieceWithMember();
        exchange(settingOut);
        int plain = pieceWithMember();

        refusedWith(
                InventoryRefusal.MOVEMENT_PIECE_ALREADY_ON_A_MOVEMENT,
                () -> inventoryService.assignItem(settingOut, null, null));
        refusedWith(InventoryRefusal.CUSTODY_PIECE_LOST, () -> inventoryService.assignItem(lostPiece(), null, null));

        inventoryService.assignItem(plain, null, null);
        assertEquals(ItemCustody.WITH_OWNER, custodyOf(plain));
    }

    /** Writing off a missing piece is the usual end of a loss; deleting one a movement carries is not. */
    @Test
    void deletingIsRefusedForACarriedPieceAndAllowedForAMissingOne() {
        int settingOut = pieceWithMember();
        exchange(settingOut);
        int missing = lostPiece();

        refusedWith(
                InventoryRefusal.MOVEMENT_PIECE_ALREADY_ON_A_MOVEMENT,
                () -> inventoryService.deleteItem(settingOut, null));
        assertTrue(inventoryService.deleteItem(missing, null));
    }

    @Test
    void puttingAwayIsRefusedForWhatIsNotHereAndAllowedForAPieceOnLoan() {
        int missing = lostPiece();
        int lent = piece();
        itemCustodyService.lendToPartner(lent, partner.id());
        int settingOut = pieceWithMember();
        exchange(settingOut);
        int onLoan = piece();
        setAsideForALoan(onLoan);

        refusedWith(
                InventoryRefusal.CUSTODY_PIECE_LOST, () -> itemCustodyService.placeInContainer(missing, containerId));
        refusedWith(
                InventoryRefusal.CUSTODY_PIECE_NOT_HERE_TO_PUT_AWAY,
                () -> itemCustodyService.placeInContainer(lent, containerId));
        refusedWith(
                InventoryRefusal.MOVEMENT_PIECE_ALREADY_ON_A_MOVEMENT,
                () -> itemCustodyService.placeInContainer(settingOut, containerId));

        itemCustodyService.placeInContainer(onLoan, containerId);
        assertEquals(
                containerId, inventoryRepo.findItemById(onLoan).orElseThrow().containerId());
        assertDoesNotThrow(() -> itemCustodyService.placeInContainer(missing, null), "clearing a place claims nothing");
    }

    /** A piece out on a running loan to a member of the station. */
    private int onLoanToAMember() {
        int itemId = piece();
        var loan = LENDING.createBorrowerLoan(
                station.uid(),
                new LoanBorrower.Member(member.id(), "Wri Ter"),
                LocalDate.now(),
                LocalDate.now().plusDays(5),
                member.id(),
                "",
                null);
        var line = LENDING.addRequestItem(loan.id(), inventoryId, null, null, 1, null);
        LENDING.assignItem(line.id(), itemId);
        LENDING.updateRequestStatus(loan.id(), LendingStatus.LENT);
        itemCustodyService.lendToBorrower(itemId, loan.id());
        return itemId;
    }

    /**
     * A piece on loan to a member or a guest is away from the shelf: nobody hands it out, puts it away,
     * sends it on a movement or marks it damaged until it is back.
     */
    @Test
    void aPieceOnLoanToAMemberIsNotHereToActOn() {
        int onLoan = onLoanToAMember();
        var item = inventoryRepo.findItemById(onLoan).orElseThrow();

        assertEquals(ItemCustody.ON_LOAN, item.custody());
        assertEquals(station.id(), item.custodyStationId());
        assertFalse(ItemCustody.ON_LOAN.assignable());
        refusedWith(
                InventoryRefusal.CUSTODY_PIECE_NOT_HERE_TO_PUT_AWAY,
                () -> itemCustodyService.placeInContainer(onLoan, containerId));
        refusedWith(
                InventoryRefusal.CUSTODY_NOT_HANDED_OUT_FROM_HERE,
                () -> itemCustodyService.assignToMember(onLoan, member.id(), "Wri Ter"));
        refusedWith(InventoryRefusal.CUSTODY_PIECE_SET_ASIDE_FOR_A_LOAN, () -> exchange(onLoan));
        refusedWith(InventoryRefusal.DEFECT_ON_A_PIECE_ON_LOAN, () -> new ItemDefectService(
                        inventoryRepo,
                        itemMovementService,
                        mock(StationService.class),
                        stationMemberRepo,
                        accountRepo,
                        procurementRepo,
                        new DomainEventBus(Set.of()))
                .markDamaged(station.id(), member.id(), onLoan, "Riss"));
    }

    @Test
    void aPieceBackFromALoanRestsOnTheShelf() {
        int onLoan = onLoanToAMember();

        assertTrue(itemCustodyService.returnFromBorrower(onLoan).isPresent());

        assertEquals(ItemCustody.WITH_OWNER, custodyOf(onLoan));
        assertTrue(itemCustodyService.returnFromBorrower(onLoan).isEmpty(), "a piece not on loan stays as it is");
    }

    /** A piece is refiled under another inventory only while nothing else names it where it is. */
    @Test
    void movingToAnotherInventoryIsRefusedForACarriedPieceAndAllowedOtherwise() {
        int other = inventoryRepo
                .create(station.id(), "Helme alt", InventoryType.INTERNAL, false)
                .id();
        int settingOut = pieceWithMember();
        exchange(settingOut);
        int plain = piece();

        refusedWith(
                InventoryRefusal.MOVEMENT_PIECE_ALREADY_ON_A_MOVEMENT,
                () -> inventoryService.moveItem(settingOut, other, null));
        refusedWith(InventoryRefusal.CUSTODY_PIECE_LOST, () -> inventoryService.moveItem(lostPiece(), other, null));

        assertEquals(
                other,
                inventoryService.moveItem(plain, other, null).orElseThrow().inventoryId());
    }

    @Test
    void anOrdinaryMovementCannotSetOutWithAMissingPiece() {
        int missing = lostPiece();

        refusedWith(InventoryRefusal.CUSTODY_PIECE_LOST, () -> exchange(missing));
        assertDoesNotThrow(() -> exchange(pieceWithMember()));
    }

    /** A movement put right after its piece has set out on another chain cannot take it back. */
    @Test
    void aCorrectionCannotReopenAMovementAroundAPieceAnotherOneCarries() {
        int piece = pieceWithMember();
        ItemMovement first = exchange(piece);
        itemMovementService.cancel(first.id(), team, "Doch nicht");
        exchange(piece);

        var correction = new ItemMovementService.Correction(null, null, false, null);
        refusedWith(
                InventoryRefusal.MOVEMENT_PIECE_ALREADY_ON_A_MOVEMENT,
                () -> itemMovementService.correct(first.id(), correction, team, "Doch weiter"));
        assertEquals(
                MovementState.CANCELLED,
                itemMovementRepo.findById(first.id()).orElseThrow().state());

        var closing = new ItemMovementService.Correction(null, null, false, MovementState.CANCELLED);
        assertDoesNotThrow(() -> itemMovementService.correct(first.id(), closing, team, "Nur der Vermerk"));
    }

    /** A walk reporting a piece missing that a movement carries is refused before any of it is written. */
    @Test
    void aCheckWalkIsRefusedWholeWhenItsMissingPieceIsCarried() {
        int settingOut = pieceWithMember();
        exchange(settingOut);
        int free = pieceWithMember();
        var before = inventoryCheckRepo.latestCheckForMember(member.id()).map(check -> check.id());

        var results = List.of(
                new CheckItemRequest(free, inventoryId, CheckResult.LOST, ""),
                new CheckItemRequest(settingOut, inventoryId, CheckResult.LOST, ""));
        var refused = assertThrows(
                RefusalResponse.class,
                () -> inventoryCheckService.completeCheck(station.id(), member.id(), member.id(), results));
        assertEquals(InventoryRefusal.MOVEMENT_PIECE_ALREADY_ON_A_MOVEMENT, refused.refusal());
        var named = inventoryRepo.findItemById(settingOut).orElseThrow();
        assertEquals(
                RefusalDetail.text(named.name() + " " + named.internalId()),
                refused.detail(),
                "the refusal names the piece it means");

        assertEquals(
                before,
                inventoryCheckRepo.latestCheckForMember(member.id()).map(check -> check.id()),
                "no check was written");
        assertEquals(ItemCustody.WITH_MEMBER, custodyOf(free), "and no loss either");
    }

    /** A piece the same walk reported missing comes off the record and stays missing when it is corrected. */
    @Test
    void correctingAPieceTheWalkReportedMissingLeavesItMissing() {
        int missing = pieceWithMember();
        inventoryCheckService.completeCheck(
                station.id(),
                member.id(),
                member.id(),
                List.of(new CheckItemRequest(missing, inventoryId, CheckResult.LOST, "")));

        inventoryCheckService.correct(
                member.id(), new ItemCorrection(inventoryId, missing, null, null, null, "W-neu", null));

        var item = inventoryRepo.findItemById(missing).orElseThrow();
        assertEquals(ItemCustody.LOST, item.custody());
        assertNull(item.assignedTo());
        assertFalse(itemMovementService.isOnAMovement(missing));
    }

    /** A correction that picks a promised piece is refused before the old piece comes off the member. */
    @Test
    void aCorrectionCannotPickAPiecePromisedElsewhere() {
        int old = pieceWithMember();
        int promised = piece();
        plannedHandOut(promised);

        refusedWith(
                InventoryRefusal.CUSTODY_PIECE_PROMISED,
                () -> inventoryCheckService.correct(
                        member.id(), new ItemCorrection(inventoryId, old, promised, null, null, null, null)));
        assertEquals(member.id(), inventoryRepo.findItemById(old).orElseThrow().assignedTo(), "the old piece stays");
    }

    /** A correction cannot pick a piece that is with a partner, though nobody is named against it. */
    @Test
    void aCorrectionCannotPickAPieceThatIsNotOnTheShelf() {
        int old = pieceWithMember();
        int lent = piece();
        itemCustodyService.lendToPartner(lent, partner.id());

        refusedWith(
                InventoryRefusal.INVENTORY_CHECK_PICKED_ITEM_TAKEN,
                () -> inventoryCheckService.correct(
                        member.id(), new ItemCorrection(inventoryId, old, lent, null, null, null, null)));
    }

    /** A missing piece stays on the member's record but leaves what they count as holding. */
    @Test
    void aMissingPieceLeavesTheRequirementCount() {
        int jackets = inventoryRepo
                .create(station.id(), "Jacken " + CODES.incrementAndGet(), InventoryType.INTERNAL, false)
                .id();
        inventoryRepo.createRequirement(
                jackets, stationMemberRepo.findById(member.id()).orElseThrow().userType(), 0, null, 2);
        for (int i = 0; i < 2; i++) {
            int jacket = inventoryRepo
                    .createItem(jackets, "J-" + CODES.incrementAndGet(), "Jacke", null, null, ItemOwner.STATION, null)
                    .id();
            itemCustodyService.assignToMember(jacket, member.id(), "Wri Ter");
            if (i == 0) itemCustodyService.markLost(jacket, null, null);
        }

        var requirement = inventoryCheckService.getRequiredItems(station.id(), member.id()).stream()
                .filter(required -> required.inventoryId() == jackets)
                .findFirst()
                .orElseThrow();
        assertEquals(1, requirement.assignedQuantity(), "the missing jacket does not count");
    }
}
