/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * A fund as it is entered.
 *
 * @param name                its name
 * @param holderId            the holder its money belongs to
 * @param openingBalanceCents its share of the account's opening balance, or null to keep it
 */
public record FundDraft(
        @Nullable String name, int holderId, @Nullable Long openingBalanceCents) {}
