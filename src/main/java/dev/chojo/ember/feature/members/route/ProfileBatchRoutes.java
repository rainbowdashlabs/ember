/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.members.service.ProfileBatchService;
import dev.chojo.ember.feature.members.service.ProfileBatchService.BatchProblem;
import dev.chojo.ember.feature.members.service.ProfileBatchService.BatchValue;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * The answers of many members written at once.
 *
 * <p>The route opens to whoever lists members, since a caretaker holds no more than that. Which values a writer
 * may store is decided for each member by {@link ProfileBatchService}.
 */
@Singleton
public class ProfileBatchRoutes implements Routes {
    private final ProfileBatchService batches;

    @Inject
    public ProfileBatchRoutes(ProfileBatchService batches) {
        this.batches = batches;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.put(prefix + "/member-profiles", this::write, StationPermission.MEMBER_LIST);
    }

    @OpenApi(
            path = "/api/v1/member-profiles",
            methods = HttpMethod.PUT,
            summary = "Store answers of many members to the station's fields",
            description = "Every value is stored on its own terms: the answer lists those that were not, each with"
                    + " the reason, and all others are stored.",
            tags = {"Profile Fields"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ProfileBatchRequest.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = ProfileBatchResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void write(Context ctx) {
        var request = ctx.bodyAsClass(ProfileBatchRequest.class);
        var values = Stream.ofNullable(request.values())
                .flatMap(List::stream)
                .filter(Objects::nonNull)
                .toList();
        ctx.json(new ProfileBatchResponse(batches.write(StationSession.from(ctx), values)));
    }

    /** The values to store. */
    public record ProfileBatchRequest(List<BatchValue> values) {}

    /** The values that were not stored; every other one is. */
    public record ProfileBatchResponse(List<BatchProblem> problems) {}
}
