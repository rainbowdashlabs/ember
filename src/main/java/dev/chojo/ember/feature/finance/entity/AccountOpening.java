/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * Where an account's books start. Kept apart from the account itself, because it is money and the people
 * setting up accounts see none.
 *
 * @param openingOn    the day the books start, null when none was set
 * @param balanceCents what the account held on that day
 */
public record AccountOpening(@Nullable LocalDate openingOn, long balanceCents) {
    /** An account whose books were never given a start: from the first booking on, with nothing in it. */
    public static final AccountOpening NONE = new AccountOpening(null, 0);
}
