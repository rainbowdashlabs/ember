/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** How a reimbursement ended without being paid. */
public enum ReimbursementOutcome {
    /** A bookkeeper turned it down, with a reason the member sees. */
    REJECTED,
    /** The member took it back while it was still submitted. */
    WITHDRAWN
}
