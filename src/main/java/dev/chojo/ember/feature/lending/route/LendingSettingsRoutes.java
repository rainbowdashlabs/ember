/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.service.LendingDeposits;
import dev.chojo.ember.feature.lending.service.LendingPeriods;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

/**
 * How the station lends in general, whoever borrows: the longest one of its loans may last. Read and set by its
 * lending managers.
 */
@Singleton
public class LendingSettingsRoutes implements Routes {

    private final LendingPeriods periods;
    private final LendingDeposits deposits;

    @Inject
    public LendingSettingsRoutes(LendingPeriods periods, LendingDeposits deposits) {
        this.periods = periods;
        this.deposits = deposits;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String path = prefix + "/lending/settings";
        routes.get(path, this::view, StationPermission.INVENTORY_LENDING_MANAGER, StationModule.INVENTORY_LENDING);
        routes.put(path, this::set, StationPermission.INVENTORY_LENDING_MANAGER, StationModule.INVENTORY_LENDING);
    }

    @OpenApi(
            path = "/api/v1/lending/settings",
            methods = HttpMethod.GET,
            summary = "How the station lends in general: the longest one of its loans may last and the most deposit "
                    + "one loan to a member asks",
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = LendingSettingsView.class)))
    private void view(Context ctx) {
        int stationId = StationSession.from(ctx).stationId();
        ctx.json(new LendingSettingsView(periods.stationDays(stationId), deposits.memberCap(stationId)));
    }

    @OpenApi(
            path = "/api/v1/lending/settings",
            methods = HttpMethod.PUT,
            summary =
                    "Sets the longest one of the station's loans may last and the most deposit one loan to a member asks",
            description =
                    "From 1 to 365 days. An offer may set its own bound in its terms. A missing deposit cap means no cap.",
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = LendingSettingsChange.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = LendingSettingsView.class)))
    private void set(Context ctx) {
        int stationId = StationSession.from(ctx).stationId();
        var change = ctx.bodyAsClass(LendingSettingsChange.class);
        Integer cap = LendingDeposits.checkedCap(change.memberDepositCapCents());
        int days = periods.setStationDays(stationId, change.longestDays());
        ctx.json(new LendingSettingsView(days, deposits.setMemberCap(stationId, cap)));
    }

    /**
     * How the station lends in general.
     *
     * @param longestDays           how many days one loan may last at most, unless an offer sets its own bound
     * @param memberDepositCapCents the most deposit one loan to a member asks, in cents, or {@code null} for no cap
     */
    public record LendingSettingsView(
            int longestDays, @Nullable Integer memberDepositCapCents) {}

    /**
     * The settings as written.
     *
     * @param longestDays           how many days one loan may last at most
     * @param memberDepositCapCents the most deposit one loan to a member asks, in cents, or {@code null} for no cap
     */
    public record LendingSettingsChange(
            @Nullable Integer longestDays, @Nullable Integer memberDepositCapCents) {}
}
