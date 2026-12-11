/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.FileResponse;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.FinanceOwnDonations;
import dev.chojo.ember.feature.finance.entity.FinanceOwnReceipt;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService;
import dev.chojo.ember.feature.finance.service.FinanceOwnDonationGuards;
import dev.chojo.ember.feature.finance.service.FinanceOwnDonationService;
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

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * A member's own donations and those of the children they look after, the collective receipts they draw for them,
 * and the files of the documents addressed to them: those receipts and the invoices issued to them. Every member of a
 * station with finances reaches them; nothing here takes another member than the caller or a child they look after.
 */
@Singleton
public class FinanceDonationRoutes implements Routes {
    private final FinanceOwnDonationService donations;
    private final FinanceOwnDonationGuards guards;
    private final FinanceDocumentService documents;

    @Inject
    public FinanceDonationRoutes(
            FinanceOwnDonationService donations, FinanceOwnDonationGuards guards, FinanceDocumentService documents) {
        this.donations = donations;
        this.guards = guards;
        this.documents = documents;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String base = prefix + "/finance/donations/mine";
        routes.get(base, this::own, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/receipts", this::issue, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/receipts/{id}/file", this::file, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(
                prefix + "/finance/documents/mine/{id}/file",
                this::documentFile,
                StationPermission.LOGIN,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/donations/mine",
            methods = HttpMethod.GET,
            summary = "List what the caller and the children they look after donated, per holder and year",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceOwnDonations.class)))
    private void own(Context ctx) {
        ctx.json(donations.donations(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/donations/mine/receipts",
            methods = HttpMethod.POST,
            summary = "Draw the collective donation receipt for the unconfirmed donations of one holder and year",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceOwnReceiptRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceOwnReceipt.class)))
    private void issue(Context ctx) {
        var request = ctx.bodyAsClass(FinanceOwnReceiptRequest.class);
        ctx.status(HttpStatus.CREATED)
                .json(donations.issue(StationSession.from(ctx), request.holderId(), request.year()));
    }

    @OpenApi(
            path = "/api/v1/finance/donations/mine/receipts/{id}/file",
            methods = HttpMethod.GET,
            summary = "The PDF of a donation receipt addressed to the caller or a child they look after",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "application/pdf")))
    private void file(Context ctx) {
        var receipt = guards.requireOwnReceipt(StationSession.from(ctx), pathInt(ctx, "id"));
        FileResponse.send(ctx, "application/pdf", receipt.fileName(), documents.file(receipt));
    }

    @OpenApi(
            path = "/api/v1/finance/documents/mine/{id}/file",
            methods = HttpMethod.GET,
            summary = "The PDF of a donation receipt or of an invoice that is not cancelled, addressed to the caller or"
                    + " a child they look after",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "application/pdf")))
    private void documentFile(Context ctx) {
        var document = guards.requireOwnDocument(StationSession.from(ctx), pathInt(ctx, "id"));
        FileResponse.send(ctx, "application/pdf", document.fileName(), documents.file(document));
    }

    /**
     * A collective donation receipt a member draws for their own donations and those of the children in their care.
     *
     * @param holderId the holder the donations went to
     * @param year     the calendar year of the donations
     */
    public record FinanceOwnReceiptRequest(int holderId, int year) {}
}
