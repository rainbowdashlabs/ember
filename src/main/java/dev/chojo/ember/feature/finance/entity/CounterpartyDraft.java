/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * A counterparty as somebody enters it.
 *
 * @param iban the IBAN as typed, spaces allowed
 */
public record CounterpartyDraft(
        @Nullable String name,
        @Nullable String iban,
        @Nullable String bic,
        @Nullable String address,
        @Nullable String email,
        @Nullable String note) {}
