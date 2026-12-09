/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * An account a partner station shares with this one that a reimbursement may be forwarded to, for whoever sorts
 * reimbursements and keeps its books through the share. The partner station's bookkeepers decide the fund.
 *
 * @param partnerAccountId the account as this station knows it
 * @param accountName      what the partner station calls it
 * @param partnerName      the partner station
 */
public record PartnerReimbursementTarget(int partnerAccountId, String accountName, String partnerName) {}
