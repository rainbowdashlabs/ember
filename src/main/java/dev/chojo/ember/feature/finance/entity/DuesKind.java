/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.util.Optional;

/**
 * What a list of dues is, which its notices name: a year of a membership fee, a collection asked once, or the fee of
 * an appointment.
 */
public enum DuesKind {
    MEMBERSHIP_FEE,
    COLLECTION,
    PARTICIPATION_FEE;

    /**
     * The kind of a plan: a year of a membership fee where a standing fee opened it, the fee of an appointment where
     * one asks it, and a collection otherwise.
     *
     * @param plan the plan
     * @return its kind
     */
    public static DuesKind of(FinanceDuesPlan plan) {
        if (plan.feeId() != null) return MEMBERSHIP_FEE;
        if (plan.sourceEventId() != null) return PARTICIPATION_FEE;
        return COLLECTION;
    }

    /**
     * The kind of a plan looked up, a collection where the plan is gone meanwhile.
     *
     * @param plan the plan, empty where it is gone
     * @return its kind
     */
    public static DuesKind of(Optional<FinanceDuesPlan> plan) {
        return plan.map(DuesKind::of).orElse(COLLECTION);
    }
}
