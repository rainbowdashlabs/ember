/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.service.OutboundHttp;
import dev.chojo.ember.feature.federation.service.OutboundHttp.JsonPost;
import dev.chojo.ember.feature.federation.service.OutboundHttp.PostFailure;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The calls to a group's host as they come back: answers read, named refusals passed on, the rest unreachable. */
class GroupHostClientTest {
    private final OutboundHttp outbound = mock(OutboundHttp.class);
    private final GroupHostClient client = new GroupHostClient(outbound);
    private final GroupCall call = new GroupCall(
            UUID.randomUUID(), UUID.randomUUID(), GroupAction.PULL, "", Instant.now(), "nonce", null, "sig", null);

    private void answers(JsonPost post) {
        when(outbound.postJson(anyString(), anyString(), any())).thenReturn(post);
    }

    private static FederationRefusal refusalOf(Runnable call) {
        return (FederationRefusal)
                assertThrows(RefusalResponse.class, call::run).refusal();
    }

    @Test
    void anAnswerIsRead() {
        answers(new JsonPost.Answered(200, "{\"roster\":{\"payload\":\"{}\",\"signature\":\"s\"},\"data\":null}"));

        var answer = client.call("https://host.example", call);

        assertEquals(new SignedRoster("{}", "s"), answer.roster());
    }

    @Test
    void aRefusalTheHostNamesIsPassedOn() {
        answers(new JsonPost.Answered(403, "{\"code\":\"X-107\"}"));

        assertEquals(
                FederationRefusal.GROUP_STATION_REMOVED, refusalOf(() -> client.call("https://host.example", call)));
    }

    @Test
    void everythingElseReadsAsAnUnreachableHost() {
        answers(new JsonPost.Answered(500, "oops"));
        assertEquals(
                FederationRefusal.GROUP_HOST_UNREACHABLE, refusalOf(() -> client.call("https://host.example", call)));

        answers(new JsonPost.Answered(400, "{\"code\":\"M-001\"}"));
        assertEquals(
                FederationRefusal.GROUP_HOST_UNREACHABLE, refusalOf(() -> client.call("https://host.example", call)));

        answers(new JsonPost.Answered(200, "not json"));
        assertEquals(
                FederationRefusal.GROUP_HOST_UNREACHABLE, refusalOf(() -> client.call("https://host.example", call)));

        answers(new JsonPost.Failed(PostFailure.TIMED_OUT));
        assertEquals(
                FederationRefusal.GROUP_HOST_UNREACHABLE, refusalOf(() -> client.call("https://host.example", call)));
    }

    @Test
    void aHandoverWithoutTheRouteIsNotTakenAndAFailureMayPass() {
        var transfer = new GroupTransfer(null, new SignedRoster("{}", "s"));

        answers(new JsonPost.Answered(404, "Not Found"));
        assertEquals(
                FederationRefusal.GROUP_HANDOVER_NOT_TAKEN,
                refusalOf(() -> client.transfer("https://next.example", transfer)));
        answers(new JsonPost.Answered(403, "{\"code\":\"X-130\"}"));
        assertEquals(
                FederationRefusal.GROUP_ROSTER_NOT_GOOD,
                refusalOf(() -> client.transfer("https://next.example", transfer)));
        answers(new JsonPost.Answered(503, ""));
        assertEquals(
                FederationRefusal.GROUP_HOST_UNREACHABLE,
                refusalOf(() -> client.transfer("https://next.example", transfer)));
    }

    @Test
    void aDeliveryIsTakenRefusedOrWorthAnotherTry() {
        var roster = new SignedRoster("{}", "s");

        answers(new JsonPost.Answered(200, "{}"));
        assertEquals(GroupHostClient.Delivery.TAKEN, client.deliver("https://member.example", roster));
        answers(new JsonPost.Answered(403, "{}"));
        assertEquals(GroupHostClient.Delivery.REFUSED, client.deliver("https://member.example", roster));
        answers(new JsonPost.Answered(503, ""));
        assertEquals(GroupHostClient.Delivery.FAILED, client.deliver("https://member.example", roster));
        answers(new JsonPost.Failed(PostFailure.UNREACHABLE));
        assertEquals(GroupHostClient.Delivery.FAILED, client.deliver("https://member.example", roster));
    }
}
