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
 * @param priceCents    the price in cents, or {@code null} for none
 * @param priceUnit     what the price is for, {@code null} exactly when there is no price
 * @param priceNote     a note shown with the price, or {@code null}
 * @param maxPerRequest how many one request may ask for at most, or {@code null} for no limit
 */
public record CatalogTerms(
        @Nullable Integer artId,
        @Nullable Integer itemId,
        @Nullable Integer priceCents,
        @Nullable PriceUnit priceUnit,
        @Nullable String priceNote,
        @Nullable Integer maxPerRequest) {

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
                artId, itemId, terms.priceCents(), terms.priceUnit(), terms.priceNote(), terms.maxPerRequest());
    }
}
