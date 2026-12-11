/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.feature.restriction.RestrictionAudience;

/**
 * An account as the people who set up a station's finances see it: its values and who may use it, but
 * none of its money.
 *
 * @param bookkeepers who books on the account
 * @param viewers     who reads it without booking
 */
public record AccountSetup(FinanceAccount account, RestrictionAudience bookkeepers, RestrictionAudience viewers) {}
