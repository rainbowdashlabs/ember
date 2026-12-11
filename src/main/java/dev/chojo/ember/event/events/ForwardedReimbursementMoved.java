/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

/**
 * The partner station a reimbursement was forwarded to reported it approved or paid.
 *
 * @param stationId       the station it was filed with
 * @param reimbursementId the reimbursement
 * @param memberId        the member who filed it
 * @param description     what the money was laid out for
 * @param paid            whether it was paid, rather than approved
 */
public record ForwardedReimbursementMoved(
        int stationId, int reimbursementId, int memberId, String description, boolean paid) implements DomainEvent {}
