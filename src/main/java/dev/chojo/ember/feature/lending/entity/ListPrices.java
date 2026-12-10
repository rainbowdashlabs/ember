/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * The members' prices of a member's own list before it is sent. Informational only: the prices a loan keeps are
 * copied when it is made.
 *
 * @param byLine        the price of each priced line, by the line's id; a line without a price is left out
 * @param estimateCents the non-binding price of the whole list over its days, or {@code null} where the list has no
 *                      first day or nothing on it carries a price
 */
public record ListPrices(
        Map<Integer, LinePrice> byLine, @Nullable Integer estimateCents) {

    /** No prices at all, for a list nothing prices. */
    public static ListPrices none() {
        return new ListPrices(Map.of(), null);
    }

    /**
     * The price of one line.
     *
     * @param lineId the line
     * @return the price, or {@code null} where none applies
     */
    public @Nullable LinePrice of(int lineId) {
        return byLine.get(lineId);
    }
}
