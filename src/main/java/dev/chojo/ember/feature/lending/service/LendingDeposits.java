/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LoanDeposit;
import dev.chojo.ember.feature.lending.entity.LoanLine;
import dev.chojo.ember.feature.lending.entity.RentalSettings;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.lending.repository.LoanDepositRepository;
import dev.chojo.ember.feature.lending.repository.RentalSettingsRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The deposits of a station's loans to members and guests. Every piece of gear may ask a deposit at the level of the
 * members and of the public, set with its terms; one loan asks the sum over its pieces, capped by the most the station
 * lets one loan to a member or to a guest ask. Partner organisations borrow without a deposit.
 *
 * <p>A loan's deposit is fixed when the loan is asked for, so a later change of the terms or the cap leaves it alone;
 * a guest changing a request that is still waiting has it fixed anew with the lines.
 */
@Singleton
public class LendingDeposits {
    private static final Logger log = LoggerFactory.getLogger(LendingDeposits.class);

    private final LendingSettingsRepository settings;
    private final RentalSettingsRepository rental;
    private final LoanDepositRepository deposits;

    @Inject
    public LendingDeposits(
            LendingSettingsRepository settings, RentalSettingsRepository rental, LoanDepositRepository deposits) {
        this.settings = settings;
        this.rental = rental;
        this.deposits = deposits;
    }

    /**
     * The most deposit one loan of the station to a guest asks.
     *
     * @param stationId the station
     * @return the cap in cents, or {@code null} for no cap
     */
    public @Nullable Integer guestCap(int stationId) {
        return rental.find(stationId).map(RentalSettings::depositCapCents).orElse(null);
    }

    /**
     * The deposit lines ask of a member or a guest: each line's deposit per piece times its count, together, capped by
     * what the station lets one loan to such a borrower ask.
     *
     * @param stationId the station that lends
     * @param kind      who borrows, a member or a guest
     * @param lines     the lines, each with the deposit one piece of it asks
     * @return the deposit in cents, or {@code null} where nothing asks one
     */
    public @Nullable Integer depositOf(int stationId, BorrowerKind kind, List<LoanLine> lines) {
        return capped(stationId, kind, sum(lines));
    }

    /**
     * A sum of deposits capped by what the station lets one loan to a member or a guest ask.
     *
     * @param stationId the station that lends
     * @param kind      who borrows, a member or a guest
     * @param sum       the deposits of the pieces together, in cents
     * @return the deposit in cents, or {@code null} where the sum is nothing or the borrower is a station
     */
    public @Nullable Integer capped(int stationId, BorrowerKind kind, long sum) {
        if (sum <= 0 || kind == BorrowerKind.STATION) return null;
        Integer cap = kind == BorrowerKind.MEMBER ? memberCap(stationId) : guestCap(stationId);
        long capped = cap == null ? sum : Math.min(sum, cap);
        return (int) Math.min(capped, Integer.MAX_VALUE);
    }

    /**
     * The deposits of lines together, before any cap.
     *
     * @param lines the lines, each with the deposit one piece of it asks
     * @return the sum in cents
     */
    public static long sum(List<LoanLine> lines) {
        return lines.stream()
                .mapToLong(line -> ofPieces(line.quantity(), line.depositCents()))
                .sum();
    }

    /**
     * The deposit of a number of pieces that each ask the same.
     *
     * @param quantity     how many pieces
     * @param depositCents what one piece asks, or {@code null} for none
     * @return the deposit of them all in cents
     */
    public static long ofPieces(int quantity, @Nullable Integer depositCents) {
        return depositCents == null ? 0 : (long) quantity * depositCents;
    }

    /**
     * Fixes the deposit of a loan to a member or a guest from its lines, forgetting what was recorded of an earlier
     * one. Called where the loan is made, and where a guest changes a request that still waits.
     *
     * @param requestId the loan
     * @param stationId the station that lends
     * @param kind      who borrows
     * @param lines     the loan's lines, each with the deposit one piece of it asks
     * @return the deposit in cents, or {@code null} where nothing asks one
     */
    public @Nullable Integer fix(int requestId, int stationId, BorrowerKind kind, List<LoanLine> lines) {
        Integer cents = depositOf(stationId, kind, lines);
        deposits.fix(requestId, cents);
        return cents;
    }

    /**
     * The deposit of a loan and what became of it.
     *
     * @param requestId the loan
     * @return the deposit, empty where the loan asks none
     */
    public Optional<LoanDeposit> of(int requestId) {
        return deposits.find(requestId);
    }

    /**
     * The deposits of some loans, read in one go.
     *
     * @param requestIds the loans
     * @return the deposit of each loan that asks one, by loan id
     */
    public Map<Integer, LoanDeposit> of(Collection<Integer> requestIds) {
        return deposits.findAll(requestIds);
    }

    /**
     * The most deposit one loan of the station to a member asks.
     *
     * @param stationId the station
     * @return the cap in cents, or {@code null} for no cap
     */
    public @Nullable Integer memberCap(int stationId) {
        return settings.findMemberDepositCap(stationId).orElse(null);
    }

    /**
     * A cap on the deposit of one loan as it may be stored, checked before anything else of a change is written.
     *
     * @param capCents the cap in cents, or {@code null} for no cap
     * @return the cap
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the cap is below zero (X-242)
     */
    public static @Nullable Integer checkedCap(@Nullable Integer capCents) {
        if (capCents != null && capCents < 0) throw FederationRefusal.LENDING_DEPOSIT_CAP_INVALID.raise();
        return capCents;
    }

    /**
     * Sets the most deposit one loan of the station to a member asks.
     *
     * @param stationId the station
     * @param capCents  the cap in cents, or {@code null} for no cap
     * @return the cap as stored
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the cap is below zero (X-242)
     */
    public @Nullable Integer setMemberCap(int stationId, @Nullable Integer capCents) {
        settings.saveMemberDepositCap(stationId, checkedCap(capCents));
        if (capCents == null) {
            log.info("Station {} no longer caps the deposit of a loan to a member", stationId);
        } else {
            log.info("Station {} caps the deposit of a loan to a member at {} cents", stationId, capCents);
        }
        return capCents;
    }
}
