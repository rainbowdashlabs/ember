/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * An account a member reads, with what they may do on it.
 *
 * @param access never {@link AccountAccess#NONE}
 */
public record ReadableAccount(FinanceAccount account, AccountAccess access) {}
