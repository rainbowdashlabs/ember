/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.DuesFeeDraft;
import dev.chojo.ember.feature.finance.entity.DuesJoinRule;
import dev.chojo.ember.feature.finance.entity.FinanceDuesFee;
import dev.chojo.ember.feature.finance.entity.FinanceDuesRate;
import dev.chojo.ember.feature.finance.service.FinanceDuesFeeGuards;
import dev.chojo.ember.feature.finance.service.FinanceDuesFeeService;
import dev.chojo.ember.feature.finance.service.FinanceDuesService;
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

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * Standing fees: a fee the members owe every year, set up once, with the yearly periods it opened. Open to every
 * signed-in member at the route, like the dues plans; {@link FinanceDuesFeeGuards} and the service decide who reads
 * and who keeps which fee.
 */
@Singleton
public class FinanceDuesFeeRoutes implements Routes {
    private final FinanceDuesFeeService fees;
    private final FinanceDuesFeeGuards guards;

    @Inject
    public FinanceDuesFeeRoutes(FinanceDuesFeeService fees, FinanceDuesFeeGuards guards) {
        this.fees = fees;
        this.guards = guards;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String base = prefix + "/finance/dues/fees";
        routes.get(base, this::list, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base, this::create, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/{id}", this::fee, StationPermission.LOGIN, StationModule.FINANCE);
        routes.put(base + "/{id}", this::update, StationPermission.LOGIN, StationModule.FINANCE);
        routes.delete(base + "/{id}", this::delete, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/{id}/archive", this::archive, StationPermission.LOGIN, StationModule.FINANCE);
        routes.delete(base + "/{id}/archive", this::reactivate, StationPermission.LOGIN, StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/dues/fees",
            methods = HttpMethod.GET,
            summary = "List the standing fees paid into the accounts the caller reads, each with its periods",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesFee[].class)))
    private void list(Context ctx) {
        ctx.json(fees.fees(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/fees",
            methods = HttpMethod.POST,
            summary = "Set up a standing fee that opens one period a year",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceDuesFeeRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceDuesFee.class)))
    private void create(Context ctx) {
        var request = ctx.bodyAsClass(FinanceDuesFeeRequest.class);
        ctx.status(HttpStatus.CREATED)
                .json(fees.create(
                        StationSession.from(ctx),
                        FinanceDuesService.DuesTarget.of(request.accountId(), request.partnerAccountId()),
                        request.fundId(),
                        request.draft()));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/fees/{id}",
            methods = HttpMethod.GET,
            summary = "One standing fee the caller reads, with its periods",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesFee.class)))
    private void fee(Context ctx) {
        ctx.json(fees.details(guards.requireFee(StationSession.from(ctx), pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/fees/{id}",
            methods = HttpMethod.PUT,
            summary = "Change a standing fee; the change reaches the next period it opens",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceDuesFeeChange.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesFee.class)))
    private void update(Context ctx) {
        var session = StationSession.from(ctx);
        var fee = guards.requireFee(session, pathInt(ctx, "id"));
        ctx.json(fees.update(
                session, fee, ctx.bodyAsClass(FinanceDuesFeeChange.class).draft()));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/fees/{id}",
            methods = HttpMethod.DELETE,
            summary = "Remove a standing fee that never opened a period",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void delete(Context ctx) {
        var session = StationSession.from(ctx);
        fees.delete(session, guards.requireFee(session, pathInt(ctx, "id")));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/dues/fees/{id}/archive",
            methods = HttpMethod.POST,
            summary = "Archive a standing fee so it opens no more periods; the periods it opened stay",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesFee.class)))
    private void archive(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(fees.archive(session, guards.requireFee(session, pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/fees/{id}/archive",
            methods = HttpMethod.DELETE,
            summary = "Take an archived standing fee back into use",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDuesFee.class)))
    private void reactivate(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(fees.reactivate(session, guards.requireFee(session, pathInt(ctx, "id"))));
    }

    /**
     * A new standing fee.
     *
     * @param accountId        the own account the fee is paid into, one the caller keeps the books of; left out where
     *                         it is collected on a partner's account
     * @param fundId           the fund of that account, its first fund when left out
     * @param partnerAccountId the account of a partner station the fee is collected on instead, as this station knows
     *                         it; one shared as manager whose books the caller keeps
     * @param categoryId       the category of income the payments are booked on, the partner's where collected there
     * @param name             what the fee is called
     * @param amountCents      the full amount a member owes, in euro cents
     * @param requestMonth     the month of the day each year the period opens
     * @param requestDay       that day of the month
     * @param dueMonth         the month of the day each year the fee is due
     * @param dueDay           that day of the month
     * @param rates            other amounts for the members of some groups or the carriers of some tags
     * @param payers           who pays the fee; naming nobody means every member
     * @param joinRule         whether a member joining after the due date pays in the year of joining; the due date
     *                         cuts off when left out
     * @param membersRaise     whether a member may set their own open dues higher, no when left out
     * @param firstYear        the first year the fee opens a period for, this year or the next; left out, this year
     *                         while its request date has not passed, else the next
     */
    public record FinanceDuesFeeRequest(
            @Nullable Integer accountId,
            @Nullable Integer fundId,
            @Nullable Integer partnerAccountId,
            @Nullable Integer categoryId,
            @Nullable String name,
            long amountCents,
            int requestMonth,
            int requestDay,
            int dueMonth,
            int dueDay,
            @Nullable List<FinanceDuesRate> rates,
            @Nullable RestrictionAudience payers,
            @Nullable DuesJoinRule joinRule,
            @Nullable Boolean membersRaise,
            @Nullable Integer firstYear) {
        DuesFeeDraft draft() {
            return new DuesFeeDraft(
                    categoryId,
                    name,
                    amountCents,
                    requestMonth,
                    requestDay,
                    dueMonth,
                    dueDay,
                    rates,
                    payers,
                    joinRule,
                    Boolean.TRUE.equals(membersRaise),
                    firstYear);
        }
    }

    /**
     * A standing fee as changed. The account stays.
     *
     * @param categoryId   the category of income the payments are booked on, the partner's where collected there
     * @param name         what the fee is called
     * @param amountCents  the full amount a member owes, in euro cents
     * @param requestMonth the month of the day each year the period opens
     * @param requestDay   that day of the month
     * @param dueMonth     the month of the day each year the fee is due
     * @param dueDay       that day of the month
     * @param rates        other amounts for the members of some groups or the carriers of some tags
     * @param payers       who pays the fee; naming nobody means every member
     * @param joinRule     whether a member joining after the due date pays in the year of joining; the due date cuts
     *                     off when left out
     * @param membersRaise whether a member may set their own open dues higher, no when left out
     * @param firstYear    the first year the fee opens a period for, changeable while it opened none; the year it has
     *                     when left out
     */
    public record FinanceDuesFeeChange(
            @Nullable Integer categoryId,
            @Nullable String name,
            long amountCents,
            int requestMonth,
            int requestDay,
            int dueMonth,
            int dueDay,
            @Nullable List<FinanceDuesRate> rates,
            @Nullable RestrictionAudience payers,
            @Nullable DuesJoinRule joinRule,
            @Nullable Boolean membersRaise,
            @Nullable Integer firstYear) {
        DuesFeeDraft draft() {
            return new DuesFeeDraft(
                    categoryId,
                    name,
                    amountCents,
                    requestMonth,
                    requestDay,
                    dueMonth,
                    dueDay,
                    rates,
                    payers,
                    joinRule,
                    Boolean.TRUE.equals(membersRaise),
                    firstYear);
        }
    }
}
