/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.lending.entity.CartOwner;
import dev.chojo.ember.feature.lending.route.LendingCartRoutes.CartDetails;
import dev.chojo.ember.feature.lending.route.LendingCartRoutes.CartView;
import dev.chojo.ember.feature.lending.route.LendingCartRoutes.QuantityBody;
import dev.chojo.ember.feature.lending.route.OwnLoanRoutes.OwnLoanView;
import dev.chojo.ember.feature.lending.service.LendingCartService;
import dev.chojo.ember.feature.lending.service.LendingCartService.CartLineCheck;
import dev.chojo.ember.feature.lending.service.LendingCartService.NewCartLine;
import dev.chojo.ember.feature.lending.service.MemberCartService;
import dev.chojo.ember.feature.lending.service.MemberLoanService;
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

import java.util.List;
import java.util.Objects;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * A member's own list of gear to borrow from their station: reading it, changing it, asking whether it is still
 * free, and sending it as a request. Every route reaches only the list of the member signed in.
 */
@Singleton
public class OwnLendingCartRoutes implements Routes {
    private final MemberCartService service;
    private final LendingCartService carts;
    private final MemberLoanService loans;

    @Inject
    public OwnLendingCartRoutes(MemberCartService service, LendingCartService carts, MemberLoanService loans) {
        this.service = service;
        this.carts = carts;
        this.loans = loans;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/lending/own/cart",
                this::getCart,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.put(
                prefix + "/lending/own/cart",
                this::setDetails,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.post(
                prefix + "/lending/own/cart/lines",
                this::addLine,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.put(
                prefix + "/lending/own/cart/lines/{lineId}",
                this::setQuantity,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.delete(
                prefix + "/lending/own/cart/lines/{lineId}",
                this::removeLine,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/own/cart/check",
                this::check,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.post(
                prefix + "/lending/own/cart/checkout",
                this::checkout,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
    }

    private static CartOwner owner(StationSession session) {
        return CartOwner.member(session.stationId(), session.member().id());
    }

    @OpenApi(
            path = "/api/v1/lending/own/cart",
            methods = HttpMethod.GET,
            summary = "The member's own list of gear to borrow from the station",
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = CartView.class)))
    private void getCart(Context ctx) {
        ctx.json(view(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/lending/own/cart",
            methods = HttpMethod.PUT,
            summary = "Sets the days, the occasion and the note of the member's own list",
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CartDetails.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = CartView.class)))
    private void setDetails(Context ctx) {
        var session = StationSession.from(ctx);
        var body = ctx.bodyAsClass(CartDetails.class);
        service.setDetails(
                owner(session),
                body.dateFrom(),
                body.dateTo(),
                Objects.requireNonNullElse(body.occasion(), ""),
                Objects.requireNonNullElse(body.note(), ""));
        ctx.json(view(session));
    }

    @OpenApi(
            path = "/api/v1/lending/own/cart/lines",
            methods = HttpMethod.POST,
            summary = "Puts gear of the station in the member's own list, adding to the same line where there is one",
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = NewCartLine.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = CartView.class)))
    private void addLine(Context ctx) {
        var session = StationSession.from(ctx);
        service.add(owner(session), ctx.bodyAsClass(NewCartLine.class));
        ctx.status(HttpStatus.CREATED).json(view(session));
    }

    @OpenApi(
            path = "/api/v1/lending/own/cart/lines/{lineId}",
            methods = HttpMethod.PUT,
            summary = "Sets how many of a counted line of the member's own list are wanted",
            pathParams = @OpenApiParam(name = "lineId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = QuantityBody.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = CartView.class)))
    private void setQuantity(Context ctx) {
        var session = StationSession.from(ctx);
        service.setQuantity(
                owner(session),
                pathInt(ctx, "lineId"),
                ctx.bodyAsClass(QuantityBody.class).quantity());
        ctx.json(view(session));
    }

    @OpenApi(
            path = "/api/v1/lending/own/cart/lines/{lineId}",
            methods = HttpMethod.DELETE,
            summary = "Takes a line out of the member's own list",
            pathParams = @OpenApiParam(name = "lineId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = CartView.class)))
    private void removeLine(Context ctx) {
        var session = StationSession.from(ctx);
        service.remove(owner(session), pathInt(ctx, "lineId"));
        ctx.json(view(session));
    }

    @OpenApi(
            path = "/api/v1/lending/own/cart/check",
            methods = HttpMethod.GET,
            summary = "What of the member's own list is free on its days",
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = CartLineCheck[].class)))
    private void check(Context ctx) {
        ctx.json(service.check(owner(StationSession.from(ctx))));
    }

    @OpenApi(
            path = "/api/v1/lending/own/cart/checkout",
            methods = HttpMethod.POST,
            summary = "Sends the member's own list to the station as one request",
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = OwnLoanView.class)))
    private void checkout(Context ctx) {
        var session = StationSession.from(ctx);
        var loan = loans.checkout(owner(session));
        ctx.status(HttpStatus.CREATED)
                .json(OwnLoanView.of(
                        loan,
                        loans.today(session.stationId()),
                        loans.depositsOf(List.of(loan)).get(loan.id())));
    }

    private CartView view(StationSession session) {
        CartOwner owner = owner(session);
        var cart = service.cart(owner);
        var lines = service.lines(owner);
        return CartView.of(
                cart,
                lines,
                uid -> carts.stationName(uid, session.stationId()),
                loans.listPrices(session.stationId(), lines, cart.dateFrom(), cart.dateTo()));
    }
}
