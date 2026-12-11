/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.feature.restriction.RestrictionAudience;

/**
 * A fund with the people who keep its books and read it without reading the whole account.
 *
 * @param fund        the fund
 * @param bookkeepers who keeps the books of the fund only
 * @param viewers     who reads the fund only
 */
public record FundSetup(FinanceFund fund, RestrictionAudience bookkeepers, RestrictionAudience viewers) {}
