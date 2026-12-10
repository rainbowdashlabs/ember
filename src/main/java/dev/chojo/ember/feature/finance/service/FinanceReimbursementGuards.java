/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Station checks for the reimbursement routes: the reimbursement of the path belongs to the caller's station and
 * is one they read, their own or one they sort or handle. Anything else answers as not being there.
 */
@Singleton
public class FinanceReimbursementGuards {
    private final FinanceReimbursementService reimbursements;
    private final FinanceReimbursementRepository stored;

    @Inject
    public FinanceReimbursementGuards(
            FinanceReimbursementService reimbursements, FinanceReimbursementRepository stored) {
        this.reimbursements = reimbursements;
        this.stored = stored;
    }

    /**
     * The reimbursement of the path, read by the caller and marked with what they may do with it.
     *
     * @param session the caller
     * @param id      the reimbursement
     * @return the reimbursement
     */
    public FinanceReimbursement requireReimbursement(StationSession session, int id) {
        return stored.findById(session.stationId(), id)
                .flatMap(reimbursement -> reimbursements.readBy(session, reimbursement))
                .orElseThrow(FinanceRefusal.REIMBURSEMENT_NOT_HERE::raise);
    }
}
