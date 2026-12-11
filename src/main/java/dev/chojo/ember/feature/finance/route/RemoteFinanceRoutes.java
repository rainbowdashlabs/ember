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
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.BookingLine;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.ClaimView;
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
import dev.chojo.ember.feature.finance.entity.FinanceStatementView;
import dev.chojo.ember.feature.finance.entity.FinanceYearState;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.MemberBankDetails;
import dev.chojo.ember.feature.finance.entity.ReimbursementStep;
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
 * what keeping the books takes, the address book and the members' bank details included, and the reimbursements
 * forwarded to a shared account, with their reports and recalls. Keeping the books also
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
    private static final String PARTNER_COPY = ACCOUNT + "/partner-copies/{entryId}";
    private static final String CLAIM = ACCOUNT + "/claims/{claimId}";
    private static final String REIMBURSEMENT = "/remote/finance/reimbursements/{reimbursementId}";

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
                    FederationSurface.FINANCE_SHARE, ACCOUNT + "/bookings", BookingDraft.class, FinanceBooking.class)
            .withActor();
    public static final FederationEndpoint UPDATE_BOOKING = FederationEndpoint.put(
                    FederationSurface.FINANCE_SHARE,
                    ACCOUNT + "/bookings/{bookingId}",
                    BookingDraft.class,
                    FinanceBooking.class)
            .withActor();
    public static final FederationEndpoint DELETE_BOOKING = FederationEndpoint.delete(
                    FederationSurface.FINANCE_SHARE, ACCOUNT + "/bookings/{bookingId}", Void.class, Void.class)
            .withActor();
    public static final FederationEndpoint SET_OPENING = FederationEndpoint.put(
                    FederationSurface.FINANCE_SHARE,
                    ACCOUNT + "/opening",
                    FinanceBookingRoutes.OpeningRequest.class,
                    AccountOpening.class)
            .withActor();
    public static final FederationEndpoint UPLOAD_INVOICE = FederationEndpoint.post(
                    FederationSurface.FINANCE_SHARE,
                    ACCOUNT + "/invoices",
                    RemoteInvoiceUpload.class,
                    InvoiceView.class)
            .withActor();
    public static final FederationEndpoint UPDATE_INVOICE = FederationEndpoint.put(
                    FederationSurface.FINANCE_SHARE, INVOICE, InvoiceDraft.class, InvoiceView.class)
            .withActor();
    public static final FederationEndpoint APPROVE_INVOICE = FederationEndpoint.post(
                    FederationSurface.FINANCE_SHARE, INVOICE + "/approve", Void.class, InvoiceView.class)
            .withActor();
    public static final FederationEndpoint CANCEL_INVOICE = FederationEndpoint.put(
                    FederationSurface.FINANCE_SHARE,
                    INVOICE + "/cancelled",
                    FinanceInvoiceRoutes.InvoiceCancelRequest.class,
                    InvoiceView.class)
            .withActor();
    public static final FederationEndpoint DELETE_INVOICE = FederationEndpoint.delete(
                    FederationSurface.FINANCE_SHARE, INVOICE, Void.class, Void.class)
            .withActor();
    public static final FederationEndpoint GET_COUNTERPARTIES = FederationEndpoint.getList(
            FederationSurface.FINANCE_SHARE, ACCOUNT + "/counterparties", Counterparty.class);
    public static final FederationEndpoint GET_MEMBERS =
            FederationEndpoint.getList(FederationSurface.FINANCE_SHARE, ACCOUNT + "/members", MemberCompletion.class);
    public static final FederationEndpoint GET_FUNDS =
            FederationEndpoint.getList(FederationSurface.FINANCE_SHARE, ACCOUNT + "/funds", RemoteFund.class);
    public static final FederationEndpoint GET_MEMBER_BANKS = FederationEndpoint.getList(
            FederationSurface.FINANCE_SHARE, ACCOUNT + "/member-banks", MemberBankDetails.class);
    public static final FederationEndpoint GET_PAYMENT_CODE =
            FederationEndpoint.get(FederationSurface.FINANCE_SHARE, ACCOUNT + "/payment-code", RemoteFinanceFile.class);
    public static final FederationEndpoint GET_INVOICE_PAYMENT_CODE =
            FederationEndpoint.get(FederationSurface.FINANCE_SHARE, INVOICE + "/payment-code", RemoteFinanceFile.class);
    public static final FederationEndpoint CREATE_BUDGET = FederationEndpoint.post(
                    FederationSurface.FINANCE_SHARE, "/remote/finance/budgets", BudgetDraft.class, FinanceBudget.class)
            .withActor();
    public static final FederationEndpoint UPDATE_BUDGET = FederationEndpoint.put(
                    FederationSurface.FINANCE_SHARE,
                    "/remote/finance/budgets/{budgetId}",
                    BudgetDraft.class,
                    FinanceBudget.class)
            .withActor();
    public static final FederationEndpoint DELETE_BUDGET = FederationEndpoint.delete(
                    FederationSurface.FINANCE_SHARE, "/remote/finance/budgets/{budgetId}", Void.class, Void.class)
            .withActor();

    public static final FederationEndpoint GET_DUES_PLANS =
            FederationEndpoint.getList(FederationSurface.FINANCE_SHARE, ACCOUNT + "/dues/plans", FinanceDuesPlan.class);
    public static final FederationEndpoint GET_DUES_ENTRIES = FederationEndpoint.getList(
            FederationSurface.FINANCE_SHARE, ACCOUNT + "/dues/plans/{planId}/entries", FinanceDuesEntry.class);
    public static final FederationEndpoint GET_DUES_PAYMENTS = FederationEndpoint.getList(
            FederationSurface.FINANCE_SHARE, DUES_ENTRY + "/payments", FinanceDuesPayment.class);
    public static final FederationEndpoint LIST_CLAIMS =
            FederationEndpoint.getList(FederationSurface.FINANCE_SHARE, ACCOUNT + "/claims", ClaimView.class);
    public static final FederationEndpoint PAY_CLAIM = FederationEndpoint.post(
                    FederationSurface.FINANCE_SHARE,
                    CLAIM + "/payments",
                    FinanceClaimRoutes.ClaimPaymentRequest.class,
                    FinanceBooking.class)
            .withActor();
    public static final FederationEndpoint UNDO_CLAIM_PAYMENT = FederationEndpoint.delete(
                    FederationSurface.FINANCE_SHARE, CLAIM + "/payments/{bookingId}", Void.class, Void.class)
            .withActor();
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
                    FinanceStatementView.class)
            .withActor();
    public static final FederationEndpoint GET_STATEMENT =
            FederationEndpoint.get(FederationSurface.FINANCE_SHARE, STATEMENT, FinanceStatementView.class);
    public static final FederationEndpoint CONFIRM_STATEMENT = FederationEndpoint.post(
                    FederationSurface.FINANCE_SHARE,
                    STATEMENT + "/confirm",
                    FinanceStatementRoutes.FinanceStatementConfirmRequest.class,
                    FinanceStatementView.class)
            .withActor();
    public static final FederationEndpoint DISCARD_STATEMENT = FederationEndpoint.delete(
                    FederationSurface.FINANCE_SHARE, STATEMENT, Void.class, Void.class)
            .withActor();
    public static final FederationEndpoint UNDO_STATEMENT_LINE = FederationEndpoint.post(
                    FederationSurface.FINANCE_SHARE,
                    STATEMENT + "/lines/{lineId}/unmatch",
                    Void.class,
                    FinanceStatementView.class)
            .withActor();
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

    public static final FederationEndpoint SYNC_CLAIMS = FederationEndpoint.put(
            FederationSurface.FINANCE_SHARE,
            ACCOUNT + "/claims/plans/{planId}",
            RemoteClaimSync.class,
            RemoteClaimSyncResult.class);
    public static final FederationEndpoint PAY_PARTNER_COPY = FederationEndpoint.post(
                    FederationSurface.FINANCE_SHARE,
                    PARTNER_COPY + "/payments",
                    FinanceDuesRoutes.FinanceDuesPaymentRequest.class,
                    FinanceBooking.class)
            .withActor();
    public static final FederationEndpoint UNDO_PARTNER_COPY_PAYMENT = FederationEndpoint.delete(
                    FederationSurface.FINANCE_SHARE, PARTNER_COPY + "/payments/{bookingId}", Void.class, Void.class)
            .withActor();
    public static final FederationEndpoint REPORT_COLLECTED = FederationEndpoint.post(
            FederationSurface.FINANCE_SHARE, "/remote/finance/collected", RemoteCollectedPayment.class, Void.class);

    public static final FederationEndpoint FORWARD_REIMBURSEMENT = FederationEndpoint.post(
                    FederationSurface.FINANCE_SHARE,
                    ACCOUNT + "/reimbursements",
                    RemoteReimbursementForward.class,
                    Void.class)
            .withActor();
    public static final FederationEndpoint REPORT_REIMBURSEMENT = FederationEndpoint.post(
            FederationSurface.FINANCE_SHARE, REIMBURSEMENT + "/report", RemoteReimbursementReport.class, Void.class);
    public static final FederationEndpoint RECALL_REIMBURSEMENT =
            FederationEndpoint.post(FederationSurface.FINANCE_SHARE, REIMBURSEMENT + "/recall", Void.class, Void.class);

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
            GET_COUNTERPARTIES,
            GET_MEMBERS,
            GET_FUNDS,
            GET_MEMBER_BANKS,
            GET_PAYMENT_CODE,
            GET_INVOICE_PAYMENT_CODE,
            CREATE_BUDGET,
            UPDATE_BUDGET,
            DELETE_BUDGET,
            GET_DUES_PLANS,
            GET_DUES_ENTRIES,
            GET_DUES_PAYMENTS,
            LIST_CLAIMS,
            PAY_CLAIM,
            UNDO_CLAIM_PAYMENT,
            LIST_STATEMENTS,
            GET_STATEMENT_FORMAT,
            UPLOAD_STATEMENT,
            GET_STATEMENT,
            CONFIRM_STATEMENT,
            DISCARD_STATEMENT,
            UNDO_STATEMENT_LINE,
            GET_YEAR_STATE,
            GET_YEAR_REPORT,
            GET_YEAR_ARCHIVE,
            LIST_DOCUMENTS,
            GET_DOCUMENT_FILE,
            SYNC_CLAIMS,
            PAY_PARTNER_COPY,
            UNDO_PARTNER_COPY_PAYMENT,
            REPORT_COLLECTED,
            FORWARD_REIMBURSEMENT,
            REPORT_REIMBURSEMENT,
            RECALL_REIMBURSEMENT);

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
     * @param holderName who the money on it belongs to: the fund's holder where a fund is shared, else the account's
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
            @Nullable Integer fundId,
            String holderName) {}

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
     * A fund of a shared account, as far as choosing it takes: a booking or a reimbursement names it by its id.
     *
     * @param id       the fund at the serving station
     * @param name     what it is called
     * @param archived whether it takes no new bookings
     */
    public record RemoteFund(int id, String name, boolean archived) {}

    /**
     * A budget given to the asking partner.
     *
     * @param id   the budget at the serving station
     * @param name its category and name
     */
    public record RemoteGivenBudget(int id, String name) {}

    /**
     * An invoice file a partner's bookkeeper put in, held to the limit files travel with.
     *
     * @param data its bytes in Base64
     */
    public record RemoteInvoiceUpload(
            String fileName,
            @Nullable String mimeType,
            String data,
            @Nullable String title,
            @Nullable InvoiceDirection direction) {}

    /**
     * The open dues of one plan of a partner station collected on an account or fund shared with it, sent whole each
     * time the plan or its dues change. The keeping station then keeps exactly these as copies of the plan's claims.
     *
     * @param categoryId the category of the keeping station the payments are booked on
     * @param planName   the plan's name, for the people of the keeping station
     * @param entries    the dues still open, neither paid in full nor let go
     */
    public record RemoteClaimSync(int categoryId, String planName, List<RemoteClaimEntry> entries) {}

    /**
     * One open dues entry a partner station collects.
     *
     * @param entryId     the entry at the partner station
     * @param reference   the reference its member pays with
     * @param amountCents what the member owes
     * @param purpose     what the member writes on the transfer
     */
    public record RemoteClaimEntry(int entryId, String reference, long amountCents, String purpose) {}

    /**
     * What the keeping station made of a sync.
     *
     * @param takenEntryIds the entries whose reference already belongs to another claim on the account; the partner
     *                      draws new ones and sends the plan again
     */
    public record RemoteClaimSyncResult(List<Integer> takenEntryIds) {}

    /**
     * A payment of dues a station collects on a partner's account, or its undo, as the keeping station reports it.
     *
     * @param entryId     the dues entry at the collecting station
     * @param bookingId   the booking at the keeping station that took the money
     * @param amountCents what was paid
     * @param paidOn      the day it was booked on
     * @param undone      whether the booking was taken back
     */
    public record RemoteCollectedPayment(
            int entryId, int bookingId, long amountCents, LocalDate paidOn, boolean undone) {}

    /**
     * A bank statement file a partner's bookkeeper reads.
     *
     * @param data    the file, base64
     * @param preset  the bank layout to read a CSV file by, or null
     * @param mapping the columns to read a CSV file by as JSON, or null
     * @param detect  whether to find the bank layout afresh instead of using the one kept
     */
    public record RemoteStatementUpload(
            String fileName,
            String data,
            @Nullable String preset,
            @Nullable String mapping,
            boolean detect) {}

    /**
     * A reimbursement a member filed with the calling station, forwarded to an account or fund it is shared, with what
     * paying it takes: the member's name and bank details, the one exception to members' data staying at their
     * station, since nobody could pay them otherwise.
     *
     * @param reimbursementId the reimbursement at the calling station, which both stations name it by
     * @param description     what the money was laid out for
     * @param amountCents     the amount asked back
     * @param memberName      the member's name
     * @param iban            the member's IBAN, or null where they gave none
     * @param bic             the member's BIC, or null
     * @param fileName        the receipt's file name
     * @param mimeType        the receipt's type, or null
     * @param data            the receipt in Base64, held to the limit files travel with
     * @param fundId          the fund of the shared account it goes to, as the keeping station names it; null for the
     *                        account's first fund, and ignored where only one fund of the account is shared
     */
    public record RemoteReimbursementForward(
            int reimbursementId,
            String description,
            long amountCents,
            String memberName,
            @Nullable String iban,
            @Nullable String bic,
            String fileName,
            @Nullable String mimeType,
            String data,
            @Nullable Integer fundId) {}

    /**
     * A step a forwarded reimbursement took at the station it was forwarded to.
     *
     * @param step   approved, paid, rejected or returned
     * @param reason why it was rejected, empty otherwise
     */
    public record RemoteReimbursementReport(ReimbursementStep step, String reason) {}
}
