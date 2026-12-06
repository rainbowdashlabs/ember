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
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentMail;
import dev.chojo.ember.feature.finance.service.FinanceBookingGuards;
import dev.chojo.ember.feature.finance.service.FinanceDocumentGuards;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceCollectiveReceiptIssue;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceDuesInvoiceIssue;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceInvoiceIssue;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceReceiptDonor;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceReceiptHolder;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceReceiptIssue;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.FinanceTemplateChoice;
import dev.chojo.ember.feature.finance.service.FinanceDuesGuards;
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
 * Invoices and donation receipts a holder issues from the station's finance templates, and mailing them. Open
 * to every signed-in member at the route; {@link FinanceDocumentGuards} and the service decide who reads,
 * issues and mails which document.
 */
@Singleton
public class FinanceDocumentRoutes implements Routes {
    private final FinanceDocumentService documents;
    private final FinanceDocumentGuards guards;
    private final FinanceBookingGuards bookings;
    private final FinanceDuesGuards dues;

    @Inject
    public FinanceDocumentRoutes(
            FinanceDocumentService documents,
            FinanceDocumentGuards guards,
            FinanceBookingGuards bookings,
            FinanceDuesGuards dues) {
        this.documents = documents;
        this.guards = guards;
        this.bookings = bookings;
        this.dues = dues;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        String base = prefix + "/finance/documents";
        routes.get(base, this::list, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/templates", this::templates, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/holders", this::holders, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(
                base + "/donors/{memberId}/guardians", this::guardians, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/invoices", this::issueInvoice, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(
                base + "/collective-receipts", this::issueCollective, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(
                prefix + "/finance/bookings/{id}/receipt",
                this::issueReceipt,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.post(
                prefix + "/finance/dues/entries/{id}/invoice",
                this::issueDuesInvoice,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.get(base + "/{id}", this::get, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/{id}/file", this::file, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(base + "/{id}/mails", this::mails, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(base + "/{id}/send", this::send, StationPermission.LOGIN, StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/documents",
            methods = HttpMethod.GET,
            summary = "List the invoices and donation receipts issued on accounts the caller reads",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDocument[].class)))
    private void list(Context ctx) {
        ctx.json(documents.documents(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/documents/templates",
            methods = HttpMethod.GET,
            summary = "The station's templates in use that draw a kind of finance document",
            tags = {"Finance"},
            queryParams = @OpenApiParam(name = "kind", type = FinanceDocumentKind.class, required = true),
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceTemplateChoice[].class)))
    private void templates(Context ctx) {
        ctx.json(documents.templates(StationSession.from(ctx), kindOf(ctx.queryParam("kind"))));
    }

    @OpenApi(
            path = "/api/v1/finance/documents/holders",
            methods = HttpMethod.GET,
            summary = "The holders that issue donation receipts and have an account the caller keeps the books of",
            tags = {"Finance"},
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceReceiptHolder[].class)))
    private void holders(Context ctx) {
        ctx.json(documents.receiptHolders(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/documents/donors/{memberId}/guardians",
            methods = HttpMethod.GET,
            summary = "The guardians a donation receipt for a member can name as donor in the member's place",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceReceiptDonor[].class)))
    private void guardians(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(documents.receiptGuardians(session, guards.requireRecipient(session, pathInt(ctx, "memberId"))));
    }

    @OpenApi(
            path = "/api/v1/finance/documents/invoices",
            methods = HttpMethod.POST,
            summary = "Issue an invoice, which stays open on its account until a booking settles it",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceInvoiceIssue.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceDocument.class)))
    private void issueInvoice(Context ctx) {
        var request = ctx.bodyAsClass(FinanceInvoiceIssue.class);
        ctx.status(HttpStatus.CREATED).json(documents.issueInvoice(StationSession.from(ctx), request));
    }

    @OpenApi(
            path = "/api/v1/finance/documents/collective-receipts",
            methods = HttpMethod.POST,
            summary = "Issue a donation receipt for every donation of one donor in a year that none confirms yet",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceCollectiveReceiptIssue.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceDocument.class)))
    private void issueCollective(Context ctx) {
        var request = ctx.bodyAsClass(FinanceCollectiveReceiptIssue.class);
        ctx.status(HttpStatus.CREATED).json(documents.issueCollectiveReceipt(StationSession.from(ctx), request));
    }

    @OpenApi(
            path = "/api/v1/finance/bookings/{id}/receipt",
            methods = HttpMethod.POST,
            summary = "Issue a donation receipt for one donation",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceReceiptIssue.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceDocument.class)))
    private void issueReceipt(Context ctx) {
        var session = StationSession.from(ctx);
        var booking = bookings.requireBooking(session, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(FinanceReceiptIssue.class);
        ctx.status(HttpStatus.CREATED).json(documents.issueDonationReceipt(session, booking, request));
    }

    @OpenApi(
            path = "/api/v1/finance/dues/entries/{id}/invoice",
            methods = HttpMethod.POST,
            summary = "Issue an invoice for dues, which paying the dues settles",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceDuesInvoiceIssue.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceDocument.class)))
    private void issueDuesInvoice(Context ctx) {
        var session = StationSession.from(ctx);
        var entry = dues.requireEntry(session, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(FinanceDuesInvoiceIssue.class);
        ctx.status(HttpStatus.CREATED).json(documents.issueDuesInvoice(session, entry, request));
    }

    @OpenApi(
            path = "/api/v1/finance/documents/{id}",
            methods = HttpMethod.GET,
            summary = "One issued invoice or donation receipt the caller reads",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDocument.class)))
    private void get(Context ctx) {
        ctx.json(guards.requireDocument(StationSession.from(ctx), pathInt(ctx, "id")));
    }

    @OpenApi(
            path = "/api/v1/finance/documents/{id}/file",
            methods = HttpMethod.GET,
            summary = "The PDF of an issued invoice or donation receipt",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "application/pdf")))
    private void file(Context ctx) {
        var document = guards.requireDocument(StationSession.from(ctx), pathInt(ctx, "id"));
        FileResponse.send(ctx, "application/pdf", document.fileName(), documents.file(document));
    }

    @OpenApi(
            path = "/api/v1/finance/documents/{id}/mails",
            methods = HttpMethod.GET,
            summary = "When an issued document was mailed, and to whom",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDocumentMail[].class)))
    private void mails(Context ctx) {
        ctx.json(documents.mails(guards.requireDocument(StationSession.from(ctx), pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/finance/documents/{id}/send",
            methods = HttpMethod.POST,
            summary = "Mail an issued document with its PDF through the station's outgoing mail",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceDocumentSend.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceDocument.class)))
    private void send(Context ctx) {
        var session = StationSession.from(ctx);
        var document = guards.requireDocument(session, pathInt(ctx, "id"));
        ctx.json(documents.send(
                session, document, ctx.bodyAsClass(FinanceDocumentSend.class).email()));
    }

    private static FinanceDocumentKind kindOf(@Nullable String value) {
        if (value == null) throw FinanceRefusal.FINANCE_TEMPLATE_WRONG_KIND.raise();
        try {
            return FinanceDocumentKind.valueOf(value.strip());
        } catch (IllegalArgumentException e) {
            throw FinanceRefusal.FINANCE_TEMPLATE_WRONG_KIND.raise();
        }
    }

    /**
     * Where an issued document is mailed.
     *
     * @param email the address, the recipient's known one when left out
     */
    public record FinanceDocumentSend(@Nullable String email) {}
}
