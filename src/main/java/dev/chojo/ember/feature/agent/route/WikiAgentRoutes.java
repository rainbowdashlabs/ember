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
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.entity.WikiAgentRequest;
import dev.chojo.ember.feature.agent.route.AgentRunRoutes.AgentRunResponse;
import dev.chojo.ember.feature.agent.service.AgentConventionService;
import dev.chojo.ember.feature.agent.service.AgentConventionService.Convention;
import dev.chojo.ember.feature.agent.service.WikiAgentService;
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
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * Starts the AI agent that drafts wiki articles, and reads and sets the station's default convention document for
 * it. The default is read by whoever may start the agent and set by whoever holds the station's AI settings.
 */
@Singleton
public class WikiAgentRoutes implements Routes {
    private final WikiAgentService wiki;
    private final AgentConventionService conventions;

    @Inject
    public WikiAgentRoutes(WikiAgentService wiki, AgentConventionService conventions) {
        this.wiki = wiki;
        this.conventions = conventions;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(prefix + "/agent/wiki", this::start, StationPermission.AI_AGENT_WIKI, StationModule.KNOWLEDGE_BASE);
        routes.get(
                prefix + "/agent/conventions/wiki",
                this::convention,
                StationPermission.AI_AGENT_WIKI,
                StationModule.KNOWLEDGE_BASE);
        routes.put(
                prefix + "/agent/conventions/wiki",
                this::setConvention,
                StationPermission.STATION_AI,
                StationModule.KNOWLEDGE_BASE);
    }

    @OpenApi(
            path = "/api/v1/agent/wiki",
            methods = HttpMethod.POST,
            summary = "Start the AI agent that drafts a wiki article, new or as an update of one",
            description = "The run works in the background as the caller; poll it under /agent/runs/{id}. The draft "
                    + "waits there for the caller to confirm it.",
            tags = {"AI agent"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = WikiAgentRequest.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = AgentRunResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "403", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "503", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void start(Context ctx) {
        var run = wiki.start(StationSession.from(ctx), ctx.bodyAsClass(WikiAgentRequest.class));
        ctx.status(HttpStatus.CREATED).json(AgentRunResponse.of(run));
    }

    @OpenApi(
            path = "/api/v1/agent/conventions/wiki",
            methods = HttpMethod.GET,
            summary = "The station's default convention document for the wiki writer, as far as the caller may read it",
            tags = {"AI agent"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ConventionResponse.class)))
    private void convention(Context ctx) {
        ctx.json(ConventionResponse.of(conventions.defaultFor(StationSession.from(ctx), AgentToolset.WIKI)));
    }

    @OpenApi(
            path = "/api/v1/agent/conventions/wiki",
            methods = HttpMethod.PUT,
            summary = "Set or clear the station's default convention document for the wiki writer",
            tags = {"AI agent"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ConventionRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ConventionResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void setConvention(Context ctx) {
        var request = ctx.bodyAsClass(ConventionRequest.class);
        ctx.json(ConventionResponse.of(conventions.set(StationSession.from(ctx), AgentToolset.WIKI, request.ref())));
    }

    /**
     * The default convention to set.
     *
     * @param ref the document as a ref like {@code wiki:12}, or {@code null} to clear the default
     */
    public record ConventionRequest(@Nullable String ref) {}

    /**
     * A default convention document.
     *
     * @param ref   the document as a ref, or {@code null} when none is set or the caller may not read it
     * @param title its title, or {@code null} with the ref
     */
    public record ConventionResponse(
            @Nullable String ref, @Nullable String title) {

        static ConventionResponse of(Optional<Convention> convention) {
            return convention
                    .map(found -> new ConventionResponse(found.ref(), found.title()))
                    .orElse(new ConventionResponse(null, null));
        }
    }
}
