/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.Routes;
import dev.chojo.ember.feature.federation.contract.FederationContractBinder;
import dev.chojo.ember.feature.federation.contract.FederationEndpoint;
import dev.chojo.ember.feature.federation.contract.FederationSurface;
import dev.chojo.ember.feature.federation.transport.FederationEndpoints;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.AccountOpening;
import dev.chojo.ember.feature.finance.entity.AccountSummary;
import dev.chojo.ember.feature.finance.entity.BookingLine;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPayment;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.entity.FinanceStatement;
import dev.chojo.ember.feature.finance.entity.FinanceStatementDecision;
import dev.chojo.ember.feature.finance.entity.FinanceStatementView;
import dev.chojo.ember.feature.finance.entity.FinanceYearState;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.MemberBankDetails;
import dev.chojo.ember.feature.finance.service.FinanceStatementService;
import dev.chojo.ember.feature.members.entity.MemberCompletion;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * The finances a station shares with its federation partners, served to them: the accounts shared with a partner,
 * read by its viewers and kept by its managers, the budgets of those accounts and those given to the partner, and
 * what keeping the books takes, the address book and the members' bank details included. Keeping the books also
 * takes the dues paid into the account and its bank statements; the year state and report are read by viewers too,
 * with the members' receipts only for the bookkeepers. Closing and reopening a year stay with the station.
 *
 * <p>The serving functions in {@code FinanceFederationServer} hold every request to the share: an account answers
 * only while it is shared with the asking partner and the pair has the finances switched on, and writing needs the
 * account shared as manager. Which of its people the partner lets in is the partner's decision; the people are
 * named in every write, and the serving station records them. The local proxy calling these endpoints is
 * {@link FederatedFinanceRoutes}.
 */
@Singleton
public class RemoteFinanceRoutes implements Routes {
    private static final String ACCOUNT = "/remote/finance/accounts/{accountUid}";
    private static final String INVOICE = ACCOUNT + "/invoices/{invoiceId}";
    private static final String DUES_ENTRY = ACCOUNT + "/dues/entries/{entryId}";
    private static final String STATEMENT = ACCOUNT + "/statements/{statementId}";
    private static final String YEAR = ACCOUNT + "/years/{year}";

    public static final FederationEndpoint LIST_ACCOUNTS = FederationEndpoint.getList(
            FederationSurface.FINANCE_SHARE, "/remote/finance/accounts", RemoteFinanceAccount.class);
    public static final FederationEndpoint GET_SETTINGS = FederationEndpoint.get(
            FederationSurface.FINANCE_SHARE, "/remote/finance/settings", RemoteFinanceSettings.class);
    public static final FederationEndpoint GET_SUMMARY =
            FederationEndpoint.get(FederationSurface.FINANCE_SHARE, ACCOUNT + "/summary", AccountSummary.class);
    public static final FederationEndpoint GET_BOOKINGS =
            FederationEndpoint.getList(FederationSurface.FINANCE_SHARE, ACCOUNT + "/bookings", BookingLine.class);
    public static final FederationEndpoint GET_INVOICES =
            FederationEndpoint.getList(FederationSurface.FINANCE_SHARE, ACCOUNT + "/invoices", InvoiceView.class);
    public static final FederationEndpoint GET_INVOICE =
            FederationEndpoint.get(FederationSurface.FINANCE_SHARE, INVOICE, InvoiceView.class);
    public static final FederationEndpoint GET_INVOICE_FILE =
            FederationEndpoint.get(FederationSurface.FINANCE_SHARE, INVOICE + "/file", RemoteFinanceFile.class);
    public static final FederationEndpoint GET_BUDGETS =
            FederationEndpoint.getList(FederationSurface.FINANCE_SHARE, "/remote/finance/budgets", BudgetView.class);
    public static final FederationEndpoint LIST_GIVEN_BUDGETS = FederationEndpoint.getList(
            FederationSurface.FINANCE_SHARE, "/remote/finance/given-budgets", RemoteGivenBudget.class);

    public static final FederationEndpoint CREATE_BOOKING = FederationEndpoint.post(
            FederationSurface.FINANCE_SHARE, ACCOUNT + "/bookings", RemoteBookingRequest.class, FinanceBooking.class);
    public static final FederationEndpoint UPDATE_BOOKING = FederationEndpoint.put(
            FederationSurface.FINANCE_SHARE,
            ACCOUNT + "/bookings/{bookingId}",
            RemoteBookingRequest.class,
            FinanceBooking.class);
    public static final FederationEndpoint DELETE_BOOKING = FederationEndpoint.delete(
            FederationSurface.FINANCE_SHARE, ACCOUNT + "/bookings/{bookingId}", RemoteFinanceActor.class, Void.class);
    public static final FederationEndpoint SET_OPENING = FederationEndpoint.put(
            FederationSurface.FINANCE_SHARE, ACCOUNT + "/opening", RemoteOpeningRequest.class, AccountOpening.class);
    public static final FederationEndpoint UPLOAD_INVOICE = FederationEndpoint.post(
            FederationSurface.FINANCE_SHARE, ACCOUNT + "/invoices", RemoteInvoiceUpload.class, InvoiceView.class);
    public static final FederationEndpoint UPDATE_INVOICE = FederationEndpoint.put(
            FederationSurface.FINANCE_SHARE, INVOICE, RemoteInvoiceRequest.class, InvoiceView.class);
    public static final FederationEndpoint APPROVE_INVOICE = FederationEndpoint.post(
            FederationSurface.FINANCE_SHARE, INVOICE + "/approve", RemoteFinanceActor.class, InvoiceView.class);
    public static final FederationEndpoint CANCEL_INVOICE = FederationEndpoint.put(
            FederationSurface.FINANCE_SHARE, INVOICE + "/cancelled", RemoteCancelRequest.class, InvoiceView.class);
    public static final FederationEndpoint DELETE_INVOICE =
            FederationEndpoint.delete(FederationSurface.FINANCE_SHARE, INVOICE, RemoteFinanceActor.class, Void.class);
    public static final FederationEndpoint PAY_INVOICE = FederationEndpoint.post(
            FederationSurface.FINANCE_SHARE, INVOICE + "/payment", RemotePaymentRequest.class, FinanceBooking.class);
    public static final FederationEndpoint UNDO_PAYMENT = FederationEndpoint.delete(
            FederationSurface.FINANCE_SHARE, INVOICE + "/payment", RemoteFinanceActor.class, Void.class);
    public static final FederationEndpoint GET_COUNTERPARTIES = FederationEndpoint.getList(
            FederationSurface.FINANCE_SHARE, ACCOUNT + "/counterparties", Counterparty.class);
    public static final FederationEndpoint GET_MEMBERS =
            FederationEndpoint.getList(FederationSurface.FINANCE_SHARE, ACCOUNT + "/members", MemberCompletion.class);
    public static final FederationEndpoint GET_MEMBER_BANKS = FederationEndpoint.getList(
            FederationSurface.FINANCE_SHARE, ACCOUNT + "/member-banks", MemberBankDetails.class);
    public static final FederationEndpoint GET_PAYMENT_CODE =
            FederationEndpoint.get(FederationSurface.FINANCE_SHARE, ACCOUNT + "/payment-code", RemoteFinanceFile.class);
    public static final FederationEndpoint CREATE_BUDGET = FederationEndpoint.post(
            FederationSurface.FINANCE_SHARE, "/remote/finance/budgets", RemoteBudgetRequest.class, FinanceBudget.class);
    public static final FederationEndpoint UPDATE_BUDGET = FederationEndpoint.put(
            FederationSurface.FINANCE_SHARE,
            "/remote/finance/budgets/{budgetId}",
            RemoteBudgetRequest.class,
            FinanceBudget.class);
    public static final FederationEndpoint DELETE_BUDGET = FederationEndpoint.delete(
            FederationSurface.FINANCE_SHARE,
            "/remote/finance/budgets/{budgetId}",
            RemoteFinanceActor.class,
            Void.class);

    public static final FederationEndpoint GET_DUES_PLANS =
            FederationEndpoint.getList(FederationSurface.FINANCE_SHARE, ACCOUNT + "/dues/plans", FinanceDuesPlan.class);
    public static final FederationEndpoint GET_DUES_ENTRIES = FederationEndpoint.getList(
            FederationSurface.FINANCE_SHARE, ACCOUNT + "/dues/plans/{planId}/entries", FinanceDuesEntry.class);
    public static final FederationEndpoint GET_DUES_PAYMENTS = FederationEndpoint.getList(
            FederationSurface.FINANCE_SHARE, DUES_ENTRY + "/payments", FinanceDuesPayment.class);
    public static final FederationEndpoint PAY_DUES = FederationEndpoint.post(
            FederationSurface.FINANCE_SHARE, DUES_ENTRY + "/payments", RemoteDuesPayment.class, FinanceBooking.class);
    public static final FederationEndpoint UNDO_DUES_PAYMENT = FederationEndpoint.delete(
            FederationSurface.FINANCE_SHARE,
            DUES_ENTRY + "/payments/{bookingId}",
            RemoteFinanceActor.class,
            Void.class);
    public static final FederationEndpoint LIST_STATEMENTS = FederationEndpoint.getList(
            FederationSurface.FINANCE_SHARE, ACCOUNT + "/statements", FinanceStatement.class);
    public static final FederationEndpoint GET_STATEMENT_FORMAT = FederationEndpoint.get(
            FederationSurface.FINANCE_SHARE,
            ACCOUNT + "/statement-format",
            FinanceStatementService.FinanceCsvFormat.class);
    public static final FederationEndpoint UPLOAD_STATEMENT = FederationEndpoint.post(
            FederationSurface.FINANCE_SHARE,
            ACCOUNT + "/statements",
            RemoteStatementUpload.class,
            FinanceStatementView.class);
    public static final FederationEndpoint GET_STATEMENT =
            FederationEndpoint.get(FederationSurface.FINANCE_SHARE, STATEMENT, FinanceStatementView.class);
    public static final FederationEndpoint CONFIRM_STATEMENT = FederationEndpoint.post(
            FederationSurface.FINANCE_SHARE,
            STATEMENT + "/confirm",
            RemoteStatementConfirmation.class,
            FinanceStatementView.class);
    public static final FederationEndpoint DISCARD_STATEMENT =
            FederationEndpoint.delete(FederationSurface.FINANCE_SHARE, STATEMENT, RemoteFinanceActor.class, Void.class);
    public static final FederationEndpoint GET_YEAR_STATE =
            FederationEndpoint.get(FederationSurface.FINANCE_SHARE, YEAR, FinanceYearState.class);
    public static final FederationEndpoint GET_YEAR_REPORT =
            FederationEndpoint.get(FederationSurface.FINANCE_SHARE, YEAR + "/report", RemoteFinanceFile.class);
    public static final FederationEndpoint GET_YEAR_ARCHIVE =
            FederationEndpoint.get(FederationSurface.FINANCE_SHARE, YEAR + "/archive", RemoteFinanceFile.class);

    public static final FederationEndpoint LIST_DOCUMENTS =
            FederationEndpoint.getList(FederationSurface.FINANCE_SHARE, ACCOUNT + "/documents", FinanceDocument.class);
    public static final FederationEndpoint GET_DOCUMENT_FILE = FederationEndpoint.get(
            FederationSurface.FINANCE_SHARE, ACCOUNT + "/documents/{documentId}/file", RemoteFinanceFile.class);

    public static final List<FederationEndpoint> CONTRACT = List.of(
            LIST_ACCOUNTS,
            GET_SETTINGS,
            GET_SUMMARY,
            GET_BOOKINGS,
            GET_INVOICES,
            GET_INVOICE,
            GET_INVOICE_FILE,
            GET_BUDGETS,
            LIST_GIVEN_BUDGETS,
            CREATE_BOOKING,
            UPDATE_BOOKING,
            DELETE_BOOKING,
            SET_OPENING,
            UPLOAD_INVOICE,
            UPDATE_INVOICE,
            APPROVE_INVOICE,
            CANCEL_INVOICE,
            DELETE_INVOICE,
            PAY_INVOICE,
            UNDO_PAYMENT,
            GET_COUNTERPARTIES,
            GET_MEMBERS,
            GET_MEMBER_BANKS,
            GET_PAYMENT_CODE,
            CREATE_BUDGET,
            UPDATE_BUDGET,
            DELETE_BUDGET,
            GET_DUES_PLANS,
            GET_DUES_ENTRIES,
            GET_DUES_PAYMENTS,
            PAY_DUES,
            UNDO_DUES_PAYMENT,
            LIST_STATEMENTS,
            GET_STATEMENT_FORMAT,
            UPLOAD_STATEMENT,
            GET_STATEMENT,
            CONFIRM_STATEMENT,
            DISCARD_STATEMENT,
            GET_YEAR_STATE,
            GET_YEAR_REPORT,
            GET_YEAR_ARCHIVE,
            LIST_DOCUMENTS,
            GET_DOCUMENT_FILE);

    private final FederationEndpoints endpoints;

    @Inject
    public RemoteFinanceRoutes(FederationEndpoints endpoints) {
        this.endpoints = endpoints;
    }

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        FederationContractBinder.register(routes, prefix, CONTRACT, endpoints, binder -> {
            for (var endpoint : CONTRACT) binder.serve(endpoint);
        });
    }

    /**
     * An account shared with the asking partner.
     *
     * @param id       the account at the serving station, which its bookings, invoices and budgets name
     * @param uid      its public identity
     * @param iban     its IBAN, or null
     * @param bic      its BIC, or null
     * @param bankName its bank, or null
     * @param level    how far it is shared
     * @param fundId   the fund at the serving station where only one fund of the account is shared, or null
     */
    public record RemoteFinanceAccount(
            int id,
            UUID uid,
            String name,
            AccountKind kind,
            @Nullable String iban,
            @Nullable String bic,
            @Nullable String bankName,
            boolean archived,
            FinanceShareLevel level,
            @Nullable Integer fundId) {}

    /**
     * How the serving station keeps its finances, as far as reading a shared account takes it.
     *
     * @param yearStartMonth the month its financial year starts in
     * @param currentYear    the financial year today falls in
     * @param currentStart   its first day
     * @param currentEnd     the first day after it
     * @param categories     its categories, parents before their children
     */
    public record RemoteFinanceSettings(
            int yearStartMonth,
            int currentYear,
            LocalDate currentStart,
            LocalDate currentEnd,
            List<FinanceCategory> categories) {}

    /**
     * A file across federation, held to the limit files travel with.
     *
     * @param fileName the name it is offered under
     * @param mimeType its type
     * @param data     its bytes in Base64
     */
    public record RemoteFinanceFile(String fileName, String mimeType, String data) {}

    /**
     * A budget given to the asking partner.
     *
     * @param id   the budget at the serving station
     * @param name its category and name
     */
    public record RemoteGivenBudget(int id, String name) {}

    /**
     * The person of the partner station a write is made by, as the partner names them.
     *
     * @param memberUid   their identity at the partner station
     * @param displayName their name
     */
    public record RemoteFinanceActor(UUID memberUid, String displayName) {}

    /** A booking as a partner's bookkeeper entered it. */
    public record RemoteBookingRequest(
            RemoteFinanceActor actor,
            @Nullable LocalDate bookedOn,
            long amountCents,
            @Nullable Integer categoryId,
            @Nullable Integer counterpartyId,
            @Nullable Integer memberId,
            @Nullable String counterpartyName,
            @Nullable String purpose) {}

    /** The day a shared account's books start and what it held then, as a partner's bookkeeper set them. */
    public record RemoteOpeningRequest(
            RemoteFinanceActor actor, @Nullable LocalDate openingOn, long balanceCents) {}

    /**
     * An invoice file a partner's bookkeeper put in, held to the limit files travel with.
     *
     * @param data its bytes in Base64
     */
    public record RemoteInvoiceUpload(
            RemoteFinanceActor actor,
            String fileName,
            @Nullable String mimeType,
            String data,
            @Nullable String title,
            @Nullable InvoiceDirection direction) {}

    /** What a partner's bookkeeper entered about an invoice; its account stays the shared one. */
    public record RemoteInvoiceRequest(
            RemoteFinanceActor actor,
            @Nullable InvoiceDirection direction,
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
            @Nullable String note) {}

    /** An invoice cancelled or taken back by a partner's bookkeeper. */
    public record RemoteCancelRequest(RemoteFinanceActor actor, boolean cancelled) {}

    /** An invoice paid by a partner's bookkeeper. */
    public record RemotePaymentRequest(
            RemoteFinanceActor actor,
            @Nullable LocalDate paidOn,
            @Nullable String purpose) {}

    /** A part of a given budget as one of its owners at the partner station entered it. */
    public record RemoteBudgetRequest(
            RemoteFinanceActor actor,
            int categoryId,
            @Nullable Integer accountId,
            @Nullable Integer parentId,
            @Nullable String name,
            @Nullable Integer year,
            long spendingCents,
            long incomeCents) {}

    /**
     * Dues paid by a partner's bookkeeper.
     *
     * @param paidOn      the day the money came in, today where left out
     * @param amountCents what came in, everything still owed where left out
     * @param purpose     what the statement shows, the plan's name where left out
     */
    public record RemoteDuesPayment(
            RemoteFinanceActor actor,
            @Nullable LocalDate paidOn,
            @Nullable Long amountCents,
            @Nullable String purpose) {}

    /**
     * A bank statement file a partner's bookkeeper reads.
     *
     * @param data    the file, base64
     * @param preset  the bank layout to read a CSV file by, or null
     * @param mapping the columns to read a CSV file by as JSON, or null
     * @param detect  whether to find the bank layout afresh instead of using the one kept
     */
    public record RemoteStatementUpload(
            RemoteFinanceActor actor,
            String fileName,
            String data,
            @Nullable String preset,
            @Nullable String mapping,
            boolean detect) {}

    /** The lines of a statement a partner's bookkeeper confirms. */
    public record RemoteStatementConfirmation(
            RemoteFinanceActor actor, @Nullable List<FinanceStatementDecision> decisions) {}
}
