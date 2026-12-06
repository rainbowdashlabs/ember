/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.transport.FederationTransport;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceExpectedRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;

import static org.mockito.Mockito.mock;

/** Builds the payments partners expect for a test that has no partners to report to. */
public final class FinanceExpectedServices {
    private FinanceExpectedServices() {}

    /**
     * The payments partners expect, over the given bookings, reporting to nobody.
     *
     * @param bookings the bookings
     * @return the service, running its reports on the calling thread
     */
    public static FinanceExpectedService withoutPartners(FinanceBookingService bookings) {
        return new FinanceExpectedService(
                new FinanceExpectedRepository(),
                bookings,
                new FinanceCategoryRepository(),
                new FinanceFundRepository(),
                new FederationRepository(),
                mock(FederationTransport.class),
                Runnable::run);
    }
}
