/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.federation.contract.FederationRequest;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.PartnerCalls;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountOpening;
import dev.chojo.ember.feature.finance.entity.AccountSummary;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.BookingLine;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetSide;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.FederatedFinanceAccount;
import dev.chojo.ember.feature.finance.entity.FederatedFinanceBudgets;
import dev.chojo.ember.feature.finance.entity.FederatedOverviewAccount;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceOverview;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.MemberBankDetails;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteBookingRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteBudgetRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteCancelRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceAccount;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceActor;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceFile;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceSettings;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteInvoiceRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteInvoiceUpload;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteOpeningRequest;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemotePaymentRequest;
import dev.chojo.ember.feature.members.entity.MemberCompletion;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import io.javalin.http.UploadedFile;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The finances partner stations share with this station, read and kept from here.
 *
 * <p>Every request is made for one member, who has to reach the account at this station: read it to read it, keep
 * its books to write to it, the books being kept only on an account the keeping station shares as manager. The
 * keeping station then holds the request to its share again and records whoever of this station writes, by the
 * name this station gives. Nothing is kept here but what the requests answer; a partner that does not answer is
 * reported as such. Files travel up to the limit the partner stations agree on.
 *
 * <p>The budgets of a partner station show to the members who reach the account they are on, and the budgets it
 * gives to this station to the members who own them, each with everything below it. Their owners split them into
 * parts, change and remove the parts, as owners do at the keeping station.
 */
@Singleton
public class FederatedFinanceService {
    private final FinancePartnerService partners;
    private final FederationTransport transport;

    @Inject
    public FederatedFinanceService(FinancePartnerService partners, FederationTransport transport) {
        this.partners = partners;
        this.transport = transport;
    }

    /**
     * A file read from a partner station.
     *
     * @param data the bytes
     */
    public record PartnerFile(String fileName, String mimeType, byte[] data) {}

    /**
     * The shared accounts a member reaches, as their stations name them now. A partner that does not answer is
     * left out until it does.
     *
     * @param session the member
     * @return the accounts, by station and name
     */
    public List<FederatedFinanceAccount> accounts(StationSession session) {
        var byPartner = new LinkedHashMap<Integer, List<FinancePartnerService.Reached>>();
        partners.reached(session).forEach(reached -> byPartner
                .computeIfAbsent(reached.partner().id(), id -> new ArrayList<>())
                .add(reached));
        var accounts = new ArrayList<FederatedFinanceAccount>();
        for (var reachedOfPartner : byPartner.values()) {
            var partner = reachedOfPartner.getFirst().partner();
            List<RemoteFinanceAccount> listed;
            try {
                listed = listed(partner);
            } catch (RuntimeException e) {
                continue;
            }
            for (var reached : reachedOfPartner) {
                listed.stream()
                        .filter(remote -> remote.uid().equals(reached.account().remoteUid()))
                        .findFirst()
                        .ifPresent(remote -> accounts.add(federatedOf(partner, remote, reached.access())));
            }
        }
        return accounts;
    }

    /**
     * One shared account a member reaches, as its station names it now.
     *
     * @param session    the member
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @return the account
     */
    public FederatedFinanceAccount account(StationSession session, UUID stationUid, UUID accountUid) {
        var reached = partners.require(session, stationUid, accountUid);
        return federatedOf(reached.partner(), remoteOf(reached), reached.access());
    }

    /**
     * How the station keeping a shared account keeps its finances, its categories included.
     *
     * @param session    the member, who reaches an account of the station
     * @param stationUid the station
     * @param accountUid an account of it the member reaches
     * @return the settings
     */
    public RemoteFinanceSettings settings(StationSession session, UUID stationUid, UUID accountUid) {
        var reached = partners.require(session, stationUid, accountUid);
        return call(() ->
                transport.get(reached.partner(), RemoteFinanceRoutes.GET_SETTINGS.at(), RemoteFinanceSettings.class));
    }

    /**
     * What a shared account held and moved in one financial year.
     *
     * @param session    the member, who reads the account
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param year       the financial year, the current one when null
     * @return the summary
     */
    public AccountSummary summary(StationSession session, UUID stationUid, UUID accountUid, @Nullable Integer year) {
        var reached = partners.require(session, stationUid, accountUid);
        return call(() -> transport.get(
                reached.partner(),
                withYear(RemoteFinanceRoutes.GET_SUMMARY.at(accountUid), year),
                AccountSummary.class));
    }

    /**
     * The bookings of a shared account in one financial year.
     *
     * @param session    the member, who reads the account
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param year       the financial year, the current one when null
     * @return the bookings
     */
    public List<BookingLine> bookings(
            StationSession session, UUID stationUid, UUID accountUid, @Nullable Integer year) {
        var reached = partners.require(session, stationUid, accountUid);
        return call(() -> transport.getList(
                reached.partner(), withYear(RemoteFinanceRoutes.GET_BOOKINGS.at(accountUid), year), BookingLine.class));
    }

    /**
     * The invoices on a shared account.
     *
     * @param session    the member, who reads the account
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @return the invoices
     */
    public List<InvoiceView> invoices(StationSession session, UUID stationUid, UUID accountUid) {
        var reached = partners.require(session, stationUid, accountUid);
        var request = withBooks(RemoteFinanceRoutes.GET_INVOICES.at(accountUid), reached);
        return call(() -> transport.getList(reached.partner(), request, InvoiceView.class));
    }

    /**
     * One invoice on a shared account.
     *
     * @param session    the member, who reads the account
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param invoiceId  the invoice at the keeping station
     * @return the invoice
     */
    public InvoiceView invoice(StationSession session, UUID stationUid, UUID accountUid, int invoiceId) {
        var reached = partners.require(session, stationUid, accountUid);
        var request = withBooks(RemoteFinanceRoutes.GET_INVOICE.at(accountUid, invoiceId), reached);
        return call(() -> transport.get(reached.partner(), request, InvoiceView.class));
    }

    /**
     * The file of an invoice on a shared account: the stamped copy of a paid one unless the original is asked for.
     *
     * @param session    the member, who reads the account
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param invoiceId  the invoice at the keeping station
     * @param original   whether the original is asked for
     * @return the file
     */
    public PartnerFile invoiceFile(
            StationSession session, UUID stationUid, UUID accountUid, int invoiceId, boolean original) {
        var reached = partners.require(session, stationUid, accountUid);
        var request = withBooks(
                RemoteFinanceRoutes.GET_INVOICE_FILE.at(accountUid, invoiceId).query("original", original), reached);
        return decoded(call(() -> transport.get(reached.partner(), request, RemoteFinanceFile.class)));
    }

    /**
     * Books money on a shared account.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param draft      the booking entered
     * @return the stored booking
     */
    public FinanceBooking book(StationSession session, UUID stationUid, UUID accountUid, BookingDraft draft) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return call(() -> transport.send(
                reached.partner(),
                RemoteFinanceRoutes.CREATE_BOOKING.at(accountUid),
                bookingRequest(session, draft),
                FinanceBooking.class));
    }

    /**
     * Changes a booking on a shared account.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param bookingId  the booking at the keeping station
     * @param draft      the booking entered
     * @return the stored booking
     */
    public FinanceBooking rebook(
            StationSession session, UUID stationUid, UUID accountUid, int bookingId, BookingDraft draft) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return call(() -> transport.send(
                reached.partner(),
                RemoteFinanceRoutes.UPDATE_BOOKING.at(accountUid, bookingId),
                bookingRequest(session, draft),
                FinanceBooking.class));
    }

    /**
     * Removes a booking of its own from a shared account.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param bookingId  the booking at the keeping station
     */
    public void unbook(StationSession session, UUID stationUid, UUID accountUid, int bookingId) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        deliver(reached, RemoteFinanceRoutes.DELETE_BOOKING.at(accountUid, bookingId), actorOf(session));
    }

    /**
     * Sets the day a shared account's books start and what it held then.
     *
     * @param session      the member, who keeps the account's books
     * @param stationUid   the station keeping it
     * @param accountUid   the account
     * @param openingOn    the day, or null for none
     * @param balanceCents what the account held then
     * @return where the books start now
     */
    public AccountOpening opening(
            StationSession session,
            UUID stationUid,
            UUID accountUid,
            @Nullable LocalDate openingOn,
            long balanceCents) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return call(() -> transport.send(
                reached.partner(),
                RemoteFinanceRoutes.SET_OPENING.at(accountUid),
                new RemoteOpeningRequest(actorOf(session), openingOn, balanceCents),
                AccountOpening.class));
    }

    /**
     * Puts a file in as an invoice on a shared account.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param file       the uploaded file, or null where the request carried none
     * @param title      what to call it, or null
     * @param direction  which way its money goes
     * @return the invoice
     */
    public InvoiceView upload(
            StationSession session,
            UUID stationUid,
            UUID accountUid,
            @Nullable UploadedFile file,
            @Nullable String title,
            InvoiceDirection direction) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        if (file == null) throw FinanceRefusal.PARTNER_FILE_UNREADABLE.raise();
        if (file.size() > FinanceFederationServer.MAX_FILE_BYTES) throw FinanceRefusal.PARTNER_FILE_TOO_LARGE.raise();
        byte[] data;
        try (InputStream content = file.content()) {
            data = content.readNBytes(FinanceFederationServer.MAX_FILE_BYTES + 1);
        } catch (IOException e) {
            throw FinanceRefusal.PARTNER_FILE_UNREADABLE.raise();
        }
        if (data.length > FinanceFederationServer.MAX_FILE_BYTES) throw FinanceRefusal.PARTNER_FILE_TOO_LARGE.raise();
        var body = new RemoteInvoiceUpload(
                actorOf(session),
                Objects.requireNonNullElse(file.filename(), "rechnung"),
                file.contentType(),
                Base64.getEncoder().encodeToString(data),
                title,
                direction);
        return call(() -> transport.send(
                reached.partner(), RemoteFinanceRoutes.UPLOAD_INVOICE.at(accountUid), body, InvoiceView.class));
    }

    /**
     * Changes what is known about an invoice on a shared account; its account stays.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param invoiceId  the invoice at the keeping station
     * @param draft      what was entered
     * @return the invoice
     */
    public InvoiceView changeInvoice(
            StationSession session, UUID stationUid, UUID accountUid, int invoiceId, InvoiceDraft draft) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        var body = new RemoteInvoiceRequest(
                actorOf(session),
                draft.direction(),
                draft.categoryId(),
                draft.counterpartyId(),
                draft.memberId(),
                draft.counterpartyName(),
                draft.invoiceNumber(),
                draft.invoiceDate(),
                draft.dueDate(),
                draft.amountCents(),
                draft.vatRatePermille(),
                draft.vatCents(),
                draft.note());
        return call(() -> transport.send(
                reached.partner(),
                RemoteFinanceRoutes.UPDATE_INVOICE.at(accountUid, invoiceId),
                body,
                InvoiceView.class));
    }

    /**
     * Takes a checked invoice on a shared account out of the inbox.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param invoiceId  the invoice at the keeping station
     * @return the invoice
     */
    public InvoiceView approve(StationSession session, UUID stationUid, UUID accountUid, int invoiceId) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return call(() -> transport.send(
                reached.partner(),
                RemoteFinanceRoutes.APPROVE_INVOICE.at(accountUid, invoiceId),
                actorOf(session),
                InvoiceView.class));
    }

    /**
     * Cancels an open invoice on a shared account, or takes a cancelled one back.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param invoiceId  the invoice at the keeping station
     * @param cancelled  whether it is cancelled from now on
     * @return the invoice
     */
    public InvoiceView cancel(
            StationSession session, UUID stationUid, UUID accountUid, int invoiceId, boolean cancelled) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return call(() -> transport.send(
                reached.partner(),
                RemoteFinanceRoutes.CANCEL_INVOICE.at(accountUid, invoiceId),
                new RemoteCancelRequest(actorOf(session), cancelled),
                InvoiceView.class));
    }

    /**
     * Removes an invoice on a shared account.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param invoiceId  the invoice at the keeping station
     */
    public void removeInvoice(StationSession session, UUID stationUid, UUID accountUid, int invoiceId) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        deliver(reached, RemoteFinanceRoutes.DELETE_INVOICE.at(accountUid, invoiceId), actorOf(session));
    }

    /**
     * Pays an open invoice on a shared account.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param invoiceId  the invoice at the keeping station
     * @param paidOn     the day the money moved
     * @param purpose    what the statement shows, or null
     * @return the booking that paid it
     */
    public FinanceBooking pay(
            StationSession session,
            UUID stationUid,
            UUID accountUid,
            int invoiceId,
            @Nullable LocalDate paidOn,
            @Nullable String purpose) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return call(() -> transport.send(
                reached.partner(),
                RemoteFinanceRoutes.PAY_INVOICE.at(accountUid, invoiceId),
                new RemotePaymentRequest(actorOf(session), paidOn, purpose),
                FinanceBooking.class));
    }

    /**
     * Undoes the payment of an invoice on a shared account.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @param invoiceId  the invoice at the keeping station
     */
    public void undoPayment(StationSession session, UUID stationUid, UUID accountUid, int invoiceId) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        deliver(reached, RemoteFinanceRoutes.UNDO_PAYMENT.at(accountUid, invoiceId), actorOf(session));
    }

    /**
     * The address book of the station keeping a shared account, for its bookkeepers here.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @return the entries
     */
    public List<Counterparty> counterparties(StationSession session, UUID stationUid, UUID accountUid) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return call(() -> transport.getList(
                reached.partner(), RemoteFinanceRoutes.GET_COUNTERPARTIES.at(accountUid), Counterparty.class));
    }

    /**
     * The members of the station keeping a shared account by name, for its bookkeepers here to book with.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @return the members
     */
    public List<MemberCompletion> members(StationSession session, UUID stationUid, UUID accountUid) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return call(() -> transport.getList(
                reached.partner(), RemoteFinanceRoutes.GET_MEMBERS.at(accountUid), MemberCompletion.class));
    }

    /**
     * The bank details of the members of the station keeping a shared account, for its bookkeepers here.
     *
     * @param session    the member, who keeps the account's books
     * @param stationUid the station keeping it
     * @param accountUid the account
     * @return the bank details
     */
    public List<MemberBankDetails> memberBanks(StationSession session, UUID stationUid, UUID accountUid) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        return call(() -> transport.getList(
                reached.partner(), RemoteFinanceRoutes.GET_MEMBER_BANKS.at(accountUid), MemberBankDetails.class));
    }

    /**
     * A payment code for an address book entry or a member of the station keeping a shared account.
     *
     * @param session        the member, who keeps the account's books
     * @param stationUid     the station keeping it
     * @param accountUid     the account
     * @param counterpartyId the address book entry, or null
     * @param memberId       the member, or null
     * @param amountCents    the amount to fill in, or null
     * @param text           the purpose to fill in, or null
     * @return the code as a picture
     */
    public PartnerFile paymentCode(
            StationSession session,
            UUID stationUid,
            UUID accountUid,
            @Nullable Integer counterpartyId,
            @Nullable Integer memberId,
            @Nullable Long amountCents,
            @Nullable String text) {
        var reached = partners.requireBookkeeper(session, stationUid, accountUid);
        var request = RemoteFinanceRoutes.GET_PAYMENT_CODE.at(accountUid);
        if (counterpartyId != null) request = request.query("counterpartyId", counterpartyId);
        if (memberId != null) request = request.query("memberId", memberId);
        if (amountCents != null) request = request.query("amountCents", amountCents);
        if (text != null) request = request.query("text", text);
        var finalRequest = request;
        return decoded(call(() -> transport.get(reached.partner(), finalRequest, RemoteFinanceFile.class)));
    }

    /**
     * The budgets of every partner station a member sees: those on the shared accounts the member reaches and
     * those given to this station that the member owns, each with everything below it. A partner that does not
     * answer is left out until it does.
     *
     * @param session the member
     * @return the budgets per partner station
     */
    public List<FederatedFinanceBudgets> budgets(StationSession session) {
        var result = new ArrayList<FederatedFinanceBudgets>();
        for (var partner : partners.sharingPartners(session.stationId())) {
            var owned = new HashSet<>(
                    partners.ownedBudgets(partner, session.member().id()));
            var reached = partners.reached(session).stream()
                    .filter(each -> each.partner().id() == partner.id())
                    .toList();
            if (owned.isEmpty() && reached.isEmpty()) continue;
            try {
                result.add(budgetsOf(partner, reached, owned));
            } catch (RuntimeException e) {
                continue;
            }
        }
        return result;
    }

    /**
     * Sets a part aside below a budget a partner station gives to this station, by one of its owners here.
     *
     * @param session    the member, who owns the budget or one above the part's parent
     * @param stationUid the station keeping the budget
     * @param draft      the part entered; its owners are left empty
     * @return the stored part
     */
    public FinanceBudget createPart(StationSession session, UUID stationUid, BudgetDraft draft) {
        var partner = partners.requireSharingPartner(session.stationId(), stationUid);
        Integer parentId = draft.parentId();
        if (parentId == null) throw FinanceRefusal.BUDGET_NOT_YOURS.raise();
        requireOwnsAtOrAbove(session, partner, parentId);
        return call(() -> transport.send(
                partner, RemoteFinanceRoutes.CREATE_BUDGET.at(), budgetRequest(session, draft), FinanceBudget.class));
    }

    /**
     * Changes a part below a budget a partner station gives to this station, by one of its owners here.
     *
     * @param session    the member, who owns a budget above the part
     * @param stationUid the station keeping the budget
     * @param budgetId   the part at the keeping station
     * @param draft      the values entered
     * @return the stored part
     */
    public FinanceBudget changePart(StationSession session, UUID stationUid, int budgetId, BudgetDraft draft) {
        var partner = partners.requireSharingPartner(session.stationId(), stationUid);
        requireOwnsAbove(session, partner, budgetId);
        return call(() -> transport.send(
                partner,
                RemoteFinanceRoutes.UPDATE_BUDGET.at(budgetId),
                budgetRequest(session, draft),
                FinanceBudget.class));
    }

    /**
     * Removes a part below a budget a partner station gives to this station, by one of its owners here.
     *
     * @param session    the member, who owns a budget above the part
     * @param stationUid the station keeping the budget
     * @param budgetId   the part at the keeping station
     */
    public void removePart(StationSession session, UUID stationUid, int budgetId) {
        var partner = partners.requireSharingPartner(session.stationId(), stationUid);
        requireOwnsAbove(session, partner, budgetId);
        PartnerCalls.deliveredOr(
                () -> transport.deliver(partner, RemoteFinanceRoutes.DELETE_BUDGET.at(budgetId), actorOf(session)),
                FinanceRefusal.PARTNER_DID_NOT_ANSWER);
    }

    /**
     * The shared accounts a member reaches at a glance: what each holds today and moved this financial year. A
     * partner that does not answer is left out until it does.
     *
     * @param session the member
     * @return the accounts
     */
    public List<FederatedOverviewAccount> overview(StationSession session) {
        var accounts = new ArrayList<FederatedOverviewAccount>();
        for (var account : accounts(session)) {
            try {
                var summary = summary(session, account.stationUid(), account.accountUid(), null);
                var readable = account.readable();
                accounts.add(new FederatedOverviewAccount(
                        account.stationUid(),
                        account.stationName(),
                        account.accountUid(),
                        new FinanceOverview.FinanceOverviewAccount(
                                readable.account().id(),
                                readable.account().name(),
                                readable.account().kind(),
                                readable.account().archived(),
                                readable.access(),
                                summary.balanceCents(),
                                summary.incomeCents(),
                                summary.expenseCents())));
            } catch (RuntimeException e) {
                continue;
            }
        }
        return accounts;
    }

    private FederatedFinanceBudgets budgetsOf(
            FederationPartner partner, List<FinancePartnerService.Reached> reached, Set<Integer> owned) {
        var listed = listed(partner);
        var reachedIds = new HashSet<Integer>();
        for (var each : reached) {
            listed.stream()
                    .filter(remote -> remote.uid().equals(each.account().remoteUid()))
                    .forEach(remote -> reachedIds.add(remote.id()));
        }
        var views = call(() -> transport.getList(partner, RemoteFinanceRoutes.GET_BUDGETS.at(), BudgetView.class));
        var settings =
                call(() -> transport.get(partner, RemoteFinanceRoutes.GET_SETTINGS.at(), RemoteFinanceSettings.class));
        var byId = new HashMap<Integer, FinanceBudget>();
        views.forEach(view -> byId.put(view.budget().id(), view.budget()));
        var shown = new ArrayList<BudgetView>();
        for (var view : views) {
            var line = lineOf(view.budget(), byId);
            boolean onReached = line.stream()
                    .anyMatch(budget -> budget.accountId() != null && reachedIds.contains(budget.accountId()));
            boolean ownsAtOrAbove = line.stream().anyMatch(budget -> owned.contains(budget.id()));
            if (!onReached && !ownsAtOrAbove) continue;
            boolean ownsAbove = line.stream().skip(1).anyMatch(budget -> owned.contains(budget.id()));
            Integer accountId = view.budget().accountId();
            boolean showsUse = accountId == null ? !reachedIds.isEmpty() : reachedIds.contains(accountId);
            shown.add(new BudgetView(
                    view.budget(),
                    view.accountName(),
                    view.year(),
                    showsUse ? view.spending() : withoutUse(view.spending()),
                    showsUse ? view.income() : withoutUse(view.income()),
                    RestrictionAudience.empty(),
                    ownsAbove,
                    ownsAtOrAbove));
        }
        return new FederatedFinanceBudgets(
                partner.partnerStationId(), partners.nameOf(partner), shown, settings.categories());
    }

    private static BudgetSide withoutUse(BudgetSide side) {
        return new BudgetSide(side.plannedCents(), side.reservedCents(), side.freeCents(), null, null);
    }

    private void requireOwnsAtOrAbove(StationSession session, FederationPartner partner, int budgetId) {
        var owned =
                new HashSet<>(partners.ownedBudgets(partner, session.member().id()));
        var line = lineOf(budgetId, partner);
        if (line.stream().noneMatch(budget -> owned.contains(budget.id()))) {
            throw FinanceRefusal.BUDGET_NOT_YOURS.raise();
        }
    }

    private void requireOwnsAbove(StationSession session, FederationPartner partner, int budgetId) {
        var owned =
                new HashSet<>(partners.ownedBudgets(partner, session.member().id()));
        var line = lineOf(budgetId, partner);
        if (line.stream().skip(1).noneMatch(budget -> owned.contains(budget.id()))) {
            throw FinanceRefusal.BUDGET_NOT_YOURS.raise();
        }
    }

    private List<FinanceBudget> lineOf(int budgetId, FederationPartner partner) {
        var views = call(() -> transport.getList(partner, RemoteFinanceRoutes.GET_BUDGETS.at(), BudgetView.class));
        var byId = new HashMap<Integer, FinanceBudget>();
        views.forEach(view -> byId.put(view.budget().id(), view.budget()));
        var budget = byId.get(budgetId);
        if (budget == null) throw FinanceRefusal.BUDGET_NOT_HERE.raise();
        return lineOf(budget, byId);
    }

    /** The budget and every budget above it the reader sees, the budget itself first. */
    private static List<FinanceBudget> lineOf(FinanceBudget budget, Map<Integer, FinanceBudget> byId) {
        var line = new ArrayList<FinanceBudget>();
        @Nullable FinanceBudget current = budget;
        while (current != null && line.size() <= byId.size()) {
            line.add(current);
            Integer parentId = current.parentId();
            current = parentId == null ? null : byId.get(parentId);
        }
        return line;
    }

    private List<RemoteFinanceAccount> listed(FederationPartner partner) {
        return call(
                () -> transport.getList(partner, RemoteFinanceRoutes.LIST_ACCOUNTS.at(), RemoteFinanceAccount.class));
    }

    private RemoteFinanceAccount remoteOf(FinancePartnerService.Reached reached) {
        return listed(reached.partner()).stream()
                .filter(remote -> remote.uid().equals(reached.account().remoteUid()))
                .findFirst()
                .orElseThrow(FinanceRefusal.SHARED_ACCOUNT_NOT_HERE::raise);
    }

    private FederatedFinanceAccount federatedOf(
            FederationPartner partner, RemoteFinanceAccount remote, AccountAccess access) {
        var account = new FinanceAccount(
                remote.id(),
                0,
                0,
                remote.name(),
                remote.kind(),
                remote.iban(),
                remote.bic(),
                remote.bankName(),
                remote.archived(),
                false,
                Instant.EPOCH);
        var effective = access.books() && remote.level().books() ? AccountAccess.BOOKKEEPER : AccountAccess.VIEWER;
        return new FederatedFinanceAccount(
                partner.partnerStationId(),
                partners.nameOf(partner),
                remote.uid(),
                new ReadableAccount(account, effective, remote.fundId()),
                remote.level());
    }

    /**
     * Asks for the receipts of reimbursements as well where the member keeps the account's books, who handles
     * them like a bookkeeper of the keeping station; a reader of the account never sees them.
     */
    static FederationRequest withBooks(FederationRequest request, FinancePartnerService.Reached reached) {
        return reached.access().books() ? request.query("books", true) : request;
    }

    static FederationRequest withYear(FederationRequest request, @Nullable Integer year) {
        return year == null ? request : request.query("year", year);
    }

    static RemoteFinanceActor actorOf(StationSession session) {
        return new RemoteFinanceActor(
                session.member().uid(), NameParts.of(session.user().account()).called());
    }

    private static RemoteBookingRequest bookingRequest(StationSession session, BookingDraft draft) {
        return new RemoteBookingRequest(
                actorOf(session),
                draft.bookedOn(),
                draft.amountCents(),
                draft.categoryId(),
                draft.counterpartyId(),
                draft.memberId(),
                draft.counterpartyName(),
                draft.purpose());
    }

    private static RemoteBudgetRequest budgetRequest(StationSession session, BudgetDraft draft) {
        return new RemoteBudgetRequest(
                actorOf(session),
                draft.categoryId(),
                draft.accountId(),
                draft.parentId(),
                draft.name(),
                draft.year(),
                draft.spendingCents(),
                draft.incomeCents());
    }

    private void deliver(FinancePartnerService.Reached reached, FederationRequest request, Object body) {
        PartnerCalls.deliveredOr(
                () -> transport.deliver(reached.partner(), request, body), FinanceRefusal.PARTNER_DID_NOT_ANSWER);
    }

    static PartnerFile decoded(RemoteFinanceFile file) {
        try {
            return new PartnerFile(
                    file.fileName(), file.mimeType(), Base64.getDecoder().decode(file.data()));
        } catch (IllegalArgumentException e) {
            throw FinanceRefusal.PARTNER_FILE_UNREADABLE.raise();
        }
    }

    static <T> T call(Supplier<T> call) {
        return PartnerCalls.answeredOr(call, FinanceRefusal.PARTNER_DID_NOT_ANSWER);
    }
}
