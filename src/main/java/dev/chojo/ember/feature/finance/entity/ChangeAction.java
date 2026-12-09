/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/** What was done to a thing of a station's finances. */
public enum ChangeAction {
    /** It was made. */
    CREATED,
    /** It was changed. */
    CHANGED,
    /** It was removed. */
    DELETED,
    /** A payment was booked on it. */
    PAID,
    /** A payment on it was taken back. */
    PAYMENT_UNDONE,
    /** It was let go. */
    RELEASED,
    /** It was taken back after being let go, cancelled or closed. */
    REOPENED,
    /** It was approved. */
    APPROVED,
    /** It was rejected. */
    REJECTED,
    /** Whoever asked for it withdrew it. */
    WITHDRAWN,
    /** It was cancelled. */
    CANCELLED,
    /** It was confirmed. */
    CONFIRMED,
    /** It was looked at, recorded for bank details only. */
    VIEWED,
    /** It was assigned to an account or fund. */
    ASSIGNED,
    /** It was forwarded to a partner station. */
    FORWARDED,
    /** It was sent back to be sorted again. */
    RETURNED,
    /** It was called back from a partner station. */
    RECALLED,
    /** Its match to a bank statement line was undone. */
    UNMATCHED,
    /** A financial year was closed. */
    CLOSED,
    /** A document was issued. */
    ISSUED,
    /** A document was sent by mail. */
    MAILED
}
