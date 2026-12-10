/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.service;

import dev.chojo.ember.api.refusal.EquipmentRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.equipment.EquipmentTestSupport;
import dev.chojo.ember.feature.equipment.entity.Reservation;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentReservationService.ReservationAsk;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.KindOffer;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.LineTarget;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.lending.service.LendingCatalog;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.sql.Transactions;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The station's own gear for an appointment: what is free of it without any share rule and beside the
 * appointment's own lines, and setting it aside so nothing else takes it.
 */
class EquipmentReservationServiceTest extends RepositoryTestBase {

    private static EquipmentReservationService reservations;
    private static EquipmentNeedService needs;
    private static Station station;
    private static Station other;
    private static int benches;
    private static int bench;
    private static int table;
    private static int lamp;
    private static int foreignPiece;

    @BeforeAll
    static void setup() {
        var availability = new EquipmentAvailabilityService(
                new EquipmentAvailabilityRepository(), new EquipmentNeedRepository(), eventRepo, occurrenceCalendar);
        var loans = newLoanService(new DomainEventBus(Set.of()), availability);
        var catalog = new LendingCatalog(
                loans,
                inventoryRepo,
                artRepo,
                stationRepo,
                availability,
                new InventorySetRepository(),
                fieldDefinitionService);
        reservations = new EquipmentReservationService(
                catalog, loans, availability, inventoryRepo, artRepo, stationRepo, equipmentNeedRepo);
        needs = newEventServices(new DomainEventBus(Set.of())).equipmentNeeds();
        station = stationRepo.create("ReservationStation");
        other = stationRepo.create("ReservationOther");
        onTheTestClock(station, other);
        benches = inventoryRepo
                .create(station.id(), "Festausstattung", InventoryType.INTERNAL, false, false)
                .id();
        bench = artRepo.create(benches, "Bank", "", 0).id();
        artRepo.setArt(
                bench,
                List.of(
                        inventoryRepo
                                .createItem(benches, "RB-1", "Bank", null, null)
                                .id(),
                        inventoryRepo
                                .createItem(benches, "RB-2", "Bank", null, null)
                                .id(),
                        inventoryRepo
                                .createItem(benches, "RB-3", "Bank", null, null)
                                .id()));
        table = artRepo.create(benches, "Tisch", "", 1).id();
        lamp = inventoryRepo.createItem(benches, "RL-1", "Lampe", null, null).id();
        int foreign = inventoryRepo
                .create(other.id(), "Fremd", InventoryType.INTERNAL, false)
                .id();
        foreignPiece =
                inventoryRepo.createItem(foreign, "RF-1", "Fremd", null, null).id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(other.id());
    }

    private static void refusedWith(EquipmentRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    /** A number of benches, named as the page names an offer: by its inventory and its kind. */
    private static ReservationAsk benches(int quantity, @Nullable Integer needId) {
        return new ReservationAsk(benches, bench, quantity, null, needId);
    }

    private static int benchesFree(StationEvent event, LocalDate day) {
        return reservations.ownOffers(event, day).offers().stream()
                .filter(offer -> Integer.valueOf(bench).equals(offer.artId()))
                .mapToInt(KindOffer::availableCount)
                .sum();
    }

    /** The own stock is offered whole, with no share rule at all: the station reserves for itself. */
    @Test
    void theOwnStockIsOfferedWithoutAnyShareRule() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(600);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "ReservationAngebot", day);

        var offers = reservations.ownOffers(event, day);

        assertEquals(3, benchesFree(event, day));
        assertTrue(offers.offers().stream().allMatch(offer -> station.uid().equals(offer.stationId())));
    }

    /**
     * The stock a line of the appointment counts is the stock it may set aside: the line's own claim does
     * not take it away from its own reservation.
     */
    @Test
    void theStockALineCountsIsReservedForIt() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(605);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "ReservationZeile", day);
        var line = needs.add(event.id(), station.id(), null, LineTarget.art(bench), 3, 0, 0);

        assertEquals(3, benchesFree(event, day), "the line's own need does not hide the stock from it");
        var reserved = reservations.reserve(event, day, List.of(benches(3, line.id())));

        assertEquals(line.id(), reserved.getFirst().needId());
        var coverage = needs.coverage(event.id(), day).getFirst();
        assertEquals(3, coverage.reserved());
        assertTrue(coverage.covered());
        reservations.release(event, reserved.getFirst().id());
        equipmentNeedRepo.deleteByEvent(event.id());
    }

    /** Gear reserved for a line loaded the day before is held from that day on, as the line needs it. */
    @Test
    void aReservationForALineHoldsTheLinesLeadDay() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(606);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "ReservationVorabend", day);
        var line = needs.add(event.id(), station.id(), null, LineTarget.art(bench), 2, 24 * 60, 0);

        var reserved =
                reservations.reserve(event, day, List.of(benches(2, line.id()))).getFirst();

        assertEquals(
                day.minusDays(1),
                query("SELECT block_from FROM inventory_block WHERE id = :id;")
                        .single(call().bind("id", reserved.id()))
                        .map(row -> row.getObject("block_from", LocalDate.class))
                        .first()
                        .orElseThrow());
        assertTrue(needs.coverage(event.id(), day).getFirst().covered());
        reservations.release(event, reserved.id());
        equipmentNeedRepo.deleteByEvent(event.id());
    }

    /** Benches picked for a line asking for tables answer that line, as a partner's substitute would. */
    @Test
    void aSubstituteReservedForALineCoversIt() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(607);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "ReservationErsatz", day);
        var tables = needs.add(event.id(), station.id(), null, LineTarget.art(table), 2, 0, 0);

        var reserved = reservations.reserve(event, day, List.of(benches(2, tables.id())));

        var coverage = needs.coverage(event.id(), day).getFirst();
        assertEquals(2, coverage.reserved());
        assertTrue(coverage.covered());
        assertEquals(List.of(), coverage.overClaim());
        reservations.release(event, reserved.getFirst().id());
        equipmentNeedRepo.deleteByEvent(event.id());
    }

    @Test
    void reservingTakesTheGearOutOfWhatIsFreeAndIsGivenBack() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(610);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "ReservationFest", day);

        var reserved =
                reservations.reserve(event, day, List.of(benches(2, null))).getFirst();

        assertEquals("Bank", reserved.artName());
        assertEquals("Festausstattung", reserved.inventoryName());
        assertEquals(2, reserved.quantity());
        assertNull(reserved.eventDate(), "a one-off appointment reserves as a whole");
        assertEquals(1, benchesFree(event, day));
        assertEquals(List.of(reserved), reservations.reservations(event, day));
        refusedWith(
                EquipmentRefusal.RESERVATION_MORE_THAN_FREE,
                () -> reservations.reserve(event, day, List.of(benches(2, null))));

        reservations.release(event, reserved.id());

        assertEquals(3, benchesFree(event, day));
        refusedWith(EquipmentRefusal.RESERVATION_NOT_HERE, () -> reservations.release(event, reserved.id()));
    }

    /**
     * Two reservations of the last free pieces at once: the second waits for the first to be written and is
     * refused, rather than both counting the same free benches. The first keeps its transaction open after
     * writing, so without the lock the second would read the benches as still free.
     */
    @Test
    void twoReservationsOfTheLastPiecesAtOnceLeaveOneRefused() throws Exception {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(640);
        var first = EquipmentTestSupport.oneOff(eventRepo, station.id(), "ReservationZugleichA", day);
        var second = EquipmentTestSupport.oneOff(eventRepo, station.id(), "ReservationZugleichB", day);
        var written = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            Future<List<Reservation>> firstDone = pool.submit(() -> Transactions.call(() -> {
                var reserved = reservations.reserve(first, day, List.of(benches(3, null)));
                written.countDown();
                pauseBeforeCommit();
                return reserved;
            }));
            assertTrue(written.await(10, TimeUnit.SECONDS));
            Future<List<Reservation>> secondDone =
                    pool.submit(() -> reservations.reserve(second, day, List.of(benches(3, null))));

            var reserved = firstDone.get(10, TimeUnit.SECONDS);
            var refusal = assertThrows(ExecutionException.class, () -> secondDone.get(10, TimeUnit.SECONDS));
            assertEquals(EquipmentRefusal.RESERVATION_MORE_THAN_FREE, ((RefusalResponse) refusal.getCause()).refusal());
            assertEquals(List.of(), reservations.reservations(second, day));
            reservations.release(first, reserved.getFirst().id());
        } finally {
            pool.shutdownNow();
        }
    }

    /** Keeps a transaction open long enough for a second reservation to start reading. */
    private static void pauseBeforeCommit() {
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** A part may name only its kind; the kind tells which inventory it comes from. */
    @Test
    void aPartNamingOnlyItsKindIsReserved() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(612);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "ReservationNurArt", day);

        var reserved = reservations
                .reserve(event, day, List.of(new ReservationAsk(null, bench, 1, null, null)))
                .getFirst();

        assertEquals(benches, reserved.inventoryId());
        assertEquals(bench, reserved.artId());
        reservations.release(event, reserved.id());
    }

    /** A set is set aside whole or not at all: one part that is not free leaves nothing behind. */
    @Test
    void aSetIsReservedWholeOrNotAtAll() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(615);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "ReservationSet", day);

        refusedWith(
                EquipmentRefusal.RESERVATION_MORE_THAN_FREE,
                () -> reservations.reserve(event, day, List.of(benches(2, null), benches(2, null))));

        assertEquals(List.of(), reservations.reservations(event, day));
        var whole = reservations.reserve(
                event, day, List.of(benches(2, null), new ReservationAsk(null, null, null, List.of(lamp), null)));
        assertEquals(2, whole.size());
        for (var part : whole) reservations.release(event, part.id());
    }

    /** A number out of the single pieces of a drawer of different things is set aside as those pieces. */
    @Test
    void theSinglePiecesAreReservedAsChosenPieces() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(618);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "ReservationEinzeln", day);

        var reserved = reservations
                .reserve(event, day, List.of(new ReservationAsk(benches, null, 1, null, null)))
                .getFirst();

        assertEquals(List.of(lamp), reserved.itemIds());
        assertEquals(1, reserved.quantity());
        reservations.release(event, reserved.id());
    }

    /** A date of a series reserves for that date, so calling it off gives the gear back. */
    @Test
    void aSeriesReservesForTheDateGiven() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(623);
        var series = EquipmentTestSupport.weekly(eventRepo, station.id(), "ReservationReihe", day);

        var reserved =
                reservations.reserve(series, day, List.of(benches(1, null))).getFirst();

        assertEquals(day, reserved.eventDate());
        assertEquals(List.of(), reservations.reservations(series, day.plusDays(7)), "another date has none");
        reservations.release(series, reserved.id());
    }

    @Test
    void aReservationOfAnotherAppointmentIsNotGivenBackThroughThisOne() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(630);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "ReservationEins", day);
        var second = EquipmentTestSupport.oneOff(eventRepo, station.id(), "ReservationZwei", day);
        var reserved =
                reservations.reserve(event, day, List.of(benches(1, null))).getFirst();

        refusedWith(EquipmentRefusal.RESERVATION_NOT_HERE, () -> reservations.release(second, reserved.id()));

        reservations.release(event, reserved.id());
    }

    @Test
    void gearOfAnotherStationALineOfAnotherAppointmentOrNothingIsNotReserved() {
        LocalDate day = EquipmentTestSupport.SATURDAY.plusDays(640);
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "ReservationFremd", day);
        var second = EquipmentTestSupport.oneOff(eventRepo, station.id(), "ReservationAndere", day);
        var foreignLine = needs.add(second.id(), station.id(), null, LineTarget.art(bench), 1, 0, 0);

        refusedWith(
                EquipmentRefusal.RESERVATION_MORE_THAN_FREE,
                () -> reservations.reserve(
                        event, day, List.of(new ReservationAsk(null, null, null, List.of(foreignPiece), null))));
        refusedWith(
                EquipmentRefusal.EQUIPMENT_NEED_NOT_HERE,
                () -> reservations.reserve(event, day, List.of(benches(1, foreignLine.id()))));
        refusedWith(EquipmentRefusal.RESERVATION_EMPTY, () -> reservations.reserve(event, day, List.of()));
        refusedWith(
                EquipmentRefusal.RESERVATION_EMPTY,
                () -> reservations.reserve(event, day, List.of(new ReservationAsk(benches, null, null, null, null))));
        refusedWith(
                EquipmentRefusal.RESERVATION_EMPTY,
                () -> reservations.reserve(
                        event, day, List.of(new ReservationAsk(null, bench, 1, List.of(foreignPiece), null))));
        equipmentNeedRepo.deleteByEvent(second.id());
    }
}
