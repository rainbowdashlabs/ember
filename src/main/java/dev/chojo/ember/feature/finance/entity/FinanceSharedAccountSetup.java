/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.feature.restriction.RestrictionAudience;

import java.util.UUID;

/**
 * An account a partner station shares with this one, with the people of this station named for it.
 *
 * @param id          the account at this station
 * @param stationUid  the public identity of the station keeping it
 * @param stationName that station's name
 * @param accountUid  the public identity of the account
 * @param level       how far the keeping station shares it
 * @param bookkeepers who keeps its books; only on an account shared as manager
 * @param viewers     who reads it
 */
public record FinanceSharedAccountSetup(
        int id,
        UUID stationUid,
        String stationName,
        UUID accountUid,
        String name,
        FinanceShareLevel level,
        RestrictionAudience bookkeepers,
        RestrictionAudience viewers) {}
