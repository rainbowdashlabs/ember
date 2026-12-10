/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** The catalog counts one station's stock under whatever policy it is handed, not only a partner's. */
class LendingCatalogTest extends RepositoryTestBase {

    private static LendingCatalog catalog;
    private static InventoryShareService shares;
    private static Station lender;
    private static int benches;
    private static int tents;

    @BeforeAll
    static void setup() {
        var federation = TestFederationServices.of(new FederationRepository(), stationRepo);
        shares = new InventoryShareService(
                new InventoryShareRepository(), federation, inventoryRepo, artRepo, new ShareGroupTargets());
        var availability = new EquipmentAvailabilityService(
                new EquipmentAvailabilityRepository(), new EquipmentNeedRepository(), eventRepo, occurrenceCalendar);
        catalog = new LendingCatalog(
                newLoanService(new DomainEventBus(Set.of()), availability),
                inventoryRepo,
                artRepo,
                stationRepo,
                availability,
                new InventorySetRepository(),
                fieldDefinitionService);
        lender = stationRepo.create("CatalogMembersLender");
        benches = inventoryRepo
                .create(lender.id(), "Bierbänke", InventoryType.INTERNAL, true)
                .id();
        int bench = artRepo.create(benches, "Bank", "", 0).id();
        var pieces = List.of(
                inventoryRepo.createItem(benches, "B-1", "Bank", null, null).id(),
                inventoryRepo.createItem(benches, "B-2", "Bank", null, null).id());
        artRepo.setArt(bench, pieces);
        tents = inventoryRepo
                .create(lender.id(), "Zelte", InventoryType.INTERNAL, false)
                .id();
        inventoryRepo.createItem(tents, "Z-1", "Zelt", null, null);
        shares.setInventoryShare(
                lender.id(),
                LendingAudience.MEMBERS,
                benches,
                ShareScope.ALL_PARTNERS,
                ShareGrant.GRANT,
                List.of(),
                null);
        shares.setInventoryShare(lender.id(), tents, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(lender.id());
    }

    @Test
    void theMembersCatalogCountsTheMembersRulesAlone() {
        var members =
                catalog.products(lender.id(), shares.policyFor(lender.id(), LendingAudience.MEMBERS), null, null, null);

        assertEquals(
                List.of(benches),
                members.products().stream().map(p -> p.inventoryId()).toList());
        assertEquals(2, members.products().getFirst().free());
    }

    @Test
    void thePublicSeesNothingWithoutAPublicRule() {
        var everybody =
                catalog.products(lender.id(), shares.policyFor(lender.id(), LendingAudience.PUBLIC), null, null, null);

        assertFalse(everybody.offersAnything());
    }
}
