/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.Instant;

/**
 * A time a closed financial year was opened again, as the year's record shows it.
 *
 * @param closedAt   when it had been closed
 * @param closedBy   who had closed it, or null when unknown
 * @param reopenedAt when it was reopened
 * @param reopenedBy who reopened it, or null when unknown
 * @param reason     why it was reopened
 */
public record FinanceYearReopening(
        Instant closedAt,
        @Nullable String closedBy,
        Instant reopenedAt,
        @Nullable String reopenedBy,
        String reason) {}
