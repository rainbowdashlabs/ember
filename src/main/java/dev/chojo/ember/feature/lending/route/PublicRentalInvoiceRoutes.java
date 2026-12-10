/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.FileResponse;
import dev.chojo.ember.api.RateLimits;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.auth.StationFree;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.lending.service.GuestRentalService;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService.BorrowerInvoice;
import dev.chojo.ember.feature.lending.service.PublicRentalRateLimiter;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiParam;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** The invoice of a guest's loan as the guest reads it by the mailed link: where it stands, its PDF and a payment code. */
@Singleton
public class PublicRentalInvoiceRoutes implements Routes {
    private static final String TOKEN_FREE =
            "the token mailed to the guest is the authorisation and names one request or loan; the station follows from it";

    private final PublicRentalRateLimiter limiter;
    private final GuestRentalService guests;
    private final LoanInvoiceService invoices;

    @Inject
    public PublicRentalInvoiceRoutes(
            PublicRentalRateLimiter limiter, GuestRentalService guests, LoanInvoiceService invoices) {
        this.limiter = limiter;
        this.guests = guests;
        this.invoices = invoices;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String base = prefix + "/public/rental/{token}/invoice";
        routes.get(base, this::invoice);
        routes.get(base + "/file", this::file);
        routes.get(base + "/payment-code", this::paymentCode);
    }

    @OpenApi(
            path = "/api/v1/public/rental/{token}/invoice",
            methods = HttpMethod.GET,
            summary = "The invoice of the guest's loan and what is still open of it",
            pathParams = @OpenApiParam(name = "token", required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = BorrowerInvoice.class)),
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "409", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(TOKEN_FREE)
    private void invoice(Context ctx) {
        var found = invoices.forBorrower(guests.loanOf(token(ctx)));
        if (found.isPresent()) ctx.json(found.get());
        else ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/public/rental/{token}/invoice/file",
            methods = HttpMethod.GET,
            summary = "Downloads the invoice of the guest's loan",
            pathParams = @OpenApiParam(name = "token", required = true),
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(TOKEN_FREE)
    private void file(Context ctx) {
        var loan = guests.loanOf(token(ctx));
        FileResponse.send(ctx, "application/pdf", invoices.fileNameForBorrower(loan), invoices.fileForBorrower(loan));
    }

    @OpenApi(
            path = "/api/v1/public/rental/{token}/invoice/payment-code",
            methods = HttpMethod.GET,
            summary = "A payment code for what is still open of the invoice of the guest's loan",
            pathParams = @OpenApiParam(name = "token", required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(type = "image/png")),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class)),
                @OpenApiResponse(status = "429", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    @StationFree(TOKEN_FREE)
    private void paymentCode(Context ctx) {
        ctx.contentType("image/png");
        ctx.header("Cache-Control", "no-store");
        ctx.result(invoices.paymentCodeForBorrower(guests.loanOf(token(ctx))));
    }

    private String token(Context ctx) {
        RateLimits.enforce(GeneralRefusal.REQUESTS_TOO_OFTEN, limiter.tryManage(ctx.ip()));
        return ctx.pathParam("token");
    }
}
