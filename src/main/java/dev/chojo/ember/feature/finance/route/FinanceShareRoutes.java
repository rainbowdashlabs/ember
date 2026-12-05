/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceAccountShare;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinancePartnerActivity;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.entity.FinanceSharePartner;
import dev.chojo.ember.feature.finance.service.FinanceBookingGuards;
import dev.chojo.ember.feature.finance.service.FinanceBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceSetupService;
import dev.chojo.ember.feature.finance.service.FinanceShareService;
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

import java.util.List;
import java.util.Objects;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.requireOwnedOrNotFound;

/**
 * What a station shares of its finances with its partner stations: accounts shared as viewer or manager and
 * budgets given away, set up with the finance management permission, and the record of what the partners' people
 * changed, read by the readers of the account.
 */
@Singleton
public class FinanceShareRoutes implements Routes {
    private final FinanceShareService shares;
    private final FinanceSetupService setup;
    private final FinanceBudgetService budgets;
    private final FinanceBookingGuards accounts;

    @Inject
    public FinanceShareRoutes(
            FinanceShareService shares,
            FinanceSetupService setup,
            FinanceBudgetService budgets,
            FinanceBookingGuards accounts) {
        this.shares = shares;
        this.setup = setup;
        this.budgets = budgets;
        this.accounts = accounts;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/finance/share-partners",
                this::partners,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.get(
                prefix + "/finance/accounts/{id}/shares",
                this::sharesOf,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.put(
                prefix + "/finance/accounts/{id}/shares/{partnerId}",
                this::share,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.delete(
                prefix + "/finance/accounts/{id}/shares/{partnerId}",
                this::unshare,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.get(
                prefix + "/finance/accounts/{id}/partner-activity",
                this::activity,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.get(
                prefix + "/finance/budgets/{id}/partners",
                this::givenTo,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.put(
                prefix + "/finance/budgets/{id}/partners",
                this::give,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.get(
                prefix + "/finance/budget-activity",
                this::budgetActivity,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/share-partners",
            methods = HttpMethod.GET,
            summary = "The partner stations the finances can be shared with",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceSharePartner[].class)))
    private void partners(Context ctx) {
        ctx.json(shares.partners(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/shares",
            methods = HttpMethod.GET,
            summary = "The partner stations an account is shared with",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceAccountShare[].class)))
    private void sharesOf(Context ctx) {
        ctx.json(shares.sharesOf(requireAccount(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/shares/{partnerId}",
            methods = HttpMethod.PUT,
            summary = "Share an account with a partner station, or change how far",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "partnerId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceShareRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceAccountShare[].class)))
    private void share(Context ctx) {
        var account = requireAccount(ctx);
        var request = ctx.bodyAsClass(FinanceShareRequest.class);
        var level = Objects.requireNonNullElse(request.level(), FinanceShareLevel.VIEWER);
        ctx.json(shares.share(account, pathInt(ctx, "partnerId"), level));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/shares/{partnerId}",
            methods = HttpMethod.DELETE,
            summary = "Stop sharing an account with a partner station",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "partnerId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceAccountShare[].class)))
    private void unshare(Context ctx) {
        ctx.json(shares.unshare(requireAccount(ctx), pathInt(ctx, "partnerId")));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/partner-activity",
            methods = HttpMethod.GET,
            summary = "What the people of partner stations changed on an account, the latest first",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinancePartnerActivity[].class)))
    private void activity(Context ctx) {
        var account = accounts.requireAccount(StationSession.from(ctx), pathInt(ctx, "id"));
        ctx.json(shares.activityOf(account.account()));
    }

    @OpenApi(
            path = "/api/v1/finance/budgets/{id}/partners",
            methods = HttpMethod.GET,
            summary = "The partner stations a budget is given to",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = Integer[].class)))
    private void givenTo(Context ctx) {
        ctx.json(shares.givenTo(requireBudget(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/budgets/{id}/partners",
            methods = HttpMethod.PUT,
            summary = "Give a budget to the partner stations named and take it from every other",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceGiveRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = Integer[].class)))
    private void give(Context ctx) {
        var request = ctx.bodyAsClass(FinanceGiveRequest.class);
        ctx.json(shares.give(requireBudget(ctx), Objects.requireNonNullElse(request.partnerIds(), List.of())));
    }

    @OpenApi(
            path = "/api/v1/finance/budget-activity",
            methods = HttpMethod.GET,
            summary = "What the people of partner stations changed on the budgets, the latest first",
            tags = {"Finance"},
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinancePartnerActivity[].class)))
    private void budgetActivity(Context ctx) {
        ctx.json(shares.budgetActivity(StationSession.from(ctx).stationId()));
    }

    private FinanceAccount requireAccount(Context ctx) {
        return requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), setup::findAccount, FinanceAccount::stationId);
    }

    private FinanceBudget requireBudget(Context ctx) {
        return requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), budgets::findBudget, FinanceBudget::stationId);
    }

    /**
     * How far an account is shared.
     *
     * @param level viewer or manager, viewer when left out
     */
    public record FinanceShareRequest(@Nullable FinanceShareLevel level) {}

    /**
     * The partner stations a budget is given to.
     *
     * @param partnerIds the station's partner rows; none takes the budget back from every partner
     */
    public record FinanceGiveRequest(@Nullable List<Integer> partnerIds) {}
}
