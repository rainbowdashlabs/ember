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
import dev.chojo.ember.event.events.ReimbursementRejected;
import dev.chojo.ember.event.events.ReimbursementSubmitted;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.service.DocumentDoor;
import dev.chojo.ember.feature.documents.service.DocumentIntake;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceOverview.FinanceOverviewReimbursements;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.InvoiceArrival;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReimbursementOutcome;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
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
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Reimbursements: a member asks for money they laid out for the station back.
 *
 * <p>The receipt is kept as an incoming invoice with the member as its payee, in the inbox or on the account the
 * member suggests. The reimbursement follows its receipt: approving it puts the receipt on an account with a
 * category and lets the invoice out of the inbox, paying it pays the invoice. That is why its status is read off
 * the invoice while it runs, and why undoing the payment of the receipt brings it back to approved without any
 * step of its own. Rejecting and withdrawing let the receipt go, since nothing was booked on it, and keep the
 * reimbursement with what was asked and, for a rejection, the reason.
 *
 * <p>The member reads their own reimbursements and changes or withdraws one while it is submitted. Everybody else
 * reads one exactly where they read its receipt: on its account, or in the inbox for whoever sorts it.
 */
@Singleton
public class FinanceReimbursementService {
    private static final Logger log = LoggerFactory.getLogger(FinanceReimbursementService.class);
    private static final int DESCRIPTION_LIMIT = 200;
    private static final int REASON_LIMIT = 2000;
    private static final int OVERVIEW_LIMIT = 5;

    private final FinanceReimbursementRepository reimbursements;
    private final FinanceInvoiceRepository invoices;
    private final FinanceInvoicePaymentService payments;
    private final FinanceAccessService access;
    private final FinanceCategoryRepository categories;
    private final PayeeNames payees;
    private final ReimbursementClosing closing;
    private final DocumentIntake intake;
    private final InvoiceInbox inbox;
    private final ReimbursementHandlers handlers;
    private final DomainEventBus eventBus;
    private final FinanceChangeLog changes;

    @Inject
    public FinanceReimbursementService(
            FinanceReimbursementRepository reimbursements,
            FinanceInvoiceRepository invoices,
            FinanceInvoicePaymentService payments,
            FinanceAccessService access,
            FinanceCategoryRepository categories,
            PayeeNames payees,
            ReimbursementClosing closing,
            DocumentIntake intake,
            InvoiceInbox inbox,
            ReimbursementHandlers handlers,
            DomainEventBus eventBus,
            FinanceChangeLog changes) {
        this.reimbursements = reimbursements;
        this.invoices = invoices;
        this.payments = payments;
        this.access = access;
        this.categories = categories;
        this.payees = payees;
        this.closing = closing;
        this.intake = intake;
        this.inbox = inbox;
        this.handlers = handlers;
        this.eventBus = eventBus;
        this.changes = changes;
    }

    /**
     * The reimbursements the caller asked for.
     *
     * @param session the caller
     * @return the reimbursements, the newest first
     */
    public List<FinanceReimbursement> own(StationSession session) {
        return reimbursements.findByMember(session.stationId(), session.member().id());
    }

    /**
     * The running and paid reimbursements whose receipts the caller reads, for paying them out.
     *
     * @param session the caller
     * @return the reimbursements, the newest first
     */
    public List<FinanceReimbursement> handled(StationSession session) {
        var handles = handling(session);
        return reimbursements.findByStation(session.stationId()).stream()
                .filter(handles)
                .toList();
    }

    /**
     * The running reimbursements the caller handles, for the overview: how many wait to be approved or paid, what
     * they come to, and the ones filed first.
     *
     * @param session the caller
     * @return the open reimbursements, none for a caller who handles none
     */
    public FinanceOverviewReimbursements open(StationSession session) {
        var open = handled(session).stream()
                .filter(reimbursement -> reimbursement.status() == ReimbursementStatus.SUBMITTED
                        || reimbursement.status() == ReimbursementStatus.APPROVED)
                .sorted(Comparator.comparing(FinanceReimbursement::createdAt).thenComparing(FinanceReimbursement::id))
                .toList();
        long total = open.stream().mapToLong(FinanceReimbursement::amountCents).sum();
        return new FinanceOverviewReimbursements(
                open.size(), total, open.stream().limit(OVERVIEW_LIMIT).toList());
    }

    /**
     * Whether the caller reads a reimbursement of their station: their own, or one they handle.
     *
     * @param session       the caller
     * @param reimbursement the reimbursement, of the caller's station
     * @return true when it is theirs to read
     */
    public boolean reads(StationSession session, FinanceReimbursement reimbursement) {
        return ownedBy(reimbursement, session) || handling(session).test(reimbursement);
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
     * Files a reimbursement: keeps the receipt as an incoming invoice with the caller as its payee and the
     * amount set, in the inbox or on the account suggested.
     *
     * @param session     the caller, who laid the money out
     * @param file        the receipt, or null where the request carried none
     * @param description what the money was laid out for
     * @param amountCents the amount asked back
     * @param accountId   the account the caller thinks it is paid from, or null
     * @return the reimbursement
     */
    public FinanceReimbursement submit(
            StationSession session,
            @Nullable UploadedFile file,
            @Nullable String description,
            long amountCents,
            @Nullable Integer accountId) {
        int stationId = session.stationId();
        int memberId = session.member().id();
        String text = checkedDescription(description);
        requireAmount(amountCents);
        requireSuggestable(session, accountId, null);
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
                            receiptDraft(invoice, accountId, amountCents, text, memberId),
                            memberName)
                    .orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
            return reimbursements.create(stationId, memberId, invoice.id(), accountId, text, amountCents);
        });
        Transactions.afterCommit(() -> eventBus.publish(
                new ReimbursementSubmitted(stationId, id, accountId, memberId, memberName, text, amountCents)));
        log.info("Member {} filed reimbursement {} at station {}", memberId, id, stationId);
        return reimbursements.findById(stationId, id).orElseThrow(FinanceRefusal.REIMBURSEMENT_NOT_HERE::raise);
    }

    /**
     * Changes a submitted reimbursement, and its receipt with it. The account suggested moves the receipt only while
     * it is on no account or still on the one the member suggested before, so an account somebody sorting the inbox
     * chose stays.
     *
     * @param session       the caller, who filed it
     * @param reimbursement the reimbursement, already checked by {@link FinanceReimbursementGuards}
     * @param description   what the money was laid out for
     * @param amountCents   the amount asked back
     * @param accountId     the account the caller thinks it is paid from, or null
     * @return the reimbursement
     */
    public FinanceReimbursement update(
            StationSession session,
            FinanceReimbursement reimbursement,
            @Nullable String description,
            long amountCents,
            @Nullable Integer accountId) {
        requireOwn(session, reimbursement);
        requireStatus(reimbursement, ReimbursementStatus.SUBMITTED);
        String text = checkedDescription(description);
        requireAmount(amountCents);
        Integer suggested = reimbursement.suggestedAccountId();
        requireSuggestable(session, accountId, suggested);
        int invoiceId = receiptIdOf(reimbursement);
        Transactions.run(() -> {
            var invoice = invoices.lock(invoiceId)
                    .filter(found -> found.status() == InvoiceStatus.INBOX)
                    .orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
            if (!reimbursements.update(reimbursement.id(), accountId, text, amountCents)) {
                throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
            }
            Integer onAccount = invoice.accountId();
            boolean followsMember = onAccount == null || onAccount.equals(suggested);
            var draft = receiptDraft(
                    invoice,
                    followsMember ? accountId : onAccount,
                    amountCents,
                    text,
                    session.member().id());
            invoices.update(invoice.id(), InvoiceStatus.INBOX, draft, invoice.counterpartyName())
                    .orElseThrow(FinanceRefusal.REIMBURSEMENT_STATE_LOCKED::raise);
        });
        return reread(session, reimbursement.id());
    }

    /**
     * Takes back a submitted reimbursement. Its receipt goes with it, since nothing was booked on it.
     *
     * @param session       the caller, who filed it
     * @param reimbursement the reimbursement, already checked by {@link FinanceReimbursementGuards}
     */
    public void withdraw(StationSession session, FinanceReimbursement reimbursement) {
        requireOwn(session, reimbursement);
        requireStatus(reimbursement, ReimbursementStatus.SUBMITTED);
        Transactions.run(() -> {
            closing.close(reimbursement, ReimbursementOutcome.WITHDRAWN, "", Set.of(InvoiceStatus.INBOX));
            changes.record(ChangeActor.of(session), reimbursementEntry(reimbursement, ChangeAction.WITHDRAWN));
        });
        log.info("Member {} withdrew reimbursement {}", session.member().id(), reimbursement.id());
    }

    /**
     * Approves a submitted reimbursement: puts its receipt on an account with a category and lets the invoice out
     * of the inbox, so it waits for payment.
     *
     * @param session       the caller, who keeps the books of that account
     * @param reimbursement the reimbursement, already checked by {@link FinanceReimbursementGuards}
     * @param accountId     the account it is paid from
     * @param categoryId    what the money was for, a category of spending or of both directions
     * @param amountCents   the amount the caller saw when approving; a reimbursement asking for another one by now
     *                      is refused
     * @return the reimbursement
     */
    public FinanceReimbursement approve(
            StationSession session,
            FinanceReimbursement reimbursement,
            int accountId,
            int categoryId,
            long amountCents) {
        return approve(session, reimbursement, accountId, null, categoryId, amountCents);
    }

    /**
     * Approves a reimbursement on an account and one fund of it: its receipt is checked and waits for payment from that
     * fund, the account's first fund when none is named.
     *
     * @param session       the caller, who keeps the books of the account
     * @param reimbursement the reimbursement, still submitted
     * @param accountId     the account it is paid from
     * @param fundId        the fund of the account it is paid from, or null for the first fund
     * @param categoryId    what the money was for
     * @param amountCents   the amount the caller saw
     * @return the reimbursement
     */
    public FinanceReimbursement approve(
            StationSession session,
            FinanceReimbursement reimbursement,
            int accountId,
            @Nullable Integer fundId,
            int categoryId,
            long amountCents) {
        requireStatus(reimbursement, ReimbursementStatus.SUBMITTED);
        requireNotOwn(session, reimbursement);
        var account = access.requireBookkeeper(session, accountId);
        if (account.archived()) throw FinanceRefusal.ACCOUNT_ARCHIVED.raise();
        Integer placed = access.fundOf(accountId, fundId);
        int invoiceId = receiptIdOf(reimbursement);
        var category = categories
                .findById(categoryId)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.CATEGORY_NOT_HERE::raise);
        if (!InvoiceDirection.INCOMING.fits(category.direction())) {
            throw FinanceRefusal.INVOICE_CATEGORY_DIRECTION.raise();
        }
        if (category.archived()) throw FinanceRefusal.BOOKING_CATEGORY_ARCHIVED.raise();
        Transactions.run(() -> {
            var invoice = invoices.lock(invoiceId)
                    .filter(found -> found.status() == InvoiceStatus.INBOX)
                    .filter(found -> Long.valueOf(amountCents).equals(found.amountCents()))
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
            changes.record(
                    ChangeActor.of(session),
                    reimbursementEntry(reimbursement, ChangeAction.APPROVED).on(accountId, placed));
        });
        Transactions.afterCommit(() -> eventBus.publish(new FinanceInvoiceApproved(session.stationId(), invoiceId)));
        log.info("Approved reimbursement {} on account {}", reimbursement.id(), accountId);
        return reread(session, reimbursement.id());
    }

    /**
     * Turns down a submitted or approved reimbursement, with a reason the member sees. Its receipt goes, since
     * nothing was booked on it.
     *
     * @param session       the caller, who handles it and is not its member
     * @param reimbursement the reimbursement, already checked by {@link FinanceReimbursementGuards}
     * @param reason        why it is turned down
     */
    public void reject(StationSession session, FinanceReimbursement reimbursement, @Nullable String reason) {
        var status = reimbursement.status();
        if (status != ReimbursementStatus.SUBMITTED && status != ReimbursementStatus.APPROVED) {
            throw FinanceRefusal.REIMBURSEMENT_STATE_LOCKED.raise();
        }
        if (reimbursement.paidCents() > 0) throw FinanceRefusal.CLAIM_HAS_PAYMENTS.raise();
        requireNotOwn(session, reimbursement);
        String text = Texts.strip(reason);
        if (text.isEmpty()) throw FinanceRefusal.REJECT_REASON_MISSING.raise();
        if (text.length() > REASON_LIMIT) throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        if (!handling(session).test(reimbursement)) throw FinanceRefusal.INVOICE_NOT_YOURS.raise();
        Transactions.run(() -> {
            closing.close(
                    reimbursement,
                    ReimbursementOutcome.REJECTED,
                    text,
                    Set.of(InvoiceStatus.INBOX, InvoiceStatus.OPEN));
            changes.record(ChangeActor.of(session), reimbursementEntry(reimbursement, ChangeAction.REJECTED));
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
                .on(reimbursement.accountId(), null)
                .about(reimbursement.memberId());
    }

    /**
     * Pays an approved reimbursement by paying its receipt invoice.
     *
     * @param session       the caller, who keeps the books of the receipt's account and is not its member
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
     * The receipt as the reimbursement sets it: the member as payee, the amount they asked back and their text.
     * What was read from the receipt stays where it fits, the number and dates, and the VAT while it is no more
     * than the amount asked back.
     */
    private InvoiceDraft receiptDraft(
            FinanceInvoice invoice, @Nullable Integer accountId, long amountCents, String text, int memberId) {
        Long vat = invoice.vatCents();
        boolean vatFits = vat != null && vat <= amountCents;
        return new InvoiceDraft(
                InvoiceDirection.INCOMING,
                accountId,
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
                Objects.equals(accountId, invoice.accountId()) ? invoice.fundId() : null);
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

    /**
     * Refuses an account a member may not suggest: one they do not read, which covers every account of another
     * station, or an archived one they did not suggest before. The bookkeeper decides when approving.
     */
    private void requireSuggestable(
            StationSession session, @Nullable Integer accountId, @Nullable Integer suggestedBefore) {
        if (accountId == null) return;
        var account = access.requireReadable(session, accountId).account();
        if (account.archived() && !accountId.equals(suggestedBefore)) throw FinanceRefusal.ACCOUNT_ARCHIVED.raise();
    }

    /** Which reimbursements of the caller's station they handle, with the receipt still there. */
    private Predicate<FinanceReimbursement> handling(StationSession session) {
        var actor = access.actorOf(session);
        var bookkeepers = handlers.bookkeepers(session.stationId());
        return reimbursement -> reimbursement.invoiceId() != null
                && ReimbursementHandlers.handles(
                        actor, bookkeepers, reimbursement.accountId(), reimbursement.memberId());
    }

    /** A reimbursement the caller just acted on, as they read it now. */
    private FinanceReimbursement reread(StationSession session, int id) {
        return reimbursements
                .findById(session.stationId(), id)
                .filter(found -> reads(session, found))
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
     * The receipt of a reimbursement with its bytes.
     *
     * @param view the receipt invoice with its file
     * @param data the file's bytes
     */
    public record ReceiptFile(InvoiceView view, byte[] data) {}
}
