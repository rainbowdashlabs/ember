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
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceGuards;
import dev.chojo.ember.feature.finance.service.FinanceInvoicePaymentService;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceService;
import dev.chojo.ember.feature.finance.service.InvoicePaymentCodes;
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

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.feature.finance.route.PaymentCodeQuery.amountOf;

/**
 * The invoices kept with a station's finances: the inbox, checking an invoice, cancelling and removing it,
 * and its file. Open to every signed-in member at the route; {@link FinanceInvoiceGuards} and the service
 * decide who reads and handles which invoice.
 */
@Singleton
public class FinanceInvoiceRoutes implements Routes {
    private final FinanceInvoiceService invoices;
    private final FinanceInvoicePaymentService payments;
    private final FinanceInvoiceGuards guards;
    private final InvoicePaymentCodes codes;

    @Inject
    public FinanceInvoiceRoutes(
            FinanceInvoiceService invoices,
            FinanceInvoicePaymentService payments,
            FinanceInvoiceGuards guards,
            InvoicePaymentCodes codes) {
        this.invoices = invoices;
        this.payments = payments;
        this.guards = guards;
        this.codes = codes;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/finance/invoices", this::list, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(prefix + "/finance/invoices", this::upload, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(prefix + "/finance/invoices/{id}", this::get, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(prefix + "/finance/invoices/{id}/file", this::file, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(
                prefix + "/finance/invoices/{id}/payment-code",
                this::paymentCode,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.put(prefix + "/finance/invoices/{id}", this::update, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(
                prefix + "/finance/invoices/{id}/approve",
                this::approve,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.put(
                prefix + "/finance/invoices/{id}/cancelled",
                this::cancel,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.delete(prefix + "/finance/invoices/{id}", this::delete, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(
                prefix + "/finance/invoices/{id}/payment", this::pay, StationPermission.LOGIN, StationModule.FINANCE);
        routes.delete(
                prefix + "/finance/invoices/{id}/payment",
                this::undoPayment,
                StationPermission.LOGIN,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/invoices",
            methods = HttpMethod.GET,
            summary = "List the invoices the caller reads",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoiceView[].class)))
    private void list(Context ctx) {
        ctx.json(invoices.invoices(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/invoices",
            methods = HttpMethod.POST,
            summary = "Put a file into the invoice inbox",
            description =
                    "Multipart: file, title (optional), direction (INCOMING or OUTGOING, INCOMING when left out).",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(type = "multipart/form-data")),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = InvoiceView.class)))
    private void upload(Context ctx) {
        var direction = directionOf(ctx.formParam("direction"));
        var created =
                invoices.upload(StationSession.from(ctx), ctx.uploadedFile("file"), ctx.formParam("title"), direction);
        ctx.status(HttpStatus.CREATED).json(created);
    }

    @OpenApi(
            path = "/api/v1/finance/invoices/{id}",
            methods = HttpMethod.GET,
            summary = "One invoice the caller reads",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoiceView.class)))
    private void get(Context ctx) {
        ctx.json(guards.requireInvoice(StationSession.from(ctx), pathInt(ctx, "id")));
    }

    @OpenApi(
            path = "/api/v1/finance/invoices/{id}/file",
            methods = HttpMethod.GET,
            summary = "The file of an invoice the caller reads",
            description = "A paid invoice is served as its copy with the paid stamp unless the original is asked for.",
            queryParams =
                    @OpenApiParam(
                            name = "original",
                            type = Boolean.class,
                            description = "true for the file as it arrived"),
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "application/octet-stream")))
    private void file(Context ctx) {
        var view = guards.requireInvoiceFile(StationSession.from(ctx), pathInt(ctx, "id"));
        boolean original = Boolean.parseBoolean(ctx.queryParam("original"));
        var data = payments.file(view, original).orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
        FileResponse.send(ctx, view.mimeType(), view.fileName(), data);
    }

    @OpenApi(
            path = "/api/v1/finance/invoices/{id}/payment-code",
            methods = HttpMethod.GET,
            summary = "A payment code a banking app scans to pay an open incoming invoice",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = {
                @OpenApiParam(
                        name = "amountCents",
                        type = Long.class,
                        description = "The amount, the invoice's when left out"),
                @OpenApiParam(name = "text", description = "The purpose, the invoice number when left out")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "image/png")))
    private void paymentCode(Context ctx) {
        var session = StationSession.from(ctx);
        var view = guards.requireInvoice(session, pathInt(ctx, "id"));
        ctx.contentType("image/png").result(codes.codeFor(session, view, amountOf(ctx), ctx.queryParam("text")));
    }

    @OpenApi(
            path = "/api/v1/finance/invoices/{id}",
            methods = HttpMethod.PUT,
            summary = "Change what is known about an invoice",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceInvoiceRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoiceView.class)))
    private void update(Context ctx) {
        var session = StationSession.from(ctx);
        var view = guards.requireInvoice(session, pathInt(ctx, "id"));
        ctx.json(invoices.update(
                session, view, ctx.bodyAsClass(FinanceInvoiceRequest.class).draft()));
    }

    @OpenApi(
            path = "/api/v1/finance/invoices/{id}/approve",
            methods = HttpMethod.POST,
            summary = "Take a checked invoice out of the inbox, so it waits for payment",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoiceView.class)))
    private void approve(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(invoices.approve(session, guards.requireInvoice(session, pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/finance/invoices/{id}/cancelled",
            methods = HttpMethod.PUT,
            summary = "Cancel an open invoice or take a cancelled one back",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = InvoiceCancelRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoiceView.class)))
    private void cancel(Context ctx) {
        var session = StationSession.from(ctx);
        var view = guards.requireInvoice(session, pathInt(ctx, "id"));
        ctx.json(invoices.setCancelled(
                session, view, ctx.bodyAsClass(InvoiceCancelRequest.class).cancelled()));
    }

    @OpenApi(
            path = "/api/v1/finance/invoices/{id}",
            methods = HttpMethod.DELETE,
            summary = "Remove an invoice that is not paid, with its file",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void delete(Context ctx) {
        var session = StationSession.from(ctx);
        invoices.delete(session, guards.requireInvoice(session, pathInt(ctx, "id")));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/invoices/{id}/payment",
            methods = HttpMethod.POST,
            summary = "Pay an open invoice: book its amount on its account and mark it paid",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = InvoicePaymentRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceBooking.class)))
    private void pay(Context ctx) {
        var session = StationSession.from(ctx);
        var view = guards.requireInvoice(session, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(InvoicePaymentRequest.class);
        ctx.status(HttpStatus.CREATED).json(payments.pay(session, view, request.paidOn(), request.purpose()));
    }

    @OpenApi(
            path = "/api/v1/finance/invoices/{id}/payment",
            methods = HttpMethod.DELETE,
            summary = "Undo the payment of an invoice: remove its booking and open it again",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void undoPayment(Context ctx) {
        var session = StationSession.from(ctx);
        payments.undo(session, guards.requireInvoice(session, pathInt(ctx, "id")));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    private static InvoiceDirection directionOf(@Nullable String value) {
        if (value == null || value.isBlank()) return InvoiceDirection.INCOMING;
        try {
            return InvoiceDirection.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw FinanceRefusal.INVOICE_DIRECTION_INVALID.raise();
        }
    }

    /**
     * What is entered about an invoice while checking it.
     *
     * @param amountCents     the gross amount, above zero
     * @param vatRatePermille the VAT rate in tenths of a percent, such as 190 for 19 percent
     * @param vatCents        the VAT contained in the gross amount
     * @param fundId          the fund of a split account it belongs to; kept, or the first fund, when left out
     */
    public record FinanceInvoiceRequest(
            @Nullable InvoiceDirection direction,
            @Nullable Integer accountId,
            @Nullable Integer categoryId,
            @Nullable Integer counterpartyId,
            @Nullable Integer memberId,
            @Nullable String counterpartyName,
            @Nullable String invoiceNumber,
            @Nullable LocalDate invoiceDate,
            @Nullable LocalDate dueDate,
            @Nullable Long amountCents,
            @Nullable Integer vatRatePermille,
            @Nullable Long vatCents,
            @Nullable String note,
            @Nullable Integer fundId) {
        InvoiceDraft draft() {
            return new InvoiceDraft(
                    direction,
                    accountId,
                    categoryId,
                    counterpartyId,
                    memberId,
                    counterpartyName,
                    invoiceNumber,
                    invoiceDate,
                    dueDate,
                    amountCents,
                    vatRatePermille,
                    vatCents,
                    note,
                    fundId);
        }
    }

    /**
     * How an invoice is paid.
     *
     * @param paidOn  the day the money moved
     * @param purpose what the statement shows, the invoice number when left out
     */
    public record InvoicePaymentRequest(
            LocalDate paidOn, @Nullable String purpose) {}

    /** Whether an invoice is cancelled from now on. */
    public record InvoiceCancelRequest(boolean cancelled) {}
}
