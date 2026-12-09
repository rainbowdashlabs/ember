/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federationgroup.transport.GroupAnswer;
import dev.chojo.ember.feature.federationgroup.transport.GroupCall;
import dev.chojo.ember.feature.federationgroup.transport.GroupCallDesk;
import dev.chojo.ember.feature.federationgroup.transport.GroupHandovers;
import dev.chojo.ember.feature.federationgroup.transport.GroupPairConfirmer;
import dev.chojo.ember.feature.federationgroup.transport.GroupRosterInbox;
import dev.chojo.ember.feature.federationgroup.transport.SignedRoster;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The two public routes instances exchange group calls and rosters on, reached without a session. */
class GroupTransportRoutesTest {
    private static final String CALL = """
            {"groupUid":"00000000-0000-0000-0000-000000000001","stationUid":"00000000-0000-0000-0000-000000000002",
             "action":"PULL","payload":"","issuedAt":"2026-12-09T10:00:00Z","nonce":"n","instanceKey":null,
             "stationSignature":"s","instanceSignature":null}""";
    private static final String ROSTER = """
            {"payload":"{}","signature":"s"}""";

    private final GroupCallDesk desk = mock(GroupCallDesk.class);
    private final GroupRosterInbox inbox = mock(GroupRosterInbox.class);
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        harness = RouteHarness.serving(
                new GroupTransportRoutes(desk, inbox, mock(GroupPairConfirmer.class), mock(GroupHandovers.class)));
    }

    @Test
    void aCallIsAnsweredWithTheRoster() {
        when(desk.handle(any(GroupCall.class))).thenReturn(new GroupAnswer(new SignedRoster("{}", "sealed"), null));

        var answer = harness.request(client -> client.post(PREFIX + "/public/federation-groups/call", body(CALL)));

        assertEquals(200, answer.code());
        assertEquals("sealed", json(answer).path("roster").path("signature").asString());
    }

    @Test
    void aRefusedCallCarriesItsCode() {
        when(desk.handle(any(GroupCall.class))).thenThrow(FederationRefusal.GROUP_NOT_A_MEMBER.raise());

        var answer = harness.request(client -> client.post(PREFIX + "/public/federation-groups/call", body(CALL)));

        assertEquals(FederationRefusal.GROUP_NOT_A_MEMBER, refusalOf(answer));
    }

    @Test
    void aRosterIsTakenOrRefused() {
        when(inbox.receive(any(SignedRoster.class))).thenReturn(GroupRosterInbox.RosterIntake.TAKEN);
        var taken = harness.request(client -> client.post(PREFIX + "/public/federation-groups/roster", body(ROSTER)));
        assertEquals("TAKEN", json(taken).path("intake").asString());

        when(inbox.receive(any(SignedRoster.class))).thenThrow(FederationRefusal.GROUP_ROSTER_NOT_GOOD.raise());
        var refused = harness.request(client -> client.post(PREFIX + "/public/federation-groups/roster", body(ROSTER)));
        assertEquals(FederationRefusal.GROUP_ROSTER_NOT_GOOD, refusalOf(refused));
    }
}
