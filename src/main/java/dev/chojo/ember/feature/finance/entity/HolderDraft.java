/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * The values of a holder as somebody enters them, before they are checked and stored.
 *
 * @param exemptionKind       what kind of notice the tax privilege rests on; needed once a notice date is given
 * @param exemptionPeriodFrom the first year of the assessment period the exemption notice covers, or null
 * @param exemptionPeriodTo   the last year of that period, not before the first, or null; both are given or neither
 * @param receiptTemplateId the collective receipt template members draw their own donation receipts from; left
 *                          out, a holder keeps the one it has, and one that may issue donation receipts and has none
 *                          gets the station's starter template
 */
public record HolderDraft(
        @Nullable String name,
        @Nullable String address,
        @Nullable String taxNumber,
        @Nullable String taxOffice,
        @Nullable ExemptionKind exemptionKind,
        @Nullable LocalDate exemptionNoticeDate,
        @Nullable Integer exemptionPeriodFrom,
        @Nullable Integer exemptionPeriodTo,
        @Nullable String exemptPurposes,
        @Nullable String signatory,
        @Nullable String vatNote,
        @Nullable Integer receiptTemplateId) {

    /**
     * The same values with another receipt template.
     *
     * @param templateId the receipt template, or null for none
     * @return the draft
     */
    public HolderDraft withReceiptTemplate(@Nullable Integer templateId) {
        return new HolderDraft(
                name,
                address,
                taxNumber,
                taxOffice,
                exemptionKind,
                exemptionNoticeDate,
                exemptionPeriodFrom,
                exemptionPeriodTo,
                exemptPurposes,
                signatory,
                vatNote,
                templateId);
    }
}
