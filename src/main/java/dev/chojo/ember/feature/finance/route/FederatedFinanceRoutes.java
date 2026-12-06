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
import dev.chojo.ember.feature.finance.entity.AccountOpening;
import dev.chojo.ember.feature.finance.entity.AccountSummary;
import dev.chojo.ember.feature.finance.entity.BookingLine;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.FederatedFinanceAccount;
import dev.chojo.ember.feature.finance.entity.FederatedFinanceBudgets;
import dev.chojo.ember.feature.finance.entity.FederatedOverviewAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceGivenBudgetSetup;
import dev.chojo.ember.feature.finance.entity.FinanceReachedPartnerAccount;
import dev.chojo.ember.feature.finance.entity.FinanceSharedAccountSetup;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.MemberBankDetails;
import dev.chojo.ember.feature.finance.route.FinanceBookingRoutes.BookingRequest;
import dev.chojo.ember.feature.finance.route.FinanceBookingRoutes.OpeningRequest;
import dev.chojo.ember.feature.finance.route.FinanceInvoiceRoutes.FinanceInvoiceRequest;
import dev.chojo.ember.feature.finance.route.FinanceInvoiceRoutes.InvoiceCancelRequest;
import dev.chojo.ember.feature.finance.route.FinanceInvoiceRoutes.InvoicePaymentRequest;
import dev.chojo.ember.feature.finance.route.FinancePlanningRoutes.BudgetRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceSettings;
import dev.chojo.ember.feature.finance.service.FederatedFinanceGuards;
import dev.chojo.ember.feature.finance.service.FederatedFinanceService;
import dev.chojo.ember.feature.finance.service.FinancePartnerService;
import dev.chojo.ember.feature.members.entity.MemberCompletion;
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

import java.util.UUID;

import static dev.chojo.ember.api.RouteSupport.pathInt;
import static dev.chojo.ember.api.RouteSupport.pathUuid;

/**
 * The finances partner stations share with this station: their accounts, read and kept from here, their budgets,
 * and naming who of this station reaches them. Open to every signed-in member at the route, except naming the
 * people, which needs the finance management permission; who reaches which account or budget the services decide,
 * and the keeping station decides again.
 */
@Singleton
public class FederatedFinanceRoutes implements Routes {
    private static final String BASE = "/federated/finance";
    private static final String ACCOUNT = BASE + "/{stationUid}/accounts/{accountUid}";
    private static final String INVOICE = ACCOUNT + "/invoices/{invoiceId}";
    private static final String API = "/api/v1";
    private static final String PNG = "image/png";

    private final FederatedFinanceService finance;
    private final FinancePartnerService partners;
    private final FederatedFinanceGuards guards;

    @Inject
    public FederatedFinanceRoutes(
            FederatedFinanceService finance, FinancePartnerService partners, FederatedFinanceGuards guards) {
        this.finance = finance;
        this.partners = partners;
        this.guards = guards;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        var login = StationPermission.LOGIN;
        var manager = StationPermission.FINANCE_MANAGER;
        var module = StationModule.FINANCE;
        routes.get(prefix + BASE + "/accounts", this::accounts, login, module);
        routes.get(prefix + BASE + "/reached-accounts", this::reachedAccounts, login, module);
        routes.get(prefix + BASE + "/overview", this::overview, login, module);
        routes.get(prefix + BASE + "/budgets", this::budgets, login, module);
        routes.get(prefix + BASE + "/shared-accounts", this::sharedAccounts, manager, module);
        routes.put(prefix + BASE + "/shared-accounts/{id}", this::setRoles, manager, module);
        routes.get(prefix + BASE + "/given-budgets", this::givenBudgets, manager, module);
        routes.put(prefix + BASE + "/given-budgets/{id}", this::setOwners, manager, module);
        routes.post(prefix + BASE + "/{stationUid}/budgets", this::createPart, login, module);
        routes.put(prefix + BASE + "/{stationUid}/budgets/{budgetId}", this::changePart, login, module);
        routes.delete(prefix + BASE + "/{stationUid}/budgets/{budgetId}", this::removePart, login, module);
        routes.get(prefix + ACCOUNT, this::account, login, module);
        routes.get(prefix + ACCOUNT + "/settings", this::settings, login, module);
        routes.get(prefix + ACCOUNT + "/summary", this::summary, login, module);
        routes.get(prefix + ACCOUNT + "/bookings", this::bookings, login, module);
        routes.post(prefix + ACCOUNT + "/bookings", this::book, login, module);
        routes.put(prefix + ACCOUNT + "/bookings/{bookingId}", this::rebook, login, module);
        routes.delete(prefix + ACCOUNT + "/bookings/{bookingId}", this::unbook, login, module);
        routes.put(prefix + ACCOUNT + "/opening", this::opening, login, module);
        routes.get(prefix + ACCOUNT + "/invoices", this::invoices, login, module);
        routes.post(prefix + ACCOUNT + "/invoices", this::upload, login, module);
        routes.get(prefix + INVOICE, this::invoice, login, module);
        routes.get(prefix + INVOICE + "/file", this::file, login, module);
        routes.put(prefix + INVOICE, this::changeInvoice, login, module);
        routes.post(prefix + INVOICE + "/approve", this::approve, login, module);
        routes.put(prefix + INVOICE + "/cancelled", this::cancel, login, module);
        routes.delete(prefix + INVOICE, this::removeInvoice, login, module);
        routes.post(prefix + INVOICE + "/payment", this::pay, login, module);
        routes.delete(prefix + INVOICE + "/payment", this::undoPayment, login, module);
        routes.get(prefix + ACCOUNT + "/counterparties", this::counterparties, login, module);
        routes.get(prefix + ACCOUNT + "/members", this::members, login, module);
        routes.get(prefix + ACCOUNT + "/member-banks", this::memberBanks, login, module);
        routes.get(prefix + ACCOUNT + "/payment-code", this::paymentCode, login, module);
    }

    @OpenApi(
            path = "/api/v1/federated/finance/reached-accounts",
            methods = HttpMethod.GET,
            summary = "The accounts partner stations share that the caller reaches, as this station knows them",
            tags = {"Finance"},
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = FinanceReachedPartnerAccount[].class)))
    private void reachedAccounts(Context ctx) {
        ctx.json(partners.reachedAccounts(StationSession.from(ctx)));
    }

    @OpenApi(
            path = API + BASE + "/accounts",
            methods = HttpMethod.GET,
            summary = "The accounts partner stations share that the caller reaches",
            tags = {"Finance"},
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = FederatedFinanceAccount[].class)))
    private void accounts(Context ctx) {
        ctx.json(finance.accounts(StationSession.from(ctx)));
    }

    @OpenApi(
            path = API + BASE + "/overview",
            methods = HttpMethod.GET,
            summary = "The shared accounts the caller reaches at a glance",
            tags = {"Finance"},
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = FederatedOverviewAccount[].class)))
    private void overview(Context ctx) {
        ctx.json(finance.overview(StationSession.from(ctx)));
    }

    @OpenApi(
            path = API + BASE + "/budgets",
            methods = HttpMethod.GET,
            summary = "The budgets of partner stations the caller sees",
            tags = {"Finance"},
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = FederatedFinanceBudgets[].class)))
    private void budgets(Context ctx) {
        ctx.json(finance.budgets(StationSession.from(ctx)));
    }

    @OpenApi(
            path = API + BASE + "/shared-accounts",
            methods = HttpMethod.GET,
            summary = "The accounts partner stations share with this station, with who of it reaches them",
            tags = {"Finance"},
            responses =
                    @OpenApiResponse(
                            status = "200",
                            content = @OpenApiContent(from = FinanceSharedAccountSetup[].class)))
    private void sharedAccounts(Context ctx) {
        ctx.json(partners.sharedAccounts(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = API + BASE + "/shared-accounts/{id}",
            methods = HttpMethod.PUT,
            summary = "Name who of this station keeps the books of a shared account and who reads it",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = SharedAccountRolesRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void setRoles(Context ctx) {
        var request = ctx.bodyAsClass(SharedAccountRolesRequest.class);
        partners.setRoles(
                StationSession.from(ctx).stationId(), pathInt(ctx, "id"), request.bookkeepers(), request.viewers());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = API + BASE + "/given-budgets",
            methods = HttpMethod.GET,
            summary = "The budgets partner stations give to this station, with who of it owns them",
            tags = {"Finance"},
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceGivenBudgetSetup[].class)))
    private void givenBudgets(Context ctx) {
        ctx.json(partners.givenBudgets(StationSession.from(ctx).stationId()));
    }

    @OpenApi(
            path = API + BASE + "/given-budgets/{id}",
            methods = HttpMethod.PUT,
            summary = "Name who of this station owns a budget a partner station gives to it",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = GivenBudgetOwnersRequest.class)),
            responses = @OpenApiResponse(status = "204"))
    private void setOwners(Context ctx) {
        var request = ctx.bodyAsClass(GivenBudgetOwnersRequest.class);
        partners.setOwners(StationSession.from(ctx).stationId(), pathInt(ctx, "id"), request.owners());
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = API + BASE + "/{stationUid}/budgets",
            methods = HttpMethod.POST,
            summary = "Split a part off a budget a partner station gives to this station",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BudgetRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceBudget.class)))
    private void createPart(Context ctx) {
        var request = ctx.bodyAsClass(BudgetRequest.class);
        ctx.status(HttpStatus.CREATED)
                .json(finance.createPart(StationSession.from(ctx), stationOf(ctx), request.draft()));
    }

    @OpenApi(
            path = API + BASE + "/{stationUid}/budgets/{budgetId}",
            methods = HttpMethod.PUT,
            summary = "Change a part of a budget a partner station gives to this station",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "budgetId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BudgetRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceBudget.class)))
    private void changePart(Context ctx) {
        var request = ctx.bodyAsClass(BudgetRequest.class);
        ctx.json(finance.changePart(
                StationSession.from(ctx), stationOf(ctx), pathInt(ctx, "budgetId"), request.draft()));
    }

    @OpenApi(
            path = API + BASE + "/{stationUid}/budgets/{budgetId}",
            methods = HttpMethod.DELETE,
            summary = "Remove a part of a budget a partner station gives to this station",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "budgetId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void removePart(Context ctx) {
        finance.removePart(StationSession.from(ctx), stationOf(ctx), pathInt(ctx, "budgetId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = API + ACCOUNT,
            methods = HttpMethod.GET,
            summary = "A shared account the caller reaches",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            responses =
                    @OpenApiResponse(status = "200", content = @OpenApiContent(from = FederatedFinanceAccount.class)))
    private void account(Context ctx) {
        ctx.json(finance.account(StationSession.from(ctx), stationOf(ctx), accountOf(ctx)));
    }

    @OpenApi(
            path = API + ACCOUNT + "/settings",
            methods = HttpMethod.GET,
            summary = "How the station keeping a shared account keeps its finances, with its categories",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = RemoteFinanceSettings.class)))
    private void settings(Context ctx) {
        ctx.json(finance.settings(StationSession.from(ctx), stationOf(ctx), accountOf(ctx)));
    }

    @OpenApi(
            path = API + ACCOUNT + "/summary",
            methods = HttpMethod.GET,
            summary = "What a shared account held and moved in one financial year",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            queryParams = @OpenApiParam(name = "year", type = Integer.class),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AccountSummary.class)))
    private void summary(Context ctx) {
        ctx.json(finance.summary(StationSession.from(ctx), stationOf(ctx), accountOf(ctx), yearOf(ctx)));
    }

    @OpenApi(
            path = API + ACCOUNT + "/bookings",
            methods = HttpMethod.GET,
            summary = "The bookings of a shared account in one financial year",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            queryParams = @OpenApiParam(name = "year", type = Integer.class),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = BookingLine[].class)))
    private void bookings(Context ctx) {
        ctx.json(finance.bookings(StationSession.from(ctx), stationOf(ctx), accountOf(ctx), yearOf(ctx)));
    }

    @OpenApi(
            path = API + ACCOUNT + "/bookings",
            methods = HttpMethod.POST,
            summary = "Book money on a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BookingRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceBooking.class)))
    private void book(Context ctx) {
        var request = ctx.bodyAsClass(BookingRequest.class);
        ctx.status(HttpStatus.CREATED)
                .json(finance.book(StationSession.from(ctx), stationOf(ctx), accountOf(ctx), request.draft()));
    }

    @OpenApi(
            path = API + ACCOUNT + "/bookings/{bookingId}",
            methods = HttpMethod.PUT,
            summary = "Change a booking on a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "bookingId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BookingRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceBooking.class)))
    private void rebook(Context ctx) {
        var request = ctx.bodyAsClass(BookingRequest.class);
        ctx.json(finance.rebook(
                StationSession.from(ctx), stationOf(ctx), accountOf(ctx), pathInt(ctx, "bookingId"), request.draft()));
    }

    @OpenApi(
            path = API + ACCOUNT + "/bookings/{bookingId}",
            methods = HttpMethod.DELETE,
            summary = "Remove a booking from a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "bookingId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void unbook(Context ctx) {
        finance.unbook(StationSession.from(ctx), stationOf(ctx), accountOf(ctx), pathInt(ctx, "bookingId"));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = API + ACCOUNT + "/opening",
            methods = HttpMethod.PUT,
            summary = "Set the day a shared account's books start and what it held then",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = OpeningRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AccountOpening.class)))
    private void opening(Context ctx) {
        var request = ctx.bodyAsClass(OpeningRequest.class);
        ctx.json(finance.opening(
                StationSession.from(ctx),
                stationOf(ctx),
                accountOf(ctx),
                request.openingOn(),
                request.openingBalanceCents()));
    }

    @OpenApi(
            path = API + ACCOUNT + "/invoices",
            methods = HttpMethod.GET,
            summary = "The invoices on a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoiceView[].class)))
    private void invoices(Context ctx) {
        ctx.json(finance.invoices(StationSession.from(ctx), stationOf(ctx), accountOf(ctx)));
    }

    @OpenApi(
            path = API + ACCOUNT + "/invoices",
            methods = HttpMethod.POST,
            summary = "Put a file in as an invoice on a shared account",
            description = "Multipart: file (at most 10 MB), title (optional), direction (INCOMING or OUTGOING).",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = InvoiceView.class)))
    private void upload(Context ctx) {
        String direction = ctx.formParam("direction");
        InvoiceDirection parsed;
        try {
            parsed = direction == null || direction.isBlank()
                    ? InvoiceDirection.INCOMING
                    : InvoiceDirection.valueOf(direction);
        } catch (IllegalArgumentException e) {
            throw FinanceRefusal.INVOICE_DIRECTION_INVALID.raise();
        }
        ctx.status(HttpStatus.CREATED)
                .json(finance.upload(
                        StationSession.from(ctx),
                        stationOf(ctx),
                        accountOf(ctx),
                        ctx.uploadedFile("file"),
                        ctx.formParam("title"),
                        parsed));
    }

    @OpenApi(
            path = API + INVOICE,
            methods = HttpMethod.GET,
            summary = "An invoice on a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "invoiceId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoiceView.class)))
    private void invoice(Context ctx) {
        ctx.json(finance.invoice(StationSession.from(ctx), stationOf(ctx), accountOf(ctx), invoiceOf(ctx)));
    }

    @OpenApi(
            path = API + INVOICE + "/file",
            methods = HttpMethod.GET,
            summary = "The file of an invoice on a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "invoiceId", type = Integer.class, required = true)
            },
            queryParams = @OpenApiParam(name = "original", type = Boolean.class),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = "application/octet-stream")))
    private void file(Context ctx) {
        var file = finance.invoiceFile(
                StationSession.from(ctx),
                stationOf(ctx),
                accountOf(ctx),
                invoiceOf(ctx),
                Boolean.parseBoolean(ctx.queryParam("original")));
        FileResponse.send(ctx, file.mimeType(), file.fileName(), file.data());
    }

    @OpenApi(
            path = API + INVOICE,
            methods = HttpMethod.PUT,
            summary = "Change what is known about an invoice on a shared account; its account stays",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "invoiceId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = FinanceInvoiceRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoiceView.class)))
    private void changeInvoice(Context ctx) {
        var request = ctx.bodyAsClass(FinanceInvoiceRequest.class);
        ctx.json(finance.changeInvoice(
                StationSession.from(ctx), stationOf(ctx), accountOf(ctx), invoiceOf(ctx), request.draft()));
    }

    @OpenApi(
            path = API + INVOICE + "/approve",
            methods = HttpMethod.POST,
            summary = "Take a checked invoice on a shared account out of the inbox",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "invoiceId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoiceView.class)))
    private void approve(Context ctx) {
        ctx.json(finance.approve(StationSession.from(ctx), stationOf(ctx), accountOf(ctx), invoiceOf(ctx)));
    }

    @OpenApi(
            path = API + INVOICE + "/cancelled",
            methods = HttpMethod.PUT,
            summary = "Cancel an invoice on a shared account, or take a cancelled one back",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "invoiceId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = InvoiceCancelRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = InvoiceView.class)))
    private void cancel(Context ctx) {
        var request = ctx.bodyAsClass(InvoiceCancelRequest.class);
        ctx.json(finance.cancel(
                StationSession.from(ctx), stationOf(ctx), accountOf(ctx), invoiceOf(ctx), request.cancelled()));
    }

    @OpenApi(
            path = API + INVOICE,
            methods = HttpMethod.DELETE,
            summary = "Remove an invoice on a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "invoiceId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void removeInvoice(Context ctx) {
        finance.removeInvoice(StationSession.from(ctx), stationOf(ctx), accountOf(ctx), invoiceOf(ctx));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = API + INVOICE + "/payment",
            methods = HttpMethod.POST,
            summary = "Pay an open invoice on a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "invoiceId", type = Integer.class, required = true)
            },
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = InvoicePaymentRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceBooking.class)))
    private void pay(Context ctx) {
        var request = ctx.bodyAsClass(InvoicePaymentRequest.class);
        ctx.json(finance.pay(
                StationSession.from(ctx),
                stationOf(ctx),
                accountOf(ctx),
                invoiceOf(ctx),
                request.paidOn(),
                request.purpose()));
    }

    @OpenApi(
            path = API + INVOICE + "/payment",
            methods = HttpMethod.DELETE,
            summary = "Undo the payment of an invoice on a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true),
                @OpenApiParam(name = "invoiceId", type = Integer.class, required = true)
            },
            responses = @OpenApiResponse(status = "204"))
    private void undoPayment(Context ctx) {
        finance.undoPayment(StationSession.from(ctx), stationOf(ctx), accountOf(ctx), invoiceOf(ctx));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = API + ACCOUNT + "/counterparties",
            methods = HttpMethod.GET,
            summary = "The address book of the station keeping a shared account, for its bookkeepers",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = Counterparty[].class)))
    private void counterparties(Context ctx) {
        ctx.json(finance.counterparties(StationSession.from(ctx), stationOf(ctx), accountOf(ctx)));
    }

    @OpenApi(
            path = API + ACCOUNT + "/members",
            methods = HttpMethod.GET,
            summary = "The members of the station keeping a shared account, for its bookkeepers",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberCompletion[].class)))
    private void members(Context ctx) {
        ctx.json(finance.members(StationSession.from(ctx), stationOf(ctx), accountOf(ctx)));
    }

    @OpenApi(
            path = API + ACCOUNT + "/member-banks",
            methods = HttpMethod.GET,
            summary = "The members' bank details of the station keeping a shared account, for its bookkeepers",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberBankDetails[].class)))
    private void memberBanks(Context ctx) {
        ctx.json(finance.memberBanks(StationSession.from(ctx), stationOf(ctx), accountOf(ctx)));
    }

    @OpenApi(
            path = API + ACCOUNT + "/payment-code",
            methods = HttpMethod.GET,
            summary = "A payment code for an address book entry or a member of the station keeping a shared account",
            tags = {"Finance"},
            pathParams = {
                @OpenApiParam(name = "stationUid", type = UUID.class, required = true),
                @OpenApiParam(name = "accountUid", type = UUID.class, required = true)
            },
            queryParams = {
                @OpenApiParam(name = "counterpartyId", type = Integer.class),
                @OpenApiParam(name = "memberId", type = Integer.class),
                @OpenApiParam(name = "amountCents", type = Long.class),
                @OpenApiParam(name = "text")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = PNG)))
    private void paymentCode(Context ctx) {
        var code = finance.paymentCode(
                StationSession.from(ctx),
                stationOf(ctx),
                accountOf(ctx),
                queryInt(ctx, "counterpartyId"),
                queryInt(ctx, "memberId"),
                queryLong(ctx, "amountCents"),
                ctx.queryParam("text"));
        ctx.contentType(PNG).result(code.data());
    }

    private UUID stationOf(Context ctx) {
        return guards.requireSharingStation(StationSession.from(ctx), pathUuid(ctx, "stationUid"));
    }

    private static UUID accountOf(Context ctx) {
        return pathUuid(ctx, "accountUid");
    }

    private static int invoiceOf(Context ctx) {
        return pathInt(ctx, "invoiceId");
    }

    private static @Nullable Integer yearOf(Context ctx) {
        return queryInt(ctx, "year");
    }

    private static @Nullable Integer queryInt(Context ctx, String name) {
        String value = ctx.queryParam(name);
        if (value == null || value.isBlank()) return null;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw FinanceRefusal.FINANCIAL_YEAR_INVALID.raise();
        }
    }

    private static @Nullable Long queryLong(Context ctx, String name) {
        String value = ctx.queryParam(name);
        if (value == null || value.isBlank()) return null;
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE.raise();
        }
    }

    /**
     * Who of this station keeps the books of a shared account and who reads it.
     *
     * @param bookkeepers who keeps its books, kept only where it is shared as manager
     * @param viewers     who reads it
     */
    public record SharedAccountRolesRequest(
            @Nullable RestrictionAudience bookkeepers,
            @Nullable RestrictionAudience viewers) {}

    /**
     * Who of this station owns a budget a partner station gives to it.
     *
     * @param owners who owns it
     */
    public record GivenBudgetOwnersRequest(@Nullable RestrictionAudience owners) {}
}
