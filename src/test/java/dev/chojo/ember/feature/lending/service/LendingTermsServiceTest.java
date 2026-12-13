/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.ShareLevel;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.lending.repository.LendingTermsRepository;
import dev.chojo.ember.feature.lending.service.LendingTermsService.BulkTermsChange;
import dev.chojo.ember.feature.lending.service.LendingTermsService.EstimateLine;
import dev.chojo.ember.feature.lending.service.LendingTermsService.TermsChange;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Prices and limits per level, resolved like share rules and summed into a non-binding estimate. */
class LendingTermsServiceTest extends RepositoryTestBase {

    private static LendingTermsService service;
    private static Station owner;
    private static Station stranger;
    private static int inventoryId;
    private static int artId;
    private static int itemId;
    private static int otherItemId;
    private static int foreignInventoryId;

    @BeforeAll
    static void setup() {
        var federation = TestFederationServices.of(new FederationRepository(), stationRepo);
        var shares = new InventoryShareService(
                new InventoryShareRepository(), federation, inventoryRepo, artRepo, new ShareGroupTargets());
        service = new LendingTermsService(new LendingTermsRepository(), shares);
        owner = stationRepo.create("TermsOwner");
        stranger = stationRepo.create("TermsStranger");
        inventoryId = inventoryRepo
                .create(owner.id(), "TermsBenches", InventoryType.INTERNAL, false)
                .id();
        artId = artRepo.create(inventoryId, "Bierbank", "", 0).id();
        itemId = inventoryRepo
                .createItem(inventoryId, "TRM-1", "Bank 1", null, null)
                .id();
        otherItemId = inventoryRepo
                .createItem(inventoryId, "TRM-2", "Bank 2", null, null)
                .id();
        artRepo.setArt(artId, List.of(itemId, otherItemId));
        foreignInventoryId = inventoryRepo
                .create(stranger.id(), "TermsForeign", InventoryType.INTERNAL, false)
                .id();
    }

    @AfterEach
    void clear() {
        for (var audience : List.of(LendingAudience.MEMBERS, LendingAudience.PUBLIC)) {
            service.remove(owner.id(), audience, ShareLevel.INVENTORY, inventoryId);
            service.remove(owner.id(), audience, ShareLevel.ART, artId);
            service.remove(owner.id(), audience, ShareLevel.ITEM, itemId);
            service.remove(owner.id(), audience, ShareLevel.ITEM, otherItemId);
        }
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(owner.id());
        stationRepo.delete(stranger.id());
    }

    private static void refused(FederationRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    private static TermsChange price(int cents, PriceUnit unit) {
        var price = LinePrice.of(unit, cents, null);
        return new TermsChange(
                price.dayCents(),
                price.weekendCents(),
                price.weekCents(),
                price.rentalCents(),
                null,
                null,
                null,
                null,
                null);
    }

    @Test
    void thePieceWinsOverItsKindAndTheKindOverItsInventory() {
        service.set(
                owner.id(), LendingAudience.PUBLIC, ShareLevel.INVENTORY, inventoryId, price(500, PriceUnit.PER_DAY));
        service.set(owner.id(), LendingAudience.PUBLIC, ShareLevel.ART, artId, price(300, PriceUnit.PER_DAY));
        service.set(owner.id(), LendingAudience.PUBLIC, ShareLevel.ITEM, itemId, price(100, PriceUnit.PER_RENTAL));

        var terms = service.termsFor(owner.id(), LendingAudience.PUBLIC);

        assertEquals(
                LinePrice.of(PriceUnit.PER_RENTAL, 100, null),
                terms.of(inventoryId, artId, itemId).orElseThrow().price());
        assertEquals(
                LinePrice.of(PriceUnit.PER_DAY, 300, null),
                terms.of(inventoryId, artId, otherItemId).orElseThrow().price());
        assertEquals(
                LinePrice.of(PriceUnit.PER_DAY, 500, null),
                terms.of(inventoryId, null, null).orElseThrow().price());
    }

    @Test
    void membersAndThePublicPayIndependently() {
        service.set(owner.id(), LendingAudience.PUBLIC, ShareLevel.ART, artId, price(5000, PriceUnit.PER_RENTAL));
        service.set(owner.id(), LendingAudience.MEMBERS, ShareLevel.ART, artId, price(1000, PriceUnit.PER_RENTAL));

        assertEquals(
                5000,
                service.termsFor(owner.id(), LendingAudience.PUBLIC)
                        .of(inventoryId, artId, itemId)
                        .orElseThrow()
                        .price()
                        .rentalCents());
        assertEquals(
                1000,
                service.termsFor(owner.id(), LendingAudience.MEMBERS)
                        .of(inventoryId, artId, itemId)
                        .orElseThrow()
                        .price()
                        .rentalCents());
    }

    @Test
    void writingAgainReplacesTheRow() {
        service.set(owner.id(), LendingAudience.MEMBERS, ShareLevel.ITEM, itemId, price(200, PriceUnit.PER_DAY));
        service.set(
                owner.id(),
                LendingAudience.MEMBERS,
                ShareLevel.ITEM,
                itemId,
                new TermsChange(null, null, null, null, "  Pfand 50 EUR bar  ", 2, null, 3, null));

        var rows = service.list(owner.id(), LendingAudience.MEMBERS);
        assertEquals(1, rows.size());
        assertEquals(
                new LinePrice(null, null, null, null, "Pfand 50 EUR bar"),
                rows.getFirst().price());
        assertEquals(2, rows.getFirst().maxPerRequest());
        assertEquals(3, rows.getFirst().position());
    }

    @Test
    void partnersBorrowWithoutTerms() {
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.set(
                        owner.id(), LendingAudience.PARTNERS, ShareLevel.ITEM, itemId, price(1, PriceUnit.PER_DAY)));
        assertEquals(FederationRefusal.LENDING_TERMS_NOT_FOR_PARTNERS, refused.refusal());
        assertThrows(RefusalResponse.class, () -> service.list(owner.id(), LendingAudience.PARTNERS));
    }

    /**
     * Every unit of length keeps its own price, so one row offers a day, a weekend and a week at once. A flat price
     * for the whole loan stands on its own: with a price by length beside it nothing is saved.
     */
    @Test
    void aRowKeepsAPricePerUnitOrAFlatPriceButNotBoth() {
        service.set(
                owner.id(),
                LendingAudience.PUBLIC,
                ShareLevel.ITEM,
                itemId,
                new TermsChange(300, 700, 1500, null, "Kaution", null, null, null, null));

        assertEquals(
                new LinePrice(300, 700, 1500, null, "Kaution"),
                service.list(owner.id(), LendingAudience.PUBLIC).getFirst().price());
        refused(
                FederationRefusal.LENDING_TERMS_PRICE_MIXED,
                () -> service.set(
                        owner.id(),
                        LendingAudience.PUBLIC,
                        ShareLevel.ITEM,
                        itemId,
                        new TermsChange(300, null, null, 4000, null, null, null, null, null)));
        assertEquals(
                new LinePrice(300, 700, 1500, null, "Kaution"),
                service.list(owner.id(), LendingAudience.PUBLIC).getFirst().price());
    }

    /**
     * A row keeps the deposit one piece asks, whatever it is priced by; a bulk price leaves it alone, a bulk deposit
     * changes it and leaves the price alone, and a deposit below zero is refused.
     */
    @Test
    void aRowKeepsItsDepositPerPiece() {
        service.set(
                owner.id(),
                LendingAudience.PUBLIC,
                ShareLevel.ITEM,
                itemId,
                new TermsChange(null, null, null, 4000, null, null, null, null, 2500));
        service.applyAll(
                owner.id(),
                LendingAudience.PUBLIC,
                List.of(new BulkTermsChange(
                        ShareLevel.ITEM, itemId, null, null, null, 5000, null, null, null, false, null)));

        var row = service.list(owner.id(), LendingAudience.PUBLIC).getFirst();
        assertEquals(2500, row.depositCents());
        assertEquals(5000, row.price().rentalCents());

        service.applyAll(
                owner.id(),
                LendingAudience.PUBLIC,
                List.of(new BulkTermsChange(
                        ShareLevel.ITEM, itemId, null, null, null, null, null, null, null, false, 3000)));
        var changed = service.list(owner.id(), LendingAudience.PUBLIC).getFirst();
        assertEquals(3000, changed.depositCents());
        assertEquals(5000, changed.price().rentalCents());
        refused(
                FederationRefusal.LENDING_TERMS_OUT_OF_RANGE,
                () -> service.set(
                        owner.id(),
                        LendingAudience.PUBLIC,
                        ShareLevel.ITEM,
                        itemId,
                        new TermsChange(null, null, null, null, null, null, null, null, -1)));
    }

    @Test
    void valuesOutOfRangeAreRefused() {
        var negative = assertThrows(
                RefusalResponse.class,
                () -> service.set(
                        owner.id(), LendingAudience.PUBLIC, ShareLevel.ITEM, itemId, price(-1, PriceUnit.PER_DAY)));
        assertEquals(FederationRefusal.LENDING_TERMS_OUT_OF_RANGE, negative.refusal());
        var negativeWeek = assertThrows(
                RefusalResponse.class,
                () -> service.set(
                        owner.id(), LendingAudience.PUBLIC, ShareLevel.ITEM, itemId, price(-1, PriceUnit.PER_WEEK)));
        assertEquals(FederationRefusal.LENDING_TERMS_OUT_OF_RANGE, negativeWeek.refusal());
        var zero = assertThrows(
                RefusalResponse.class,
                () -> service.set(
                        owner.id(),
                        LendingAudience.PUBLIC,
                        ShareLevel.ITEM,
                        itemId,
                        new TermsChange(null, null, null, null, null, 0, null, null, null)));
        assertEquals(FederationRefusal.LENDING_TERMS_OUT_OF_RANGE, zero.refusal());
        for (int longest : new int[] {0, 366}) {
            var period = assertThrows(
                    RefusalResponse.class,
                    () -> service.set(
                            owner.id(),
                            LendingAudience.PUBLIC,
                            ShareLevel.ITEM,
                            itemId,
                            new TermsChange(null, null, null, null, null, null, longest, null, null)));
            assertEquals(FederationRefusal.LENDING_TERMS_OUT_OF_RANGE, period.refusal(), "longest " + longest);
        }
    }

    @Test
    void anotherStationsGearIsRefused() {
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.set(
                        owner.id(),
                        LendingAudience.PUBLIC,
                        ShareLevel.INVENTORY,
                        foreignInventoryId,
                        price(1, PriceUnit.PER_DAY)));
        assertEquals(FederationRefusal.SHARE_INVENTORY_NOT_HERE, refused.refusal());
    }

    @Test
    void aBulkChangeSetsAndRemovesRows() {
        service.set(owner.id(), LendingAudience.PUBLIC, ShareLevel.ITEM, itemId, price(100, PriceUnit.PER_DAY));
        service.applyAll(
                owner.id(),
                LendingAudience.PUBLIC,
                List.of(
                        new BulkTermsChange(ShareLevel.ART, artId, null, 700, null, null, null, 10, null, false, null),
                        new BulkTermsChange(
                                ShareLevel.ITEM, itemId, null, null, null, null, null, null, null, true, null)));

        var rows = service.list(owner.id(), LendingAudience.PUBLIC);
        assertEquals(1, rows.size());
        assertEquals(artId, rows.getFirst().artId());
        assertEquals(10, rows.getFirst().maxPerRequest());
    }

    @Test
    void aBulkChangeIsAllOrNothing() {
        assertThrows(
                RefusalResponse.class,
                () -> service.applyAll(
                        owner.id(),
                        LendingAudience.PUBLIC,
                        List.of(
                                new BulkTermsChange(
                                        ShareLevel.ART, artId, null, 700, null, null, null, null, null, false, null),
                                new BulkTermsChange(
                                        ShareLevel.ITEM,
                                        itemId,
                                        -1,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        false,
                                        null))));
        assertTrue(service.list(owner.id(), LendingAudience.PUBLIC).isEmpty());
    }

    /**
     * The estimate prices every line by its cheapest cover: a flat price once, a day price for every day, and a weekend
     * price alone for every weekend touched.
     */
    @Test
    void theEstimateCountsEachUnit() {
        service.set(owner.id(), LendingAudience.PUBLIC, ShareLevel.ITEM, itemId, price(1000, PriceUnit.PER_RENTAL));
        service.set(owner.id(), LendingAudience.PUBLIC, ShareLevel.ITEM, otherItemId, price(200, PriceUnit.PER_DAY));
        service.set(
                owner.id(),
                LendingAudience.PUBLIC,
                ShareLevel.INVENTORY,
                inventoryId,
                price(50, PriceUnit.PER_WEEKEND));
        var terms = service.termsFor(owner.id(), LendingAudience.PUBLIC);
        LocalDate friday = LocalDate.of(2030, 6, 14);
        LocalDate nextMonday = LocalDate.of(2030, 6, 24);

        long estimate = LendingTermsService.estimate(
                terms,
                List.of(
                        new EstimateLine(inventoryId, artId, itemId, 1),
                        new EstimateLine(inventoryId, artId, otherItemId, 2),
                        new EstimateLine(inventoryId, null, null, 3)),
                friday,
                nextMonday);

        assertEquals(1000 + 200 * 11 * 2 + 50 * 2 * 3, estimate);
    }

    /** A price per week is stored and charged like the other units. */
    @Test
    void aPricePerWeekIsKeptAndEstimated() {
        service.set(owner.id(), LendingAudience.PUBLIC, ShareLevel.ITEM, itemId, price(500, PriceUnit.PER_WEEK));
        var terms = service.termsFor(owner.id(), LendingAudience.PUBLIC);
        LocalDate monday = LocalDate.of(2030, 6, 10);

        long estimate = LendingTermsService.estimate(
                terms, List.of(new EstimateLine(inventoryId, artId, itemId, 4)), monday, monday.plusDays(9));

        assertEquals(500 * 2 * 4, estimate);
        assertEquals(
                500,
                service.list(owner.id(), LendingAudience.PUBLIC).stream()
                        .filter(row -> row.itemId() != null && row.itemId() == itemId)
                        .findFirst()
                        .orElseThrow()
                        .price()
                        .weekCents());
        service.remove(owner.id(), LendingAudience.PUBLIC, ShareLevel.ITEM, itemId);
    }

    @Test
    void aBulkPriceKeepsTheNoteTheMaximumTheLongestPeriodAndThePosition() {
        service.set(
                owner.id(),
                LendingAudience.MEMBERS,
                ShareLevel.ITEM,
                itemId,
                new TermsChange(100, null, null, null, "Pfand", 4, 30, 7, null));

        service.applyAll(
                owner.id(),
                LendingAudience.MEMBERS,
                List.of(new BulkTermsChange(
                        ShareLevel.ITEM, itemId, null, null, 250, null, null, null, null, false, null)));

        var row = service.list(owner.id(), LendingAudience.MEMBERS).getFirst();
        assertEquals(new LinePrice(100, null, 250, null, "Pfand"), row.price());
        assertEquals(4, row.maxPerRequest());
        assertEquals(30, row.longestDays());
        assertEquals(7, row.position());
    }

    /** A bulk flat price takes the place of the prices by length a row had, and a bulk price by length of a flat one. */
    @Test
    void aBulkPriceOfTheOtherKindReplacesTheRowsPrices() {
        service.set(
                owner.id(),
                LendingAudience.MEMBERS,
                ShareLevel.ITEM,
                itemId,
                new TermsChange(100, null, null, null, null, null, null, null, null));

        service.applyAll(
                owner.id(),
                LendingAudience.MEMBERS,
                List.of(new BulkTermsChange(
                        ShareLevel.ITEM, itemId, null, null, null, 250, null, null, null, false, null)));
        assertEquals(
                new LinePrice(null, null, null, 250, null),
                service.list(owner.id(), LendingAudience.MEMBERS).getFirst().price());

        service.applyAll(
                owner.id(),
                LendingAudience.MEMBERS,
                List.of(new BulkTermsChange(
                        ShareLevel.ITEM, itemId, null, 700, null, null, null, null, null, false, null)));
        assertEquals(
                new LinePrice(null, 700, null, null, null),
                service.list(owner.id(), LendingAudience.MEMBERS).getFirst().price());
    }

    @Test
    void writingWithoutAPositionKeepsIt() {
        service.set(
                owner.id(),
                LendingAudience.PUBLIC,
                ShareLevel.ART,
                artId,
                new TermsChange(100, null, null, null, null, null, null, 5, null));
        service.set(owner.id(), LendingAudience.PUBLIC, ShareLevel.ART, artId, price(200, PriceUnit.PER_DAY));

        assertEquals(
                5, service.list(owner.id(), LendingAudience.PUBLIC).getFirst().position());
    }

    @Test
    void termsHoldingNothingRemoveTheRow() {
        service.set(
                owner.id(), LendingAudience.PUBLIC, ShareLevel.INVENTORY, inventoryId, price(500, PriceUnit.PER_DAY));
        service.set(owner.id(), LendingAudience.PUBLIC, ShareLevel.ITEM, itemId, price(100, PriceUnit.PER_DAY));

        var removed = service.set(
                owner.id(),
                LendingAudience.PUBLIC,
                ShareLevel.ITEM,
                itemId,
                new TermsChange(null, null, null, null, " ", null, null, null, null));

        assertEquals(null, removed);
        assertEquals(
                500,
                service.termsFor(owner.id(), LendingAudience.PUBLIC)
                        .of(inventoryId, artId, itemId)
                        .orElseThrow()
                        .price()
                        .dayCents());
    }

    @Test
    void aBulkChangeAddsOnePriceAndSkipsChangesHoldingNothing() {
        service.set(owner.id(), LendingAudience.PUBLIC, ShareLevel.ITEM, itemId, price(300, PriceUnit.PER_DAY));

        service.applyAll(
                owner.id(),
                LendingAudience.PUBLIC,
                List.of(
                        new BulkTermsChange(
                                ShareLevel.ITEM, itemId, null, 800, null, null, null, null, null, false, null),
                        new BulkTermsChange(
                                ShareLevel.ART, artId, null, null, null, null, null, null, null, false, null)));

        var rows = service.list(owner.id(), LendingAudience.PUBLIC);
        assertEquals(1, rows.size());
        assertEquals(new LinePrice(300, 800, null, null, null), rows.getFirst().price());
    }
}
