/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.entity.LoanDeposit;
import dev.chojo.ember.feature.lending.service.LoanDepositService;
import dev.chojo.ember.feature.lending.service.LoanDepositService.Settlement;
import dev.chojo.ember.feature.station.entity.StationModule;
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

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * The deposit of a loan to a member or a guest, for the station's lending managers: taking it in once the loan is
 * agreed, and settling it at the return.
 */
@Singleton
public class LendingDepositRoutes implements Routes {
    private final LoanDepositService deposits;

    @Inject
    public LendingDepositRoutes(LoanDepositService deposits) {
        this.deposits = deposits;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/lending/requests/{id}/deposit",
                this::view,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.post(
                prefix + "/lending/requests/{id}/deposit/received",
                this::receive,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
        routes.post(
                prefix + "/lending/requests/{id}/deposit/settle",
                this::settle,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
    }

    @OpenApi(
            path = "/api/v1/lending/requests/{id}/deposit",
            methods = HttpMethod.GET,
            summary = "The deposit of a loan of this station to a member or a guest and what became of it",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = LoanDeposit.class)))
    private void view(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(deposits.of(session.stationId(), pathInt(ctx, "id")));
    }

    @OpenApi(
            path = "/api/v1/lending/requests/{id}/deposit/received",
            methods = HttpMethod.POST,
            summary = "Records that the deposit of an agreed or handed out loan was taken in, or that it was not",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ReceivedBody.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = LoanDeposit.class)))
    private void receive(Context ctx) {
        var session = StationSession.from(ctx);
        var body = ctx.bodyAsClass(ReceivedBody.class);
        ctx.json(deposits.receive(
                session.stationId(), pathInt(ctx, "id"), session.member().id(), body.received()));
    }

    @OpenApi(
            path = "/api/v1/lending/requests/{id}/deposit/settle",
            methods = HttpMethod.POST,
            summary = "Settles a deposit held at the return: all of it back, or a part kept with a reason",
            description = "A kept part is added to the loan's charges while the loan is not invoiced.",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SettleBody.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = Settlement.class)))
    private void settle(Context ctx) {
        var session = StationSession.from(ctx);
        var body = ctx.bodyAsClass(SettleBody.class);
        ctx.json(deposits.settle(
                session.stationId(), pathInt(ctx, "id"), session.member().id(), body.keptCents(), body.reason()));
    }

    /**
     * Whether the deposit was taken in.
     *
     * @param received whether it was
     */
    public record ReceivedBody(boolean received) {}

    /**
     * How a deposit is settled.
     *
     * @param keptCents what is kept, {@code null} or nothing to give all of it back
     * @param reason    why a part is kept, needed where one is
     */
    public record SettleBody(
            @Nullable Integer keptCents, @Nullable String reason) {}
}
