/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

/**
 * Station checks for the booking routes: the account or booking of the path belongs to the caller's station
 * and is on an account the caller reads. Anything else answers as not being there.
 */
@Singleton
public class FinanceBookingGuards {
    private final FinanceAccessService access;
    private final FinanceBookingService bookings;

    @Inject
    public FinanceBookingGuards(FinanceAccessService access, FinanceBookingService bookings) {
        this.access = access;
        this.bookings = bookings;
    }

    /**
     * The account of the path, read by the caller.
     *
     * @param session   the caller
     * @param accountId the account
     * @return the account with the caller's access
     */
    public ReadableAccount requireAccount(StationSession session, int accountId) {
        return access.requireReadable(session, accountId);
    }

    /**
     * An account the caller reads, or one fund of it. Whoever reads one fund only names it.
     *
     * @param session   the caller
     * @param accountId the account
     * @param fundId    the fund, or null for the whole account
     * @return the account, narrowed to the fund when one is named
     */
    public ReadableAccount requireAccount(StationSession session, int accountId, @Nullable Integer fundId) {
        return fundId == null
                ? access.requireReadable(session, accountId)
                : access.requireReadableFund(session, accountId, fundId);
    }

    /**
     * The account a booking goes to, for whoever keeps the books of the whole account or of the fund named.
     *
     * @param session   the caller
     * @param accountId the account
     * @param fundId    the fund the booking names, or null
     * @return the account, narrowed to the fund for the people of a fund only
     */
    public ReadableAccount requireBookkeeper(StationSession session, int accountId, @Nullable Integer fundId) {
        return access.requireBookkeeperOfFund(session, accountId, fundId);
    }

    /**
     * The booking of the path, on an account the caller reads, or on a fund of it the caller reads.
     *
     * @param session   the caller
     * @param bookingId the booking
     * @return the booking
     */
    public FinanceBooking requireBooking(StationSession session, int bookingId) {
        return bookings.requireReadableBooking(session, bookingId);
    }
}
