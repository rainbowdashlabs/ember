/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.FinanceInvoiceApproved;
import dev.chojo.ember.event.events.ReimbursementAssigned;
import dev.chojo.ember.event.events.ReimbursementRejected;
import dev.chojo.ember.event.events.ReimbursementSubmitted;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.service.DocumentDoor;
import dev.chojo.ember.feature.documents.service.DocumentIntake;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceOverview.FinanceOverviewReimbursements;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.InvoiceArrival;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.PartnerPayee;
import dev.chojo.ember.feature.finance.entity.PartnerReimbursementTarget;
import dev.chojo.ember.feature.finance.entity.ReimbursementAction;
import dev.chojo.ember.feature.finance.entity.ReimbursementBudgetHint;
import dev.chojo.ember.feature.finance.entity.ReimbursementOutcome;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.entity.ReimbursementStep;
import dev.chojo.ember.feature.finance.entity.ReimbursementTarget;
import dev.chojo.ember.feature.finance.entity.ReimbursementTargets;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
import dev.chojo.ember.util.Texts;
import dev.chojo.ember.util.sql.Transactions;
import io.javalin.http.UploadedFile;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Reimbursements: a member asks for money they laid out for the station back.
 *
 * <p>The member files it with the station. The receipt is kept as an incoming invoice with the member as its payee, in
 * the inbox and on no account until the reimbursement is assigned. Whoever sorts reimbursements (the finance managers
 * and the bookkeepers of any whole account) assigns it to an account and fund, and may assign it elsewhere or take it
 * back to sorting while it is not approved. From then on the bookkeepers of that fund or account handle it, as {@link
 * ReimbursementHandlers} works out: approving it puts the receipt on the account and fund with a category and lets the
 * invoice out of the inbox, paying it pays the invoice. A handler may also take it back to sorting. That is why its
 * status is read off the invoice and the assignment while it runs, and why undoing the payment of the receipt brings it
 * back to approved without any step of its own. Rejecting and withdrawing let the receipt go, since nothing was booked
 * on it, and keep the reimbursement with what was asked and, for a rejection, the reason. A sorter rejects one still
 * waiting to be sorted, a handler one assigned or approved.
 *
 * <p>The member reads their own reimbursements and changes or withdraws one until it is approved. Everybody else
 * reads one exactly where they sort or handle it, and never acts on their own.
 */
@Singleton
public class FinanceReimbursementService {
    private static final Logger log = LoggerFactory.getLogger(FinanceReimbursementService.class);
    private static final int DESCRIPTION_LIMIT = 200;
    private static final int REASON_LIMIT = 2000;
    private static final int OVERVIEW_LIMIT = 5;
    private static final Set<ReimbursementStatus> UNAPPROVED =
            Set.of(ReimbursementStatus.SUBMITTED, ReimbursementStatus.ASSIGNED);
    /** The states in which an assigned reimbursement waits for its handlers to approve or pay it. */
    private static final Set<ReimbursementStatus> HANDLED =
            Set.of(ReimbursementStatus.ASSIGNED, ReimbursementStatus.APPROVED);

    private final FinanceReimbursementRepository reimbursements;
    private final FinanceInvoiceRepository invoices;
    private final FinanceInvoicePaymentService payments;
    private final FinanceAccessService access;
    private final FinanceAccountRepository accounts;
    private final FinanceFundRepository fundRepository;
    private final FinanceCategoryRepository categories;
    private final PayeeNames payees;
    private final ReimbursementClosing closing;
    private final DocumentIntake intake;
    private final InvoiceInbox inbox;
    private final ReimbursementHandlers handlers;
    private final DomainEventBus eventBus;
    private final FinanceChangeLog changes;
    private final ForwardedReimbursements forwarded;
    private final FinancePartnerService partners;
    private final FinanceBankReads bankReads;
    private final FinanceEventBudgetService eventBudgets;

    @Inject
    public FinanceReimbursementService(
            FinanceReimbursementRepository reimbursements,
            FinanceInvoiceRepository invoices,
            FinanceInvoicePaymentService payments,
            FinanceAccessService access,
            FinanceAccountRepository accounts,
            FinanceFundRepository fundRepository,
            FinanceCategoryRepository categories,
            PayeeNames payees,
            ReimbursementClosing closing,
            DocumentIntake intake,
            InvoiceInbox inbox,
            ReimbursementHandlers handlers,
            DomainEventBus eventBus,
            FinanceChangeLog changes,
            ForwardedReimbursements forwarded,
            FinancePartnerService partners,
            FinanceBankReads bankReads,
            FinanceEventBudgetService eventBudgets) {
        this.reimbursements = reimbursements;
        this.invoices = invoices;
        this.payments = payments;
        this.access = access;
        this.accounts = accounts;
        this.fundRepository = fundRepository;
        this.categories = categories;
        this.payees = payees;
        this.closing = closing;
        this.intake = intake;
        this.inbox = inbox;
        this.handlers = handlers;
        this.eventBus = eventBus;
        this.changes = changes;
        this.forwarded = forwarded;
        this.partners = partners;
        this.bankReads = bankReads;
        this.eventBudgets = eventBudgets;
    }

    /**
     * The reimbursements the caller asked for.
     *
     * @param session the caller
     * @return the reimbursements, the newest first
     */
    public List<FinanceReimbursement> own(StationSession session) {
        return reimbursements.findByMember(session.stationId(), session.member().id()).stream()
                .map(reimbursement -> reimbursement.forReader(false, false, ownActions(reimbursement), null))
                .toList();
    }

    /** What a member may do with a reimbursement of their own: change or withdraw it while it is not approved. */
    private static List<ReimbursementAction> ownActions(FinanceReimbursement reimbursement) {
        if (!mayChangeOwn(reimbursement)) return List.of();
        return List.of(ReimbursementAction.EDIT, ReimbursementAction.WITHDRAW);
    }

    /** Whether a reimbursement of one's own may still be changed or withdrawn, which {@link #update} requires. */
    private static boolean mayChangeOwn(FinanceReimbursement reimbursement) {
        return UNAPPROVED.contains(reimbursement.status()) && reimbursement.invoiceId() != null;
    }

    /**
     * The reimbursements the caller sorts or handles, each marked with what they may do with it. The caller's own are
     * among them where they would sort or handle them, marked as neither, so they see a second person takes them on.
     *
     * @param session the caller
     * @return the reimbursements, the newest first
     */
    public List<FinanceReimbursement> handled(StationSession session) {
        var reader = reader(session);
        return reimbursements.findByStation(session.stationId()).stream()
                .filter(reader::works)
                .map(reader::marked)
                .toList();
    }

    /**
     * The reimbursements one member filed that the caller sorts or handles, each marked with what they may do with it.
     *
     * @param session  the caller
     * @param memberId the member who filed them
     * @return the reimbursements, the newest first
     */
    public List<FinanceReimbursement> handledOf(StationSession session, int memberId) {
        var reader = reader(session);
        return reimbursements.findByMember(session.stationId(), memberId).stream()
                .filter(reader::works)
                .map(reader::marked)
                .toList();
    }

    /**
     * The running reimbursements waiting for the caller, for the overview: the ones to sort and the ones to approve
     * or pay, each with how many there are, what they come to, and the ones filed first.
     *
     * @param session the caller
     * @return the open reimbursements, none for a caller who sorts and handles none
     */
    public OpenReimbursements open(StationSession session) {
        var marked = handled(session);
        return new OpenReimbursements(
                waiting(
                        marked,
                        reimbursement ->
                                reimbursement.sorts() && reimbursement.status() == ReimbursementStatus.SUBMITTED),
                waiting(
                        marked,
                        reimbursement -> reimbursement.handles()
                                && (reimbursement.status() == ReimbursementStatus.ASSIGNED
                                        || reimbursement.status() == ReimbursementStatus.APPROVED)));
    }

    /**
     * How many running reimbursements wait for a member, counted as {@link #open} sorts them into the ones to sort and
     * the ones to handle, from a lean read. The bookkeepers of the station are only read for a sorter and only for a
     * reimbursement on books they do not keep themselves, since only then does it land with them for want of anybody
     * else.
     *
     * @param stationId the station
     * @param actor     the member, as {@link FinanceAccessService#actorOf} reads them
     * @return the count
     */
    public int waitingCount(int stationId, FinanceActor actor) {
        ReimbursementHandlers.Keepers keepers = null;
        int count = 0;
        for (var reimbursement : reimbursements.findWaiting(stationId)) {
            if (Objects.equals(actor.memberId(), reimbursement.memberId())) continue;
            if (reimbursement.status() == ReimbursementStatus.SUBMITTED) {
                if (actor.sortsInbox()) count++;
                continue;
            }
            Integer accountId = reimbursement.accountId();
            if (accountId == null || !HANDLED.contains(reimbursement.status())) continue;
            if (actor.reach().books(accountId, reimbursement.fundId())) {
                count++;
                continue;
            }
            if (!actor.sortsInbox()) continue;
            if (keepers == null) keepers = handlers.keepers(stationId);
            if (keepers.handles(actor, accountId, reimbursement.fundId(), reimbursement.memberId())) count++;
        }
        return count;
    }

    private static FinanceOverviewReimbursements waiting(
            List<FinanceReimbursement> marked, Predicate<FinanceReimbursement> waits) {
        var open = marked.stream()
                .filter(waits)
                .sorted(Comparator.comparing(FinanceReimbursement::createdAt).thenComparing(FinanceReimbursement::id))
                .toList();
        long total = open.stream().mapToLong(FinanceReimbursement::amountCents).sum();
        return new FinanceOverviewReimbursements(
                open.size(), total, open.stream().limit(OVERVIEW_LIMIT).toList());
    }

    /**
     * A reimbursement of the caller's station as they read it: their own, or one they sort or handle, marked with what
     * they may do with it.
     *
     * @param session       the caller
     * @param reimbursement the reimbursement, of the caller's station
     * @return the reimbursement as they read it, empty when it is not theirs to read
     */
    public Optional<FinanceReimbursement> readBy(StationSession session, FinanceReimbursement reimbursement) {
        var reader = reader(session);
        if (!reader.mine(reimbursement) && !reader.works(reimbursement)) return Optional.empty();
        return Optional.of(reader.marked(reimbursement));
    }

    /**
     * The paid reimbursements the caller may name as what paid for the gear of a procurement: the ones they handle and
     * the ones on an account whose books they keep as a whole, never their own and never one paid by a partner station.
     *
     * @param session the caller
     * @return the reimbursements, the newest first
     */
    public List<FinanceReimbursement> gearChoices(StationSession session) {
        var reader = reader(session);
        return reimbursements.findByStation(session.stationId()).stream()
                .filter(reader::linksGear)
                .toList();
    }

    /**
     * A reimbursement of the caller's station the caller may name as what paid for the gear of a procurement, as
     * {@link #gearChoices} offers it. One the caller neither handles nor keeps the whole account of is answered as not
     * being there, so its id shows nothing about whether it exists or is paid; their own is refused as not theirs to
     * link. Only then is it checked to be paid here.
     *
     * @param session         the caller
     * @param reimbursementId the reimbursement
     * @return the reimbursement
     */
    public FinanceReimbursement requireGearLinkable(StationSession session, int reimbursementId) {
        var reimbursement = reimbursements
                .findById(session.stationId(), reimbursementId)
                .orElseThrow(FinanceRefusal.REIMBURSEMENT_NOT_HERE::raise);
        var reader = reader(session);
        if (reader.mine(reimbursement)) throw FinanceRefusal.GEAR_REIMBURSEMENT_NOT_YOURS.raise();
        if (!reader.reachesGear(reimbursement)) throw FinanceRefusal.REIMBURSEMENT_NOT_HERE.raise();
        if (reimbursement.status() != ReimbursementStatus.PAID || reimbursement.forwarded()) {
            throw FinanceRefusal.REIMBURSEMENT_NOT_PAID.raise();
        }
        return reimbursement;
    }

    /**
     * Whether each of some reimbursements of a station is paid, which is all of them that procurement readers learn.
     *
     * @param stationId the station
     * @param ids       the reimbursements procurements name
     * @return whether each is paid, by id; reimbursements that are gone are left out
     */
    public Map<Integer, Boolean> paidStates(int stationId, Set<Integer> ids) {
        if (ids.isEmpty()) return Map.of();
        return reimbursements.findByIds(stationId, ids).stream()
                .collect(Collectors.toMap(
                        FinanceReimbursement::id, reimbursement -> reimbursement.status() == ReimbursementStatus.PAID));
    }

    /**
     * The places the caller may assign reimbursements to: every account of the station that is not archived, with
     * its funds that are not archived, and the accounts partner stations share with the station whose books the
     * caller keeps through the share.
     *
     * @param session the caller, who sorts reimbursements
     * @return the accounts with their funds and the partner stations' accounts, each by name
     */
    public ReimbursementTargets targets(StationSession session) {
        if (!access.actorOf(session).sortsInbox()) throw FinanceRefusal.REIMBURSEMENT_NOT_SORTED_BY_YOU.raise();
        var funds = fundsOf(session.stationId());
        var own = accounts.findByStation(session.stationId()).stream()
                .filter(account -> !account.archived())
                .map(account -> new ReimbursementTarget(
                        account.id(),
                        account.name(),
                        funds.getOrDefault(account.id(), List.of()).stream()
                                .filter(fund -> !fund.archived())
                                .map(fund -> new ReimbursementTarget.TargetFund(fund.id(), fund.name()))
                                .toList()))
                .filter(target -> !target.funds().isEmpty())
                .sorted(Comparator.comparing(ReimbursementTarget::accountName, String.CASE_INSENSITIVE_ORDER))
                .toList();
        var shared = partners.reached(session).stream()
                .filter(reached -> reached.access().books())
                .map(reached -> new PartnerReimbursementTarget(
                        reached.account().id(),
                        reached.account().name(),
                        partners.nameOf(reached.partner()),
                        reached.partner().partnerStationId(),
                        reached.account().remoteUid()))
                .sorted(Comparator.comparing(PartnerReimbursementTarget::accountName, String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new ReimbursementTargets(own, shared);
    }

    private Map<Integer, List<FinanceFund>> fundsOf(int stationId) {
        var byAccount = new HashMap<Integer, List<FinanceFund>>();
        for (var fund : fundRepository.findByStation(stationId)) {
            byAccount
                    .computeIfAbsent(fund.accountId(), key -> new ArrayList<>())
                    .add(fund);
        }
        return byAccount;
    }

    /**
     * The receipt's file of a reimbursement, as its invoice serves it.
     *
     * @param reimbursement the reimbursement, already checked by {@link FinanceReimbursementGuards}
     * @return the receipt with its file, empty once the receipt is gone
     */
    public Optional<ReceiptFile> receipt(FinanceReimbursement reimbursement) {
        Integer invoiceId = reimbursement.invoiceId();
        if (invoiceId == null) return Optional.empty();
        return invoices.findView(reimbursement.stationId(), invoiceId)
                .flatMap(view -> payments.file(view, false).map(data -> new ReceiptFile(view, data)));
    }

    /**
     * Files a reimbursement with the station: keeps the receipt as an incoming invoice in the inbox, with the caller as
     * its payee and the amount set, for whoever sorts reimbursements to assign.
     *
     * @param session     the caller, who laid the money out
     * @param file        the receipt, or null where the request carried none
     * @param description what the money was laid out for
     * @param amountCents the amount asked back
     * @param eventId     the appointment the money was laid out for, one the caller sees; null for none
     * @return the reimbursement, as its member reads it
     */
    public FinanceReimbursement submit(
            StationSession session,
            @Nullable UploadedFile file,
            @Nullable String description,
            long amountCents,
            @Nullable Integer eventId) {
        int stationId = session.stationId();
        int memberId = session.member().id();
        String text = checkedDescription(description);
        requireAmount(amountCents);
        eventBudgets.requireNameable(session, eventId);
        var upload = intake.admit(stationId, StorageCategory.MEMBER_DOCUMENTS, file, DocumentDoor.STATION.intake());
        String memberName = payees.nameOf(stationId, null, memberId, null);
        int id = Transactions.call(() -> {
            var received = inbox.receive(
                    stationId,
                    new InvoiceArrival(
                            DocumentIntake.titleOf(text, upload),
                            upload.fileName(),
                            upload.declaredType(),
                            upload.data(),
                            Uploader.member(memberId),
                            InvoiceDirection.INCOMING,
                            null,
                            null));
            var invoice =
                    invoices.findById(received.id()).orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
            invoices.update(
                            invoice.id(),
                            InvoiceStatus.INBOX,
                            receiptDraft(invoice, amountCents, text, memberId),
                            memberName)
                    .orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
            return reimbursements.create(stationId, memberId, invoice.id(), text, amountCents, eventId);
        });
        Transactions.afterCommit(() ->
                eventBus.publish(new ReimbursementSubmitted(stationId, id, memberId, memberName, text, amountCents)));
        log.info("Member {} filed reimbursement {} at station {}", memberId, id, stationId);
        return reimbursements
                .findById(stationId, id)
                .map(filed -> filed.forReader(false, false, ownActions(filed), null))
                .orElseThrow(FinanceRefusal.REIMBURSEMENT_NOT_HERE::raise);
    }

    /**
     * Changes a reimbursement that is not approved yet, and its receipt with it. Its assignment here stays; one
     * forwarded to a partner station is recalled first and goes back to sorting, and the change fails where the
     * partner station refuses the recall or does not answer.
     *
     * @param session       the caller, who filed it
     * @param reimbursement the reimbursement, already checked by {@link FinanceReimbursementGuards}
     * @param description   what the money was laid out for
     * @param amountCents   the amount asked back
     * @param eventId       the appointment the money was laid out for, one the caller sees; null for none
     * @return the reimbursement
     */
    public FinanceReimbursement update(
            StationSession session,
            FinanceReimbursement reimbursement,
            @Nullable String description,
            long amountCents,
            @Nullable Integer eventId) {
        requireOwn(session, reimbursement);
        requireUnapproved(reimbursement);
        String text = checkedDescription(description);
        requireAmount(amountCents);
        if (!Objects.equals(eventId, reimbursement.eventId())) eventBudgets.requireNameable(session, eventId);
        int invoiceId = receiptIdOf(reimbursement);
        afterRecall(ChangeActor.of(session), reimbursement, current -> {
            var invoice = lockedDraft(invoiceId);
            if (!reimbursements.update(reimbursement.id(), text, amountCents, eventId)) {
                throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
            }
            invoices.update(
                            invoice.id(),
                            InvoiceStatus.INBOX,
                            receiptDraft(
                                    invoice, amountCents, text, session.member().id()),
                            invoice.counterpartyName())
                    .orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
        });
        return reread(session, reimbursement.id());
    }

    /**
     * Takes back a reimbursement that is not approved yet. Its receipt goes with it, since nothing was booked on it.
     * One forwarded to a partner station is recalled first, and the withdrawal fails where the partner station refuses
     * the recall or does not answer.
     *
     * @param session       the caller, who filed it
     * @param reimbursement the reimbursement, already checked by {@link FinanceReimbursementGuards}
     */
    public void withdraw(StationSession session, FinanceReimbursement reimbursement) {
        requireOwn(session, reimbursement);
        requireUnapproved(reimbursement);
        int invoiceId = receiptIdOf(reimbursement);
        afterRecall(ChangeActor.of(session), reimbursement, current -> {
            closing.close(reimbursement, ReimbursementOutcome.WITHDRAWN, "", Set.of(InvoiceStatus.INBOX));
            changes.record(ChangeActor.of(session), reimbursementEntry(reimbursement, ChangeAction.WITHDRAWN));
        });
        log.info("Member {} withdrew reimbursement {}", session.member().id(), reimbursement.id());
    }

    /**
     * Assigns a reimbursement that is not approved yet to an account of the station and a fund of it, where it lands
     * with their bookkeepers, who are told, or forwards it to an account a partner station shares, where it lands with
     * the bookkeepers there. One forwarded before is recalled from its partner station first, and the assignment fails
     * where that station refuses the recall or does not answer.
     *
     * @param session          the caller, who sorts reimbursements and did not file this one
     * @param reimbursement    the reimbursement, already checked by {@link FinanceReimbursementGuards}
     * @param accountId        the account, not archived; null when it goes to a partner station
     * @param fundId           the fund of the account, its first fund when left out; for a partner station's account
     *                         the fund as that station names it, which it checks
     * @param partnerAccountId the partner station's account, whose books the caller keeps through the share; null for
     *                         an account of the station
     * @return the reimbursement
     */
    public FinanceReimbursement assign(
            StationSession session,
            FinanceReimbursement reimbursement,
            @Nullable Integer accountId,
            @Nullable Integer fundId,
            @Nullable Integer partnerAccountId) {
        requireUnapproved(reimbursement);
        requireNotOwn(session, reimbursement);
        if (reimbursement.fromPartner()) throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
        if (!access.actorOf(session).sortsInbox()) throw FinanceRefusal.REIMBURSEMENT_NOT_SORTED_BY_YOU.raise();
        if ((accountId == null) == (partnerAccountId == null)) throw FinanceRefusal.ACCOUNT_NOT_HERE.raise();
        if (partnerAccountId != null) return forward(session, reimbursement, partnerAccountId, fundId);
        int ownAccount = Objects.requireNonNull(accountId, "one of the two is set");
        var account = accounts.findById(ownAccount)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
        if (account.archived()) throw FinanceRefusal.ACCOUNT_ARCHIVED.raise();
        int fund = access.fundOf(ownAccount, fundId);
        int invoiceId = receiptIdOf(reimbursement);
        afterRecall(ChangeActor.of(session), reimbursement, current -> {
            place(lockedDraft(invoiceId), ownAccount, fund);
            if (!reimbursements.assign(reimbursement.id(), ownAccount, fund)) {
                throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
            }
            changes.record(
                    ChangeActor.of(session),
                    reimbursementEntry(reimbursement, ChangeAction.ASSIGNED).on(ownAccount, fund));
        });
        Integer memberId = reimbursement.memberId();
        Transactions.afterCommit(() -> eventBus.publish(new ReimbursementAssigned(
                session.stationId(),
                reimbursement.id(),
                ownAccount,
                fund,
                memberId,
                reimbursement.memberName(),
                reimbursement.description(),
                session.member().id())));
        log.info("Assigned reimbursement {} to account {} and fund {}", reimbursement.id(), ownAccount, fund);
        return reread(session, reimbursement.id());
    }

    /**
     * Forwards a reimbursement to an account a partner station shares, whose books the caller keeps through the share,
     * for the fund chosen there; the partner station checks the fund and keeps a shared fund as it is. The receipt is
     * checked against the size limit before anything is asked of a partner, and what is sent is read again under the
     * lock, so a change of the member made meanwhile goes along. The receipt stays locked across the call to the partner
     * station on purpose, so a change, withdrawal or other sorting waits for it. Where a step here fails after the
     * partner station took the reimbursement, its recall is queued, so no copy stays there.
     */
    private FinanceReimbursement forward(
            StationSession session,
            FinanceReimbursement reimbursement,
            int partnerAccountId,
            @Nullable Integer partnerFundId) {
        var target = partners.reached(session).stream()
                .filter(reached -> reached.account().id() == partnerAccountId)
                .findFirst()
                .orElseThrow(FinanceRefusal.SHARED_ACCOUNT_NOT_HERE::raise);
        if (!target.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        int invoiceId = receiptIdOf(reimbursement);
        forwarded.requireSendable(reimbursement);
        var delivered = new AtomicBoolean();
        try {
            afterRecall(ChangeActor.of(session), reimbursement, current -> {
                requireUnapproved(current);
                var body = forwarded.prepare(current, partnerFundId);
                forwarded.deliver(session, body, target);
                delivered.set(true);
                place(lockedDraft(invoiceId), null, null);
                if (!reimbursements.forward(
                        reimbursement.id(), partnerAccountId, target.partner().id())) {
                    throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
                }
                changes.record(ChangeActor.of(session), reimbursementEntry(reimbursement, ChangeAction.FORWARDED));
            });
        } catch (RuntimeException e) {
            if (delivered.get()) forwarded.queueRecall(target.partner().id(), reimbursement.id());
            throw e;
        }
        return reread(session, reimbursement.id());
    }

    /**
     * Runs a step on a reimbursement under the lock of its receipt, after recalling it from the partner station it is
     * forwarded to. The lock is held across the call to the partner station on purpose, so concurrent steps on the
     * reimbursement wait. Where the step fails after the partner station already took the recall back, the recall is
     * kept here in a transaction of its own, so this station never shows the reimbursement at a partner that dropped it.
     */
    private void afterRecall(
            ChangeActor actor, FinanceReimbursement reimbursement, Consumer<FinanceReimbursement> step) {
        int invoiceId = receiptIdOf(reimbursement);
        var recalled = new AtomicReference<@Nullable FinanceReimbursement>();
        try {
            Transactions.run(() -> {
                lockedDraft(invoiceId);
                var current = current(reimbursement);
                if (forwarded.recall(actor, current)) recalled.set(current);
                step.accept(current);
            });
        } catch (RuntimeException e) {
            var taken = recalled.get();
            if (taken != null) forwarded.keepRecall(actor, taken);
            throw e;
        }
    }

    /** A reimbursement as it stands now, read again under the lock of its receipt. */
    private FinanceReimbursement current(FinanceReimbursement reimbursement) {
        return reimbursements
                .findById(reimbursement.stationId(), reimbursement.id())
                .orElseThrow(FinanceRefusal.REIMBURSEMENT_NOT_HERE::raise);
    }

    /**
     * Takes an assigned reimbursement back to sorting: its assignment is cleared and its receipt stays. Whoever sorts
     * reimbursements does so to assign it elsewhere, a handler for one that is not theirs to pay. One forwarded to a
     * partner station is recalled from it first. One a partner station forwarded here goes back to that station,
     * which sorts it again.
     *
     * @param session       the caller, who sorts or handles it and did not file it
     * @param reimbursement the reimbursement, already checked by {@link FinanceReimbursementGuards}
     */
    public void returnToSorting(StationSession session, FinanceReimbursement reimbursement) {
        requireStatus(reimbursement, ReimbursementStatus.ASSIGNED);
        requireNotOwn(session, reimbursement);
        var reader = reader(session);
        if (!reader.mayReturn(reimbursement)) throw FinanceRefusal.REIMBURSEMENT_NOT_HANDLED_BY_YOU.raise();
        var actor = ChangeActor.of(session);
        if (reimbursement.fromPartner()) {
            forwarded.giveBack(actor, reimbursement);
            return;
        }
        int invoiceId = receiptIdOf(reimbursement);
        afterRecall(actor, reimbursement, current -> {
            place(lockedDraft(invoiceId), null, null);
            if (!reimbursements.unassign(reimbursement.id()) && !reimbursement.forwarded()) {
                throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
            }
            changes.record(actor, reimbursementEntry(reimbursement, ChangeAction.RETURNED));
        });
        log.info("Took reimbursement {} back to sorting", reimbursement.id());
    }

    /**
     * Approves an assigned reimbursement: its receipt is put on the account it is assigned to, on its fund or on
     * another fund of the account the caller keeps the books of, with a category, and waits for payment.
     *
     * @param session       the caller, who keeps the books of the fund or of the whole account
     * @param reimbursement the reimbursement, already checked by {@link FinanceReimbursementGuards}
     * @param fundId        the fund of the account it is paid from, the fund it is assigned to when left out
     * @param categoryId    what the money was for, a category of spending or of both directions
     * @param amountCents   the amount the caller saw when approving; a reimbursement asking for another one by now,
     *                      or assigned elsewhere or returned to sorting meanwhile, is refused
     * @return the reimbursement
     */
    public FinanceReimbursement approve(
            StationSession session,
            FinanceReimbursement reimbursement,
            @Nullable Integer fundId,
            int categoryId,
            long amountCents) {
        requireStatus(reimbursement, ReimbursementStatus.ASSIGNED);
        requireNotOwn(session, reimbursement);
        var reader = reader(session);
        var refusal = reader.approvalRefusal(reimbursement);
        if (refusal.isPresent()) throw refusal.get().raise();
        int accountId = Objects.requireNonNull(reimbursement.accountId());
        int placed = access.fundOf(accountId, fundId != null ? fundId : reimbursement.fundId());
        reader.actor().requireKept(accountId, placed);
        int invoiceId = receiptIdOf(reimbursement);
        FinanceCategoryService.requireUsable(
                categories,
                session.stationId(),
                categoryId,
                InvoiceDirection.INCOMING.categoryDirection(),
                null,
                FinanceRefusal.INVOICE_CATEGORY_DIRECTION);
        Transactions.run(() -> {
            var invoice = invoices.lock(invoiceId)
                    .filter(found -> found.status() == InvoiceStatus.INBOX)
                    .filter(found -> Long.valueOf(amountCents).equals(found.amountCents()))
                    .filter(found -> Integer.valueOf(accountId).equals(found.accountId())
                            && Objects.equals(reimbursement.fundId(), found.fundId()))
                    .orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
            var draft = new InvoiceDraft(
                    invoice.direction(),
                    accountId,
                    categoryId,
                    null,
                    invoice.memberId(),
                    null,
                    invoice.invoiceNumber(),
                    invoice.invoiceDate(),
                    invoice.dueDate(),
                    invoice.amountCents(),
                    invoice.vatRatePermille(),
                    invoice.vatCents(),
                    invoice.note(),
                    placed);
            invoices.update(invoice.id(), InvoiceStatus.INBOX, draft, invoice.counterpartyName())
                    .orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
            if (!invoices.approve(invoice.id())) throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
            if (!Objects.equals(reimbursement.fundId(), placed)
                    && !reimbursements.moveToFund(reimbursement.id(), placed)) {
                throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
            }
            changes.record(
                    ChangeActor.of(session),
                    reimbursementEntry(reimbursement, ChangeAction.APPROVED).on(accountId, placed));
            forwarded.reportStep(reimbursement, ReimbursementStep.APPROVED, "");
        });
        Transactions.afterCommit(() -> eventBus.publish(new FinanceInvoiceApproved(session.stationId(), invoiceId)));
        log.info("Approved reimbursement {} on account {}", reimbursement.id(), accountId);
        return reread(session, reimbursement.id());
    }

    /**
     * Turns down a reimbursement with a reason the member sees: one still waiting to be sorted by whoever sorts
     * reimbursements, an assigned or approved one by whoever handles it. Its receipt goes, since nothing was booked on
     * it.
     *
     * @param session       the caller, who sorts or handles it and is not its member
     * @param reimbursement the reimbursement, already checked by {@link FinanceReimbursementGuards}
     * @param reason        why it is turned down
     */
    public void reject(StationSession session, FinanceReimbursement reimbursement, @Nullable String reason) {
        var status = reimbursement.status();
        if (status != ReimbursementStatus.SUBMITTED
                && status != ReimbursementStatus.ASSIGNED
                && status != ReimbursementStatus.APPROVED) {
            throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
        }
        if (reimbursement.paidCents() > 0) throw FinanceRefusal.CLAIM_HAS_PAYMENTS.raise();
        requireNotOwn(session, reimbursement);
        String text = Texts.strip(reason);
        if (text.isEmpty()) throw FinanceRefusal.REJECT_REASON_MISSING.raise();
        if (text.length() > REASON_LIMIT) throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        var reader = reader(session);
        if (!reader.mayReject(reimbursement)) {
            throw (status == ReimbursementStatus.SUBMITTED
                            ? FinanceRefusal.REIMBURSEMENT_NOT_SORTED_BY_YOU
                            : FinanceRefusal.REIMBURSEMENT_NOT_HANDLED_BY_YOU)
                    .raise();
        }
        Transactions.run(() -> {
            closing.close(
                    reimbursement,
                    ReimbursementOutcome.REJECTED,
                    text,
                    Set.of(InvoiceStatus.INBOX, InvoiceStatus.OPEN));
            changes.record(ChangeActor.of(session), reimbursementEntry(reimbursement, ChangeAction.REJECTED));
            forwarded.reportStep(reimbursement, ReimbursementStep.REJECTED, text);
        });
        Integer memberId = reimbursement.memberId();
        if (memberId != null) {
            eventBus.publish(new ReimbursementRejected(
                    session.stationId(), reimbursement.id(), memberId, reimbursement.description(), text));
        }
        log.info("Rejected reimbursement {}", reimbursement.id());
    }

    private static ChangeEntry reimbursementEntry(FinanceReimbursement reimbursement, ChangeAction action) {
        return ChangeEntry.of(
                        reimbursement.stationId(),
                        ChangeSubject.REIMBURSEMENT,
                        reimbursement.id(),
                        action,
                        reimbursement.description())
                .on(reimbursement.accountId(), reimbursement.fundId())
                .about(reimbursement.memberId());
    }

    /**
     * Where the member of a reimbursement a partner station forwarded here is paid to, for whoever handles it and keeps
     * the books of its account or fund. A read by somebody keeping the books of a fund only is recorded.
     *
     * @param session       the caller
     * @param reimbursement the reimbursement, already checked by {@link FinanceReimbursementGuards}
     * @return the member's name and bank details, without an IBAN where the partner station sent none
     */
    public PartnerPayee payee(StationSession session, FinanceReimbursement reimbursement) {
        Integer accountId = reimbursement.accountId();
        Integer invoiceId = reimbursement.invoiceId();
        if (!reimbursement.fromPartner() || accountId == null || invoiceId == null) {
            throw FinanceRefusal.PAYEE_WITHOUT_IBAN.raise();
        }
        var reader = reader(session);
        if (!reader.handles(reimbursement)) throw FinanceRefusal.REIMBURSEMENT_NOT_HANDLED_BY_YOU.raise();
        reader.actor().requireKept(accountId, reimbursement.fundId());
        var payee = reimbursements.partnerPayeeOf(invoiceId).orElseThrow(FinanceRefusal.PAYEE_WITHOUT_IBAN::raise);
        if (payee.iban() != null) bankReads.partnerPayeeRead(session, reimbursement.id(), payee.name(), "details");
        return payee;
    }

    /**
     * Pays an approved reimbursement by paying its receipt invoice.
     *
     * @param session       the caller, who keeps the books of the receipt's account or fund and is not its member
     * @param reimbursement the reimbursement, already checked by {@link FinanceReimbursementGuards}
     * @param paidOn        the day the money moved
     * @param amountCents   what was paid, everything still owed when left out
     * @param purpose       what the statement shows, what the money was laid out for when left out
     * @return the booking that paid on it
     */
    public FinanceBooking pay(
            StationSession session,
            FinanceReimbursement reimbursement,
            @Nullable LocalDate paidOn,
            @Nullable Long amountCents,
            @Nullable String purpose) {
        requireStatus(reimbursement, ReimbursementStatus.APPROVED);
        requireNotOwn(session, reimbursement);
        var view = receiptView(reimbursement);
        String text = purpose == null || purpose.isBlank() ? reimbursement.description() : purpose;
        return payments.pay(session, view, paidOn, amountCents, text);
    }

    /**
     * The receipt as the reimbursement sets it before it is approved: where it is assigned to, with the member as
     * payee, the amount they asked back and their text. What was read from the receipt stays where it fits, the
     * number and dates, and the VAT while it is no more than the amount asked back.
     */
    private static InvoiceDraft receiptDraft(FinanceInvoice invoice, long amountCents, String text, int memberId) {
        Long vat = invoice.vatCents();
        boolean vatFits = vat != null && vat <= amountCents;
        return new InvoiceDraft(
                InvoiceDirection.INCOMING,
                invoice.accountId(),
                invoice.categoryId(),
                null,
                memberId,
                null,
                invoice.invoiceNumber(),
                invoice.invoiceDate(),
                invoice.dueDate(),
                amountCents,
                vatFits ? invoice.vatRatePermille() : null,
                vatFits ? vat : null,
                text,
                invoice.fundId());
    }

    /**
     * Puts the receipt of a reimbursement not approved yet where the reimbursement is assigned, still in the inbox,
     * so a year it is dated in stays open on that account until it is settled; nowhere while it waits to be sorted.
     */
    private void place(FinanceInvoice invoice, @Nullable Integer accountId, @Nullable Integer fundId) {
        var draft = new InvoiceDraft(
                invoice.direction(),
                accountId,
                invoice.categoryId(),
                null,
                invoice.memberId(),
                null,
                invoice.invoiceNumber(),
                invoice.invoiceDate(),
                invoice.dueDate(),
                invoice.amountCents(),
                invoice.vatRatePermille(),
                invoice.vatCents(),
                invoice.note(),
                fundId);
        invoices.update(invoice.id(), InvoiceStatus.INBOX, draft, invoice.counterpartyName())
                .orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
    }

    /** The receipt of a reimbursement not approved yet, locked for the change. */
    private FinanceInvoice lockedDraft(int invoiceId) {
        return invoices.lock(invoiceId)
                .filter(found -> found.status() == InvoiceStatus.INBOX)
                .orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
    }

    private static int receiptIdOf(FinanceReimbursement reimbursement) {
        Integer invoiceId = reimbursement.invoiceId();
        if (invoiceId == null) throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
        return invoiceId;
    }

    private InvoiceView receiptView(FinanceReimbursement reimbursement) {
        Integer invoiceId = reimbursement.invoiceId();
        if (invoiceId == null) throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
        return invoices.findView(reimbursement.stationId(), invoiceId)
                .orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
    }

    private Reader reader(StationSession session) {
        var actor = access.actorOf(session);
        return new Reader(actor, handlers.keepers(session.stationId()), eventBudgets.readableBudgetIds(actor));
    }

    /** A reimbursement the caller just acted on, as they read it now. */
    private FinanceReimbursement reread(StationSession session, int id) {
        return reimbursements
                .findById(session.stationId(), id)
                .flatMap(found -> readBy(session, found))
                .orElseThrow(FinanceRefusal.REIMBURSEMENT_NOT_HERE::raise);
    }

    private static boolean ownedBy(FinanceReimbursement reimbursement, StationSession session) {
        return Integer.valueOf(session.member().id()).equals(reimbursement.memberId());
    }

    private static void requireOwn(StationSession session, FinanceReimbursement reimbursement) {
        if (!ownedBy(reimbursement, session)) throw FinanceRefusal.REIMBURSEMENT_NOT_YOURS.raise();
    }

    private static void requireNotOwn(StationSession session, FinanceReimbursement reimbursement) {
        if (ownedBy(reimbursement, session)) throw FinanceRefusal.REIMBURSEMENT_OWN.raise();
    }

    private static void requireStatus(FinanceReimbursement reimbursement, ReimbursementStatus status) {
        if (reimbursement.status() != status) throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
    }

    private static void requireUnapproved(FinanceReimbursement reimbursement) {
        if (!UNAPPROVED.contains(reimbursement.status())) throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
    }

    private static String checkedDescription(@Nullable String description) {
        String text = Texts.strip(description);
        if (text.isEmpty()) throw FinanceRefusal.REIMBURSEMENT_DESCRIPTION_MISSING.raise();
        if (text.length() > DESCRIPTION_LIMIT) throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        return text;
    }

    private static void requireAmount(long amountCents) {
        if (amountCents <= 0) throw FinanceRefusal.INVOICE_AMOUNT_NOT_POSITIVE.raise();
        FinanceAmounts.requireWithinLimit(amountCents);
    }

    /**
     * What one member does with the reimbursements of their station. They sort the ones not approved yet while they
     * sort reimbursements at all, and handle the assigned ones on the accounts and funds whose books they keep, or
     * that nobody but their member keeps the books of. Only reimbursements whose receipt is still there are worked on.
     */
    private record Reader(FinanceActor actor, ReimbursementHandlers.Keepers keepers, Set<Integer> readableBudgets) {
        boolean mine(FinanceReimbursement reimbursement) {
            Integer memberId = actor.memberId();
            return memberId != null && memberId.equals(reimbursement.memberId());
        }

        boolean works(FinanceReimbursement reimbursement) {
            return sortsAnybodys(reimbursement) || handlesAnybodys(reimbursement);
        }

        boolean sorts(FinanceReimbursement reimbursement) {
            return !mine(reimbursement) && sortsAnybodys(reimbursement);
        }

        boolean handles(FinanceReimbursement reimbursement) {
            return !mine(reimbursement) && handlesAnybodys(reimbursement);
        }

        /**
         * Whether the reader may name a reimbursement as what paid for gear: it is paid here, it is not their own, and
         * they handle it or keep the books of its whole account.
         */
        boolean linksGear(FinanceReimbursement reimbursement) {
            return reimbursement.status() == ReimbursementStatus.PAID
                    && !reimbursement.forwarded()
                    && !mine(reimbursement)
                    && reachesGear(reimbursement);
        }

        /** Whether the reader handles a reimbursement or keeps the books of its whole account, paid or not. */
        boolean reachesGear(FinanceReimbursement reimbursement) {
            Integer accountId = reimbursement.accountId();
            return handlesAnybodys(reimbursement)
                    || (accountId != null && actor.keptAccountIds().contains(accountId));
        }

        FinanceReimbursement marked(FinanceReimbursement reimbursement) {
            boolean sorts = sorts(reimbursement);
            boolean handles = handles(reimbursement);
            return reimbursement.forReader(
                    sorts, handles, actions(reimbursement), hintFor(reimbursement, sorts, handles));
        }

        /**
         * The budget of a reimbursement's appointment as the reader sees it: in full where they read the budget,
         * otherwise where it is kept for a sorter, and its category for a handler only where the budget counts the
         * account and fund the reimbursement is assigned to; nothing for anybody else.
         */
        private @Nullable ReimbursementBudgetHint hintFor(
                FinanceReimbursement reimbursement, boolean sorts, boolean handles) {
            var hint = reimbursement.budgetHint();
            if (hint == null || !(sorts || handles)) return null;
            Integer budgetId = hint.budgetId();
            if (budgetId != null && readableBudgets.contains(budgetId)) return hint;
            Integer accountId = reimbursement.accountId();
            boolean counts = handles && accountId != null && hint.counts(accountId, reimbursement.fundId());
            return hint.narrowed(sorts, counts);
        }

        /**
         * What the reader may do with a reimbursement, each action allowed exactly where its request passes the
         * checks of the service: assigning while they sort it, approving and paying on books they keep, taking an
         * assigned one back, rejecting one not paid on, and changing or withdrawing one of their own. One a partner
         * station forwarded here is never assigned again, only given back. One forwarded to a partner station has no
         * account here, so it is neither approved nor paid here, and its status, derived from what the partner
         * station reported, decides the rest.
         */
        List<ReimbursementAction> actions(FinanceReimbursement reimbursement) {
            if (mine(reimbursement)) return ownActions(reimbursement);
            var allowed = EnumSet.noneOf(ReimbursementAction.class);
            if (sorts(reimbursement) && !reimbursement.fromPartner()) allowed.add(ReimbursementAction.ASSIGN);
            if (mayReturn(reimbursement)) allowed.add(ReimbursementAction.RETURN);
            if (mayApprove(reimbursement)) allowed.add(ReimbursementAction.APPROVE);
            if (reimbursement.status() == ReimbursementStatus.APPROVED && keepsItsBooks(reimbursement)) {
                allowed.add(ReimbursementAction.PAY);
            }
            if (mayReject(reimbursement)) allowed.add(ReimbursementAction.REJECT);
            return List.copyOf(allowed);
        }

        /** Whether the reader takes an assigned reimbursement back to sorting, as one who sorts or handles it. */
        boolean mayReturn(FinanceReimbursement reimbursement) {
            return reimbursement.status() == ReimbursementStatus.ASSIGNED
                    && (sorts(reimbursement) || handles(reimbursement));
        }

        /**
         * Whether the reader turns a reimbursement down: one waiting to be sorted as somebody sorting it, an assigned
         * or approved one as its handler, and only while nothing was paid on it.
         */
        boolean mayReject(FinanceReimbursement reimbursement) {
            var status = reimbursement.status();
            boolean theirs = status == ReimbursementStatus.SUBMITTED
                    ? sorts(reimbursement)
                    : handles(reimbursement)
                            && (status == ReimbursementStatus.ASSIGNED || status == ReimbursementStatus.APPROVED);
            return theirs && reimbursement.paidCents() == 0;
        }

        /** Whether the reader keeps the books of the account or fund a reimbursement is assigned to. */
        private boolean keepsItsBooks(FinanceReimbursement reimbursement) {
            Integer accountId = reimbursement.accountId();
            return accountId != null && actor.mayKeep(accountId, reimbursement.fundId());
        }

        /** Whether the reader approves an assigned reimbursement onto the account it is assigned to. */
        boolean mayApprove(FinanceReimbursement reimbursement) {
            return approvalRefusal(reimbursement).isEmpty();
        }

        /**
         * Why the reader may not approve a reimbursement: it is not assigned to an account, they do not handle it,
         * they do not keep the books of its account or fund, or the account is archived.
         *
         * @param reimbursement the reimbursement
         * @return the refusal, empty when they may approve it
         */
        Optional<FinanceRefusal> approvalRefusal(FinanceReimbursement reimbursement) {
            Integer accountId = reimbursement.accountId();
            if (reimbursement.status() != ReimbursementStatus.ASSIGNED || accountId == null) {
                return Optional.of(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED);
            }
            if (!handles(reimbursement)) return Optional.of(FinanceRefusal.REIMBURSEMENT_NOT_HANDLED_BY_YOU);
            var account = actor.kept(accountId, reimbursement.fundId());
            if (account.isEmpty()) return Optional.of(FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU);
            if (account.get().archived()) return Optional.of(FinanceRefusal.ACCOUNT_ARCHIVED);
            return Optional.empty();
        }

        private boolean sortsAnybodys(FinanceReimbursement reimbursement) {
            return actor.sortsInbox()
                    && reimbursement.invoiceId() != null
                    && UNAPPROVED.contains(reimbursement.status());
        }

        private boolean handlesAnybodys(FinanceReimbursement reimbursement) {
            return reimbursement.invoiceId() != null
                    && keepers.handles(
                            actor, reimbursement.accountId(), reimbursement.fundId(), reimbursement.memberId());
        }
    }

    /**
     * The running reimbursements waiting for a member.
     *
     * @param toSort   the ones waiting to be sorted, for a member who sorts reimbursements
     * @param toHandle the assigned and approved ones they handle, waiting to be approved or paid
     */
    public record OpenReimbursements(FinanceOverviewReimbursements toSort, FinanceOverviewReimbursements toHandle) {}

    /**
     * The receipt of a reimbursement with its bytes.
     *
     * @param view the receipt invoice with its file
     * @param data the file's bytes
     */
    public record ReceiptFile(InvoiceView view, byte[] data) {}
}
