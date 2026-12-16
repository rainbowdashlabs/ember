/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.BodyRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.documents.service.DocumentIntake;
import dev.chojo.ember.feature.federation.contract.Acting;
import dev.chojo.ember.feature.federation.contract.FederationActor;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.service.FederationDisplayNames;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.transport.FederationEndpoints;
import dev.chojo.ember.feature.federation.transport.FederationServer;
import dev.chojo.ember.feature.federation.transport.PathParams;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountOpening;
import dev.chojo.ember.feature.finance.entity.AccountSummary;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.BookingLine;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ClaimView;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPayment;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceStatement;
import dev.chojo.ember.feature.finance.entity.FinanceStatementView;
import dev.chojo.ember.feature.finance.entity.FinanceYearState;
import dev.chojo.ember.feature.finance.entity.FinancialYear;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.MemberBankDetails;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.ReadableFund;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceShareRepository;
import dev.chojo.ember.feature.finance.repository.FinanceShareRepository.SharedAccount;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.route.FinanceBookingRoutes.OpeningRequest;
import dev.chojo.ember.feature.finance.route.FinanceClaimRoutes.ClaimPaymentRequest;
import dev.chojo.ember.feature.finance.route.FinanceDuesRoutes.FinanceDuesPaymentRequest;
import dev.chojo.ember.feature.finance.route.FinanceInvoiceRoutes.InvoiceCancelRequest;
import dev.chojo.ember.feature.finance.route.FinanceStatementRoutes.FinanceStatementConfirmRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteClaimSync;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteClaimSyncResult;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteCollectedPayment;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceAccount;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceFile;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceSettings;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFund;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteGivenBudget;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteInvoiceUpload;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteReimbursementForward;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteReimbursementReport;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteStatementUpload;
import dev.chojo.ember.feature.members.entity.MemberCompletion;
import dev.chojo.ember.feature.members.service.StationMemberService;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Texts;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * What a station serves its federation partners of its finances, and the one place that decides what a partner
 * may see and change.
 *
 * <p>Everything answers only while the pair shares the finances. An account answers only while it is shared with
 * the asking partner; a viewer share lets the partner's people read it, a manager share lets them keep its books
 * as well, with the address book and the members' bank details that takes. Budgets answer as far as they are on
 * shared accounts or given to the partner, and the people of the partner own a given budget: they split it into
 * parts, change and remove them, on the accounts shared with them. Which of its people the partner lets in is its
 * own decision, made at its station; this side holds the partner to the share and records every write with the
 * partner and the person the partner names. Year close and reopening are not served: they stay at this station.
 */
@Singleton
public class FinanceFederationServer implements FederationServer {
    /** The largest file served to or taken from a partner station. */
    static final int MAX_FILE_BYTES = 10 * 1024 * 1024;

    /** The longest Base64 text a file within {@link #MAX_FILE_BYTES} is sent as, checked before it is decoded. */
    private static final int MAX_BASE64_CHARS = (MAX_FILE_BYTES + 2) / 3 * 4;

    private final FinanceShareRepository shares;
    private final FederationService federation;
    private final StationRepository stations;
    private final FinanceCategoryService categories;
    private final FinanceBookingService bookingService;
    private final FinanceBookingRepository bookings;
    private final FinanceInvoiceService invoices;
    private final FinanceInvoicePaymentService payments;
    private final FinanceBudgetService budgets;
    private final FinanceAddressBookRepository addressBook;
    private final FinanceAddressBookService addressBookService;
    private final StationMemberService members;
    private final FinanceDuesService dues;
    private final FinanceStatementService statementService;
    private final FinanceStatementRepository statements;
    private final FinanceYearService years;
    private final FinanceYearReportService reports;
    private final FinanceDocumentService documentService;
    private final FinancePartnerClaimService partnerClaims;
    private final FinanceClaimPayments claimPayments;
    private final FinanceCollectedService collected;
    private final FinanceHolderRepository holders;
    private final InvoicePaymentCodes invoiceCodes;
    private final ForwardedReimbursements forwardedReimbursements;

    private final FinanceInboxArrivals arrivals;
    private final FinanceFundRepository fundRepository;

    @Inject
    public FinanceFederationServer(
            FinanceShareRepository shares,
            FederationService federation,
            StationRepository stations,
            FinanceCategoryService categories,
            FinanceBookingService bookingService,
            FinanceBookingRepository bookings,
            FinanceInvoiceService invoices,
            FinanceInvoicePaymentService payments,
            FinanceBudgetService budgets,
            FinanceAddressBookRepository addressBook,
            FinanceAddressBookService addressBookService,
            StationMemberService members,
            FinanceDuesService dues,
            FinanceStatementService statementService,
            FinanceStatementRepository statements,
            FinanceYearService years,
            FinanceYearReportService reports,
            FinanceDocumentService documentService,
            FinancePartnerClaimService partnerClaims,
            FinanceClaimPayments claimPayments,
            FinanceCollectedService collected,
            FinanceHolderRepository holders,
            InvoicePaymentCodes invoiceCodes,
            ForwardedReimbursements forwardedReimbursements,
            FinanceInboxArrivals arrivals,
            FinanceFundRepository fundRepository) {
        this.shares = shares;
        this.arrivals = arrivals;
        this.fundRepository = fundRepository;
        this.federation = federation;
        this.stations = stations;
        this.categories = categories;
        this.bookingService = bookingService;
        this.bookings = bookings;
        this.invoices = invoices;
        this.payments = payments;
        this.budgets = budgets;
        this.addressBook = addressBook;
        this.addressBookService = addressBookService;
        this.members = members;
        this.dues = dues;
        this.statementService = statementService;
        this.statements = statements;
        this.years = years;
        this.reports = reports;
        this.documentService = documentService;
        this.partnerClaims = partnerClaims;
        this.claimPayments = claimPayments;
        this.collected = collected;
        this.holders = holders;
        this.invoiceCodes = invoiceCodes;
        this.forwardedReimbursements = forwardedReimbursements;
    }

    @Override
    public void serveOn(FederationEndpoints endpoints) {
        serveBooks(endpoints);
        serveCollecting(endpoints);
        serveDuesStatementsAndYears(endpoints);
        serveReimbursements(endpoints);
    }

    private void serveReimbursements(FederationEndpoints endpoints) {
        endpoints.serve(RemoteFinanceRoutes.FORWARD_REIMBURSEMENT, this::forwardReimbursement);
        endpoints.<RemoteReimbursementReport, Void>serve(
                RemoteFinanceRoutes.REPORT_REIMBURSEMENT, (partner, params, body) -> {
                    reportReimbursement(partner, params, body);
                    return null;
                });
        endpoints.<Void, Void>serve(RemoteFinanceRoutes.RECALL_REIMBURSEMENT, (partner, params, body) -> {
            recallReimbursement(partner, params);
            return null;
        });
    }

    /**
     * Takes in a reimbursement the partner forwards to an account or fund shared with it to keep the books; its
     * bookkeepers here handle it from then on.
     */
    @Nullable
    Void forwardReimbursement(ServingPartner partner, PathParams params, Acting<RemoteReimbursementForward> request) {
        return write(partner, params, request, false, (shared, body, changedBy) -> {
            var forward = required(body);
            forwardedReimbursements.receive(partner.partnerId(), shared, forward, decoded(forward.data()), changedBy);
            return null;
        });
    }

    /**
     * Takes a step the partner reports of a reimbursement this station forwarded to it. Reports come as long as the
     * partnership lasts, whether or not the finances are still shared.
     */
    void reportReimbursement(ServingPartner partner, PathParams params, @Nullable RemoteReimbursementReport report) {
        forwardedReimbursements.applyReport(
                partner, params.integer("reimbursementId"), required(report), changeActor(partner, null));
    }

    /** Takes back a reimbursement the partner forwarded here, unless it was approved here meanwhile. */
    void recallReimbursement(ServingPartner partner, PathParams params) {
        forwardedReimbursements.recallHere(partner, params.integer("reimbursementId"), changeActor(partner, null));
    }

    private void serveCollecting(FederationEndpoints endpoints) {
        endpoints.<RemoteClaimSync, RemoteClaimSyncResult>serve(
                RemoteFinanceRoutes.SYNC_CLAIMS, (partner, params, body) -> syncClaims(partner, params, body));
        endpoints.serve(RemoteFinanceRoutes.PAY_PARTNER_COPY, this::payPartnerCopy);
        endpoints.serve(RemoteFinanceRoutes.UNDO_PARTNER_COPY_PAYMENT, this::undoPartnerCopyPayment);
        endpoints.<RemoteCollectedPayment, Void>serve(RemoteFinanceRoutes.REPORT_COLLECTED, (partner, params, body) -> {
            collected.report(partner, body);
            return null;
        });
    }

    RemoteClaimSyncResult syncClaims(ServingPartner partner, PathParams params, RemoteClaimSync request) {
        return Transactions.call(() -> {
            var shared = requireWritable(partner, params);
            return partnerClaims.sync(
                    partner.partnerId(), shared.account(), shared.fundId(), params.integer("planId"), request);
        });
    }

    FinanceBooking payPartnerCopy(
            ServingPartner partner, PathParams params, Acting<FinanceDuesPaymentRequest> request) {
        return write(partner, params, request, false, (shared, body, changedBy) -> {
            var asked = required(body);
            var copy = partnerClaims.requireCopy(readable(shared), partner.partnerId(), params.integer("entryId"));
            return partnerClaims.payCopy(
                    changedBy, readable(shared), copy, asked.amountCents(), asked.paidOn(), asked.purpose());
        });
    }

    @Nullable
    Void undoPartnerCopyPayment(ServingPartner partner, PathParams params, Acting<Void> request) {
        write(partner, params, request, false, (shared, none, changedBy) -> {
            var copy = partnerClaims.requireCopy(readable(shared), partner.partnerId(), params.integer("entryId"));
            partnerClaims.undoCopy(changedBy, readable(shared), copy, params.integer("bookingId"));
            return null;
        });
        return null;
    }

    private static String holderName(SharedAccount shared, Map<Integer, String> holderNames) {
        var fund = shared.fund();
        int holderId = fund != null ? fund.holderId() : shared.account().holderId();
        return holderNames.getOrDefault(holderId, shared.account().name());
    }

    private void serveDuesStatementsAndYears(FederationEndpoints endpoints) {
        endpoints.serve(RemoteFinanceRoutes.GET_DUES_PLANS, (partner, params, body) -> duesPlans(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_DUES_ENTRIES, (partner, params, body) -> duesEntries(partner, params));
        endpoints.serve(
                RemoteFinanceRoutes.GET_DUES_PAYMENTS, (partner, params, body) -> duesPayments(partner, params));
        endpoints.serve(RemoteFinanceRoutes.LIST_STATEMENTS, (partner, params, body) -> statements(partner, params));
        endpoints.serve(
                RemoteFinanceRoutes.GET_STATEMENT_FORMAT, (partner, params, body) -> statementFormat(partner, params));
        endpoints.serve(RemoteFinanceRoutes.UPLOAD_STATEMENT, this::readStatement);
        endpoints.serve(RemoteFinanceRoutes.GET_STATEMENT, (partner, params, body) -> statement(partner, params));
        endpoints.serve(RemoteFinanceRoutes.CONFIRM_STATEMENT, this::confirmStatement);
        endpoints.serve(RemoteFinanceRoutes.DISCARD_STATEMENT, this::discardStatement);
        endpoints.serve(RemoteFinanceRoutes.UNDO_STATEMENT_LINE, this::unmatchStatementLine);
        endpoints.serve(RemoteFinanceRoutes.LIST_DOCUMENTS, (partner, params, body) -> issued(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_DOCUMENT_FILE, (partner, params, body) -> issuedFile(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_YEAR_STATE, (partner, params, body) -> yearState(partner, params));
        endpoints.serve(
                RemoteFinanceRoutes.GET_YEAR_REPORT, (partner, params, body) -> yearFile(partner, params, false));
        endpoints.serve(
                RemoteFinanceRoutes.GET_YEAR_ARCHIVE, (partner, params, body) -> yearFile(partner, params, true));
    }

    private void serveBooks(FederationEndpoints endpoints) {
        endpoints.serve(RemoteFinanceRoutes.LIST_ACCOUNTS, (partner, params, body) -> accounts(partner));
        endpoints.serve(RemoteFinanceRoutes.GET_SETTINGS, (partner, params, body) -> settings(partner));
        endpoints.serve(RemoteFinanceRoutes.GET_SUMMARY, (partner, params, body) -> summary(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_BOOKINGS, (partner, params, body) -> bookingLines(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_INVOICES, (partner, params, body) -> invoiceList(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_INVOICE, (partner, params, body) -> invoice(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_INVOICE_FILE, (partner, params, body) -> invoiceFile(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_BUDGETS, (partner, params, body) -> budgetViews(partner));
        endpoints.serve(RemoteFinanceRoutes.LIST_GIVEN_BUDGETS, (partner, params, body) -> givenBudgets(partner));
        endpoints.serve(RemoteFinanceRoutes.CREATE_BOOKING, this::book);
        endpoints.serve(RemoteFinanceRoutes.UPDATE_BOOKING, this::rebook);
        endpoints.serve(RemoteFinanceRoutes.DELETE_BOOKING, this::unbook);
        endpoints.serve(RemoteFinanceRoutes.SET_OPENING, this::opening);
        endpoints.serve(RemoteFinanceRoutes.UPLOAD_INVOICE, this::upload);
        endpoints.serve(RemoteFinanceRoutes.UPDATE_INVOICE, this::changeInvoice);
        endpoints.serve(RemoteFinanceRoutes.APPROVE_INVOICE, this::approve);
        endpoints.serve(RemoteFinanceRoutes.CANCEL_INVOICE, this::cancel);
        endpoints.serve(RemoteFinanceRoutes.DELETE_INVOICE, this::removeInvoice);
        endpoints.serve(RemoteFinanceRoutes.LIST_CLAIMS, (partner, params, body) -> listClaims(partner, params));
        endpoints.serve(RemoteFinanceRoutes.PAY_CLAIM, this::payClaim);
        endpoints.serve(RemoteFinanceRoutes.UNDO_CLAIM_PAYMENT, this::undoClaimPayment);
        endpoints.serve(
                RemoteFinanceRoutes.GET_COUNTERPARTIES, (partner, params, body) -> counterparties(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_MEMBERS, (partner, params, body) -> memberNames(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_FUNDS, (partner, params, body) -> funds(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_MEMBER_BANKS, (partner, params, body) -> memberBanks(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_PAYMENT_CODE, (partner, params, body) -> paymentCode(partner, params));
        endpoints.serve(
                RemoteFinanceRoutes.GET_INVOICE_PAYMENT_CODE,
                (partner, params, body) -> invoicePaymentCode(partner, params));
        endpoints.serve(RemoteFinanceRoutes.CREATE_BUDGET, this::createPart);
        endpoints.serve(RemoteFinanceRoutes.UPDATE_BUDGET, this::changePart);
        endpoints.serve(RemoteFinanceRoutes.DELETE_BUDGET, this::removePart);
    }

    List<RemoteFinanceAccount> accounts(ServingPartner partner) {
        requireSharing(partner);
        var holderNames = new HashMap<Integer, String>();
        holders.findByStation(partner.servingStationId())
                .forEach(holder -> holderNames.put(holder.id(), holder.name()));
        return shares.sharedWith(partner.partnerId()).stream()
                .map(shared -> remoteOf(shared, holderNames))
                .toList();
    }

    private static RemoteFinanceAccount remoteOf(SharedAccount shared, Map<Integer, String> holderNames) {
        var fund = shared.fund();
        return new RemoteFinanceAccount(
                shared.account().id(),
                shared.uid(),
                fund == null
                        ? shared.account().name()
                        : FinanceFund.labelOn(shared.account().name(), fund.name()),
                shared.account().kind(),
                shared.account().iban(),
                shared.account().bic(),
                shared.account().bankName(),
                shared.account().archived() || (fund != null && fund.archived()),
                shared.level(),
                shared.fundId(),
                holderName(shared, holderNames));
    }

    RemoteFinanceSettings settings(ServingPartner partner) {
        requireSharing(partner);
        int stationId = partner.servingStationId();
        var settings = categories.settings(stationId);
        var year = categories.currentYear(stationId, settings);
        return new RemoteFinanceSettings(
                settings.yearStartMonth(), year.year(), year.start(), year.end(), categories.categories(stationId));
    }

    AccountSummary summary(ServingPartner partner, PathParams params) {
        var shared = requireShared(partner, params, false);
        return bookingService.summary(readable(shared), yearOf(partner, params));
    }

    List<BookingLine> bookingLines(ServingPartner partner, PathParams params) {
        var shared = requireShared(partner, params, false);
        int year = yearOf(partner, params);
        var actor = handlesReceipts(shared, params) ? actorOn(partner, shared) : viewerOn(partner, shared);
        return bookingService.withActions(
                actor, readable(shared), year, bookingService.bookingsFor(sharedIds(partner), readable(shared), year));
    }

    List<InvoiceView> invoiceList(ServingPartner partner, PathParams params) {
        var shared = requireShared(partner, params, false);
        return invoices
                .invoicesOn(partner.servingStationId(), shared.account().id(), handlesReceipts(shared, params))
                .stream()
                .filter(view -> inFund(shared, view.invoice().fundId()))
                .toList();
    }

    InvoiceView invoice(ServingPartner partner, PathParams params) {
        var shared = requireShared(partner, params, false);
        return invoiceOf(partner, shared, params.integer("invoiceId"), handlesReceipts(shared, params));
    }

    RemoteFinanceFile invoiceFile(ServingPartner partner, PathParams params) {
        var view = invoice(partner, params);
        if (view.fileWithheld()) throw FinanceRefusal.INVOICE_NOT_HERE.raise();
        boolean original = params.query("original").map(Boolean::parseBoolean).orElse(false);
        byte[] data = payments.file(view, original).orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
        if (data.length > MAX_FILE_BYTES) throw FinanceRefusal.PARTNER_FILE_TOO_LARGE.raise();
        String type = original || !view.invoice().paidCopy() ? view.mimeType() : "application/pdf";
        return new RemoteFinanceFile(view.fileName(), type, Base64.getEncoder().encodeToString(data));
    }

    List<BudgetView> budgetViews(ServingPartner partner) {
        requireSharing(partner);
        return budgets.budgets(actorOf(partner), null);
    }

    List<RemoteGivenBudget> givenBudgets(ServingPartner partner) {
        requireSharing(partner);
        var given = new HashSet<>(shares.givenBudgets(partner.partnerId()));
        var names = new HashMap<Integer, String>();
        categories
                .categories(partner.servingStationId())
                .forEach(category -> names.put(category.id(), category.name()));
        int startMonth = categories.settings(partner.servingStationId()).yearStartMonth();
        return budgets.readable(actorOf(partner)).stream()
                .filter(budget -> given.contains(budget.id()))
                .map(budget -> new RemoteGivenBudget(
                        budget.id(), budgetName(names.get(budget.categoryId()), budget, startMonth)))
                .toList();
    }

    FinanceBooking book(ServingPartner partner, PathParams params, Acting<BookingDraft> request) {
        return write(partner, params, request, false, (shared, draft, changedBy) -> {
            var created = bookingService.create(readable(shared), fundAsShared(shared, required(draft)), changedBy);
            return created;
        });
    }

    FinanceBooking rebook(ServingPartner partner, PathParams params, Acting<BookingDraft> request) {
        return write(partner, params, request, false, (shared, draft, changedBy) -> {
            var existing = bookingOn(shared, params);
            var changed = bookingService.updateOn(
                    readable(shared), existing, fundAsShared(shared, required(draft)), changedBy);
            return changed;
        });
    }

    @Nullable
    Void unbook(ServingPartner partner, PathParams params, Acting<Void> request) {
        return write(partner, params, request, false, (shared, none, changedBy) -> {
            var existing = bookingOn(shared, params);
            bookingService.deleteSingle(shared.account(), existing, changedBy);
            return null;
        });
    }

    AccountOpening opening(ServingPartner partner, PathParams params, Acting<OpeningRequest> request) {
        return write(partner, params, request, true, (shared, body, changedBy) -> {
            var asked = required(body);
            var opening = bookingService.setOpening(
                    readable(shared), asked.openingOn(), asked.openingBalanceCents(), changedBy);
            return opening;
        });
    }

    InvoiceView upload(ServingPartner partner, PathParams params, Acting<RemoteInvoiceUpload> request) {
        var uploaded = write(partner, params, request, false, (shared, body, changedBy) -> {
            var file = required(body);
            var upload = new DocumentIntake.Upload(file.fileName(), file.mimeType(), decoded(file.data()));
            var direction = Objects.requireNonNullElse(file.direction(), InvoiceDirection.INCOMING);
            var view = invoices.upload(
                    actorOn(partner, shared).by(changedBy),
                    shared.account().id(),
                    shared.fundId(),
                    () -> upload,
                    file.title(),
                    direction);
            return view;
        });
        arrivals.arrived(partner.servingStationId(), null);
        return uploaded;
    }

    InvoiceView changeInvoice(ServingPartner partner, PathParams params, Acting<InvoiceDraft> request) {
        return write(partner, params, request, false, (shared, body, changedBy) -> {
            var asked = required(body);
            var view = invoiceOf(
                    partner, shared, params.integer("invoiceId"), shared.level().books());
            Integer sharedFund = shared.fundId();
            var draft = new InvoiceDraft(
                    asked.direction(),
                    shared.account().id(),
                    asked.categoryId(),
                    asked.counterpartyId(),
                    asked.memberId(),
                    asked.counterpartyName(),
                    asked.invoiceNumber(),
                    asked.invoiceDate(),
                    asked.dueDate(),
                    asked.amountCents(),
                    asked.vatRatePermille(),
                    asked.vatCents(),
                    asked.note(),
                    sharedFund != null ? sharedFund : view.invoice().fundId());
            var changed = invoices.update(actorOn(partner, shared).by(changedBy), view, draft);
            return changed;
        });
    }

    InvoiceView approve(ServingPartner partner, PathParams params, Acting<Void> request) {
        return write(partner, params, request, false, (shared, none, changedBy) -> {
            var view = invoiceOf(
                    partner, shared, params.integer("invoiceId"), shared.level().books());
            var approved = invoices.approve(actorOn(partner, shared).by(changedBy), view);
            return approved;
        });
    }

    InvoiceView cancel(ServingPartner partner, PathParams params, Acting<InvoiceCancelRequest> request) {
        return write(partner, params, request, false, (shared, body, changedBy) -> {
            boolean cancelled = required(body).cancelled();
            var view = invoiceOf(
                    partner, shared, params.integer("invoiceId"), shared.level().books());
            var changed = invoices.setCancelled(actorOn(partner, shared).by(changedBy), view, cancelled);
            return changed;
        });
    }

    @Nullable
    Void removeInvoice(ServingPartner partner, PathParams params, Acting<Void> request) {
        return write(partner, params, request, false, (shared, none, changedBy) -> {
            var view = invoiceOf(
                    partner, shared, params.integer("invoiceId"), shared.level().books());
            invoices.delete(actorOn(partner, shared).by(changedBy), view);
            return null;
        });
    }

    List<ClaimView> listClaims(ServingPartner partner, PathParams params) {
        var shared = requireShared(partner, params, false);
        return claimPayments.openViews(actorOn(partner, shared), readable(shared)).stream()
                .map(ClaimView::withoutPartyIds)
                .toList();
    }

    FinanceBooking payClaim(ServingPartner partner, PathParams params, Acting<ClaimPaymentRequest> request) {
        return write(partner, params, request, false, (shared, body, changedBy) -> {
            var asked = required(body);
            var actor = actorOn(partner, shared).by(changedBy);
            var account = readable(shared);
            var claim = claimPayments.require(actor, account, params.integer("claimId"));
            return claimPayments.pay(actor, account, claim, asked.amountCents(), asked.paidOn(), asked.purpose());
        });
    }

    @Nullable
    Void undoClaimPayment(ServingPartner partner, PathParams params, Acting<Void> request) {
        return write(partner, params, request, false, (shared, none, changedBy) -> {
            var actor = actorOn(partner, shared).by(changedBy);
            var account = readable(shared);
            var claim = claimPayments.require(actor, account, params.integer("claimId"));
            claimPayments.undo(actor, account, claim, params.integer("bookingId"));
            return null;
        });
    }

    List<Counterparty> counterparties(ServingPartner partner, PathParams params) {
        requireWhole(requireShared(partner, params, true));
        return addressBook.findByStation(partner.servingStationId());
    }

    List<MemberCompletion> memberNames(ServingPartner partner, PathParams params) {
        requireWhole(requireShared(partner, params, true));
        return members.findCompletions(partner.servingStationId());
    }

    /**
     * The funds a partner's bookkeeper may book on or send a reimbursement to: every fund of an account shared whole,
     * archived ones included so older bookings keep their name, or the one fund shared.
     */
    List<RemoteFund> funds(ServingPartner partner, PathParams params) {
        var shared = requireShared(partner, params, true);
        var fund = shared.fund();
        var funds = fund != null
                ? List.of(fund)
                : fundRepository.findByAccount(shared.account().id());
        return funds.stream()
                .map(each -> new RemoteFund(each.id(), each.name(), each.archived()))
                .toList();
    }

    List<MemberBankDetails> memberBanks(ServingPartner partner, PathParams params) {
        requireWhole(requireShared(partner, params, true));
        return addressBook.banksAt(partner.servingStationId());
    }

    RemoteFinanceFile paymentCode(ServingPartner partner, PathParams params) {
        requireWhole(requireShared(partner, params, true));
        int stationId = partner.servingStationId();
        Long amount = amount(params, "amountCents", FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE)
                .orElse(null);
        String text = params.query("text").orElse(null);
        byte[] png;
        var counterpartyId = number(params, "counterpartyId", FinanceRefusal.COUNTERPARTY_NOT_HERE);
        if (counterpartyId.isPresent()) {
            var counterparty = addressBook
                    .findById(counterpartyId.get())
                    .filter(found -> found.stationId() == stationId)
                    .orElseThrow(FinanceRefusal.COUNTERPARTY_NOT_HERE::raise);
            png = addressBookService.counterpartyCode(counterparty, amount, text);
        } else {
            int memberId = number(params, "memberId", FinanceRefusal.MEMBER_NOT_HERE)
                    .orElseThrow(FinanceRefusal.MEMBER_NOT_HERE::raise);
            boolean here = addressBook.banksAt(stationId).stream().anyMatch(bank -> bank.memberId() == memberId);
            if (!here) throw FinanceRefusal.MEMBER_NOT_HERE.raise();
            png = addressBookService.memberCode(memberId, amount, text);
        }
        return new RemoteFinanceFile(
                "zahlcode.png", "image/png", Base64.getEncoder().encodeToString(png));
    }

    /**
     * The payment code of an open incoming invoice on the shared account or fund, for the partner's people who keep
     * its books. A fund shared on its own gives the partner no address book; drawing the code from a payee's bank
     * details is then recorded as the read of the partner's person whose name came along.
     */
    RemoteFinanceFile invoicePaymentCode(ServingPartner partner, PathParams params) {
        var shared = requireShared(partner, params, true);
        var view = invoiceOf(partner, shared, params.integer("invoiceId"), handlesReceipts(shared, params));
        Long amount = amount(params, "amountCents", FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE)
                .orElse(null);
        byte[] png = invoiceCodes.codeForPartner(
                readerOf(partner, params.query("by").orElse("")),
                view,
                amount,
                params.query("text").orElse(null),
                shared.fund() == null);
        return new RemoteFinanceFile(
                "zahlcode.png", "image/png", Base64.getEncoder().encodeToString(png));
    }

    FinanceBudget createPart(ServingPartner partner, PathParams params, Acting<BudgetDraft> request) {
        var asked = requiredActing(request);
        return Transactions.call(() -> {
            requireSharing(partner);
            return budgets.create(
                    actorOf(partner).by(changeActor(partner, asked.actor())), partnerBudget(required(asked.body())));
        });
    }

    FinanceBudget changePart(ServingPartner partner, PathParams params, Acting<BudgetDraft> request) {
        var asked = requiredActing(request);
        return Transactions.call(() -> {
            requireSharing(partner);
            var budget = requireBudget(partner, params);
            return budgets.update(
                    actorOf(partner).by(changeActor(partner, asked.actor())),
                    budget,
                    partnerBudget(required(asked.body())));
        });
    }

    @Nullable
    Void removePart(ServingPartner partner, PathParams params, Acting<Void> request) {
        var asked = requiredActing(request);
        Transactions.run(() -> {
            requireSharing(partner);
            var budget = requireBudget(partner, params);
            budgets.delete(actorOf(partner).by(changeActor(partner, asked.actor())), budget);
        });
        return null;
    }

    private FinanceBudget requireBudget(ServingPartner partner, PathParams params) {
        return budgets.findBudget(params.integer("budgetId"))
                .filter(found -> found.stationId() == partner.servingStationId())
                .orElseThrow(FinanceRefusal.BUDGET_NOT_HERE::raise);
    }

    private void requireSharing(ServingPartner partner) {
        if (partner.row().status() != FederationPartner.FederationStatus.ACTIVE
                || !federation.hasCapability(partner.row(), CapabilityType.FINANCE_SHARE, Direction.EXPORT)) {
            throw FinanceRefusal.FINANCE_NOT_SHARED.raise();
        }
    }

    List<FinanceDuesPlan> duesPlans(ServingPartner partner, PathParams params) {
        var shared = requireShared(partner, params, true);
        return dues.plansOn(shared.account()).stream()
                .filter(plan -> inFund(shared, plan.fundId()))
                .toList();
    }

    List<FinanceDuesEntry> duesEntries(ServingPartner partner, PathParams params) {
        var shared = requireShared(partner, params, true);
        var plan = dues.planOn(shared.account(), params.integer("planId"));
        if (!inFund(shared, plan.fundId())) throw FinanceRefusal.DUES_PLAN_NOT_HERE.raise();
        return dues.entriesKept(plan);
    }

    List<FinanceDuesPayment> duesPayments(ServingPartner partner, PathParams params) {
        var shared = requireShared(partner, params, true);
        return dues.paymentsKept(duesEntryOf(shared, params));
    }

    private FinanceDuesEntry duesEntryOf(SharedAccount shared, PathParams params) {
        var entry = dues.entryOn(shared.account(), params.integer("entryId"));
        if (!inFund(shared, entry.fundId())) throw FinanceRefusal.DUES_ENTRY_NOT_HERE.raise();
        return entry;
    }

    /**
     * The statements of a shared account: those still under review, or with {@code done=true} a page of the done
     * ones by {@code limit} and {@code offset}, as the station's own bookkeepers list them.
     */
    List<FinanceStatement> statements(ServingPartner partner, PathParams params) {
        var account = readable(requireWhole(requireShared(partner, params, true)));
        if (!params.query("done").map(Boolean::parseBoolean).orElse(false)) return statementService.open(account);
        return statementService.done(
                account,
                queryNumber(params, "limit", FinanceStatementService.DONE_PAGE),
                queryNumber(params, "offset", 0));
    }

    private static int queryNumber(PathParams params, String name, int fallback) {
        try {
            return params.query(name).map(String::strip).map(Integer::parseInt).orElse(fallback);
        } catch (NumberFormatException e) {
            throw GeneralRefusal.DOES_NOT_FIT.raise();
        }
    }

    FinanceStatementService.FinanceCsvFormat statementFormat(ServingPartner partner, PathParams params) {
        return statementService.format(readable(requireWhole(requireShared(partner, params, true))));
    }

    FinanceStatementView readStatement(
            ServingPartner partner, PathParams params, Acting<RemoteStatementUpload> request) {
        return write(partner, params, request, true, (shared, body, changedBy) -> {
            var file = required(body);
            var upload = new DocumentIntake.Upload(
                    Objects.requireNonNullElse(file.fileName(), ""), null, decoded(file.data()));
            var view = statementService.upload(
                    actorOn(partner, shared).by(changedBy),
                    readable(shared),
                    () -> upload,
                    file.preset(),
                    file.mapping(),
                    file.detect());
            return view;
        });
    }

    FinanceStatementView statement(ServingPartner partner, PathParams params) {
        var shared = requireWhole(requireShared(partner, params, true));
        return statementService.view(actorOn(partner, shared), statementOn(shared, params));
    }

    FinanceStatementView confirmStatement(
            ServingPartner partner, PathParams params, Acting<FinanceStatementConfirmRequest> request) {
        return write(partner, params, request, true, (shared, body, changedBy) -> {
            var statement = statementOn(shared, params);
            var view = statementService.confirm(
                    actorOn(partner, shared).by(changedBy),
                    statement,
                    Objects.requireNonNullElse(required(body).decisions(), List.of()));
            return view;
        });
    }

    FinanceStatementView unmatchStatementLine(ServingPartner partner, PathParams params, Acting<Void> request) {
        return write(
                partner,
                params,
                request,
                true,
                (shared, none, changedBy) -> statementService.unmatch(
                        actorOn(partner, shared).by(changedBy), statementOn(shared, params), params.integer("lineId")));
    }

    @Nullable
    Void discardStatement(ServingPartner partner, PathParams params, Acting<Void> request) {
        return write(partner, params, request, true, (shared, none, changedBy) -> {
            var statement = statementOn(shared, params);
            statementService.discard(statement, changedBy);
            return null;
        });
    }

    /**
     * The documents the station issued on a shared account and on no other, for those keeping its books at the
     * partner; its readers there get none.
     */
    List<FinanceDocument> issued(ServingPartner partner, PathParams params) {
        var shared = requireWhole(requireShared(partner, params, true));
        return documentService.documentsOn(shared.account());
    }

    RemoteFinanceFile issuedFile(ServingPartner partner, PathParams params) {
        var shared = requireWhole(requireShared(partner, params, true));
        var document = documentService.requireOn(shared.account(), params.integer("documentId"));
        byte[] data = documentService.file(document);
        if (data.length > MAX_FILE_BYTES) throw FinanceRefusal.PARTNER_FILE_TOO_LARGE.raise();
        return new RemoteFinanceFile(
                document.fileName(), "application/pdf", Base64.getEncoder().encodeToString(data));
    }

    FinanceYearState yearState(ServingPartner partner, PathParams params) {
        var shared = requireWhole(requireShared(partner, params, false));
        return years.state(readable(shared), params.integer("year"));
    }

    /**
     * The year report or the archive behind it. The members' receipts and the documents the station issued go into the
     * archive only for those keeping the account's books at the partner, as they do for its bookkeepers here; an issued
     * receipt also concerning another account stays out, since they keep the books of the shared account only. A
     * reader there gets what a viewer gets.
     */
    RemoteFinanceFile yearFile(ServingPartner partner, PathParams params, boolean archive) {
        var shared = requireShared(partner, params, false);
        var reader = new ReadableAccount(
                shared.account(),
                handlesReceipts(shared, params) ? AccountAccess.BOOKKEEPER : AccountAccess.VIEWER,
                shared.fundId());
        String by = params.query("by").orElse("");
        int year = params.integer("year");
        var bookkept = reader.access().books() && shared.fund() == null
                ? Set.of(shared.account().id())
                : Set.<Integer>of();
        var document = archive
                ? reports.archiveFor(sharedIds(partner), bookkept, reader, year, by, false)
                : reports.reportFor(sharedIds(partner), bookkept, reader, year, by, false);
        if (document.bytes().length > MAX_FILE_BYTES) throw FinanceRefusal.PARTNER_FILE_TOO_LARGE.raise();
        return new RemoteFinanceFile(
                document.filename(),
                archive ? "application/zip" : "application/pdf",
                Base64.getEncoder().encodeToString(document.bytes()));
    }

    private FinanceStatement statementOn(SharedAccount shared, PathParams params) {
        return statements
                .findById(params.integer("statementId"))
                .filter(found -> found.accountId() == shared.account().id())
                .orElseThrow(FinanceRefusal.STATEMENT_NOT_HERE::raise);
    }

    /**
     * The shared account a write goes to, its share row locked for the running transaction, so the write and the
     * record of it either both happen while the account is shared to keep its books or neither does.
     */
    private SharedAccount requireWritable(ServingPartner partner, PathParams params) {
        var shared = requireShared(partner, params, true);
        Integer fundId = shared.fundId();
        var level = (fundId == null
                        ? shares.lockShare(shared.account().id(), partner.partnerId())
                        : shares.lockFundShare(fundId, partner.partnerId()))
                .orElseThrow(FinanceRefusal.SHARED_ACCOUNT_NOT_HERE::raise);
        if (!level.books()) throw FinanceRefusal.SHARED_ACCOUNT_READ_ONLY.raise();
        return shared;
    }

    private SharedAccount requireShared(ServingPartner partner, PathParams params, boolean books) {
        requireSharing(partner);
        UUID uid = params.uuid("accountUid");
        var shared = shares.sharedAccount(partner.partnerId(), uid)
                .orElseThrow(FinanceRefusal.SHARED_ACCOUNT_NOT_HERE::raise);
        if (books && !shared.level().books()) throw FinanceRefusal.SHARED_ACCOUNT_READ_ONLY.raise();
        return shared;
    }

    private Set<Integer> sharedIds(ServingPartner partner) {
        var accounts = new HashSet<Integer>();
        for (var shared : shares.sharedWith(partner.partnerId())) {
            if (shared.fundId() == null) accounts.add(shared.account().id());
        }
        return Set.copyOf(accounts);
    }

    /** The people of a partner station, acting on everything shared with it and owning the budgets given to it. */
    private FinanceActor actorOf(ServingPartner partner) {
        return actorOf(partner, shares.sharedWith(partner.partnerId()), shares.givenBudgets(partner.partnerId()));
    }

    /** The people of a partner station, acting on one shared account or fund. */
    private static FinanceActor actorOn(ServingPartner partner, SharedAccount shared) {
        return actorOf(partner, List.of(shared), List.of());
    }

    /**
     * The people of a partner station reading one shared account or fund without keeping its books there, so what
     * they may do with a record is what a viewer may.
     */
    private static FinanceActor viewerOn(ServingPartner partner, SharedAccount shared) {
        var fund = shared.fund();
        return FinanceActor.ofPartner(
                partner.servingStationId(),
                fund == null ? List.of(new ReadableAccount(shared.account(), AccountAccess.VIEWER)) : List.of(),
                fund == null ? List.of() : List.of(new ReadableFund(shared.account(), fund, AccountAccess.VIEWER)),
                List.of(),
                new ChangeActor.Partner(partner.askingStationUid(), "", ""));
    }

    private static FinanceActor actorOf(ServingPartner partner, List<SharedAccount> shared, List<Integer> given) {
        var accounts = new ArrayList<ReadableAccount>();
        var funds = new ArrayList<ReadableFund>();
        for (var each : shared) {
            var fund = each.fund();
            if (fund == null) accounts.add(new ReadableAccount(each.account(), accessOf(each)));
            else funds.add(new ReadableFund(each.account(), fund, accessOf(each)));
        }
        return FinanceActor.ofPartner(
                partner.servingStationId(),
                accounts,
                funds,
                given,
                new ChangeActor.Partner(partner.askingStationUid(), "", ""));
    }

    /**
     * Refuses what only the whole account takes, such as statements, the start of the books, the year's close and the
     * documents its holder issued, where only a fund of it is shared.
     */
    private static SharedAccount requireWhole(SharedAccount shared) {
        if (shared.fund() != null) throw FinanceRefusal.SHARED_FUND_ONLY.raise();
        return shared;
    }

    /** Whether a record of the shared account, kept for a fund or for none, lies within what is shared. */
    private static boolean inFund(SharedAccount shared, @Nullable Integer fundId) {
        Integer shown = shared.fundId();
        return shown == null || shown.equals(fundId);
    }

    private InvoiceView invoiceOf(ServingPartner partner, SharedAccount shared, int invoiceId, boolean receipts) {
        var actor = receipts ? actorOn(partner, shared) : viewerOn(partner, shared);
        var view = invoices.requireOn(actor, shared.account().id(), invoiceId, receipts);
        if (!inFund(shared, view.invoice().fundId())) throw FinanceRefusal.INVOICE_NOT_HERE.raise();
        return view;
    }

    /**
     * Whether a read is for somebody handling the receipts of reimbursements on a shared account: a keeper of its
     * books at a partner station it is shared with as manager. Writes are only ever for those.
     */
    private static boolean handlesReceipts(SharedAccount shared, PathParams params) {
        return shared.level().books()
                && params.query("books").map(Boolean::parseBoolean).orElse(false);
    }

    private static AccountAccess accessOf(SharedAccount shared) {
        return shared.level().books() ? AccountAccess.BOOKKEEPER : AccountAccess.VIEWER;
    }

    private static ReadableAccount readable(SharedAccount shared) {
        return new ReadableAccount(shared.account(), accessOf(shared), shared.fundId());
    }

    private FinanceBooking bookingOn(SharedAccount shared, PathParams params) {
        return bookings.findById(params.integer("bookingId"))
                .filter(found -> found.accountId() == shared.account().id())
                .filter(found -> inFund(shared, found.fundId()))
                .orElseThrow(FinanceRefusal.BOOKING_NOT_HERE::raise);
    }

    private int yearOf(ServingPartner partner, PathParams params) {
        var year = number(params, "year", FinanceRefusal.FINANCIAL_YEAR_INVALID);
        if (year.isPresent()) return year.get();
        int stationId = partner.servingStationId();
        var today = StationFormat.today(stations.findById(stationId).orElse(null));
        return categories.settings(stationId).yearOf(today).year();
    }

    /** An amount a partner sent as a query parameter, refused when it is no number rather than failing. */
    private static Optional<Long> amount(PathParams params, String name, FinanceRefusal refusal) {
        var text = params.query(name).filter(value -> !value.isBlank());
        if (text.isEmpty()) return Optional.empty();
        try {
            return Optional.of(Long.parseLong(text.get().strip()));
        } catch (NumberFormatException e) {
            throw refusal.raise();
        }
    }

    /** An id or a year a partner sent as a query parameter, refused when it is no such number rather than failing. */
    private static Optional<Integer> number(PathParams params, String name, FinanceRefusal refusal) {
        var text = params.query(name).filter(value -> !value.isBlank());
        if (text.isEmpty()) return Optional.empty();
        try {
            return Optional.of(Integer.parseInt(text.get().strip()));
        } catch (NumberFormatException e) {
            throw refusal.raise();
        }
    }

    private static byte[] decoded(@Nullable String base64) {
        if (base64 == null) throw FinanceRefusal.PARTNER_FILE_UNREADABLE.raise();
        if (base64.length() > MAX_BASE64_CHARS) throw FinanceRefusal.PARTNER_FILE_TOO_LARGE.raise();
        byte[] data;
        try {
            data = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            throw FinanceRefusal.PARTNER_FILE_UNREADABLE.raise();
        }
        if (data.length > MAX_FILE_BYTES) throw FinanceRefusal.PARTNER_FILE_TOO_LARGE.raise();
        return data;
    }

    /**
     * The booking as a partner's bookkeeper entered it, with the fund it names where the account is shared whole, and
     * on the shared fund where only one fund is: the booking service then refuses a fund of another account or one that
     * is archived.
     */
    private static BookingDraft fundAsShared(SharedAccount shared, BookingDraft draft) {
        if (shared.fund() == null) return draft;
        return new BookingDraft(
                draft.bookedOn(),
                draft.amountCents(),
                draft.categoryId(),
                draft.counterpartyId(),
                draft.memberId(),
                draft.counterpartyName(),
                draft.purpose());
    }

    private static BudgetDraft partnerBudget(BudgetDraft draft) {
        return new BudgetDraft(
                draft.categoryId(),
                draft.accountId(),
                draft.parentId(),
                draft.name(),
                draft.year(),
                draft.spendingCents(),
                draft.incomeCents(),
                null);
    }

    /**
     * Runs a partner's write on an account it shares with the right to keep the books, in one transaction, and
     * records it in the account's partner history under the person who acted.
     *
     * @param partner the partner asking
     * @param params  the address of the call
     * @param request the person who acts and what they send
     * @param whole   whether the write needs a share of the whole account rather than of one of its funds
     * @param action  the write, answering what it changed and how it is recorded
     * @param <B>     what the partner sends
     * @param <R>     what the write answers
     * @return what the write answers
     */
    private <B, R> R write(
            ServingPartner partner,
            PathParams params,
            @Nullable Acting<B> request,
            boolean whole,
            PartnerWrite<B, R> action) {
        var asked = requiredActing(request);
        var changedBy = changeActor(partner, asked.actor());
        return Transactions.call(() -> {
            var writable = requireWritable(partner, params);
            var shared = whole ? requireWhole(writable) : writable;
            return action.write(shared, asked.body(), changedBy);
        });
    }

    private static <B> Acting<B> requiredActing(@Nullable Acting<B> request) {
        if (request == null) throw BodyRefusal.BODY_DOES_NOT_MATCH.raise();
        return request;
    }

    private static <B> B required(@Nullable B body) {
        if (body == null) throw BodyRefusal.BODY_DOES_NOT_MATCH.raise();
        return body;
    }

    /**
     * A partner's write on what is shared, given the person the change log records for it.
     *
     * @param <B> what the partner sends
     * @param <R> what the write answers
     */
    @FunctionalInterface
    private interface PartnerWrite<B, R> {
        /**
         * Makes the change.
         *
         * @param shared    what the partner reaches
         * @param body      what the partner sent
         * @param changedBy the partner's person, as the change log records them
         * @return what the write answers
         */
        @Nullable
        R write(SharedAccount shared, @Nullable B body, ChangeActor changedBy);
    }

    /** The partner's person who read, as the change log records them: the partner station and the name sent along. */
    private ChangeActor readerOf(ServingPartner partner, String name) {
        return new ChangeActor.Partner(
                partner.askingStationUid(),
                FederationDisplayNames.partnerName(stations, partner.row(), ""),
                Texts.strip(name));
    }

    /** The partner's person as the change log records them: the partner station and the name the partner sent. */
    private ChangeActor changeActor(ServingPartner partner, @Nullable FederationActor actor) {
        return readerOf(partner, actor == null ? "" : actor.displayName());
    }

    /** A given budget's name for the partner: its category, its own name, and the financial year it is for. */
    private static String budgetName(@Nullable String category, FinanceBudget budget, int startMonth) {
        String name = Objects.requireNonNullElse(category, "");
        String named = budget.name().isBlank() ? name : name + ", " + budget.name();
        return named + " (" + FinancialYear.label(startMonth, budget.year(), '/') + ")";
    }
}
