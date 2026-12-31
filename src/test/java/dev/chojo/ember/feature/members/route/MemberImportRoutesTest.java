/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.service.FieldAccess;
import dev.chojo.ember.feature.members.service.MemberImportRows;
import dev.chojo.ember.feature.members.service.MemberImportService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Reading a member list into headings and rows, which writes nothing and is open to whoever lists members, and
 * importing it, which is for the member management.
 */
class MemberImportRoutesTest extends RepositoryTestBase {
    private static final String PARSE = PREFIX + "/members/import/parse";
    private static final String IMPORT = PREFIX + "/members/import";
    private static final String BODY = "{\"csv\":\"Name\\nHans\\n\",\"separator\":\";\"}";

    private Station station;
    private Account account;
    private StationMember member;
    private RouteHarness harness;

    @BeforeEach
    void setUp() {
        station = stationRepo.create("MemberImportRouteStation");
        account = accountRepo.create("memberimportroute@test.example", "Import", "Reader");
        member = stationMemberRepo.create(station.id(), account.id());
        var service = mock(MemberImportService.class);
        when(service.parseCsv("Name\nHans\n", ";"))
                .thenReturn(new MemberImportService.ParseResult(List.of("Name"), List.of(List.of("Hans"))));
        harness = RouteHarness.serving(new MemberImportRoutes(service, mock(FieldAccess.class)))
                .withStations(stationRepo);
    }

    @AfterEach
    void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    @Test
    void whoeverListsMembersHasAListRead() {
        var response = harness.request(
                client -> client.post(PARSE, BODY, harness.as(signedIn(member, StationPermission.MEMBER_LIST))));

        assertEquals(200, response.code());
        assertEquals("Hans", json(response).get("rows").get(0).get(0).asString());
    }

    /**
     * The choices made per row and the overwrite switch reach the import, which records its changes against the
     * importer writing as the member management.
     */
    @Test
    void theChoicesOfThePreviewReachTheImport() {
        var service = mock(MemberImportService.class);
        when(service.importMembers(anyInt(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new MemberImportService.ImportResult(0, 1, 0, 0, 0, 0, 0, 0, List.of()));
        var importing = RouteHarness.serving(new MemberImportRoutes(service, mock(FieldAccess.class)))
                .withStations(stationRepo);
        String body = """
                {"csv":"Name\\nHans\\n","separator":";","mappings":[],"ignoredRows":[],
                 "rows":[{"row":0,"action":"UPDATE","member":null}],"overwrite":true}""";

        var response = importing.request(
                client -> client.post(IMPORT, body, importing.as(signedIn(member, StationPermission.MEMBER_EDIT))));

        assertEquals(201, response.code());
        var options = ArgumentCaptor.forClass(MemberImportService.ImportOptions.class);
        verify(service).importMembers(anyInt(), any(), any(), any(), any(), any(), options.capture());
        assertEquals(
                List.of(new MemberImportRows.RowChoice(0, MemberImportRows.RowAction.UPDATE, null)),
                options.getValue().choices());
        assertTrue(options.getValue().overwrite());
        assertEquals(member.id(), options.getValue().author().memberId());
        assertTrue(options.getValue().writer().management());
    }

    @Test
    void somebodyWhoMayNotEditMembersImportsNothing() {
        var response = harness.request(
                client -> client.post(IMPORT, BODY, harness.as(signedIn(member, StationPermission.MEMBER_LIST))));

        assertEquals(403, response.code());
    }

    @Test
    void somebodyWhoDoesNotListMembersHasNothingRead() {
        var response = harness.request(
                client -> client.post(PARSE, BODY, harness.as(signedIn(member, StationPermission.LOGIN))));

        assertEquals(403, response.code());
    }

    /**
     * A caretaker without the right to edit members imports values through the update import, which writes only
     * their fields, each only of the members it is asked of, and writes as a caretaker of those fields.
     */
    @Test
    void aCaretakerImportsValuesOfTheirFieldsOnly() {
        var service = mock(MemberImportService.class);
        when(service.importUpdate(anyInt(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new MemberImportService.UpdateImportResult(1, 0, 0, 1, List.of()));
        var access = mock(FieldAccess.class);
        when(access.caredFieldIds(any(), eq(true))).thenReturn(Set.of(7));
        when(access.caredFieldIdsByMember(any(), eq(true))).thenReturn(Map.of(42, Set.of(7, 8)));
        var importing =
                RouteHarness.serving(new MemberImportRoutes(service, access)).withStations(stationRepo);
        String body = """
                {"csv":"Name\\nHans\\n","separator":";","mappings":[],"ignoredRows":[],"rows":[]}""";

        var response = importing.request(client ->
                client.post(IMPORT + "-update", body, importing.as(signedIn(member, StationPermission.MEMBER_LIST))));

        assertEquals(200, response.code());
        var scope = ArgumentCaptor.forClass(MemberImportService.UpdateScope.class);
        var options = ArgumentCaptor.forClass(MemberImportService.ImportOptions.class);
        verify(service).importUpdate(anyInt(), any(), any(), any(), any(), any(), options.capture(), scope.capture());
        assertFalse(scope.getValue().editsMembers());
        assertEquals(Set.of(7), scope.getValue().writesOf(42), "a field asked but not looked after is left out");
        assertFalse(options.getValue().writer().management());
        assertNull(options.getValue().knownBy(), "an import of values looks up nobody outside");
    }

    /** Whoever edits members imports values into every field of every member. */
    @Test
    void anEditorImportsValuesIntoEveryField() {
        var service = mock(MemberImportService.class);
        when(service.previewUpdate(anyInt(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new MemberImportService.PreviewResult(List.of(), List.of()));
        var access = mock(FieldAccess.class);
        when(access.editableFieldIds(any())).thenReturn(Set.of(7, 8));
        var importing =
                RouteHarness.serving(new MemberImportRoutes(service, access)).withStations(stationRepo);
        String body = """
                {"csv":"Name\\nHans\\n","separator":";","mappings":[],"ignoredRows":[]}""";

        var response = importing.request(client -> client.post(
                IMPORT + "-update/preview",
                body,
                importing.as(signedIn(member, StationPermission.MEMBER_LIST, StationPermission.MEMBER_EDIT))));

        assertEquals(200, response.code());

        var scope = ArgumentCaptor.forClass(MemberImportService.UpdateScope.class);
        verify(service).previewUpdate(anyInt(), any(), any(), any(), any(), any(), scope.capture());
        assertTrue(scope.getValue().editsMembers());
        assertEquals(Set.of(7, 8), scope.getValue().writesOf(42));
    }

    @Test
    void somebodyWhoDoesNotListMembersImportsNoValues() {
        var response = harness.request(
                client -> client.post(IMPORT + "-update", BODY, harness.as(signedIn(member, StationPermission.LOGIN))));

        assertEquals(403, response.code());
    }

    /** A caretaker learns which fields they may import values into, so the import offers only those. */
    @Test
    void aCaretakerLearnsTheFieldsTheyImportInto() {
        var access = mock(FieldAccess.class);
        when(access.caredFieldIds(any(), eq(true))).thenReturn(Set.of(9, 7));
        var asking = RouteHarness.serving(new MemberImportRoutes(mock(MemberImportService.class), access))
                .withStations(stationRepo);

        var response = asking.request(client ->
                client.get(IMPORT + "-update/fields", asking.as(signedIn(member, StationPermission.MEMBER_LIST))));

        assertEquals(200, response.code());
        var body = json(response);
        assertFalse(body.get("editsMembers").asBoolean());
        assertEquals(7, body.get("fieldIds").get(0).asInt());
        assertEquals(9, body.get("fieldIds").get(1).asInt());
    }
}
