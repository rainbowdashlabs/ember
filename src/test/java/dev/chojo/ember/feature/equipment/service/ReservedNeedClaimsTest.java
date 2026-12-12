/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.service;

import dev.chojo.ember.feature.equipment.entity.ClaimOrigin;
import dev.chojo.ember.feature.equipment.entity.EquipmentClaim;
import dev.chojo.ember.feature.inventory.entity.ResolvedTarget;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A reservation answers its appointment's need instead of claiming the same gear a second time.
 */
class ReservedNeedClaimsTest {

    private static final ResolvedTarget BENCHES = new ResolvedTarget(null, 7, 3, "Bänke");
    private static final ResolvedTarget TENTS = new ResolvedTarget(null, 8, 3, "Zelte");
    private static final LocalDate DAY = LocalDate.of(2027, 6, 5);
    private static final Instant FROM = Instant.parse("2027-06-05T08:00:00Z");
    private static final Instant TO = Instant.parse("2027-06-05T18:00:00Z");

    private static final ResolvedTarget ONE_BENCH = new ResolvedTarget(41, 7, 3, "Bank 41");

    private static int lines = 100;

    private static EquipmentClaim need(int eventId, ResolvedTarget target, int quantity) {
        return need(++lines, eventId, target, quantity, FROM, TO);
    }

    private static EquipmentClaim need(
            int needId, int eventId, ResolvedTarget target, int quantity, Instant from, Instant to) {
        return new EquipmentClaim(
                ClaimOrigin.OWN_NEED, target, "Fest", eventId, DAY, quantity, from, to, false, needId);
    }

    private static EquipmentClaim reservation(
            int eventId, @Nullable LocalDate date, ResolvedTarget target, int quantity) {
        return new EquipmentClaim(ClaimOrigin.BLOCK_COUNT, target, "", eventId, date, quantity, FROM, TO, false);
    }

    private static List<Integer> quantities(List<EquipmentClaim> claims) {
        return claims.stream().map(EquipmentClaim::quantity).toList();
    }

    @Test
    void aReservationLessensItsOwnNeed() {
        var claims = EquipmentAvailabilityService.lessWhatIsReserved(
                List.of(need(1, BENCHES, 4), reservation(1, DAY, BENCHES, 3)));

        assertEquals(List.of(1, 3), quantities(claims));
    }

    @Test
    void aNeedFullyReservedIsLeftOut() {
        var claims = EquipmentAvailabilityService.lessWhatIsReserved(
                List.of(need(1, BENCHES, 2), reservation(1, null, BENCHES, 2)));

        assertEquals(List.of(2), quantities(claims));
        assertEquals(ClaimOrigin.BLOCK_COUNT, claims.getFirst().origin());
    }

    /** One reservation is used up once, by the lines of its appointment in the order they were written. */
    @Test
    void twoNeedsShareOneReservation() {
        var later = need(2, 1, BENCHES, 2, FROM, TO);
        var earlier = need(1, 1, BENCHES, 4, FROM, TO);

        var claims = EquipmentAvailabilityService.lessWhatIsReserved(
                List.of(later, earlier, reservation(1, DAY, BENCHES, 4)));

        assertEquals(List.of(2, 4), quantities(claims), "the later line stays open, the reservation stays");
        assertEquals(2, claims.getFirst().needId());
    }

    @Test
    void aReservationOverPartOfTheNeedsTimeLeavesTheNeedWhole() {
        var partly =
                new EquipmentClaim(ClaimOrigin.BLOCK_COUNT, BENCHES, "", 1, DAY, 4, FROM.plusSeconds(3600), TO, false);

        var claims = EquipmentAvailabilityService.lessWhatIsReserved(List.of(need(1, BENCHES, 4), partly));

        assertEquals(List.of(4, 4), quantities(claims));
    }

    @Test
    void aReservedNumberOfAKindNeverStandsForOneChosenPiece() {
        var counted = EquipmentAvailabilityService.lessWhatIsReserved(
                List.of(need(1, ONE_BENCH, 1), reservation(1, DAY, BENCHES, 2)));
        var chosen = EquipmentAvailabilityService.lessWhatIsReserved(List.of(
                need(1, ONE_BENCH, 1),
                new EquipmentClaim(ClaimOrigin.BLOCK, ONE_BENCH, "", 1, DAY, 1, FROM, TO, true)));

        assertEquals(List.of(1, 2), quantities(counted));
        assertEquals(List.of(1), quantities(chosen), "the chosen piece answers the need for it");
    }

    @Test
    void aReservationOfAnotherAppointmentDateOrThingLeavesTheNeedAlone() {
        var claims = EquipmentAvailabilityService.lessWhatIsReserved(List.of(
                need(1, BENCHES, 4),
                reservation(2, DAY, BENCHES, 1),
                reservation(1, DAY.plusDays(7), BENCHES, 1),
                reservation(1, DAY, TENTS, 1)));

        assertEquals(List.of(4, 1, 1, 1), quantities(claims));
    }

    /**
     * A reservation picked for a line lessens exactly that line, up to its amount, even where it sets aside
     * another kind; the line written first gets nothing of it.
     */
    @Test
    void aReservationPickedForALineLessensThatLineOnly() {
        var first = need(1, 1, BENCHES, 2, FROM, TO);
        var picked = need(2, 1, TENTS, 3, FROM, TO);
        var substitute = new EquipmentClaim(ClaimOrigin.BLOCK_COUNT, BENCHES, "", 1, DAY, 2, FROM, TO, false, 2);

        var shared = EquipmentAvailabilityService.shareReservations(List.of(first, picked, substitute));

        assertEquals(List.of(2, 1, 2), quantities(shared.claims()));
        assertEquals(2, shared.taken().get(2).getFirst().amount());
        assertEquals(null, shared.taken().get(1), "the earlier line of benches takes nothing of it");
    }

    /** A reservation picked for a line but holding only the date does not stand in for the line's lead day. */
    @Test
    void aReservationPickedForALineButShorterThanItLeavesTheLineCounted() {
        var loadedTheDayBefore = need(3, 1, TENTS, 4, FROM.minusSeconds(24 * 3600), TO);
        var onTheDateOnly = new EquipmentClaim(ClaimOrigin.BLOCK_COUNT, TENTS, "", 1, DAY, 4, FROM, TO, false, 3);

        var shared = EquipmentAvailabilityService.shareReservations(List.of(loadedTheDayBefore, onTheDateOnly));

        assertEquals(List.of(4, 4), quantities(shared.claims()));
    }
}
