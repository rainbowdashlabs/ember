/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

/**
 * Who wrote a message on a loan: one of the stations of the loan, or the member or guest who borrows.
 */
public enum SenderKind {
    /** One of the stations of the loan, through one of its people or in its own name. */
    STATION,
    /** The member who borrows. */
    MEMBER,
    /** The guest who borrows. */
    GUEST
}
