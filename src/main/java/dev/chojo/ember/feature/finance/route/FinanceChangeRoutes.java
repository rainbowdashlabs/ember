/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.service.FinanceBookingGuards;
import dev.chojo.ember.feature.finance.service.FinanceChangeService;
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

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.queryInt;

/**
 * The change log of a station's finances: the activity of an account, the history of one thing, and the bookings
 * removed in a year. Every reader sees the entries they may read, so any member of a station with finance may ask.
 */
@Singleton
public class FinanceChangeRoutes implements Routes {
    private final FinanceChangeService changes;
    private final FinanceBookingGuards accounts;

    /**
     * Creates the routes.
     *
     * @param changes  the change log as its readers see it
     * @param accounts the accounts the caller reads
     */
    @Inject
    public FinanceChangeRoutes(FinanceChangeService changes, FinanceBookingGuards accounts) {
        this.changes = changes;
        this.accounts = accounts;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/finance/changes", this::history, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(
                prefix + "/finance/accounts/{id}/activity",
                this::activity,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.get(
                prefix + "/finance/accounts/{id}/deleted-bookings",
                this::deletedBookings,
                StationPermission.LOGIN,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/changes",
            methods = HttpMethod.GET,
            summary = "What was changed on one thing, the latest first, as far as the caller reads it",
            tags = {"Finance"},
            queryParams = {
                @OpenApiParam(
                        name = "subject",
                        type = ChangeSubject.class,
                        required = true,
                        description = "The kind of thing"),
                @OpenApiParam(name = "id", type = Integer.class, required = true, description = "The thing")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceChange[].class)))
    private void history(Context ctx) {
        var subject = subjectOf(ctx.queryParam("subject"));
        var id = idOf(ctx.queryParam("id"));
        if (subject.isEmpty() || id.isEmpty()) {
            ctx.json(List.of());
            return;
        }
        ctx.json(changes.historyOf(StationSession.from(ctx), subject.get(), id.get()));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/activity",
            methods = HttpMethod.GET,
            summary = "What was changed on an account, by members, partner stations and the system, the latest first",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams =
                    @OpenApiParam(
                            name = "fundId",
                            type = Integer.class,
                            description =
                                    "One fund of the account, for its changes only; required for whoever reads that fund only"),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceChange[].class)))
    private void activity(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(changes.activityOf(session, readableOf(ctx, session)));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/deleted-bookings",
            methods = HttpMethod.GET,
            summary = "The bookings of an account removed in a financial year, by number, each with its last content",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = {
                @OpenApiParam(name = "year", type = Integer.class, required = true, description = "The financial year"),
                @OpenApiParam(
                        name = "fundId",
                        type = Integer.class,
                        description =
                                "One fund of the account, for its bookings only; required for whoever reads that fund only")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceChange[].class)))
    private void deletedBookings(Context ctx) {
        var session = StationSession.from(ctx);
        var year = queryInt(ctx, "year", FinanceRefusal.FINANCIAL_YEAR_INVALID);
        if (year == null) throw FinanceRefusal.FINANCIAL_YEAR_INVALID.raise();
        ctx.json(changes.deletedBookings(session, readableOf(ctx, session), year));
    }

    private ReadableAccount readableOf(Context ctx, StationSession session) {
        var fundId = queryInt(ctx, "fundId", FinanceRefusal.FUND_NOT_HERE);
        return accounts.requireAccount(session, pathInt(ctx, "id"), fundId);
    }

    private static Optional<Integer> idOf(@Nullable String given) {
        try {
            return given == null ? Optional.empty() : Optional.of(Integer.parseInt(given));
        } catch (NumberFormatException notANumber) {
            return Optional.empty();
        }
    }

    private static Optional<ChangeSubject> subjectOf(@Nullable String named) {
        return Arrays.stream(ChangeSubject.values())
                .filter(subject -> subject.name().equals(named))
                .findFirst();
    }
}
