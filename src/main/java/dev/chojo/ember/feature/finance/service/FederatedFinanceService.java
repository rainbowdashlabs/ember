/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.federation.contract.Acting;
import dev.chojo.ember.feature.federation.contract.FederationActor;
import dev.chojo.ember.feature.federation.contract.FederationEndpoint;
import dev.chojo.ember.feature.federation.contract.FederationRequest;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.PartnerCalls;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountSummary;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetSide;
import dev.chojo.ember.feature.finance.entity.BudgetView;
import dev.chojo.ember.feature.finance.entity.FederatedFinanceAccount;
import dev.chojo.ember.feature.finance.entity.FederatedFinanceBudgets;
import dev.chojo.ember.feature.finance.entity.FederatedOverviewAccount;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBudget;
import dev.chojo.ember.feature.finance.entity.FinanceOverview;
import dev.chojo.ember.feature.finance.entity.FinanceStatementView;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceAccount;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceFile;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteFinanceSettings;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteInvoiceUpload;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteStatementUpload;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import io.javalin.http.HandlerType;
import io.javalin.http.HttpStatus;
import io.javalin.http.UploadedFile;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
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
import java.util.function.Function;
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

    private static final String ACCOUNT_CALLS = "/remote/finance/accounts/";

    private static final String YEAR = "year";

    private static final String BY = "by";

    /** What a member has to be able to do on a shared account for a call on it to be forwarded. */
    enum Reach {
        /** Read the account. */
        READ,
        /** Keep the account's books. */
        KEEP_BOOKS
    }

    /**
     * A call on a shared account that reaches the station keeping it as the member makes it.
     *
     * @param endpoint     the partner's endpoint
     * @param reach        what the member has to be able to do on the account
     * @param status       the status the answer carries here
     * @param namesTheMember whether the member's official name goes along, which the partner prints on what it answers
     *                       or records as the name of who read bank details
     * @param query          the query parameters the call takes from the member; any other is left behind
     */
    record Forwarded(
            FederationEndpoint endpoint, Reach reach, HttpStatus status, boolean namesTheMember, Set<String> query) {}

    /**
     * Every call on a shared account that is forwarded as it is. Reads that hand out receipts only for a keeper of
     * the books learn from the forwarding whether the member keeps them, and the year report learns whom to name as
     * having made it.
     */
    static final List<Forwarded> FORWARDED = List.of(
            read(RemoteFinanceRoutes.GET_SUMMARY, YEAR),
            read(RemoteFinanceRoutes.GET_BOOKINGS, YEAR),
            new Forwarded(RemoteFinanceRoutes.CREATE_BOOKING, Reach.KEEP_BOOKS, HttpStatus.CREATED, false, Set.of()),
            keep(RemoteFinanceRoutes.UPDATE_BOOKING),
            keep(RemoteFinanceRoutes.DELETE_BOOKING),
            keep(RemoteFinanceRoutes.SET_OPENING),
            read(RemoteFinanceRoutes.GET_INVOICES),
            read(RemoteFinanceRoutes.GET_INVOICE),
            read(RemoteFinanceRoutes.GET_INVOICE_FILE, "original"),
            keep(RemoteFinanceRoutes.UPDATE_INVOICE),
            keep(RemoteFinanceRoutes.APPROVE_INVOICE),
            keep(RemoteFinanceRoutes.CANCEL_INVOICE),
            keep(RemoteFinanceRoutes.DELETE_INVOICE),
            keep(RemoteFinanceRoutes.GET_COUNTERPARTIES),
            keep(RemoteFinanceRoutes.GET_MEMBERS),
            keep(RemoteFinanceRoutes.GET_FUNDS),
            keep(RemoteFinanceRoutes.GET_MEMBER_BANKS),
            keep(RemoteFinanceRoutes.GET_PAYMENT_CODE, "counterpartyId", "memberId", "amountCents", "text"),
            new Forwarded(
                    RemoteFinanceRoutes.GET_INVOICE_PAYMENT_CODE,
                    Reach.KEEP_BOOKS,
                    HttpStatus.OK,
                    true,
                    Set.of("amountCents", "text")),
            keep(RemoteFinanceRoutes.GET_DUES_PLANS),
            keep(RemoteFinanceRoutes.GET_DUES_ENTRIES),
            keep(RemoteFinanceRoutes.GET_DUES_PAYMENTS),
            read(RemoteFinanceRoutes.LIST_CLAIMS),
            keep(RemoteFinanceRoutes.PAY_CLAIM),
            keep(RemoteFinanceRoutes.UNDO_CLAIM_PAYMENT),
            keep(RemoteFinanceRoutes.LIST_STATEMENTS, "done", "limit", "offset"),
            keep(RemoteFinanceRoutes.GET_STATEMENT_FORMAT),
            keep(RemoteFinanceRoutes.GET_STATEMENT),
            keep(RemoteFinanceRoutes.CONFIRM_STATEMENT),
            keep(RemoteFinanceRoutes.DISCARD_STATEMENT),
            keep(RemoteFinanceRoutes.UNDO_STATEMENT_LINE),
            read(RemoteFinanceRoutes.GET_YEAR_STATE),
            new Forwarded(RemoteFinanceRoutes.GET_YEAR_REPORT, Reach.READ, HttpStatus.OK, true, Set.of()),
            new Forwarded(RemoteFinanceRoutes.GET_YEAR_ARCHIVE, Reach.READ, HttpStatus.OK, true, Set.of()),
            keep(RemoteFinanceRoutes.LIST_DOCUMENTS),
            keep(RemoteFinanceRoutes.GET_DOCUMENT_FILE));

    private static Forwarded read(FederationEndpoint endpoint, String... query) {
        return new Forwarded(endpoint, Reach.READ, HttpStatus.OK, false, Set.of(query));
    }

    private static Forwarded keep(FederationEndpoint endpoint, String... query) {
        return new Forwarded(endpoint, Reach.KEEP_BOOKS, HttpStatus.OK, false, Set.of(query));
    }

    /** What a forwarded call answers here. */
    public sealed interface Forwarding {
        /**
         * An answer sent on as it is.
         *
         * @param body   the answer
         * @param status its status
         */
        record Answer(Object body, HttpStatus status) implements Forwarding {}

        /**
         * A file the partner sent.
         *
         * @param file the file
         */
        record File(PartnerFile file) implements Forwarding {}

        /** A call that answers nothing. */
        record Nothing() implements Forwarding {}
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
        byte[] data = partnerBytes(file);
        var body = acting(
                session,
                new RemoteInvoiceUpload(
                        Objects.requireNonNullElse(file.filename(), "rechnung"),
                        file.contentType(),
                        Base64.getEncoder().encodeToString(data),
                        title,
                        direction));
        return call(() -> transport.send(
                reached.partner(), RemoteFinanceRoutes.UPLOAD_INVOICE.at(accountUid), body, InvoiceView.class));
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
        byte[] data = partnerBytes(file);
        var body = acting(
                session,
                new RemoteStatementUpload(
                        Objects.requireNonNullElse(file.filename(), ""),
                        Base64.getEncoder().encodeToString(data),
                        preset,
                        mapping,
                        detect));
        return call(() -> transport.send(
                reached.partner(),
                RemoteFinanceRoutes.UPLOAD_STATEMENT.at(accountUid),
                body,
                FinanceStatementView.class));
    }

    /**
     * The bytes of an uploaded file as they cross to a partner station, refused beyond the size a file may have.
     *
     * @param file the uploaded file
     * @return the bytes
     */
    private static byte[] partnerBytes(UploadedFile file) {
        if (file.size() > FinanceFederationServer.MAX_FILE_BYTES) throw FinanceRefusal.PARTNER_FILE_TOO_LARGE.raise();
        byte[] data;
        try (InputStream content = file.content()) {
            data = content.readNBytes(FinanceFederationServer.MAX_FILE_BYTES + 1);
        } catch (IOException e) {
            throw FinanceRefusal.PARTNER_FILE_UNREADABLE.raise();
        }
        if (data.length > FinanceFederationServer.MAX_FILE_BYTES) throw FinanceRefusal.PARTNER_FILE_TOO_LARGE.raise();
        return data;
    }

    /**
     * Forwards a member's call on an account a partner station shares to that station, as the member makes it: the
     * member has to reach the account as the call needs, every id in the address is a number, only the query
     * parameters the call takes go along, what the partner takes on trust about the member (whether they keep the
     * books, the name a year report prints) is set here, and a write carries who acts.
     *
     * @param session    the member
     * @param stationUid the station keeping the account, sharing its finances with the member's station
     * @param accountUid the account
     * @param method     the method of the call
     * @param call       the address of the call below the account
     * @param query      the query of the call
     * @param body       reads the body of the call as a type
     * @return what the partner answered
     */
    public Forwarding forward(
            StationSession session,
            UUID stationUid,
            UUID accountUid,
            HandlerType method,
            String call,
            Map<String, List<String>> query,
            Function<Class<?>, Object> body) {
        String concrete = ACCOUNT_CALLS + accountUid + "/" + call;
        var forwarded = FORWARDED.stream()
                .filter(candidate -> candidate.endpoint().matches(method, concrete))
                .findFirst()
                .orElseThrow(GeneralRefusal.ADDRESS_NOT_AN_IDENTIFIER::raise);
        var endpoint = forwarded.endpoint();
        var reached = forwarded.reach() == Reach.KEEP_BOOKS
                ? partners.requireBookkeeper(session, stationUid, accountUid)
                : partners.require(session, stationUid, accountUid);
        Object payload = endpoint.acting()
                ? acting(session, endpoint.requestType() == Void.class ? null : body.apply(endpoint.requestType()))
                : null;
        var addressed = withQuery(endpoint.at(addressOf(endpoint, accountUid, concrete)), forwarded, query, reached);
        var request = forwarded.namesTheMember()
                ? addressed.query(BY, NameParts.of(session.user().account()).official())
                : addressed;
        var partner = reached.partner();
        if (endpoint.responseType() == RemoteFinanceFile.class) {
            return new Forwarding.File(decoded(call(() -> transport.get(partner, request, RemoteFinanceFile.class))));
        }
        if (endpoint.method() == HandlerType.GET) {
            Object answer = endpoint.listResponse()
                    ? call(() -> transport.getList(partner, request, endpoint.responseType()))
                    : call(() -> transport.get(partner, request, endpoint.responseType()));
            return new Forwarding.Answer(answer, forwarded.status());
        }
        if (endpoint.responseType() == Void.class) {
            PartnerCalls.deliveredOr(
                    () -> transport.deliver(partner, request, payload), FinanceRefusal.PARTNER_DID_NOT_ANSWER);
            return new Forwarding.Nothing();
        }
        Object answer = call(() -> transport.send(partner, request, payload, endpoint.responseType()));
        return new Forwarding.Answer(answer, forwarded.status());
    }

    /** The values of an endpoint's address, the account first and every other one a number. */
    private static Object[] addressOf(FederationEndpoint endpoint, UUID accountUid, String concrete) {
        String[] template = endpoint.path().split("/");
        String[] segments = concrete.split("/");
        var values = new ArrayList<Object>();
        for (int i = 0; i < template.length; i++) {
            if (!template[i].startsWith("{")) continue;
            if (template[i].equals("{accountUid}")) {
                values.add(accountUid);
                continue;
            }
            try {
                values.add(Integer.parseInt(segments[i]));
            } catch (NumberFormatException e) {
                throw GeneralRefusal.ADDRESS_NOT_AN_IDENTIFIER.raise();
            }
        }
        return values.toArray();
    }

    private static FederationRequest withQuery(
            FederationRequest request,
            Forwarded forwarded,
            Map<String, List<String>> query,
            FinancePartnerService.Reached reached) {
        var sent = request;
        for (String name : forwarded.query().stream().sorted().toList()) {
            var values = query.getOrDefault(name, List.of());
            if (!values.isEmpty()) sent = sent.query(name, values.getFirst());
        }
        return withBooks(sent, reached);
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
                partner, RemoteFinanceRoutes.CREATE_BUDGET.at(), acting(session, draft), FinanceBudget.class));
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
                partner, RemoteFinanceRoutes.UPDATE_BUDGET.at(budgetId), acting(session, draft), FinanceBudget.class));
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
                () -> transport.deliver(partner, RemoteFinanceRoutes.DELETE_BUDGET.at(budgetId), acting(session, null)),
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
                var reached = partners.require(session, account.stationUid(), account.accountUid());
                var summary = call(() -> transport.get(
                        reached.partner(),
                        RemoteFinanceRoutes.GET_SUMMARY.at(account.accountUid()),
                        AccountSummary.class));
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

    static <T> Acting<T> acting(StationSession session, @Nullable T body) {
        return new Acting<>(actorOf(session), body);
    }

    static FederationActor actorOf(StationSession session) {
        return new FederationActor(
                session.member().uid(), NameParts.of(session.user().account()).called());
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
