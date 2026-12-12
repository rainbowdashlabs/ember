/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceDuesFee;
import dev.chojo.ember.feature.finance.repository.FinanceDuesFeeRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Station checks for the standing fee routes: a fee of the path is of the caller's station and on a target the
 * caller reads. Anything else answers as not being there.
 */
@Singleton
public class FinanceDuesFeeGuards {
    private final FinanceDuesFeeService fees;
    private final FinanceDuesFeeRepository stored;

    @Inject
    public FinanceDuesFeeGuards(FinanceDuesFeeService fees, FinanceDuesFeeRepository stored) {
        this.fees = fees;
        this.stored = stored;
    }

    /**
     * The fee of the path, on a target the caller reads.
     *
     * @param session the caller
     * @param feeId   the fee
     * @return the fee
     */
    public FinanceDuesFee requireFee(StationSession session, int feeId) {
        return stored.findFee(session.stationId(), feeId)
                .filter(fee -> fees.reads(session, fee))
                .orElseThrow(FinanceRefusal.DUES_FEE_NOT_HERE::raise);
    }
}
