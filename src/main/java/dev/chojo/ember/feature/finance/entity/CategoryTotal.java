/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * What came in and went out on one category.
 *
 * @param incomeCents  the money that came in
 * @param expenseCents the money that went out, as a positive sum
 */
public record CategoryTotal(int categoryId, long incomeCents, long expenseCents) {}
