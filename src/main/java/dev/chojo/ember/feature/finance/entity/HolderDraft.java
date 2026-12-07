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
        @Nullable String vatNote) {}
