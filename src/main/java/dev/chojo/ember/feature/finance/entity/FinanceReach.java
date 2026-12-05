/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Set;

/**
 * What a member reaches of a station's finances: the accounts they read or keep the books of as a whole, and the funds
 * they read or keep the books of on accounts they do not keep as a whole. A record of an account, such as a dues plan
 * or an invoice, is reached through its account or through the fund it belongs to; a record without a fund belongs to
 * an account that is not split, since splitting puts every record into a fund.
 *
 * @param accounts the access to each account reached as a whole
 * @param funds    the access to each fund reached on its own
 */
public record FinanceReach(Map<Integer, AccountAccess> accounts, Map<Integer, AccountAccess> funds) {

    /**
     * Whether a record of an account, kept for a fund or for none, is read.
     *
     * @param accountId the account
     * @param fundId    the fund, or null
     * @return true when the account or the fund is read
     */
    public boolean reads(int accountId, @Nullable Integer fundId) {
        return accessTo(accountId, fundId).reads();
    }

    /**
     * Whether the books of a record of an account, kept for a fund or for none, are kept.
     *
     * @param accountId the account
     * @param fundId    the fund, or null
     * @return true when the books of the account or of the fund are kept
     */
    public boolean books(int accountId, @Nullable Integer fundId) {
        return accessTo(accountId, fundId).books();
    }

    /**
     * The accounts reached as a whole.
     *
     * @return their ids
     */
    public Set<Integer> accountIds() {
        return accounts.keySet();
    }

    /**
     * The funds reached on their own.
     *
     * @return their ids
     */
    public Set<Integer> fundIds() {
        return funds.keySet();
    }

    private AccountAccess accessTo(int accountId, @Nullable Integer fundId) {
        var whole = accounts.getOrDefault(accountId, AccountAccess.NONE);
        var own = fundId == null ? AccountAccess.NONE : funds.getOrDefault(fundId, AccountAccess.NONE);
        if (whole.books() || own.books()) return AccountAccess.BOOKKEEPER;
        if (whole.reads() || own.reads()) return AccountAccess.VIEWER;
        return AccountAccess.NONE;
    }
}
