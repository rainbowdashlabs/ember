/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.documents.service.DocumentIntake;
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
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPayment;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceExpectedPayment;
import dev.chojo.ember.feature.finance.entity.FinancePartnerAction;
import dev.chojo.ember.feature.finance.entity.FinanceStatement;
import dev.chojo.ember.feature.finance.entity.FinanceStatementView;
import dev.chojo.ember.feature.finance.entity.FinanceYearState;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.MemberBankDetails;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.ReadableFund;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceShareRepository;
import dev.chojo.ember.feature.finance.repository.FinanceShareRepository.SharedAccount;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteBookingRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteBudgetRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteCancelRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteCollectedPayment;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteDuesPayment;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteExpectedResult;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteExpectedSync;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceAccount;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceActor;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceFile;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceSettings;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteGivenBudget;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteInvoiceRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteInvoiceUpload;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteOpeningRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemotePaymentRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteStatementConfirmation;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteStatementUpload;
import dev.chojo.ember.feature.members.entity.MemberCompletion;
import dev.chojo.ember.feature.members.service.StationMemberService;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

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
    private final FinanceExpectedService expected;
    private final FinanceCollectedService collected;
    private final FinanceHolderRepository holders;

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
            FinanceExpectedService expected,
            FinanceCollectedService collected,
            FinanceHolderRepository holders) {
        this.shares = shares;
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
        this.expected = expected;
        this.collected = collected;
        this.holders = holders;
    }

    @Override
    public void serveOn(FederationEndpoints endpoints) {
        serveBooks(endpoints);
        serveCollecting(endpoints);
        serveDuesStatementsAndYears(endpoints);
    }

    private void serveCollecting(FederationEndpoints endpoints) {
        endpoints.<RemoteExpectedSync, RemoteExpectedResult>serve(
                RemoteFinanceRoutes.SYNC_EXPECTED, (partner, params, body) -> syncExpected(partner, params, body));
        endpoints.<RemoteDuesPayment, FinanceBooking>serve(
                RemoteFinanceRoutes.PAY_EXPECTED, (partner, params, body) -> payExpected(partner, params, body));
        endpoints.<RemoteFinanceActor, Void>serve(RemoteFinanceRoutes.UNDO_EXPECTED, (partner, params, body) -> {
            undoExpected(partner, params, body);
            return null;
        });
        endpoints.<RemoteCollectedPayment, Void>serve(RemoteFinanceRoutes.REPORT_COLLECTED, (partner, params, body) -> {
            collected.report(partner, body);
            return null;
        });
    }

    RemoteExpectedResult syncExpected(ServingPartner partner, PathParams params, RemoteExpectedSync request) {
        return Transactions.call(() -> {
            var shared = requireWritable(partner, params);
            return expected.sync(
                    partner.partnerId(), shared.account(), shared.fundId(), params.integer("planId"), request);
        });
    }

    FinanceBooking payExpected(ServingPartner partner, PathParams params, RemoteDuesPayment request) {
        var booking = Transactions.call(() -> {
            var shared = requireWritable(partner, params);
            var payment = expected.requireOfPartner(readable(shared), partner.partnerId(), params.integer("entryId"));
            var created = expected.payOn(
                    readable(shared), payment, request.paidOn(), request.amountCents(), request.purpose(), null);
            record(partner, shared, request.actor(), FinancePartnerAction.DUES_PAID, expectedName(payment));
            return created;
        });
        expected.reportSoon();
        return booking;
    }

    void undoExpected(ServingPartner partner, PathParams params, RemoteFinanceActor actor) {
        Transactions.run(() -> {
            var shared = requireWritable(partner, params);
            var payment = expected.requireOfPartner(readable(shared), partner.partnerId(), params.integer("entryId"));
            expected.undoOn(readable(shared), payment, params.integer("bookingId"));
            record(partner, shared, actor, FinancePartnerAction.DUES_PAYMENT_UNDONE, expectedName(payment));
        });
        expected.reportSoon();
    }

    private static String holderName(SharedAccount shared, Map<Integer, String> holderNames) {
        int holderId = shared.fund() != null
                ? shared.fund().holderId()
                : shared.account().holderId();
        return holderNames.getOrDefault(holderId, shared.account().name());
    }

    private static String expectedName(FinanceExpectedPayment payment) {
        return payment.planName() + ", " + payment.reference();
    }

    private void serveDuesStatementsAndYears(FederationEndpoints endpoints) {
        endpoints.serve(RemoteFinanceRoutes.GET_DUES_PLANS, (partner, params, body) -> duesPlans(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_DUES_ENTRIES, (partner, params, body) -> duesEntries(partner, params));
        endpoints.serve(
                RemoteFinanceRoutes.GET_DUES_PAYMENTS, (partner, params, body) -> duesPayments(partner, params));
        endpoints.<RemoteDuesPayment, FinanceBooking>serve(
                RemoteFinanceRoutes.PAY_DUES, (partner, params, body) -> payDues(partner, params, body));
        endpoints.<RemoteFinanceActor, Void>serve(RemoteFinanceRoutes.UNDO_DUES_PAYMENT, (partner, params, body) -> {
            undoDues(partner, params, body);
            return null;
        });
        endpoints.serve(
                RemoteFinanceRoutes.LIST_STATEMENTS, (partner, params, body) -> openStatements(partner, params));
        endpoints.serve(
                RemoteFinanceRoutes.GET_STATEMENT_FORMAT, (partner, params, body) -> statementFormat(partner, params));
        endpoints.<RemoteStatementUpload, FinanceStatementView>serve(
                RemoteFinanceRoutes.UPLOAD_STATEMENT, (partner, params, body) -> readStatement(partner, params, body));
        endpoints.serve(RemoteFinanceRoutes.GET_STATEMENT, (partner, params, body) -> statement(partner, params));
        endpoints.<RemoteStatementConfirmation, FinanceStatementView>serve(
                RemoteFinanceRoutes.CONFIRM_STATEMENT,
                (partner, params, body) -> confirmStatement(partner, params, body));
        endpoints.<RemoteFinanceActor, Void>serve(RemoteFinanceRoutes.DISCARD_STATEMENT, (partner, params, body) -> {
            discardStatement(partner, params, body);
            return null;
        });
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
        endpoints.<RemoteBookingRequest, FinanceBooking>serve(
                RemoteFinanceRoutes.CREATE_BOOKING, (partner, params, body) -> book(partner, params, body));
        endpoints.<RemoteBookingRequest, FinanceBooking>serve(
                RemoteFinanceRoutes.UPDATE_BOOKING, (partner, params, body) -> rebook(partner, params, body));
        endpoints.<RemoteFinanceActor, Void>serve(RemoteFinanceRoutes.DELETE_BOOKING, (partner, params, body) -> {
            unbook(partner, params, body);
            return null;
        });
        endpoints.<RemoteOpeningRequest, AccountOpening>serve(
                RemoteFinanceRoutes.SET_OPENING, (partner, params, body) -> opening(partner, params, body));
        endpoints.<RemoteInvoiceUpload, InvoiceView>serve(
                RemoteFinanceRoutes.UPLOAD_INVOICE, (partner, params, body) -> upload(partner, params, body));
        endpoints.<RemoteInvoiceRequest, InvoiceView>serve(
                RemoteFinanceRoutes.UPDATE_INVOICE, (partner, params, body) -> changeInvoice(partner, params, body));
        endpoints.<RemoteFinanceActor, InvoiceView>serve(
                RemoteFinanceRoutes.APPROVE_INVOICE, (partner, params, body) -> approve(partner, params, body));
        endpoints.<RemoteCancelRequest, InvoiceView>serve(
                RemoteFinanceRoutes.CANCEL_INVOICE, (partner, params, body) -> cancel(partner, params, body));
        endpoints.<RemoteFinanceActor, Void>serve(RemoteFinanceRoutes.DELETE_INVOICE, (partner, params, body) -> {
            removeInvoice(partner, params, body);
            return null;
        });
        endpoints.<RemotePaymentRequest, FinanceBooking>serve(
                RemoteFinanceRoutes.PAY_INVOICE, (partner, params, body) -> pay(partner, params, body));
        endpoints.<RemoteFinanceActor, Void>serve(RemoteFinanceRoutes.UNDO_PAYMENT, (partner, params, body) -> {
            undoPayment(partner, params, body);
            return null;
        });
        endpoints.serve(
                RemoteFinanceRoutes.GET_COUNTERPARTIES, (partner, params, body) -> counterparties(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_MEMBERS, (partner, params, body) -> memberNames(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_MEMBER_BANKS, (partner, params, body) -> memberBanks(partner, params));
        endpoints.serve(RemoteFinanceRoutes.GET_PAYMENT_CODE, (partner, params, body) -> paymentCode(partner, params));
        endpoints.<RemoteBudgetRequest, FinanceBudget>serve(
                RemoteFinanceRoutes.CREATE_BUDGET, (partner, params, body) -> createPart(partner, body));
        endpoints.<RemoteBudgetRequest, FinanceBudget>serve(
                RemoteFinanceRoutes.UPDATE_BUDGET, (partner, params, body) -> changePart(partner, params, body));
        endpoints.<RemoteFinanceActor, Void>serve(RemoteFinanceRoutes.DELETE_BUDGET, (partner, params, body) -> {
            removePart(partner, params, body);
            return null;
        });
    }

    List<RemoteFinanceAccount> accounts(ServingPartner partner) {
        requireSharing(partner);
        var holderNames = new HashMap<Integer, String>();
        holders.findByStation(partner.servingStationId())
                .forEach(holder -> holderNames.put(holder.id(), holder.name()));
        return shares.sharedWith(partner.partnerId()).stream()
                .map(shared -> new RemoteFinanceAccount(
                        shared.account().id(),
                        shared.uid(),
                        shared.fund() == null
                                ? shared.account().name()
                                : shared.account().name() + " · "
                                        + shared.fund().name(),
                        shared.account().kind(),
                        shared.account().iban(),
                        shared.account().bic(),
                        shared.account().bankName(),
                        shared.account().archived()
                                || (shared.fund() != null && shared.fund().archived()),
                        shared.level(),
                        shared.fundId(),
                        holderName(shared, holderNames)))
                .toList();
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
        return bookingService.bookingsFor(sharedIds(partner), readable(shared), yearOf(partner, params));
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
        return budgets.budgetsAs(budgetReader(partner), null);
    }

    List<RemoteGivenBudget> givenBudgets(ServingPartner partner) {
        requireSharing(partner);
        var given = new HashSet<>(shares.givenBudgets(partner.partnerId()));
        var names = new HashMap<Integer, String>();
        categories
                .categories(partner.servingStationId())
                .forEach(category -> names.put(category.id(), category.name()));
        int startMonth = categories.settings(partner.servingStationId()).yearStartMonth();
        return budgets.readableAs(budgetReader(partner)).stream()
                .filter(budget -> given.contains(budget.id()))
                .map(budget -> new RemoteGivenBudget(
                        budget.id(), budgetName(names.get(budget.categoryId()), budget, startMonth)))
                .toList();
    }

    FinanceBooking book(ServingPartner partner, PathParams params, RemoteBookingRequest request) {
        return Transactions.call(() -> {
            var shared = requireWritable(partner, params);
            var created = bookingService.create(readable(shared), draftOf(request), null);
            record(partner, shared, request.actor(), FinancePartnerAction.BOOKING_CREATED, bookingName(created));
            return created;
        });
    }

    FinanceBooking rebook(ServingPartner partner, PathParams params, RemoteBookingRequest request) {
        return Transactions.call(() -> {
            var shared = requireWritable(partner, params);
            var existing = bookingOn(shared, params);
            var changed = bookingService.updateOn(readable(shared), existing, draftOf(request));
            record(partner, shared, request.actor(), FinancePartnerAction.BOOKING_CHANGED, bookingName(changed));
            return changed;
        });
    }

    void unbook(ServingPartner partner, PathParams params, RemoteFinanceActor actor) {
        Transactions.run(() -> {
            var shared = requireWritable(partner, params);
            var existing = bookingOn(shared, params);
            bookingService.deleteSingle(shared.account(), existing);
            record(partner, shared, actor, FinancePartnerAction.BOOKING_REMOVED, bookingName(existing));
        });
    }

    AccountOpening opening(ServingPartner partner, PathParams params, RemoteOpeningRequest request) {
        return Transactions.call(() -> {
            var shared = requireWhole(requireWritable(partner, params));
            var opening = bookingService.setOpening(readable(shared), request.openingOn(), request.balanceCents());
            record(
                    partner,
                    shared,
                    request.actor(),
                    FinancePartnerAction.OPENING_SET,
                    Objects.toString(request.openingOn(), ""));
            return opening;
        });
    }

    InvoiceView upload(ServingPartner partner, PathParams params, RemoteInvoiceUpload request) {
        return Transactions.call(() -> {
            var shared = requireWritable(partner, params);
            byte[] data = decoded(request.data());
            var upload = new DocumentIntake.Upload(request.fileName(), request.mimeType(), data);
            var direction = Objects.requireNonNullElse(request.direction(), InvoiceDirection.INCOMING);
            var view = invoices.uploadAs(
                    keeper(partner, shared),
                    shared.account().id(),
                    shared.fundId(),
                    upload,
                    request.title(),
                    direction);
            record(partner, shared, request.actor(), FinancePartnerAction.INVOICE_UPLOADED, view.title());
            return view;
        });
    }

    InvoiceView changeInvoice(ServingPartner partner, PathParams params, RemoteInvoiceRequest request) {
        return Transactions.call(() -> {
            var shared = requireWritable(partner, params);
            var view = invoiceOf(
                    partner, shared, params.integer("invoiceId"), shared.level().books());
            var draft = new InvoiceDraft(
                    request.direction(),
                    shared.account().id(),
                    request.categoryId(),
                    request.counterpartyId(),
                    request.memberId(),
                    request.counterpartyName(),
                    request.invoiceNumber(),
                    request.invoiceDate(),
                    request.dueDate(),
                    request.amountCents(),
                    request.vatRatePermille(),
                    request.vatCents(),
                    request.note(),
                    shared.fundId() != null ? shared.fundId() : view.invoice().fundId());
            var changed = invoices.updateAs(keeper(partner, shared), view, draft);
            record(partner, shared, request.actor(), FinancePartnerAction.INVOICE_CHANGED, invoiceName(changed));
            return changed;
        });
    }

    InvoiceView approve(ServingPartner partner, PathParams params, RemoteFinanceActor actor) {
        return Transactions.call(() -> {
            var shared = requireWritable(partner, params);
            var view = invoiceOf(
                    partner, shared, params.integer("invoiceId"), shared.level().books());
            var approved = invoices.approveAs(keeper(partner, shared), view);
            record(partner, shared, actor, FinancePartnerAction.INVOICE_APPROVED, invoiceName(approved));
            return approved;
        });
    }

    InvoiceView cancel(ServingPartner partner, PathParams params, RemoteCancelRequest request) {
        return Transactions.call(() -> {
            var shared = requireWritable(partner, params);
            var view = invoiceOf(
                    partner, shared, params.integer("invoiceId"), shared.level().books());
            var changed = invoices.setCancelledAs(keeper(partner, shared), view, request.cancelled());
            var action = request.cancelled()
                    ? FinancePartnerAction.INVOICE_CANCELLED
                    : FinancePartnerAction.INVOICE_REOPENED;
            record(partner, shared, request.actor(), action, invoiceName(changed));
            return changed;
        });
    }

    void removeInvoice(ServingPartner partner, PathParams params, RemoteFinanceActor actor) {
        Transactions.run(() -> {
            var shared = requireWritable(partner, params);
            var view = invoiceOf(
                    partner, shared, params.integer("invoiceId"), shared.level().books());
            invoices.deleteAs(keeper(partner, shared), view);
            record(partner, shared, actor, FinancePartnerAction.INVOICE_REMOVED, invoiceName(view));
        });
    }

    FinanceBooking pay(ServingPartner partner, PathParams params, RemotePaymentRequest request) {
        return Transactions.call(() -> {
            var shared = requireWritable(partner, params);
            var view = invoiceOf(
                    partner, shared, params.integer("invoiceId"), shared.level().books());
            var booking = payments.payOn(readable(shared), view, request.paidOn(), request.purpose(), null);
            record(partner, shared, request.actor(), FinancePartnerAction.INVOICE_PAID, invoiceName(view));
            return booking;
        });
    }

    void undoPayment(ServingPartner partner, PathParams params, RemoteFinanceActor actor) {
        Transactions.run(() -> {
            var shared = requireWritable(partner, params);
            var view = invoiceOf(
                    partner, shared, params.integer("invoiceId"), shared.level().books());
            payments.undoOn(shared.account(), view, null);
            record(partner, shared, actor, FinancePartnerAction.INVOICE_PAYMENT_UNDONE, invoiceName(view));
        });
    }

    List<Counterparty> counterparties(ServingPartner partner, PathParams params) {
        requireShared(partner, params, true);
        return addressBook.findByStation(partner.servingStationId());
    }

    List<MemberCompletion> memberNames(ServingPartner partner, PathParams params) {
        requireShared(partner, params, true);
        return members.findCompletions(partner.servingStationId());
    }

    List<MemberBankDetails> memberBanks(ServingPartner partner, PathParams params) {
        requireShared(partner, params, true);
        return addressBook.banksAt(partner.servingStationId());
    }

    RemoteFinanceFile paymentCode(ServingPartner partner, PathParams params) {
        requireShared(partner, params, true);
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

    FinanceBudget createPart(ServingPartner partner, RemoteBudgetRequest request) {
        return Transactions.call(() -> {
            requireSharing(partner);
            var created = budgets.createAs(budgetReader(partner), budgetDraftOf(request));
            recordBudget(partner, request.actor(), FinancePartnerAction.BUDGET_PART_CREATED, created);
            return created;
        });
    }

    FinanceBudget changePart(ServingPartner partner, PathParams params, RemoteBudgetRequest request) {
        return Transactions.call(() -> {
            requireSharing(partner);
            var budget = requireBudget(partner, params);
            var changed = budgets.updateAs(budgetReader(partner), budget, budgetDraftOf(request));
            recordBudget(partner, request.actor(), FinancePartnerAction.BUDGET_PART_CHANGED, changed);
            return changed;
        });
    }

    void removePart(ServingPartner partner, PathParams params, RemoteFinanceActor actor) {
        Transactions.run(() -> {
            requireSharing(partner);
            var budget = requireBudget(partner, params);
            budgets.deleteAs(budgetReader(partner), budget);
            recordBudget(partner, actor, FinancePartnerAction.BUDGET_PART_REMOVED, budget);
        });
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
        return dues.entriesOf(plan);
    }

    List<FinanceDuesPayment> duesPayments(ServingPartner partner, PathParams params) {
        var shared = requireShared(partner, params, true);
        return dues.payments(duesEntryOf(shared, params));
    }

    private FinanceDuesEntry duesEntryOf(SharedAccount shared, PathParams params) {
        var entry = dues.entryOn(shared.account(), params.integer("entryId"));
        if (!inFund(shared, entry.fundId())) throw FinanceRefusal.DUES_ENTRY_NOT_HERE.raise();
        return entry;
    }

    FinanceBooking payDues(ServingPartner partner, PathParams params, RemoteDuesPayment request) {
        return Transactions.call(() -> {
            var shared = requireWritable(partner, params);
            var entry = duesEntryOf(shared, params);
            var booking = dues.payOn(
                    readable(shared), entry, request.paidOn(), request.amountCents(), request.purpose(), null);
            record(partner, shared, request.actor(), FinancePartnerAction.DUES_PAID, duesName(entry));
            return booking;
        });
    }

    void undoDues(ServingPartner partner, PathParams params, RemoteFinanceActor actor) {
        Transactions.run(() -> {
            var shared = requireWritable(partner, params);
            var entry = duesEntryOf(shared, params);
            dues.undoOn(shared.account(), entry, params.integer("bookingId"));
            record(partner, shared, actor, FinancePartnerAction.DUES_PAYMENT_UNDONE, duesName(entry));
        });
    }

    List<FinanceStatement> openStatements(ServingPartner partner, PathParams params) {
        return statementService.open(readable(requireWhole(requireShared(partner, params, true))));
    }

    FinanceStatementService.FinanceCsvFormat statementFormat(ServingPartner partner, PathParams params) {
        return statementService.format(readable(requireWhole(requireShared(partner, params, true))));
    }

    FinanceStatementView readStatement(ServingPartner partner, PathParams params, RemoteStatementUpload request) {
        return Transactions.call(() -> {
            var shared = requireWhole(requireWritable(partner, params));
            var view = statementService.uploadAs(
                    FinanceStatementService.StatementKeeper.partner(readable(shared)),
                    decoded(request.data()),
                    Objects.requireNonNullElse(request.fileName(), ""),
                    request.preset(),
                    request.mapping(),
                    request.detect());
            record(
                    partner,
                    shared,
                    request.actor(),
                    FinancePartnerAction.STATEMENT_READ,
                    statementName(view.statement()));
            return view;
        });
    }

    FinanceStatementView statement(ServingPartner partner, PathParams params) {
        var shared = requireWhole(requireShared(partner, params, true));
        return statementService.viewAs(
                FinanceStatementService.StatementKeeper.partner(readable(shared)), statementOn(shared, params));
    }

    FinanceStatementView confirmStatement(
            ServingPartner partner, PathParams params, RemoteStatementConfirmation request) {
        return Transactions.call(() -> {
            var shared = requireWhole(requireWritable(partner, params));
            var statement = statementOn(shared, params);
            var view = statementService.confirmAs(
                    FinanceStatementService.StatementKeeper.partner(readable(shared)),
                    statement,
                    Objects.requireNonNullElse(request.decisions(), List.of()));
            record(
                    partner,
                    shared,
                    request.actor(),
                    FinancePartnerAction.STATEMENT_CONFIRMED,
                    statementName(statement));
            return view;
        });
    }

    void discardStatement(ServingPartner partner, PathParams params, RemoteFinanceActor actor) {
        Transactions.run(() -> {
            var shared = requireWhole(requireWritable(partner, params));
            var statement = statementOn(shared, params);
            statementService.discard(statement);
            record(partner, shared, actor, FinancePartnerAction.STATEMENT_DISCARDED, statementName(statement));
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
                ? reports.archiveFor(sharedIds(partner), bookkept, reader, year, by)
                : reports.reportFor(sharedIds(partner), bookkept, reader, year, by);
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

    private static String duesName(FinanceDuesEntry entry) {
        return entry.planName() + ", " + entry.memberName();
    }

    private static String statementName(FinanceStatement statement) {
        return statement.fileName();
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
        return reach(partner).accounts();
    }

    /**
     * What a partner reaches at this station: the accounts shared whole and the funds shared on their own, read in
     * one go.
     */
    private SharedReach reach(ServingPartner partner) {
        var accounts = new HashSet<Integer>();
        var funds = new HashSet<Integer>();
        for (var shared : shares.sharedWith(partner.partnerId())) {
            Integer fundId = shared.fundId();
            if (fundId == null) accounts.add(shared.account().id());
            else funds.add(fundId);
        }
        return new SharedReach(Set.copyOf(accounts), Set.copyOf(funds));
    }

    private record SharedReach(Set<Integer> accounts, Set<Integer> funds) {}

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
        var view =
                invoices.requireOn(partner.servingStationId(), shared.account().id(), invoiceId, receipts);
        if (!inFund(shared, view.invoice().fundId())) throw FinanceRefusal.INVOICE_NOT_HERE.raise();
        return view;
    }

    private FinanceBudgetService.BudgetReader budgetReader(ServingPartner partner) {
        var reach = reach(partner);
        return FinanceBudgetService.BudgetReader.partner(
                partner.servingStationId(),
                new HashSet<>(shares.givenBudgets(partner.partnerId())),
                reach.accounts(),
                reach.funds());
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

    private static FinanceInvoiceService.InvoiceKeeper keeper(ServingPartner partner, SharedAccount shared) {
        var fund = shared.fund();
        if (fund == null) {
            return new FinanceInvoiceService.InvoiceKeeper(
                    partner.servingStationId(), List.of(readable(shared)), false, null);
        }
        var access = accessOf(shared);
        return new FinanceInvoiceService.InvoiceKeeper(
                partner.servingStationId(),
                List.of(),
                false,
                null,
                List.of(new ReadableFund(shared.account(), fund, access)));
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
        byte[] data;
        try {
            data = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            throw FinanceRefusal.PARTNER_FILE_UNREADABLE.raise();
        }
        if (data.length > MAX_FILE_BYTES) throw FinanceRefusal.PARTNER_FILE_TOO_LARGE.raise();
        return data;
    }

    private static BookingDraft draftOf(RemoteBookingRequest request) {
        return new BookingDraft(
                request.bookedOn(),
                request.amountCents(),
                request.categoryId(),
                request.counterpartyId(),
                request.memberId(),
                request.counterpartyName(),
                request.purpose());
    }

    private static BudgetDraft budgetDraftOf(RemoteBudgetRequest request) {
        return new BudgetDraft(
                request.categoryId(),
                request.accountId(),
                request.parentId(),
                request.name(),
                request.year(),
                request.spendingCents(),
                request.incomeCents(),
                null);
    }

    private void record(
            ServingPartner partner,
            SharedAccount shared,
            RemoteFinanceActor actor,
            FinancePartnerAction action,
            String subject) {
        shares.record(
                partner.servingStationId(),
                shared.account().id(),
                partner.askingStationUid(),
                FederationDisplayNames.partnerName(stations, partner.row(), ""),
                actorName(actor),
                action,
                subject);
    }

    private void recordBudget(
            ServingPartner partner, RemoteFinanceActor actor, FinancePartnerAction action, FinanceBudget budget) {
        shares.record(
                partner.servingStationId(),
                null,
                partner.askingStationUid(),
                FederationDisplayNames.partnerName(stations, partner.row(), ""),
                actorName(actor),
                action,
                budget.name().isBlank() ? "#" + budget.id() : budget.name());
    }

    private static String actorName(@Nullable RemoteFinanceActor actor) {
        return actor == null
                ? ""
                : Objects.requireNonNullElse(actor.displayName(), "").strip();
    }

    private static String bookingName(FinanceBooking booking) {
        return booking.year() + "-" + booking.number() + " " + booking.purpose();
    }

    private static String invoiceName(InvoiceView view) {
        var invoice = view.invoice();
        return invoice.invoiceNumber().isBlank() ? view.title() : invoice.invoiceNumber();
    }

    /** A given budget's name for the partner: its category, its own name, and the financial year it is for. */
    private static String budgetName(@Nullable String category, FinanceBudget budget, int startMonth) {
        String name = Objects.requireNonNullElse(category, "");
        String named = budget.name().isBlank() ? name : name + ", " + budget.name();
        return named + " (" + FinanceInvoicePaymentService.yearLabel(startMonth, budget.year()) + ")";
    }
}
