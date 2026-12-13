/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import org.jspecify.annotations.Nullable;

/**
 * One line of a loan to a member or a guest as it is opened: a piece, a number of a kind or a number
 * out of an inventory of the lending station, with the price it is lent at and the deposit one piece of it asks.
 *
 * @param inventoryId the inventory, or {@code null} where a kind or a piece names it
 * @param itemId      the piece, or {@code null}
 * @param artId       the kind, or {@code null}
 * @param quantity    how many
 * @param price       the price copied from the terms, or {@code null} for none
 * @param depositCents the deposit one piece asks, copied from the terms, or {@code null} for none
 */
public record LoanLine(
        @Nullable Integer inventoryId,
        @Nullable Integer itemId,
        @Nullable Integer artId,
        int quantity,
        @Nullable LinePrice price,
        @Nullable Integer depositCents) {}
