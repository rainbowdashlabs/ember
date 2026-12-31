/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.feature.members.entity.MemberTable;
import dev.chojo.ember.feature.members.entity.MemberTableColumn;
import dev.chojo.ember.feature.members.entity.MemberTablePreset;
import dev.chojo.ember.feature.members.service.FieldAccess;
import dev.chojo.ember.feature.members.service.FieldReader;
import dev.chojo.ember.feature.members.service.MemberTablePresetService;
import dev.chojo.ember.feature.members.service.MemberTableRenderer;
import dev.chojo.ember.feature.members.service.MemberTableService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.service.StationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The register drawn as a table, and the selections of columns a station keeps, over HTTP.
 */
class MemberTableRoutesTest {
    private static final int STATION_ID = 3;
    private static final MemberTableColumn NAME = MemberTableColumn.builtin("name");

    private MemberTableService tables;
    private MemberTablePresetService presets;
    private StationService stations;
    private MemberTableRenderer renderer;
    private FieldAccess fieldAccess;
    private RouteHarness harness;
    private UserSession reader;

    @BeforeEach
    void setup() {
        tables = mock(MemberTableService.class);
        presets = mock(MemberTablePresetService.class);
        stations = mock(StationService.class);
        renderer = mock(MemberTableRenderer.class);
        fieldAccess = mock(FieldAccess.class);
        when(fieldAccess.exporterFor(any())).thenReturn(Optional.empty());
        harness = RouteHarness.serving(new MemberTableRoutes(tables, renderer, presets, stations, fieldAccess));
        reader = TestSessions.member(
                STATION_ID,
                StationPermission.MEMBER_LIST,
                StationPermission.MEMBER_READ,
                StationPermission.MEMBER_FIELDS);
        when(presets.findById(4))
                .thenReturn(Optional.of(new MemberTablePreset(4, STATION_ID, "Jugend", List.of(NAME))));
        when(presets.findById(5)).thenReturn(Optional.of(new MemberTablePreset(5, 99, "Fremd", List.of(NAME))));
    }

    @Test
    void selectionsAreListedSavedAndDeletedForTheStation() {
        when(presets.list(STATION_ID)).thenReturn(List.of());
        when(presets.save(STATION_ID, "Jugend", List.of(NAME)))
                .thenReturn(new MemberTablePreset(4, STATION_ID, "Jugend", List.of(NAME)));

        harness.run((server, client) -> {
            assertEquals(
                    200,
                    client.get(PREFIX + "/member-table/presets", harness.as(reader))
                            .code());
            var saved = client.put(
                    PREFIX + "/member-table/presets",
                    body("{\"name\": \"Jugend\", \"columns\": [{\"kind\": \"BUILTIN\", \"key\": \"name\"}]}"),
                    harness.as(reader));
            assertEquals("Jugend", json(saved).path("name").asString());
            assertEquals(
                    204,
                    client.delete(PREFIX + "/member-table/presets/4", null, harness.as(reader))
                            .code());
            assertEquals(
                    GeneralRefusal.NOT_HERE_OR_NOT_YOURS,
                    refusalOf(client.delete(PREFIX + "/member-table/presets/5", null, harness.as(reader))));
        });

        verify(presets).delete(4, STATION_ID);
    }

    @Test
    void theTableIsDrawnForTheCallersStation() {
        var station = mock(Station.class);
        when(stations.findById(STATION_ID)).thenReturn(Optional.of(station));
        when(tables.build(eq(station), any(), eq(List.of(NAME)), any(), anyMap()))
                .thenReturn(new MemberTable(List.of(), List.of()));

        var drawn = harness.request(client -> client.post(
                PREFIX + "/member-table",
                body("{\"memberIds\": [7], \"columns\": [{\"kind\": \"BUILTIN\", \"key\": \"name\"}]}"),
                harness.as(reader)));

        assertEquals(200, drawn.code());
    }

    @Test
    void aStationThatIsGoneDrawsNoTable() {
        var refused = harness.request(
                client -> client.post(PREFIX + "/member-table", body("{\"memberIds\": []}"), harness.as(reader)));

        assertEquals(MemberRefusal.STATION_NOT_HERE_FOR_MEMBER_TABLE, refusalOf(refused));
    }

    /** The file is drawn for whom the reader exports as, which for a caretaker is less than they may read. */
    @Test
    void theExportIsDrawnForWhomTheReaderExportsAs() {
        var station = mock(Station.class);
        var exporter = new FieldReader(STATION_ID, 1, Set.of(StationPermission.MEMBER_LIST), true);
        when(stations.findById(STATION_ID)).thenReturn(Optional.of(station));
        when(fieldAccess.exporterFor(any())).thenReturn(Optional.of(exporter));
        when(tables.offerableColumns(exporter)).thenReturn(List.of());
        when(tables.build(eq(station), any(), anyList(), eq(exporter), anyMap()))
                .thenReturn(new MemberTable(List.of(), List.of()));
        when(renderer.toCsv(any(), any(), any())).thenReturn("Name\n");

        harness.run((server, client) -> {
            assertEquals(
                    200,
                    client.get(PREFIX + "/member-table/export/columns", harness.as(reader))
                            .code());
            assertEquals(
                    200,
                    client.post(
                                    PREFIX + "/member-table/export.csv",
                                    body("{\"memberIds\": [7], \"columns\": []}"),
                                    harness.as(reader))
                            .code());
        });

        verify(tables).build(eq(station), any(), anyList(), eq(exporter), anyMap());
    }

    /**
     * A reader who may only list members draws tables of the register, as the screen they read it on, and is
     * refused the export while no group of theirs looks after a field.
     */
    @Test
    void aListerDrawsTablesButExportsNothing() {
        var lister = harness.as(TestSessions.member(STATION_ID, StationPermission.MEMBER_LIST));
        var station = mock(Station.class);
        when(stations.findById(STATION_ID)).thenReturn(Optional.of(station));
        when(tables.offerableColumns(any())).thenReturn(List.of());
        when(presets.list(STATION_ID)).thenReturn(List.of());
        when(tables.build(eq(station), any(), anyList(), any(), anyMap()))
                .thenReturn(new MemberTable(List.of(), List.of()));
        var request = body("{\"memberIds\": [7], \"columns\": [{\"kind\": \"BUILTIN\", \"key\": \"name\"}]}");

        harness.run((server, client) -> {
            assertEquals(
                    200, client.get(PREFIX + "/member-table/columns", lister).code());
            assertEquals(
                    200, client.get(PREFIX + "/member-table/presets", lister).code());
            assertEquals(
                    200, client.post(PREFIX + "/member-table", request, lister).code());
            assertEquals(
                    403,
                    client.post(PREFIX + "/member-table/export.csv", request, lister)
                            .code());
        });

        verify(tables)
                .build(
                        eq(station),
                        any(),
                        anyList(),
                        argThat(reader -> reader.memberScreens() && !reader.holds(StationPermission.MEMBER_READ)),
                        anyMap());
    }
}
