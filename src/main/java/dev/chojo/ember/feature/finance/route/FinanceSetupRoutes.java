/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.AccountSetup;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceChecklist;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.service.FinanceOnboardingService;
import dev.chojo.ember.feature.finance.service.FinanceSetupService;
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

import java.util.Objects;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.requireOwnedOrNotFound;

/**
 * Setting up a station's finances: holders, accounts and who may use each account. Everything here
 * needs the finance management permission and shows no money.
 */
@Singleton
public class FinanceSetupRoutes implements Routes {
    private final FinanceSetupService setup;
    private final FinanceOnboardingService onboarding;

    @Inject
    public FinanceSetupRoutes(FinanceSetupService setup, FinanceOnboardingService onboarding) {
        this.setup = setup;
        this.onboarding = onboarding;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/finance/setup/checklist",
                this::checklist,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.get(
                prefix + "/finance/holders",
                this::listHolders,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.post(
                prefix + "/finance/holders",
                this::createHolder,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.put(
                prefix + "/finance/holders/{id}",
                this::updateHolder,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.delete(
                prefix + "/finance/holders/{id}",
                this::deleteHolder,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.get(
                prefix + "/finance/setup/accounts",
                this::listAccounts,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.post(
                prefix + "/finance/setup/accounts",
                this::createAccount,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.put(
                prefix + "/finance/setup/accounts/{id}",
                this::updateAccount,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.put(
                prefix + "/finance/setup/accounts/{id}/archived",
                this::setArchived,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
        routes.delete(
                prefix + "/finance/setup/accounts/{id}",
                this::deleteAccount,
                StationPermission.FINANCE_MANAGER,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/setup/checklist",
            methods = HttpMethod.GET,
            summary = "Show which steps of the finance setup the station has done",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceChecklist.class)))
    private void checklist(Context ctx) {
        ctx.json(onboarding.checklist(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = "/api/v1/finance/holders",
            methods = HttpMethod.GET,
            summary = "List the holders the station's money belongs to",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceHolder[].class)))
    private void listHolders(Context ctx) {
        ctx.json(setup.holders(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = "/api/v1/finance/holders",
            methods = HttpMethod.POST,
            summary = "Add a holder",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = HolderDraft.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceHolder.class)))
    private void createHolder(Context ctx) {
        var request = ctx.bodyAsClass(HolderDraft.class);
        ctx.status(HttpStatus.CREATED)
                .json(setup.createHolder(
                        StationSession.from(ctx).stationId(), request, ChangeActor.of(StationSession.from(ctx))));
    }

    @OpenApi(
            path = "/api/v1/finance/holders/{id}",
            methods = HttpMethod.PUT,
            summary = "Change a holder",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = HolderDraft.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceHolder.class)))
    private void updateHolder(Context ctx) {
        var holder = requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), setup::findHolder, FinanceHolder::stationId);
        ctx.json(setup.updateHolder(
                holder.id(), ctx.bodyAsClass(HolderDraft.class), ChangeActor.of(StationSession.from(ctx))));
    }

    @OpenApi(
            path = "/api/v1/finance/holders/{id}",
            methods = HttpMethod.DELETE,
            summary = "Remove a holder no account belongs to",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void deleteHolder(Context ctx) {
        var holder = requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), setup::findHolder, FinanceHolder::stationId);
        setup.deleteHolder(holder.id(), ChangeActor.of(StationSession.from(ctx)));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/setup/accounts",
            methods = HttpMethod.GET,
            summary = "List every account of the station with who may use it",
            description =
                    "Shows no balance or booking; reading an account takes being among its bookkeepers or viewers.",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AccountSetup[].class)))
    private void listAccounts(Context ctx) {
        ctx.json(setup.accounts(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = "/api/v1/finance/setup/accounts",
            methods = HttpMethod.POST,
            summary = "Add an account",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = AccountRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = AccountSetup.class)))
    private void createAccount(Context ctx) {
        var request = ctx.bodyAsClass(AccountRequest.class);
        var created = setup.createAccount(
                StationSession.from(ctx).stationId(),
                request.draft(),
                request.bookkeepersOrNobody(),
                request.viewersOrNobody(),
                ChangeActor.of(StationSession.from(ctx)));
        ctx.status(HttpStatus.CREATED).json(created);
    }

    @OpenApi(
            path = "/api/v1/finance/setup/accounts/{id}",
            methods = HttpMethod.PUT,
            summary = "Change an account and who may use it",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = AccountRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AccountSetup.class)))
    private void updateAccount(Context ctx) {
        var account = requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), setup::findAccount, FinanceAccount::stationId);
        var request = ctx.bodyAsClass(AccountRequest.class);
        ctx.json(setup.updateAccount(
                account.stationId(),
                account.id(),
                request.draft(),
                request.bookkeepersOrNobody(),
                request.viewersOrNobody(),
                ChangeActor.of(StationSession.from(ctx))));
    }

    @OpenApi(
            path = "/api/v1/finance/setup/accounts/{id}/archived",
            methods = HttpMethod.PUT,
            summary = "Archive an account or take it back into use",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = ArchiveRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AccountSetup.class)))
    private void setArchived(Context ctx) {
        var account = requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), setup::findAccount, FinanceAccount::stationId);
        ctx.json(setup.setArchived(
                account.id(),
                ctx.bodyAsClass(ArchiveRequest.class).archived(),
                ChangeActor.of(StationSession.from(ctx))));
    }

    @OpenApi(
            path = "/api/v1/finance/setup/accounts/{id}",
            methods = HttpMethod.DELETE,
            summary = "Remove an account that nothing is recorded on yet",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void deleteAccount(Context ctx) {
        var account = requireOwnedOrNotFound(ctx, pathInt(ctx, "id"), setup::findAccount, FinanceAccount::stationId);
        setup.deleteAccount(account.id(), ChangeActor.of(StationSession.from(ctx)));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * An account as entered, with who may use it.
     *
     * @param bookkeepers who books on the account; nobody when left out
     * @param viewers       who reads it without booking; nobody when left out
     * @param openToMembers whether every member of the station reads it as a viewer
     */
    public record AccountRequest(
            int holderId,
            @Nullable String name,
            @Nullable AccountKind kind,
            @Nullable String iban,
            @Nullable String bic,
            @Nullable String bankName,
            @Nullable RestrictionAudience bookkeepers,
            @Nullable RestrictionAudience viewers,
            boolean openToMembers) {
        AccountDraft draft() {
            return new AccountDraft(holderId, name, kind, iban, bic, bankName, openToMembers);
        }

        RestrictionAudience bookkeepersOrNobody() {
            return Objects.requireNonNullElse(bookkeepers, RestrictionAudience.empty());
        }

        RestrictionAudience viewersOrNobody() {
            return Objects.requireNonNullElse(viewers, RestrictionAudience.empty());
        }
    }

    /** Whether an account is archived from now on. */
    public record ArchiveRequest(boolean archived) {}
}
