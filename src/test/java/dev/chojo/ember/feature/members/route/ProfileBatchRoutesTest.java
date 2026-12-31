/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.feature.members.service.ProfileBatchService;
import dev.chojo.ember.feature.members.service.ProfileBatchService.BatchProblem;
import dev.chojo.ember.feature.members.service.ProfileBatchService.BatchProblemKind;
import dev.chojo.ember.feature.members.service.ProfileBatchService.BatchValue;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The answers of many members written at once, over HTTP. */
class ProfileBatchRoutesTest {
    private static final int STATION_ID = 3;

    private final ProfileBatchService batches = mock(ProfileBatchService.class);
    private final RouteHarness harness = RouteHarness.serving(new ProfileBatchRoutes(batches));

    @Test
    void theValuesNotStoredAreAnsweredWithTheirReason() {
        var refused = new BatchProblem(
                7,
                21,
                BatchProblemKind.REFUSED,
                null,
                ErrorResponseWrapper.of(MemberRefusal.PROFILE_FIELD_NOT_WRITABLE));
        when(batches.write(any(), eq(List.of(new BatchValue(7, 21, null, "\"38\"")))))
                .thenReturn(List.of(refused));

        var answer = harness.request(client -> client.put(
                PREFIX + "/member-profiles",
                body("{\"values\": [{\"memberId\": 7, \"fieldId\": 21, \"before\": null, \"value\": \"\\\"38\\\"\"}]}"),
                harness.as(TestSessions.member(STATION_ID, StationPermission.MEMBER_LIST))));

        assertEquals(200, answer.code());
        var problem = json(answer).path("problems").path(0);
        assertEquals(7, problem.path("memberId").asInt());
        assertEquals("REFUSED", problem.path("kind").asString());
        assertEquals(
                MemberRefusal.PROFILE_FIELD_NOT_WRITABLE.code(),
                problem.path("refusal").path("code").asString());
    }

    @Test
    void anEmptyEntryIsLeftOut() {
        when(batches.write(any(), eq(List.of()))).thenReturn(List.of());

        var answer = harness.request(client -> client.put(
                PREFIX + "/member-profiles",
                body("{\"values\": [null]}"),
                harness.as(TestSessions.member(STATION_ID, StationPermission.MEMBER_LIST))));

        assertEquals(200, answer.code());
        verify(batches).write(any(), eq(List.of()));
    }

    @Test
    void somebodyWhoMayNotListMembersWritesNone() {
        var answer = harness.request(client -> client.put(
                PREFIX + "/member-profiles",
                body("{\"values\": []}"),
                harness.as(TestSessions.member(STATION_ID, StationPermission.USER))));

        assertEquals(403, answer.code());
    }
}
