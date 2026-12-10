/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import dev.chojo.ember.feature.equipment.EquipmentTestSupport;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.events.entity.DateSpan;
import dev.chojo.ember.feature.events.repository.EventHandoverRepository;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Blocks that reserve own gear for an appointment: written with it, read with it as claims, moved with a
 * date that changes appointment, and gone with it.
 */
class AppointmentBlockRepositoryTest extends RepositoryTestBase {

    private static final LocalDate DAY = EquipmentTestSupport.SATURDAY.plusDays(500);

    private static LendingRepository lendingRepo;
    private static Station station;
    private static int inventoryId;

    @BeforeAll
    static void setup() {
        lendingRepo = new LendingRepository();
        station = stationRepo.create("AppointmentBlocks");
        inventoryId = inventoryRepo
                .create(station.id(), "Bänke", InventoryType.INTERNAL, false)
                .id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
    }

    private static void execute(String sql) throws SQLException {
        try (var connection = dataSource.getConnection();
                var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static int reserve(int eventId, LocalDate eventDate) {
        return lendingRepo
                .createBlock(station.id(), inventoryId, null, List.of(), 2, DAY, DAY, "Reserviert", eventId, eventDate)
                .id();
    }

    private static Integer eventOf(int blockId) {
        return query("SELECT event_id FROM inventory_block WHERE id = :id;")
                .single(call().bind("id", blockId))
                .map(row -> row.getInt("event_id"))
                .first()
                .orElseThrow();
    }

    @Test
    void aReservationIsReadAsAClaimOfItsAppointment() {
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "BlocksClaim", DAY);
        int block = reserve(event.id(), DAY);

        var claim = new EquipmentAvailabilityRepository()
                .blockClaims(station.id(), DAY, DAY).stream()
                        .filter(read -> read.id() == block)
                        .findFirst()
                        .orElseThrow();

        assertEquals(event.id(), claim.eventId());
        assertEquals(DAY, claim.eventDate());
        assertEquals(2, claim.quantity());
    }

    @Test
    void aDateNeedsItsAppointment() {
        assertThrows(SQLException.class, () -> execute("""
                        INSERT INTO inventory_block(station_id, inventory_id, quantity, block_from, block_to, reason, event_date)
                        VALUES (%d, %d, 1, '%s', '%s', '', '%s');""".formatted(station.id(), inventoryId, DAY, DAY, DAY)));
    }

    @Test
    void aReservationGoesWithItsAppointment() {
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "BlocksWeg", DAY);
        int block = reserve(event.id(), DAY);

        eventRepo.delete(event.id());

        assertTrue(lendingRepo.findBlock(block).isEmpty());
    }

    /** A date that becomes an appointment of its own takes what was reserved for it along. */
    @Test
    void aReservationMovesWithItsDate() {
        var source = EquipmentTestSupport.oneOff(eventRepo, station.id(), "BlocksQuelle", DAY);
        var target = EquipmentTestSupport.oneOff(eventRepo, station.id(), "BlocksZiel", DAY);
        int moved = reserve(source.id(), DAY);
        int stays = reserve(source.id(), DAY.plusDays(7));

        new EventHandoverRepository().moveDates(source.id(), target.id(), DateSpan.only(DAY));

        assertEquals(target.id(), eventOf(moved));
        assertEquals(source.id(), eventOf(stays));
    }

    @Test
    void releasingADateLeavesTheOtherDatesAndTheWholeAppointment() {
        var event = EquipmentTestSupport.oneOff(eventRepo, station.id(), "BlocksDatum", DAY);
        int thatDate = reserve(event.id(), DAY);
        int otherDate = reserve(event.id(), DAY.plusDays(7));
        int whole = lendingRepo
                .createBlock(station.id(), inventoryId, null, List.of(), 1, DAY, DAY, "", event.id(), null)
                .id();

        assertEquals(1, lendingRepo.deleteBlocksOfEventDate(event.id(), DAY));
        assertTrue(lendingRepo.findBlock(thatDate).isEmpty());
        assertEquals(2, lendingRepo.deleteBlocksOfEvent(event.id()));
        assertTrue(lendingRepo.findBlock(otherDate).isEmpty());
        assertTrue(lendingRepo.findBlock(whole).isEmpty());
    }
}
