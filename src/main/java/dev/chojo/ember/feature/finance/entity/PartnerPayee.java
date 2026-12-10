/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * Where the member of a reimbursement a partner station forwarded here is paid to. It stays on the reimbursement only
 * and never enters the address book or the members' bank details.
 *
 * @param reimbursementId the reimbursement
 * @param name            the member's name as the partner station sent it
 * @param iban            the member's IBAN, null where the partner station sent none or once it was removed
 * @param bic             the member's BIC, or null
 */
public record PartnerPayee(
        int reimbursementId,
        String name,
        String iban,
        @Nullable String bic) {}
