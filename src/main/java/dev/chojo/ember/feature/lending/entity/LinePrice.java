/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import org.jspecify.annotations.Nullable;

/**
 * The price of one line of a loan, copied from the terms when the loan is made, so a later change of
 * the terms leaves the loan alone. Informational only: nothing is charged from it.
 *
 * @param cents the price in cents, zero or more
 * @param unit  what the price is for
 * @param note  what is shown with the price, such as a deposit to bring, or {@code null}
 */
public record LinePrice(int cents, PriceUnit unit, @Nullable String note) {}
