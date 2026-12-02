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
     * The booking of the path, on an account the caller reads.
     *
     * @param session   the caller
     * @param bookingId the booking
     * @return the booking
     */
    public FinanceBooking requireBooking(StationSession session, int bookingId) {
        return bookings.requireReadableBooking(session, bookingId);
    }
}
