/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/**
 * The prices of an offer or of one line of a loan: up to one price for each unit a loan can be priced in, and one
 * note. A line copies them from the terms when the loan is made, so a later change of the terms leaves the loan alone.
 * Every price is optional; the price of a loan is the cheapest way to cover its days with the prices that are set.
 *
 * @param dayCents     the price of one day in cents, or {@code null}
 * @param weekendCents the price of one weekend, Friday to Monday, in cents, or {@code null}
 * @param weekCents    the price of one week, any seven days, in cents, or {@code null}
 * @param rentalCents  the flat price of the whole loan in cents, or {@code null}
 * @param note         what is shown with the prices, such as a deposit to bring, or {@code null}
 */
public record LinePrice(
        @Nullable Integer dayCents,
        @Nullable Integer weekendCents,
        @Nullable Integer weekCents,
        @Nullable Integer rentalCents,
        @Nullable String note) {

    /** No price and no note. */
    public static final LinePrice NONE = new LinePrice(null, null, null, null, null);

    /**
     * A single price for one unit.
     *
     * @param unit  the unit
     * @param cents its price in cents
     * @param note  the note shown with it, or {@code null}
     * @return the prices, holding only that one
     */
    public static LinePrice of(PriceUnit unit, int cents, @Nullable String note) {
        return new LinePrice(
                unit == PriceUnit.PER_DAY ? cents : null,
                unit == PriceUnit.PER_WEEKEND ? cents : null,
                unit == PriceUnit.PER_WEEK ? cents : null,
                unit == PriceUnit.PER_RENTAL ? cents : null,
                note);
    }

    /**
     * The price of one unit.
     *
     * @param unit the unit
     * @return its price in cents, or {@code null} where it is not set
     */
    public @Nullable Integer cents(PriceUnit unit) {
        return switch (unit) {
            case PER_DAY -> dayCents;
            case PER_WEEKEND -> weekendCents;
            case PER_WEEK -> weekCents;
            case PER_RENTAL -> rentalCents;
        };
    }

    /**
     * @return the units that carry a price, in the order of {@link PriceUnit}
     */
    @JsonIgnore
    public List<PriceUnit> units() {
        return Arrays.stream(PriceUnit.values())
                .filter(unit -> cents(unit) != null)
                .toList();
    }

    /**
     * @return whether at least one unit carries a price
     */
    @JsonIgnore
    public boolean priced() {
        return dayCents != null || weekendCents != null || weekCents != null || rentalCents != null;
    }

    /**
     * The prices as a line keeps them: {@code null} where none is set, since a note alone prices nothing.
     *
     * @param price the prices, or {@code null}
     * @return the prices, or {@code null} where none is set
     */
    public static @Nullable LinePrice orNull(@Nullable LinePrice price) {
        return price == null || !price.priced() ? null : price;
    }
}
