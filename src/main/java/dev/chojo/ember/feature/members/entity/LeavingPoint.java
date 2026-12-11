/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

import org.jspecify.annotations.Nullable;

/**
 * One open point of a member about to be marked former, as the reader may see it.
 *
 * @param kind        what is open
 * @param count       how many of it there are
 * @param amountCents what they come to in euro cents, null where the reader may not see amounts
 * @param name        the account or fund concerned, null where the point concerns none
 */
public record LeavingPoint(
        LeavingPointKind kind,
        int count,
        @Nullable Long amountCents,
        @Nullable String name) {}
