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
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.entity.FundDraft;
import dev.chojo.ember.feature.finance.entity.FundSetup;
import dev.chojo.ember.feature.finance.entity.ReadableFund;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.FinanceFundService;
import dev.chojo.ember.feature.finance.service.FinanceSetupService;
import dev.chojo.ember.feature.finance.service.FinanceShareService;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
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
 * The funds of split accounts: reading them for whoever reads the account or a fund of it, setting them up for whoever
 * sets up the station's finances, and moving bookings between them for whoever keeps the books of the whole account.
 */
@Singleton
public class FinanceFundRoutes implements Routes {
    private final FinanceFundService funds;
    private final FinanceSetupService setup;
    private final FinanceAccessService access;
    private final FinanceShareService shares;

    @Inject
    public FinanceFundRoutes(
            FinanceFundService funds,
            FinanceSetupService setup,
            FinanceAccessService access,
            FinanceShareService shares) {
        this.funds = funds;
        this.setup = setup;
        this.access = access;
        this.shares = shares;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/finance/accounts/{id}/funds", this::list, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(prefix + "/finance/funds/mine", this::mine, StationPermission.LOGIN, StationModule.FINANCE);
        routes.put(
                prefix + "/finance/accounts/{id}/funds/{fundId}/bookings",
                this::moveBookings,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.get(
                prefix + "/finance/setup/accounts/{id}/funds",
                this::setups,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.post(
                prefix + "/finance/setup/accounts/{id}/split",
                this::split,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.post(
                prefix + "/finance/setup/accounts/{id}/funds",
                this::create,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.put(
                prefix + "/finance/setup/funds/{id}",
                this::update,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.put(
                prefix + "/finance/setup/funds/{id}/archived",
                this::setArchived,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.delete(
                prefix + "/finance/setup/funds/{id}",
                this::delete,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.get(
                prefix + "/finance/setup/funds/{id}/shares",
                this::sharesOf,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.put(
                prefix + "/finance/setup/funds/{id}/shares/{partnerId}",
                this::share,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.delete(
                prefix + "/finance/setup/funds/{id}/shares/{partnerId}",
                this::unshare,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/setup/funds/{id}/shares",
            methods = HttpMethod.GET,
            summary = "The partner stations a fund is shared with on its own",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceAccountShare[].class)))
    private void sharesOf(Context ctx) {
        ctx.json(shares.sharesOfFund(fund(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/setup/funds/{id}/shares/{partnerId}",
            methods = HttpMethod.PUT,
            summary = "Share a fund with a partner station, or change how far",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "partnerId", type = Integer.class, required = true)
            },
            requestBody =
                    @OpenApiRequestBody(content = @OpenApiContent(from = FinanceShareRoutes.FinanceShareRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceAccountShare[].class)))
    private void share(Context ctx) {
        var request = ctx.bodyAsClass(FinanceShareRoutes.FinanceShareRequest.class);
        var level = Objects.requireNonNullElse(request.level(), FinanceShareLevel.VIEWER);
        ctx.json(shares.shareFund(StationSession.from(ctx).stationId(), fund(ctx), pathInt(ctx, "partnerId"), level));
    }

    @OpenApi(
            path = "/api/v1/finance/setup/funds/{id}/shares/{partnerId}",
            methods = HttpMethod.DELETE,
            summary = "Stop sharing a fund with a partner station",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "partnerId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceAccountShare[].class)))
    private void unshare(Context ctx) {
        ctx.json(shares.unshareFund(fund(ctx), pathInt(ctx, "partnerId")));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/funds",
            methods = HttpMethod.GET,
            summary = "The funds of an account the caller reads as a whole, none when it is not split",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceFund[].class)))
    private void list(Context ctx) {
        var account = access.requireReadable(StationSession.from(ctx), pathInt(ctx, "id"));
        ctx.json(funds.funds(account.account().id()));
    }

    @OpenApi(
            path = "/api/v1/finance/funds/mine",
            methods = HttpMethod.GET,
            summary = "The funds the caller reads or keeps the books of without reading the whole account",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = ReadableFund[].class)))
    private void mine(Context ctx) {
        ctx.json(access.readableFunds(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/funds/{fundId}/bookings",
            methods = HttpMethod.PUT,
            summary = "Move bookings of an account to one of its funds",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "fundId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FundMoveRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FundMoveResponse.class)))
    private void moveBookings(Context ctx) {
        var request = ctx.bodyAsClass(FundMoveRequest.class);
        int moved = funds.moveBookings(
                StationSession.from(ctx),
                pathInt(ctx, "id"),
                pathInt(ctx, "fundId"),
                Objects.requireNonNullElse(request.bookingIds(), List.of()));
        ctx.json(new FundMoveResponse(moved));
    }

    @OpenApi(
            path = "/api/v1/finance/setup/accounts/{id}/funds",
            methods = HttpMethod.GET,
            summary = "The funds of an account with their people",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FundSetup[].class)))
    private void setups(Context ctx) {
        ctx.json(funds.setups(account(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/setup/accounts/{id}/split",
            methods = HttpMethod.POST,
            summary = "Split an account into funds; its first fund takes every booking and the opening balance",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FundSetup.class)))
    private void split(Context ctx) {
        ctx.status(HttpStatus.CREATED).json(funds.split(account(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/setup/accounts/{id}/funds",
            methods = HttpMethod.POST,
            summary = "Add a fund to a split account",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FundRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FundSetup.class)))
    private void create(Context ctx) {
        var request = ctx.bodyAsClass(FundRequest.class);
        ctx.status(HttpStatus.CREATED)
                .json(funds.create(
                        account(ctx), request.draft(), request.bookkeepersOrNobody(), request.viewersOrNobody()));
    }

    @OpenApi(
            path = "/api/v1/finance/setup/funds/{id}",
            methods = HttpMethod.PUT,
            summary = "Change a fund's name, holder, opening share and people",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FundRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FundSetup.class)))
    private void update(Context ctx) {
        var request = ctx.bodyAsClass(FundRequest.class);
        ctx.json(funds.update(fund(ctx), request.draft(), request.bookkeepersOrNobody(), request.viewersOrNobody()));
    }

    @OpenApi(
            path = "/api/v1/finance/setup/funds/{id}/archived",
            methods = HttpMethod.PUT,
            summary = "Archive a fund or take it back into use",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody =
                    @OpenApiRequestBody(content = @OpenApiContent(from = FinanceSetupRoutes.ArchiveRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FundSetup.class)))
    private void setArchived(Context ctx) {
        var request = ctx.bodyAsClass(FinanceSetupRoutes.ArchiveRequest.class);
        ctx.json(funds.setArchived(fund(ctx), request.archived()));
    }

    @OpenApi(
            path = "/api/v1/finance/setup/funds/{id}",
            methods = HttpMethod.DELETE,
            summary = "Remove a fund no booking belongs to",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void delete(Context ctx) {
        funds.delete(fund(ctx));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    private FinanceAccount account(Context ctx) {
        return requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), setup::findAccount, FinanceAccount::stationId);
    }

    private FinanceFund fund(Context ctx) {
        return funds.requireFund(StationSession.from(ctx).stationId(), pathInt(ctx, "id"));
    }

    /**
     * A fund as it is entered, with its people.
     *
     * @param name                its name
     * @param holderId            the holder its money belongs to
     * @param openingBalanceCents its share of the account's opening balance, or null to keep it
     * @param bookkeepers         who keeps the books of the fund only, or nobody
     * @param viewers             who reads the fund only, or nobody
     */
    public record FundRequest(
            @Nullable String name,
            int holderId,
            @Nullable Long openingBalanceCents,
            @Nullable RestrictionAudience bookkeepers,
            @Nullable RestrictionAudience viewers) {
        FundDraft draft() {
            return new FundDraft(name, holderId, openingBalanceCents);
        }

        RestrictionAudience bookkeepersOrNobody() {
            return Objects.requireNonNullElse(bookkeepers, RestrictionAudience.empty());
        }

        RestrictionAudience viewersOrNobody() {
            return Objects.requireNonNullElse(viewers, RestrictionAudience.empty());
        }
    }

    /**
     * The bookings to move.
     *
     * @param bookingIds the bookings
     */
    public record FundMoveRequest(@Nullable List<Integer> bookingIds) {}

    /**
     * How many bookings moved.
     *
     * @param moved the count
     */
    public record FundMoveResponse(int moved) {}
}
