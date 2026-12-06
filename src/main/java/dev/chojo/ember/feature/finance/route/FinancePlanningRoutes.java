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
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
import dev.chojo.ember.feature.finance.entity.ReceiptKind;
import dev.chojo.ember.feature.finance.service.FinanceBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceBudgetService.BudgetMatch;
import dev.chojo.ember.feature.finance.service.FinanceCategoryService;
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

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Objects;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.requireOwnedOrNotFound;

/**
 * How a station plans its money: when its financial year starts, its categories and the budgets per
 * category. Reading is open to every member, since a booking needs a category; changing the settings and
 * categories needs the finance management permission. Budgets are changed by finance managers and by the
 * owners of a budget above them, which the service decides, and read as far as the station allows.
 */
@Singleton
public class FinancePlanningRoutes implements Routes {
    private final FinanceCategoryService categories;
    private final FinanceBudgetService budgets;

    @Inject
    public FinancePlanningRoutes(FinanceCategoryService categories, FinanceBudgetService budgets) {
        this.categories = categories;
        this.budgets = budgets;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/finance/settings", this::settings, StationPermission.LOGIN, StationModule.FINANCE);
        routes.put(
                prefix + "/finance/settings",
                this::saveSettings,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.get(
                prefix + "/finance/categories", this::listCategories, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(
                prefix + "/finance/categories",
                this::createCategory,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.put(
                prefix + "/finance/categories/{id}",
                this::updateCategory,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.put(
                prefix + "/finance/categories/{id}/archived",
                this::archiveCategory,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.delete(
                prefix + "/finance/categories/{id}",
                this::deleteCategory,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.get(prefix + "/finance/budgets", this::listBudgets, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(
                prefix + "/finance/budgets/match", this::matchBudget, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(prefix + "/finance/budgets", this::createBudget, StationPermission.LOGIN, StationModule.FINANCE);
        routes.put(
                prefix + "/finance/budgets/{id}", this::updateBudget, StationPermission.LOGIN, StationModule.FINANCE);
        routes.delete(
                prefix + "/finance/budgets/{id}", this::deleteBudget, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(
                prefix + "/finance/budgets/years/{year}/copy",
                this::copyPreviousYear,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/settings",
            methods = HttpMethod.GET,
            summary = "How the station keeps its finances, with the financial year today falls in",
            tags = {"Finance"},
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceSettingsResponse.class)))
    private void settings(Context ctx) {
        int stationId = StationSession.from(ctx).stationId();
        ctx.json(settingsOf(stationId, categories.settings(stationId)));
    }

    @OpenApi(
            path = "/api/v1/finance/settings",
            methods = HttpMethod.PUT,
            summary = "Set the month the financial year starts in",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceSettingsRequest.class)),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceSettingsResponse.class)))
    private void saveSettings(Context ctx) {
        var request = ctx.bodyAsClass(FinanceSettingsRequest.class);
        int stationId = StationSession.from(ctx).stationId();
        ctx.json(settingsOf(
                stationId, categories.saveSettings(stationId, request.yearStartMonth(), request.budgetVisibility())));
    }

    @OpenApi(
            path = "/api/v1/finance/categories",
            methods = HttpMethod.GET,
            summary = "List the station's finance categories, parents before their children",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceCategory[].class)))
    private void listCategories(Context ctx) {
        ctx.json(categories.categories(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = "/api/v1/finance/categories",
            methods = HttpMethod.POST,
            summary = "Add a finance category",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceCategoryRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceCategory.class)))
    private void createCategory(Context ctx) {
        var request = ctx.bodyAsClass(FinanceCategoryRequest.class);
        ctx.status(HttpStatus.CREATED)
                .json(categories.create(StationSession.from(ctx).stationId(), request.draft()));
    }

    @OpenApi(
            path = "/api/v1/finance/categories/{id}",
            methods = HttpMethod.PUT,
            summary = "Change a finance category",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceCategoryRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceCategory.class)))
    private void updateCategory(Context ctx) {
        var category = requireCategory(ctx);
        ctx.json(categories.update(
                category, ctx.bodyAsClass(FinanceCategoryRequest.class).draft()));
    }

    @OpenApi(
            path = "/api/v1/finance/categories/{id}/archived",
            methods = HttpMethod.PUT,
            summary = "Archive a finance category or offer it again",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody =
                    @OpenApiRequestBody(content = @OpenApiContent(from = FinanceSetupRoutes.ArchiveRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceCategory.class)))
    private void archiveCategory(Context ctx) {
        var category = requireCategory(ctx);
        ctx.json(categories.setArchived(
                category.id(),
                ctx.bodyAsClass(FinanceSetupRoutes.ArchiveRequest.class).archived()));
    }

    @OpenApi(
            path = "/api/v1/finance/categories/{id}",
            methods = HttpMethod.DELETE,
            summary = "Remove a finance category with its budgets",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void deleteCategory(Context ctx) {
        categories.delete(requireCategory(ctx));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/budgets",
            methods = HttpMethod.GET,
            summary = "List the budgets the caller reads in a financial year, each with what it holds and used",
            tags = {"Finance"},
            queryParams =
                    @OpenApiParam(
                            name = "year",
                            type = Integer.class,
                            description = "The financial year, every year when left out"),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = BudgetView[].class)))
    private void listBudgets(Context ctx) {
        ctx.json(budgets.budgets(StationSession.from(ctx), yearOf(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/budgets/match",
            methods = HttpMethod.GET,
            summary =
                    "The budget money on a category and an account on a day counts against, where the caller reads it",
            tags = {"Finance"},
            queryParams = {
                @OpenApiParam(name = "accountId", type = Integer.class, required = true),
                @OpenApiParam(name = "categoryId", type = Integer.class, required = true),
                @OpenApiParam(name = "day", type = LocalDate.class, required = true, description = "An ISO date")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = BudgetMatchResponse.class)))
    private void matchBudget(Context ctx) {
        int accountId = ctx.queryParamAsClass("accountId", Integer.class).get();
        int categoryId = ctx.queryParamAsClass("categoryId", Integer.class).get();
        var match = budgets.budgetFor(StationSession.from(ctx), accountId, categoryId, dayOf(ctx));
        ctx.json(new BudgetMatchResponse(match.orElse(null)));
    }

    private static LocalDate dayOf(Context ctx) {
        try {
            return LocalDate.parse(Objects.requireNonNullElse(ctx.queryParam("day"), ""));
        } catch (DateTimeParseException e) {
            throw FinanceRefusal.FINANCIAL_YEAR_INVALID.raise();
        }
    }

    /**
     * The budget some money counts against.
     *
     * @param budget the budget, null where none fits or the caller may not read it
     */
    public record BudgetMatchResponse(@Nullable BudgetMatch budget) {}

    private static @Nullable Integer yearOf(Context ctx) {
        String year = ctx.queryParam("year");
        if (year == null || year.isBlank()) return null;
        try {
            return Integer.parseInt(year);
        } catch (NumberFormatException e) {
            throw FinanceRefusal.FINANCIAL_YEAR_INVALID.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/finance/budgets",
            methods = HttpMethod.POST,
            summary = "Set a budget aside, on its own or as a part of another",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BudgetRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceBudget.class)))
    private void createBudget(Context ctx) {
        var request = ctx.bodyAsClass(BudgetRequest.class);
        ctx.status(HttpStatus.CREATED).json(budgets.create(StationSession.from(ctx), request.draft()));
    }

    @OpenApi(
            path = "/api/v1/finance/budgets/{id}",
            methods = HttpMethod.PUT,
            summary = "Change a budget; its parent stays",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BudgetRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceBudget.class)))
    private void updateBudget(Context ctx) {
        var budget = requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), budgets::findBudget, FinanceBudget::stationId);
        ctx.json(budgets.update(
                StationSession.from(ctx),
                budget,
                ctx.bodyAsClass(BudgetRequest.class).draft()));
    }

    @OpenApi(
            path = "/api/v1/finance/budgets/{id}",
            methods = HttpMethod.DELETE,
            summary = "Remove a budget with its parts",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void deleteBudget(Context ctx) {
        var budget = requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), budgets::findBudget, FinanceBudget::stationId);
        budgets.delete(StationSession.from(ctx), budget);
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/budgets/years/{year}/copy",
            methods = HttpMethod.POST,
            summary = "Start a financial year's plan as a copy of the previous year's budgets",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "year", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceBudget[].class)))
    private void copyPreviousYear(Context ctx) {
        var session = StationSession.from(ctx);
        int year = pathInt(ctx, "year");
        budgets.requirePlannableYear(session.stationId(), year);
        ctx.status(HttpStatus.CREATED).json(budgets.copyPreviousYear(session, year));
    }

    private FinanceSettingsResponse settingsOf(int stationId, FinanceSettings settings) {
        var year = categories.currentYear(stationId, settings);
        return new FinanceSettingsResponse(
                settings.yearStartMonth(), settings.budgetVisibility(), year.year(), year.start(), year.end());
    }

    private FinanceCategory requireCategory(Context ctx) {
        return requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), categories::findCategory, FinanceCategory::stationId);
    }

    /**
     * How a station keeps its finances.
     *
     * @param yearStartMonth   the month its financial year starts in
     * @param budgetVisibility who sees its budgets
     * @param currentYear    the financial year today falls in, named after the calendar year it starts in
     * @param currentStart   the first day of that year
     * @param currentEnd     the first day after it
     */
    public record FinanceSettingsResponse(
            int yearStartMonth,
            BudgetVisibility budgetVisibility,
            int currentYear,
            LocalDate currentStart,
            LocalDate currentEnd) {}

    /**
     * How a station keeps its finances, as entered.
     *
     * @param yearStartMonth   the month the financial year starts in, 1 for January
     * @param budgetVisibility who sees the budgets, unchanged when left out
     */
    public record FinanceSettingsRequest(
            int yearStartMonth, @Nullable BudgetVisibility budgetVisibility) {}

    /**
     * A category as entered.
     *
     * @param donation    whether its income is donations, for which a donation receipt is offered
     * @param receiptKind what such a receipt confirms, a gift of money when left out
     */
    public record FinanceCategoryRequest(
            @Nullable Integer parentId,
            @Nullable String name,
            @Nullable CategoryDirection direction,
            boolean donation,
            @Nullable ReceiptKind receiptKind) {
        CategoryDraft draft() {
            return new CategoryDraft(parentId, name, direction, donation, receiptKind);
        }
    }

    /**
     * A budget as entered.
     *
     * @param accountId     the account it is for, null for the whole station
     * @param parentId      the budget it is a part of, null for one of its own; ignored when a budget is changed
     * @param year          the financial year it is for; a part takes its parent's
     * @param spendingCents the money planned to go out, in euro cents, zero for income only
     * @param incomeCents   the income expected, in euro cents, zero for spending only
     * @param owners        who owns it; nobody on a new budget and unchanged on a changed one when left out
     * @param fundId        the fund of the account it is kept for, null for the whole account
     */
    public record BudgetRequest(
            int categoryId,
            @Nullable Integer accountId,
            @Nullable Integer parentId,
            @Nullable String name,
            @Nullable Integer year,
            long spendingCents,
            long incomeCents,
            @Nullable RestrictionAudience owners,
            @Nullable Integer fundId) {
        BudgetDraft draft() {
            return new BudgetDraft(
                    categoryId, accountId, parentId, name, year, spendingCents, incomeCents, owners, fundId);
        }
    }
}
