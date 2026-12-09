/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.ClaimAction;
import dev.chojo.ember.feature.finance.entity.ClaimView;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * The claims of an account as one list, whoever owns them, and paying and taking back their payments through their
 * owner, so dues, invoices and a partner station's copied dues do what they do on a payment anywhere: dues notify
 * their member, an invoice paid in full gets its stamp, a reimbursement's receipt keeps its second person, and a
 * copy is reported to its partner station.
 *
 * <p>Who reaches a claim follows its owner: dues and copies on the account and fund the caller reads, an invoice as
 * the caller reads it, and for paying, the invoices the caller may pay, which leaves out the receipt of one's own
 * reimbursement.
 */
@Singleton
public class FinanceClaimPayments {
    private final FinanceClaimRepository claims;
    private final FinanceInvoiceService invoices;
    private final FinanceInvoicePaymentService payments;
    private final FinanceDuesRepository dues;
    private final FinanceDuesService duesService;
    private final FinancePartnerClaimService partnerClaims;
    private final FinanceBookingRepository bookings;

    /**
     * Creates the service.
     *
     * @param claims        the claims
     * @param invoices      the invoices, for what the caller reads and pays
     * @param payments      the payments of invoices
     * @param dues          the dues entries
     * @param duesService   the payments of dues
     * @param partnerClaims the payments of partner stations' copied dues
     * @param bookings      the bookings, for the closed years whose payments stay
     */
    @Inject
    public FinanceClaimPayments(
            FinanceClaimRepository claims,
            FinanceInvoiceService invoices,
            FinanceInvoicePaymentService payments,
            FinanceDuesRepository dues,
            FinanceDuesService duesService,
            FinancePartnerClaimService partnerClaims,
            FinanceBookingRepository bookings) {
        this.claims = claims;
        this.bookings = bookings;
        this.invoices = invoices;
        this.payments = payments;
        this.dues = dues;
        this.duesService = duesService;
        this.partnerClaims = partnerClaims;
    }

    /**
     * The open claims of an account the caller may pay: every dues claim and copy in the caller's reach, and the
     * claims of the invoices the caller may pay.
     *
     * @param actor   the caller
     * @param account the account as the caller reads it
     * @return the claims, the one due first first
     */
    public List<FinanceClaim> openOn(FinanceActor actor, ReadableAccount account) {
        var payable = payable(actor, account).stream().map(FinanceInvoice::id).collect(Collectors.toSet());
        return claims.openOn(account.account().id()).stream()
                .filter(claim -> inReach(account, claim))
                .filter(claim -> claim.invoiceId() == null || payable.contains(claim.invoiceId()))
                .toList();
    }

    /**
     * The open claims of an account the caller may pay, as the lists show them, each with what the caller may do: pay
     * on it, and take back each payment booked in a year that is not closed and not confirmed by a donation receipt,
     * both for whoever keeps the books of the account or of the claim's fund. The closed years are read once for the
     * list.
     *
     * @param actor   the caller
     * @param account the account as the caller reads it
     * @return the claims with their payments and actions
     */
    public List<ClaimView> openViews(FinanceActor actor, ReadableAccount account) {
        var open = openOn(actor, account);
        var payments = claims.paymentLines(open.stream().map(FinanceClaim::id).toList());
        int accountId = account.account().id();
        boolean booksWhole = account.access().books();
        int lastClosed = bookings.lastClosedYear(accountId).orElse(Integer.MIN_VALUE);
        return open.stream()
                .map(claim -> {
                    boolean books = booksWhole || actor.mayKeep(accountId, claim.fundId());
                    return ClaimView.of(
                            claim,
                            payments.getOrDefault(claim.id(), List.of()).stream()
                                    .map(payment -> payment.undoable(books && payment.year() > lastClosed))
                                    .toList(),
                            books ? List.of(ClaimAction.PAY) : List.of());
                })
                .toList();
    }

    /**
     * The fund a claim of an account is paid into, which decides whose books it is in before the caller's reach is
     * known. A claim of another station or another account answers as one that is not there.
     *
     * @param stationId the caller's station
     * @param accountId the account
     * @param claimId   the claim
     * @return the fund, or null for a claim not on that account or without one
     */
    public @Nullable Integer fundOf(int stationId, int accountId, int claimId) {
        return claims.findById(claimId)
                .filter(claim -> claim.stationId() == stationId)
                .filter(claim -> Objects.equals(claim.accountId(), accountId))
                .map(FinanceClaim::fundId)
                .orElse(null);
    }

    /**
     * A claim of an account the caller reaches: dues and copies in the fund the caller reads, an invoice the caller
     * reads.
     *
     * @param actor   the caller
     * @param account the account as the caller reads it
     * @param claimId the claim
     * @return the claim
     */
    public FinanceClaim require(FinanceActor actor, ReadableAccount account, int claimId) {
        var claim = claims.findById(claimId)
                .filter(found ->
                        Objects.equals(found.accountId(), account.account().id()))
                .filter(found -> inReach(account, found))
                .orElseThrow(FinanceRefusal.CLAIM_NOT_HERE::raise);
        Integer invoiceId = claim.invoiceId();
        if (invoiceId != null) invoiceOf(actor, account, invoiceId);
        return claim;
    }

    /**
     * Pays on a claim through its owner.
     *
     * @param actor       the caller, who keeps the books of the account
     * @param account     the account as the caller reads it
     * @param claim       the claim, on that account
     * @param amountCents what was paid, everything still owed when left out
     * @param paidOn      the day the money moved, the station's today when left out
     * @param purpose     what the statement shows, the claim's purpose when left out
     * @return the booking that paid on it
     */
    public FinanceBooking pay(
            FinanceActor actor,
            ReadableAccount account,
            FinanceClaim claim,
            @Nullable Long amountCents,
            @Nullable LocalDate paidOn,
            @Nullable String purpose) {
        var changedBy = actor.changedBy();
        if (claim.originPartnerId() != null) {
            return partnerClaims.payCopy(changedBy, account, claim, amountCents, paidOn, purpose);
        }
        Integer entryId = claim.duesEntryId();
        if (entryId != null) {
            return duesService.payOn(account, entryOf(account, entryId), paidOn, amountCents, purpose, changedBy);
        }
        int invoiceId = Objects.requireNonNull(claim.invoiceId(), "a claim on an account has an owner");
        return payments.payOn(account, invoiceOf(actor, account, invoiceId), paidOn, amountCents, purpose, changedBy);
    }

    /**
     * Takes back one payment of a claim through its owner.
     *
     * @param actor     the caller, who keeps the books of the account
     * @param account   the account as the caller reads it
     * @param claim     the claim, on that account
     * @param bookingId the booking that paid on it
     */
    public void undo(FinanceActor actor, ReadableAccount account, FinanceClaim claim, int bookingId) {
        if (!account.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        var changedBy = actor.changedBy();
        if (claim.originPartnerId() != null) {
            partnerClaims.undoCopy(changedBy, account, claim, bookingId);
            return;
        }
        Integer entryId = claim.duesEntryId();
        if (entryId != null) {
            duesService.undoOn(account.account(), entryOf(account, entryId), bookingId, changedBy);
            return;
        }
        int invoiceId = Objects.requireNonNull(claim.invoiceId(), "a claim on an account has an owner");
        payments.undoOn(account.account(), invoiceOf(actor, account, invoiceId), bookingId, changedBy);
    }

    private FinanceDuesEntry entryOf(ReadableAccount account, int entryId) {
        return dues.findEntry(account.account().stationId(), entryId).orElseThrow(FinanceRefusal.CLAIM_NOT_HERE::raise);
    }

    private List<FinanceInvoice> payable(FinanceActor actor, ReadableAccount account) {
        if (!actor.partner()) return invoices.payable(actor);
        return invoices.openOn(account.account().stationId(), account.account().id());
    }

    private InvoiceView invoiceOf(FinanceActor actor, ReadableAccount account, int invoiceId) {
        if (!actor.partner()) {
            return invoices.findReadable(actor, invoiceId).orElseThrow(FinanceRefusal.CLAIM_NOT_HERE::raise);
        }
        return invoices.requireOn(actor, account.account().id(), invoiceId, true);
    }

    private static boolean inReach(ReadableAccount account, FinanceClaim claim) {
        Integer only = account.fundId();
        return only == null || only.equals(claim.fundId());
    }
}
