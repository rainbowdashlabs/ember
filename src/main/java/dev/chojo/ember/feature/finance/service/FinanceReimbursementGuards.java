/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Station checks for the reimbursement routes: the reimbursement of the path belongs to the caller's station and
 * is one they read, their own or one whose receipt they read. Anything else answers as not being there.
 */
@Singleton
public class FinanceReimbursementGuards {
    private final FinanceReimbursementService reimbursements;

    @Inject
    public FinanceReimbursementGuards(FinanceReimbursementService reimbursements) {
        this.reimbursements = reimbursements;
    }

    /**
     * The reimbursement of the path, read by the caller.
     *
     * @param session the caller
     * @param id      the reimbursement
     * @return the reimbursement
     */
    public FinanceReimbursement requireReimbursement(StationSession session, int id) {
        return reimbursements.requireReadable(session, id);
    }
}
