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
import dev.chojo.ember.feature.federation.entity.ShareLevel;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKind;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKindTile;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemotePiece;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.EmptyReason;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.lending.entity.CatalogTerms;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LendingTerms;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.lending.repository.LendingTermsRepository;
import dev.chojo.ember.feature.lending.service.LendingTermsService.TermsChange;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * The station's own catalog for its members: only the members' rules decide what is shown, and the members'
 * terms come with it.
 */
class OwnCatalogServiceTest extends RepositoryTestBase {

    private static OwnCatalogService own;
    private static InventoryShareService shares;
    private static LendingTermsService terms;
    private static Station lender;
    private static int benches;
    private static int bench;
    private static int firstBench;
    private static int tents;

    @BeforeAll
    static void setup() {
        var federation = TestFederationServices.of(new FederationRepository(), stationRepo);
        shares = new InventoryShareService(
                new InventoryShareRepository(), federation, inventoryRepo, artRepo, new ShareGroupTargets());
        var availability = new EquipmentAvailabilityService(
                new EquipmentAvailabilityRepository(), new EquipmentNeedRepository(), eventRepo, occurrenceCalendar);
        var catalog = new LendingCatalog(
                newLoanService(new DomainEventBus(Set.of()), availability),
                inventoryRepo,
                artRepo,
                stationRepo,
                availability,
                new InventorySetRepository(),
                fieldDefinitionService);
        terms = new LendingTermsService(new LendingTermsRepository(), shares);
        own = new OwnCatalogService(
                catalog,
                shares,
                terms,
                stationRepo,
                mock(InventoryPictureService.class),
                mock(LendingCatalogDocuments.class),
                mock(MediaLibraryService.class),
                inventoryRepo,
                new LendingPeriods(new LendingSettingsRepository()));

        lender = stationRepo.create("OwnCatalogLender");
        benches = inventoryRepo
                .create(lender.id(), "Bierbänke", InventoryType.INTERNAL, true)
                .id();
        bench = artRepo.create(benches, "Bank", "", 0).id();
        firstBench =
                inventoryRepo.createItem(benches, "OB-1", "Bank", null, null).id();
        artRepo.setArt(
                bench,
                List.of(
                        firstBench,
                        inventoryRepo
                                .createItem(benches, "OB-2", "Bank", null, null)
                                .id()));
        tents = inventoryRepo
                .create(lender.id(), "Zelte", InventoryType.INTERNAL, false)
                .id();
        inventoryRepo.createItem(tents, "OZ-1", "Zelt", null, null);
        shares.setInventoryShare(
                lender.id(),
                LendingAudience.MEMBERS,
                benches,
                ShareScope.ALL_PARTNERS,
                ShareGrant.GRANT,
                List.of(),
                null);
        shares.setInventoryShare(lender.id(), tents, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        terms.set(
                lender.id(),
                LendingAudience.MEMBERS,
                ShareLevel.INVENTORY,
                benches,
                new TermsChange(null, null, null, 500, "Abholung am Gerätehaus", null, null, null, null));
        terms.set(
                lender.id(),
                LendingAudience.MEMBERS,
                ShareLevel.ART,
                bench,
                new TermsChange(null, null, null, null, null, 1, null, null, null));
        terms.set(
                lender.id(),
                LendingAudience.PUBLIC,
                ShareLevel.INVENTORY,
                benches,
                new TermsChange(5000, null, null, null, null, null, null, null, null));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(lender.id());
    }

    @Test
    void membersSeeOnlyWhatIsSharedWithMembersWithTheirOwnPrice() {
        var list = own.products(lender.id(), null, null, null);

        assertEquals(
                List.of(benches),
                list.products().stream().map(p -> p.product().inventoryId()).toList());
        var summary = list.products().getFirst();
        assertEquals(lender.uid(), summary.stationId());
        assertEquals(lender.name(), summary.stationName());
        assertNull(summary.distanceKm());
        assertEquals(
                List.of(new CatalogTerms(
                        null,
                        null,
                        LinePrice.of(PriceUnit.PER_RENTAL, 500, "Abholung am Gerätehaus"),
                        null,
                        null,
                        null)),
                summary.terms());
    }

    /** A kind a search reaches comes with its own terms beside the product's, for the tile it gets. */
    @Test
    void aKindASearchReachesCarriesItsTerms() {
        int garnitures = inventoryRepo
                .create(lender.id(), "Festgarnituren", InventoryType.INTERNAL, false, false)
                .id();
        int table = artRepo.create(garnitures, "Biertisch", "", 0).id();
        artRepo.setArt(
                table,
                List.of(inventoryRepo
                        .createItem(garnitures, "OG-1", "Tisch", null, null)
                        .id()));
        shares.setInventoryShare(
                lender.id(),
                LendingAudience.MEMBERS,
                garnitures,
                ShareScope.ALL_PARTNERS,
                ShareGrant.GRANT,
                List.of(),
                null);
        terms.set(
                lender.id(),
                LendingAudience.MEMBERS,
                ShareLevel.ART,
                table,
                new TermsChange(300, null, null, null, null, null, null, null, null));
        int seat = artRepo.create(garnitures, "Sitzbank", "", 1).id();
        artRepo.setArt(
                seat,
                List.of(inventoryRepo
                        .createItem(garnitures, "OG-2", "Sitz", null, null)
                        .id()));
        terms.set(
                lender.id(),
                LendingAudience.MEMBERS,
                ShareLevel.INVENTORY,
                garnitures,
                new TermsChange(null, null, null, 800, null, null, null, null, null));
        try {
            var inherited = own.products(lender.id(), "Sitzbank", null, null).products().stream()
                    .filter(found -> found.product().inventoryId() == garnitures)
                    .findFirst()
                    .orElseThrow();
            assertEquals(
                    List.of(
                            new CatalogTerms(
                                    null, null, LinePrice.of(PriceUnit.PER_RENTAL, 800, null), null, null, null),
                            new CatalogTerms(
                                    seat, null, LinePrice.of(PriceUnit.PER_RENTAL, 800, null), null, null, null)),
                    inherited.terms(),
                    "a kind without terms of its own shows the product's");

            var summary = own.products(lender.id(), "Biertisch", null, null).products().stream()
                    .filter(found -> found.product().inventoryId() == garnitures)
                    .findFirst()
                    .orElseThrow();

            assertEquals(
                    List.of(table),
                    summary.product().matchedKinds().stream()
                            .map(RemoteKindTile::artId)
                            .toList());
            assertEquals(
                    List.of(
                            new CatalogTerms(
                                    null, null, LinePrice.of(PriceUnit.PER_RENTAL, 800, null), null, null, null),
                            new CatalogTerms(
                                    table, null, LinePrice.of(PriceUnit.PER_DAY, 300, null), null, null, null)),
                    summary.terms());
        } finally {
            inventoryRepo.delete(garnitures);
        }
    }

    /** An inventory of copies has no kinds to show apart, so a search through its kind brings no kind tile. */
    @Test
    void anInventoryOfCopiesBringsNoKindTile() {
        var summary = own.products(lender.id(), "Bank", null, null).products().stream()
                .filter(found -> found.product().inventoryId() == benches)
                .findFirst()
                .orElseThrow();

        assertEquals(List.of(), summary.product().matchedKinds());
    }

    @Test
    void aPartnerRuleNeverReachesAMember() {
        var refused = assertThrows(RefusalResponse.class, () -> own.product(lender.id(), tents, null, null));
        assertEquals(FederationRefusal.LENDING_PRODUCT_NOT_OFFERED, refused.refusal());
        assertEquals(
                List.of(),
                List.copyOf(
                        own.productsOf(lender.id(), List.of(tents), null, null).keySet()));
        assertEquals(
                FederationRefusal.LENDING_PICTURE_NOT_OFFERED,
                assertThrows(RefusalResponse.class, () -> own.picture(lender.id(), "no-such-key", 0))
                        .refusal());
    }

    @Test
    void aProductCarriesTheTermsOfItsRowsTheMostSpecificWinning() {
        var detail = own.product(lender.id(), benches, null, null);

        assertEquals(
                List.of(new CatalogTerms(
                        null,
                        null,
                        LinePrice.of(PriceUnit.PER_RENTAL, 500, "Abholung am Gerätehaus"),
                        null,
                        null,
                        null)),
                detail.terms());
        assertEquals(LendingPeriods.DEFAULT_DAYS, detail.longestDays());
        assertEquals(1, own.maxPerRequest(lender.id(), benches, bench, null));
        assertEquals(bench, own.kindOf(null, firstBench));
        assertEquals(1, own.maxPerRequest(lender.id(), benches, null, firstBench));
        assertNull(own.maxPerRequest(lender.id(), benches, null, null));
        assertEquals(
                List.of(benches),
                List.copyOf(own.productsOf(lender.id(), List.of(benches, tents), null, null)
                        .keySet()));
    }

    @Test
    void anEmptyAnswerShowsWhetherNothingIsSharedOrNothingFits() {
        var empty = stationRepo.create("OwnCatalogEmpty");
        try {
            assertEquals(
                    EmptyReason.NOTHING_SHARED,
                    own.products(empty.id(), null, null, null).emptyReason());
            assertEquals(
                    EmptyReason.NOTHING_FREE,
                    own.products(lender.id(), "nichts passt hier", null, null).emptyReason());
        } finally {
            stationRepo.delete(empty.id());
        }
        assertEquals(31, own.days(lender.id(), benches, "2030-07", null).days().size());
    }

    @Test
    void eachKindAndPieceTakesItsOwnTermsOrThoseAboveIt() {
        var product = new RemoteProduct(
                9,
                "Spiele",
                "",
                null,
                null,
                null,
                null,
                List.of(new RemoteKind(4, "Karten", "", null, null, null, 2)),
                List.of(new RemotePiece(21, "Catan", "", null, true)),
                List.of());
        var whole = terms(9, null, null, 300, 2);
        var cards = terms(null, 4, null, null, 1);
        var catan = terms(null, null, 21, 800, null);
        var resolved = new LendingTermsService.Resolved(Map.of(9, whole), Map.of(4, cards), Map.of(21, catan));

        assertEquals(
                List.of(
                        CatalogTerms.of(null, null, whole),
                        CatalogTerms.of(4, null, cards),
                        CatalogTerms.of(null, 21, catan)),
                OwnCatalogService.termsOf(resolved, product));
    }

    private static LendingTerms terms(
            Integer inventoryId, Integer artId, Integer itemId, Integer priceCents, Integer maxPerRequest) {
        return new LendingTerms(
                1,
                1,
                LendingAudience.MEMBERS,
                inventoryId,
                artId,
                itemId,
                priceCents == null ? LinePrice.NONE : LinePrice.of(PriceUnit.PER_DAY, priceCents, null),
                maxPerRequest,
                null,
                0,
                null);
    }
}
