/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.events.service.EventGroupSignUpTable;
import dev.chojo.ember.feature.members.entity.MemberTable;
import dev.chojo.ember.feature.members.service.MemberTableRenderer;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.service.StationService;
import dev.chojo.ember.repository.EventGroupFixtures;
import dev.chojo.ember.util.CsvWriter;
import io.javalin.testtools.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.header;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The sign-ups of an event group as a file over HTTP: only whoever handles registrations takes it
 * away, as a spreadsheet in the separator asked for or as a sheet to print, and only an appointment
 * editor's file carries the questions kept for organisers.
 */
class EventGroupSignUpExportRoutesTest {
    private static final int STATION_ID = 3;
    private static final String EXPORT = PREFIX + "/events/groups/70/sign-ups/export";

    private EventGroupSignUpTable signUpTable;
    private MemberTableRenderer renderer;
    private RouteHarness harness;
    private EventGroupService eventGroups;
    private StationService stations;

    @BeforeEach
    void serve() throws Exception {
        eventGroups = mock(EventGroupService.class);
        when(eventGroups.requireEventGroup(STATION_ID, 70))
                .thenReturn(EventGroupFixtures.eventGroup(70, STATION_ID, "Jugendflamme 1"));
        when(eventGroups.requireEventGroup(STATION_ID, 71)).thenThrow(EventRefusal.EVENT_GROUP_NOT_HERE.raise());
        stations = mock(StationService.class);
        var station = mock(Station.class);
        when(stations.findById(STATION_ID)).thenReturn(Optional.of(station));
        signUpTable = mock(EventGroupSignUpTable.class);
        when(signUpTable.table(eq(station), eq(70), any(), anyBoolean()))
                .thenReturn(new MemberTable(List.of(), List.of()));
        renderer = mock(MemberTableRenderer.class);
        when(renderer.toCsv(any(), any(), any())).thenReturn("Name;Status");
        when(renderer.toPdf(any(), any(), anyString(), anyString(), any())).thenReturn(new byte[] {1, 2});
        serve(EventAuthorityStub.none());
    }

    private void serve(EventAuthority authority) {
        harness = RouteHarness.serving(
                new EventGroupSignUpExportRoutes(eventGroups, signUpTable, renderer, stations, authority));
    }

    @Test
    void theManagersOfTheGroupsCategoryTakeTheFileWithEveryAnswerAndNobodyElse() {
        serve(EventAuthorityStub.filedUnder(6, Set.of(7)));
        assertEquals(
                EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE, refusalOf(get(EXPORT + ".csv", StationPermission.USER)));
        verify(signUpTable, never()).table(any(), anyInt(), any(), anyBoolean());

        serve(EventAuthorityStub.filedUnder(6, Set.of(6)));
        assertEquals(200, get(EXPORT + ".csv", StationPermission.USER).code());
        verify(signUpTable).table(any(), eq(70), any(), eq(true));
    }

    private Response get(String path, StationPermission... permissions) {
        return harness.request(client -> client.get(path, harness.as(TestSessions.member(STATION_ID, permissions))));
    }

    @Test
    void whoeverHandlesRegistrationsTakesTheSpreadsheet() throws Exception {
        var response = get(EXPORT + ".csv?separator=comma", StationPermission.EVENT_REGISTRATION);

        assertEquals(200, response.code());
        assertEquals("text/csv; charset=utf-8", header(response, "Content-Type"));
        assertTrue(header(response, "Content-Disposition").contains("Jugendflamme"));
        assertEquals("\uFEFFName;Status", response.body().string());
        verify(renderer).toCsv(any(), any(), eq(CsvWriter.Separator.COMMA));
        verify(signUpTable).table(any(), eq(70), any(), eq(false));
    }

    @Test
    void whoeverHandlesRegistrationsTakesTheSheetToPrint() {
        var response = get(EXPORT + ".pdf", StationPermission.EVENT_REGISTRATION, StationPermission.EVENT_EDIT);

        assertEquals(200, response.code());
        assertTrue(header(response, "Content-Type").startsWith("application/pdf"));
        verify(signUpTable).table(any(), eq(70), any(), eq(true));
    }

    @Test
    void aSheetThatCannotBeDrawnIsNamed() throws Exception {
        when(renderer.toPdf(any(), any(), anyString(), anyString(), any())).thenThrow(new IllegalStateException());

        assertEquals(
                EventRefusal.REGISTRATION_SHEET_NOT_DRAWN,
                refusalOf(get(EXPORT + ".pdf", StationPermission.EVENT_REGISTRATION)));
    }

    @Test
    void nobodyElseTakesTheFileAndAnotherStationsEventGroupStaysAbsent() {
        assertEquals(403, get(EXPORT + ".csv").code());
        assertEquals(403, get(EXPORT + ".pdf", StationPermission.EVENT_EDIT).code());
        assertEquals(
                EventRefusal.EVENT_GROUP_NOT_HERE,
                refusalOf(get(PREFIX + "/events/groups/71/sign-ups/export.csv", StationPermission.EVENT_REGISTRATION)));
        verify(signUpTable, never()).table(any(), anyInt(), any(), anyBoolean());
    }
}
