/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachmentOwner;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.repository.InventoryAttachmentRepository;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.inventory.service.InventoryAttachmentService;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.SharePolicy;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The catalog counts one station's stock under whatever policy it is handed, not only a partner's. */
class LendingCatalogTest extends RepositoryTestBase {

    private static final AtomicInteger FILES = new AtomicInteger();

    private static LendingCatalog catalog;
    private static LendingCatalogDocuments documents;
    private static InventoryAttachmentService attachments;
    private static int benchPublic;
    private static int benchForPartners;
    private static int tentForPartners;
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
        var media = mock(MediaLibraryService.class);
        when(media.findFile(anyInt())).thenAnswer(call -> mediaFileRepo.findById(call.getArgument(0)));
        attachments = new InventoryAttachmentService(new InventoryAttachmentRepository(), inventoryService, media);
        documents = new LendingCatalogDocuments(catalog, attachments);
        lender = stationRepo.create("CatalogMembersLender");
        benches = inventoryRepo
                .create(lender.id(), "Bierbänke", InventoryType.INTERNAL, false, false)
                .id();
        int bench = artRepo.create(benches, "Bank", "", 0).id();
        for (int n = 1; n <= 2; n++) {
            inventoryRepo.createItem(benches, "B-" + n, "Bank", null, bench, null, ItemOwner.STATION, null);
        }
        tents = inventoryRepo
                .create(lender.id(), "Zelte", InventoryType.INTERNAL, false, false)
                .id();
        int tent = inventoryRepo.createItem(tents, "Z-1", "Zelt", null, null).id();
        shares.setInventoryShare(
                lender.id(),
                LendingAudience.MEMBERS,
                benches,
                ShareScope.ALL_PARTNERS,
                ShareGrant.GRANT,
                List.of(),
                null);
        shares.setInventoryShare(lender.id(), tents, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        benchPublic = hang(benches, InventoryAttachmentOwner.kind(bench), false, true);
        benchForPartners = hang(benches, InventoryAttachmentOwner.kind(bench), true, false);
        tentForPartners = hang(tents, InventoryAttachmentOwner.piece(tent), true, false);
    }

    private static int hang(int inventoryId, InventoryAttachmentOwner owner, boolean forPartners, boolean publicly) {
        String hash = String.format("%064d", FILES.incrementAndGet() + 8_000_000L);
        int fileId = mediaFileRepo
                .create(null, lender.id(), hash, "anleitung.pdf", "application/pdf", 8)
                .id();
        var document = attachments.attach(lender.id(), inventoryId, owner, fileId, null, false);
        attachments.update(lender.id(), inventoryId, owner, document.id(), null, null, forPartners, publicly);
        return document.id();
    }

    private static SharePolicy partners() {
        return SharePolicy.of(shares.findShares(lender.id(), LendingAudience.PARTNERS), share -> true);
    }

    private static List<Integer> ids(List<InventoryAttachment> found) {
        return found.stream().map(InventoryAttachment::id).toList();
    }

    @AfterAll
    static void cleanup() {
        query("DELETE FROM inventory WHERE station_id = :station_id;")
                .single(call().bind("station_id", lender.id()))
                .delete();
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

    @Test
    void membersReadTheDocumentsMarkedPublicAndPartnersThoseMarkedForThem() {
        var membersPolicy = shares.policyFor(lender.id(), LendingAudience.MEMBERS);

        assertEquals(
                List.of(benchPublic),
                ids(documents.documents(lender.id(), membersPolicy, LendingAudience.MEMBERS, benches)));
        assertEquals(
                List.of(tentForPartners),
                ids(documents.documents(lender.id(), partners(), LendingAudience.PARTNERS, tents)));
        assertFalse(ids(documents.documents(lender.id(), membersPolicy, LendingAudience.MEMBERS, benches))
                .contains(benchForPartners));
    }

    @Test
    void aProductNotOfferedToTheLevelShowsNoDocument() {
        var refused = assertThrows(
                RefusalResponse.class,
                () -> documents.documents(
                        lender.id(),
                        shares.policyFor(lender.id(), LendingAudience.MEMBERS),
                        LendingAudience.MEMBERS,
                        tents));
        assertEquals(FederationRefusal.LENDING_PRODUCT_NOT_OFFERED, refused.refusal());
    }
}
