/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.feature.federation.entity.InventoryShare;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.entity.InventorySet;
import dev.chojo.ember.feature.inventory.entity.InventorySetPart;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemPresentation;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.SharePolicy;
import dev.chojo.ember.feature.lending.service.LendingOfferService.OfferShare;
import dev.chojo.ember.feature.lending.service.LendingOfferService.OfferSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The offer catalog reads each level's own rule, lists pieces only of an inventory of different
 * things, leaves out what the station may not lend, and reads what one partner sees through the
 * partner's policy.
 */
class LendingOfferServiceTest {
    private static final int STATION = 3;
    private static final int PARTNER = 9;

    private InventoryRepository inventories;
    private InventoryArtRepository arts;
    private InventoryShareService shares;
    private LoanService lending;
    private LendingOfferService service;
    private InventorySetRepository sets;

    private static Inventory inventory(int id, String name, boolean homogeneous) {
        return new Inventory(
                id, STATION, name, InventoryType.INTERNAL, false, homogeneous, false, null, null, null, "");
    }

    private static InventoryArt art(int id, int inventoryId, String name) {
        return new InventoryArt(id, inventoryId, name, "", 0, name, null, null, null, "Text " + name);
    }

    private static InventoryItem piece(int id, int inventoryId, Integer artId, String name) {
        var piece = mock(InventoryItem.class);
        when(piece.id()).thenReturn(id);
        when(piece.inventoryId()).thenReturn(inventoryId);
        when(piece.artId()).thenReturn(artId);
        when(piece.name()).thenReturn(name);
        return piece;
    }

    @BeforeEach
    void setUp() {
        inventories = mock(InventoryRepository.class);
        arts = mock(InventoryArtRepository.class);
        shares = mock(InventoryShareService.class);
        lending = mock(LoanService.class);
        sets = mock(InventorySetRepository.class);
        service = new LendingOfferService(inventories, arts, shares, lending, sets);

        var radio = piece(11, 1, 101, "FuG 1");
        var charger = piece(12, 1, 102, "Lader");
        var borrowed = piece(13, 1, 101, "Leihgerät");
        var catan = piece(21, 2, null, "Catan");
        var chess = piece(22, 2, null, "Schach");
        when(lending.lendableBy(STATION)).thenReturn(item -> item.id() != 13);
        when(inventories.findByStation(STATION))
                .thenReturn(
                        List.of(inventory(1, "Funk", true), inventory(2, "Spiele", false), inventory(3, "Leer", true)));
        when(inventories.findStockByStation(STATION))
                .thenReturn(Map.of(1, List.of(radio, charger, borrowed), 2, List.of(catan, chess)));
        when(inventories.findItemPresentationsByStation(STATION))
                .thenReturn(Map.of(21, new ItemPresentation(21, "Rohstoffe", "box")));
        when(arts.findByStation(STATION))
                .thenReturn(List.of(art(101, 1, "Funkgerät"), art(102, 1, "Ladegerät"), art(103, 1, "Leer")));
        when(shares.findShares(STATION, LendingAudience.PARTNERS))
                .thenReturn(List.of(
                        new InventoryShare(
                                1,
                                STATION,
                                1,
                                null,
                                null,
                                ShareScope.ALL_PARTNERS,
                                ShareGrant.GRANT,
                                LendingAudience.PARTNERS),
                        new InventoryShare(
                                2,
                                STATION,
                                null,
                                102,
                                null,
                                ShareScope.ALL_PARTNERS,
                                ShareGrant.WITHHOLD,
                                LendingAudience.PARTNERS),
                        new InventoryShare(
                                3,
                                STATION,
                                null,
                                null,
                                22,
                                ShareScope.SPECIFIC,
                                ShareGrant.GRANT,
                                LendingAudience.PARTNERS)));
        when(shares.findTargetsByStation(STATION)).thenReturn(Map.of(3, List.of(PARTNER)));
        when(shares.policyForPartnership(STATION, PARTNER))
                .thenReturn(new SharePolicy(true, Map.of(1, true), Map.of(102, false), Map.of(22, true)));
    }

    /** Each level shows its own rule, and only lendable pieces and kinds with pieces count. */
    @Test
    void eachLevelShowsItsOwnRule() {
        var catalog = service.offer(STATION, null);

        assertEquals(
                List.of("Funk", "Spiele"), catalog.stream().map(p -> p.name()).toList());
        var radios = catalog.getFirst();
        assertEquals(2, radios.pieceCount());
        assertEquals(new OfferShare(ShareGrant.GRANT, ShareScope.ALL_PARTNERS, List.of(), List.of()), radios.share());
        assertEquals(
                List.of("Funkgerät", "Ladegerät"),
                radios.kinds().stream().map(k -> k.name()).toList());
        assertNull(radios.kinds().getFirst().share());
        assertEquals(ShareGrant.WITHHOLD, radios.kinds().get(1).share().grant());
        assertTrue(radios.pieces().isEmpty());
        assertNull(radios.visible());

        var games = catalog.get(1);
        assertEquals(
                List.of("Catan", "Schach"),
                games.pieces().stream().map(p -> p.name()).toList());
        assertEquals("box", games.pieces().getFirst().pictureKey());
        assertEquals(List.of(PARTNER), games.pieces().get(1).share().partnerIds());
    }

    /** A damaged piece is not offered: it counts neither for its product nor for its kind until it is repaired. */
    @Test
    void aDamagedPieceIsNotOffered() {
        var radio = piece(11, 1, 101, "FuG 1");
        var damaged = piece(14, 1, 101, "FuG 2");
        when(damaged.damaged()).thenReturn(true);
        var charger = piece(12, 1, 102, "Lader");
        when(inventories.findStockByStation(STATION)).thenReturn(Map.of(1, List.of(radio, damaged, charger)));

        var radios = service.offer(STATION, null).getFirst();

        assertEquals(2, radios.pieceCount());
        assertEquals(1, radios.kinds().getFirst().pieceCount(), "only the whole radio counts for its kind");
    }

    /** Read through a partner, every level shows whether that partner sees it. */
    @Test
    void aPartnerSeesWhatItsPolicyAllows() {
        var catalog = service.offer(STATION, PARTNER);

        var radios = catalog.getFirst();
        assertEquals(Boolean.TRUE, radios.visible());
        assertEquals(
                List.of(true, false),
                radios.kinds().stream().map(k -> k.visible()).toList());
        var games = catalog.get(1);
        assertEquals(Boolean.TRUE, games.visible());
        assertEquals(
                List.of(false, true),
                games.pieces().stream().map(p -> p.visible()).toList());
    }

    /**
     * A product lists its sets, each offered where every kind has at least as many offered pieces as one
     * set takes: a set of a withheld kind or of more pieces than are offered is listed, but not offered.
     */
    @Test
    void aSetIsOfferedWhereItsPartsAreOfferedWhole() {
        when(sets.findByStation(STATION))
                .thenReturn(List.of(
                        new InventorySet(1, 1, "Funkpaket", "", null, 0, List.of(InventorySetPart.kind(101, 1))),
                        new InventorySet(2, 1, "Laderpaket", "", null, 1, List.of(InventorySetPart.kind(102, 1))),
                        new InventorySet(3, 1, "Großes Paket", "", null, 2, List.of(InventorySetPart.kind(101, 2)))));

        var radios = service.offer(STATION, null).getFirst();

        assertEquals(
                List.of(1, 2, 3), radios.sets().stream().map(set -> set.setId()).toList());
        assertEquals(
                List.of(true, false, false),
                radios.sets().stream().map(set -> set.offered()).toList());
        assertNull(radios.sets().getFirst().visible(), "nothing is read through a partner");
    }

    /**
     * A set of single pieces is offered where its pieces are, and the partner read through sees it whole
     * only where that partner is offered each of them. A set that holds nothing is never offered.
     */
    @Test
    void aSetOfSinglePiecesFollowsItsPieces() {
        when(sets.findByStation(STATION))
                .thenReturn(List.of(
                        new InventorySet(4, 2, "Schachpaket", "", null, 0, List.of(InventorySetPart.piece(22))),
                        new InventorySet(5, 2, "Catanpaket", "", null, 1, List.of(InventorySetPart.piece(21))),
                        new InventorySet(6, 2, "Leer", "", null, 2, List.of())));

        var games = service.offer(STATION, PARTNER).get(1);

        assertEquals(
                List.of(true, false, false),
                games.sets().stream().map(set -> set.offered()).toList());
        assertEquals(
                List.of(true, false, false),
                games.sets().stream().map(set -> set.visible()).toList());
    }

    /** Parts granted to different partners do not make a set offered whole, though each part is offered. */
    @Test
    void partsForDifferentPartnersAreNotASetOffered() {
        int other = PARTNER + 1;
        when(shares.findShares(STATION, LendingAudience.PARTNERS))
                .thenReturn(List.of(
                        new InventoryShare(
                                5,
                                STATION,
                                null,
                                101,
                                null,
                                ShareScope.SPECIFIC,
                                ShareGrant.GRANT,
                                LendingAudience.PARTNERS),
                        new InventoryShare(
                                6,
                                STATION,
                                null,
                                102,
                                null,
                                ShareScope.SPECIFIC,
                                ShareGrant.GRANT,
                                LendingAudience.PARTNERS)));
        when(shares.findTargetsByStation(STATION)).thenReturn(Map.of(5, List.of(PARTNER), 6, List.of(other)));
        when(sets.findByStation(STATION))
                .thenReturn(List.of(
                        new InventorySet(
                                1,
                                1,
                                "Funk mit Lader",
                                "",
                                null,
                                0,
                                List.of(InventorySetPart.kind(101, 1), InventorySetPart.kind(102, 1))),
                        new InventorySet(2, 1, "Funk", "", null, 1, List.of(InventorySetPart.kind(101, 1)))));

        var radios = service.offer(STATION, null).getFirst();

        assertEquals(
                List.of(false, true),
                radios.sets().stream().map(set -> set.offered()).toList());
    }

    /** The overview's figures count offered products and the products without a text or a photo. */
    @Test
    void theSummaryCountsWhatTheOfferPageFilters() {
        assertEquals(new OfferSummary(2, 2, 2), service.summary(STATION));

        when(shares.findShares(STATION, LendingAudience.PARTNERS))
                .thenReturn(List.of(
                        new InventoryShare(
                                1,
                                STATION,
                                1,
                                null,
                                null,
                                ShareScope.ALL_PARTNERS,
                                ShareGrant.GRANT,
                                LendingAudience.PARTNERS),
                        new InventoryShare(
                                2,
                                STATION,
                                null,
                                101,
                                null,
                                ShareScope.ALL_PARTNERS,
                                ShareGrant.WITHHOLD,
                                LendingAudience.PARTNERS),
                        new InventoryShare(
                                4,
                                STATION,
                                null,
                                102,
                                null,
                                ShareScope.ALL_PARTNERS,
                                ShareGrant.WITHHOLD,
                                LendingAudience.PARTNERS)));
        assertEquals(new OfferSummary(0, 2, 2), service.summary(STATION));
    }

    /**
     * A product counts as offered where some piece's narrowest rule offers it: a kind without a rule
     * follows the product, a withheld kind takes its pieces out, and a piece rule counts in an
     * inventory of copies as well.
     */
    @Test
    void aProductIsOfferedByTheNarrowestRuleOfSomePiece() {
        var catalog = service.offer(STATION, null);
        assertTrue(catalog.getFirst().offered());
        assertTrue(catalog.get(1).offered());

        when(shares.findShares(STATION, LendingAudience.PARTNERS))
                .thenReturn(List.of(
                        new InventoryShare(
                                1,
                                STATION,
                                1,
                                null,
                                null,
                                ShareScope.ALL_PARTNERS,
                                ShareGrant.GRANT,
                                LendingAudience.PARTNERS),
                        new InventoryShare(
                                2,
                                STATION,
                                null,
                                101,
                                null,
                                ShareScope.ALL_PARTNERS,
                                ShareGrant.WITHHOLD,
                                LendingAudience.PARTNERS),
                        new InventoryShare(
                                4,
                                STATION,
                                null,
                                102,
                                null,
                                ShareScope.ALL_PARTNERS,
                                ShareGrant.WITHHOLD,
                                LendingAudience.PARTNERS)));
        assertEquals(false, service.offer(STATION, null).getFirst().offered());

        when(inventories.findByStation(STATION)).thenReturn(List.of(inventory(1, "Funk", true)));
        when(shares.findShares(STATION, LendingAudience.PARTNERS))
                .thenReturn(List.of(new InventoryShare(
                        5,
                        STATION,
                        null,
                        null,
                        11,
                        ShareScope.ALL_PARTNERS,
                        ShareGrant.GRANT,
                        LendingAudience.PARTNERS)));
        var copies = service.offer(STATION, null).getFirst();
        assertTrue(copies.offered());
        assertTrue(copies.pieces().isEmpty());
    }

    /**
     * The public offer shows the public's rules only, reads no partner targets, and read as the public shows what
     * the public sees; the partner offer stays as it was.
     */
    @Test
    void thePublicOfferShowsThePublicsRulesOnly() {
        when(shares.findShares(STATION, LendingAudience.PUBLIC))
                .thenReturn(List.of(new InventoryShare(
                        9, STATION, 2, null, null, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, LendingAudience.PUBLIC)));

        var asManager = service.offer(STATION, LendingAudience.PUBLIC, null, false);
        assertNull(asManager.getFirst().share(), "the partner rule of the radios is no rule of the public");
        assertEquals(ShareGrant.GRANT, asManager.get(1).share().grant());
        assertNull(asManager.get(1).visible());

        var asThePublic = service.offer(STATION, LendingAudience.PUBLIC, null, true);
        assertEquals(Boolean.FALSE, asThePublic.getFirst().visible());
        assertEquals(Boolean.TRUE, asThePublic.get(1).visible());
        verify(shares, never()).findTargetsByStation(STATION);

        var partners = service.offer(STATION, null);
        assertEquals(ShareGrant.GRANT, partners.getFirst().share().grant());
        assertNull(partners.get(1).share());
    }
}
