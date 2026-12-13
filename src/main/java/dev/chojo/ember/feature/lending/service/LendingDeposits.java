/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The deposits of a station's loans to members and guests. Every piece of gear may ask a deposit at the level of the
 * members and of the public, set with its terms; one loan asks the sum over its pieces, capped by the most the station
 * lets one loan to a member or to a guest ask. Partner organisations borrow without a deposit.
 */
@Singleton
public class LendingDeposits {
    private static final Logger log = LoggerFactory.getLogger(LendingDeposits.class);

    private final LendingSettingsRepository settings;

    @Inject
    public LendingDeposits(LendingSettingsRepository settings) {
        this.settings = settings;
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
