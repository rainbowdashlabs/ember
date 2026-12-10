/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import dev.chojo.ember.feature.federation.entity.InventoryBlock;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * A block reserving own gear for an appointment, with the date of a series it is for and the line it answers.
 *
 * @param block     the block
 * @param eventDate the date it is for, or {@code null} for the whole appointment
 * @param needId    the line of the appointment it answers, or {@code null}
 */
public record ReservedBlock(
        InventoryBlock block,
        @Nullable LocalDate eventDate,
        @Nullable Integer needId) {}
