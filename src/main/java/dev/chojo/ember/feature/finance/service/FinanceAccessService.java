/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.List;

/**
 * Who may read and book on which finance account.
 *
 * <p>An account is read by the people named among its bookkeepers or its viewers, or by every member when it
 * is open to members, and booked on by its bookkeepers. Nobody gets through for holding a permission: an account
 * naming nobody is closed to everybody, the people who set up the station's finances included, until they name
 * themselves. An account another station keeps, or one the reader may not read, is answered as not being there.
 */
@Singleton
public class FinanceAccessService {
    private final FinanceAccountRepository accounts;
    private final RestrictionService restrictions;

    @Inject
    public FinanceAccessService(FinanceAccountRepository accounts, RestrictionService restrictions) {
        this.accounts = accounts;
        this.restrictions = restrictions;
    }

    /**
     * What a member may do on an account.
     *
     * @param account  the account, of the member's station
     * @param memberId the member
     * @return the access, {@link AccountAccess#NONE} when they are named in neither audience and the account is
     *     not open to every member
     */
    public AccountAccess accessOf(FinanceAccount account, int memberId) {
        if (restrictions.restrictedTo(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, account.id(), memberId)) {
            return AccountAccess.BOOKKEEPER;
        }
        if (account.openToMembers()
                || restrictions.restrictedTo(RestrictionType.FINANCE_ACCOUNT_VIEWERS, account.id(), memberId)) {
            return AccountAccess.VIEWER;
        }
        return AccountAccess.NONE;
    }

    /**
     * The accounts of the caller's station they read, with what they may do on each.
     *
     * @param session the caller
     * @return the accounts, archived ones last
     */
    public List<ReadableAccount> readable(StationSession session) {
        return accounts.findReadableBy(session.stationId(), session.member().id());
    }

    /**
     * An account of the caller's station they read.
     *
     * @param session   the caller
     * @param accountId the account
     * @return the account with their access
     */
    public ReadableAccount requireReadable(StationSession session, int accountId) {
        var account = accounts.findById(accountId)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
        var access = accessOf(account, session.member().id());
        if (!access.reads()) throw FinanceRefusal.ACCOUNT_NOT_HERE.raise();
        return new ReadableAccount(account, access);
    }

    /**
     * Refuses a caller who keeps the books of no account of their station. The address book and members'
     * bank details are theirs to read, because they are the ones who pay.
     *
     * @param session the caller
     */
    public void requireKeepsBooks(StationSession session) {
        boolean keepsBooks =
                readable(session).stream().anyMatch(account -> account.access().books());
        if (!keepsBooks) throw FinanceRefusal.KEEPS_NO_BOOKS.raise();
    }

    /**
     * Whether the caller sorts the station's invoice inbox: they set up the finances or keep the books of an
     * account.
     *
     * @param session the caller
     * @return true when they sort the inbox
     */
    public boolean sortsInbox(StationSession session) {
        return sortsInbox(session, readable(session));
    }

    /**
     * Whether the caller sorts the station's invoice inbox, given the accounts they read.
     *
     * @param session  the caller
     * @param readable the accounts of the caller's station they read
     * @return true when they hold {@link StationPermission#FINANCE_MANAGER} or keep the books of one of them
     */
    static boolean sortsInbox(StationSession session, List<ReadableAccount> readable) {
        return session.hasPermission(StationPermission.FINANCE_MANAGER)
                || readable.stream().anyMatch(account -> account.access().books());
    }

    /**
     * An account of the caller's station they keep the books of.
     *
     * @param session   the caller
     * @param accountId the account
     * @return the account
     */
    public FinanceAccount requireBookkeeper(StationSession session, int accountId) {
        var readable = requireReadable(session, accountId);
        if (!readable.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        return readable.account();
    }
}
