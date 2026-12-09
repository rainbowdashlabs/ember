/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;
import org.jspecify.annotations.Nullable;

/**
 * A reimbursement was assigned to an account and fund; it waits for their bookkeepers.
 *
 * @param stationId       the station
 * @param reimbursementId the reimbursement
 * @param accountId       the account it is assigned to
 * @param fundId          the fund it is assigned to
 * @param memberId        the member who filed it, or null once they are gone
 * @param memberName      the member's name as the receipt carries it
 * @param description     what the money was laid out for
 * @param assignedBy      the member who assigned it, or null for one a partner station forwarded here
 */
public record ReimbursementAssigned(
        int stationId,
        int reimbursementId,
        int accountId,
        int fundId,
        @Nullable Integer memberId,
        String memberName,
        String description,
        @Nullable Integer assignedBy)
        implements DomainEvent {}
