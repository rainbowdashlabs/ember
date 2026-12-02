/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;
import org.jspecify.annotations.Nullable;

/** A member filed a reimbursement; it waits for the bookkeepers of its account, or for whoever sorts the inbox. */
public record ReimbursementSubmitted(
        int stationId,
        int reimbursementId,
        @Nullable Integer accountId,
        int memberId,
        String memberName,
        String description,
        long amountCents)
        implements DomainEvent {}
