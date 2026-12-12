/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.MemberJoinDateChanged;
import dev.chojo.ember.feature.finance.service.FinanceDuesPeriodService;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/** A member's join date changed, which can move them into or out of the open periods of the standing fees. */
@Singleton
public class DuesJoinDateHandler implements DomainEventHandler<MemberJoinDateChanged> {
    private final Provider<FinanceDuesPeriodService> periods;

    @Inject
    public DuesJoinDateHandler(Provider<FinanceDuesPeriodService> periods) {
        this.periods = periods;
    }

    @Override
    public Class<MemberJoinDateChanged> eventType() {
        return MemberJoinDateChanged.class;
    }

    @Override
    public void handle(MemberJoinDateChanged event) {
        Transactions.afterCommit(() -> periods.get().reconcile(event.stationId(), event.memberId()));
    }
}
