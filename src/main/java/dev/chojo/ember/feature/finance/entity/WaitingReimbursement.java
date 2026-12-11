/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * A running reimbursement whose receipt is still there, with only what decides who it waits for, read to count it
 * without loading the whole reimbursement.
 *
 * @param memberId  the member who filed it, null once the member is gone
 * @param accountId the account it is assigned to, null while it waits to be sorted or is forwarded to a partner station
 * @param fundId    the fund it is assigned to, or null
 * @param status    where it stands
 */
public record WaitingReimbursement(
        @Nullable Integer memberId,
        @Nullable Integer accountId,
        @Nullable Integer fundId,
        ReimbursementStatus status) {}
