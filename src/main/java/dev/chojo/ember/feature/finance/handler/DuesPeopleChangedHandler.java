/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.StationAudienceChanged;
import dev.chojo.ember.feature.finance.service.FinanceDuesPeriodService;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/**
 * Somebody joined or left a station, or a group or tag changed, so the open periods of its standing fees take in
 * and let go of members once the change has landed.
 */
@Singleton
public class DuesPeopleChangedHandler implements DomainEventHandler<StationAudienceChanged> {
    private final Provider<FinanceDuesPeriodService> periods;

    @Inject
    public DuesPeopleChangedHandler(Provider<FinanceDuesPeriodService> periods) {
        this.periods = periods;
    }

    @Override
    public Class<StationAudienceChanged> eventType() {
        return StationAudienceChanged.class;
    }

    @Override
    public void handle(StationAudienceChanged event) {
        int stationId = event.stationId();
        if (stationId > 0) Transactions.afterCommit(() -> periods.get().reconcile(stationId, null));
    }
}
