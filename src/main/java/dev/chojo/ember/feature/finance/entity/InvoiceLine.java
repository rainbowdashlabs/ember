/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * One position of an e-invoice as it arrived. A value the file does not carry exactly is left out.
 *
 * @param name            what was delivered or done
 * @param quantity        how much, as a plain decimal such as {@code 2} or {@code 1.5}, or null
 * @param unit            the unit as the standard codes it, such as {@code C62} for a piece or {@code HUR} for an
 *                        hour, or null
 * @param unitPriceCents  the net price of one unit in euro cents, or null where it is no whole cent or in another
 *                        currency
 * @param netCents        the net amount of the position in euro cents, negative for a discount, or null
 * @param vatRatePermille the VAT rate in tenths of a percent, or null
 */
public record InvoiceLine(
        String name,
        @Nullable String quantity,
        @Nullable String unit,
        @Nullable Long unitPriceCents,
        @Nullable Long netCents,
        @Nullable Integer vatRatePermille) {}
