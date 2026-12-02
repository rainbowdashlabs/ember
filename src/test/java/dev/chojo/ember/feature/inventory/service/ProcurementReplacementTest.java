/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemLoss;
import dev.chojo.ember.feature.inventory.entity.ProcurementStage;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Procurements are planned before they are ordered, and one can replace a lost or damaged piece: its
 * delivery books that piece into the loss book and deletes it.
 */
class ProcurementReplacementTest extends RepositoryTestBase {
    private ProcurementService service;
    private ItemLossService losses;
    private Station station;
    private Account account;
    private StationMember member;
    private int jackets;
    private int boots;

    @BeforeEach
    void setup() {
        losses = newItemLossService();
        service = new ProcurementService(
                procurementRepo,
                inventoryService,
                inventoryRepo,
                clusterRepo,
                itemCustodyService,
                itemMovementService,
                stationMemberRepo,
                accountRepo,
                new DomainEventBus(Set.of()),
                losses);
        station = stationRepo.create("Replacement " + System.nanoTime());
        account = accountRepo.create("replace-" + System.nanoTime() + "@test.com", "Rita", "Ersatz");
        member = stationMemberRepo.create(station.id(), account.id());
        jackets = inventoryRepo
                .create(station.id(), "Jacken", InventoryType.INTERNAL, false)
                .id();
        boots = inventoryRepo
                .create(station.id(), "Stiefel", InventoryType.INTERNAL, false)
                .id();
    }

    @AfterEach
    void cleanup() {
        inventoryRepo.delete(jackets);
        inventoryRepo.delete(boots);
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    private ItemMovementService.Actor actor() {
        return new ItemMovementService.Actor(member.id(), true, false);
    }

    private InventoryItem lostJacket() {
        var jacket = inventoryRepo.createItem(jackets, "J-1", "Jacke", null, null);
        inventoryService.assignItem(jacket.id(), member.id(), "Rita Ersatz");
        inventoryService.markLost(jacket.id(), "Beim Zeltlager liegen gelassen", member.id());
        return jacket;
    }

    @Test
    void aNewProcurementIsPlannedUntilMarkedOrdered() {
        var order = service.create(station.id(), jackets, member.id(), null, "");
        assertEquals(ProcurementStage.PLANNED, order.stage());

        service.setOrdered(order.id(), member.id());
        var ordered = service.findById(order.id()).orElseThrow();
        assertEquals(ProcurementStage.ORDERED, ordered.stage());
        assertEquals(member.id(), ordered.orderedBy());

        service.setOrdered(order.id(), member.id());
        assertEquals(
                ordered.orderedAt(), service.findById(order.id()).orElseThrow().orderedAt());

        service.setOrdered(order.id(), null);
        var planned = service.findById(order.id()).orElseThrow();
        assertEquals(ProcurementStage.PLANNED, planned.stage());
        assertNull(planned.orderedBy());
    }

    @Test
    void aDeliveredProcurementCannotBeMarkedOrdered() {
        var order = service.create(station.id(), jackets, null, null, "");
        service.fulfill(order.id(), actor());

        var refused = assertThrows(RefusalResponse.class, () -> service.setOrdered(order.id(), member.id()));
        assertEquals(InventoryRefusal.PROCUREMENT_NOT_OPEN_TO_ORDER, refused.refusal());
    }

    @Test
    void deliveringAReplacementBooksTheLostPieceAndDeletesIt() {
        var jacket = lostJacket();
        var order = service.create(station.id(), jackets, member.id(), null, "Ersatz", null, jacket.id());

        assertTrue(service.fulfill(order.id(), actor()));

        assertTrue(inventoryRepo.findItemById(jacket.id()).isEmpty());
        var booked = losses.lossesOf(station.id(), member.id());
        assertEquals(1, booked.size());
        var entry = booked.getFirst();
        assertEquals("Jacke", entry.itemName());
        assertEquals("J-1", entry.internalId());
        assertEquals("Jacken", entry.inventoryName());
        assertEquals("Beim Zeltlager liegen gelassen", entry.note());
        assertNotNull(entry.lostAt());
        assertEquals(order.id(), entry.procurementId());
    }

    @Test
    void settlingAReplacementFromStockBooksTheLostPiece() {
        var jacket = lostJacket();
        var spare = inventoryRepo.createItem(jackets, "J-9", "Jacke", null, null);
        var order = service.create(station.id(), jackets, member.id(), null, "", null, jacket.id());

        service.issueFromStock(order.id(), spare.id(), actor());

        assertTrue(inventoryRepo.findItemById(jacket.id()).isEmpty());
        assertEquals(1, losses.lossesOf(station.id(), member.id()).size());
        assertNotNull(service.findById(order.id()).orElseThrow().fulfilledAt());
    }

    @Test
    void aDamagedPieceIsBookedWithItsDamageNote() {
        var jacket = inventoryRepo.createItem(jackets, "J-2", "Jacke", null, null);
        inventoryRepo.markDefect(jacket.id(), "Reißverschluss kaputt", member.id());
        var order = service.create(station.id(), jackets, null, null, "", null, jacket.id());

        service.fulfill(order.id(), actor());

        assertTrue(inventoryRepo.findItemById(jacket.id()).isEmpty());
        var entry = onlyEntry();
        assertEquals("Reißverschluss kaputt", entry.note());
        assertNotNull(entry.damagedAt());
        assertNull(entry.memberId());
    }

    @Test
    void aPieceFoundAgainBeforeTheDeliveryStays() {
        var jacket = lostJacket();
        var order = service.create(station.id(), jackets, member.id(), null, "", null, jacket.id());
        inventoryService.markFound(jacket.id());

        assertTrue(service.fulfill(order.id(), actor()));

        assertTrue(inventoryRepo.findItemById(jacket.id()).isPresent());
        assertTrue(losses.lossesOf(station.id(), member.id()).isEmpty());
    }

    @Test
    void aPieceInOrderCannotBeReplaced() {
        var jacket = inventoryRepo.createItem(jackets, "J-3", "Jacke", null, null);

        var refused = assertThrows(
                RefusalResponse.class, () -> service.create(station.id(), jackets, null, null, "", null, jacket.id()));
        assertEquals(InventoryRefusal.REPLACED_PIECE_IN_ORDER, refused.refusal());
    }

    @Test
    void aReplacementGoesIntoTheInventoryOfItsPiece() {
        var jacket = lostJacket();

        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.create(station.id(), boots, member.id(), null, "", null, jacket.id()));
        assertEquals(InventoryRefusal.PROCUREMENT_REPLACES_ELSEWHERE, refused.refusal());
    }

    @Test
    void aPieceHasOneReplacementAtATime() {
        var jacket = lostJacket();
        service.create(station.id(), jackets, member.id(), null, "", null, jacket.id());

        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.create(station.id(), jackets, member.id(), null, "", null, jacket.id()));
        assertEquals(InventoryRefusal.PROCUREMENT_REPLACEMENT_PLANNED, refused.refusal());
        assertTrue(service.openReplacing(jacket.id()).isPresent());
    }

    @Test
    void anotherStationsPieceCannotBeReplaced() {
        var other = stationRepo.create("Replacement other " + System.nanoTime());
        var foreign = inventoryRepo.create(other.id(), "Fremd", InventoryType.INTERNAL, false);
        try {
            var piece = inventoryRepo.createItem(foreign.id(), null, "Fremdjacke", null, null);
            inventoryService.markLost(piece.id(), null, null);

            var refused = assertThrows(
                    RefusalResponse.class, () -> losses.markReplaced(station.id(), piece.id(), member.id(), null));
            assertEquals(InventoryRefusal.REPLACED_PIECE_NOT_HERE, refused.refusal());
        } finally {
            inventoryRepo.delete(foreign.id());
            stationRepo.delete(other.id());
        }
    }

    @Test
    void aPieceBookedByHandLeavesTheOrderAsAnOrderOfItsOwn() {
        var jacket = lostJacket();
        var order = service.create(station.id(), jackets, member.id(), null, "", null, jacket.id());

        var entry = losses.markReplaced(station.id(), jacket.id(), member.id(), null);

        assertNull(entry.procurementId());
        assertTrue(inventoryRepo.findItemById(jacket.id()).isEmpty());
        assertNull(service.findById(order.id()).orElseThrow().replacesItemId());
    }

    /** The one entry of the station's loss book, for a piece nobody held. */
    private ItemLoss onlyEntry() {
        var rows = query("SELECT * FROM inventory_item_loss WHERE station_id = :station;")
                .single(call().bind("station", station.id()))
                .map(ItemLoss.map())
                .all();
        assertEquals(1, rows.size());
        return rows.getFirst();
    }
}
