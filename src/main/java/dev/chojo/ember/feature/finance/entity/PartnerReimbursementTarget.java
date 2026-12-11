/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.util.UUID;

/**
 * An account a partner station shares with this one that a reimbursement may be forwarded to, for whoever sorts
 * reimbursements and keeps its books through the share. Its funds are read from the partner station by its station
 * and account identity; where only one fund is shared, the reimbursement goes to that fund.
 *
 * @param partnerAccountId the account as this station knows it
 * @param accountName      what the partner station calls it
 * @param partnerName      the partner station
 * @param stationUid       the partner station's public identity
 * @param accountUid       the account's public identity at the partner station
 */
public record PartnerReimbursementTarget(
        int partnerAccountId, String accountName, String partnerName, UUID stationUid, UUID accountUid) {}
