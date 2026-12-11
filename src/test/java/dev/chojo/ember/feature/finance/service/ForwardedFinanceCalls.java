/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.finance.entity.AccountOpening;
import dev.chojo.ember.feature.finance.entity.AccountSummary;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.BookingLine;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPayment;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceStatement;
import dev.chojo.ember.feature.finance.entity.FinanceStatementDecision;
import dev.chojo.ember.feature.finance.entity.FinanceStatementView;
import dev.chojo.ember.feature.finance.entity.FinanceYearState;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.MemberBankDetails;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.route.FinanceBookingRoutes.OpeningRequest;
import dev.chojo.ember.feature.finance.route.FinanceClaimRoutes.ClaimPaymentRequest;
import dev.chojo.ember.feature.finance.route.FinanceStatementRoutes.FinanceStatementConfirmRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFund;
import dev.chojo.ember.feature.finance.service.FederatedFinanceService.Forwarding;
import dev.chojo.ember.feature.finance.service.FederatedFinanceService.PartnerFile;
import io.javalin.http.HandlerType;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The calls on a shared account as the forwarder makes them, typed per call, so a test reads like the member's
 * calls it stands for. Each goes through {@link FederatedFinanceService#forward} with the address, query and body
 * the frontend sends.
 */
final class ForwardedFinanceCalls {
    private final FederatedFinanceService finance;

    ForwardedFinanceCalls(FederatedFinanceService finance) {
        this.finance = finance;
    }

    AccountSummary summary(StationSession session, UUID stationUid, UUID accountUid, @Nullable Integer year) {
        return (AccountSummary) get(session, stationUid, accountUid, "summary", yearQuery(year));
    }

    @SuppressWarnings("unchecked")
    List<BookingLine> bookings(StationSession session, UUID stationUid, UUID accountUid, @Nullable Integer year) {
        return (List<BookingLine>) get(session, stationUid, accountUid, "bookings", yearQuery(year));
    }

    @SuppressWarnings("unchecked")
    List<InvoiceView> invoices(StationSession session, UUID stationUid, UUID accountUid) {
        return (List<InvoiceView>) get(session, stationUid, accountUid, "invoices", Map.of());
    }

    InvoiceView invoice(StationSession session, UUID stationUid, UUID accountUid, int invoiceId) {
        return (InvoiceView) get(session, stationUid, accountUid, "invoices/" + invoiceId, Map.of());
    }

    PartnerFile invoiceFile(StationSession session, UUID stationUid, UUID accountUid, int invoiceId, boolean original) {
        return (PartnerFile) get(
                session,
                stationUid,
                accountUid,
                "invoices/" + invoiceId + "/file",
                Map.of("original", List.of(String.valueOf(original))));
    }

    FinanceBooking book(StationSession session, UUID stationUid, UUID accountUid, BookingDraft draft) {
        return (FinanceBooking) call(session, stationUid, accountUid, HandlerType.POST, "bookings", draft);
    }

    FinanceBooking rebook(StationSession session, UUID stationUid, UUID accountUid, int bookingId, BookingDraft draft) {
        return (FinanceBooking) call(session, stationUid, accountUid, HandlerType.PUT, "bookings/" + bookingId, draft);
    }

    void unbook(StationSession session, UUID stationUid, UUID accountUid, int bookingId) {
        call(session, stationUid, accountUid, HandlerType.DELETE, "bookings/" + bookingId, null);
    }

    AccountOpening opening(
            StationSession session,
            UUID stationUid,
            UUID accountUid,
            @Nullable LocalDate openingOn,
            @Nullable Long cents) {
        return (AccountOpening)
                call(session, stationUid, accountUid, HandlerType.PUT, "opening", new OpeningRequest(openingOn, cents));
    }

    InvoiceView changeInvoice(
            StationSession session, UUID stationUid, UUID accountUid, int invoiceId, InvoiceDraft draft) {
        return (InvoiceView) call(session, stationUid, accountUid, HandlerType.PUT, "invoices/" + invoiceId, draft);
    }

    InvoiceView approve(StationSession session, UUID stationUid, UUID accountUid, int invoiceId) {
        return (InvoiceView)
                call(session, stationUid, accountUid, HandlerType.POST, "invoices/" + invoiceId + "/approve", null);
    }

    FinanceBooking pay(
            StationSession session,
            UUID stationUid,
            UUID accountUid,
            int invoiceId,
            LocalDate paidOn,
            @Nullable String purpose) {
        return (FinanceBooking) call(
                session,
                stationUid,
                accountUid,
                HandlerType.POST,
                "claims/"
                        + new FinanceInvoiceRepository()
                                .findById(invoiceId)
                                .orElseThrow()
                                .claimId() + "/payments",
                new ClaimPaymentRequest(paidOn, null, purpose));
    }

    @SuppressWarnings("unchecked")
    List<Counterparty> counterparties(StationSession session, UUID stationUid, UUID accountUid) {
        return (List<Counterparty>) get(session, stationUid, accountUid, "counterparties", Map.of());
    }

    @SuppressWarnings("unchecked")
    List<RemoteFund> funds(StationSession session, UUID stationUid, UUID accountUid) {
        return (List<RemoteFund>) get(session, stationUid, accountUid, "funds", Map.of());
    }

    @SuppressWarnings("unchecked")
    List<MemberBankDetails> memberBanks(StationSession session, UUID stationUid, UUID accountUid) {
        return (List<MemberBankDetails>) get(session, stationUid, accountUid, "member-banks", Map.of());
    }

    @SuppressWarnings("unchecked")
    List<FinanceStatement> statements(StationSession session, UUID stationUid, UUID accountUid) {
        return (List<FinanceStatement>) get(session, stationUid, accountUid, "statements", Map.of());
    }

    @SuppressWarnings("unchecked")
    List<FinanceStatement> doneStatements(
            StationSession session, UUID stationUid, UUID accountUid, int limit, int offset) {
        return (List<FinanceStatement>) get(
                session,
                stationUid,
                accountUid,
                "statements",
                Map.of(
                        "done",
                        List.of("true"),
                        "limit",
                        List.of(String.valueOf(limit)),
                        "offset",
                        List.of(String.valueOf(offset))));
    }

    FinanceStatementView confirmStatement(
            StationSession session,
            UUID stationUid,
            UUID accountUid,
            int statementId,
            List<FinanceStatementDecision> decisions) {
        return (FinanceStatementView) call(
                session,
                stationUid,
                accountUid,
                HandlerType.POST,
                "statements/" + statementId + "/confirm",
                new FinanceStatementConfirmRequest(decisions));
    }

    FinanceStatementView unmatchStatementLine(
            StationSession session, UUID stationUid, UUID accountUid, int statementId, int lineId) {
        return (FinanceStatementView) call(
                session,
                stationUid,
                accountUid,
                HandlerType.POST,
                "statements/" + statementId + "/lines/" + lineId + "/unmatch",
                null);
    }

    @SuppressWarnings("unchecked")
    List<FinanceDocument> documents(StationSession session, UUID stationUid, UUID accountUid) {
        return (List<FinanceDocument>) get(session, stationUid, accountUid, "documents", Map.of());
    }

    FinanceYearState yearState(StationSession session, UUID stationUid, UUID accountUid, int year) {
        return (FinanceYearState) get(session, stationUid, accountUid, "years/" + year, Map.of());
    }

    PartnerFile yearFile(StationSession session, UUID stationUid, UUID accountUid, int year, boolean archive) {
        return (PartnerFile)
                get(session, stationUid, accountUid, "years/" + year + (archive ? "/archive" : "/report"), Map.of());
    }

    @SuppressWarnings("unchecked")
    List<FinanceDuesPlan> duesPlans(StationSession session, UUID stationUid, UUID accountUid) {
        return (List<FinanceDuesPlan>) get(session, stationUid, accountUid, "dues/plans", Map.of());
    }

    @SuppressWarnings("unchecked")
    List<FinanceDuesEntry> duesEntries(StationSession session, UUID stationUid, UUID accountUid, int planId) {
        return (List<FinanceDuesEntry>)
                get(session, stationUid, accountUid, "dues/plans/" + planId + "/entries", Map.of());
    }

    @SuppressWarnings("unchecked")
    List<FinanceDuesPayment> duesPayments(StationSession session, UUID stationUid, UUID accountUid, int entryId) {
        return (List<FinanceDuesPayment>)
                get(session, stationUid, accountUid, "dues/entries/" + entryId + "/payments", Map.of());
    }

    FinanceBooking payDues(
            StationSession session,
            UUID stationUid,
            UUID accountUid,
            int entryId,
            @Nullable LocalDate paidOn,
            @Nullable Long amountCents,
            @Nullable String purpose) {
        return (FinanceBooking) call(
                session,
                stationUid,
                accountUid,
                HandlerType.POST,
                "claims/" + claimOfEntry(entryId) + "/payments",
                new ClaimPaymentRequest(paidOn, amountCents, purpose));
    }

    void undoDues(StationSession session, UUID stationUid, UUID accountUid, int entryId, int bookingId) {
        call(
                session,
                stationUid,
                accountUid,
                HandlerType.DELETE,
                "claims/" + claimOfEntry(entryId) + "/payments/" + bookingId,
                null);
    }

    private static int claimOfEntry(int entryId) {
        return new FinanceClaimRepository()
                .findByDuesEntry(entryId)
                .orElseThrow()
                .id();
    }

    private static Map<String, List<String>> yearQuery(@Nullable Integer year) {
        return year == null ? Map.of() : Map.of("year", List.of(String.valueOf(year)));
    }

    private @Nullable Object get(
            StationSession session, UUID stationUid, UUID accountUid, String call, Map<String, List<String>> query) {
        return answerOf(finance.forward(session, stationUid, accountUid, HandlerType.GET, call, query, type -> null));
    }

    private @Nullable Object call(
            StationSession session,
            UUID stationUid,
            UUID accountUid,
            HandlerType method,
            String call,
            @Nullable Object body) {
        return answerOf(finance.forward(session, stationUid, accountUid, method, call, Map.of(), type -> body));
    }

    private static @Nullable Object answerOf(Forwarding forwarding) {
        return switch (forwarding) {
            case Forwarding.Answer answer -> answer.body();
            case Forwarding.File file -> file.file();
            case Forwarding.Nothing nothing -> null;
        };
    }
}
