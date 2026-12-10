/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.entity.LendingCart;
import dev.chojo.ember.feature.federation.entity.LendingCartLine;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKind;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemotePiece;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteSet;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteSetPart;
import dev.chojo.ember.feature.federation.service.FederatedLendingService;
import dev.chojo.ember.feature.federation.service.FederationFanout;
import dev.chojo.ember.feature.federation.service.LendingCatalogService;
import dev.chojo.ember.feature.lending.entity.CartOwner;
import dev.chojo.ember.feature.lending.repository.LendingCartRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository.OfferedLine;
import dev.chojo.ember.feature.lending.service.LendingCartService.CartLineCheck;
import dev.chojo.ember.feature.lending.service.LendingCartService.CartLineState;
import dev.chojo.ember.feature.lending.service.LendingCartService.NewCartLine;
import dev.chojo.ember.feature.lending.service.LoanService.RequestLine;
import dev.chojo.ember.feature.station.repository.StationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The cart's rules over its repository and the partners: what it accepts, how a line is found free,
 * how sending splits by station and keeps what failed, and what borrowing again leaves out.
 */
class LendingCartServiceTest {
    private static final int STATION = 3;
    private static final int MEMBER = 11;
    private static final CartOwner CART = CartOwner.station(STATION);
    private static final UUID OWN = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID NORTH = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID SOUTH = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
    private static final UUID WEST = UUID.randomUUID();
    private static final UUID FAR = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.of(2030, 6, 12);

    private LendingCartRepository carts;
    private LendingRepository requests;
    private LoanService lending;
    private FederatedLendingService federated;
    private LendingCatalogService catalog;
    private LendingCartService service;

    @BeforeEach
    void setUp() {
        carts = mock(LendingCartRepository.class);
        requests = mock(LendingRepository.class);
        lending = mock(LoanService.class);
        federated = mock(FederatedLendingService.class);
        catalog = mock(LendingCatalogService.class);
        var stations = mock(StationRepository.class);
        when(stations.requireUid(STATION)).thenReturn(OWN);
        for (UUID lender : List.of(NORTH, SOUTH)) {
            var partner = mock(FederationPartner.class);
            when(partner.partnerStationId()).thenReturn(lender);
            when(federated.lendingPartnerOf(STATION, lender)).thenReturn(partner);
        }
        when(carts.claimSending(CART)).thenReturn(true);
        when(lending.stationName(any(), anyInt()))
                .thenAnswer(call -> call.getArgument(0).equals(NORTH) ? "Nord" : "Süd");
        service = new LendingCartService(
                carts,
                requests,
                lending,
                federated,
                catalog,
                stations,
                new FederationFanout(Runnable::run, Duration.ofSeconds(5)));
    }

    private static RemoteProduct product(int inventoryId, List<RemoteKind> kinds, List<RemotePiece> pieces) {
        return new RemoteProduct(inventoryId, "Funk", "", "inv-photo", null, null, null, kinds, pieces, List.of());
    }

    private static RemoteKind kind(Integer artId, int free) {
        return new RemoteKind(artId, artId == null ? "" : "FuG " + artId, "", null, null, null, free);
    }

    private static LendingCartLine line(
            int id, UUID station, int inventoryId, Integer artId, Integer itemId, int quantity) {
        return new LendingCartLine(id, station, inventoryId, artId, itemId, quantity, "Funk", "", null, null);
    }

    private final Map<UUID, List<RemoteProduct>> offered = new HashMap<>();

    private void offers(UUID station, RemoteProduct product) {
        offered.computeIfAbsent(station, uid -> new ArrayList<>()).add(product);
        when(catalog.findProductsOf(eq(STATION), eq(station), anyList(), any(), any()))
                .thenAnswer(call -> {
                    List<Integer> asked = call.getArgument(2);
                    return offered.get(station).stream()
                            .filter(offer -> asked.contains(offer.inventoryId()))
                            .toList();
                });
    }

    /** A line counts at least one, never a kind and a piece at once, and a piece always once. */
    @Test
    void aLineCountsSomethingAndAPieceOnce() {
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.add(STATION, new NewCartLine(NORTH, 7, null, null, 0, "", "", null, null)));
        assertEquals(FederationRefusal.LENDING_CART_LINE_INVALID, refused.refusal());
        assertThrows(
                RefusalResponse.class,
                () -> service.add(STATION, new NewCartLine(NORTH, 7, 3, 14, 1, "", "", null, null)));

        assertEquals(
                FederationRefusal.LENDING_CART_LINE_INVALID,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.add(STATION, new NewCartLine(NORTH, 7, 3, null, 1, "", "", null, 4)))
                        .refusal());
        assertEquals(
                FederationRefusal.LENDING_CART_LINE_INVALID,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.add(STATION, new NewCartLine(NORTH, 7, null, 14, 1, "", "", null, 4)))
                        .refusal());
        service.add(STATION, new NewCartLine(NORTH, 7, null, null, 2, "Funk", "Funkpaket", null, 4));
        verify(carts).addLine(CART, NORTH, 7, null, null, 4, 2, "Funk", "Funkpaket", null);

        service.add(STATION, new NewCartLine(NORTH, 9, null, 14, 4, " Spiele ", "Catan", null, null));
        verify(carts).addLine(CART, NORTH, 9, null, 14, null, 1, "Spiele", "Catan", null);
    }

    /** Gear goes in the cart only from a station this one lends with. */
    @Test
    void onlyAPartnerThatLendsFillsTheCart() {
        when(federated.lendingPartnerOf(STATION, SOUTH)).thenReturn(null);

        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.add(STATION, new NewCartLine(SOUTH, 7, null, null, 1, "", "", null, null)));
        assertEquals(FederationRefusal.LENDING_PARTNER_DOES_NOT_LEND, refused.refusal());
    }

    /** A piece listed under its kind is checked like a single piece. */
    @Test
    void aPieceListedUnderItsKindIsFreeOrNot() {
        var ladders = new RemoteKind(
                3,
                "Steckleiter",
                "",
                null,
                null,
                null,
                1,
                List.of(),
                List.of(
                        new RemotePiece(21, "Leiter 1", "", null, true, List.of()),
                        new RemotePiece(22, "Leiter 2", "", null, false, List.of())));
        var product = product(7, List.of(ladders), List.of());

        assertEquals(
                CartLineState.FREE,
                LendingCartService.checkLine(line(1, NORTH, 7, null, 21, 1), product)
                        .state());
        assertEquals(
                CartLineState.SHORT,
                LendingCartService.checkLine(line(2, NORTH, 7, null, 22, 1), product)
                        .state());
        assertEquals(
                CartLineState.GONE,
                LendingCartService.checkLine(line(3, NORTH, 7, null, 23, 1), product)
                        .state());
    }

    /** A count of a kind takes only what the pieces of the kind chosen one by one in the cart leave. */
    @Test
    void aCountOfAKindLeavesItsChosenPiecesOut() {
        var ladders = new RemoteKind(
                3,
                "Steckleiter",
                "",
                null,
                null,
                null,
                2,
                List.of(),
                List.of(
                        new RemotePiece(21, "Leiter 1", "", null, true, List.of()),
                        new RemotePiece(22, "Leiter 2", "", null, true, List.of())));
        var product = product(7, List.of(ladders), List.of());
        var count = line(1, NORTH, 7, 3, null, 2);
        var chosen = line(2, NORTH, 7, null, 21, 1);
        var elsewhere = line(3, NORTH, 8, null, 22, 1);

        var check = LendingCartService.checkLine(count, product, List.of(count, chosen, elsewhere));

        assertEquals(CartLineState.SHORT, check.state());
        assertEquals(1, check.free());
        assertEquals(
                CartLineState.FREE,
                LendingCartService.checkLine(count, product, List.of(count)).state());
    }

    /** A count is free in full, short, or gone with its kind; a piece is free or not. */
    @Test
    void aLineIsFreeShortOrGone() {
        var product =
                product(7, List.of(kind(null, 1), kind(3, 2)), List.of(new RemotePiece(14, "Catan", "", null, false)));

        assertEquals(
                CartLineState.FREE,
                LendingCartService.checkLine(line(1, NORTH, 7, 3, null, 2), product)
                        .state());
        var short_ = LendingCartService.checkLine(line(2, NORTH, 7, 3, null, 3), product);
        assertEquals(CartLineState.SHORT, short_.state());
        assertEquals(2, short_.free());
        assertEquals(
                CartLineState.FREE,
                LendingCartService.checkLine(line(3, NORTH, 7, null, null, 1), product)
                        .state());
        assertEquals(
                CartLineState.GONE,
                LendingCartService.checkLine(line(4, NORTH, 7, 5, null, 1), product)
                        .state());
        assertEquals(
                CartLineState.SHORT,
                LendingCartService.checkLine(line(5, NORTH, 7, null, 14, 1), product)
                        .state());
        assertEquals(
                CartLineState.GONE,
                LendingCartService.checkLine(line(6, NORTH, 7, 3, null, 1), null)
                        .state());
    }

    /**
     * The check asks each station once about all its products with the cart's days, and a product left
     * out of the answer is gone.
     */
    @Test
    void theCheckAsksEachStationOnce() {
        when(carts.find(CART)).thenReturn(Optional.of(new LendingCart(STATION, DAY, null, "", "")));
        when(carts.lines(CART))
                .thenReturn(List.of(
                        line(1, NORTH, 7, 3, null, 1),
                        line(2, NORTH, 7, null, null, 1),
                        line(3, SOUTH, 8, null, null, 1)));
        offers(NORTH, product(7, List.of(kind(null, 1), kind(3, 1)), List.of()));

        var checks = service.check(STATION);

        assertEquals(
                List.of(CartLineState.FREE, CartLineState.FREE, CartLineState.GONE),
                checks.stream().map(c -> c.state()).toList());
        verify(catalog).findProductsOf(STATION, NORTH, List.of(7), DAY, null);
        verify(catalog).findProductsOf(STATION, SOUTH, List.of(8), DAY, null);
    }

    /**
     * Sending a set line turns it into its parts merged with the kind line of the same kind, and with no
     * note the first message names the set alone. A set the lending station no longer lists holds the
     * whole list back.
     */
    @Test
    void sendingASetSendsItsPartsAndNamesIt() {
        when(carts.find(CART)).thenReturn(Optional.of(new LendingCart(STATION, DAY, null, "Fest", "")));
        when(carts.lines(CART)).thenReturn(List.of(setLine(1, 7, 4, 2), line(2, NORTH, 7, 3, null, 1)));
        var set = new RemoteSet(4, "Funkpaket", "", null, 2, List.of(new RemoteSetPart(3, null, 2, "FuG 3")));
        offers(
                NORTH,
                new RemoteProduct(7, "Funk", "", null, null, null, null, List.of(kind(3, 9)), List.of(), List.of(set)));
        var request = new LendingRequest(
                41,
                OWN,
                NORTH,
                LendingStatus.REQUESTED,
                DAY,
                DAY,
                MEMBER,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "Fest",
                UUID.randomUUID());
        when(federated.createRequest(eq(STATION), eq(NORTH), any(), any(), anyInt(), any(), any(), anyString(), any()))
                .thenReturn(request);

        service.checkout(STATION, MEMBER, "Nora");

        verify(federated)
                .createRequest(
                        eq(STATION),
                        eq(NORTH),
                        eq(DAY),
                        eq(DAY),
                        eq(MEMBER),
                        isNull(),
                        isNull(),
                        eq("Fest"),
                        eq(List.of(new RequestLine(7, null, 3, 5, null))));
        verify(lending).sendMessage(41, STATION, MEMBER, "Nora", "2x Funkpaket");

        when(carts.lines(CART)).thenReturn(List.of(setLine(1, 7, 99, 1)));
        assertEquals(
                FederationRefusal.LENDING_CART_NOT_FREE,
                assertThrows(RefusalResponse.class, () -> service.checkout(STATION, MEMBER, "Nora"))
                        .refusal());
    }

    /** Sending opens one request per station with the note as first message and keeps what failed. */
    @Test
    void sendingSplitsByStationAndKeepsWhatFailed() {
        when(carts.find(CART)).thenReturn(Optional.of(new LendingCart(STATION, DAY, null, "Fest", "Freitag abholen")));
        when(carts.lines(CART)).thenReturn(List.of(line(1, NORTH, 7, 3, null, 1), line(2, SOUTH, 8, null, null, 1)));
        offers(NORTH, product(7, List.of(kind(3, 1)), List.of()));
        offers(SOUTH, product(8, List.of(kind(null, 1)), List.of()));
        var request = new LendingRequest(
                41,
                OWN,
                NORTH,
                LendingStatus.REQUESTED,
                DAY,
                DAY,
                MEMBER,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "Fest",
                UUID.randomUUID());
        when(federated.createRequest(
                        eq(STATION), eq(NORTH), eq(DAY), eq(DAY), eq(MEMBER), isNull(), isNull(), eq("Fest"), any()))
                .thenReturn(request);
        when(federated.createRequest(eq(STATION), eq(SOUTH), any(), any(), anyInt(), any(), any(), anyString(), any()))
                .thenThrow(new IllegalStateException("unreachable"));

        var result = service.checkout(STATION, MEMBER, "Nora");

        assertEquals(List.of(request), result.sent());
        assertEquals(List.of("Süd"), result.failed());
        verify(lending).sendMessage(41, STATION, MEMBER, "Nora", "Freitag abholen");
        verify(carts).removeLines(CART, List.of(1));
        verify(carts, never()).removeLines(CART, List.of(2));
        verify(carts).clearIfEmpty(CART);
        verify(carts).releaseSending(CART);
        verify(federated)
                .createRequest(
                        eq(STATION),
                        eq(NORTH),
                        eq(DAY),
                        eq(DAY),
                        eq(MEMBER),
                        isNull(),
                        isNull(),
                        eq("Fest"),
                        eq(List.of(new RequestLine(7, null, 3, 1, null))));
    }

    /** A request once opened leaves the cart even where its note did not follow, and is named. */
    @Test
    void aSentRequestLeavesTheCartWithoutItsNote() {
        when(carts.find(CART)).thenReturn(Optional.of(new LendingCart(STATION, DAY, null, "", "Freitag")));
        when(carts.lines(CART)).thenReturn(List.of(line(1, NORTH, 9, null, 14, 1)));
        offers(NORTH, product(9, List.of(), List.of(new RemotePiece(14, "Catan", "", null, true))));
        var request = new LendingRequest(
                41,
                OWN,
                NORTH,
                LendingStatus.REQUESTED,
                DAY,
                DAY,
                MEMBER,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "",
                UUID.randomUUID());
        when(federated.createRequest(
                        anyInt(), any(UUID.class), any(), any(), anyInt(), any(), any(), anyString(), any()))
                .thenReturn(request);
        when(lending.sendMessage(anyInt(), anyInt(), anyInt(), anyString(), anyString()))
                .thenThrow(new IllegalStateException("database gone"));

        var result = service.checkout(STATION, MEMBER, "Nora");

        assertEquals(List.of(request), result.sent());
        assertEquals(List.of("Nord"), result.notesMissing());
        verify(carts).removeLines(CART, List.of(1));
        verify(federated)
                .createRequest(
                        anyInt(),
                        any(UUID.class),
                        any(),
                        any(),
                        anyInt(),
                        any(),
                        any(),
                        anyString(),
                        eq(List.of(new RequestLine(9, 14, null, 1, null))));
    }

    /** The lines are read once the cart is claimed, so a sending never works from an older list. */
    @Test
    void theLinesAreReadOnceClaimed() {
        when(carts.find(CART)).thenReturn(Optional.of(new LendingCart(STATION, DAY, null, "", "")));
        when(carts.lines(CART)).thenReturn(List.of());

        assertEquals(
                FederationRefusal.LENDING_CART_EMPTY,
                assertThrows(RefusalResponse.class, () -> service.checkout(STATION, MEMBER, "Nora"))
                        .refusal());
        var order = inOrder(carts);
        order.verify(carts).claimSending(CART);
        order.verify(carts).lines(CART);
        order.verify(carts).releaseSending(CART);
    }

    /** A cart already being sent is not sent a second time. */
    @Test
    void aCartIsSentOnceAtATime() {
        when(carts.lines(CART)).thenReturn(List.of(line(1, NORTH, 7, 3, null, 1)));
        when(carts.claimSending(CART)).thenReturn(false);

        assertEquals(
                FederationRefusal.LENDING_CART_BEING_SENT,
                assertThrows(RefusalResponse.class, () -> service.checkout(STATION, MEMBER, "Nora"))
                        .refusal());
        verify(federated, never())
                .createRequest(anyInt(), any(UUID.class), any(), any(), anyInt(), any(), any(), anyString(), any());
    }

    /** A station that cannot be reached is asked once, and a station that stopped lending is gone. */
    @Test
    void anUnreachableStationIsAskedOnce() {
        when(carts.find(CART)).thenReturn(Optional.of(new LendingCart(STATION, null, null, "", "")));
        when(carts.lines(CART))
                .thenReturn(List.of(
                        line(1, NORTH, 7, null, null, 1),
                        line(2, NORTH, 8, null, null, 1),
                        line(3, SOUTH, 9, null, null, 1)));
        when(catalog.findProductsOf(eq(STATION), eq(NORTH), anyList(), any(), any()))
                .thenThrow(new IllegalStateException("no answer"));
        when(federated.lendingPartnerOf(STATION, SOUTH)).thenReturn(null);

        var states = service.check(STATION).stream().map(CartLineCheck::state).toList();

        assertEquals(List.of(CartLineState.UNREACHABLE, CartLineState.UNREACHABLE, CartLineState.GONE), states);
        verify(catalog).findProductsOf(STATION, NORTH, List.of(7, 8), null, null);
    }

    /**
     * A station that stopped lending marks all its lines gone, another refusal leaves them unknown, and a
     * product left out of an answer is gone while the rest of that answer counts.
     */
    @Test
    void aRefusalOrAPartialAnswerMarksTheLines() {
        UUID east = UUID.randomUUID();
        when(carts.find(CART)).thenReturn(Optional.of(new LendingCart(STATION, DAY, null, "", "")));
        when(carts.lines(CART))
                .thenReturn(List.of(
                        line(1, NORTH, 7, null, null, 1),
                        line(2, NORTH, 8, null, null, 1),
                        line(3, SOUTH, 9, null, null, 1),
                        line(4, east, 10, null, null, 1),
                        line(5, WEST, 11, null, null, 1),
                        line(6, FAR, 12, null, null, 1)));
        offers(NORTH, product(7, List.of(kind(null, 1)), List.of()));
        when(catalog.findProductsOf(eq(STATION), eq(SOUTH), anyList(), any(), any()))
                .thenThrow(FederationRefusal.LENDING_PARTNER_DOES_NOT_LEND.raise());
        var eastPartner = mock(FederationPartner.class);
        when(eastPartner.partnerStationId()).thenReturn(east);
        when(federated.lendingPartnerOf(STATION, east)).thenReturn(eastPartner);
        when(catalog.findProductsOf(eq(STATION), eq(east), anyList(), any(), any()))
                .thenThrow(FederationRefusal.LENDING_WINDOW_BACKWARDS.raise());
        partnerFor(WEST);
        when(catalog.findProductsOf(eq(STATION), eq(WEST), anyList(), any(), any()))
                .thenThrow(FederationRefusal.LENDING_PRODUCT_NOT_OFFERED.raise());
        partnerFor(FAR);
        when(catalog.findProductsOf(eq(STATION), eq(FAR), anyList(), any(), any()))
                .thenThrow(FederationRefusal.FEDERATION_PARTNER_DID_NOT_ANSWER.raise());

        var states = service.check(STATION).stream().map(CartLineCheck::state).toList();

        assertEquals(
                List.of(
                        CartLineState.FREE,
                        CartLineState.GONE,
                        CartLineState.GONE,
                        CartLineState.UNREACHABLE,
                        CartLineState.GONE,
                        CartLineState.UNREACHABLE),
                states);
    }

    private void partnerFor(UUID station) {
        var partner = mock(FederationPartner.class);
        when(partner.partnerStationId()).thenReturn(station);
        when(federated.lendingPartnerOf(STATION, station)).thenReturn(partner);
    }

    private static LendingCartLine setLine(int id, int inventoryId, int setId, int quantity) {
        return new LendingCartLine(id, NORTH, inventoryId, null, null, quantity, "Funk", "Funkpaket", null, setId);
    }

    private static Map<LendingCartService.ProductKey, LendingCartService.ProductAnswer> answered(
            RemoteProduct product) {
        var key = new LendingCartService.ProductKey(NORTH, product.inventoryId());
        return Map.of(key, new LendingCartService.ProductAnswer(key, product));
    }

    /**
     * A set line is checked against the whole sets free, and sending turns it into its parts, as many as the
     * sets asked for, merged with lines of the same kind; a piece asked for twice stays one piece. The first
     * message names the sets before the note.
     */
    @Test
    void aSetLineBecomesItsPartsWhenSent() {
        var set = new RemoteSet(
                4,
                "Funkpaket",
                "",
                null,
                2,
                List.of(new RemoteSetPart(3, null, 2, "FuG 3"), new RemoteSetPart(null, 14, 1, "Koffer")));
        var product = new RemoteProduct(
                7,
                "Funk",
                "",
                null,
                null,
                null,
                null,
                List.of(kind(3, 9)),
                List.of(new RemotePiece(14, "Koffer", "", null, true)),
                List.of(set));

        assertEquals(
                CartLineState.FREE,
                LendingCartService.checkLine(setLine(1, 7, 4, 2), product).state());
        assertEquals(
                CartLineState.SHORT,
                LendingCartService.checkLine(setLine(1, 7, 4, 3), product).state());
        assertEquals(
                CartLineState.GONE,
                LendingCartService.checkLine(setLine(1, 7, 5, 1), product).state());

        var lines = List.of(setLine(1, 7, 4, 2), line(2, NORTH, 7, 3, null, 1), line(3, NORTH, 7, null, 14, 1));
        assertEquals(
                List.of(new RequestLine(7, null, 3, 5, null), new RequestLine(7, 14, null, 1, null)),
                LendingCartService.requestLines(NORTH, lines, answered(product)));
        assertEquals(
                "2x Funkpaket\n\nFreitag abholen",
                LendingCartService.firstMessage(NORTH, lines, answered(product), "Freitag abholen"));
        assertEquals("2x Funkpaket", LendingCartService.firstMessage(NORTH, lines, answered(product), ""));
        assertEquals(
                "Nur Notiz",
                LendingCartService.firstMessage(
                        NORTH, List.of(line(2, NORTH, 7, 3, null, 1)), answered(product), "Nur Notiz"));
    }

    /** A line counts at most 999, and names the station it is borrowed from. */
    @Test
    void aLineHasABoundAndAStation() {
        assertThrows(
                RefusalResponse.class,
                () -> service.add(STATION, new NewCartLine(NORTH, 7, null, null, 1000, "", "", null, null)));
        assertThrows(
                RefusalResponse.class,
                () -> service.add(STATION, new NewCartLine(null, 7, null, null, 1, "", "", null, null)));
        assertThrows(RefusalResponse.class, () -> service.setQuantity(STATION, 1, 1000));
    }

    /** Nothing is sent while a line is short, nor without a first day. */
    @Test
    void nothingIsSentShortOrWithoutADay() {
        when(carts.lines(CART)).thenReturn(List.of(line(1, NORTH, 7, 3, null, 2)));
        offers(NORTH, product(7, List.of(kind(3, 1)), List.of()));
        when(carts.find(CART)).thenReturn(Optional.of(new LendingCart(STATION, null, null, "", "")));
        assertEquals(
                FederationRefusal.LENDING_FIRST_DAY_MISSING,
                assertThrows(RefusalResponse.class, () -> service.checkout(STATION, MEMBER, "Nora"))
                        .refusal());

        when(carts.find(CART)).thenReturn(Optional.of(new LendingCart(STATION, DAY, null, "", "")));
        assertEquals(
                FederationRefusal.LENDING_CART_NOT_FREE,
                assertThrows(RefusalResponse.class, () -> service.checkout(STATION, MEMBER, "Nora"))
                        .refusal());
        verify(federated, never())
                .createRequest(anyInt(), any(UUID.class), any(), any(), anyInt(), any(), any(), anyString(), any());
    }

    /** Borrowing again puts back what is still offered, names what is not, and needs an answered request. */
    @Test
    void borrowingAgainLeavesOutWhatIsGone() {
        var answered = new LendingRequest(
                41,
                OWN,
                NORTH,
                LendingStatus.RETURNED,
                DAY,
                DAY,
                MEMBER,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "",
                UUID.randomUUID());
        when(requests.findRequestById(41)).thenReturn(Optional.of(answered));
        when(requests.findOfferedLines(41))
                .thenReturn(List.of(
                        new OfferedLine(7, 3, null, 2, "FuG 3"),
                        new OfferedLine(7, 5, null, 1, "FuG 5"),
                        new OfferedLine(null, null, null, 1, "Alt")));
        offers(NORTH, product(7, List.of(kind(3, 0)), List.of()));

        var result = service.borrowAgain(STATION, 41);

        assertEquals(1, result.added());
        assertEquals(List.of("FuG 5", "Alt"), result.skipped());
        verify(carts).addLine(CART, NORTH, 7, 3, null, null, 2, "Funk", "FuG 3", "inv-photo");

        when(requests.findRequestById(42))
                .thenReturn(Optional.of(new LendingRequest(
                        42,
                        OWN,
                        NORTH,
                        LendingStatus.REQUESTED,
                        DAY,
                        DAY,
                        MEMBER,
                        Instant.EPOCH,
                        Instant.EPOCH,
                        null,
                        null,
                        "",
                        UUID.randomUUID())));
        assertEquals(
                FederationRefusal.LENDING_NOT_BORROWED_AGAIN,
                assertThrows(RefusalResponse.class, () -> service.borrowAgain(STATION, 42))
                        .refusal());
        when(requests.findRequestById(43))
                .thenReturn(Optional.of(new LendingRequest(
                        43,
                        NORTH,
                        OWN,
                        LendingStatus.RETURNED,
                        DAY,
                        DAY,
                        MEMBER,
                        Instant.EPOCH,
                        Instant.EPOCH,
                        null,
                        null,
                        "",
                        UUID.randomUUID())));
        assertEquals(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                assertThrows(RefusalResponse.class, () -> service.borrowAgain(STATION, 43))
                        .refusal());
    }

    /** The last day never comes before the first, and a last day alone is a single day. */
    @Test
    void theDaysRunForward() {
        assertEquals(
                FederationRefusal.LENDING_WINDOW_BACKWARDS,
                assertThrows(RefusalResponse.class, () -> service.setDetails(STATION, DAY, DAY.minusDays(1), "", ""))
                        .refusal());

        service.setDetails(STATION, null, DAY, " Fest ", "");
        verify(carts).setDetails(CART, DAY, DAY, "Fest", "");
    }
}
