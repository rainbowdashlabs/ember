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
import dev.chojo.ember.feature.members.service.MemberImportService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Reading a member list into headings and rows, which writes nothing and is open to whoever lists members. */
class MemberImportRoutesTest extends RepositoryTestBase {
    private static final String PARSE = PREFIX + "/members/import/parse";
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

    @Test
    void somebodyWhoDoesNotListMembersHasNothingRead() {
        var response = harness.request(
                client -> client.post(PARSE, BODY, harness.as(signedIn(member, StationPermission.LOGIN))));

        assertEquals(403, response.code());
    }
}
