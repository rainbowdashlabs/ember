/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/** The values of a holder as somebody enters them, before they are checked and stored. */
public record HolderDraft(
        @Nullable String name,
        @Nullable String address,
        @Nullable String taxNumber,
        @Nullable String taxOffice,
        @Nullable LocalDate exemptionNoticeDate,
        @Nullable String exemptPurposes,
        @Nullable String signatory,
        @Nullable String vatNote) {}
