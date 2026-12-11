/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.util.List;

/**
 * An account of the station a reimbursement may be assigned to, with its funds, for whoever sorts reimbursements.
 * Only names are given, since sorting needs no money.
 *
 * @param accountId   the account
 * @param accountName what the account is called
 * @param funds       its funds that take reimbursements, the first fund first
 */
public record ReimbursementTarget(int accountId, String accountName, List<TargetFund> funds) {
    /**
     * A fund of the account.
     *
     * @param id   the fund
     * @param name what the fund is called
     */
    public record TargetFund(int id, String name) {}
}
