/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.feature.federationgroup.transport.GroupAnswer;
import dev.chojo.ember.feature.federationgroup.transport.GroupCall;
import dev.chojo.ember.feature.federationgroup.transport.GroupCallDesk;
import dev.chojo.ember.feature.federationgroup.transport.GroupHostClient;
import dev.chojo.ember.feature.federationgroup.transport.GroupRosterInbox;
import dev.chojo.ember.feature.federationgroup.transport.SignedRoster;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Where instances exchange what concerns federation groups: a station's calls to the instance hosting a
 * group, and the rosters a host hands its member instances.
 *
 * <p>They sit beside the requests to federate, not under {@code /remote}: a station asking to join has no
 * partnership yet, and a member's pairs may still wait for their first answer. What stands in for a partner
 * session is the signatures inside each body. Only an instance that knows these routes can take part in a
 * group; an older one answers them with {@code 404}, which shows the station asking that the other side is too
 * old.
 */
@Singleton
public class GroupTransportRoutes implements Routes {
    private final GroupCallDesk desk;
    private final GroupRosterInbox inbox;

    @Inject
    public GroupTransportRoutes(GroupCallDesk desk, GroupRosterInbox inbox) {
        this.desk = desk;
        this.inbox = inbox;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(prefix + GroupHostClient.CALL, this::call);
        routes.post(prefix + GroupHostClient.ROSTER, this::roster);
    }

    /**
     * Answers the response a roster handed over gets.
     *
     * @param intake what taking it did
     */
    public record RosterReceipt(GroupRosterInbox.RosterIntake intake) {}

    /** A station of another instance calls a group this instance hosts. */
    @OpenApi(
            path = "/api/v1/public/federation-groups/call",
            methods = HttpMethod.POST,
            summary = "Take a signed call of a station about a federation group this instance hosts",
            tags = {"Federation"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = GroupCall.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = GroupAnswer.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void call(Context ctx) {
        ctx.json(desk.handle(ctx.bodyAsClass(GroupCall.class)));
    }

    /** The host of a group hands this instance the group's roster. */
    @OpenApi(
            path = "/api/v1/public/federation-groups/roster",
            methods = HttpMethod.POST,
            summary = "Take the sealed roster of a federation group hosted by another instance",
            tags = {"Federation"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SignedRoster.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = RosterReceipt.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void roster(Context ctx) {
        ctx.json(new RosterReceipt(inbox.receive(ctx.bodyAsClass(SignedRoster.class))));
    }
}
