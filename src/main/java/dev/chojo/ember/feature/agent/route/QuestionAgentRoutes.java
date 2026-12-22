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
import dev.chojo.ember.feature.agent.entity.QuestionAgentRequest;
import dev.chojo.ember.feature.agent.route.AgentRunRoutes.AgentRunResponse;
import dev.chojo.ember.feature.agent.service.QuestionAgentService;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Starts the AI agent that reads the wiki and proposes questions for a catalog. */
@Singleton
public class QuestionAgentRoutes implements Routes {
    private final QuestionAgentService questions;

    @Inject
    public QuestionAgentRoutes(QuestionAgentService questions) {
        this.questions = questions;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(
                prefix + "/agent/questions",
                this::start,
                StationPermission.AI_AGENT_QUESTIONS,
                StationModule.QUIZ,
                StationModule.KNOWLEDGE_BASE);
    }

    @OpenApi(
            path = "/api/v1/agent/questions",
            methods = HttpMethod.POST,
            summary = "Start the AI agent that proposes questions for a catalog from the wiki",
            description = "The run works in the background as the caller; poll it under /agent/runs/{id}.",
            tags = {"AI agent"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuestionAgentRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = AgentRunResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "503", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void start(Context ctx) {
        var run = questions.start(StationSession.from(ctx), ctx.bodyAsClass(QuestionAgentRequest.class));
        ctx.status(HttpStatus.CREATED).json(AgentRunResponse.of(run));
    }
}
