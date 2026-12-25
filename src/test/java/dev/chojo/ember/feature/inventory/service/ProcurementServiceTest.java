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
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemCustody;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.entity.MovementPurpose;
import dev.chojo.ember.feature.inventory.entity.MovementState;
import dev.chojo.ember.feature.inventory.entity.Procurement;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ProcurementServiceTest extends RepositoryTestBase {
    private static ProcurementService service;
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int inventoryId;
    private static int procurementId;

    @BeforeAll
    static void setup() {
        var inventoryService = new InventoryService(
                inventoryRepo,
                artRepo,
                fieldDefinitionService,
                itemCustodyService,
                clusterRepo,
                clusterStationGroupRepo);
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
                newItemLossService());
        station = stationRepo.create("ProcStation");
        account = accountRepo.create("proc-svc@test.com", "Proc", "Tester");
        member = stationMemberRepo.create(station.id(), account.id());
        var inv = inventoryRepo.create(station.id(), "Jackets", InventoryType.INTERNAL, false);
        inventoryId = inv.id();
    }

    @AfterAll
    static void cleanup() {
        inventoryRepo.delete(inventoryId);
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    @Test
    @Order(1)
    void create() {
        var proc = service.create(station.id(), inventoryId, member.id(), null, "Need a new jacket");
        assertNotNull(proc);
        assertEquals(member.id(), proc.memberId());
        assertNull(proc.fulfilledAt());
        procurementId = proc.id();
    }

    @Test
    @Order(1)
    void anOrderForAnInventoryThatIsNotThereIsRefused() {
        var refused = assertThrows(
                RefusalResponse.class, () -> service.create(station.id(), Integer.MAX_VALUE, member.id(), null, ""));

        assertEquals(InventoryRefusal.INVENTORY_NOT_HERE_ON_PROCUREMENT, refused.refusal());
    }

    /**
     * An order is placed against an inventory of the station placing it. Naming another station's
     * inventory would put an order, and on fulfilment a new item, into a store the caller does not
     * run, so it is answered as though the inventory were not there.
     */
    @Test
    @Order(1)
    void anOrderForAnotherStationsInventoryIsRefused() {
        var other = stationRepo.create("Procurement Other " + System.nanoTime());
        var foreign = inventoryRepo.create(other.id(), "Boots", InventoryType.INTERNAL, false);
        try {
            var refused = assertThrows(
                    RefusalResponse.class, () -> service.create(station.id(), foreign.id(), member.id(), null, ""));

            assertEquals(InventoryRefusal.INVENTORY_NOT_HERE_ON_PROCUREMENT, refused.refusal());
            assertTrue(service.findByStation(other.id()).isEmpty());
        } finally {
            inventoryRepo.delete(foreign.id());
            stationRepo.delete(other.id());
        }
    }

    @Test
    @Order(2)
    void findById() {
        assertTrue(service.findById(procurementId).isPresent());
    }

    @Test
    @Order(3)
    void findOpen() {
        var open = service.findOpen(station.id());
        assertTrue(open.stream().anyMatch(p -> p.id() == procurementId));
    }

    @Test
    @Order(10)
    void fulfill() {
        assertTrue(service.fulfill(procurementId, new ItemMovementService.Actor(0, true)));
        var proc = service.findById(procurementId).orElseThrow();
        assertNotNull(proc.fulfilledAt());
    }

    /**
     * What arrives against an order is on its way to whoever it was ordered for, not in their hands.
     *
     * <p>An order is a promise: the piece turns up at the station and somebody gives it to the member
     * at the next duty. Writing it straight onto them recorded a hand-over that had not happened, and
     * the shelf then showed a piece was gone that was still lying there.
     */
    @Test
    @Order(12)
    void whatArrivesAgainstAnOrderIsOnItsWayToTheMember() {
        var ordered = service.create(station.id(), inventoryId, member.id(), null, "Neue Jacke");

        assertTrue(service.fulfill(ordered.id(), new ItemMovementService.Actor(0, true)));

        var handOut = itemMovementService.findByMember(member.id()).stream()
                .filter(movement -> movement.purpose() == MovementPurpose.ISSUE)
                .filter(movement -> movement.state() == MovementState.OPEN)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the order should have set a hand-out going"));

        assertNotNull(handOut.incomingItemId(), "the piece that arrived is the one promised");
        var piece = inventoryRepo.findItemById(handOut.incomingItemId()).orElseThrow();
        assertNull(piece.assignedTo(), "and it is not on the member until somebody hands it over");
        assertEquals(inventoryId, piece.inventoryId(), "it landed in the inventory that was ordered from");

        itemMovementService.abandon(handOut.id(), "Test vorbei");
    }

    @Test
    @Order(11)
    void fulfilledNotInOpen() {
        var open = service.findOpen(station.id());
        assertFalse(open.stream().anyMatch(p -> p.id() == procurementId));
    }

    @Test
    @Order(20)
    void cancel() {
        var proc2 = service.create(station.id(), inventoryId, member.id(), null, "Cancel me");
        assertTrue(service.delete(proc2.id()));
        assertTrue(service.findById(proc2.id()).isEmpty());
    }

    @Test
    @Order(30)
    void findByStation() {
        assertFalse(service.findByStation(station.id()).isEmpty());
    }

    @Test
    @Order(31)
    void fulfillMissing() {
        assertFalse(service.fulfill(999999, new ItemMovementService.Actor(0, true)));
    }

    @Test
    @Order(32)
    void deleteMissing() {
        assertFalse(service.delete(999999));
    }

    /**
     * A piece already on the shelf answers an order only in the size that was ordered and only while
     * nothing else has promised it. Settling the order with it hands that piece out and writes nothing
     * new down, since nothing arrived.
     */
    @Test
    @Order(50)
    void anOrderIsSettledWithAMatchingPieceFromStorage() {
        var sized = inventoryRepo.create(station.id(), "Stiefel", InventoryType.INTERNAL, true);
        inventoryRepo.createSize(sized.id(), "42", 0, null);
        inventoryRepo.createSize(sized.id(), "44", 1, null);
        var sizes = inventoryRepo.findSizes(sized.id());
        int ordered = sizes.getFirst().id();
        int other = sizes.getLast().id();
        var fits = inventoryRepo.createItem(sized.id(), "S-1", "Stiefel 42", ordered, null);
        inventoryRepo.createItem(sized.id(), "S-2", "Stiefel 44", other, null);
        var order = service.create(station.id(), sized.id(), member.id(), ordered, "");

        var stock = service.stockFor(order);
        assertEquals(1, stock.size(), "only the piece in the ordered size is offered");
        assertEquals(fits.id(), stock.getFirst().id());

        var handOut = service.issueFromStock(order.id(), fits.id(), new ItemMovementService.Actor(member.id(), true));

        assertEquals(MovementPurpose.ISSUE, handOut.purpose());
        assertNotNull(service.findById(order.id()).orElseThrow().fulfilledAt(), "the order is settled");
        assertEquals(2, inventoryRepo.findItems(sized.id()).size(), "and no new piece was written down");
        var promised = inventoryRepo.findItemById(fits.id()).orElseThrow();
        assertTrue(itemMovementService.isOnAMovement(promised.id()), "the piece is on its way to the member");

        var second = service.create(station.id(), sized.id(), member.id(), ordered, "");
        assertTrue(service.stockFor(second).isEmpty(), "a promised piece is not offered again");
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.issueFromStock(second.id(), fits.id(), new ItemMovementService.Actor(member.id(), true)));
        assertEquals(InventoryRefusal.PROCUREMENT_PIECE_NOT_IN_STOCK, refused.refusal());

        itemMovementService.abandon(handOut.id(), "Test vorbei");
        service.delete(second.id());
    }

    /** An order for nobody has nobody to hand a piece to, so nothing in storage is offered for it. */
    @Test
    @Order(51)
    void anOrderForNobodyIsNotSettledFromStorage() {
        var order = service.create(station.id(), inventoryId, null, null, "");
        inventoryRepo.createItem(inventoryId, "", "Jacke", null, null);

        assertTrue(service.stockFor(order).isEmpty());
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.issueFromStock(order.id(), 1, new ItemMovementService.Actor(member.id(), true)));
        assertEquals(InventoryRefusal.PROCUREMENT_FOR_NOBODY_FROM_STOCK, refused.refusal());

        service.delete(order.id());
    }

    /**
     * A cluster orders for its own store, so the order names nobody and what arrives belongs to the
     * cluster and rests there, rather than landing on a person its station does not have.
     */
    @Test
    @Order(40)
    void anOrderForNobodyArrivesInTheClustersOwnStore() {
        var home = stationRepo.create("Träger Beschaffung");
        var cluster = clusterRepo.create("Kreisverband Beschaffung", null, home.id());
        var pool = inventoryRepo.create(home.id(), "Einsatzkleidung", InventoryType.EXTERNAL, false);

        var ordered = service.create(home.id(), pool.id(), null, null, "Nachbestellung");
        assertNull(ordered.memberId(), "an order need not be for anybody");

        assertTrue(service.fulfill(ordered.id(), new ItemMovementService.Actor(0, true)));

        var arrived = inventoryRepo.findItemsOwnedByCluster(cluster.id());
        assertEquals(1, arrived.size(), "one piece, belonging to the cluster that ordered it");
        assertEquals(ItemCustody.WITH_OWNER, arrived.getFirst().custody(), "resting in its own store");
        assertNull(arrived.getFirst().assignedTo(), "and on nobody");

        inventoryRepo.deleteItem(arrived.getFirst().id());
        inventoryRepo.delete(pool.id());
        clusterRepo.delete(cluster.id());
        stationRepo.delete(home.id());
    }

    /**
     * Gear bought in advance comes as lines of sizes, quantities and prices per piece. Each piece becomes an order
     * for nobody with its line's price, and what arrives against one rests in the station's storage.
     */
    @Test
    @Order(41)
    void piecesBoughtForStorageBecomeOneOrderEachWithTheirPrice() {
        int stock = inventoryRepo
                .create(station.id(), "Vorrat", InventoryType.INTERNAL, false)
                .id();
        try {
            inventoryRepo.createSize(stock, "L", 0, null);
            inventoryRepo.createSize(stock, "XL", 1, null);
            var sizes = inventoryRepo.findSizes(stock);
            int large = sizes.get(0).id();
            int extraLarge = sizes.get(1).id();

            var created = service.createForStorage(
                    station.id(),
                    stock,
                    List.of(
                            new ProcurementService.StorageLine(extraLarge, 2, 4500L),
                            new ProcurementService.StorageLine(large, 1, 4000L)),
                    "Sammelbestellung",
                    null);

            assertEquals(3, created.size());
            assertTrue(created.stream().allMatch(order -> order.memberId() == null), "for nobody");
            assertTrue(created.stream().allMatch(Procurement::priceSet), "with the price given by hand");
            assertEquals(
                    List.of(extraLarge, extraLarge, large),
                    created.stream().map(Procurement::sizeId).toList());
            assertEquals(
                    List.of(4500L, 4500L, 4000L),
                    created.stream().map(Procurement::priceCents).toList());

            assertTrue(service.fulfill(created.getFirst().id(), new ItemMovementService.Actor(member.id(), true)));
            var piece = inventoryRepo.findItems(stock).getFirst();
            assertEquals(ItemOwner.STATION, piece.ownerKind());
            assertEquals(ItemCustody.WITH_OWNER, piece.custody(), "resting in the station's storage");
            assertNull(piece.assignedTo(), "and on nobody");
        } finally {
            service.findByStation(station.id()).stream()
                    .filter(order -> order.inventoryId() == stock)
                    .forEach(order -> service.delete(order.id()));
            inventoryRepo.findItems(stock).forEach(item -> inventoryRepo.deleteItem(item.id()));
            inventoryRepo.delete(stock);
        }
    }

    /** A refused line leaves nothing behind, not even the orders of the lines before it. */
    @Test
    @Order(42)
    void piecesForStorageAreCreatedAllOrNone() {
        int stock = inventoryRepo
                .create(station.id(), "Vorrat leer", InventoryType.INTERNAL, false)
                .id();
        try {
            var empty = assertThrows(
                    RefusalResponse.class, () -> service.createForStorage(station.id(), stock, List.of(), "", null));
            assertEquals(InventoryRefusal.PROCUREMENT_BATCH_EMPTY, empty.refusal());

            var tooMany = assertThrows(
                    RefusalResponse.class,
                    () -> service.createForStorage(
                            station.id(),
                            stock,
                            List.of(
                                    new ProcurementService.StorageLine(null, 1, null),
                                    new ProcurementService.StorageLine(null, 101, null)),
                            "",
                            null));
            assertEquals(InventoryRefusal.PROCUREMENT_BATCH_QUANTITY_INVALID, tooMany.refusal());

            var negative = assertThrows(
                    RefusalResponse.class,
                    () -> service.createForStorage(
                            station.id(), stock, List.of(new ProcurementService.StorageLine(null, 1, -1L)), "", null));
            assertEquals(InventoryRefusal.PROCUREMENT_PRICE_INVALID, negative.refusal());

            var mixed = inventoryRepo
                    .create(station.id(), "Vorrat gemischt", InventoryType.MIXED, false)
                    .id();
            try {
                var noOwner = assertThrows(
                        RefusalResponse.class,
                        () -> service.createForStorage(
                                station.id(),
                                mixed,
                                List.of(new ProcurementService.StorageLine(null, 2, null)),
                                "",
                                null));
                assertEquals(InventoryRefusal.PROCUREMENT_NEEDS_AN_OWNER, noOwner.refusal());
                assertTrue(
                        service.findByStation(station.id()).stream().noneMatch(order -> order.inventoryId() == mixed));
            } finally {
                inventoryRepo.delete(mixed);
            }

            assertTrue(service.findByStation(station.id()).stream().noneMatch(order -> order.inventoryId() == stock));
        } finally {
            inventoryRepo.delete(stock);
        }
    }

    /** A piece delivered for nobody: who owns it and where it now rests. */
    private record Delivered(ItemOwner owner, ItemCustody custody) {}

    /** Orders a piece for the store into a fresh inventory of the given type, delivers it, and reads what came. */
    private Delivered delivered(InventoryType type, ItemOwner given) {
        int inventory =
                inventoryRepo.create(station.id(), "Owner " + type, type, false).id();
        try {
            var order = service.create(station.id(), inventory, null, null, "", given);
            assertEquals(given, service.ownerOf(order));
            assertTrue(service.fulfill(order.id(), new ItemMovementService.Actor(member.id(), true)));
            var piece = inventoryRepo.findItems(inventory).getFirst();
            return new Delivered(piece.ownerKind(), piece.custody());
        } finally {
            inventoryRepo.delete(inventory);
        }
    }

    /** The association's piece stays with the station that ordered it, rather than going back to the association. */
    @Test
    @Order(50)
    void anOrderInAnExternalInventoryBringsTheAssociationsPieceToTheStation() {
        assertEquals(
                new Delivered(ItemOwner.CLUSTER, ItemCustody.AT_STATION),
                delivered(InventoryType.EXTERNAL, ItemOwner.CLUSTER));
    }

    @Test
    @Order(51)
    void anOrderInAMixedInventoryBringsThePieceOfWhomItGave() {
        assertEquals(
                new Delivered(ItemOwner.CLUSTER, ItemCustody.AT_STATION),
                delivered(InventoryType.MIXED, ItemOwner.CLUSTER));
        assertEquals(
                new Delivered(ItemOwner.STATION, ItemCustody.WITH_OWNER),
                delivered(InventoryType.MIXED, ItemOwner.STATION));
    }

    @Test
    @Order(52)
    void anOrderInAMixedInventoryGivesWhosePieceItBrings() {
        int mixed = inventoryRepo
                .create(station.id(), "Mixed", InventoryType.MIXED, false)
                .id();
        try {
            var refusal = assertThrows(
                    RefusalResponse.class, () -> service.create(station.id(), mixed, null, null, "", null));
            assertEquals(InventoryRefusal.PROCUREMENT_NEEDS_AN_OWNER, refusal.refusal());
        } finally {
            inventoryRepo.delete(mixed);
        }
    }

    @Test
    @Order(53)
    void anOrderCannotGiveAnOwnerTheInventoryDoesNotHold() {
        var refusal = assertThrows(
                RefusalResponse.class,
                () -> service.create(station.id(), inventoryId, null, null, "", ItemOwner.CLUSTER));
        assertEquals(InventoryRefusal.INVENTORY_HOLDS_NO_ASSOCIATION_GEAR, refusal.refusal());

        int external = inventoryRepo
                .create(station.id(), "External", InventoryType.EXTERNAL, false)
                .id();
        try {
            var stations = assertThrows(
                    RefusalResponse.class,
                    () -> service.create(station.id(), external, null, null, "", ItemOwner.STATION));
            assertEquals(InventoryRefusal.INVENTORY_HOLDS_NO_STATION_GEAR, stations.refusal());
        } finally {
            inventoryRepo.delete(external);
        }
    }

    @Test
    @Order(54)
    void anOrderBringsNoPartnersPiece() {
        var refusal = assertThrows(
                RefusalResponse.class,
                () -> service.create(station.id(), inventoryId, null, null, "", ItemOwner.PARTNER_STATION));
        assertEquals(InventoryRefusal.PROCUREMENT_OWNER_NOT_POSSIBLE, refusal.refusal());
    }

    /** An order placed in a mixed inventory before the choice existed brings what it brought then. */
    @Test
    @Order(55)
    void anOlderOrderInAMixedInventoryBringsTheStationsPiece() {
        int mixed = inventoryRepo
                .create(station.id(), "Older", InventoryType.MIXED, false)
                .id();
        try {
            var older = procurementRepo.create(station.id(), mixed, null, null, "", null, null, null);
            assertEquals(ItemOwner.STATION, service.ownerOf(older));
        } finally {
            inventoryRepo.delete(mixed);
        }
    }

    /** At an association's own store an older order in a mixed inventory brought the association's piece. */
    @Test
    @Order(56)
    void anOlderOrderInAMixedInventoryAtAnAssociationsStoreBringsItsPiece() {
        var home = stationRepo.create("Träger Altbestellung");
        var cluster = clusterRepo.create("Kreisverband Altbestellung", null, home.id());
        int mixed = inventoryRepo
                .create(home.id(), "Gemischt", InventoryType.MIXED, false)
                .id();
        try {
            var older = procurementRepo.create(home.id(), mixed, null, null, "", null, null, null);
            assertEquals(ItemOwner.CLUSTER, service.ownerOf(older));
        } finally {
            inventoryRepo.delete(mixed);
            clusterRepo.delete(cluster.id());
            stationRepo.delete(home.id());
        }
    }
}
