/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Station checks for the dues routes: a plan of the path is paid into an account the caller reads, and dues of
 * the path are the caller's own or under such a plan. Anything else answers as not being there.
 */
@Singleton
public class FinanceDuesGuards {
    private final FinanceDuesService dues;
    private final FinanceDuesRepository stored;

    @Inject
    public FinanceDuesGuards(FinanceDuesService dues, FinanceDuesRepository stored) {
        this.dues = dues;
        this.stored = stored;
    }

    /**
     * The plan of the path, paid into an account the caller reads.
     *
     * @param session the caller
     * @param planId  the plan
     * @return the plan
     */
    public FinanceDuesPlan requirePlan(StationSession session, int planId) {
        return stored.findPlan(session.stationId(), planId)
                .filter(plan -> dues.reads(session, plan))
                .orElseThrow(FinanceRefusal.DUES_PLAN_NOT_HERE::raise);
    }

    /**
     * The dues of the path: owed by the caller or a member in their care, or under a plan the caller reads.
     *
     * @param session the caller
     * @param entryId the entry
     * @return the entry
     */
    public FinanceDuesEntry requireEntry(StationSession session, int entryId) {
        return stored.findEntry(session.stationId(), entryId)
                .filter(entry -> dues.reads(session, entry))
                .orElseThrow(FinanceRefusal.DUES_ENTRY_NOT_HERE::raise);
    }
}
