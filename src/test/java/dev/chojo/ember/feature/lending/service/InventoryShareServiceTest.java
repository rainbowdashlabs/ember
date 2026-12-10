/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareLevel;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.lending.entity.SharePolicy;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.lending.service.InventoryShareService.ShareChange;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryShareServiceTest extends RepositoryTestBase {

    private static InventoryShareService service;
    private static InventoryShareRepository shareRepo;
    private static FederationRepository federationRepo;
    private static FederationService federationService;

    private static Station owner;
    private static Station partnerStation;
    private static Station strangerStation;
    private static int inventoryId;
    private static int radioArtId;
    private static int firstRadioId;
    private static int secondRadioId;
    private static int looseItemId;
    private static int foreignInventoryId;
    private static int foreignArtId;
    private static int foreignItemId;
    private static int externalId;
    private static int externalArtId;
    private static int externalItemId;
    private static int mixedId;
    private static int mixedArtId;
    private static int mixedItemId;
    private static int partnerId;

    @BeforeAll
    static void setup() {
        shareRepo = new InventoryShareRepository();
        federationRepo = new FederationRepository();
        federationService = TestFederationServices.of(federationRepo, stationRepo);
        service = new InventoryShareService(
                shareRepo, federationService, inventoryRepo, artRepo, new ShareGroupTargets());

        owner = stationRepo.create("ShareSvcOwner");
        partnerStation = stationRepo.create("ShareSvcPartner");
        strangerStation = stationRepo.create("ShareSvcStranger");

        inventoryId = inventoryRepo
                .create(owner.id(), "ShareSvcInventory", InventoryType.INTERNAL, false)
                .id();
        radioArtId = artRepo.create(inventoryId, "Funkgerät", "", 0).id();
        firstRadioId = inventoryRepo
                .createItem(inventoryId, "SSV-001", "Funkgerät blau", null, null)
                .id();
        secondRadioId = inventoryRepo
                .createItem(inventoryId, "SSV-002", "Funkgerät grün", null, null)
                .id();
        looseItemId = inventoryRepo
                .createItem(inventoryId, "SSV-003", "Ladeschale", null, null)
                .id();
        artRepo.setArt(radioArtId, List.of(firstRadioId, secondRadioId));

        foreignInventoryId = inventoryRepo
                .create(strangerStation.id(), "ShareSvcForeign", InventoryType.INTERNAL, false)
                .id();
        foreignArtId = artRepo.create(foreignInventoryId, "Fremde Art", "", 0).id();
        foreignItemId = inventoryRepo
                .createItem(foreignInventoryId, "SSV-F01", "Foreign Item", null, null)
                .id();

        externalId = inventoryRepo
                .create(owner.id(), "ShareSvcExternal", InventoryType.EXTERNAL, false)
                .id();
        externalArtId = artRepo.create(externalId, "Fremdes Funkgerät", "", 0).id();
        externalItemId = inventoryRepo
                .createItem(externalId, "SSV-E01", "Kreisgerät", null, null)
                .id();

        mixedId = inventoryRepo
                .create(owner.id(), "ShareSvcMixed", InventoryType.MIXED, false)
                .id();
        mixedArtId = artRepo.create(mixedId, "Gemischte Art", "", 0).id();
        mixedItemId = inventoryRepo
                .createItem(mixedId, "SSV-M01", "Eigenes Gerät", null, null)
                .id();

        var keyPair = federationService.generateKeyPair();
        partnerId = federationService
                .acceptInvite(partnerStation.id(), owner.id(), federationService.encodePublicKey(keyPair), null, null)
                .id();
    }

    @AfterEach
    void clearShares() {
        service.removeInventoryShare(owner.id(), inventoryId);
        service.removeArtShare(owner.id(), radioArtId);
        service.removeItemShare(owner.id(), firstRadioId);
        service.removeItemShare(owner.id(), secondRadioId);
        service.removeItemShare(owner.id(), looseItemId);
        service.removeInventoryShare(owner.id(), mixedId);
        service.removeArtShare(owner.id(), mixedArtId);
        service.removeItemShare(owner.id(), mixedItemId);
        federationService.setCapability(partnerId, CapabilityType.INVENTORY_LEND, Direction.EXPORT, true);
    }

    @AfterAll
    static void cleanup() {
        for (var p : federationService.findPartners(owner.id())) federationRepo.deletePartner(p.id());
        for (var p : federationService.findPartners(partnerStation.id())) federationRepo.deletePartner(p.id());
        stationRepo.delete(owner.id());
        stationRepo.delete(partnerStation.id());
        stationRepo.delete(strangerStation.id());
    }

    /** Several changes go in at once, each at its own level. */
    @Test
    void severalChangesAreSavedAtOnce() {
        service.applyAll(
                owner.id(),
                List.of(
                        new ShareChange(
                                ShareLevel.INVENTORY, inventoryId, ShareGrant.GRANT, ShareScope.ALL_PARTNERS, null),
                        new ShareChange(
                                ShareLevel.ART, radioArtId, ShareGrant.GRANT, ShareScope.SPECIFIC, List.of(partnerId)),
                        new ShareChange(
                                ShareLevel.ITEM, looseItemId, ShareGrant.WITHHOLD, ShareScope.ALL_PARTNERS, null)));

        assertTrue(service.findForInventory(owner.id(), inventoryId).isPresent());
        var kind = service.findForArt(owner.id(), radioArtId).orElseThrow();
        assertEquals(List.of(partnerId), service.findTargets(kind.id()));
        assertEquals(
                ShareGrant.WITHHOLD,
                service.findForItem(owner.id(), looseItemId).orElseThrow().shareGrant());
    }

    /**
     * Withdrawing a product removes its own rule and what its kinds and single pieces grant, and keeps
     * what they hold back.
     */
    @Test
    void withdrawingAProductTakesBackWhatItsKindsAndPiecesGrant() {
        service.setInventoryShare(owner.id(), inventoryId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        service.setArtShare(owner.id(), radioArtId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        service.setItemShare(owner.id(), looseItemId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        service.setItemShare(owner.id(), firstRadioId, ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of());

        service.applyAll(owner.id(), List.of(new ShareChange(ShareLevel.INVENTORY, inventoryId, null, null, null)));

        assertTrue(service.findForInventory(owner.id(), inventoryId).isEmpty());
        assertTrue(service.findForArt(owner.id(), radioArtId).isEmpty());
        assertTrue(
                service.findForItem(owner.id(), looseItemId).isPresent(),
                "a piece of an inventory of copies keeps its rule, which lives on the inventory's page");
        assertEquals(
                ShareGrant.WITHHOLD,
                service.findForItem(owner.id(), firstRadioId).orElseThrow().shareGrant());

        int things = inventoryRepo
                .create(owner.id(), "ShareSvcThings", InventoryType.INTERNAL, false, false)
                .id();
        int lamp =
                inventoryRepo.createItem(things, "SSV-T01", "Lampe", null, null).id();
        try {
            service.setInventoryShare(owner.id(), things, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
            service.setItemShare(owner.id(), lamp, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

            service.applyAll(owner.id(), List.of(new ShareChange(ShareLevel.INVENTORY, things, null, null, null)));

            assertTrue(service.findForItem(owner.id(), lamp).isEmpty(), "a single piece of different things goes too");
        } finally {
            service.removeItemShare(owner.id(), lamp);
            inventoryRepo.delete(things);
        }
    }

    /** One refused change keeps every other change of the same call from being saved. */
    @Test
    void oneRefusedChangeSavesNothing() {
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.applyAll(
                        owner.id(),
                        List.of(
                                new ShareChange(
                                        ShareLevel.INVENTORY,
                                        inventoryId,
                                        ShareGrant.GRANT,
                                        ShareScope.ALL_PARTNERS,
                                        null),
                                new ShareChange(
                                        ShareLevel.ART,
                                        foreignArtId,
                                        ShareGrant.GRANT,
                                        ShareScope.ALL_PARTNERS,
                                        null))));

        assertEquals(FederationRefusal.SHARE_INVENTORY_NOT_HERE, refused.refusal());
        assertTrue(service.findForInventory(owner.id(), inventoryId).isEmpty());
        var missing = assertThrows(
                RefusalResponse.class,
                () -> service.applyAll(owner.id(), List.of(new ShareChange(null, inventoryId, null, null, null))));
        assertEquals(FederationRefusal.SHARE_LEVEL_MISSING, missing.refusal());
        var tooMany = Collections.nCopies(
                InventoryShareService.MAX_BULK_CHANGES + 1,
                new ShareChange(ShareLevel.INVENTORY, inventoryId, ShareGrant.GRANT, ShareScope.ALL_PARTNERS, null));
        var large = assertThrows(RefusalResponse.class, () -> service.applyAll(owner.id(), tooMany));
        assertEquals(FederationRefusal.SHARE_BULK_TOO_LARGE, large.refusal());
    }

    @Test
    void gearNobodyHasSpokenAboutIsNotOffered() {
        var policy = service.policyFor(owner.id(), partnerStation.uid());
        assertFalse(policy.offersAnything());
        assertFalse(policy.allows(inventoryId, radioArtId, firstRadioId));
        assertFalse(policy.allowsInventory(inventoryId));
    }

    @Test
    void aStationThatIsNoPartnerIsOfferedNothing() {
        service.setInventoryShare(owner.id(), inventoryId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        var policy = service.policyFor(owner.id(), strangerStation.uid());
        assertFalse(policy.lendingEnabled());
        assertFalse(policy.offersAnything());
    }

    @Test
    void sharingAnInventoryReachesEveryPieceInIt() {
        service.setInventoryShare(owner.id(), inventoryId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        var policy = service.policyFor(owner.id(), partnerStation.uid());

        assertTrue(policy.offersAnything());
        assertTrue(policy.allowsInventory(inventoryId));
        assertTrue(policy.allows(inventoryId, radioArtId, firstRadioId));
        assertTrue(policy.allows(inventoryId, null, looseItemId));
        assertEquals(
                3,
                service.filterShared(policy, inventoryRepo.findItems(inventoryId))
                        .size());
    }

    @Test
    void aKindRowBeatsTheInventoryRowAboveIt() {
        service.setInventoryShare(owner.id(), inventoryId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        service.setArtShare(owner.id(), radioArtId, ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of());

        var policy = service.policyFor(owner.id(), partnerStation.uid());
        assertFalse(policy.allows(inventoryId, radioArtId, firstRadioId));
        assertFalse(policy.allows(inventoryId, radioArtId, secondRadioId));
        assertTrue(policy.allows(inventoryId, null, looseItemId));
        assertEquals(
                List.of(looseItemId),
                service.filterShared(policy, inventoryRepo.findItems(inventoryId)).stream()
                        .map(item -> item.id())
                        .toList());
    }

    @Test
    void aPieceRowBeatsItsKindRow() {
        service.setInventoryShare(owner.id(), inventoryId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        service.setArtShare(owner.id(), radioArtId, ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of());
        service.setItemShare(owner.id(), firstRadioId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

        var policy = service.policyFor(owner.id(), partnerStation.uid());
        assertTrue(policy.allows(inventoryId, radioArtId, firstRadioId));
        assertFalse(policy.allows(inventoryId, radioArtId, secondRadioId));
    }

    @Test
    void aKindCanBeOfferedOutOfAnInventoryNobodyOffers() {
        service.setArtShare(owner.id(), radioArtId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

        var policy = service.policyFor(owner.id(), partnerStation.uid());
        assertTrue(policy.offersAnything());
        assertTrue(policy.allows(inventoryId, radioArtId, firstRadioId));
        assertFalse(policy.allows(inventoryId, null, looseItemId));
    }

    @Test
    void anItemRowBeatsTheInventoryRowAboveIt() {
        service.setInventoryShare(owner.id(), inventoryId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        service.setItemShare(owner.id(), looseItemId, ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of());

        var policy = service.policyFor(owner.id(), partnerStation.uid());
        assertFalse(policy.allows(inventoryId, null, looseItemId));
        assertTrue(policy.allows(inventoryId, radioArtId, firstRadioId));
    }

    @Test
    void withholdingOnItsOwnDoesNothing() {
        service.setItemShare(owner.id(), firstRadioId, ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of());
        service.setArtShare(owner.id(), radioArtId, ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of());
        var policy = service.policyFor(owner.id(), partnerStation.uid());
        assertFalse(policy.offersAnything());
        assertFalse(policy.allows(inventoryId, radioArtId, firstRadioId));
    }

    @Test
    void aRowThatNamesOtherPartnersStillBeatsTheRowAboveIt() {
        service.setInventoryShare(owner.id(), inventoryId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        service.setArtShare(owner.id(), radioArtId, ShareScope.SPECIFIC, ShareGrant.GRANT, List.of());

        var policy = service.policyFor(owner.id(), partnerStation.uid());
        assertFalse(policy.allows(inventoryId, radioArtId, firstRadioId));
        assertTrue(policy.allows(inventoryId, null, looseItemId));
    }

    @Test
    void aRowThatNamesThisPartnerReachesIt() {
        service.setItemShare(owner.id(), firstRadioId, ShareScope.SPECIFIC, ShareGrant.GRANT, List.of(partnerId));

        var policy = service.policyFor(owner.id(), partnerStation.uid());
        assertTrue(policy.allows(inventoryId, radioArtId, firstRadioId));
        assertTrue(policy.offersAnything());
        assertEquals(
                List.of(partnerId),
                service.findTargets(service.findShares(owner.id()).getFirst().id()));
    }

    @Test
    void switchingToEverybodyDropsTheNamedPartners() {
        service.setItemShare(owner.id(), firstRadioId, ShareScope.SPECIFIC, ShareGrant.GRANT, List.of(partnerId));
        service.setItemShare(owner.id(), firstRadioId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of(partnerId));

        int shareId =
                service.findForItem(owner.id(), firstRadioId).orElseThrow().id();
        assertTrue(service.findTargets(shareId).isEmpty());
        assertTrue(service.policyFor(owner.id(), partnerStation.uid()).allows(inventoryId, radioArtId, firstRadioId));
    }

    @Test
    void turningLendingOffForAPartnerTakesTheWholeOfferAway() {
        service.setInventoryShare(owner.id(), inventoryId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        federationService.setCapability(partnerId, CapabilityType.INVENTORY_LEND, Direction.EXPORT, false);

        var policy = service.policyFor(owner.id(), partnerStation.uid());
        assertFalse(policy.lendingEnabled());
        assertFalse(policy.offersAnything());
        assertFalse(policy.allows(inventoryId, radioArtId, firstRadioId));
    }

    @Test
    void aStationMayOnlyShareItsOwnGear() {
        assertRefused(
                FederationRefusal.SHARE_INVENTORY_NOT_HERE,
                () -> service.setInventoryShare(
                        owner.id(), foreignInventoryId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of()));
        assertRefused(
                FederationRefusal.SHARE_INVENTORY_NOT_HERE,
                () -> service.setArtShare(
                        owner.id(), foreignArtId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of()));
        assertRefused(
                FederationRefusal.SHARE_INVENTORY_NOT_HERE,
                () -> service.setItemShare(
                        owner.id(), foreignItemId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of()));
        assertRefused(
                FederationRefusal.SHARE_ITEM_NOT_HERE,
                () -> service.setItemShare(
                        owner.id(), Integer.MAX_VALUE, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of()));
        assertRefused(
                FederationRefusal.SHARE_ITEM_KIND_NOT_HERE,
                () -> service.setArtShare(
                        owner.id(), Integer.MAX_VALUE, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of()));
    }

    /**
     * The station lends its own gear and nothing else, so where an inventory can hold nothing of its
     * own there is nothing to decide about and the decision is refused rather than written down and
     * quietly ignored later. A mixed inventory holds the station's own pieces beside the body's and
     * therefore stays open, at all three levels.
     */
    @Test
    void anExternalInventoryCannotBeOffered() {
        assertRefused(
                FederationRefusal.SHARE_INVENTORY_NOT_THE_STATIONS,
                () -> service.setInventoryShare(
                        owner.id(), externalId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of()));
        assertRefused(
                FederationRefusal.SHARE_INVENTORY_NOT_THE_STATIONS,
                () -> service.setArtShare(
                        owner.id(), externalArtId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of()));
        assertRefused(
                FederationRefusal.SHARE_INVENTORY_NOT_THE_STATIONS,
                () -> service.setItemShare(
                        owner.id(), externalItemId, ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of()));
        assertTrue(service.findForInventory(owner.id(), externalId).isEmpty());
    }

    @Test
    void aMixedInventoryCanStillBeOffered() {
        service.setInventoryShare(owner.id(), mixedId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        service.setArtShare(owner.id(), mixedArtId, ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of());
        service.setItemShare(owner.id(), mixedItemId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

        var policy = service.policyFor(owner.id(), partnerStation.uid());
        assertTrue(policy.allowsInventory(mixedId));
        assertFalse(policy.allows(mixedId, mixedArtId, Integer.MAX_VALUE));
        assertTrue(policy.allows(mixedId, mixedArtId, mixedItemId));
    }

    @Test
    void removingAShareThatWasNeverThereChangesNothing() {
        assertFalse(service.removeInventoryShare(owner.id(), inventoryId));
        assertFalse(service.removeArtShare(owner.id(), radioArtId));
        assertFalse(service.removeItemShare(owner.id(), firstRadioId));
        assertTrue(service.findShares(owner.id()).isEmpty());
        assertTrue(service.findForInventory(owner.id(), inventoryId).isEmpty());
        assertTrue(service.findForArt(owner.id(), radioArtId).isEmpty());
    }

    @Test
    void aClosedPolicyOffersNothingAtAll() {
        var closed = SharePolicy.closed();
        assertFalse(closed.lendingEnabled());
        assertFalse(closed.offersAnything());
        assertFalse(closed.allows(1, 1, 1));
        assertFalse(closed.allowsInventory(1));
    }

    @Test
    void aPolicyWithoutAGrantOffersNothing() {
        var withheldOnly = new SharePolicy(
                true, Map.of(inventoryId, false), Map.of(radioArtId, false), Map.of(firstRadioId, false));
        assertFalse(withheldOnly.offersAnything());
        assertFalse(withheldOnly.allowsInventory(inventoryId));
    }

    @Test
    void anUnknownStationIsNoPartnerEither() {
        assertFalse(service.policyFor(owner.id(), UUID.randomUUID()).lendingEnabled());
    }
}
