/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.agent.entity.AgentAction;
import dev.chojo.ember.feature.agent.entity.AgentActionState;
import dev.chojo.ember.feature.agent.entity.AgentRun;
import dev.chojo.ember.feature.agent.service.AgentActionService;
import dev.chojo.ember.feature.agent.service.AgentRunService;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.time.Instant;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * Confirming and rejecting the changes write tools asked for in one of the caller's runs. What a change needs to be
 * carried out is checked by its tool, with the caller's permissions at the moment of confirming.
 */
@Singleton
public class AgentActionRoutes implements Routes {
    private final AgentRunService runs;
    private final AgentActionService actions;

    @Inject
    public AgentActionRoutes(AgentRunService runs, AgentActionService actions) {
        this.runs = runs;
        this.actions = actions;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(prefix + "/agent/runs/{id}/actions/{position}/confirm", this::confirm, StationPermission.LOGIN);
        routes.post(prefix + "/agent/runs/{id}/actions/{position}/reject", this::reject, StationPermission.LOGIN);
    }

    @OpenApi(
            path = "/api/v1/agent/runs/{id}/actions/{position}/confirm",
            methods = HttpMethod.POST,
            summary = "Carry out a change the AI agent asked for in one of the caller's runs",
            description = "Without a payload the change is carried out as the agent asked for it.",
            tags = {"AI agent"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "position", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = AgentActionConfirmation.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = AgentActionResponse.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void confirm(Context ctx) {
        var session = StationSession.from(ctx);
        var confirmation = ctx.body().isBlank() ? null : ctx.bodyAsClass(AgentActionConfirmation.class);
        var action = actions.confirm(
                session,
                ownRun(ctx, session),
                pathInt(ctx, "position"),
                confirmation == null ? null : confirmation.payload());
        ctx.json(AgentActionResponse.of(action));
    }

    /** The caller's own run the address names, refused as not here for a run of another member or station. */
    private AgentRun ownRun(Context ctx, StationSession session) {
        return runs.ownRun(session.stationId(), session.member().id(), pathInt(ctx, "id"));
    }

    @OpenApi(
            path = "/api/v1/agent/runs/{id}/actions/{position}/reject",
            methods = HttpMethod.POST,
            summary = "Turn down a change the AI agent asked for in one of the caller's runs",
            tags = {"AI agent"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "position", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = AgentActionResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void reject(Context ctx) {
        var action = actions.reject(ownRun(ctx, StationSession.from(ctx)), pathInt(ctx, "position"));
        ctx.json(AgentActionResponse.of(action));
    }

    /**
     * The member's confirmation of a change.
     *
     * @param payload the change as the member edited it, shaped as the tool recorded it, or {@code null} to carry it
     *                out as asked for
     */
    public record AgentActionConfirmation(@Nullable JsonNode payload) {}

    /**
     * A change a write tool asked for, as the run page shows it.
     *
     * @param position  the position of the step that holds it
     * @param tool      the tool that asked for it, which decides how the page previews and edits it
     * @param payload   the change as asked for, or as carried out
     * @param result    what carrying it out produced, or {@code null} until it is confirmed
     * @param decidedAt when it was confirmed or rejected, or {@code null} while it waits
     */
    public record AgentActionResponse(
            int position,
            String tool,
            JsonNode payload,
            AgentActionState state,
            @Nullable JsonNode result,
            @Nullable Instant decidedAt) {

        static AgentActionResponse of(AgentAction action) {
            return new AgentActionResponse(
                    action.position(),
                    action.tool(),
                    action.payload(),
                    action.state(),
                    action.result(),
                    action.decidedAt());
        }
    }
}
