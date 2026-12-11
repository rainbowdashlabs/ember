/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.util.List;
import java.util.UUID;

/**
 * The budgets of a partner station the reader sees: those on the accounts shared with the reader's station that
 * the reader reaches, and those given to it that the reader owns, each with everything below it.
 *
 * @param stationUid  the public identity of the partner station
 * @param stationName its name
 * @param budgets     the budgets, with what the reader may do on each
 * @param categories  the partner station's categories, which the budgets name
 */
public record FederatedFinanceBudgets(
        UUID stationUid, String stationName, List<BudgetView> budgets, List<FinanceCategory> categories) {}
