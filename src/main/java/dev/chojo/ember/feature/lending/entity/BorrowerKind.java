/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

/**
 * Who borrows on a loan. The lending station is always a station; the borrower is another station, one
 * of the lending station's own members, or a guest from outside.
 */
public enum BorrowerKind {
    /** Another station, named by its uid, which may live on another instance. */
    STATION,
    /** A member of the lending station. */
    MEMBER,
    /** Somebody from outside, without an account. */
    GUEST
}
