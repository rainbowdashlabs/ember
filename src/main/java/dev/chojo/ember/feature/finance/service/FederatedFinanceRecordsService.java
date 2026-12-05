/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.federation.contract.FederationRequest;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.PartnerCalls;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPayment;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceStatement;
import dev.chojo.ember.feature.finance.entity.FinanceStatementDecision;
import dev.chojo.ember.feature.finance.entity.FinanceStatementView;
import dev.chojo.ember.feature.finance.entity.FinanceYearState;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteDuesPayment;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceFile;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteStatementConfirmation;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteStatementUpload;
import dev.chojo.ember.feature.finance.service.FederatedFinanceService.PartnerFile;
import dev.chojo.ember.feature.members.entity.NameParts;
import io.javalin.http.UploadedFile;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * What keeping the books of a shared account takes beyond bookings and invoices, asked from the station keeping it:
 * the dues paid into it, its bank statements, and its financial years with their report. Dues and statements are
 * for whoever keeps the account's books here; the year state and the report are read by its readers too, and the
 * members' receipts in the archive only reach those keeping the books. Closing and reopening a year stay with the
 * keeping station.
 */
@Singleton
public class FederatedFinanceRecordsService {
    private final FinancePartnerService partners;
    private final FederationTransport transport;

    @Inject
    public FederatedFinanceRecordsService(FinancePartnerService partners, FederationTransport transport) {
        this.partners = partners;
        this.transport = transport;
    }

    /**
     * The dues plans paid into a shared account.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @return the plans
     */
    public List<FinanceDuesPlan> duesPlans(StationSession session, UUID stationUid, UUID accountUid) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return FederatedFinanceService.call(() -> transport.getList(
                reached.partner(), RemoteFinanceRoutes.GET_DUES_PLANS.at(accountUid), FinanceDuesPlan.class));
    }

    /**
     * The entries of a dues plan on a shared account.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param planId     the plan at the keeping station
     * @return the entries
     */
    public List<FinanceDuesEntry> duesEntries(StationSession session, UUID stationUid, UUID accountUid, int planId) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return FederatedFinanceService.call(() -> transport.getList(
                reached.partner(),
                RemoteFinanceRoutes.GET_DUES_ENTRIES.at(accountUid, planId),
                FinanceDuesEntry.class));
    }

    /**
     * The payments of dues on a shared account.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param entryId    the dues at the keeping station
     * @return the payments
     */
    public List<FinanceDuesPayment> duesPayments(
            StationSession session, UUID stationUid, UUID accountUid, int entryId) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return FederatedFinanceService.call(() -> transport.getList(
                reached.partner(),
                RemoteFinanceRoutes.GET_DUES_PAYMENTS.at(accountUid, entryId),
                FinanceDuesPayment.class));
    }

    /**
     * Books a payment of dues on a shared account.
     *
     * @param session     the member, who keeps the account's books
     * @param stationUid  the station keeping it
     * @param accountUid  the account
     * @param entryId     the dues at the keeping station
     * @param paidOn      the day the money came in
     * @param amountCents what came in, everything still owed when left out
     * @param purpose     what the statement shows
     * @return the booking
     */
    public FinanceBooking payDues(
            StationSession session,
            UUID stationUid,
            UUID accountUid,
            int entryId,
            @Nullable LocalDate paidOn,
            @Nullable Long amountCents,
            @Nullable String purpose) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return FederatedFinanceService.call(() -> transport.send(
                reached.partner(),
                RemoteFinanceRoutes.PAY_DUES.at(accountUid, entryId),
                new RemoteDuesPayment(FederatedFinanceService.actorOf(session), paidOn, amountCents, purpose),
                FinanceBooking.class));
    }

    /**
     * Undoes a payment of dues on a shared account.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param entryId    the dues at the keeping station
     * @param bookingId  the booking that paid them
     */
    public void undoDues(StationSession session, UUID stationUid, UUID accountUid, int entryId, int bookingId) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        deliver(
                reached,
                RemoteFinanceRoutes.UNDO_DUES_PAYMENT.at(accountUid, entryId, bookingId),
                FederatedFinanceService.actorOf(session));
    }

    /**
     * The statements of a shared account still waiting for review.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @return the statements
     */
    public List<FinanceStatement> statements(StationSession session, UUID stationUid, UUID accountUid) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return FederatedFinanceService.call(() -> transport.getList(
                reached.partner(), RemoteFinanceRoutes.LIST_STATEMENTS.at(accountUid), FinanceStatement.class));
    }

    /**
     * How the CSV statements of a shared account are read.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @return the layout kept
     */
    public FinanceStatementService.FinanceCsvFormat statementFormat(
            StationSession session, UUID stationUid, UUID accountUid) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return FederatedFinanceService.call(() -> transport.get(
                reached.partner(),
                RemoteFinanceRoutes.GET_STATEMENT_FORMAT.at(accountUid),
                FinanceStatementService.FinanceCsvFormat.class));
    }

    /**
     * Reads a statement file for a shared account at the station keeping it. A file crosses up to 10 MB.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param file       the uploaded file, or null where the request carried none
     * @param preset     the bank layout to read a CSV file by, or null
     * @param mapping    the columns to read a CSV file by as JSON, or null
     * @param detect     whether to find the bank layout afresh
     * @return the statement with its lines
     */
    public FinanceStatementView uploadStatement(
            StationSession session,
            UUID stationUid,
            UUID accountUid,
            @Nullable UploadedFile file,
            @Nullable String preset,
            @Nullable String mapping,
            boolean detect) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        if (file == null) throw FinanceRefusal.STATEMENT_FILE_MISSING.raise();
        if (file.size() > FinanceFederationServer.MAX_FILE_BYTES) throw FinanceRefusal.PARTNER_FILE_TOO_LARGE.raise();
        byte[] data;
        try (InputStream content = file.content()) {
            data = content.readNBytes(FinanceFederationServer.MAX_FILE_BYTES + 1);
        } catch (IOException e) {
            throw FinanceRefusal.PARTNER_FILE_UNREADABLE.raise();
        }
        if (data.length > FinanceFederationServer.MAX_FILE_BYTES) throw FinanceRefusal.PARTNER_FILE_TOO_LARGE.raise();
        var body = new RemoteStatementUpload(
                FederatedFinanceService.actorOf(session),
                Objects.requireNonNullElse(file.filename(), ""),
                Base64.getEncoder().encodeToString(data),
                preset,
                mapping,
                detect);
        return FederatedFinanceService.call(() -> transport.send(
                reached.partner(),
                RemoteFinanceRoutes.UPLOAD_STATEMENT.at(accountUid),
                body,
                FinanceStatementView.class));
    }

    /**
     * A statement of a shared account with its lines and what each open one most likely is.
     *
     * @param session     the member, who keeps the account's books
     * @param stationUid  the station keeping it
     * @param accountUid  the account
     * @param statementId the statement at the keeping station
     * @return the statement
     */
    public FinanceStatementView statement(StationSession session, UUID stationUid, UUID accountUid, int statementId) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return FederatedFinanceService.call(() -> transport.get(
                reached.partner(),
                RemoteFinanceRoutes.GET_STATEMENT.at(accountUid, statementId),
                FinanceStatementView.class));
    }

    /**
     * Confirms lines of a statement of a shared account, all together or none.
     *
     * @param session     the member, who keeps the account's books
     * @param stationUid  the station keeping it
     * @param accountUid  the account
     * @param statementId the statement at the keeping station
     * @param decisions   what becomes of each line
     * @return the statement as it is now
     */
    public FinanceStatementView confirmStatement(
            StationSession session,
            UUID stationUid,
            UUID accountUid,
            int statementId,
            List<FinanceStatementDecision> decisions) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return FederatedFinanceService.call(() -> transport.send(
                reached.partner(),
                RemoteFinanceRoutes.CONFIRM_STATEMENT.at(accountUid, statementId),
                new RemoteStatementConfirmation(FederatedFinanceService.actorOf(session), decisions),
                FinanceStatementView.class));
    }

    /**
     * Throws away a statement of a shared account none of whose lines is confirmed.
     *
     * @param session     the member, who keeps the account's books
     * @param stationUid  the station keeping it
     * @param accountUid  the account
     * @param statementId the statement at the keeping station
     */
    public void discardStatement(StationSession session, UUID stationUid, UUID accountUid, int statementId) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        deliver(
                reached,
                RemoteFinanceRoutes.DISCARD_STATEMENT.at(accountUid, statementId),
                FederatedFinanceService.actorOf(session));
    }

    /**
     * Where a financial year of a shared account stands with its close.
     *
     * @param session    the member, who reads the account
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param year       the financial year
     * @return the state of the year
     */
    public FinanceYearState yearState(StationSession session, UUID stationUid, UUID accountUid, int year) {
        var reached = partners.require(session, stationUid, accountUid);
        return FederatedFinanceService.call(() -> transport.get(
                reached.partner(), RemoteFinanceRoutes.GET_YEAR_STATE.at(accountUid, year), FinanceYearState.class));
    }

    /**
     * The year report of a shared account as a PDF, or the archive with everything behind it. The members' receipts
     * are in the archive only for a member keeping the account's books.
     *
     * @param session    the member, who reads the account
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param year       the financial year
     * @param archive    whether the archive is asked for instead of the PDF
     * @return the file
     */
    public PartnerFile yearFile(StationSession session, UUID stationUid, UUID accountUid, int year, boolean archive) {
        var reached = partners.require(session, stationUid, accountUid);
        var endpoint = archive ? RemoteFinanceRoutes.GET_YEAR_ARCHIVE : RemoteFinanceRoutes.GET_YEAR_REPORT;
        var request = FederatedFinanceService.withBooks(endpoint.at(accountUid, year), reached)
                .query("by", NameParts.of(session.user().account()).official());
        return FederatedFinanceService.decoded(
                FederatedFinanceService.call(() -> transport.get(reached.partner(), request, RemoteFinanceFile.class)));
    }

    /**
     * The documents the keeping station issued on a shared account and on no other.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @return the documents
     */
    public List<FinanceDocument> documents(StationSession session, UUID stationUid, UUID accountUid) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return FederatedFinanceService.call(() -> transport.getList(
                reached.partner(), RemoteFinanceRoutes.LIST_DOCUMENTS.at(accountUid), FinanceDocument.class));
    }

    /**
     * The PDF of a document issued on a shared account.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param documentId the document at the keeping station
     * @return the file
     */
    public PartnerFile documentFile(StationSession session, UUID stationUid, UUID accountUid, int documentId) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return FederatedFinanceService.decoded(FederatedFinanceService.call(() -> transport.get(
                reached.partner(),
                RemoteFinanceRoutes.GET_DOCUMENT_FILE.at(accountUid, documentId),
                RemoteFinanceFile.class)));
    }

    private void deliver(FinancePartnerService.Reached reached, FederationRequest request, Object body) {
        PartnerCalls.deliveredOr(
                () -> transport.deliver(reached.partner(), request, body), FinanceRefusal.PARTNER_DID_NOT_ANSWER);
    }
}
