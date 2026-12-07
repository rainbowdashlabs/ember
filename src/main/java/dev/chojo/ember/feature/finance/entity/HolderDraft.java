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
 * @param vatLiable           whether the holder is liable to VAT; left out, a new holder is not liable and a holder
 *                            being changed keeps what it is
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
        @Nullable Boolean vatLiable) {

    /**
     * The values of a holder not liable to VAT.
     *
     * @param name                the holder's name
     * @param address             its postal address
     * @param taxNumber           its tax number
     * @param taxOffice           the tax office that granted its exemption
     * @param exemptionKind       what kind of notice the tax privilege rests on
     * @param exemptionNoticeDate the date of the notice
     * @param exemptionPeriodFrom the first year of the assessment period
     * @param exemptionPeriodTo   the last year of the assessment period
     * @param exemptPurposes      the purposes it is exempt for
     * @param signatory           who signs its documents
     * @param vatNote             what its invoices state about VAT
     */
    public HolderDraft(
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
            @Nullable String vatNote) {
        this(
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
                null);
    }

    /**
     * The same values with whether the holder is liable to VAT.
     *
     * @param liable whether the holder is liable to VAT
     * @return the draft
     */
    public HolderDraft withVatLiable(boolean liable) {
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
                liable);
    }
}
