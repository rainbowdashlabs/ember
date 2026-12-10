/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Finds the loans to guests and members a station lends: the ones that carry charges, a billing address and an
 * invoice. A loan of another station reads as not there; a loan between stations is refused, since it is never
 * invoiced.
 */
@Singleton
public class BorrowerLoans {
    private final LendingRepository loans;
    private final StationRepository stations;

    @Inject
    public BorrowerLoans(LendingRepository loans, StationRepository stations) {
        this.loans = loans;
        this.stations = stations;
    }

    /**
     * A loan to a guest or a member of the station.
     *
     * @param stationId the station lending the gear
     * @param requestId the loan
     * @return the loan
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan is not the station's or is a loan between
     *                                                     stations
     */
    public LendingRequest requireOwned(int stationId, int requestId) {
        var loan = loans.findRequestById(requestId)
                .filter(found -> found.owningStationUid().equals(stations.requireUid(stationId)))
                .orElseThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS::raise);
        if (loan.borrowerKind() == BorrowerKind.STATION) {
            throw FederationRefusal.LENDING_CHARGES_ONLY_FOR_BORROWERS.raise();
        }
        return loan;
    }

    /**
     * The station on this instance that lends a loan.
     *
     * @param loan the loan
     * @return the station's id
     */
    public int stationOf(LendingRequest loan) {
        return stations.findHereByUid(loan.owningStationUid())
                .map(station -> station.id())
                .orElseThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS::raise);
    }
}
