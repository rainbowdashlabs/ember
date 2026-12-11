/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.FileResponse;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.service.FederatedFinanceGuards;
import dev.chojo.ember.feature.finance.service.FederatedFinanceService;
import dev.chojo.ember.feature.finance.service.FederatedFinanceService.Forwarding;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.UUID;

import static dev.chojo.ember.api.RouteSupport.pathUuid;

/**
 * The calls a member makes on an account a partner station shares with their station, forwarded to the station
 * keeping it. Every call the partner offers below a shared account is reached under the same address here, with
 * {@code /remote/finance} standing for {@code /federated/finance/{stationUid}}, and takes and answers what the
 * station's own route of the same name does. Which calls those are, and what a member needs for each, is listed in
 * {@link FederatedFinanceService}; the address of the account itself, its settings and the two uploads are
 * answered by {@link FederatedFinanceRoutes}, registered before these.
 */
@Singleton
public class FederatedFinanceForwarder implements Routes {
    private static final String PATH = "/federated/finance/{stationUid}/accounts/{accountUid}/<call>";
    private static final String DESCRIBED = "/api/v1/federated/finance/{stationUid}/accounts/{accountUid}/{call}";
    private static final String DESCRIPTION = "The call of the same name below the station's own account,"
            + " forwarded to the station keeping the shared account; it takes and answers the same.";

    private final FederatedFinanceService finance;
    private final FederatedFinanceGuards guards;

    @Inject
    public FederatedFinanceForwarder(FederatedFinanceService finance, FederatedFinanceGuards guards) {
        this.finance = finance;
        this.guards = guards;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        var login = StationPermission.LOGIN;
        var module = StationModule.FINANCE;
        routes.get(prefix + PATH, this::forward, login, module);
        routes.post(prefix + PATH, this::forward, login, module);
        routes.put(prefix + PATH, this::forward, login, module);
        routes.delete(prefix + PATH, this::forward, login, module);
    }

    @OpenApi(
            path = DESCRIBED,
            methods = HttpMethod.GET,
            summary = "Read something of a shared account at the station keeping it",
            description = DESCRIPTION,
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "call", type = String.class, required = true)
            },
            responses = @OpenApiResponse(status = "200"))
    @OpenApi(
            path = DESCRIBED,
            methods = HttpMethod.POST,
            summary = "Add or do something on a shared account at the station keeping it",
            description = DESCRIPTION,
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "call", type = String.class, required = true)
            },
            responses = @OpenApiResponse(status = "200"))
    @OpenApi(
            path = DESCRIBED,
            methods = HttpMethod.PUT,
            summary = "Change something on a shared account at the station keeping it",
            description = DESCRIPTION,
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "call", type = String.class, required = true)
            },
            responses = @OpenApiResponse(status = "200"))
    @OpenApi(
            path = DESCRIBED,
            methods = HttpMethod.DELETE,
            summary = "Remove or take back something on a shared account at the station keeping it",
            description = DESCRIPTION,
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "call", type = String.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void forward(Context ctx) {
        var session = StationSession.from(ctx);
        var forwarding = finance.forward(
                session,
                guards.requireSharingStation(session, pathUuid(ctx, "stationUid")),
                pathUuid(ctx, "accountUid"),
                ctx.method(),
                ctx.pathParam("call"),
                ctx.queryParamMap(),
                ctx::bodyAsClass);
        switch (forwarding) {
            case Forwarding.Answer answer -> ctx.status(answer.status()).json(answer.body());
            case Forwarding.File file ->
                FileResponse.send(
                        ctx,
                        file.file().mimeType(),
                        file.file().fileName(),
                        file.file().data());
            case Forwarding.Nothing nothing -> ctx.status(HttpStatus.NO_CONTENT);
        }
    }
}
