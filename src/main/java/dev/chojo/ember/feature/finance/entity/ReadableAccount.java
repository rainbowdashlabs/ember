/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

/**
 * An account a member reads, with what they may do on it: the whole account, or one fund of it only.
 *
 * @param access never {@link AccountAccess#NONE}
 * @param fundId the one fund the member reads or books, or null for the whole account
 */
public record ReadableAccount(
        FinanceAccount account,
        AccountAccess access,
        @Nullable Integer fundId) {

    /** The whole account. */
    public ReadableAccount(FinanceAccount account, AccountAccess access) {
        this(account, access, null);
    }

    /**
     * Whether the member reads the whole account and every fund of it.
     *
     * @return true unless the member reads one fund only
     */
    public boolean whole() {
        return fundId == null;
    }
}
