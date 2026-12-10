/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.service.LendingRequestViewService;
import dev.chojo.ember.feature.lending.service.LendingRequestViewService.LendingRequestResponse;
import dev.chojo.ember.feature.lending.service.MemberLoanService;
import dev.chojo.ember.feature.lending.service.MemberLoanService.MemberLoanDraft;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * The station lending gear to one of its members directly, as a lending manager does at the counter or on the
 * phone. The loan is drawn from the members' level and starts approved, with pieces set aside.
 */
@Singleton
public class MemberLoanRoutes implements Routes {
    private final MemberLoanService loans;
    private final LendingRequestViewService views;

    @Inject
    public MemberLoanRoutes(MemberLoanService loans, LendingRequestViewService views) {
        this.loans = loans;
        this.views = views;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(
                prefix + "/lending/member-loans",
                this::lend,
                StationPermission.INVENTORY_LENDING_MANAGER,
                StationModule.INVENTORY_LENDING);
    }

    @OpenApi(
            path = "/api/v1/lending/member-loans",
            methods = HttpMethod.POST,
            summary = "Lends gear of the station to one of its members, approved at once",
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = MemberLoanDraft.class)),
            responses =
                    @OpenApiResponse(status = "201", content = @OpenApiContent(from = LendingRequestResponse.class)))
    private void lend(Context ctx) {
        var session = StationSession.from(ctx);
        var loan =
                loans.lendToMember(session.stationId(), session.member().id(), ctx.bodyAsClass(MemberLoanDraft.class));
        ctx.status(HttpStatus.CREATED).json(views.describe(loan, session.stationId(), true));
    }
}
