/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

/** A member filed a reimbursement with their station; it waits for whoever sorts reimbursements. */
public record ReimbursementSubmitted(
        int stationId, int reimbursementId, int memberId, String memberName, String description, long amountCents)
        implements DomainEvent {}
