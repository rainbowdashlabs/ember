/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import java.util.List;

/**
 * The cheapest way the prices of one line cover the days of a loan, for one piece: so many weeks, weekends and days,
 * or the flat price of the whole loan.
 *
 * @param cents what one piece costs over the days, in cents
 * @param parts the units it is made of, weeks first, each with how often it is used and its price
 */
public record PriceCover(long cents, List<CoverPart> parts) {

    /**
     * One unit of a cover.
     *
     * @param unit  the unit
     * @param count how many of it cover the days
     * @param cents the price of one of it, in cents
     */
    public record CoverPart(PriceUnit unit, int count, int cents) {}
}
