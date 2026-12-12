/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.federation.entity.LendingCart;
import dev.chojo.ember.feature.federation.entity.LendingCartLine;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProductDays;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductDetail;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.ProductList;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.CartOwner;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.ListPrices;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.service.GuestCatalogService;
import dev.chojo.ember.feature.lending.service.LendingCartService;
import dev.chojo.ember.feature.lending.service.LendingCartService.NewCartLine;
import dev.chojo.ember.feature.lending.service.MemberCartService;
import dev.chojo.ember.feature.lending.service.MemberLoanService;
import dev.chojo.ember.feature.lending.service.OwnCatalogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The station's own catalog and a member's own list as the browser reaches them: only whoever may borrow from the
 * station, and every list call reaches the list of the member signed in.
 */
class OwnLendingRoutesTest {
    private GuestCatalogService guestCatalog;
    private static final int STATION = 3;
    private static final UUID OWN = UUID.fromString("00000000-0000-0000-0000-000000000003");

    private OwnCatalogService catalog;
    private MemberCartService carts;
    private MemberLoanService loans;
    private RouteHarness harness;
    private CartOwner mine;

    @BeforeEach
    void setUp() {
        catalog = mock(OwnCatalogService.class);
        carts = mock(MemberCartService.class);
        loans = mock(MemberLoanService.class);
        when(loans.today(anyInt())).thenReturn(LocalDate.of(2030, 6, 1));
        guestCatalog = mock(GuestCatalogService.class);
        when(guestCatalog.products(anyInt(), any(), any(), any())).thenReturn(new ProductList(List.of(), null));
        when(catalog.products(anyInt(), any(), any(), any())).thenReturn(new ProductList(List.of(), null));
        when(catalog.product(anyInt(), anyInt(), any(), any()))
                .thenReturn(new ProductDetail(
                        OWN,
                        "FF Nord",
                        null,
                        new RemoteProduct(7, "Bänke", "", null, null, null, null, List.of(), List.of(), List.of()),
                        List.of(),
                        null));
        when(catalog.days(anyInt(), anyInt(), any(), any())).thenReturn(new RemoteProductDays(List.of()));
        when(catalog.documents(anyInt(), anyInt())).thenReturn(List.of());
        when(carts.cart(any())).thenReturn(LendingCart.empty(STATION));
        when(carts.lines(any())).thenReturn(List.of());
        when(carts.check(any())).thenReturn(List.of());
        when(loans.listPrices(anyInt(), anyList(), any(), any())).thenReturn(ListPrices.none());
        harness = RouteHarness.serving(
                new OwnLendingRoutes(catalog, guestCatalog),
                new OwnLendingCartRoutes(carts, mock(LendingCartService.class), loans));
        mine = CartOwner.member(STATION, TestSessions.MEMBER_ID);
    }

    private int call(String method, String path, String body, StationPermission... permissions) {
        var session = harness.as(TestSessions.member(STATION, permissions));
        return harness.request(client -> switch (method) {
                    case "GET" -> client.get(PREFIX + path, session);
                    case "PUT" -> client.put(PREFIX + path, body, session);
                    case "DELETE" -> client.delete(PREFIX + path, null, session);
                    default -> client.post(PREFIX + path, body, session);
                })
                .code();
    }

    @Test
    void borrowingFromTheStationNeedsItsOwnRight() {
        for (String path : List.of(
                "/lending/own/products",
                "/lending/own/products/7",
                "/lending/own/products/7/days?month=2030-06",
                "/lending/own/cart",
                "/lending/own/cart/check")) {
            assertEquals(403, call("GET", path, null), path);
            assertEquals(403, call("GET", path, null, StationPermission.INVENTORY_LENDING_REQUEST), path);
            assertEquals(200, call("GET", path, null, StationPermission.INVENTORY_LENDING_MEMBER), path);
        }
    }

    /** The public level is read by lending managers only, to lend to a guest, and never by a plain member. */
    @Test
    void thePublicLevelIsTheLendingManagersOnly() {
        String path = "/lending/own/products?audience=PUBLIC";
        assertEquals(403, call("GET", path, null, StationPermission.INVENTORY_LENDING_MEMBER));
        verify(guestCatalog, never()).products(anyInt(), any(), any(), any());
        assertEquals(
                200,
                call(
                        "GET",
                        path,
                        null,
                        StationPermission.INVENTORY_LENDING_MEMBER,
                        StationPermission.INVENTORY_LENDING_MANAGER));
        verify(guestCatalog).products(STATION, null, null, null);
        verify(catalog, never()).products(anyInt(), any(), any(), any());
    }

    @Test
    void theListCarriesTheMembersPricesAndTheEstimate() {
        var line = new LendingCartLine(5, OWN, 7, 3, null, 2, "Bänke", "Bank", null, null);
        var days = new LendingCart(STATION, LocalDate.of(2030, 6, 12), null, "", "");
        when(carts.cart(mine)).thenReturn(days);
        when(carts.lines(mine)).thenReturn(List.of(line));
        when(loans.listPrices(STATION, List.of(line), days.dateFrom(), null))
                .thenReturn(new ListPrices(Map.of(5, LinePrice.of(PriceUnit.PER_DAY, 250, "Kaution")), 500, 14));

        var view = RouteHarness.json(harness.request(client -> client.get(
                PREFIX + "/lending/own/cart",
                harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_LENDING_MEMBER)))));

        assertEquals(500, view.get("estimateCents").asInt());
        var priced = view.get("lines").get(0);
        assertEquals(250, priced.get("price").get("dayCents").asInt());
        assertEquals("Kaution", priced.get("price").get("note").asString());
        assertEquals(250, priced.get("cover").get("cents").asInt());
        assertEquals(
                "PER_DAY", priced.get("cover").get("parts").get(0).get("unit").asString());
    }

    /** A list without a first day shows its prices but no cover, since there are no days to cover. */
    @Test
    void aListWithoutDaysShowsNoCover() {
        var line = new LendingCartLine(5, OWN, 7, 3, null, 2, "Bänke", "Bank", null, null);
        when(carts.cart(mine)).thenReturn(new LendingCart(STATION, null, null, "", ""));
        when(carts.lines(mine)).thenReturn(List.of(line));
        when(loans.listPrices(STATION, List.of(line), null, null))
                .thenReturn(new ListPrices(Map.of(5, LinePrice.of(PriceUnit.PER_DAY, 250, null)), null, 14));

        var view = RouteHarness.json(harness.request(client -> client.get(
                PREFIX + "/lending/own/cart",
                harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_LENDING_MEMBER)))));

        var priced = view.get("lines").get(0);
        assertEquals(250, priced.get("price").get("dayCents").asInt());
        assertTrue(priced.get("cover").isNull());
    }

    @Test
    void theCatalogIsAskedWithTheDaysAndTheSearch() {
        assertEquals(
                200,
                call(
                        "GET",
                        "/lending/own/products?q=bank&from=2030-06-12&to=2030-06-14",
                        null,
                        StationPermission.INVENTORY_LENDING_MEMBER));
        verify(catalog).products(STATION, "bank", LocalDate.of(2030, 6, 12), LocalDate.of(2030, 6, 14));

        assertEquals(
                200,
                call(
                        "GET",
                        "/lending/own/products/7/days?month=2030-06&itemId=14",
                        null,
                        StationPermission.INVENTORY_LENDING_MEMBER));
        verify(catalog).days(STATION, 7, "2030-06", 14);
    }

    @Test
    void everyListCallReachesTheListOfTheMemberSignedIn() {
        String line = """
                {"lendingStationUid":"%s","inventoryId":7,"artId":3,"itemId":null,"quantity":2,
                 "inventoryName":"Bänke","lineName":"Bank","pictureKey":null}""".formatted(OWN);
        assertEquals(201, call("POST", "/lending/own/cart/lines", line, StationPermission.INVENTORY_LENDING_MEMBER));
        verify(carts).add(mine, new NewCartLine(OWN, 7, 3, null, 2, "Bänke", "Bank", null, null));

        assertEquals(
                200,
                call(
                        "PUT",
                        "/lending/own/cart/lines/5",
                        "{\"quantity\":3}",
                        StationPermission.INVENTORY_LENDING_MEMBER));
        verify(carts).setQuantity(mine, 5, 3);
        assertEquals(
                200, call("DELETE", "/lending/own/cart/lines/5", null, StationPermission.INVENTORY_LENDING_MEMBER));
        verify(carts).remove(mine, 5);

        when(loans.checkout(any(), any()))
                .thenReturn(new LendingRequest(
                        9,
                        null,
                        OWN,
                        LendingStatus.REQUESTED,
                        LocalDate.of(2030, 6, 12),
                        LocalDate.of(2030, 6, 12),
                        TestSessions.MEMBER_ID,
                        Instant.EPOCH,
                        Instant.EPOCH,
                        null,
                        null,
                        "",
                        UUID.randomUUID(),
                        BorrowerKind.MEMBER,
                        TestSessions.MEMBER_ID,
                        null,
                        "Mara Nager",
                        null));
        assertEquals(201, call("POST", "/lending/own/cart/checkout", "{}", StationPermission.INVENTORY_LENDING_MEMBER));
        verify(loans).checkout(mine, "Mara Nager");

        String details = """
                {"dateFrom":"2030-06-12","dateTo":null,"occasion":"Zeltlager","note":""}""";
        assertEquals(200, call("PUT", "/lending/own/cart", details, StationPermission.INVENTORY_LENDING_MEMBER));
        verify(carts).setDetails(mine, LocalDate.of(2030, 6, 12), null, "Zeltlager", "");
    }
}
