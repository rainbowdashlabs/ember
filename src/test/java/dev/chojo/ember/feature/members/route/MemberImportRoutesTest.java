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
import dev.chojo.ember.feature.members.service.MemberImportRows;
import dev.chojo.ember.feature.members.service.MemberImportService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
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
        harness = RouteHarness.serving(new MemberImportRoutes(service)).withStations(stationRepo);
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
        var importing = RouteHarness.serving(new MemberImportRoutes(service)).withStations(stationRepo);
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
}
