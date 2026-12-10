/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.LendingCart;
import dev.chojo.ember.feature.federation.entity.LendingCartLine;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKind;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.lending.entity.CartOwner;
import dev.chojo.ember.feature.lending.service.LendingCartService.CartLineCheck;
import dev.chojo.ember.feature.lending.service.LendingCartService.CartLineState;
import dev.chojo.ember.feature.lending.service.LendingCartService.NewCartLine;
import dev.chojo.ember.feature.station.repository.StationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A member's own list takes gear of their station only, and never more of a thing than one request may ask. */
class MemberCartServiceTest {
    private static final int STATION = 3;
    private static final UUID OWN = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID PARTNER = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final CartOwner MINE = CartOwner.member(STATION, 11);
    private static final LocalDate DAY = LocalDate.of(2030, 6, 12);

    private LendingCartService carts;
    private OwnCatalogService catalog;
    private MemberCartService service;

    @BeforeEach
    void setUp() {
        carts = mock(LendingCartService.class);
        catalog = mock(OwnCatalogService.class);
        var stations = mock(StationRepository.class);
        when(stations.requireUid(STATION)).thenReturn(OWN);
        when(carts.lines(MINE)).thenReturn(List.of());
        service = new MemberCartService(carts, catalog, stations);
    }

    private static LendingCartLine line(
            int id, UUID lender, int inventoryId, Integer artId, Integer itemId, int quantity) {
        return new LendingCartLine(id, lender, inventoryId, artId, itemId, quantity, "Bänke", "Bank", null, null);
    }

    private static NewCartLine count(UUID lender, int quantity) {
        return new NewCartLine(lender, 7, 3, null, quantity, "Bänke", "Bank", null, null);
    }

    @Test
    void aMemberBorrowsFromTheirOwnStationOnly() {
        var refused = assertThrows(RefusalResponse.class, () -> service.add(MINE, count(PARTNER, 1)));

        assertEquals(FederationRefusal.LENDING_OWN_STATION_ONLY, refused.refusal());
        verify(carts, never()).put(any(), any());
    }

    @Test
    void whatIsAlreadyInTheListCountsTowardsTheMostPerRequest() {
        when(catalog.maxPerRequest(STATION, 7, 3, null)).thenReturn(4);
        when(carts.lines(MINE)).thenReturn(List.of(line(1, OWN, 7, 3, null, 3)));

        service.add(MINE, count(OWN, 1));
        verify(carts).put(MINE, count(OWN, 1));

        var refused = assertThrows(RefusalResponse.class, () -> service.add(MINE, count(OWN, 2)));
        assertEquals(FederationRefusal.LENDING_OVER_MAXIMUM_PER_REQUEST, refused.refusal());
        assertEquals(
                FederationRefusal.LENDING_CART_LINE_INVALID,
                assertThrows(RefusalResponse.class, () -> service.add(MINE, count(OWN, 0)))
                        .refusal());
    }

    @Test
    void aChangedCountStaysWithinTheMostPerRequest() {
        when(catalog.maxPerRequest(STATION, 7, 3, null)).thenReturn(4);
        when(carts.lines(MINE)).thenReturn(List.of(line(1, OWN, 7, 3, null, 3)));

        service.setQuantity(MINE, 1, 4);
        verify(carts).setQuantity(MINE, 1, 4);

        assertEquals(
                FederationRefusal.LENDING_OVER_MAXIMUM_PER_REQUEST,
                assertThrows(RefusalResponse.class, () -> service.setQuantity(MINE, 1, 5))
                        .refusal());
        assertEquals(
                FederationRefusal.LENDING_CART_LINE_NOT_HERE,
                assertThrows(RefusalResponse.class, () -> service.setQuantity(MINE, 9, 1))
                        .refusal());
    }

    @Test
    void theListIsCheckedAgainstTheMembersCatalog() {
        var lines =
                List.of(line(1, OWN, 7, 3, null, 3), line(2, OWN, 8, null, 14, 1), line(3, PARTNER, 9, null, null, 1));
        when(carts.lines(MINE)).thenReturn(lines);
        when(carts.cart(MINE)).thenReturn(new LendingCart(STATION, DAY, null, "", ""));
        var benches = new RemoteProduct(
                7,
                "Bänke",
                "",
                null,
                null,
                null,
                null,
                List.of(new RemoteKind(3, "Bank", "", null, null, null, 2)),
                List.of(),
                List.of());
        when(catalog.productsOf(STATION, List.of(7, 8, 9), DAY, null)).thenReturn(Map.of(7, benches));

        assertEquals(
                List.of(
                        new CartLineCheck(1, 2, CartLineState.SHORT),
                        new CartLineCheck(2, 0, CartLineState.GONE),
                        new CartLineCheck(3, 0, CartLineState.GONE)),
                service.check(MINE));
    }

    @Test
    void anEmptyListAsksNothing() {
        assertEquals(List.of(), service.check(MINE));
        verify(catalog, never()).productsOf(any(Integer.class), any(), any(), any());
    }
}
