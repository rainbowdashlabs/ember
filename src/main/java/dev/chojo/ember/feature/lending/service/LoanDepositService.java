/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.lending.entity.LoanDeposit;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LoanDepositRepository;
import dev.chojo.ember.util.EuroAmounts;
import dev.chojo.ember.util.Texts;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.Locale;
import java.util.Set;

/**
 * What became of the deposit of a loan to a member or a guest. The lender records taking it in once the loan is
 * agreed, at the handout or, where it was forgotten, after the return, and settles it at the return: all of it goes
 * back, or a part is kept with a reason. A loan withdrawn or declined after its deposit was taken in settles it too,
 * so no deposit stays held. A kept
 * part is added to the loan's charges, so the loan's invoice states it and it reaches the account with the invoice;
 * on a loan invoiced already it is recorded only. Each step leaves a message on the loan.
 */
@Singleton
public class LoanDepositService {
    private static final Logger log = LoggerFactory.getLogger(LoanDepositService.class);
    private static final int NOTE_LIMIT = 200;
    private static final Set<LendingStatus> RECEIVING =
            Set.of(LendingStatus.APPROVED, LendingStatus.LENT, LendingStatus.RETURNED, LendingStatus.CLOSED);
    private static final Set<LendingStatus> SETTLING =
            Set.of(LendingStatus.LENT, LendingStatus.RETURNED, LendingStatus.CLOSED, LendingStatus.DECLINED);

    private final BorrowerLoans loans;
    private final LoanDepositRepository deposits;
    private final LoanChargeService charges;
    private final LendingRepository messages;

    @Inject
    public LoanDepositService(
            BorrowerLoans loans,
            LoanDepositRepository deposits,
            LoanChargeService charges,
            LendingRepository messages) {
        this.loans = loans;
        this.deposits = deposits;
        this.charges = charges;
        this.messages = messages;
    }

    /**
     * The deposit of a loan of the station.
     *
     * @param stationId the station lending the gear
     * @param requestId the loan
     * @return the deposit
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan is not the station's to a member or a guest,
     *                                                     or asks no deposit (X-243)
     */
    public LoanDeposit of(int stationId, int requestId) {
        loans.requireOwned(stationId, requestId);
        return deposits.find(requestId).orElseThrow(FederationRefusal.LENDING_DEPOSIT_NONE::raise);
    }

    /**
     * Records that the lender took the deposit in, or takes that back, while the loan is agreed, handed out or back
     * and the deposit not settled.
     *
     * @param stationId the station lending the gear
     * @param requestId the loan
     * @param memberId  the member recording it
     * @param received  whether the deposit was taken in
     * @return the deposit as it stands now
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan is not the station's to a member or a guest,
     *                                                     asks no deposit (X-243), is not agreed (X-247), or its
     *                                                     deposit is settled (X-245)
     */
    public LoanDeposit receive(int stationId, int requestId, int memberId, boolean received) {
        var loan = loans.requireOwned(stationId, requestId);
        var deposit = deposits.find(requestId).orElseThrow(FederationRefusal.LENDING_DEPOSIT_NONE::raise);
        if (settled(deposit)) throw FederationRefusal.LENDING_DEPOSIT_SETTLED.raise();
        if (!RECEIVING.contains(loan.status())) throw FederationRefusal.LENDING_DEPOSIT_NOT_AGREED.raise();
        if (received == (deposit.receivedAt() != null)) return deposit;
        Transactions.run(() -> {
            messages.lockRequest(requestId);
            if (!deposits.receive(requestId, received ? Instant.now() : null)) {
                throw FederationRefusal.LENDING_DEPOSIT_SETTLED.raise();
            }
            message(
                    loan,
                    memberId,
                    received ? "Kaution erhalten: " + euros(deposit.cents()) : "Kaution doch nicht erhalten");
        });
        log.info(
                "Station {} {} the deposit of loan {}", stationId, received ? "took in" : "did not take in", requestId);
        return deposits.find(requestId).orElseThrow();
    }

    /**
     * Settles a deposit the lender holds, once: all of it goes back, or a part is kept with a reason and the rest
     * goes back. A kept part is added to the loan's charges while the loan is not invoiced.
     *
     * @param stationId the station lending the gear
     * @param requestId the loan
     * @param memberId  the member settling it
     * @param keptCents what is kept, nothing or {@code null} to give all of it back
     * @param reason    why a part is kept, needed where one is
     * @return the settlement
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan is not the station's to a member or a guest,
     *                                                     asks no deposit (X-243), is not handed out, back or
     *                                                     withdrawn, or its deposit was not taken in (X-244), its deposit is
     *                                                     settled (X-245), or the kept part lies outside the
     *                                                     deposit or has no reason (X-246)
     */
    public Settlement settle(
            int stationId, int requestId, int memberId, @Nullable Integer keptCents, @Nullable String reason) {
        var loan = loans.requireOwned(stationId, requestId);
        var deposit = deposits.find(requestId).orElseThrow(FederationRefusal.LENDING_DEPOSIT_NONE::raise);
        if (settled(deposit)) throw FederationRefusal.LENDING_DEPOSIT_SETTLED.raise();
        if (deposit.receivedAt() == null || !SETTLING.contains(loan.status())) {
            throw FederationRefusal.LENDING_DEPOSIT_NOT_HELD.raise();
        }
        int kept = keptCents == null ? 0 : keptCents;
        String note = Texts.strip(reason);
        if (kept < 0 || kept > deposit.cents() || (kept > 0 && note.isEmpty()) || note.length() > NOTE_LIMIT) {
            throw FederationRefusal.LENDING_DEPOSIT_KEPT_INVALID.raise();
        }
        int returned = deposit.cents() - kept;
        boolean charged = Transactions.call(() -> {
            messages.lockRequest(requestId);
            if (!deposits.settle(requestId, returned, kept, kept > 0 ? note : null)) {
                throw FederationRefusal.LENDING_DEPOSIT_SETTLED.raise();
            }
            message(
                    loan,
                    memberId,
                    kept == 0
                            ? "Kaution zurückgezahlt: " + euros(returned)
                            : "Kaution einbehalten: " + euros(kept) + " (" + note + "), zurückgezahlt: "
                                    + euros(returned));
            return kept > 0 && charges.addKeptDeposit(stationId, loan, kept, note);
        });
        log.info("Station {} settled the deposit of loan {}: {} back, {} kept", stationId, requestId, returned, kept);
        return new Settlement(deposits.find(requestId).orElseThrow(), kept > 0 && !charged);
    }

    private void message(LendingRequest loan, int memberId, String text) {
        messages.createMessage(loan.id(), loan.owningStationUid(), memberId, text, true);
    }

    private static boolean settled(LoanDeposit deposit) {
        return deposit.returnedCents() != null || deposit.keptCents() != null;
    }

    private static String euros(int cents) {
        return EuroAmounts.figures(cents, Locale.GERMANY);
    }

    /**
     * A settled deposit.
     *
     * @param deposit       the deposit as it stands now
     * @param keptNotCharged whether a kept part could not be added to the loan's charges, because the loan is
     *                       invoiced already, so it is recorded on the loan only
     */
    public record Settlement(LoanDeposit deposit, boolean keptNotCharged) {}
}
