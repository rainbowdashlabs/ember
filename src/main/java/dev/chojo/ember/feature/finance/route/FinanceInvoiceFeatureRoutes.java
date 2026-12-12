/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.InvoiceFeatureMark;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceFeatureMarks;
import dev.chojo.ember.feature.station.entity.StationModule;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * The marks of the outgoing invoices another feature issued, which the station's own list of outgoing invoices shows
 * beside each invoice. Open to every signed-in member at the route; {@link FinanceInvoiceFeatureMarks} returns only
 * the invoices the reader reads. A partner station has no such route.
 */
@Singleton
public class FinanceInvoiceFeatureRoutes implements Routes {
    private final FinanceInvoiceFeatureMarks marks;

    @Inject
    public FinanceInvoiceFeatureRoutes(FinanceInvoiceFeatureMarks marks) {
        this.marks = marks;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/finance/invoice-feature-marks", this::list, StationPermission.LOGIN, StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/invoice-feature-marks",
            methods = HttpMethod.GET,
            summary = "List the marks of the outgoing invoices other features issued that the caller reads",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoiceFeatureMark[].class)))
    private void list(Context ctx) {
        ctx.json(marks.marks(StationSession.from(ctx)));
    }
}
