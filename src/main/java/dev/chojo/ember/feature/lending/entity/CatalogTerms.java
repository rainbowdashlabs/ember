/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import org.jspecify.annotations.Nullable;

/**
 * The terms one row of a catalog product is lent on to its borrowers: the product itself, one of its kinds, or one
 * single piece. Partner stations borrow without terms, so their catalog carries none.
 *
 * @param artId         the kind the row counts, or {@code null} for the product or a piece
 * @param itemId        the piece the row names, or {@code null} for the product or a kind
 * @param price         the prices per day, weekend, week and rental and the note shown with them, each part
 *                      {@code null} where it is not set
 * @param maxPerRequest how many one request may ask for at most, or {@code null} for no limit
 * @param longestDays   how many days one loan of the row may last at most, or {@code null} where the catalog shows
 *                      no bound
 * @param depositCents  the deposit one piece of the row asks, or {@code null} for none
 */
public record CatalogTerms(
        @Nullable Integer artId,
        @Nullable Integer itemId,
        LinePrice price,
        @Nullable Integer maxPerRequest,
        @Nullable Integer longestDays,
        @Nullable Integer depositCents) {

    /**
     * The terms of a row as they are kept.
     *
     * @param artId  the kind the row counts, or {@code null}
     * @param itemId the piece the row names, or {@code null}
     * @param terms  the terms that apply to the row
     * @return the row's terms
     */
    public static CatalogTerms of(@Nullable Integer artId, @Nullable Integer itemId, LendingTerms terms) {
        return new CatalogTerms(
                artId, itemId, terms.price(), terms.maxPerRequest(), terms.longestDays(), terms.depositCents());
    }
}
