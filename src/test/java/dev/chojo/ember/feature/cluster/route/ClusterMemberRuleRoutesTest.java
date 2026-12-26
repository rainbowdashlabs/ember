/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.cluster.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.ClusterPermission;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.feature.cluster.entity.Cluster;
import dev.chojo.ember.feature.cluster.service.ClusterMemberManagementService;
import dev.chojo.ember.feature.cluster.service.ClusterService;
import dev.chojo.ember.feature.members.service.MemberRuleEditService;
import dev.chojo.ember.feature.station.entity.Station;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The association's member list filtered by a rule over HTTP, for whoever may manage its members. */
class ClusterMemberRuleRoutesTest {
    private static final int CLUSTER_ID = 5;
    private static final String RULE = """
            {"rule": {"kind": "ALL", "children": [
              {"kind": "CHECK", "children": [], "subject": "USER_TYPE", "operator": "ONE_OF",
               "value": {"userTypes": ["MEMBER"]}}
            ]}}""";

    private MemberRuleEditService ruleEdits;
    private List<Station> stations;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        var clusters = mock(ClusterService.class);
        var cluster = mock(Cluster.class);
        when(cluster.id()).thenReturn(CLUSTER_ID);
        when(clusters.findById(CLUSTER_ID)).thenReturn(Optional.of(cluster));
        var management = mock(ClusterMemberManagementService.class);
        var first = mock(Station.class);
        when(first.id()).thenReturn(3);
        var second = mock(Station.class);
        when(second.id()).thenReturn(4);
        stations = List.of(first, second);
        when(management.reachableStations(CLUSTER_ID)).thenReturn(stations);
        ruleEdits = mock(MemberRuleEditService.class);
        harness = RouteHarness.serving(new ClusterMemberRuleRoutes(clusters, management, ruleEdits));
    }

    @Test
    void aRuleIsMatchedAcrossTheAssociationsStationsForItsMemberManagers() {
        when(ruleEdits.matchAcrossAssociation(eq(CLUSTER_ID), eq(stations), any()))
                .thenReturn(List.of(11, 12));
        when(ruleEdits.associationFields(CLUSTER_ID)).thenReturn(List.of());
        var manager = TestSessions.clusterMember(CLUSTER_ID, ClusterPermission.CLUSTER_MEMBER_MANAGER);
        var reader = TestSessions.clusterMember(CLUSTER_ID, ClusterPermission.CLUSTER_MEMBER_READ);

        harness.run((server, client) -> {
            var matched = json(client.post(PREFIX + "/cluster/members/manage/match", body(RULE), harness.as(manager)));
            assertEquals(11, matched.path("memberIds").get(0).asInt());
            assertEquals(12, matched.path("memberIds").get(1).asInt());
            assertEquals(
                    6,
                    json(client.get(PREFIX + "/cluster/members/manage/rule-catalog", harness.as(manager)))
                            .path("maxDepth")
                            .asInt());
            assertEquals(
                    403,
                    client.post(PREFIX + "/cluster/members/manage/match", body(RULE), harness.as(reader))
                            .code());
            assertEquals(
                    403,
                    client.get(PREFIX + "/cluster/members/manage/rule-catalog", harness.as(reader))
                            .code());
        });
    }

    @Test
    void aStationLocalCheckIsRefusedWithItsReason() {
        when(ruleEdits.matchAcrossAssociation(eq(CLUSTER_ID), any(), any()))
                .thenThrow(MemberRefusal.RULE_STATION_LOCAL_ON_ASSOCIATION.raise());
        var manager = TestSessions.clusterMember(CLUSTER_ID, ClusterPermission.CLUSTER_MEMBER_MANAGER);

        harness.run((server, client) -> assertEquals(
                MemberRefusal.RULE_STATION_LOCAL_ON_ASSOCIATION,
                refusalOf(client.post(PREFIX + "/cluster/members/manage/match", body(RULE), harness.as(manager)))));
    }
}
