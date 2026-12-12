/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareLevel;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.lending.service.InventoryShareService.ShareChange;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The three sharing levels are independent: a rule of one never changes what another offers. */
class LendingAudienceShareTest extends RepositoryTestBase {

    private static InventoryShareService service;
    private static FederationRepository federationRepo;
    private static FederationService federationService;
    private static Station owner;
    private static Station partner;
    private static int inventoryId;
    private static int artId;
    private static int itemId;
    private static int partnerId;

    @BeforeAll
    static void setup() {
        federationRepo = new FederationRepository();
        federationService = TestFederationServices.of(federationRepo, stationRepo);
        service = new InventoryShareService(
                new InventoryShareRepository(), federationService, inventoryRepo, artRepo, new ShareGroupTargets());
        owner = stationRepo.create("AudienceOwner");
        partner = stationRepo.create("AudiencePartner");
        inventoryId = inventoryRepo
                .create(owner.id(), "AudienceTents", InventoryType.INTERNAL, false)
                .id();
        artId = artRepo.create(inventoryId, "Zelt", "", 0).id();
        itemId = inventoryRepo
                .createItem(inventoryId, "AUD-1", "Zelt groß", null, null)
                .id();
        artRepo.setArt(artId, List.of(itemId));
        var keyPair = federationService.generateKeyPair();
        partnerId = federationService
                .acceptInvite(partner.id(), owner.id(), federationService.encodePublicKey(keyPair), null, null)
                .id();
    }

    @AfterEach
    void clear() {
        for (var audience : LendingAudience.values()) {
            service.removeInventoryShare(owner.id(), audience, inventoryId);
            service.removeArtShare(owner.id(), audience, artId);
            service.removeItemShare(owner.id(), audience, itemId);
        }
    }

    @AfterAll
    static void cleanup() {
        for (var p : federationService.findPartners(owner.id())) federationRepo.deletePartner(p.id());
        for (var p : federationService.findPartners(partner.id())) federationRepo.deletePartner(p.id());
        stationRepo.delete(owner.id());
        stationRepo.delete(partner.id());
    }

    @Test
    void aPublicRuleLeavesThePartnersOfferAsItWas() {
        service.setInventoryShare(
                owner.id(),
                LendingAudience.PUBLIC,
                inventoryId,
                ShareScope.ALL_PARTNERS,
                ShareGrant.GRANT,
                List.of(),
                null);
        service.setInventoryShare(
                owner.id(),
                LendingAudience.MEMBERS,
                inventoryId,
                ShareScope.ALL_PARTNERS,
                ShareGrant.GRANT,
                List.of(),
                null);

        assertFalse(service.policyFor(owner.id(), partner.uid()).allows(inventoryId, artId, itemId));
        assertTrue(service.policyFor(owner.id(), LendingAudience.PUBLIC).allows(inventoryId, artId, itemId));
        assertTrue(service.policyFor(owner.id(), LendingAudience.MEMBERS).allows(inventoryId, artId, itemId));
        assertEquals(List.of(), service.findShares(owner.id()));
    }

    @Test
    void aPartnerRuleLeavesMembersAndThePublicWithoutAnOffer() {
        service.setInventoryShare(owner.id(), inventoryId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

        assertTrue(service.policyFor(owner.id(), partner.uid()).allows(inventoryId, artId, itemId));
        assertFalse(service.policyFor(owner.id(), LendingAudience.MEMBERS).allows(inventoryId, artId, itemId));
        assertFalse(service.policyFor(owner.id(), LendingAudience.PUBLIC).allows(inventoryId, artId, itemId));
    }

    @Test
    void eachLevelKeepsItsOwnRuleForTheSameGear() {
        service.setArtShare(owner.id(), artId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        service.setArtShare(
                owner.id(),
                LendingAudience.PUBLIC,
                artId,
                ShareScope.ALL_PARTNERS,
                ShareGrant.WITHHOLD,
                List.of(),
                null);

        assertEquals(
                ShareGrant.GRANT,
                service.findForArt(owner.id(), artId).orElseThrow().shareGrant());
        assertEquals(
                ShareGrant.WITHHOLD,
                service.findForArt(owner.id(), LendingAudience.PUBLIC, artId)
                        .orElseThrow()
                        .shareGrant());
        assertTrue(
                service.findForArt(owner.id(), LendingAudience.MEMBERS, artId).isEmpty());
    }

    @Test
    void theMostSpecificRuleOfALevelWins() {
        service.setInventoryShare(
                owner.id(),
                LendingAudience.MEMBERS,
                inventoryId,
                ShareScope.ALL_PARTNERS,
                ShareGrant.GRANT,
                List.of(),
                null);
        service.setItemShare(
                owner.id(),
                LendingAudience.MEMBERS,
                itemId,
                ShareScope.ALL_PARTNERS,
                ShareGrant.WITHHOLD,
                List.of(),
                null);

        assertFalse(service.policyFor(owner.id(), LendingAudience.MEMBERS).allows(inventoryId, artId, itemId));
    }

    @Test
    void onlyThePartnerLevelNamesPartners() {
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.setInventoryShare(
                        owner.id(),
                        LendingAudience.PUBLIC,
                        inventoryId,
                        ShareScope.SPECIFIC,
                        ShareGrant.GRANT,
                        List.of(partnerId),
                        null));
        assertEquals(FederationRefusal.SHARE_NAMES_PARTNERS_ONLY, refused.refusal());
        assertTrue(service.findForInventory(owner.id(), LendingAudience.PUBLIC, inventoryId)
                .isEmpty());
    }

    @Test
    void aBulkChangeReachesOnlyItsLevel() {
        service.setInventoryShare(owner.id(), inventoryId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        service.applyAll(
                owner.id(),
                LendingAudience.MEMBERS,
                List.of(
                        new ShareChange(
                                ShareLevel.INVENTORY, inventoryId, ShareGrant.GRANT, ShareScope.ALL_PARTNERS, null),
                        new ShareChange(ShareLevel.INVENTORY, inventoryId, null, null, null)));

        assertTrue(service.findForInventory(owner.id(), LendingAudience.MEMBERS, inventoryId)
                .isEmpty());
        assertTrue(service.findForInventory(owner.id(), inventoryId).isPresent());
    }

    @Test
    void thePartnerLevelHasNoPolicyWithoutAPartner() {
        assertThrows(IllegalArgumentException.class, () -> service.policyFor(owner.id(), LendingAudience.PARTNERS));
    }
}
