/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * One piece a member has borrowed from the station on a loan, as the member, a guardian or a manager reads
 * it beside the gear handed out to the member.
 *
 * @param itemId        the piece
 * @param inventoryId   the inventory it belongs to
 * @param name          what the piece is called
 * @param internalId    its number, or {@code null}
 * @param inventoryName what its inventory is called
 * @param icon          the picture it is drawn with, or {@code null}
 * @param color         the colour of that picture, or {@code null}
 * @param loanId        the loan it is out on
 * @param until         the last day of the loan
 * @param overdue       whether that day has passed and the piece is not back
 */
public record BorrowedGearItem(
        int itemId,
        int inventoryId,
        String name,
        @Nullable String internalId,
        String inventoryName,
        @Nullable String icon,
        @Nullable String color,
        int loanId,
        LocalDate until,
        boolean overdue) {}
