/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteLendingDocument;
import dev.chojo.ember.feature.lending.entity.BorrowerDeposit;
import dev.chojo.ember.feature.lending.entity.LoanDeposit;
import dev.chojo.ember.feature.lending.entity.LoanMessage;
import dev.chojo.ember.feature.lending.entity.SenderKind;
import dev.chojo.ember.feature.lending.service.LendingReturnService;
import dev.chojo.ember.feature.lending.service.MemberLoanService;
import dev.chojo.ember.feature.lending.service.MemberLoanService.OwnLoanLine;
import dev.chojo.ember.feature.media.route.MediaResponses;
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

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static dev.chojo.ember.api.RouteSupport.pathInt;

/**
 * A member's own loans from their station, and those of the people in their care: reading them, withdrawing one
 * nobody has answered yet, writing to the station, and the documents of the gear while it is handed over. Every
 * route loads the loan by its id and refuses it unless it is the station's loan to the member signed in or to
 * somebody in their care.
 */
@Singleton
public class OwnLoanRoutes implements Routes {
    private final MemberLoanService loans;

    @Inject
    public OwnLoanRoutes(MemberLoanService loans) {
        this.loans = loans;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.get(
                prefix + "/lending/own/loans",
                this::list,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/own/loans/{id}",
                this::detail,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.post(
                prefix + "/lending/own/loans/{id}/withdraw",
                this::withdraw,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/own/loans/{id}/messages",
                this::messages,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.post(
                prefix + "/lending/own/loans/{id}/messages",
                this::sendMessage,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/own/loans/{id}/documents",
                this::documents,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
        routes.get(
                prefix + "/lending/own/loans/{id}/documents/{attachmentId}/file",
                this::documentFile,
                StationPermission.INVENTORY_LENDING_MEMBER,
                StationModule.INVENTORY_LENDING);
    }

    @OpenApi(
            path = "/api/v1/lending/own/loans",
            methods = HttpMethod.GET,
            summary = "The member's own loans from the station and those of the people in their care, newest first",
            responses = @OpenApiResponse(status = "200", content = @OpenApiContent(from = OwnLoanView[].class)))
    private void list(Context ctx) {
        var session = StationSession.from(ctx);
        LocalDate today = loans.today(session.stationId());
        var own = loans.ownLoans(session.stationId(), session.member().id());
        var deposits = loans.depositsOf(own);
        ctx.json(own.stream()
                .map(loan -> OwnLoanView.of(loan, today, deposits.get(loan.id())))
                .toList());
    }

    @OpenApi(
            path = "/api/v1/lending/own/loans/{id}",
            methods = HttpMethod.GET,
            summary = "One of the member's own loans with its lines and their prices",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = OwnLoanDetail.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void detail(Context ctx) {
        var session = StationSession.from(ctx);
        int loanId = pathInt(ctx, "id");
        var loan = loans.ownLoan(session.stationId(), session.member().id(), loanId);
        ctx.json(new OwnLoanDetail(
                OwnLoanView.of(
                        loan,
                        loans.today(session.stationId()),
                        loans.depositsOf(List.of(loan)).get(loan.id())),
                loans.lines(session.stationId(), session.member().id(), loanId)));
    }

    @OpenApi(
            path = "/api/v1/lending/own/loans/{id}/withdraw",
            methods = HttpMethod.POST,
            summary = "Withdraws one of the member's own loans while the station has not answered it",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = OwnLoanView.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void withdraw(Context ctx) {
        var session = StationSession.from(ctx);
        var withdrawn = loans.withdraw(session.stationId(), session.member().id(), pathInt(ctx, "id"));
        ctx.json(OwnLoanView.of(
                withdrawn,
                loans.today(session.stationId()),
                loans.depositsOf(List.of(withdrawn)).get(withdrawn.id())));
    }

    @OpenApi(
            path = "/api/v1/lending/own/loans/{id}/messages",
            methods = HttpMethod.GET,
            summary = "The messages on one of the member's own loans, oldest first",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = OwnLoanMessage[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void messages(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(loans.messages(session.stationId(), session.member().id(), pathInt(ctx, "id")).stream()
                .map(OwnLoanMessage::of)
                .toList());
    }

    @OpenApi(
            path = "/api/v1/lending/own/loans/{id}/messages",
            methods = HttpMethod.POST,
            summary = "Writes to the station on one of the member's own loans",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            requestBody = @OpenApiRequestBody(content = @OpenApiContent(from = OwnLoanMessageBody.class)),
            responses = {
                @OpenApiResponse(status = "201", content = @OpenApiContent(from = OwnLoanMessage.class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void sendMessage(Context ctx) {
        var session = StationSession.from(ctx);
        String text = ctx.bodyAsClass(OwnLoanMessageBody.class).message();
        var stored = loans.sendMessage(session.stationId(), session.member().id(), pathInt(ctx, "id"), text);
        ctx.status(HttpStatus.CREATED).json(OwnLoanMessage.of(stored));
    }

    @OpenApi(
            path = "/api/v1/lending/own/loans/{id}/documents",
            methods = HttpMethod.GET,
            summary = "The documents of the gear of one of the member's own loans, while it is handed over",
            pathParams = @OpenApiParam(name = "id", type = Integer.class, required = true),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = RemoteLendingDocument[].class)),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void documents(Context ctx) {
        var session = StationSession.from(ctx);
        ctx.json(loans.documents(session.stationId(), session.member().id(), pathInt(ctx, "id")).stream()
                .map(RemoteLendingDocument::of)
                .toList());
    }

    @OpenApi(
            path = "/api/v1/lending/own/loans/{id}/documents/{attachmentId}/file",
            methods = HttpMethod.GET,
            summary = "Download a document of the gear of one of the member's own loans",
            pathParams = {
                @OpenApiParam(name = "id", type = Integer.class, required = true),
                @OpenApiParam(name = "attachmentId", type = Integer.class, required = true)
            },
            responses = {
                @OpenApiResponse(status = "200"),
                @OpenApiResponse(status = "404", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void documentFile(Context ctx) {
        var session = StationSession.from(ctx);
        var file = loans.document(
                session.stationId(), session.member().id(), pathInt(ctx, "id"), pathInt(ctx, "attachmentId"));
        MediaResponses.send(ctx, file.content(), file.fileName());
    }

    /**
     * One of the member's own loans as the member reads it.
     *
     * @param borrowerMemberId the member who borrows, the member reading or somebody in their care
     * @param borrowerName     the name the loan was made under
     * @param estimateCents    the non-binding price of the whole loan, or {@code null} where none applies
     * @param canWithdraw      whether the member may still withdraw it, while the station has not answered
     * @param overdue          whether the gear is out past its last day, on the station's day
     * @param deposit          the deposit the loan asks and what became of it, or {@code null} where it asks none
     */
    public record OwnLoanView(
            int id,
            LendingStatus status,
            LocalDate dateFrom,
            LocalDate dateTo,
            String occasion,
            @Nullable Integer borrowerMemberId,
            String borrowerName,
            @Nullable Integer estimateCents,
            Instant createdAt,
            boolean canWithdraw,
            boolean overdue,
            @Nullable BorrowerDeposit deposit) {

        static OwnLoanView of(LendingRequest loan, LocalDate today, @Nullable LoanDeposit deposit) {
            String name = loan.borrowerName();
            return new OwnLoanView(
                    loan.id(),
                    loan.status(),
                    loan.requestedDateFrom(),
                    loan.requestedDateTo(),
                    loan.occasion(),
                    loan.borrowerMemberId(),
                    name == null ? "" : name,
                    loan.estimateCents(),
                    loan.createdAt(),
                    loan.status() == LendingStatus.REQUESTED,
                    LendingReturnService.isOverdue(loan, today),
                    BorrowerDeposit.of(deposit));
        }
    }

    /**
     * One of the member's own loans with its lines.
     *
     * @param loan  the loan
     * @param lines what it lends, each with the price copied onto it
     */
    public record OwnLoanDetail(OwnLoanView loan, List<OwnLoanLine> lines) {}

    /**
     * A message on one of the member's own loans. The station writes as the station; who of it wrote is not shown.
     *
     * @param fromBorrower whether the borrowing member wrote it
     * @param isSystem     whether a step of the loan wrote it
     */
    public record OwnLoanMessage(
            int id, SenderKind senderKind, boolean fromBorrower, String message, boolean isSystem, Instant createdAt) {

        static OwnLoanMessage of(LoanMessage message) {
            return new OwnLoanMessage(
                    message.id(),
                    message.senderKind(),
                    message.senderKind() == SenderKind.MEMBER,
                    message.message(),
                    message.isSystem(),
                    message.createdAt());
        }
    }

    /** What a member writes on one of their own loans. */
    public record OwnLoanMessageBody(@Nullable String message) {}
}
