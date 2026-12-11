/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.ForwardedReimbursementMoved;
import dev.chojo.ember.event.events.ReimbursementAssigned;
import dev.chojo.ember.event.events.ReimbursementRejected;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.finance.entity.Bic;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.InvoiceArrival;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReimbursementOutcome;
import dev.chojo.ember.feature.finance.entity.ReimbursementReport;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.entity.ReimbursementStep;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceShareRepository;
import dev.chojo.ember.feature.finance.repository.FinanceShareRepository.SharedAccount;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteReimbursementForward;
import dev.chojo.ember.feature.finance.route.RemoteFinanceRoutes.RemoteReimbursementReport;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.lifecycle.TaskSource;
import dev.chojo.ember.util.Texts;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Reimbursements that travel between partner stations: one filed here and assigned to an account a partner station
 * shares, and one a partner station forwarded to an account shared with it.
 *
 * <p>Forwarding is synchronous, so a partner station that does not take it fails the assignment cleanly. It carries
 * the receipt and the member's name and bank details, the one exception to a member's data staying at their station,
 * since the partner station cannot pay otherwise. Here the receipt stays as the member's copy, kept out of every list
 * and locked, and the reimbursement shows what the partner station last reported. A recall is synchronous too, on a
 * change, withdrawal or reassignment, and fails when the partner station refuses it, which it does once it approved
 * the reimbursement. Only the recall on a member's deletion waits in the queue.
 *
 * <p>At the partner station the reimbursement lands assigned to the shared account and fund, with its bookkeepers,
 * and is handled like any other. The member's name stays as the receipt's party; the bank details stay on the
 * reimbursement only, are read only for paying it, and are removed once it is paid in full or ends otherwise. Every
 * step the origin needs to know of is queued in the transaction of the step and sent by a sweep until delivered, in
 * the order they happened. A share that ends before approval gives the reimbursement back; one approved stays and is
 * reported on while the partnership lasts. Once the partnership ended, the partner station drops what it did not
 * approve yet.
 */
@Singleton
public class ForwardedReimbursements implements TaskSource {
    private static final Logger log = LoggerFactory.getLogger(ForwardedReimbursements.class);
    private static final Duration SWEEP = Duration.ofMinutes(5);
    private static final int DESCRIPTION_LIMIT = 200;
    private static final int NAME_LIMIT = 200;
    private static final int REASON_LIMIT = 2000;

    private final FinanceReimbursementRepository reimbursements;
    private final FinanceInvoiceRepository invoices;
    private final FinanceInvoicePaymentService payments;
    private final FinanceAddressBookRepository book;
    private final FinanceAccessService access;
    private final InvoiceInbox inbox;
    private final ReimbursementClosing closing;
    private final FederationRepository federation;
    private final FederationTransport transport;
    private final DomainEventBus eventBus;
    private final FinanceChangeLog changes;
    private final FinanceShareRepository shares;
    private final Consumer<Runnable> soon;

    /**
     * Creates the service with reports sent on the scheduler's lane.
     *
     * @param reimbursements the reimbursements
     * @param invoices       the receipt invoices
     * @param payments       the invoice files
     * @param book           the members' bank details
     * @param access         the funds of an account
     * @param inbox          where a forwarded receipt arrives
     * @param closing        how a reimbursement ends without being paid
     * @param federation     the partner stations
     * @param transport      the transport forwards, recalls and reports go over
     * @param eventBus       where steps are announced
     * @param changes        the change log
     * @param shares         what is shared with which partner station
     * @param scheduler      the scheduler
     */
    @Inject
    public ForwardedReimbursements(
            FinanceReimbursementRepository reimbursements,
            FinanceInvoiceRepository invoices,
            FinanceInvoicePaymentService payments,
            FinanceAddressBookRepository book,
            FinanceAccessService access,
            InvoiceInbox inbox,
            ReimbursementClosing closing,
            FederationRepository federation,
            FederationTransport transport,
            DomainEventBus eventBus,
            FinanceChangeLog changes,
            FinanceShareRepository shares,
            TaskScheduler scheduler) {
        this(
                reimbursements,
                invoices,
                payments,
                book,
                access,
                inbox,
                closing,
                federation,
                transport,
                eventBus,
                changes,
                shares,
                scheduler.lane("finance-reimbursement-reports")::submit);
    }

    /**
     * Creates the service with reports sent where given.
     *
     * @param reimbursements the reimbursements
     * @param invoices       the receipt invoices
     * @param payments       the invoice files
     * @param book           the members' bank details
     * @param access         the funds of an account
     * @param inbox          where a forwarded receipt arrives
     * @param closing        how a reimbursement ends without being paid
     * @param federation     the partner stations
     * @param transport      the transport forwards, recalls and reports go over
     * @param eventBus       where steps are announced
     * @param changes        the change log
     * @param shares         what is shared with which partner station
     * @param soon           where a report run is handed to
     */
    public ForwardedReimbursements(
            FinanceReimbursementRepository reimbursements,
            FinanceInvoiceRepository invoices,
            FinanceInvoicePaymentService payments,
            FinanceAddressBookRepository book,
            FinanceAccessService access,
            InvoiceInbox inbox,
            ReimbursementClosing closing,
            FederationRepository federation,
            FederationTransport transport,
            DomainEventBus eventBus,
            FinanceChangeLog changes,
            FinanceShareRepository shares,
            Consumer<Runnable> soon) {
        this.reimbursements = reimbursements;
        this.invoices = invoices;
        this.payments = payments;
        this.book = book;
        this.access = access;
        this.inbox = inbox;
        this.closing = closing;
        this.federation = federation;
        this.transport = transport;
        this.eventBus = eventBus;
        this.changes = changes;
        this.shares = shares;
        this.soon = soon;
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(
                new ScheduledTask("finance-reimbursement-reports", Schedule.fixedDelay(SWEEP, SWEEP), this::sweep));
    }

    /**
     * Gives back what a partner station forwarded to an account or fund no longer shared with it, drops what it
     * forwarded before the partnership ended, and sends the queued steps on the same lane as every other run, so no
     * two runs send at once and the steps keep their order.
     */
    public void sweep() {
        try {
            giveBackUnshared();
            dropOrphans();
        } catch (RuntimeException e) {
            log.warn("The sweep of forwarded reimbursements failed: {}", e.getMessage());
        }
        reportSoon();
    }

    /**
     * Refuses a reimbursement whose receipt is larger than files travel with, before anything is asked of a partner
     * station.
     *
     * @param reimbursement the reimbursement
     */
    public void requireSendable(FinanceReimbursement reimbursement) {
        receiptOf(reimbursement);
    }

    private InvoiceView receiptOf(FinanceReimbursement reimbursement) {
        Integer invoiceId = reimbursement.invoiceId();
        if (invoiceId == null) throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
        var view = invoices.findView(reimbursement.stationId(), invoiceId)
                .orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
        if (view.sizeBytes() > FinanceFederationServer.MAX_FILE_BYTES) {
            throw FinanceRefusal.PARTNER_FILE_TOO_LARGE.raise();
        }
        return view;
    }

    /**
     * What forwarding a reimbursement sends: its receipt, held to the limit files travel with, and the member's name
     * and bank details, read as the reimbursement stands under the lock of its receipt.
     *
     * @param reimbursement the reimbursement as it stands now, not approved yet
     * @param fundId        the fund of the partner station's account it goes to, as that station names it, or null for
     *                      the account's first fund
     * @return what is sent
     */
    public RemoteReimbursementForward prepare(FinanceReimbursement reimbursement, @Nullable Integer fundId) {
        var view = receiptOf(reimbursement);
        byte[] data = payments.file(view, false).orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
        if (data.length > FinanceFederationServer.MAX_FILE_BYTES) throw FinanceRefusal.PARTNER_FILE_TOO_LARGE.raise();
        Integer memberId = reimbursement.memberId();
        var bank = memberId == null ? null : book.bankOf(memberId).orElse(null);
        return new RemoteReimbursementForward(
                reimbursement.id(),
                reimbursement.description(),
                reimbursement.amountCents(),
                reimbursement.memberName(),
                bank == null ? null : bank.iban(),
                bank == null ? null : bank.bic(),
                view.fileName(),
                view.mimeType(),
                Base64.getEncoder().encodeToString(data),
                fundId);
    }

    /**
     * Forwards a reimbursement to an account or fund a partner station shares with this one, synchronously: it fails
     * when the partner station does not take it. A recall of the same reimbursement still waiting in the queue for that
     * station goes first, so it never drops the copy this forward makes; the forward fails where it cannot be sent or
     * the partner station refuses it, as for a copy it approved meanwhile.
     *
     * @param session the caller, who sorts reimbursements and keeps the books of the account through the share
     * @param body    what is sent, as {@link #prepare} read it
     * @param target  the partner station's account as the caller reaches it
     */
    public void deliver(StationSession session, RemoteReimbursementForward body, FinancePartnerService.Reached target) {
        var waiting = reimbursements.pendingRecall(target.partner().id(), body.reimbursementId());
        if (waiting.isPresent()) {
            FederatedFinanceService.call(() -> {
                transport.deliver(
                        target.partner(), RemoteFinanceRoutes.RECALL_REIMBURSEMENT.at(body.reimbursementId()), null);
                return true;
            });
            reimbursements.forgetReport(waiting.get().id());
        }
        FederatedFinanceService.call(() -> {
            transport.deliver(
                    target.partner(),
                    RemoteFinanceRoutes.FORWARD_REIMBURSEMENT.at(
                            target.account().remoteUid()),
                    FederatedFinanceService.acting(session, body));
            return true;
        });
        log.info(
                "Forwarded reimbursement {} to partner {}",
                body.reimbursementId(),
                target.partner().id());
    }

    /**
     * Takes a reimbursement back from the partner station it is forwarded to, synchronously, before the member
     * changes or withdraws it or it is sorted elsewhere. Nothing is asked where it is not at a partner station. The
     * caller holds the lock of the receipt across this call on purpose, so steps on the reimbursement wait for it.
     *
     * @param actor         who takes it back
     * @param reimbursement the reimbursement as it stands now
     * @return whether the partner station took it back, which stays so even where the caller's step fails afterwards
     */
    public boolean recall(ChangeActor actor, FinanceReimbursement reimbursement) {
        Integer partnerId = reimbursement.partnerId();
        if (partnerId == null) return false;
        var partner = federation.findPartnerById(partnerId).orElse(null);
        if (partner == null) return false;
        FederatedFinanceService.call(() -> {
            transport.deliver(partner, RemoteFinanceRoutes.RECALL_REIMBURSEMENT.at(reimbursement.id()), null);
            return true;
        });
        Transactions.run(() -> {
            reimbursements.unassign(reimbursement.id());
            changes.record(actor, entry(reimbursement, ChangeAction.RECALLED));
        });
        log.info("Recalled reimbursement {} from partner {}", reimbursement.id(), partnerId);
        return true;
    }

    /**
     * Keeps a recall the partner station already carried out, for a step after it that failed and rolled the recall
     * back here: the reimbursement goes back to sorting in a transaction of its own. The recall is queued for the
     * partner station as well, since a partner station on this installation shared the failed transaction and took
     * its recall back with it; a partner station that dropped the copy already ignores it.
     *
     * @param actor         who took it back
     * @param reimbursement the reimbursement as it stood when it was recalled
     */
    public void keepRecall(ChangeActor actor, FinanceReimbursement reimbursement) {
        Integer partnerId = reimbursement.partnerId();
        Transactions.run(() -> {
            if (reimbursements.unassign(reimbursement.id())) {
                changes.record(actor, entry(reimbursement, ChangeAction.RECALLED));
            }
            if (partnerId != null) {
                reimbursements.addReport(partnerId, reimbursement.id(), ReimbursementStep.RECALLED, "");
            }
        });
        reportSoon();
    }

    /**
     * Queues the recall of a reimbursement at a partner station, for a forward that reached it while the step here
     * failed, so the partner station drops the copy once it can be told. It refuses that once it approved the
     * reimbursement and keeps it.
     *
     * @param partnerId this station's partner row of the station it reached
     * @param ref       the reimbursement here
     */
    public void queueRecall(int partnerId, int ref) {
        Transactions.run(() -> reimbursements.addReport(partnerId, ref, ReimbursementStep.RECALLED, ""));
        reportSoon();
    }

    /**
     * Takes in a reimbursement a partner station forwards to an account or fund shared with it to keep the books. It
     * lands assigned there, on the fund the partner station chose where the account is shared whole (a fund of the
     * account that is not archived), else on the shared fund, with the receipt in the inbox and the member as the
     * receipt's party, and its bookkeepers are told. A reimbursement that arrived before is answered as it stands, so a
     * forward sent again changes nothing.
     *
     * @param partnerId this station's partner row of the forwarding station
     * @param shared    the account or fund it is forwarded to
     * @param body      the reimbursement
     * @param data      the receipt's bytes
     * @param changedBy the partner's person who sorted it, as the change log records them
     */
    public void receive(
            int partnerId, SharedAccount shared, RemoteReimbursementForward body, byte[] data, ChangeActor changedBy) {
        boolean running = reimbursements
                .findByOrigin(partnerId, body.reimbursementId())
                .filter(found -> found.status() != ReimbursementStatus.REJECTED
                        && found.status() != ReimbursementStatus.WITHDRAWN)
                .isPresent();
        if (running) return;
        String description = Texts.strip(body.description());
        String name = Texts.strip(body.memberName());
        if (description.isEmpty() || name.isEmpty()) throw FinanceRefusal.REIMBURSEMENT_DESCRIPTION_MISSING.raise();
        if (description.length() > DESCRIPTION_LIMIT || name.length() > NAME_LIMIT) {
            throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        }
        if (body.amountCents() <= 0) throw FinanceRefusal.INVOICE_AMOUNT_NOT_POSITIVE.raise();
        FinanceAmounts.requireWithinLimit(body.amountCents());
        String iban = ibanOf(body.iban());
        String bic = Bic.checked(body.bic());
        var account = shared.account();
        int stationId = account.stationId();
        var fund = shared.fund();
        int fundId = fund != null ? fund.id() : access.fundOf(account.id(), body.fundId());
        var received = inbox.receive(
                stationId,
                new InvoiceArrival(
                        description,
                        body.fileName(),
                        body.mimeType(),
                        data,
                        Uploader.nobody(),
                        InvoiceDirection.INCOMING,
                        null,
                        null));
        var invoice = invoices.findById(received.id()).orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
        invoices.update(
                        invoice.id(),
                        InvoiceStatus.INBOX,
                        new InvoiceDraft(
                                InvoiceDirection.INCOMING,
                                account.id(),
                                null,
                                null,
                                null,
                                null,
                                invoice.invoiceNumber(),
                                invoice.invoiceDate(),
                                invoice.dueDate(),
                                body.amountCents(),
                                null,
                                null,
                                description,
                                fundId),
                        name)
                .orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
        int id = reimbursements.createForwarded(
                stationId,
                invoice.id(),
                description,
                body.amountCents(),
                account.id(),
                fundId,
                partnerId,
                body.reimbursementId(),
                iban,
                bic);
        changes.record(
                changedBy,
                ChangeEntry.of(stationId, ChangeSubject.REIMBURSEMENT, id, ChangeAction.ASSIGNED, description)
                        .on(account.id(), fundId));
        Transactions.afterCommit(() -> eventBus.publish(
                new ReimbursementAssigned(stationId, id, account.id(), fundId, null, name, description, null)));
        log.info("Took in reimbursement {} forwarded by partner {}", id, partnerId);
    }

    private static @Nullable String ibanOf(@Nullable String typed) {
        if (typed == null || typed.isBlank()) return null;
        return Iban.parse(typed)
                .orElseThrow(FinanceRefusal.IBAN_NOT_VALID::raise)
                .value();
    }

    /**
     * Takes back a reimbursement the partner station forwarded here, as it asks before its member changes or
     * withdraws it, it is sorted elsewhere or its member is deleted. One that never arrived or already ended is left
     * as it is; one approved here is refused, since it stays here as a booked record.
     *
     * @param partner   the partnership the recall came on
     * @param ref       the reimbursement at the partner station
     * @param changedBy the partner station as the change log records it
     */
    public void recallHere(ServingPartner partner, int ref, ChangeActor changedBy) {
        Transactions.run(() -> {
            var reimbursement = reimbursements
                    .findByOrigin(partner.partnerId(), ref)
                    .filter(found -> found.stationId() == partner.servingStationId())
                    .orElse(null);
            if (reimbursement == null) return;
            var status = reimbursement.status();
            if (status == ReimbursementStatus.APPROVED || status == ReimbursementStatus.PAID) {
                throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
            }
            if (status != ReimbursementStatus.ASSIGNED && status != ReimbursementStatus.SUBMITTED) return;
            end(reimbursement);
            changes.record(changedBy, entry(reimbursement, ChangeAction.RECALLED));
        });
        log.info("Partner {} recalled reimbursement {}", partner.partnerId(), ref);
    }

    /**
     * Gives a reimbursement a partner station forwarded here back to it before approving it: it ends here, and the
     * partner station sorts it again once told.
     *
     * @param actor         who gives it back
     * @param reimbursement the reimbursement, forwarded here and not approved yet
     */
    public void giveBack(ChangeActor actor, FinanceReimbursement reimbursement) {
        Transactions.run(() -> {
            end(reimbursement);
            reportStep(reimbursement, ReimbursementStep.RETURNED, "");
            changes.record(actor, entry(reimbursement, ChangeAction.RETURNED));
        });
    }

    /**
     * Gives back the reimbursements a partner station forwarded here that no share with it to keep the books covers any
     * more, as far as they are not approved yet; a share lowered to reading counts as ended. A reimbursement on a fund still shared on its own stays when the whole account stops
     * being shared. Approved ones stay here and are reported on while the partnership lasts.
     *
     * @param partnerId this station's partner row of the station a share ended with
     * @param actor     who ended the share
     */
    public void shareEnded(int partnerId, ChangeActor actor) {
        var shared = shares.sharedWith(partnerId);
        for (var reimbursement : reimbursements.forwardedHere()) {
            if (!Integer.valueOf(partnerId).equals(reimbursement.originPartnerId())) continue;
            giveBackUncovered(reimbursement, shared, actor);
        }
    }

    /** Gives back what no share covers any more, for a share that ended without its give-back running. */
    void giveBackUnshared() {
        var sharedByPartner = new HashMap<Integer, List<SharedAccount>>();
        for (var reimbursement : reimbursements.forwardedHere()) {
            Integer partnerId = reimbursement.originPartnerId();
            if (partnerId == null) continue;
            var shared = sharedByPartner.computeIfAbsent(partnerId, shares::sharedWith);
            giveBackUncovered(reimbursement, shared, ChangeActor.system("share ended"));
        }
    }

    private void giveBackUncovered(FinanceReimbursement reimbursement, List<SharedAccount> shared, ChangeActor actor) {
        if (reimbursement.status() != ReimbursementStatus.ASSIGNED || covered(reimbursement, shared)) return;
        try {
            giveBack(actor, reimbursement);
        } catch (RefusalResponse refused) {
            log.warn("Kept reimbursement {} after its share ended: {}", reimbursement.id(), refused.refusal());
        }
    }

    /** Whether a share that keeps the books still covers a reimbursement; one only to read does not. */
    private static boolean covered(FinanceReimbursement reimbursement, List<SharedAccount> shared) {
        Integer accountId = reimbursement.accountId();
        Integer fundId = reimbursement.fundId();
        return accountId != null
                && shared.stream()
                        .anyMatch(each -> each.level().books()
                                && each.account().id() == accountId
                                && coversFund(each.fundId(), fundId));
    }

    /** Whether a share reaches a fund: one without a fund reaches every fund of its account. */
    private static boolean coversFund(@Nullable Integer sharedFundId, @Nullable Integer fundId) {
        return sharedFundId == null || sharedFundId.equals(fundId);
    }

    /**
     * Queues a step of a reimbursement a partner station forwarded here, for that station; nothing for one filed here.
     * Rejecting it or paying it in full also removes the member's bank details.
     *
     * @param reimbursement the reimbursement
     * @param step          the step
     * @param reason        why it was rejected, empty otherwise
     */
    public void reportStep(FinanceReimbursement reimbursement, ReimbursementStep step, String reason) {
        Integer originRef = reimbursement.originRef();
        if (originRef == null) return;
        if (step == ReimbursementStep.PAID || step == ReimbursementStep.REJECTED) {
            reimbursements.clearPayee(reimbursement.id());
        }
        Integer origin = reimbursement.originPartnerId();
        if (origin == null) return;
        reimbursements.addReport(origin, originRef, step, reason);
        Transactions.afterCommit(this::reportSoon);
    }

    /**
     * Reports that the receipt of a reimbursement a partner station forwarded here was paid in full.
     *
     * @param invoiceId the invoice paid
     */
    public void receiptPaid(int invoiceId) {
        reimbursements
                .findByInvoice(invoiceId)
                .filter(FinanceReimbursement::fromPartner)
                .filter(found -> found.status() == ReimbursementStatus.PAID)
                .ifPresent(found -> Transactions.run(() -> reportStep(found, ReimbursementStep.PAID, "")));
    }

    /**
     * Reports that a payment of the receipt of a reimbursement a partner station forwarded here was taken back, so it
     * waits for payment again; the partner station then shows it approved, not paid.
     *
     * @param invoiceId the invoice whose payment was undone
     */
    public void receiptUnpaid(int invoiceId) {
        reimbursements
                .findByInvoice(invoiceId)
                .filter(FinanceReimbursement::fromPartner)
                .filter(found -> found.status() == ReimbursementStatus.APPROVED)
                .ifPresent(found -> Transactions.run(() -> reportStep(found, ReimbursementStep.UNPAID, "")));
    }

    /**
     * Takes a step the partner station reports of a reimbursement this station forwarded to it: approved and paid show
     * on the reimbursement and reach the member, a rejection ends it here with the reason, and one given back goes back
     * to sorting.
     *
     * @param partner   the partnership the report came on
     * @param ref       the reimbursement here
     * @param report    the step
     * @param changedBy the partner station as the change log records it
     */
    public void applyReport(ServingPartner partner, int ref, RemoteReimbursementReport report, ChangeActor changedBy) {
        var reimbursement = reimbursements
                .findById(partner.servingStationId(), ref)
                .filter(found -> Integer.valueOf(partner.partnerId()).equals(found.partnerId()))
                .orElseThrow(FinanceRefusal.REIMBURSEMENT_NOT_HERE::raise);
        var step = Objects.requireNonNull(report.step(), "the report names its step");
        switch (step) {
            case APPROVED, PAID -> progressed(reimbursement, step);
            case UNPAID -> unpaid(reimbursement);
            case REJECTED -> rejected(reimbursement, Texts.strip(report.reason()), changedBy);
            case RETURNED ->
                Transactions.run(() -> {
                    if (reimbursements.unassign(reimbursement.id())) {
                        changes.record(changedBy, entry(reimbursement, ChangeAction.RETURNED));
                    }
                });
            case RECALLED -> throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
        }
        log.info("Partner {} reported reimbursement {} {}", partner.partnerId(), ref, step);
    }

    /**
     * Shows a step forward the partner station reported. Approved never takes a paid reimbursement back; only the
     * report of an undone payment does.
     */
    private void progressed(FinanceReimbursement reimbursement, ReimbursementStep step) {
        var state = step == ReimbursementStep.PAID ? ReimbursementStatus.PAID : ReimbursementStatus.APPROVED;
        var before = reimbursement.remoteState();
        if (before == state || before == ReimbursementStatus.PAID) return;
        if (!reimbursements.setRemoteState(reimbursement.id(), state)) return;
        Integer memberId = reimbursement.memberId();
        if (memberId == null) return;
        eventBus.publish(new ForwardedReimbursementMoved(
                reimbursement.stationId(),
                reimbursement.id(),
                memberId,
                reimbursement.description(),
                state == ReimbursementStatus.PAID));
    }

    private void unpaid(FinanceReimbursement reimbursement) {
        if (reimbursement.remoteState() != ReimbursementStatus.PAID) return;
        reimbursements.setRemoteState(reimbursement.id(), ReimbursementStatus.APPROVED);
    }

    private void rejected(FinanceReimbursement reimbursement, String reason, ChangeActor changedBy) {
        String text = reason.length() > REASON_LIMIT ? reason.substring(0, REASON_LIMIT) : reason;
        Transactions.run(() -> {
            closing.close(reimbursement, ReimbursementOutcome.REJECTED, text, Set.of(InvoiceStatus.INBOX));
            changes.record(changedBy, entry(reimbursement, ChangeAction.REJECTED));
        });
        Integer memberId = reimbursement.memberId();
        if (memberId != null) {
            eventBus.publish(new ReimbursementRejected(
                    reimbursement.stationId(), reimbursement.id(), memberId, reimbursement.description(), text));
        }
    }

    /** Ends a reimbursement forwarded here without paying it, with its receipt and the member's bank details. */
    private void end(FinanceReimbursement reimbursement) {
        closing.close(reimbursement, ReimbursementOutcome.WITHDRAWN, "", Set.of(InvoiceStatus.INBOX));
        reimbursements.clearPayee(reimbursement.id());
    }

    /** Drops what partner stations forwarded here and nobody approved before the partnership ended. */
    void dropOrphans() {
        for (var reimbursement : reimbursements.orphaned()) {
            if (reimbursement.status() != ReimbursementStatus.ASSIGNED) continue;
            try {
                Transactions.run(() -> {
                    end(reimbursement);
                    changes.record(
                            ChangeActor.system("partnership ended"), entry(reimbursement, ChangeAction.WITHDRAWN));
                });
                log.info("Dropped reimbursement {} of a partnership that ended", reimbursement.id());
            } catch (RefusalResponse refused) {
                log.warn(
                        "Kept reimbursement {} of a partnership that ended: {}", reimbursement.id(), refused.refusal());
            }
        }
    }

    /** Sends the queued steps soon, as after a step, rather than waiting for the sweep. */
    public void reportSoon() {
        soon.accept(this::report);
    }

    /**
     * Sends every queued step to its partner station, in the order they happened, and forgets the ones delivered. A
     * step the other station cannot place any more is forgotten; any other failure keeps it and every later step to
     * that partner station for the next sweep, so no step overtakes an earlier one.
     */
    public void report() {
        var held = new HashSet<Integer>();
        for (var report : reimbursements.pendingReports()) {
            if (held.contains(report.partnerId())) continue;
            if (send(report)) reimbursements.forgetReport(report.id());
            else held.add(report.partnerId());
        }
    }

    private boolean send(ReimbursementReport report) {
        var partner = federation.findPartnerById(report.partnerId());
        if (partner.isEmpty()) return true;
        try {
            if (report.step() == ReimbursementStep.RECALLED) {
                transport.deliver(partner.get(), RemoteFinanceRoutes.RECALL_REIMBURSEMENT.at(report.ref()), null);
            } else {
                transport.deliver(
                        partner.get(),
                        RemoteFinanceRoutes.REPORT_REIMBURSEMENT.at(report.ref()),
                        new RemoteReimbursementReport(report.step(), report.reason()));
            }
            return true;
        } catch (RefusalResponse e) {
            if (e.refusal() == FinanceRefusal.REIMBURSEMENT_NOT_HERE
                    || e.refusal() == FinanceRefusal.REIMBURSEMENT_STATE_LOCKED) {
                log.warn(
                        "Partner {} could not place step {} of reimbursement {}: {}",
                        report.partnerId(),
                        report.step(),
                        report.ref(),
                        e.refusal());
                return true;
            }
            log.info(
                    "Could not tell partner {} of reimbursement {} yet: {}",
                    report.partnerId(),
                    report.ref(),
                    e.getMessage());
            return false;
        } catch (RuntimeException e) {
            log.info(
                    "Could not tell partner {} of reimbursement {} yet: {}",
                    report.partnerId(),
                    report.ref(),
                    e.getMessage());
            return false;
        }
    }

    private static ChangeEntry entry(FinanceReimbursement reimbursement, ChangeAction action) {
        return ChangeEntry.of(
                        reimbursement.stationId(),
                        ChangeSubject.REIMBURSEMENT,
                        reimbursement.id(),
                        action,
                        reimbursement.description())
                .on(reimbursement.accountId(), reimbursement.fundId())
                .about(reimbursement.memberId());
    }
}
