/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;

/**
 * One position of an invoice as somebody enters it, before it is checked.
 *
 * @param text           what is charged
 * @param quantity       how many units, above zero, with at most three decimals
 * @param unit           what one unit is, or null for none
 * @param unitPriceCents the net price of one unit in euro cents, zero or more
 * @param vatRate        the VAT rate in percent: 0, 7 or 19
 */
public record InvoicePositionDraft(
        @Nullable String text,
        @Nullable BigDecimal quantity,
        @Nullable String unit,
        long unitPriceCents,
        int vatRate) {}
