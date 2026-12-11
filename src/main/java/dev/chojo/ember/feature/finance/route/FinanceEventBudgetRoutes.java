/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.EventBudget;
import dev.chojo.ember.feature.finance.entity.EventBudgetChoice;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetGuards;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetService;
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
 * The budget an appointment or event group spends. Reading it is open to whoever sees the appointment or group, and
 * the budget shows as far as the budget plan shows it to them; choosing it takes editing appointments, which the
 * service checks.
 */
@Singleton
public class FinanceEventBudgetRoutes implements Routes {
    private static final String EVENT = "/events/{id}/budget";
    private static final String GROUP = "/events/groups/{eventGroupId}/budget";

    private final FinanceEventBudgetService eventBudgets;
    private final FinanceEventBudgetGuards guards;

    @Inject
    public FinanceEventBudgetRoutes(FinanceEventBudgetService eventBudgets, FinanceEventBudgetGuards guards) {
        this.eventBudgets = eventBudgets;
        this.guards = guards;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + EVENT, this::ofEvent, StationPermission.LOGIN, StationModule.EVENTS, StationModule.FINANCE);
        routes.put(
                prefix + EVENT,
                this::chooseForEvent,
                StationPermission.LOGIN,
                StationModule.EVENTS,
                StationModule.FINANCE);
        routes.get(
                prefix + EVENT + "/choices",
                this::choicesForEvent,
                StationPermission.LOGIN,
                StationModule.EVENTS,
                StationModule.FINANCE);
        routes.get(prefix + GROUP, this::ofGroup, StationPermission.LOGIN, StationModule.EVENTS, StationModule.FINANCE);
        routes.put(
                prefix + GROUP,
                this::chooseForGroup,
                StationPermission.LOGIN,
                StationModule.EVENTS,
                StationModule.FINANCE);
        routes.get(
                prefix + GROUP + "/choices",
                this::choicesForGroup,
                StationPermission.LOGIN,
                StationModule.EVENTS,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/events/{id}/budget",
            methods = HttpMethod.GET,
            summary = "The budget an appointment spends, as far as the caller sees it",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventBudget.class)))
    private void ofEvent(Context ctx) {
        var session = StationSession.from(ctx);
        var event = guards.requireEvent(session, pathInt(ctx, "id"));
        ctx.json(eventBudgets.ofEvent(session, event));
    }

    @OpenApi(
            path = "/api/v1/events/{id}/budget",
            methods = HttpMethod.PUT,
            summary = "Choose the budget an appointment spends, or remove it",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = EventBudgetRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventBudget.class)))
    private void chooseForEvent(Context ctx) {
        var session = StationSession.from(ctx);
        var event = guards.requireEvent(session, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(EventBudgetRequest.class);
        ctx.json(eventBudgets.chooseForEvent(session, event, request.budgetId()));
    }

    @OpenApi(
            path = "/api/v1/events/{id}/budget/choices",
            methods = HttpMethod.GET,
            summary = "The budgets of an appointment's financial year the caller may choose for it",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventBudgetChoice[].class)))
    private void choicesForEvent(Context ctx) {
        var session = StationSession.from(ctx);
        var event = guards.requireEvent(session, pathInt(ctx, "id"));
        ctx.json(eventBudgets.choicesFor(session, event));
    }

    @OpenApi(
            path = "/api/v1/events/groups/{eventGroupId}/budget",
            methods = HttpMethod.GET,
            summary = "The budget an event group spends, as far as the caller sees it",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "eventGroupId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventBudget.class)))
    private void ofGroup(Context ctx) {
        var session = StationSession.from(ctx);
        var group = guards.requireGroup(session, pathInt(ctx, "eventGroupId"));
        ctx.json(eventBudgets.ofGroup(session, group));
    }

    @OpenApi(
            path = "/api/v1/events/groups/{eventGroupId}/budget",
            methods = HttpMethod.PUT,
            summary = "Choose the budget an event group spends, or remove it",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "eventGroupId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = EventBudgetRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventBudget.class)))
    private void chooseForGroup(Context ctx) {
        var session = StationSession.from(ctx);
        var group = guards.requireGroup(session, pathInt(ctx, "eventGroupId"));
        var request = ctx.bodyAsClass(EventBudgetRequest.class);
        ctx.json(eventBudgets.chooseForGroup(session, group, request.budgetId()));
    }

    @OpenApi(
            path = "/api/v1/events/groups/{eventGroupId}/budget/choices",
            methods = HttpMethod.GET,
            summary = "The budgets of an event group's financial year the caller may choose for it",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "eventGroupId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = EventBudgetChoice[].class)))
    private void choicesForGroup(Context ctx) {
        var session = StationSession.from(ctx);
        var group = guards.requireGroup(session, pathInt(ctx, "eventGroupId"));
        ctx.json(eventBudgets.choicesFor(session, group));
    }

    /**
     * The budget chosen for an appointment or event group.
     *
     * @param budgetId the budget, null to remove it
     */
    public record EventBudgetRequest(@Nullable Integer budgetId) {}
}
