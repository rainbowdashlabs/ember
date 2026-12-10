/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EquipmentRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.equipment.entity.Reservation;
import dev.chojo.ember.feature.equipment.service.EquipmentReservationService;
import dev.chojo.ember.feature.equipment.service.EquipmentReservationService.ReservationAsk;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.route.EventVisibility;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.federation.service.LendingCatalogService.KindOffers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Reserving own gear for an appointment: who may, and that nothing of another station is reached.
 */
class EquipmentReservationRoutesTest {
    private static final int STATION = 3;
    private static final int OWN_EVENT = 5;
    private static final int OTHER_EVENT = 6;
    private static final LocalDate DAY = LocalDate.of(2027, 6, 5);
    private static final Reservation RESERVED =
            new Reservation(12, 1, "Bänke", 7, "Bierbank", 4, List.of(), null, null);

    private EquipmentReservationService reservations;
    private StationEvent own;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        reservations = mock(EquipmentReservationService.class);
        var events = mock(EventCrudService.class);
        own = event(OWN_EVENT, STATION);
        when(events.findById(OWN_EVENT)).thenReturn(Optional.of(own));
        var other = event(OTHER_EVENT, 4);
        when(events.findById(OTHER_EVENT)).thenReturn(Optional.of(other));
        var visibility = mock(EventVisibility.class);
        when(visibility.canSee(any(), any())).thenReturn(true);
        when(reservations.ownOffers(any(), any())).thenReturn(new KindOffers(List.of(), List.of(), null));
        when(reservations.reservations(any(), any())).thenReturn(List.of(RESERVED));
        when(reservations.reserve(any(), any(), any())).thenReturn(List.of(RESERVED));
        harness = RouteHarness.serving(new EquipmentReservationRoutes(reservations, events, visibility));
    }

    private static StationEvent event(int id, int stationId) {
        var event = mock(StationEvent.class);
        when(event.id()).thenReturn(id);
        when(event.stationId()).thenReturn(stationId);
        return event;
    }

    @Test
    void anAskerReadsTheOwnOffersAndReservesForTheDate() {
        harness.run((server, client) -> {
            var asker = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_LENDING_REQUEST));
            assertEquals(
                    200,
                    client.get(PREFIX + "/events/5/equipment/own-offers?date=2027-06-05", asker)
                            .code());
            var created = client.post(
                    PREFIX + "/events/5/equipment/reservations?date=2027-06-05",
                    body("{\"parts\": [{\"artId\": 7, \"quantity\": 4, \"needId\": 9}]}"),
                    asker);
            assertEquals(201, created.code());
            assertEquals(12, json(created).path(0).path("id").asInt());
            assertEquals(
                    "Bierbank",
                    json(client.get(PREFIX + "/events/5/equipment/reservations?date=2027-06-05", asker))
                            .path(0)
                            .path("artName")
                            .asString());
        });
        verify(reservations).reserve(eq(own), eq(DAY), eq(List.of(new ReservationAsk(null, 7, 4, null, 9))));
    }

    @Test
    void aLendingManagerReleasesAReservation() {
        var answer = harness.call(
                STATION,
                "DELETE",
                PREFIX + "/events/5/equipment/reservations/12",
                null,
                StationPermission.INVENTORY_LENDING_MANAGER);

        assertEquals(204, answer.code());
        verify(reservations).release(own, 12);
    }

    @Test
    void aMemberWhoMayNotAskForGearReservesNothing() {
        var answer = harness.call(
                STATION,
                "POST",
                PREFIX + "/events/5/equipment/reservations?date=2027-06-05",
                "{\"parts\": [{\"artId\": 7, \"quantity\": 1}]}",
                StationPermission.INVENTORY_READ);

        assertEquals(403, answer.code());
        verify(reservations, never()).reserve(any(), any(), any());
    }

    /** Another station's appointment is reached by no route, reading, reserving or giving back. */
    @Test
    void anotherStationsAppointmentIsReachedByNoRoute() {
        harness.run((server, client) -> {
            var asker = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_LENDING_MANAGER));
            assertEquals(
                    GeneralRefusal.NOT_YOURS_TO_OPEN,
                    refusalOf(client.get(PREFIX + "/events/6/equipment/own-offers?date=2027-06-05", asker)));
            assertEquals(
                    GeneralRefusal.NOT_YOURS_TO_OPEN,
                    refusalOf(client.get(PREFIX + "/events/6/equipment/reservations?date=2027-06-05", asker)));
            assertEquals(
                    GeneralRefusal.NOT_YOURS_TO_OPEN,
                    refusalOf(client.post(
                            PREFIX + "/events/6/equipment/reservations?date=2027-06-05",
                            body("{\"parts\": [{\"artId\": 7, \"quantity\": 1}]}"),
                            asker)));
            assertEquals(
                    GeneralRefusal.NOT_YOURS_TO_OPEN,
                    refusalOf(client.delete(PREFIX + "/events/6/equipment/reservations/12", null, asker)));
        });
        verify(reservations, never()).reserve(any(), any(), any());
        verify(reservations, never()).release(any(), anyInt());
    }

    @Test
    void aReservationOfAnotherAppointmentIsNotFound() {
        doThrow(EquipmentRefusal.RESERVATION_NOT_HERE.raise())
                .when(reservations)
                .release(own, 99);

        var answer = harness.call(
                STATION,
                "DELETE",
                PREFIX + "/events/5/equipment/reservations/99",
                null,
                StationPermission.INVENTORY_LENDING_REQUEST);

        assertEquals(EquipmentRefusal.RESERVATION_NOT_HERE, refusalOf(answer));
    }

    @Test
    void aReservationNeedsTheDate() {
        var answer = harness.call(
                STATION,
                "POST",
                PREFIX + "/events/5/equipment/reservations",
                "{\"parts\": [{\"artId\": 7, \"quantity\": 1}]}",
                StationPermission.INVENTORY_LENDING_REQUEST);

        assertEquals(EquipmentRefusal.EQUIPMENT_DATE_MISSING, refusalOf(answer));
    }
}
