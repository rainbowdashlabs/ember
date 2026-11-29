/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.entity.MovementPurpose;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Pieces are marked damaged and repaired; a damaged piece a member holds is swapped where it can be. */
class ItemDefectServiceTest extends RepositoryTestBase {
    private static final AtomicInteger CODES = new AtomicInteger();

    private Station station;
    private Account account;
    private StationMember member;
    private int inventoryId;
    private StationService stations;
    private ItemDefectService service;

    @BeforeEach
    void setup() {
        int code = CODES.incrementAndGet();
        station = stationRepo.create("DefectStation " + code);
        account = accountRepo.create("defect" + code + "@test.com", "De", "Fekt");
        member = stationMemberRepo.create(station.id(), account.id());
        inventoryId = inventoryRepo
                .create(station.id(), "Jacken", InventoryType.MIXED, false)
                .id();
        stations = mock(StationService.class);
        when(stations.isModuleEnabled(anyInt(), eq(StationModule.INVENTORY_MOVEMENTS)))
                .thenReturn(true);
        service = new ItemDefectService(inventoryRepo, itemMovementService, stations, stationMemberRepo, accountRepo);
    }

    @AfterEach
    void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    private int piece() {
        return inventoryRepo
                .createItem(inventoryId, "D-" + CODES.incrementAndGet(), "Jacke", null, null, ItemOwner.STATION, null)
                .id();
    }

    /** A piece on the shelf is marked damaged with its note, listed, and cleared again when repaired. */
    @Test
    void aPieceIsMarkedDamagedListedAndRepaired() {
        int jacket = piece();

        var marked = service.markDamaged(station.id(), member.id(), jacket, "  Reißverschluss kaputt  ");

        assertTrue(marked.item().damaged());
        assertEquals("Reißverschluss kaputt", marked.item().defectNote());
        assertEquals(member.id(), marked.item().defectBy());
        assertNull(marked.movementId(), "nobody holds the piece, so there is nothing to swap");
        assertEquals(1, service.damaged(station.id()).size());
        assertEquals("Jacken", service.damaged(station.id()).getFirst().inventoryName());

        var first = marked.item().defectAt();
        var again = service.markDamaged(station.id(), member.id(), jacket, "Auch der Ärmel");
        assertEquals(first, again.item().defectAt(), "marking again changes the note, not when it was damaged");
        assertEquals("Auch der Ärmel", again.item().defectNote());

        var repaired = service.markRepaired(jacket);
        assertFalse(repaired.damaged());
        assertNull(repaired.defectNote());
        assertTrue(service.damaged(station.id()).isEmpty());
    }

    /** A damaged piece a member holds starts a swap for it, once, and only where movements are on. */
    @Test
    void aHeldPieceStartsASwapWhereMovementsAreOn() {
        int held = piece();
        itemCustodyService.assignToMember(held, member.id(), "De Fekt");

        var marked = service.markDamaged(station.id(), member.id(), held, "Riss");

        assertNotNull(marked.movementId());
        var swap = itemMovementRepo.findById(marked.movementId()).orElseThrow();
        assertEquals(MovementPurpose.EXCHANGE, swap.purpose());
        assertNull(
                service.markDamaged(station.id(), member.id(), held, "Riss größer")
                        .movementId(),
                "a piece already damaged starts no second swap");

        int other = piece();
        itemCustodyService.assignToMember(other, member.id(), "De Fekt");
        when(stations.isModuleEnabled(anyInt(), eq(StationModule.INVENTORY_MOVEMENTS)))
                .thenReturn(false);
        var unswapped = service.markDamaged(station.id(), member.id(), other, null);
        assertTrue(unswapped.item().damaged(), "the damage is marked without a swap");
        assertNull(unswapped.movementId());
    }

    /** The swap proposes the size the member has, and only an inventory of copies starts one. */
    @Test
    void theSwapProposesTheCurrentSizeAndOnlyForCopies() {
        var sized = inventoryRepo.create(station.id(), "Hosen", InventoryType.MIXED, true);
        inventoryRepo.createSize(sized.id(), "52", 0, null);
        int size = inventoryRepo.findSizes(sized.id()).getFirst().id();
        int trousers = inventoryRepo
                .createItem(sized.id(), "H-" + CODES.incrementAndGet(), "Hose", size, null, ItemOwner.STATION, null)
                .id();
        itemCustodyService.assignToMember(trousers, member.id(), "De Fekt");

        var swap = itemMovementRepo
                .findById(service.markDamaged(station.id(), member.id(), trousers, null)
                        .movementId())
                .orElseThrow();
        assertEquals(size, swap.oldSizeId());
        assertEquals(size, swap.newSizeId());
        assertEquals(trousers, swap.outgoingItemId());

        var drawer = inventoryRepo.create(station.id(), "Werkzeug", InventoryType.MIXED, false, false);
        int drill = inventoryRepo
                .createItem(drawer.id(), "W-" + CODES.incrementAndGet(), "Bohrer", null, null, ItemOwner.STATION, null)
                .id();
        itemCustodyService.assignToMember(drill, member.id(), "De Fekt");
        assertNull(
                service.markDamaged(station.id(), member.id(), drill, null).movementId(),
                "an inventory of different things has nothing to swap for");
    }

    /** A piece a movement already carries is marked without a second swap. */
    @Test
    void aPieceOnAMovementStartsNoSwap() {
        int held = piece();
        itemCustodyService.assignToMember(held, member.id(), "De Fekt");
        itemMovementService.create(
                station.id(),
                MovementPurpose.EXCHANGE,
                member.id(),
                "De Fekt",
                held,
                inventoryId,
                null,
                null,
                "",
                new ItemMovementService.Actor(member.id(), true),
                null);

        var marked = service.markDamaged(station.id(), member.id(), held, null);

        assertTrue(marked.item().damaged());
        assertNull(marked.movementId());
    }

    /** Changing the note keeps who first marked the piece, and a lost piece leaves the list. */
    @Test
    void theReporterStaysAndALostPieceLeavesTheList() {
        var otherAccount = accountRepo.create("defect-other" + CODES.incrementAndGet() + "@test.com", "An", "Dere");
        var other = stationMemberRepo.create(station.id(), otherAccount.id());
        int jacket = piece();
        service.markDamaged(station.id(), member.id(), jacket, "Riss");

        assertEquals(
                member.id(),
                service.markDamaged(station.id(), other.id(), jacket, "Großer Riss")
                        .item()
                        .defectBy());
        assertEquals("De Fekt", service.damaged(station.id()).getFirst().markedByName());

        itemCustodyService.markLost(jacket, null, null);
        assertTrue(service.damaged(station.id()).isEmpty(), "a piece given up is no longer waiting for repair");
        stationMemberRepo.delete(other.id());
        accountRepo.delete(otherAccount.id());
    }

    /** A lost piece and a note longer than the limit are refused. */
    @Test
    void aLostPieceAndAnOverlongNoteAreRefused() {
        int lost = piece();
        itemCustodyService.markLost(lost, null, null);
        assertEquals(
                InventoryRefusal.CUSTODY_PIECE_LOST,
                assertThrows(RefusalResponse.class, () -> service.markDamaged(station.id(), member.id(), lost, null))
                        .refusal());

        int jacket = piece();
        String overlong = "x".repeat(ItemDefectService.NOTE_LIMIT + 1);
        assertEquals(
                InventoryRefusal.DEFECT_NOTE_TOO_LONG,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.markDamaged(station.id(), member.id(), jacket, overlong))
                        .refusal());
    }
}
