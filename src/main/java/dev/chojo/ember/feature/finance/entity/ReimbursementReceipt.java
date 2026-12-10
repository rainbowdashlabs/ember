/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * What an invoice that is the receipt of a reimbursement needs to know about it to decide who reads it.
 *
 * @param memberId  the member who filed the reimbursement, null once the member is gone
 * @param accountId the account the reimbursement is assigned to, null while it waits to be sorted
 * @param fundId    the fund it is assigned to, null while it waits to be sorted
 */
public record ReimbursementReceipt(
        @Nullable Integer memberId,
        @Nullable Integer accountId,
        @Nullable Integer fundId) {}
