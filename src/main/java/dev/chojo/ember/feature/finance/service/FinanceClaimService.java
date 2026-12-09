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
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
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

/**
 * Pays claims and takes their payments back: the one place that locks a claim, checks that it is open and that a
 * payment stays within what is still owed, books the payment with the claim's account, fund, category, party and
 * purpose, links it, and records it in the change log. Owners such as dues call it and keep only what is their own.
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

    /**
     * Creates the service.
     *
     * @param claims   the claims
     * @param bookings the bookings, which payments are
     * @param changes  the change log
     * @param stations the stations, for the day it is there
     */
    @Inject
    public FinanceClaimService(
            FinanceClaimRepository claims,
            FinanceBookingService bookings,
            FinanceChangeLog changes,
            StationRepository stations) {
        this.claims = claims;
        this.bookings = bookings;
        this.changes = changes;
        this.stations = stations;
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
            if (!Objects.equals(claim.accountId(), accountId)) throw FinanceRefusal.DUES_ENTRY_NOT_HERE.raise();
            if (claim.state() != ClaimState.OPEN) throw FinanceRefusal.DUES_NOT_OPEN.raise();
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
            var booking = bookings.createForPlan(account, draft, actor);
            claims.addPayment(booking.id(), claim.id());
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
            bookings.removePayment(bookingId, actor);
            changes.record(
                    actor, claimEntry(claim, ChangeAction.PAYMENT_UNDONE).fields(Map.of("bookingId", bookingId), null));
        });
        log.info("Undid payment {} of claim {}", bookingId, claim.id());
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
