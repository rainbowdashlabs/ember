/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.FileResponse;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService.BorrowerInvoice;
import dev.chojo.ember.feature.lending.service.MemberLoanService;
import dev.chojo.ember.feature.station.entity.StationModule;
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

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * The invoice of a member's own loan, or of a loan of somebody in their care: where it stands, its PDF and a payment
 * code for what is still open. Every route finds the loan as one of the reader's own first, so another member's loan
 * reads as though there were none.
 */
@Singleton
public class OwnLoanInvoiceRoutes implements Routes {

    private final MemberLoanService loans;
    private final LoanInvoiceService invoices;

    @Inject
    public OwnLoanInvoiceRoutes(MemberLoanService loans, LoanInvoiceService invoices) {
        this.loans = loans;
        this.invoices = invoices;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String base = prefix + "/lending/own/loans/{id}/invoice";
        routes.get(base, this::invoice, StationPermission.INVENTORY_LENDING_MEMBER, StationModule.INVENTORY_LENDING);
        routes.get(
                base + "/file",
                this::file,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                base + "/payment-code",
                this::paymentCode,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
    }

    @OpenApi(
            path = "/api/v1/lending/own/loans/{id}/invoice",
            methods = HttpMethod.GET,
            summary = "The invoice of one of the member's own loans and what is still open of it",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = BorrowerInvoice.class)),
                @OpenApiResponse(status = "204"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void invoice(Context ctx) {
        var found = invoices.forBorrower(ownLoan(ctx));
        if (found.isPresent()) ctx.json(found.get());
        else ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/lending/own/loans/{id}/invoice/file",
            methods = HttpMethod.GET,
            summary = "Downloads the invoice of one of the member's own loans",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void file(Context ctx) {
        var loan = ownLoan(ctx);
        FileResponse.send(ctx, "application/pdf", invoices.fileNameForBorrower(loan), invoices.fileForBorrower(loan));
    }

    @OpenApi(
            path = "/api/v1/lending/own/loans/{id}/invoice/payment-code",
            methods = HttpMethod.GET,
            summary = "A payment code for what is still open of the invoice of one of the member's own loans",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(type = "image/png")),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void paymentCode(Context ctx) {
        byte[] code = invoices.paymentCodeForBorrower(ownLoan(ctx));
        ctx.contentType("image/png");
        ctx.header("Cache-Control", "no-store");
        ctx.result(code);
    }

    private LendingRequest ownLoan(Context ctx) {
        var session = StationSession.from(ctx);
        return loans.ownLoan(session.stationId(), session.member().id(), pathInt(ctx, "id"));
    }
}
