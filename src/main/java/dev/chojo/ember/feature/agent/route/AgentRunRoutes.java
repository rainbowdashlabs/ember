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
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.agent.entity.AgentLimit;
import dev.chojo.ember.feature.agent.entity.AgentRun;
import dev.chojo.ember.feature.agent.entity.AgentRunStatus;
import dev.chojo.ember.feature.agent.entity.AgentStep;
import dev.chojo.ember.feature.agent.entity.AgentStepKind;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.entity.AgentUsageMonth;
import dev.chojo.ember.feature.agent.route.AgentActionRoutes.AgentActionResponse;
import dev.chojo.ember.feature.agent.service.AgentRunService;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.queryInt;

/**
 * A member's own runs of the AI agent: the list, one run with the steps of its trace as it goes on, stopping one, and
 * what the agent used at the station per month. Starting a run belongs to each toolset's own route.
 */
@Singleton
public class AgentRunRoutes implements Routes {
    private final AgentRunService runs;

    @Inject
    public AgentRunRoutes(AgentRunService runs) {
        this.runs = runs;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/agent/runs", this::list, StationPermission.LOGIN);
        routes.get(prefix + "/agent/runs/{id}", this::view, StationPermission.LOGIN);
        routes.post(prefix + "/agent/runs/{id}/stop", this::stop, StationPermission.LOGIN);
        routes.get(prefix + "/agent/usage", this::usage, StationPermission.TEST_CATALOG_EDIT, StationModule.QUIZ);
    }

    @OpenApi(
            path = "/api/v1/agent/runs",
            methods = HttpMethod.GET,
            summary = "List the caller's latest runs of the AI agent",
            tags = {"AI agent"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AgentRunResponse[].class)))
    private void list(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(runs.list(session.member().id()).stream()
                .map(AgentRunResponse::of)
                .toList());
    }

    @OpenApi(
            path = "/api/v1/agent/runs/{id}",
            methods = HttpMethod.GET,
            summary = "Read one of the caller's runs with the steps of its trace",
            description = "Polled while the run goes on. With after, only the steps behind that position are sent.",
            tags = {"AI agent"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = @OpenApiParam(name = "after", type = Integer.class),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = AgentRunDetailResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void view(Context ctx) {
        var session = StationSession.from(ctx);
        Integer after = queryInt(ctx, "after", GeneralRefusal.DOES_NOT_FIT);
        var view = runs.view(session.stationId(), session.member().id(), pathInt(ctx, "id"), after == null ? 0 : after);
        ctx.json(new AgentRunDetailResponse(
                AgentRunResponse.of(view.run()),
                view.run().input(),
                view.steps().stream().map(AgentStepResponse::of).toList(),
                view.actions().stream().map(AgentActionResponse::of).toList()));
    }

    @OpenApi(
            path = "/api/v1/agent/runs/{id}/stop",
            methods = HttpMethod.POST,
            summary = "Stop one of the caller's runs at its next step",
            tags = {"AI agent"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = AgentRunResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void stop(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(AgentRunResponse.of(
                runs.stop(session.stationId(), session.member().id(), pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/agent/usage",
            methods = HttpMethod.GET,
            summary = "What the AI agent used at the station in its latest months",
            tags = {"AI agent"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AgentUsageMonth[].class)))
    private void usage(Context ctx) {
        ctx.json(runs.usage(StationSession.from(ctx).stationId()));
    }

    /**
     * A run as a list shows it.
     *
     * @param vendor the provider it talked to, or {@code null} for one this instance no longer knows
     */
    public record AgentRunResponse(
            int id,
            AgentToolset toolset,
            AgentRunStatus status,
            Set<AgentLimit> limits,
            String summary,
            @Nullable AiVendor vendor,
            String model,
            long inputTokens,
            long outputTokens,
            Instant startedAt,
            @Nullable Instant finishedAt) {

        static AgentRunResponse of(AgentRun run) {
            return new AgentRunResponse(
                    run.id(),
                    run.toolset(),
                    run.status(),
                    run.limits(),
                    run.summary(),
                    run.vendor(),
                    run.model(),
                    run.inputTokens(),
                    run.outputTokens(),
                    run.startedAt(),
                    run.finishedAt());
        }
    }

    /**
     * A run with what it was asked and the steps a poll has not seen yet.
     *
     * @param input what the member asked for in the start dialog
     * @param steps   the steps after the position the poll named, in order
     * @param actions every change the run asked for, in the order of its trace, whatever the poll named
     */
    public record AgentRunDetailResponse(
            AgentRunResponse run, JsonNode input, List<AgentStepResponse> steps, List<AgentActionResponse> actions) {}

    /**
     * One step of a run's trace.
     *
     * @param tool    the tool the step belongs to, or {@code null} for text and failures of the model
     * @param details what the run page shows of the step, shaped by its kind and tool
     */
    public record AgentStepResponse(
            int position, AgentStepKind kind, @Nullable String tool, JsonNode details, Instant createdAt) {

        static AgentStepResponse of(AgentStep step) {
            return new AgentStepResponse(step.position(), step.kind(), step.tool(), step.details(), step.createdAt());
        }
    }
}
