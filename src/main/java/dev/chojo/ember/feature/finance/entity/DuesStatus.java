/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * Where the dues of one member stand. Waived dues stay waived whatever was paid on them; otherwise they are paid
 * once the payments add up to the amount owed, and open until then.
 */
public enum DuesStatus {
    /** Not paid in full yet; payments made so far add up. */
    OPEN,
    /** The payments add up to the amount owed. */
    PAID,
    /** Let go on purpose. */
    WAIVED;

    /**
     * The status of dues.
     *
     * @param waived      whether the dues were let go
     * @param amountCents what is owed
     * @param paidCents   what the payments add up to
     * @return the status
     */
    public static DuesStatus of(boolean waived, long amountCents, long paidCents) {
        if (waived) return WAIVED;
        return paidCents >= amountCents ? PAID : OPEN;
    }
}
