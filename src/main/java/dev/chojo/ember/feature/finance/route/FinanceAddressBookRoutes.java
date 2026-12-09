/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.MemberBankDetails;
import dev.chojo.ember.feature.finance.service.FinanceAddressBookGuards;
import dev.chojo.ember.feature.finance.service.FinanceAddressBookService;
import dev.chojo.ember.feature.finance.service.FinanceBankReads;
import dev.chojo.ember.feature.finance.service.PaymentCodeService;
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
import static dev.chojo.ember.feature.finance.route.PaymentCodeQuery.amountOf;

/**
 * The finance address book, members' own bank details and the payment codes built from them.
 *
 * <p>Open to every signed-in member at the route: the address book and other members' bank details are
 * checked in {@link FinanceAddressBookGuards} against keeping the books of an account or a fund, reads go through
 * {@link FinanceBankReads}, which gives fund bookkeepers their payees only and records those reads, changes take a
 * bookkeeper of a whole account, and a member's own bank details are always their own to read and change.
 */
@Singleton
public class FinanceAddressBookRoutes implements Routes {
    private static final String PNG = "image/png";

    private final FinanceAddressBookService book;
    private final FinanceAddressBookGuards guards;
    private final FinanceBankReads reads;

    @Inject
    public FinanceAddressBookRoutes(
            FinanceAddressBookService book, FinanceAddressBookGuards guards, FinanceBankReads reads) {
        this.book = book;
        this.guards = guards;
        this.reads = reads;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(prefix + "/finance/counterparties", this::list, StationPermission.LOGIN, StationModule.FINANCE);
        routes.post(prefix + "/finance/counterparties", this::create, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(prefix + "/finance/counterparties/{id}", this::one, StationPermission.LOGIN, StationModule.FINANCE);
        routes.put(
                prefix + "/finance/counterparties/{id}", this::update, StationPermission.LOGIN, StationModule.FINANCE);
        routes.put(
                prefix + "/finance/counterparties/{id}/archived",
                this::archive,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.delete(
                prefix + "/finance/counterparties/{id}", this::delete, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(
                prefix + "/finance/counterparties/{id}/payment-code",
                this::counterpartyCode,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.get(prefix + "/finance/me/bank", this::ownBank, StationPermission.LOGIN, StationModule.FINANCE);
        routes.put(prefix + "/finance/me/bank", this::saveOwnBank, StationPermission.LOGIN, StationModule.FINANCE);
        routes.delete(prefix + "/finance/me/bank", this::deleteOwnBank, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(prefix + "/finance/members/bank", this::memberBanks, StationPermission.LOGIN, StationModule.FINANCE);
        routes.get(
                prefix + "/finance/members/{memberId}/bank",
                this::memberBank,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.put(
                prefix + "/finance/members/{memberId}/bank",
                this::saveMemberBank,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.delete(
                prefix + "/finance/members/{memberId}/bank",
                this::deleteMemberBank,
                StationPermission.LOGIN,
                StationModule.FINANCE);
        routes.get(
                prefix + "/finance/members/{memberId}/payment-code",
                this::memberCode,
                StationPermission.LOGIN,
                StationModule.FINANCE);
    }

    @OpenApi(
            path = "/api/v1/finance/counterparties",
            methods = HttpMethod.GET,
            summary = "List the station's finance address book",
            description = "For the people who keep the books of at least one account.",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = Counterparty[].class)))
    private void list(Context ctx) {
        ctx.json(reads.counterparties(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/counterparties",
            methods = HttpMethod.POST,
            summary = "Add an entry to the finance address book",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CounterpartyDraft.class)),
            responses = @OpenApiResponse(status = "201", content = @OpenApiContent(from = Counterparty.class)))
    private void create(Context ctx) {
        var request = ctx.bodyAsClass(CounterpartyDraft.class);
        ctx.status(HttpStatus.CREATED).json(book.create(StationSession.from(ctx), request));
    }

    @OpenApi(
            path = "/api/v1/finance/counterparties/{id}",
            methods = HttpMethod.GET,
            summary = "One entry of the finance address book with its bank details",
            description = "Any entry for whoever keeps the books of a whole account; a payee of their fund for whoever"
                    + " keeps the books of a fund, which is recorded.",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = Counterparty.class)))
    private void one(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(reads.counterparty(session, guards.requireCounterparty(session, pathInt(ctx, "id"))));
    }

    @OpenApi(
            path = "/api/v1/finance/counterparties/{id}",
            methods = HttpMethod.PUT,
            summary = "Change an entry of the finance address book",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = CounterpartyDraft.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = Counterparty.class)))
    private void update(Context ctx) {
        var session = StationSession.from(ctx);
        var request = ctx.bodyAsClass(CounterpartyDraft.class);
        ctx.json(book.update(
                guards.requireCounterpartyToChange(session, pathInt(ctx, "id")), request, ChangeActor.of(session)));
    }

    @OpenApi(
            path = "/api/v1/finance/counterparties/{id}/archived",
            methods = HttpMethod.PUT,
            summary = "Archive an entry of the finance address book or offer it again",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody =
                    @OpenApiRequestBody(content = @OpenApiContent(from = FinanceSetupRoutes.ArchiveRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = Counterparty.class)))
    private void archive(Context ctx) {
        var session = StationSession.from(ctx);
        boolean archived =
                ctx.bodyAsClass(FinanceSetupRoutes.ArchiveRequest.class).archived();
        ctx.json(book.setArchived(
                guards.requireCounterpartyToChange(session, pathInt(ctx, "id")), archived, ChangeActor.of(session)));
    }

    @OpenApi(
            path = "/api/v1/finance/counterparties/{id}",
            methods = HttpMethod.DELETE,
            summary = "Remove an entry of the finance address book",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void delete(Context ctx) {
        var session = StationSession.from(ctx);
        book.delete(guards.requireCounterpartyToChange(session, pathInt(ctx, "id")), ChangeActor.of(session));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/counterparties/{id}/payment-code",
            methods = HttpMethod.GET,
            summary = "A payment code a banking app scans to fill in a transfer to the entry",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            queryParams = {
                @OpenApiParam(
                        name = "amountCents",
                        type = Long.class,
                        description = "The amount, left out to let the payer type it"),
                @OpenApiParam(name = "text", description = "The purpose of the transfer")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = PNG)))
    private void counterpartyCode(Context ctx) {
        var session = StationSession.from(ctx);
        var counterparty = guards.requireCounterparty(session, pathInt(ctx, "id"));
        var amount = PaymentCodeService.checkedAmount(amountOf(ctx));
        reads.requireCounterpartyCode(session, counterparty);
        var png = book.counterpartyCode(counterparty, amount, ctx.queryParam("text"));
        ctx.contentType(PNG).result(png);
    }

    @OpenApi(
            path = "/api/v1/finance/me/bank",
            methods = HttpMethod.GET,
            summary = "The caller's own bank details for money paid to them",
            tags = {"Finance"},
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberBankDetails.class)),
                @OpenApiResponse(status = "204")
            })
    private void ownBank(Context ctx) {
        book.ownBank(StationSession.from(ctx)).ifPresentOrElse(ctx::json, () -> ctx.status(HttpStatus.NO_CONTENT));
    }

    @OpenApi(
            path = "/api/v1/finance/me/bank",
            methods = HttpMethod.PUT,
            summary = "Store the caller's own bank details",
            tags = {"Finance"},
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = MemberBankRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberBankDetails.class)))
    private void saveOwnBank(Context ctx) {
        var request = ctx.bodyAsClass(MemberBankRequest.class);
        ctx.json(book.saveOwnBank(StationSession.from(ctx), request.accountHolder(), request.iban(), request.bic()));
    }

    @OpenApi(
            path = "/api/v1/finance/me/bank",
            methods = HttpMethod.DELETE,
            summary = "Remove the caller's own bank details",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "204"))
    private void deleteOwnBank(Context ctx) {
        book.deleteOwnBank(StationSession.from(ctx));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    @OpenApi(
            path = "/api/v1/finance/members/{memberId}/bank",
            methods = HttpMethod.GET,
            summary = "The bank details a member of the station gave",
            description = "For the people who keep the books of at least one account.",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberBankDetails.class)),
                @OpenApiResponse(status = "204")
            })
    private void memberBank(Context ctx) {
        var session = StationSession.from(ctx);
        reads.memberBank(session, guards.requireMember(session, pathInt(ctx, "memberId")))
                .ifPresentOrElse(ctx::json, () -> ctx.status(HttpStatus.NO_CONTENT));
    }

    @OpenApi(
            path = "/api/v1/finance/members/{memberId}/payment-code",
            methods = HttpMethod.GET,
            summary = "A payment code a banking app scans to fill in a transfer to a member",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            queryParams = {
                @OpenApiParam(
                        name = "amountCents",
                        type = Long.class,
                        description = "The amount, left out to let the payer type it"),
                @OpenApiParam(name = "text", description = "The purpose of the transfer")
            },
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(type = PNG)))
    private void memberCode(Context ctx) {
        var session = StationSession.from(ctx);
        int memberId = guards.requireMember(session, pathInt(ctx, "memberId"));
        var amount = PaymentCodeService.checkedAmount(amountOf(ctx));
        reads.requireMemberCode(session, memberId);
        var png = book.memberCode(memberId, amount, ctx.queryParam("text"));
        ctx.contentType(PNG).result(png);
    }

    @OpenApi(
            path = "/api/v1/finance/members/bank",
            methods = HttpMethod.GET,
            summary = "The bank details of the station's members",
            description = "For the people who keep the books of at least one account.",
            tags = {"Finance"},
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberBankDetails[].class)))
    private void memberBanks(Context ctx) {
        ctx.json(reads.memberBanks(StationSession.from(ctx)));
    }

    @OpenApi(
            path = "/api/v1/finance/members/{memberId}/bank",
            methods = HttpMethod.PUT,
            summary = "Store the bank details of a member for them",
            description = "For the people who keep the books of at least one account, for members without a login.",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = MemberBankRequest.class)),
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = MemberBankDetails.class)))
    private void saveMemberBank(Context ctx) {
        var session = StationSession.from(ctx);
        int memberId = guards.requireMemberToChange(session, pathInt(ctx, "memberId"));
        var request = ctx.bodyAsClass(MemberBankRequest.class);
        ctx.json(book.saveMemberBank(session, memberId, request.accountHolder(), request.iban(), request.bic()));
    }

    @OpenApi(
            path = "/api/v1/finance/members/{memberId}/bank",
            methods = HttpMethod.DELETE,
            summary = "Remove the bank details of a member for them",
            tags = {"Finance"},
            pathParams = @OpenApiParam(name = "memberId", type = Integer.class, required = true),
            responses = @OpenApiResponse(status = "204"))
    private void deleteMemberBank(Context ctx) {
        var session = StationSession.from(ctx);
        book.deleteMemberBank(session, guards.requireMemberToChange(session, pathInt(ctx, "memberId")));
        ctx.status(HttpStatus.NO_CONTENT);
    }

    /**
     * A member's own bank details as entered.
     *
     * @param accountHolder the name the account is held in
     * @param iban          the IBAN as typed, spaces allowed
     */
    public record MemberBankRequest(
            String accountHolder, String iban, @Nullable String bic) {}
}
