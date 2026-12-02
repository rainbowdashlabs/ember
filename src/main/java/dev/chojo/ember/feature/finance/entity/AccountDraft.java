/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * The values of an account as somebody enters them, before they are checked and stored.
 *
 * @param iban          the IBAN as typed, spaces allowed; checked and stored without them
 * @param openToMembers whether every member of the station reads it as a viewer
 */
public record AccountDraft(
        int holderId,
        @Nullable String name,
        @Nullable AccountKind kind,
        @Nullable String iban,
        @Nullable String bic,
        @Nullable String bankName,
        boolean openToMembers) {}
