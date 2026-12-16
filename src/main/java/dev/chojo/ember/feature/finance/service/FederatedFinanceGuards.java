/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.UUID;

/**
 * Station checks for the routes reaching a partner station's finances: the station of the path is a partner of
 * the caller's station that shares its finances with it. Whether the caller reaches the account or budget asked
 * for, the services decide, and the partner station decides again.
 */
@Singleton
public class FederatedFinanceGuards {
    private final FinancePartnerService partners;

    @Inject
    public FederatedFinanceGuards(FinancePartnerService partners) {
        this.partners = partners;
    }

    /**
     * The partner station of the path, sharing its finances with the caller's station.
     *
     * @param session    the caller
     * @param stationUid the station of the path
     * @return the station's identity
     */
    public UUID requireSharingStation(StationSession session, UUID stationUid) {
        partners.requireSharingPartner(session.stationId(), stationUid);
        return stationUid;
    }
}
