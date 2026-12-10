/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.entity.LoanDocument;
import dev.chojo.ember.feature.lending.service.RentalAgreements;
import dev.chojo.ember.feature.lending.service.RentalAgreements.AgreementSettingsChange;
import dev.chojo.ember.feature.lending.service.RentalAgreements.AgreementSettingsView;
import dev.chojo.ember.feature.lending.service.RentalAgreements.LoanAgreementView;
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

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * The rental agreements of guest loans for the station's lending managers: which template they are drawn from and
 * whether a loan waits for its signed agreement, and the agreement of one loan.
 */
@Singleton
public class LendingAgreementRoutes implements Routes {

    private final RentalAgreements agreements;

    @Inject
    public LendingAgreementRoutes(RentalAgreements agreements) {
        this.agreements = agreements;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/lending/rental/agreement",
                this::settings,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_RENTAL);
        routes.put(
                prefix + "/lending/rental/agreement",
                this::set,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_RENTAL);
        routes.get(
                prefix + "/lending/requests/{id}/agreement",
                this::ofLoan,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_RENTAL);
        routes.post(
                prefix + "/lending/requests/{id}/agreement",
                this::redraw,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_RENTAL);
    }

    /**
     * The rental agreement of one loan.
     *
     * @param agreement the agreement, or null where none is filed
     */
    public record LoanAgreementResponse(@Nullable LoanAgreementView agreement) {}

    @OpenApi(
            path = "/api/v1/lending/rental/agreement",
            methods = HttpMethod.GET,
            summary = "Which template guest loans' rental agreements are drawn from, with the templates to choose from",
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AgreementSettingsView.class)))
    private void settings(Context ctx) {
        ctx.json(agreements.settings(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/lending/rental/agreement",
            methods = HttpMethod.PUT,
            summary = "Sets the rental agreement template and whether a guest loan waits for its signed agreement",
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = AgreementSettingsChange.class)),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = AgreementSettingsView.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void set(Context ctx) {
        ctx.json(agreements.set(StationSession.from(ctx), ctx.bodyAsClass(AgreementSettingsChange.class)));
    }

    @OpenApi(
            path = "/api/v1/lending/requests/{id}/agreement",
            methods = HttpMethod.GET,
            summary = "The rental agreement of a guest loan, with the borrower's signature once given",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = LoanAgreementResponse.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void ofLoan(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(new LoanAgreementResponse(agreements.ofLoan(session.stationId(), pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/lending/requests/{id}/agreement",
            methods = HttpMethod.POST,
            summary = "Draws the rental agreement of a guest loan again from the station's template, while unsigned",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = LoanDocument.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void redraw(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.status(HttpStatus.CREATED)
                .json(agreements.redraw(
                        session.stationId(),
                        pathInt(ctx, "id"),
                        session.member().id()));
    }
}
