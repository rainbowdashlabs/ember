/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.service;

import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.equipment.EquipmentTestSupport;
import dev.chojo.ember.feature.equipment.repository.EquipmentRecommendationRepository;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKind;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemotePiece;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventoryItemMetadata;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EquipmentBrowseServiceTest extends RepositoryTestBase {

    private static Station borrower;
    private static Station owner;
    private static Inventory drawer;
    private static InventoryArt blue;
    private static InventoryItem radio;
    private static InventoryItem charger;
    private static EquipmentBrowseService browse;

    @BeforeAll
    static void setup() {
        borrower = stationRepo.create("BrowseBorrower");
        owner = stationRepo.create("BrowseOwner");

        drawer = inventoryRepo.create(owner.id(), "BrowseFunk", InventoryType.INTERNAL, false, false);
        blue = artRepo.create(drawer.id(), "BrowseBlau", "", 0);
        radio = inventoryRepo.createItem(
                drawer.id(), "BR-01", "Funk blau", null, blue.id(), InventoryItemMetadata.empty(), null, null);
        inventoryRepo.createItem(
                drawer.id(), "BR-02", "Funk blau", null, blue.id(), InventoryItemMetadata.empty(), null, null);
        charger = inventoryRepo.createItem(drawer.id(), "BR-03", "Ladestation", null, InventoryItemMetadata.empty());

        var word = inventoryTagRepo.create(owner.id(), "BrowseFunkset", null);
        inventoryTagRepo.setItemTags(radio.id(), owner.id(), List.of(word.id()));
        inventoryTagRepo.setItemTags(charger.id(), owner.id(), List.of(word.id()));

        var federationService = TestFederationServices.of(new FederationRepository(), stationRepo);
        var keyPair = federationService.generateKeyPair();
        federationService.acceptInvite(
                borrower.id(), owner.id(), federationService.encodePublicKey(keyPair), null, null);
        for (var partnership : federationService.findPartners(borrower.id())) {
            federationService.setCapability(partnership.id(), CapabilityType.INVENTORY_LEND, Direction.IMPORT, true);
        }
        inventoryShareService.setInventoryShare(
                owner.id(), drawer.id(), ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

        var services = newEventServices(new DomainEventBus(Set.of()));
        browse = new EquipmentBrowseService(
                new EquipmentRecommendationRepository(),
                newLendingWithCatalog(new DomainEventBus(Set.of()), services.equipmentAvailability())
                        .catalog());
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(borrower.id());
        stationRepo.delete(owner.id());
    }

    @Test
    void whatGoesWithAPieceIsOffered() {
        var found = browse.recommendationsFor(owner.id(), radio.id());
        assertTrue(found.stream().anyMatch(r -> r.itemId() == charger.id() && r.byWord()));
    }

    @Test
    void aCollectedLineIsCountedAgainAgainstWhatIsOffered() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(500);
        var line = new EquipmentBrowseService.CollectedLine(owner.uid(), drawer.id(), blue.id(), 2, null, null);
        var answer = browse.recheck(borrower.id(), day, day, List.of(line));
        assertEquals(1, answer.size());
        assertEquals(2, answer.getFirst().available());
        assertFalse(answer.getFirst().changed());
    }

    @Test
    void aLineAskingForMoreThanIsThereSaysSo() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(510);
        var line = new EquipmentBrowseService.CollectedLine(owner.uid(), drawer.id(), blue.id(), 9, null, null);
        var answer = browse.recheck(borrower.id(), day, day, List.of(line));
        assertEquals(2, answer.getFirst().available());
        assertTrue(answer.getFirst().changed());
    }

    @Test
    void theSendSaysHowManyRequestsItWillMake() {
        var lines = List.of(
                new EquipmentBrowseService.CollectedLine(owner.uid(), drawer.id(), blue.id(), 1, null, null),
                new EquipmentBrowseService.CollectedLine(owner.uid(), drawer.id(), null, 1, null, null),
                new EquipmentBrowseService.CollectedLine(borrower.uid(), drawer.id(), null, 1, null, null));
        assertEquals(2, browse.requestCount(lines), "two stations, two letters");
        assertEquals(0, browse.requestCount(List.of()));
    }

    /**
     * A line counts the kind it names; without a kind it counts the copies of an inventory of one thing,
     * or the free single pieces of an inventory of different things, never the kinds beside them. A line
     * naming a single piece counts that piece alone.
     */
    @Test
    void aLineCountsExactlyWhatItNames() {
        var mixed = new RemoteProduct(
                1,
                "Funk",
                "",
                null,
                null,
                null,
                null,
                List.of(new RemoteKind(5, "FuG", "", null, null, null, 3)),
                List.of(new RemotePiece(11, "Einzel", "", null, true), new RemotePiece(12, "Weg", "", null, false)),
                List.of());
        var copies = new RemoteProduct(
                2,
                "Bänke",
                "",
                null,
                null,
                null,
                null,
                List.of(new RemoteKind(null, "", "", null, null, null, 4)),
                List.of(),
                List.of());

        assertEquals(3, EquipmentBrowseService.freeFor(mixed, 5, null));
        assertEquals(
                1, EquipmentBrowseService.freeFor(mixed, null, null), "the single pieces, not the kind beside them");
        assertEquals(0, EquipmentBrowseService.freeFor(mixed, 9, null));
        assertEquals(4, EquipmentBrowseService.freeFor(copies, null, null));
        assertEquals(1, EquipmentBrowseService.freeFor(mixed, null, 11), "a free single piece a set names");
        assertEquals(0, EquipmentBrowseService.freeFor(mixed, null, 12), "a single piece that is out");
        assertEquals(0, EquipmentBrowseService.freeFor(mixed, null, 99), "a piece the product does not offer");
    }
}
