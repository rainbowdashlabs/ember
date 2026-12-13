/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Lending;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareLevel;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteDayCount;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKindTile;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.lending.entity.CatalogTerms;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.RentalSettings;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.lending.repository.LendingTermsRepository;
import dev.chojo.ember.feature.lending.repository.RentalSettingsRepository;
import dev.chojo.ember.feature.lending.service.LendingTermsService.TermsChange;
import dev.chojo.ember.feature.lending.service.PublicCatalogService.LineFit;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The public rental's catalog: only what is shared with the public, only at a station whose rental is open, and
 * every number capped at what one request may ask for.
 */
class PublicCatalogServiceTest extends RepositoryTestBase {

    private static PublicCatalogService rental;
    private static LendingTermsService terms;
    private static ModuleAvailability modules;
    private static RentalSettingsRepository settings;
    private static Station lender;
    private static int benches;
    private static int bench;
    private static int tents;
    private static int tent;
    private static int firstBench;
    private static int single;

    @BeforeAll
    static void setup() {
        var federation = TestFederationServices.of(new FederationRepository(), stationRepo);
        var shares = new InventoryShareService(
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
        settings = new RentalSettingsRepository();
        modules = mock(ModuleAvailability.class);
        var mail = mock(EmailService.class);
        when(mail.canStationSend(anyInt())).thenReturn(true);
        rental = new PublicCatalogService(
                catalog,
                shares,
                terms,
                stationRepo,
                mock(InventoryPictureService.class),
                mock(LendingCatalogDocuments.class),
                mock(MediaLibraryService.class),
                inventoryRepo,
                new RentalSettingsService(
                        settings,
                        stationMemberRepo,
                        mail,
                        new Lending(),
                        new LendingPeriods(new LendingSettingsRepository())),
                new RentalOpenness(settings, modules),
                new LendingPeriods(new LendingSettingsRepository()));

        lender = stationRepo.create("PublicRentalLender");
        benches = inventoryRepo
                .create(lender.id(), "Bierbänke", InventoryType.INTERNAL, false, false)
                .id();
        bench = artRepo.create(benches, "Bank", "", 0).id();
        var pieces = new ArrayList<Integer>();
        for (int i = 1; i <= 12; i++) {
            pieces.add(inventoryRepo
                    .createItem(benches, "PB-" + i, "Bank", null, null)
                    .id());
        }
        artRepo.setArt(bench, pieces);
        firstBench = pieces.getFirst();
        single = inventoryRepo.createItem(benches, "PT-1", "Tisch", null, null).id();
        tents = inventoryRepo
                .create(lender.id(), "Zelte", InventoryType.INTERNAL, false, false)
                .id();
        tent = inventoryRepo.createItem(tents, "PZ-1", "Zelt", null, null).id();
        shares.setInventoryShare(
                lender.id(),
                LendingAudience.PUBLIC,
                benches,
                ShareScope.ALL_PARTNERS,
                ShareGrant.GRANT,
                List.of(),
                null);
        shares.setInventoryShare(
                lender.id(),
                LendingAudience.MEMBERS,
                tents,
                ShareScope.ALL_PARTNERS,
                ShareGrant.GRANT,
                List.of(),
                null);
    }

    @BeforeEach
    void open() {
        when(modules.disabledAt(anyInt())).thenReturn(Set.of());
        settings.save(settingsOf(true, 0));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(lender.id());
    }

    private static RentalSettings settingsOf(boolean enabled, int noticeDays) {
        return new RentalSettings(
                lender.id(), enabled, "", null, noticeDays, 14, 12, 10, List.of(), List.of(), null, null);
    }

    private static void refused(FederationRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    @Test
    void onlyAStationWhoseRentalIsOpenAnswers() {
        assertEquals(lender.id(), rental.openStation(lender.uid().toString()));
        refused(FederationRefusal.LENDING_RENTAL_NOT_OPEN, () -> rental.openStation("no-such-station"));

        when(modules.disabledAt(lender.id())).thenReturn(Set.of(StationModule.INVENTORY_LENDING));
        refused(
                FederationRefusal.LENDING_RENTAL_NOT_OPEN,
                () -> rental.openStation(lender.uid().toString()));

        when(modules.disabledAt(lender.id())).thenReturn(Set.of());
        settings.save(settingsOf(false, 0));
        refused(
                FederationRefusal.LENDING_RENTAL_NOT_OPEN,
                () -> rental.openStation(lender.uid().toString()));
    }

    @Test
    void thePublicSeesOnlyItsOwnLevelWithNumbersCappedAtTheDefault() {
        var list = rental.products(lender.id(), null, null, null);

        assertEquals(
                List.of(benches),
                list.products().stream().map(p -> p.product().inventoryId()).toList());
        var summary = list.products().getFirst().product();
        assertEquals(10, summary.free(), "twelve free benches show as the default maximum");
        assertEquals(
                List.of(new CatalogTerms(null, null, LinePrice.NONE, 10, null, null)),
                list.products().getFirst().terms());
        refused(FederationRefusal.LENDING_PRODUCT_NOT_OFFERED, () -> rental.product(lender.id(), tents, null, null));
    }

    /** A kind tile shows the public no more than one request may ask for, as every other number. */
    @Test
    void aKindTileIsCappedLikeItsProduct() {
        var summary = rental.products(lender.id(), "Bank", null, null)
                .products()
                .getFirst()
                .product();

        assertEquals(
                List.of(bench),
                summary.matchedKinds().stream().map(RemoteKindTile::artId).toList());
        assertEquals(10, summary.matchedKinds().getFirst().free(), "twelve free benches show as the default maximum");
    }

    @Test
    void aMaximumOfTheTermsCapsTheRowItCovers() {
        terms.set(
                lender.id(),
                LendingAudience.PUBLIC,
                ShareLevel.ART,
                bench,
                new TermsChange(null, null, null, null, null, 3, null, null, null));
        try {
            var product = rental.product(lender.id(), benches, null, null).product();
            var kind = product.kinds().getFirst();
            assertEquals(3, kind.free());
            assertNull(kind.pieces(), "the pieces of a kind are never listed, so they cannot be counted");
            assertNull(kind.fields());
            assertEquals(
                    List.of(single),
                    product.pieces().stream().map(piece -> piece.itemId()).toList());
            assertNull(product.pieces().getFirst().fields());
            var month = LocalDate.now().toString().substring(0, 7);
            for (var day : rental.days(lender.id(), benches, month, null).days()) {
                for (RemoteDayCount count : day.counts()) {
                    assertTrue(count.free() <= 3 && count.offered() <= 3, () -> "capped: " + count);
                }
            }
        } finally {
            terms.set(
                    lender.id(),
                    LendingAudience.PUBLIC,
                    ShareLevel.ART,
                    bench,
                    new TermsChange(null, null, null, null, null, null, null, null, null));
        }
    }

    @Test
    void availabilityAnswersPerDayWhetherTheRowsFitAndUpToHowMany() {
        settings.save(settingsOf(true, 2));
        LocalDate today = StationFormat.today(lender);

        var days = rental.availability(
                lender.id(), today, today.plusDays(4), "art-" + bench + ":4, item-" + single + ":2");

        assertEquals(today.plusDays(2), days.getFirst().day(), "days before the shortest notice are left out");
        assertEquals(3, days.size());
        assertEquals(
                List.of(new LineFit("art-" + bench, true, 10), new LineFit("item-" + single, false, 1)),
                days.getFirst().lines());
    }

    @Test
    void availabilityRefusesWhatItCannotRead() {
        LocalDate today = StationFormat.today(lender);
        refused(
                FederationRefusal.LENDING_RENTAL_WINDOW_INVALID,
                () -> rental.availability(lender.id(), today, today.plusDays(62), "art-" + bench + ":1"));
        refused(
                FederationRefusal.LENDING_RENTAL_WINDOW_INVALID,
                () -> rental.availability(lender.id(), today, today.minusDays(1), "art-" + bench + ":1"));
        refused(
                FederationRefusal.LENDING_RENTAL_LINES_INVALID,
                () -> rental.availability(lender.id(), today, today, "art-" + bench + ":0"));
        refused(
                FederationRefusal.LENDING_RENTAL_LINES_INVALID,
                () -> rental.availability(lender.id(), today, today, "bench:2"));
        refused(
                FederationRefusal.LENDING_PRODUCT_NOT_OFFERED,
                () -> rental.availability(lender.id(), today, today, "item-" + tent + ":1"));
        refused(
                FederationRefusal.LENDING_PRODUCT_NOT_OFFERED,
                () -> rental.availability(lender.id(), today, today, "inventory-" + benches + ":1"));
        refused(
                FederationRefusal.LENDING_PRODUCT_NOT_OFFERED,
                () -> rental.availability(lender.id(), today, today, "item-" + firstBench + ":1"));
        refused(
                FederationRefusal.LENDING_PRODUCT_NOT_OFFERED,
                () -> rental.days(lender.id(), benches, today.toString().substring(0, 7), firstBench));
        refused(
                FederationRefusal.LENDING_RENTAL_WINDOW_INVALID,
                () -> rental.products(lender.id(), null, today, today.plusYears(100)));
    }
}
