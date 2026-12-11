/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

/** A bookkeeper turned down a reimbursement, with a reason for the member. */
public record ReimbursementRejected(int stationId, int reimbursementId, int memberId, String description, String reason)
        implements DomainEvent {}
