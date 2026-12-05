/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * A transfer between two accounts of a station as somebody enters it.
 *
 * @param amountCents what moves from the first account to the second, above zero
 */
public record TransferDraft(
        int fromAccountId,
        int toAccountId,
        @Nullable LocalDate bookedOn,
        long amountCents,
        @Nullable String purpose) {}
