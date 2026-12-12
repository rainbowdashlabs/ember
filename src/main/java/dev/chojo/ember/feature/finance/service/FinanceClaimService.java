/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.ClaimDirection;
import dev.chojo.ember.feature.finance.entity.ClaimReleaseKind;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.InvoiceClaimState;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pays claims and takes their payments back: the one place that locks a claim, checks that it is open and that a
 * payment stays within what is still owed, books the payment with the claim's account, fund, category, party and
 * purpose, links it, and records it in the change log. Owners such as dues call it and keep only what is their own.
 * A payment or undo of a partner station's copy queues its report to that station in the same transaction.
 *
 * <p>The account lock serialises every change on an account; under it the claim is locked, so two payments never
 * both take what is left.
 */
@Singleton
public class FinanceClaimService {
    private static final Logger log = LoggerFactory.getLogger(FinanceClaimService.class);

    private final FinanceClaimRepository claims;
    private final FinanceBookingService bookings;
    private final FinanceChangeLog changes;
    private final StationRepository stations;
    private final FinanceInvoiceRepository invoices;

    /**
     * Creates the service.
     *
     * @param claims   the claims
     * @param bookings the bookings, which payments are
     * @param changes  the change log
     * @param stations the stations, for the day it is there
     * @param invoices the invoices, whose claims other features read
     */
    @Inject
    public FinanceClaimService(
            FinanceClaimRepository claims,
            FinanceBookingService bookings,
            FinanceChangeLog changes,
            StationRepository stations,
            FinanceInvoiceRepository invoices) {
        this.claims = claims;
        this.bookings = bookings;
        this.changes = changes;
        this.stations = stations;
        this.invoices = invoices;
    }

    /**
     * Where an outgoing invoice of a station stands, for the feature that issued it: what it bills, what was paid,
     * the open rest, the state of its claim and whether it was cancelled. It checks no bookkeeping right; the
     * calling feature decides by its own rights who sees it, and gets nothing about the recipient or the bookings.
     *
     * @param stationId the station the caller acts for
     * @param invoiceId the invoice
     * @return where it stands, empty where it is no outgoing invoice of that station
     */
    public Optional<InvoiceClaimState> stateOfInvoice(int stationId, int invoiceId) {
        return outgoing(stationId, invoiceId).flatMap(invoice -> claims.findById(invoice.claimId())
                .map(claim -> new InvoiceClaimState(
                        invoice.id(),
                        Objects.requireNonNullElse(claim.amountCents(), 0L),
                        claim.paidCents(),
                        claim.openCents(),
                        claim.state(),
                        invoice.status() == InvoiceStatus.CANCELLED)));
    }

    /**
     * One claim.
     *
     * @param claimId the claim
     * @return the claim
     */
    public FinanceClaim byId(int claimId) {
        return claims.findById(claimId).orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
    }

    /**
     * The claim a dues entry owns.
     *
     * @param entryId the entry
     * @return the claim
     */
    public FinanceClaim ofDuesEntry(int entryId) {
        return claims.findByDuesEntry(entryId).orElseThrow(FinanceRefusal.DUES_ENTRY_NOT_HERE::raise);
    }

    /**
     * The claim an outgoing invoice of a station bills while the invoice is not cancelled, which the feature that
     * issued it draws a payment code for with {@link InvoicePaymentCodes#codeForReceivable(FinanceClaim)}. Like
     * {@link #stateOfInvoice(int, int)} it checks no bookkeeping right.
     *
     * @param stationId the station the caller acts for
     * @param invoiceId the invoice
     * @return the claim, empty where it is no outgoing invoice of that station or it was cancelled
     */
    public Optional<FinanceClaim> ofOutgoingInvoice(int stationId, int invoiceId) {
        return outgoing(stationId, invoiceId)
                .filter(invoice -> invoice.status() != InvoiceStatus.CANCELLED)
                .flatMap(invoice -> claims.findById(invoice.claimId()));
    }

    private Optional<FinanceInvoice> outgoing(int stationId, int invoiceId) {
        return invoices.findById(invoiceId)
                .filter(invoice -> invoice.stationId() == stationId)
                .filter(invoice -> invoice.direction() == InvoiceDirection.OUTGOING);
    }

    /**
     * Books a payment on an open claim, on the account whose books the caller keeps.
     *
     * @param actor       who pays
     * @param account     the claim's account, whose books the caller keeps
     * @param claimId     the claim, on that account
     * @param amountCents what is paid, everything still owed when left out
     * @param paidOn      the day the money moved, the station's today when left out
     * @param purpose     what the statement shows, the claim's purpose when left out
     * @return the booking that paid it
     */
    public FinanceBooking payOn(
            ChangeActor actor,
            ReadableAccount account,
            int claimId,
            @Nullable Long amountCents,
            @Nullable LocalDate paidOn,
            @Nullable String purpose) {
        if (!account.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        int accountId = account.account().id();
        return Transactions.call(() -> {
            bookings.lockAccount(accountId);
            claims.lock(claimId);
            var claim = claims.findById(claimId).orElseThrow(FinanceRefusal.DUES_ENTRY_NOT_HERE::raise);
            boolean invoice = claim.invoiceId() != null;
            if (!Objects.equals(claim.accountId(), accountId)) {
                throw (invoice ? FinanceRefusal.INVOICE_NOT_HERE : FinanceRefusal.DUES_ENTRY_NOT_HERE).raise();
            }
            if (claim.state() != ClaimState.OPEN) {
                throw (invoice ? FinanceRefusal.INVOICE_NOT_PAYABLE : FinanceRefusal.DUES_NOT_OPEN).raise();
            }
            long amount = amountCents == null ? claim.openCents() : amountCents;
            if (amount <= 0) throw FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE.raise();
            if (amount > claim.openCents()) throw FinanceRefusal.DUES_OVERPAID.raise();
            String text = purpose == null || purpose.isBlank() ? claim.purpose() : purpose;
            Integer memberId = claim.memberId();
            var draft = new BookingDraft(
                    paidOn == null ? today(claim.stationId()) : paidOn,
                    claim.direction() == ClaimDirection.PAYABLE ? -amount : amount,
                    claim.categoryId(),
                    claim.counterpartyId(),
                    memberId,
                    memberId == null ? claim.partyName() : null,
                    text,
                    claim.fundId());
            var booking = claim.invoiceId() == null
                    ? bookings.createForPlan(account, draft, actor)
                    : bookings.createForInvoice(account, draft, actor);
            claims.addPayment(booking.id(), claim.id());
            if (claim.originPartnerId() != null) {
                claims.addReport(
                        claim.id(), booking.id(), new FinanceClaimRepository.Paid(amount, booking.bookedOn()), false);
            }
            changes.record(
                    actor,
                    claimEntry(claim, ChangeAction.PAID)
                            .fields(
                                    null,
                                    Map.of(
                                            "amountCents",
                                            amount,
                                            "bookedOn",
                                            booking.bookedOn().toString())));
            log.info("Booked {} as a payment of claim {}", booking.id(), claim.id());
            return booking;
        });
    }

    /**
     * Takes back a payment of a claim by removing its booking. Like every removal it is refused in a closed year and
     * for a donation a receipt confirms.
     *
     * @param actor     who undoes it
     * @param claim     the claim
     * @param bookingId the booking that paid it
     */
    public void undoOn(ChangeActor actor, FinanceClaim claim, int bookingId) {
        Transactions.run(() -> {
            Integer accountId = claim.accountId();
            if (accountId != null) bookings.lockAccount(accountId);
            boolean paysIt = claims.claimPaidBy(bookingId)
                    .filter(found -> found == claim.id())
                    .isPresent();
            if (!paysIt) throw FinanceRefusal.BOOKING_NOT_HERE.raise();
            var paid = claims.paymentOf(bookingId).orElseThrow(FinanceRefusal.BOOKING_NOT_HERE::raise);
            bookings.removePayment(bookingId, actor);
            if (claim.originPartnerId() != null) claims.addReport(claim.id(), bookingId, paid, true);
            changes.record(
                    actor, claimEntry(claim, ChangeAction.PAYMENT_UNDONE).fields(Map.of("bookingId", bookingId), null));
        });
        log.info("Undid payment {} of claim {}", bookingId, claim.id());
    }

    /**
     * Lets an open claim go, whatever was paid on it so far; the money paid stays booked. An issued invoice that
     * bills it is cancelled, so a claim owed again gets a new invoice rather than the cancelled one back.
     *
     * @param actor who lets it go
     * @param claim the claim
     * @param kind  why
     * @param note  the reason shown, empty for none
     */
    public void release(ChangeActor actor, FinanceClaim claim, ClaimReleaseKind kind, String note) {
        Transactions.run(() -> {
            var current = locked(claim);
            if (current.state() != ClaimState.OPEN) throw FinanceRefusal.DUES_NOT_OPEN.raise();
            claims.release(current.id(), kind, note);
            claims.cancelBilling(current.id());
            changes.record(
                    actor,
                    claimEntry(current, ChangeAction.RELEASED)
                            .fields(null, Map.of("kind", kind.name(), "reason", note)));
        });
        log.info("Let claim {} go as {}", claim.id(), kind);
    }

    /**
     * Owes a claim that was let go again. An invoice cancelled when it was let go stays cancelled.
     *
     * @param actor who takes it back
     * @param claim the claim
     */
    public void reopen(ChangeActor actor, FinanceClaim claim) {
        Transactions.run(() -> {
            var current = locked(claim);
            if (current.state() != ClaimState.RELEASED) throw FinanceRefusal.DUES_NOT_OPEN.raise();
            claims.release(current.id(), null, "");
            changes.record(actor, claimEntry(current, ChangeAction.REOPENED));
        });
        log.info("Owe claim {} again", claim.id());
    }

    /**
     * Sets what is owed on a claim: never below what was paid on it, and not while an issued invoice bills it.
     *
     * @param actor       who changes it
     * @param claim       the claim
     * @param amountCents what is owed in full
     */
    public void changeAmount(ChangeActor actor, FinanceClaim claim, long amountCents) {
        Transactions.run(() -> {
            var current = locked(claim);
            if (Objects.equals(current.amountCents(), amountCents)) return;
            if (claims.billed(current.id())) throw FinanceRefusal.DUES_INVOICE_EXISTS.raise();
            if (amountCents < current.paidCents()) throw FinanceRefusal.DUES_BELOW_PAID.raise();
            claims.setAmount(current.id(), amountCents);
            changes.record(
                    actor,
                    claimEntry(current, ChangeAction.CHANGED)
                            .fields(Map.of("amountCents", current.amountCents()), Map.of("amountCents", amountCents)));
        });
    }

    /** Locks the claim's account and the claim, and reads it again. */
    private FinanceClaim locked(FinanceClaim claim) {
        Integer accountId = claim.accountId();
        if (accountId != null) bookings.lockAccount(accountId);
        claims.lock(claim.id());
        return claims.findById(claim.id()).orElseThrow(FinanceRefusal.DUES_ENTRY_NOT_HERE::raise);
    }

    private LocalDate today(int stationId) {
        return StationFormat.today(stations.findById(stationId).orElse(null));
    }

    private static ChangeEntry claimEntry(FinanceClaim claim, ChangeAction action) {
        String label = claim.reference() == null ? claim.label() : claim.reference() + " " + claim.label();
        return ChangeEntry.of(claim.stationId(), ChangeSubject.CLAIM, claim.id(), action, label.strip())
                .on(claim.accountId(), claim.fundId())
                .about(claim.memberId());
    }
}
