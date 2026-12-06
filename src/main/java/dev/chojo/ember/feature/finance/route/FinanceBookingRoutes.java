/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.AccountOpening;
import dev.chojo.ember.feature.finance.entity.AccountSummary;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.BookingLine;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.TransferDraft;
import dev.chojo.ember.feature.finance.service.FinanceBookingGuards;
import dev.chojo.ember.feature.finance.service.FinanceBookingService;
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

/**
 * Bookings on a station's accounts, transfers between them and what an account holds. Open to every
 * signed-in member at the route; reading follows the account's readers and booking its bookkeepers, which
 * {@link FinanceBookingGuards} and the service decide.
 */
@Singleton
public class FinanceBookingRoutes implements Routes {
    private final FinanceBookingService bookings;
    private final FinanceBookingGuards guards;

    @Inject
    public FinanceBookingRoutes(FinanceBookingService bookings, FinanceBookingGuards guards) {
        this.bookings = bookings;
        this.guards = guards;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/finance/accounts/{id}/bookings", this::list, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(
                prefix + "/finance/accounts/{id}/bookings",
                this::create,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.get(
                prefix + "/finance/accounts/{id}/summary",
                this::summary,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.put(
                prefix + "/finance/accounts/{id}/opening",
                this::opening,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.put(prefix + "/finance/bookings/{id}", this::update, StationPermission.LOGIN, StationModule.FINANCE);
        routes.delete(prefix + "/finance/bookings/{id}", this::delete, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(prefix + "/finance/transfers", this::transfer, StationPermission.LOGIN, StationModule.FINANCE);
        routes.put(
                prefix + "/finance/transfers/{id}",
                this::updateTransfer,
                StationPermission.LOGIN,
                StationModule.FINANCE);
    }

    private static @Nullable Integer fundOf(Context ctx) {
        String value = ctx.queryParam("fundId");
        if (value == null || value.isBlank()) return null;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw FinanceRefusal.FUND_NOT_HERE.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/bookings",
            methods = HttpMethod.GET,
            summary = "The bookings of an account, or of one fund of it, in one financial year",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = {
                @OpenApiParam(
                        name = "year",
                        type = Integer.class,
                        description = "The financial year, the current one when left out"),
                @OpenApiParam(
                        name = "fundId",
                        type = Integer.class,
                        description =
                                "One fund of a split account, for its bookings only; required for whoever reads that fund only")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = BookingLine[].class)))
    private void list(Context ctx) {
        var session = StationSession.from(ctx);
        var account = guards.requireAccount(session, pathInt(ctx, "id"), fundOf(ctx));
        ctx.json(bookings.bookings(session, account, yearOf(ctx, session)));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/summary",
            methods = HttpMethod.GET,
            summary = "What an account, or one fund of it, held and moved in one financial year",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = {
                @OpenApiParam(
                        name = "year",
                        type = Integer.class,
                        description = "The financial year, the current one when left out"),
                @OpenApiParam(
                        name = "fundId",
                        type = Integer.class,
                        description =
                                "One fund of a split account, for its bookings only; required for whoever reads that fund only")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AccountSummary.class)))
    private void summary(Context ctx) {
        var session = StationSession.from(ctx);
        var account = guards.requireAccount(session, pathInt(ctx, "id"), fundOf(ctx));
        ctx.json(bookings.summary(account, yearOf(ctx, session)));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/opening",
            methods = HttpMethod.PUT,
            summary = "Set the day an account's books start and what it held then",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = OpeningRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = AccountOpening.class)))
    private void opening(Context ctx) {
        var session = StationSession.from(ctx);
        var account = guards.requireAccount(session, pathInt(ctx, "id"));
        var request = ctx.bodyAsClass(OpeningRequest.class);
        ctx.json(bookings.setOpening(account, request.openingOn(), request.openingBalanceCents()));
    }

    @OpenApi(
            path = "/api/v1/finance/accounts/{id}/bookings",
            methods = HttpMethod.POST,
            summary = "Book money on an account",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BookingRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceBooking.class)))
    private void create(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(BookingRequest.class);
        var account = guards.requireBookkeeper(session, pathInt(ctx, "id"), request.fundId());
        ctx.status(HttpStatus.CREATED).json(bookings.create(session, account, request.draft()));
    }

    @OpenApi(
            path = "/api/v1/finance/bookings/{id}",
            methods = HttpMethod.PUT,
            summary = "Change a booking that is not part of a transfer",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = BookingRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceBooking.class)))
    private void update(Context ctx) {
        var session = StationSession.from(ctx);
        var booking = guards.requireBooking(session, pathInt(ctx, "id"));
        ctx.json(bookings.update(
                session, booking, ctx.bodyAsClass(BookingRequest.class).draft()));
    }

    @OpenApi(
            path = "/api/v1/finance/bookings/{id}",
            methods = HttpMethod.DELETE,
            summary = "Remove a booking, or both bookings of a transfer",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void delete(Context ctx) {
        var session = StationSession.from(ctx);
        bookings.delete(session, guards.requireBooking(session, pathInt(ctx, "id")));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/transfers",
            methods = HttpMethod.POST,
            summary = "Move money from one account of the station to another",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = TransferRequest.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = FinanceBooking[].class)))
    private void transfer(Context ctx) {
        var request = ctx.bodyAsClass(TransferRequest.class);
        ctx.status(HttpStatus.CREATED).json(bookings.transfer(StationSession.from(ctx), request.draft()));
    }

    @OpenApi(
            path = "/api/v1/finance/transfers/{id}",
            methods = HttpMethod.PUT,
            summary = "Change the day, amount and purpose of a transfer, given either of its bookings",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = TransferRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = FinanceBooking[].class)))
    private void updateTransfer(Context ctx) {
        var session = StationSession.from(ctx);
        var booking = guards.requireBooking(session, pathInt(ctx, "id"));
        ctx.json(bookings.updateTransfer(
                session, booking, ctx.bodyAsClass(TransferRequest.class).draft()));
    }

    private int yearOf(Context ctx, StationSession session) {
        String year = ctx.queryParam("year");
        if (year == null || year.isBlank()) return bookings.currentYear(session);
        try {
            return Integer.parseInt(year);
        } catch (NumberFormatException e) {
            throw FinanceRefusal.FINANCIAL_YEAR_INVALID.raise();
        }
    }

    /**
     * When an account's books start.
     *
     * @param openingOn           the day, null for none
     * @param openingBalanceCents what the account held on that day
     */
    public record OpeningRequest(@Nullable LocalDate openingOn, long openingBalanceCents) {}

    /**
     * A booking as entered.
     *
     * @param amountCents      above zero for money coming in, below zero for money going out
     * @param counterpartyId   the address book entry the money went to or came from
     * @param memberId         the member it went to or came from; never together with an entry
     * @param counterpartyName a name typed by hand when neither is chosen
     */
    public record BookingRequest(
            @Nullable LocalDate bookedOn,
            long amountCents,
            @Nullable Integer categoryId,
            @Nullable Integer counterpartyId,
            @Nullable Integer memberId,
            @Nullable String counterpartyName,
            @Nullable String purpose,
            @Nullable Integer fundId) {
        BookingDraft draft() {
            return new BookingDraft(
                    bookedOn, amountCents, categoryId, counterpartyId, memberId, counterpartyName, purpose, fundId);
        }
    }

    /**
     * A transfer as entered.
     *
     * @param amountCents what moves from the first account to the second, above zero
     */
    public record TransferRequest(
            int fromAccountId,
            int toAccountId,
            @Nullable LocalDate bookedOn,
            long amountCents,
            @Nullable String purpose,
            @Nullable Integer fromFundId,
            @Nullable Integer toFundId) {
        TransferDraft draft() {
            return new TransferDraft(fromAccountId, toAccountId, bookedOn, amountCents, purpose, fromFundId, toFundId);
        }
    }
}
