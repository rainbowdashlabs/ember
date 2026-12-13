/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.federation.FederationTestContracts;
import dev.chojo.ember.feature.federation.FederationTestTransport;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteFieldValue;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKind;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKindTile;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemotePiece;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductBatch;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductQuery;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductSummary;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProducts;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteSet;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteSetPart;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteSetTile;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.EmptyReason;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.inventory.entity.FieldConfig;
import dev.chojo.ember.feature.inventory.entity.InventoryItemMetadata;
import dev.chojo.ember.feature.inventory.entity.InventorySetPart;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemFieldValues;
import dev.chojo.ember.feature.inventory.entity.LineTarget;
import dev.chojo.ember.feature.inventory.repository.InventorySearchRepository;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.inventory.service.InventorySearchService;
import dev.chojo.ember.feature.lending.TestLending;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.lending.service.InventoryShareService;
import dev.chojo.ember.feature.lending.service.LendingCatalog;
import dev.chojo.ember.feature.lending.service.LendingPeriods;
import dev.chojo.ember.feature.lending.service.LoanService;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static dev.chojo.ember.feature.federation.FederationTestContracts.pathIs;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The lending catalog as a partner sees it: one product per shared inventory, counted per kind or listed
 * piece by piece, narrowed by days and by search, with a calendar per day, and asked for across a
 * partnership on this instance.
 */
class LendingCatalogServiceTest extends RepositoryTestBase {
    private static final LocalDate DAY = LocalDate.of(2030, 6, 12);

    private static LoanService lending;

    private static FederatedLendingService lendingFederated;
    private static LendingCatalogService catalog;
    private static EquipmentAvailabilityService availability;
    private static FederationService federation;
    private static FederationRepository federationRepo;
    private static FederationHttpClient httpClient;
    private static InventoryShareService shares;

    private static Station lender;
    private static Station borrower;
    private static ServingPartner asking;

    private static int radios;
    private static int handheld;
    private static int charger;
    private static int handheldOne;
    private static int cases;
    private static int games;
    private static int catan;
    private static int secret;
    private static int hidden;
    private static int benches;
    private static Station quiet;
    private static ServingPartner askingQuiet;
    private static int borrowerMember;

    @BeforeAll
    static void setUp() {
        federationRepo = new FederationRepository();
        federation = TestFederationServices.of(federationRepo, stationRepo);
        shares = new InventoryShareService(
                new InventoryShareRepository(), federation, inventoryRepo, artRepo, new ShareGroupTargets());
        availability = new EquipmentAvailabilityService(
                new EquipmentAvailabilityRepository(), new EquipmentNeedRepository(), eventRepo, occurrenceCalendar);
        httpClient = mock(FederationHttpClient.class);
        var transport = new FederationTestTransport(httpClient, federationRepo, stationRepo);
        var fanout = new FederationFanout(new TaskScheduler());
        var wiredLending = TestLending.of(
                new LendingRepository(),
                transport.transport(),
                federation,
                stationRepo,
                inventoryRepo,
                clusterRepo,
                itemCustodyService,
                borrowedGearService,
                shares,
                artRepo,
                lineTargetService,
                availability,
                new DomainEventBus(Set.of()),
                new InventorySearchService(new InventorySearchRepository(), stationRepo),
                memberNameResolver);
        lending = wiredLending.loans();
        lendingFederated = wiredLending.federated();
        var lendingCatalog = new LendingCatalog(
                lending,
                inventoryRepo,
                artRepo,
                stationRepo,
                availability,
                new InventorySetRepository(),
                fieldDefinitionService);
        catalog = new LendingCatalogService(
                lendingCatalog,
                lendingFederated,
                shares,
                stationRepo,
                federation,
                transport.transport(),
                fanout,
                new LendingPeriods(new LendingSettingsRepository()));
        transport.serve(lendingFederated, catalog);

        lender = stationRepo.create("Catalog Lender " + UUID.randomUUID());
        borrower = stationRepo.create("Catalog Borrower " + UUID.randomUUID());
        onTheTestClock(lender, borrower);
        stationRepo.updateLocation(lender.id(), "Hauptstraße 1", "12345", "Musterstadt", "DE", null, null);
        var keyPair = federation.generateKeyPair();
        federation.acceptInvite(borrower.id(), lender.id(), federation.encodePublicKey(keyPair), null, null);
        for (var station : List.of(lender, borrower)) {
            for (var partner : federation.findPartners(station.id())) {
                federationRepo.upsertCapability(partner.id(), CapabilityType.INVENTORY_LEND, Direction.IMPORT, true);
                federationRepo.upsertCapability(partner.id(), CapabilityType.INVENTORY_LEND, Direction.EXPORT, true);
            }
        }
        var lenderSide = federation.findPartners(lender.id()).getFirst();
        asking = new ServingPartner(lenderSide, borrower.uid());

        radios = inventoryRepo
                .create(lender.id(), "Funk", InventoryType.INTERNAL, false, false)
                .id();
        inventoryRepo.setDescription(radios, "**Digitale** Handfunkgeräte\n\n- mit Akku\n- mit Clip");
        handheld = artRepo.create(radios, "FuG 8b", "intern", 0).id();
        artRepo.setDescription(handheld, "Mit Lautsprechermikrofon");
        charger = artRepo.create(radios, "Ladestation", "", 1).id();
        handheldOne =
                inventoryRepo.createItem(radios, "F-1", "FuG 8b 1", null, null).id();
        int handheldTwo =
                inventoryRepo.createItem(radios, "F-2", "FuG 8b 2", null, null).id();
        int chargerOne =
                inventoryRepo.createItem(radios, "L-1", "Lader 1", null, null).id();
        int handheldKept =
                inventoryRepo.createItem(radios, "F-3", "FuG 8b 3", null, null).id();
        artRepo.setArt(handheld, List.of(handheldOne, handheldTwo, handheldKept));
        artRepo.setArt(charger, List.of(chargerOne));
        artRepo.setPictureKey(handheld, "fug-photo");
        cases = artRepo.create(radios, "Koffer", "", 2).id();
        int caseOne =
                inventoryRepo.createItem(radios, "K-1", "Koffer 1", null, null).id();
        artRepo.setArt(cases, List.of(caseOne));
        artRepo.setPictureKey(cases, "case-photo");
        shares.setInventoryShare(lender.id(), radios, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        shares.setItemShare(lender.id(), handheldKept, ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of());
        shares.setItemShare(lender.id(), caseOne, ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of());

        games = inventoryRepo
                .create(lender.id(), "Spiele", InventoryType.INTERNAL, false, false)
                .id();
        catan = inventoryRepo
                .createItem(games, "SP-1", "Siedler von Catan", null, null)
                .id();
        secret = inventoryRepo
                .createItem(games, "SP-2", "Geheimspiel", null, null)
                .id();
        inventoryRepo.setItemDescription(catan, "Rohstoffe handeln");
        inventoryRepo.setItemPictureKey(catan, "catan-photo");
        inventoryRepo.setItemPictureKey(secret, "secret-photo");
        shares.setInventoryShare(lender.id(), games, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        shares.setItemShare(lender.id(), secret, ShareScope.ALL_PARTNERS, ShareGrant.WITHHOLD, List.of());

        hidden = inventoryRepo
                .create(lender.id(), "Nicht verliehen", InventoryType.INTERNAL, true)
                .id();
        inventoryRepo.createItem(hidden, "N-1", "Nicht verliehen", null, null);
        inventoryRepo.setPictureKey(hidden, "hidden-photo");

        benches = inventoryRepo
                .create(lender.id(), "Bänke", InventoryType.INTERNAL, false)
                .id();
        for (int index = 1; index <= 3; index++) {
            inventoryRepo.createItem(benches, "B-" + index, "Bank " + index, null, null);
        }
        shares.setInventoryShare(lender.id(), benches, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

        quiet = stationRepo.create("Catalog Quiet " + UUID.randomUUID());
        var quietKeys = federation.generateKeyPair();
        federation.acceptInvite(borrower.id(), quiet.id(), federation.encodePublicKey(quietKeys), null, null);
        askingQuiet = new ServingPartner(federation.findPartners(quiet.id()).getFirst(), borrower.uid());

        var account = accountRepo.create("catalog-" + UUID.randomUUID() + "@test.example", "Kata", "Log");
        borrowerMember = stationMemberRepo.create(borrower.id(), account.id()).id();
    }

    @AfterAll
    static void cleanup() {
        for (var station : List.of(lender, borrower)) {
            for (var partner : federation.findPartners(station.id())) federationRepo.deletePartner(partner.id());
        }
        for (var partner : federation.findPartners(quiet.id())) federationRepo.deletePartner(partner.id());
        stationRepo.delete(lender.id());
        stationRepo.delete(borrower.id());
        stationRepo.delete(quiet.id());
    }

    private static RemoteProductSummary summaryOf(List<RemoteProductSummary> products, int inventoryId) {
        return products.stream()
                .filter(p -> p.inventoryId() == inventoryId)
                .findFirst()
                .orElseThrow();
    }

    /**
     * Every shared inventory is one product: kinds are counted, the pieces without a kind of an
     * inventory of different things are single pieces, and an inventory of copies is one count.
     */
    @Test
    void eachSharedInventoryIsOneProduct() {
        var products = catalog.serveProducts(asking, null, null, null);

        assertTrue(products.offersAnything());
        assertFalse(products.products().stream().anyMatch(p -> p.inventoryId() == hidden));
        var funk = summaryOf(products.products(), radios);
        assertEquals(2, funk.kinds());
        assertEquals(3, funk.free());
        assertEquals(0, funk.pieces());
        assertEquals("Digitale Handfunkgeräte • mit Akku • mit Clip", funk.teaser());
        var spiele = summaryOf(products.products(), games);
        assertEquals(0, spiele.kinds());
        assertEquals(1, spiele.pieces(), "the withheld game is not counted");
        var bank = summaryOf(products.products(), benches);
        assertEquals(1, bank.kinds());
        assertEquals(3, bank.free());
    }

    /** A search through a kind or a piece shows its name on the tile; a withheld piece shows nothing. */
    @Test
    void aSearchShowsWhatItMatched() {
        assertEquals(
                List.of("FuG 8b"),
                summaryOf(
                                catalog.serveProducts(asking, "Lautsprecher", null, null)
                                        .products(),
                                radios)
                        .matched());
        assertEquals(
                List.of("Siedler von Catan"),
                summaryOf(catalog.serveProducts(asking, "catan", null, null).products(), games)
                        .matched());
        assertTrue(catalog.serveProducts(asking, "Geheimspiel", null, null)
                .products()
                .isEmpty());
    }

    /**
     * A kind a search reaches is a tile of its own beside its product, with its photo and what is free of it; a kind
     * offered nothing free, a withheld kind and a search through the product itself bring no kind tile.
     */
    @Test
    void aKindASearchReachesIsATileOfItsOwn() {
        var funk = summaryOf(
                catalog.serveProducts(asking, "Lautsprecher", null, null).products(), radios);
        assertEquals(
                List.of(new RemoteKindTile(handheld, "FuG 8b", "Mit Lautsprechermikrofon", "fug-photo", null, null, 2)),
                funk.matchedKinds());
        var charging = summaryOf(
                catalog.serveProducts(asking, "Ladestation", null, null).products(), radios);
        assertEquals(
                List.of("Ladestation"),
                charging.matchedKinds().stream().map(RemoteKindTile::name).toList());
        assertNull(
                charging.matchedKinds().getFirst().pictureKey(), "without a photo of its own it takes the product's");
        assertTrue(catalog.serveProducts(asking, "Koffer", null, null).products().stream()
                .flatMap(product -> product.matchedKinds().stream())
                .noneMatch(kind -> kind.artId() == cases));
        assertEquals(
                List.of(),
                summaryOf(catalog.serveProducts(asking, "Funk", null, null).products(), radios)
                        .matchedKinds());
    }

    /** A partner's kind tiles reach the asking station, no more of one product than a catalog shows. */
    @Test
    void aPartnersKindTilesReachTheAskingStation() {
        var products =
                catalog.findProducts(borrower.id(), "Lautsprecher", null, null).products();
        var funk = products.stream()
                .filter(summary -> summary.product().inventoryId() == radios)
                .findFirst()
                .orElseThrow()
                .product();
        assertEquals(
                List.of(handheld),
                funk.matchedKinds().stream().map(RemoteKindTile::artId).toList());
        var many = Collections.nCopies(5, new RemoteKindTile(1, "Bank", "", null, null, null, 1));
        var received = new RemoteProductSummary(
                        7, "Garnitur", "", null, null, null, 1, 0, 5, List.of(), 0, List.of(), null, many)
                .withViaGroups(List.of());
        assertEquals(RemoteLendingRoutes.MAX_KIND_TILES, received.matchedKinds().size());
    }

    /** A blocked piece is not free over the days it is blocked, and a station-wide block empties the catalog. */
    @Test
    void blocksTakeWhatTheyCoverOutOfTheWindow() {
        var block = lending.createBlock(
                lender.id(), new LoanService.BlockTarget(null, null, List.of(handheldOne), null), DAY, DAY, "Wartung");
        try {
            var funk = summaryOf(catalog.serveProducts(asking, null, DAY, DAY).products(), radios);
            assertEquals(2, funk.free());
            var product = catalog.serveProduct(asking, radios, DAY, DAY);
            assertEquals(1, kindOf(product.kinds(), handheld).free());
            assertEquals(
                    3,
                    summaryOf(
                                    catalog.serveProducts(asking, null, DAY.plusDays(1), DAY.plusDays(1))
                                            .products(),
                                    radios)
                            .free());
        } finally {
            lending.deleteBlock(block.id(), lender.id());
        }
        var all = lending.createBlock(
                lender.id(), new LoanService.BlockTarget(null, null, List.of(), null), DAY, DAY, "Feiertag");
        try {
            var products = catalog.serveProducts(asking, null, DAY, DAY);
            assertTrue(products.offersAnything());
            assertTrue(products.products().isEmpty());
        } finally {
            lending.deleteBlock(all.id(), lender.id());
        }
    }

    /** The product page lists kinds with their descriptions, the address, and never the internal note. */
    @Test
    void aProductWithKindsCountsThem() {
        var product = catalog.serveProduct(asking, radios, null, null);

        assertEquals(
                List.of(handheld, charger),
                product.kinds().stream().map(RemoteKind::artId).toList());
        assertEquals(
                "Mit Lautsprechermikrofon", kindOf(product.kinds(), handheld).description());
        assertEquals(2, kindOf(product.kinds(), handheld).free());
        assertEquals("Musterstadt", product.address().city());
        assertTrue(product.pieces().isEmpty());
    }

    /** The pieces without a kind are listed one by one with their own text and photo. */
    @Test
    void piecesWithoutAKindAreListedOneByOne() {
        var product = catalog.serveProduct(asking, games, null, null);

        assertTrue(product.kinds().isEmpty());
        assertEquals(
                List.of(catan),
                product.pieces().stream().map(RemotePiece::itemId).toList());
        RemotePiece piece = product.pieces().getFirst();
        assertEquals("Rohstoffe handeln", piece.description());
        assertEquals("catan-photo", piece.pictureKey());
        assertTrue(piece.free());
    }

    /**
     * The stock and the lendable pieces read for the whole station at once are what the reads per
     * inventory and per kind give, row by row.
     */
    @Test
    void theStationWideReadsMatchTheReadsPerRow() {
        var inventories = inventoryRepo.findByStation(lender.id());
        var kinds = artRepo.findByStation(lender.id());
        var questions = availability.questionsAt(lender.id(), inventories, kinds);
        for (var inventory : inventories) {
            var target = LineTarget.inventory(inventory.id());
            assertEquals(availability.question(lender.id(), target).orElseThrow(), questions.get(target));
        }
        for (var kind : kinds) {
            var target = LineTarget.art(kind.id());
            assertEquals(availability.question(lender.id(), target).orElseThrow(), questions.get(target));
        }
        var lendable = inventoryRepo.findLendableByStation(lender.id());
        var stock = inventoryRepo.findStockByStation(lender.id());
        var presentations = inventoryRepo.findItemPresentationsByStation(lender.id());
        for (var inventory : inventories) {
            assertEquals(
                    inventoryRepo.findLendable(inventory.id()),
                    lendable.getOrDefault(inventory.id(), List.of()),
                    inventory.name());
            assertEquals(
                    Set.copyOf(inventoryRepo.findStock(inventory.id())),
                    Set.copyOf(stock.getOrDefault(inventory.id(), List.of())),
                    inventory.name());
            for (var presentation : inventoryRepo.findItemPresentations(inventory.id())) {
                assertEquals(presentation, presentations.get(presentation.itemId()));
            }
        }
    }

    /**
     * A set is offered where every part is, counted as whole sets from what its kinds have free: it shows
     * on the product with its parts, as a tile in the list, as a row of the calendar, and its photo may be
     * fetched. A set with a part the partner is not offered is not there at all, nor its photo, and neither
     * is a set that takes more than is on offer, which could never be lent whole.
     */
    @Test
    void aSetIsOfferedWholeWhereAllItsPartsAre() {
        var sets = new InventorySetRepository();
        var radioSet = sets.create(
                radios,
                "Funkpaket",
                "Zwei Geräte und ein Lader",
                0,
                List.of(InventorySetPart.kind(handheld, 2), InventorySetPart.kind(charger, 1)));
        var caseSet = sets.create(radios, "Kofferpaket", "", 1, List.of(InventorySetPart.kind(cases, 1)));
        var bigSet = sets.create(radios, "Großes Funkpaket", "", 2, List.of(InventorySetPart.kind(handheld, 3)));
        sets.setPictureKey(radioSet.id(), "radio-set-photo");
        sets.setPictureKey(caseSet.id(), "case-set-photo");
        sets.setPictureKey(bigSet.id(), "big-set-photo");
        try {
            var product = catalog.serveProduct(asking, radios, DAY, DAY);
            assertEquals(
                    List.of(radioSet.id()),
                    product.sets().stream().map(RemoteSet::setId).toList());
            var offered = product.sets().getFirst();
            assertEquals(1, offered.free());
            assertEquals(
                    List.of(
                            new RemoteSetPart(handheld, null, 2, "FuG 8b"),
                            new RemoteSetPart(charger, null, 1, "Ladestation")),
                    offered.parts());

            var tile = catalog.serveProducts(asking, null, DAY, DAY).products().stream()
                    .filter(summary -> summary.inventoryId() == radios)
                    .findFirst()
                    .orElseThrow();
            assertEquals(
                    List.of(new RemoteSetTile(
                            radioSet.id(), "Funkpaket", "Zwei Geräte und ein Lader", "radio-set-photo", 1)),
                    tile.sets());

            var day = catalog.serveProductDays(asking, radios, YearMonth.from(DAY), null).days().stream()
                    .filter(entry -> entry.day().equals(DAY))
                    .findFirst()
                    .orElseThrow();
            var row = day.counts().stream()
                    .filter(count -> Objects.equals(count.setId(), radioSet.id()))
                    .findFirst()
                    .orElseThrow();
            assertEquals(1, row.free());
            assertEquals(1, row.offered());

            assertTrue(catalog.isPictureOffered(asking, "radio-set-photo"));
            assertFalse(catalog.isPictureOffered(asking, "case-set-photo"), "the case set is not offered");
            assertFalse(catalog.isPictureOffered(asking, "big-set-photo"), "the big set can never be whole");
            assertEquals(
                    List.of(radioSet.id()),
                    catalog
                            .serveProductBatch(asking, new RemoteProductQuery(List.of(radios), DAY, DAY))
                            .products()
                            .getFirst()
                            .sets()
                            .stream()
                            .map(RemoteSet::setId)
                            .toList(),
                    "the batch answers the same sets");
        } finally {
            sets.delete(radioSet.id());
            sets.delete(caseSet.id());
            sets.delete(bigSet.id());
        }
    }

    /**
     * A set takes from the same stock its kinds and pieces show: a piece blocked on the day takes the set
     * down with the kind's row, and a set of a single piece is free while that piece is. A set naming a
     * piece the partner is not offered is not there.
     */
    @Test
    void aSetCountsWithItsKindsAndPieces() {
        var sets = new InventorySetRepository();
        var radioSet = sets.create(
                radios,
                "Funkpaket",
                "",
                0,
                List.of(InventorySetPart.kind(handheld, 2), InventorySetPart.kind(charger, 1)));
        var gameSet = sets.create(games, "Spieleabend", "", 0, List.of(InventorySetPart.piece(catan)));
        var secretSet = sets.create(games, "Geheimabend", "", 1, List.of(InventorySetPart.piece(secret)));
        var block = lending.createBlock(
                lender.id(), new LoanService.BlockTarget(null, null, List.of(handheldOne), null), DAY, DAY, "Wartung");
        try {
            var product = catalog.serveProduct(asking, radios, DAY, DAY);
            assertEquals(1, kindOf(product.kinds(), handheld).free());
            assertEquals(0, product.sets().getFirst().free(), "one handheld is blocked, so no whole set");

            var games = catalog.serveProduct(asking, LendingCatalogServiceTest.games, DAY, DAY);
            assertEquals(
                    List.of(gameSet.id()),
                    games.sets().stream().map(RemoteSet::setId).toList());
            assertEquals(1, games.sets().getFirst().free());
            assertEquals(
                    List.of(new RemoteSetPart(null, catan, 1, "Siedler von Catan")),
                    games.sets().getFirst().parts());

            var catanBlock = lending.createBlock(
                    lender.id(), new LoanService.BlockTarget(null, null, List.of(catan), null), DAY, DAY, "Verliehen");
            try {
                assertEquals(
                        0,
                        catalog.serveProduct(asking, LendingCatalogServiceTest.games, DAY, DAY)
                                .sets()
                                .getFirst()
                                .free());
            } finally {
                lending.deleteBlock(catanBlock.id(), lender.id());
            }
        } finally {
            lending.deleteBlock(block.id(), lender.id());
            sets.delete(radioSet.id());
            sets.delete(gameSet.id());
            sets.delete(secretSet.id());
        }
    }

    /**
     * Several products asked at once come back each as its own page shows it, in the order asked, and
     * an inventory that is not offered or not known is left out rather than refused.
     */
    @Test
    void severalProductsAreAnsweredAtOnce() {
        var batch =
                catalog.serveProductBatch(asking, new RemoteProductQuery(List.of(games, hidden, radios, -1), DAY, DAY));

        assertEquals(
                List.of(games, radios),
                batch.products().stream().map(RemoteProduct::inventoryId).toList());
        assertEquals(
                catalog.serveProduct(asking, radios, DAY, DAY), batch.products().get(1));
    }

    /** A partner reads the lender's longest period on each product it is served and on the product page. */
    @Test
    void aProductCarriesTheLendersLongestPeriod() {
        var settings = new LendingSettingsRepository();
        settings.saveLongestDays(lender.id(), 9);
        try {
            assertEquals(9, catalog.serveProduct(asking, radios, DAY, DAY).longestDays());
            assertEquals(
                    9,
                    catalog.serveProductBatch(asking, new RemoteProductQuery(List.of(radios), DAY, DAY))
                            .products()
                            .getFirst()
                            .longestDays());
            assertEquals(
                    9,
                    catalog.findProduct(borrower.id(), lender.uid(), radios, null, null)
                            .longestDays());
        } finally {
            settings.saveLongestDays(lender.id(), LendingPeriods.DEFAULT_DAYS);
        }
    }

    /** A question without a list, or with holes in it, asks about what it names and nothing else. */
    @Test
    void aBatchWithoutIdsAsksAboutNothing() {
        assertTrue(catalog.serveProductBatch(asking, new RemoteProductQuery(null, null, null))
                .products()
                .isEmpty());
        var ids = new ArrayList<Integer>();
        ids.add(null);
        ids.add(games);
        assertEquals(
                List.of(games),
                catalog.serveProductBatch(asking, new RemoteProductQuery(ids, null, null)).products().stream()
                        .map(RemoteProduct::inventoryId)
                        .toList());
    }

    /** An inventory or a piece not offered to the partner is refused as not offered. */
    @Test
    void whatIsNotOfferedIsRefused() {
        var inventory = assertThrows(RefusalResponse.class, () -> catalog.serveProduct(asking, hidden, null, null));
        assertEquals(FederationRefusal.LENDING_PRODUCT_NOT_OFFERED, inventory.refusal());
        var piece = assertThrows(
                RefusalResponse.class, () -> catalog.serveProductDays(asking, games, YearMonth.from(DAY), secret));
        assertEquals(FederationRefusal.LENDING_PRODUCT_NOT_OFFERED, piece.refusal());
    }

    /**
     * The calendar counts each day of the month per kind, and a blocked day has nothing free. An
     * inventory of copies is one row, and single pieces are one row of how many of them are free.
     */
    @Test
    void theCalendarCountsEachDay() {
        var block = lending.createBlock(
                lender.id(), new LoanService.BlockTarget(radios, null, List.of(), null), DAY, DAY, "Übung");
        try {
            var days = catalog.serveProductDays(asking, radios, YearMonth.from(DAY), null)
                    .days();

            assertEquals(30, days.size());
            var blocked = days.stream()
                    .filter(day -> day.day().equals(DAY))
                    .findFirst()
                    .orElseThrow();
            assertTrue(blocked.blocked());
            assertTrue(blocked.counts().stream().allMatch(count -> count.free() == 0));
            var open = days.stream()
                    .filter(day -> day.day().equals(DAY.plusDays(1)))
                    .findFirst()
                    .orElseThrow();
            assertEquals(
                    2,
                    open.counts().stream()
                            .filter(c -> Integer.valueOf(handheld).equals(c.artId()))
                            .findFirst()
                            .orElseThrow()
                            .free());
        } finally {
            lending.deleteBlock(block.id(), lender.id());
        }
        var bankDay = catalog.serveProductDays(asking, benches, YearMonth.from(DAY), null)
                .days()
                .getFirst();
        assertEquals(1, bankDay.counts().size());
        assertEquals(3, bankDay.counts().getFirst().free());
        var gameDay = catalog.serveProductDays(asking, games, YearMonth.from(DAY), null)
                .days()
                .getFirst();
        assertEquals(1, gameDay.counts().getFirst().offered());
        var catanDay = catalog.serveProductDays(asking, games, YearMonth.from(DAY), catan)
                .days()
                .getFirst();
        assertEquals(1, catanDay.counts().getFirst().free());
    }

    /**
     * The photos the product page shows may be fetched: an offered piece's and a kind's with an offered
     * piece. A withheld piece's, a kind's whose pieces are all withheld and an unshared inventory's may not.
     */
    @Test
    void theProductPagePhotosAreOffered() {
        assertTrue(catalog.isPictureOffered(asking, "catan-photo"));
        assertTrue(catalog.isPictureOffered(asking, "fug-photo"));
        assertFalse(catalog.isPictureOffered(asking, "secret-photo"));
        assertFalse(catalog.isPictureOffered(asking, "case-photo"));
        assertFalse(catalog.isPictureOffered(asking, "hidden-photo"));
    }

    /**
     * Only what the product page draws is served: the own photo of a piece counted in a kind is not, nor
     * the photo of a kind in an inventory of copies, though both belong to gear on offer.
     */
    @Test
    void aPhotoTheProductPageDoesNotDrawIsNotServed() {
        inventoryRepo.setItemPictureKey(handheldOne, "handheld-own-photo");
        int copiesKind = artRepo.create(benches, "Bierbank", "", 0).id();
        artRepo.setPictureKey(copiesKind, "bench-kind-photo");
        try {
            assertFalse(catalog.isPictureOffered(asking, "handheld-own-photo"), "the piece is counted in its kind");
            assertFalse(catalog.isPictureOffered(asking, "bench-kind-photo"), "copies are drawn as the inventory");
        } finally {
            inventoryRepo.setItemPictureKey(handheldOne, null);
            artRepo.delete(copiesKind);
        }
    }

    /**
     * A claim that names a shared piece takes it out of the count even where the kind has more stock
     * than is shared, on the product page and in the calendar alike.
     */
    @Test
    void aNamedClaimTakesItsPieceOutWhereStockIsNotShared() {
        var block = lending.createBlock(
                lender.id(), new LoanService.BlockTarget(null, null, List.of(handheldOne), null), DAY, DAY, "Wartung");
        try {
            assertEquals(
                    1,
                    kindOf(catalog.serveProduct(asking, radios, DAY, DAY).kinds(), handheld)
                            .free());
            var day = catalog.serveProductDays(asking, radios, YearMonth.from(DAY), null).days().stream()
                    .filter(entry -> entry.day().equals(DAY))
                    .findFirst()
                    .orElseThrow();
            assertEquals(
                    1,
                    day.counts().stream()
                            .filter(count -> Integer.valueOf(handheld).equals(count.artId()))
                            .findFirst()
                            .orElseThrow()
                            .free());
        } finally {
            lending.deleteBlock(block.id(), lender.id());
        }
    }

    /**
     * An approved request for a count of a kind sets pieces aside for its days, and the product counts
     * them out of those days. It has its own inventory, because approving hands the pieces to the loan.
     */
    @Test
    void anApprovedRequestTakesItsPiecesOutOfTheWindow() {
        int tents = inventoryRepo
                .create(lender.id(), "Zelte", InventoryType.INTERNAL, false, false)
                .id();
        int dome = artRepo.create(tents, "Kuppelzelt", "", 0).id();
        var pieces = List.of(
                inventoryRepo.createItem(tents, "Z-1", "Zelt 1", null, null).id(),
                inventoryRepo.createItem(tents, "Z-2", "Zelt 2", null, null).id(),
                inventoryRepo.createItem(tents, "Z-3", "Zelt 3", null, null).id());
        artRepo.setArt(dome, pieces);
        shares.setInventoryShare(lender.id(), tents, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        LocalDate later = DAY.plusDays(5);
        var tooLong = assertThrows(
                RefusalResponse.class,
                () -> lendingFederated.createRequest(
                        borrower.id(),
                        lender.id(),
                        later,
                        later.plusDays(14),
                        borrowerMember,
                        null,
                        null,
                        "Zeltlager"));
        assertEquals(
                FederationRefusal.LENDING_PERIOD_TOO_LONG,
                tooLong.refusal(),
                "a lending station on this instance refuses before anything is written");
        var request = lendingFederated.createRequest(
                borrower.id(), lender.id(), later, later, borrowerMember, null, null, "Zeltlager");
        lending.addRequestItem(request.id(), tents, null, dome, 2, null);
        assertTrue(lending.approveRequest(request.id(), lender.id()));

        assertEquals(
                1,
                kindOf(catalog.serveProduct(asking, tents, later, later).kinds(), dome)
                        .free());
        var day = catalog.serveProductDays(asking, tents, YearMonth.from(later), null).days().stream()
                .filter(entry -> entry.day().equals(later))
                .findFirst()
                .orElseThrow();
        assertEquals(1, day.counts().getFirst().free());
    }

    /** A partner that shares nothing sees nothing and is refused every product. */
    @Test
    void aPartnerSharingNothingOffersNothing() {
        assertFalse(catalog.serveProducts(askingQuiet, null, null, null).offersAnything());
        var refused = assertThrows(RefusalResponse.class, () -> catalog.serveProduct(askingQuiet, radios, null, null));
        assertEquals(FederationRefusal.LENDING_PRODUCT_NOT_OFFERED, refused.refusal());
    }

    /** An unknown partner and days that run backwards are refused before anything is counted. */
    @Test
    void anUnknownPartnerAndBackwardDaysAreRefused() {
        var unknown = assertThrows(
                RefusalResponse.class, () -> catalog.findProduct(borrower.id(), UUID.randomUUID(), radios, null, null));
        assertEquals(FederationRefusal.LENDING_PARTNER_DOES_NOT_LEND, unknown.refusal());
        var backwards = assertThrows(
                RefusalResponse.class, () -> catalog.findProducts(borrower.id(), null, DAY, DAY.minusDays(1)));
        assertEquals(FederationRefusal.LENDING_WINDOW_BACKWARDS, backwards.refusal());
        assertThrows(RefusalResponse.class, () -> catalog.serveProducts(asking, null, DAY, DAY.minusDays(1)));
    }

    /** The borrowing station asks its partner and gets the partner's products with its name. */
    @Test
    void aPartnerOnThisInstanceIsAsked() {
        var list = catalog.findProducts(borrower.id(), null, null, null);

        assertNull(list.emptyReason());
        assertTrue(list.products().stream()
                .anyMatch(p -> p.product().inventoryId() == radios
                        && p.stationId().equals(lender.uid())
                        && p.stationName().equals(lender.name())));
        var detail = catalog.findProduct(borrower.id(), lender.uid(), games, null, null);
        assertEquals(
                List.of(catan),
                detail.product().pieces().stream().map(RemotePiece::itemId).toList());
        assertEquals(
                30,
                catalog.findProductDays(borrower.id(), lender.uid(), radios, "2030-06", null)
                        .days()
                        .size());
        var refused = assertThrows(
                RefusalResponse.class,
                () -> catalog.findProductDays(borrower.id(), lender.uid(), radios, "2030-13", null));
        assertEquals(FederationRefusal.LENDING_MONTH_NOT_A_MONTH, refused.refusal());
    }

    /** A partner's rank is held to what a search can produce, so no partner can push itself first. */
    @Test
    void aPartnersRankIsHeldToWhatASearchProduces() {
        assertEquals(LendingCatalog.MAX_RANK, LendingCatalog.trustedRank(1e9));
        assertEquals(0, LendingCatalog.trustedRank(Double.NaN));
        assertEquals(0, LendingCatalog.trustedRank(-5));
        assertEquals(1.2, LendingCatalog.trustedRank(1.2));
    }

    /** A description is shown on a tile without its Markdown and cut at a word. */
    @Test
    void aTeaserIsPlainAndShort() {
        assertEquals("", LendingCatalog.teaser(null));
        assertEquals("Mit Link", LendingCatalog.teaser("Mit [Link](https://example.org)"));
        String teaser = LendingCatalog.teaser("Wort ".repeat(100));
        assertTrue(teaser.length() <= LendingCatalog.TEASER_LENGTH + 1);
        assertTrue(teaser.endsWith("…"));
    }

    private static RemoteKind kindOf(List<RemoteKind> kinds, int artId) {
        return kinds.stream()
                .filter(kind -> Integer.valueOf(artId).equals(kind.artId()))
                .findFirst()
                .orElseThrow();
    }

    /**
     * Collecting for an appointment reads the catalog's rows per kind: a kind with what is free of it and
     * its own photo, the free single pieces of an inventory of different things in one row, and the
     * copies of an inventory of one thing in one row; a kind with nothing free is left out.
     */
    @Test
    void theKindOffersAreTheCatalogsRowsPerKind() {
        LocalDate day = DAY.plusYears(1);

        var answer = catalog.findKindOffers(borrower.id(), day, day);

        assertNull(answer.emptyReason());
        var fug = offer(answer, radios, handheld);
        assertEquals("FuG 8b", fug.artName());
        assertEquals(2, fug.availableCount(), "the piece held back is not counted");
        assertEquals("fug-photo", fug.pictureKey());
        assertFalse(fug.homogeneous());
        assertEquals(1, offer(answer, radios, charger).availableCount());
        assertTrue(
                answer.offers().stream().noneMatch(row -> row.inventoryId() == radios && row.artId() == null),
                "an inventory of different things with kinds only has no row without kind");
        var singles = offer(answer, games, null);
        assertEquals(1, singles.availableCount());
        assertFalse(singles.homogeneous());
        var copies = offer(answer, benches, null);
        assertEquals(3, copies.availableCount());
        assertTrue(copies.homogeneous());
    }

    /**
     * Collecting for an appointment also reads the partners' sets with a whole set free, each with its parts
     * and the product photo where it has none; a set with no whole set free is left out.
     */
    @Test
    void theKindOffersListTheSetsWithAWholeSetFree() {
        LocalDate day = DAY.plusYears(3);
        var sets = new InventorySetRepository();
        var gameSet = sets.create(games, "Spieleabend", "", 0, List.of(InventorySetPart.piece(catan)));
        var bigSet = sets.create(radios, "Großes Funkpaket", "", 1, List.of(InventorySetPart.kind(handheld, 9)));
        try {
            var answer = catalog.findKindOffers(borrower.id(), day, day);

            var offered = answer.sets().stream()
                    .filter(set -> lender.uid().equals(set.stationId()))
                    .toList();
            assertEquals(
                    List.of(gameSet.id()),
                    offered.stream().map(set -> set.setId()).toList());
            assertEquals(1, offered.getFirst().availableCount());
            assertEquals(
                    catalog.serveProduct(asking, games, day, day).pictureKey(),
                    offered.getFirst().pictureKey(),
                    "a set without a photo shows the product's");
            assertEquals(
                    List.of(new RemoteSetPart(null, catan, 1, "Siedler von Catan")),
                    offered.getFirst().parts());
        } finally {
            sets.delete(gameSet.id());
            sets.delete(bigSet.id());
        }
    }

    /** An empty answer says whether nothing is shared at all, or only nothing free on the days asked. */
    @Test
    void anEmptyKindAnswerTellsSharedFromFree() {
        LocalDate day = DAY.plusYears(2);
        assertEquals(
                EmptyReason.NOTHING_SHARED,
                catalog.findKindOffers(quiet.id(), day, day).emptyReason());

        var block = lending.createBlock(
                lender.id(), new LoanService.BlockTarget(null, null, List.of(), null), day, day, "Wache geschlossen");
        try {
            var blocked = catalog.findKindOffers(borrower.id(), day, day);
            assertTrue(blocked.offers().stream().noneMatch(row -> lender.uid().equals(row.stationId())));
        } finally {
            lending.deleteBlock(block.id(), lender.id());
        }
    }

    /** The products are ordered nearest first, with the distance where both stations give a location. */
    @Test
    void productsCarryTheirDistanceWhereBothStationsAreLocated() {
        LocalDate day = DAY.plusYears(1);
        assertTrue(catalog.findProducts(borrower.id(), null, day, day).products().stream()
                .allMatch(summary -> summary.distanceKm() == null));

        stationRepo.updateLocation(
                borrower.id(), null, null, null, null, new BigDecimal("52.520008"), new BigDecimal("13.404954"));
        stationRepo.updateLocation(
                lender.id(),
                "Hauptstraße 1",
                "12345",
                "Musterstadt",
                "DE",
                new BigDecimal("48.137154"),
                new BigDecimal("11.576124"));
        try {
            var located = catalog.findProducts(borrower.id(), null, day, day).products().stream()
                    .filter(summary -> lender.uid().equals(summary.stationId()))
                    .toList();
            assertFalse(located.isEmpty());
            assertTrue(
                    located.stream().allMatch(summary -> summary.distanceKm() != null && summary.distanceKm() > 400));
        } finally {
            stationRepo.updateLocation(borrower.id(), null, null, null, null, null, null);
            stationRepo.updateLocation(lender.id(), "Hauptstraße 1", "12345", "Musterstadt", "DE", null, null);
        }
    }

    /** A partner on another instance is asked over HTTP for its products, and for their kinds in one batch, with the days. */
    @Test
    void aPartnerElsewhereIsAskedForItsProductsWithTheDays() {
        var asker = stationRepo.create("Catalog Asker " + UUID.randomUUID());
        UUID elsewhere = UUID.randomUUID();
        var keyPair = federation.generateKeyPair();
        var row = federationRepo.createPartner(
                asker.id(),
                elsewhere,
                "catalog-elsewhere",
                federation.encodePublicKey(keyPair),
                "https://catalog-elsewhere.example.com");
        federationRepo.activatePartner(row.id(), federation.encodePublicKey(keyPair));
        federationRepo.upsertCapability(row.id(), CapabilityType.INVENTORY_LEND, Direction.IMPORT, true);
        FederationTestContracts.storeCurrentContractOnRemotePartners(federation, federationRepo, asker.id());
        LocalDate day = DAY.plusYears(1);
        String days = "?from=" + day + "&to=" + day;
        when(httpClient.canSign(asker.id())).thenReturn(true);
        when(httpClient.get(
                        eq("https://catalog-elsewhere.example.com"),
                        pathIs("/remote/lending/products" + days),
                        eq(elsewhere),
                        eq(asker.id()),
                        eq(RemoteProducts.class)))
                .thenReturn(new RemoteProducts(
                        List.of(new RemoteProductSummary(
                                77, "Zelte", "", null, null, null, 1, 0, 4, List.of(), 0, List.of(), List.of(), null)),
                        true));
        when(httpClient.post(
                        eq("https://catalog-elsewhere.example.com"),
                        pathIs("/remote/lending/products/batch"),
                        eq(new RemoteProductQuery(List.of(77), day, day)),
                        eq(elsewhere),
                        eq(asker.id()),
                        eq(RemoteProductBatch.class)))
                .thenReturn(new RemoteProductBatch(List.of(new RemoteProduct(
                        77,
                        "Zelte",
                        "",
                        null,
                        null,
                        null,
                        null,
                        List.of(new RemoteKind(null, "", "", null, null, null, 4)),
                        List.of(),
                        List.of()))));
        try {
            var products = catalog.findProducts(asker.id(), null, day, day);
            assertEquals(
                    List.of(77),
                    products.products().stream()
                            .map(summary -> summary.product().inventoryId())
                            .toList());

            var offers = catalog.findKindOffers(asker.id(), day, day).offers();
            assertEquals(1, offers.size());
            assertEquals(4, offers.getFirst().availableCount());
            assertTrue(offers.getFirst().homogeneous());
        } finally {
            federationRepo.deletePartner(row.id());
            stationRepo.delete(asker.id());
        }
    }

    private static LendingCatalogService.KindOffer offer(
            LendingCatalogService.KindOffers answer, int inventoryId, @Nullable Integer artId) {
        return answer.offers().stream()
                .filter(row -> row.inventoryId() == inventoryId && Objects.equals(row.artId(), artId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no row for " + inventoryId + "/" + artId));
    }

    /** A piece holding the given field values. */
    private static int pieceWith(
            int inventoryId, String id, String name, Map<String, ItemFieldValues.FieldValue> values) {
        return inventoryRepo
                .createItem(
                        inventoryId,
                        id,
                        name,
                        null,
                        new InventoryItemMetadata(new ItemFieldValues(new LinkedHashMap<>(values))))
                .id();
    }

    @Test
    void aPartnerSeesOnlyTheFieldsShownInLendingWrittenByTheLender() {
        int ladders = inventoryRepo
                .create(lender.id(), "Leitern", InventoryType.INTERNAL, false, false)
                .id();
        try {
            int plugIn = artRepo.create(ladders, "Steckleiter", "", 0).id();
            fieldDefinitionService.create(
                    ladders,
                    null,
                    null,
                    "color",
                    "Farbe",
                    FieldType.CHOICE,
                    false,
                    0,
                    new FieldConfig.EnumConfig(List.of(new FieldConfig.EnumConfig.EnumOption("red", "Rot"))),
                    true);
            fieldDefinitionService.create(
                    ladders,
                    plugIn,
                    null,
                    "length",
                    "Länge",
                    FieldType.NUMBER,
                    false,
                    1,
                    new FieldConfig.NumberConfig(null, null, new BigDecimal("0.1"), "m"),
                    true);
            fieldDefinitionService.create(ladders, "note", "Notiz", FieldType.TEXT, false, 2, null);
            int longOne = pieceWith(
                    ladders,
                    "L-1",
                    "Leiter 1",
                    Map.of(
                            "length", new ItemFieldValues.ItemNumberValue(new BigDecimal("2.2")),
                            "color", new ItemFieldValues.ItemEnumValue("red"),
                            "note", new ItemFieldValues.ItemTextValue("innen")));
            int shortOne = pieceWith(
                    ladders,
                    "L-2",
                    "Leiter 2",
                    Map.of("length", new ItemFieldValues.ItemNumberValue(new BigDecimal("2"))));
            int shortTwo = pieceWith(
                    ladders,
                    "L-3",
                    "Leiter 3",
                    Map.of("length", new ItemFieldValues.ItemNumberValue(new BigDecimal("2.0"))));
            artRepo.setArt(plugIn, List.of(longOne, shortOne, shortTwo));
            int alike = artRepo.create(ladders, "Klappleiter", "", 1).id();
            artRepo.setArt(
                    alike,
                    List.of(
                            pieceWith(ladders, "K-1", "Klappleiter 1", Map.of()),
                            pieceWith(ladders, "K-2", "Klappleiter 2", Map.of())));
            pieceWith(
                    ladders,
                    "H-1",
                    "Hocker",
                    Map.of(
                            "color", new ItemFieldValues.ItemEnumValue("red"),
                            "note", new ItemFieldValues.ItemTextValue("wackelt")));
            shares.setInventoryShare(lender.id(), ladders, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

            var product = catalog.findProduct(borrower.id(), lender.uid(), ladders, null, null)
                    .product();

            var kind = kindOf(product.kinds(), plugIn);
            assertEquals(
                    List.of(
                            new RemoteFieldValue("Farbe", List.of("Rot"), false),
                            new RemoteFieldValue("Länge", List.of("2 m", "2,2 m"), false)),
                    kind.sharedFields());
            assertEquals(
                    List.of(new RemoteFieldValue("Farbe", List.of("Rot"), false)),
                    product.pieces().getFirst().sharedFields(),
                    "a single piece carries its own shared values and never the internal note");
            assertEquals(
                    List.of(longOne, shortOne, shortTwo),
                    kind.listedPieces().stream().map(RemotePiece::itemId).toList(),
                    "pieces of a kind that differ in a shared value are listed one by one");
            assertEquals(
                    List.of(new RemoteFieldValue("Länge", List.of("2 m"), false)),
                    kind.listedPieces().get(1).sharedFields());
            assertTrue(product.piece(shortOne).isPresent(), "a listed piece of a kind is found like a single piece");
            assertTrue(
                    kindOf(product.kinds(), alike).listedPieces().isEmpty(),
                    "pieces of a kind that hold the same shared values are only counted");
        } finally {
            inventoryRepo.delete(ladders);
        }
    }
}
