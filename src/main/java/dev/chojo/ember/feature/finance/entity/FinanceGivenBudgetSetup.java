/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.feature.restriction.RestrictionAudience;

import java.util.UUID;

/**
 * A budget a partner station gives to this one, with the people of this station named as its owners.
 *
 * @param id             the budget at this station
 * @param stationUid     the public identity of the station keeping it
 * @param stationName    that station's name
 * @param remoteBudgetId the budget at the keeping station
 * @param name           its category and name
 * @param owners         who owns it
 */
public record FinanceGivenBudgetSetup(
        int id, UUID stationUid, String stationName, int remoteBudgetId, String name, RestrictionAudience owners) {}
