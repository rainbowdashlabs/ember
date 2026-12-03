/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.util.UUID;

/**
 * A shared account at a glance, for the reader's own finance overview.
 *
 * @param stationUid  the public identity of the station keeping it
 * @param stationName that station's name
 * @param accountUid  the public identity of the account
 * @param account     what it holds and moved this financial year, as the keeping station counts it
 */
public record FederatedOverviewAccount(
        UUID stationUid, String stationName, UUID accountUid, FinanceOverview.FinanceOverviewAccount account) {}
