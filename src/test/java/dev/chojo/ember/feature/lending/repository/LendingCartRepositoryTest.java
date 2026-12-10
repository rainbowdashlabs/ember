/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import dev.chojo.ember.feature.lending.entity.CartOwner;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A station's cart as the database keeps it: counts add up, a piece stays one, sent lines go. */
class LendingCartRepositoryTest extends RepositoryTestBase {
    private static final UUID NORTH = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID SOUTH = UUID.fromString("00000000-0000-0000-0000-0000000000a2");

    private static LendingCartRepository carts;
    private static Station station;
    private static CartOwner cart;

    @BeforeAll
    static void setup() {
        carts = new LendingCartRepository();
        station = stationRepo.create("CartRepoStation");
        cart = CartOwner.station(station.id());
    }

    @BeforeEach
    void emptyCart() {
        carts.clear(cart);
    }

    /** The same count put in twice is one line with both quantities. */
    @Test
    void theSameCountAddsUp() {
        carts.addLine(cart, NORTH, 7, 3, null, null, 2, "Funk", "FuG 8b", null);
        carts.addLine(cart, NORTH, 7, 3, null, null, 1, "Funk", "FuG 8b", "key");

        var lines = carts.lines(cart);
        assertEquals(1, lines.size());
        assertEquals(3, lines.getFirst().quantity());
        assertEquals("key", lines.getFirst().pictureKey());
    }

    /** Counts add up to at most 999. */
    @Test
    void countsStopAtTheMostALineAsksFor() {
        carts.addLine(cart, NORTH, 7, 3, null, null, 998, "Funk", "FuG 8b", null);
        carts.addLine(cart, NORTH, 7, 3, null, null, 5, "Funk", "FuG 8b", null);

        assertEquals(999, carts.lines(cart).getFirst().quantity());
    }

    /** A count of the whole inventory is its own line beside a kind's. */
    @Test
    void aWholeInventoryIsALineOfItsOwn() {
        carts.addLine(cart, NORTH, 7, null, null, null, 1, "Funk", "", null);
        carts.addLine(cart, NORTH, 7, null, null, null, 1, "Funk", "", null);
        carts.addLine(cart, NORTH, 7, 3, null, null, 1, "Funk", "FuG 8b", null);

        assertEquals(2, carts.countLines(cart));
    }

    /** A piece put in twice stays one piece, and its count cannot be changed. */
    @Test
    void aPieceStaysOne() {
        carts.addLine(cart, NORTH, 9, null, 14, null, 1, "Spiele", "Catan", null);
        carts.addLine(cart, NORTH, 9, null, 14, null, 1, "Spiele", "Catan", null);

        var line = carts.lines(cart).getFirst();
        assertEquals(1, line.quantity());
        assertFalse(carts.setQuantity(cart, line.id(), 3));
    }

    /** The days and the note stay with the cart, and only the sent lines go. */
    @Test
    void detailsStayAndSentLinesGo() {
        carts.setDetails(cart, LocalDate.of(2030, 6, 12), null, "Sommerfest", "Abholung Freitag");
        carts.addLine(cart, NORTH, 7, 3, null, null, 2, "Funk", "FuG 8b", null);
        carts.addLine(cart, SOUTH, 8, null, null, null, 1, "Zelt", "", null);

        int north = carts.lines(cart).getFirst().id();
        carts.removeLines(cart, List.of(north));
        carts.clearIfEmpty(cart);

        var kept = carts.find(cart).orElseThrow();
        assertEquals(LocalDate.of(2030, 6, 12), kept.dateFrom());
        assertEquals("Abholung Freitag", kept.note());
        assertEquals(SOUTH, carts.lines(cart).getFirst().lendingStationUid());

        carts.removeLines(cart, List.of(carts.lines(cart).getFirst().id()));
        carts.clearIfEmpty(cart);
        assertTrue(carts.find(cart).isEmpty());
    }

    /** One sending holds the cart until it lets go. */
    @Test
    void oneSendingAtATime() {
        carts.addLine(cart, NORTH, 7, 3, null, null, 2, "Funk", "FuG 8b", null);

        assertTrue(carts.claimSending(cart));
        assertFalse(carts.claimSending(cart));
        carts.releaseSending(cart);
        assertTrue(carts.claimSending(cart));
    }

    /** A line of another station's cart is neither changed nor removed. */
    @Test
    void anotherCartsLineIsLeftAlone() {
        var other = stationRepo.create("CartRepoOther");
        carts.addLine(CartOwner.station(other.id()), NORTH, 7, 3, null, null, 2, "Funk", "FuG 8b", null);
        int lineId = carts.lines(CartOwner.station(other.id())).getFirst().id();

        assertFalse(carts.setQuantity(cart, lineId, 5));
        assertFalse(carts.removeLine(cart, lineId));
        assertTrue(carts.removeLine(CartOwner.station(other.id()), lineId));
    }

    /** A set is a line of its own beside the same inventory's kinds, and asking for it again adds up. */
    @Test
    void aSetIsALineOfItsOwn() {
        carts.addLine(cart, NORTH, 7, 3, null, null, 1, "Funk", "FuG 8b", null);
        carts.addLine(cart, NORTH, 7, null, null, 4, 1, "Funk", "Funkpaket", null);
        carts.addLine(cart, NORTH, 7, null, null, 4, 2, "Funk", "Funkpaket", null);

        var lines = carts.lines(cart);
        assertEquals(2, lines.size());
        var set =
                lines.stream().filter(line -> line.setId() != null).findFirst().orElseThrow();
        assertEquals(4, set.setId());
        assertEquals(3, set.quantity());
    }

    /** A member's own list stands apart from the station's list and from every other member's. */
    @Test
    void aMembersListIsTheirOwn() {
        var first = CartOwner.member(station.id(), member("cart-member-a@test.com"));
        var second = CartOwner.member(station.id(), member("cart-member-b@test.com"));
        carts.addLine(cart, NORTH, 7, 3, null, null, 2, "Funk", "FuG 8b", null);
        carts.addLine(first, station.uid(), 7, 3, null, null, 1, "Funk", "FuG 8b", null);
        carts.setDetails(first, LocalDate.of(2030, 6, 12), null, "Zeltlager", "");

        int line = carts.lines(first).getFirst().id();
        assertEquals(List.of(), carts.lines(second));
        assertFalse(carts.setQuantity(second, line, 5));
        assertFalse(carts.removeLine(cart, line));
        assertEquals(1, carts.countLines(cart));
        assertEquals(1, carts.countLines(first));
        assertTrue(carts.find(second).isEmpty());
        assertEquals("Zeltlager", carts.find(first).orElseThrow().occasion());
        assertEquals("", carts.find(cart).orElseThrow().occasion());

        assertTrue(carts.claimSending(first));
        assertTrue(carts.claimSending(cart));
        carts.releaseSending(cart);
        carts.releaseSending(first);
        carts.clear(first);
        assertEquals(1, carts.countLines(cart));
    }

    /** A member's list goes when the member does. */
    @Test
    void aMembersListGoesWithTheMember() {
        int memberId = member("cart-member-gone@test.com");
        var own = CartOwner.member(station.id(), memberId);
        carts.addLine(own, station.uid(), 7, null, 14, null, 1, "Spiele", "Catan", null);

        stationMemberRepo.delete(memberId);

        assertTrue(carts.find(own).isEmpty());
        assertEquals(List.of(), carts.lines(own));
    }

    private static int member(String mail) {
        var account = accountRepo.create(mail, "Cart", "Member");
        return stationMemberRepo.create(station.id(), account.id()).id();
    }
}
