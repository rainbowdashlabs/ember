/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.time.LocalDate;

/**
 * One period of a budget, in which its amount is available.
 *
 * @param start its first day
 * @param end   the first day after it
 */
public record BudgetPeriod(LocalDate start, LocalDate end) {}
