/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.LendingStatusChanged;
import dev.chojo.ember.feature.lending.service.GuestLoanMails;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Writes the guest of a loan that moved on. */
@Singleton
public class GuestLoanStatusMailHandler implements DomainEventHandler<LendingStatusChanged> {
    private final GuestLoanMails mails;

    @Inject
    public GuestLoanStatusMailHandler(GuestLoanMails mails) {
        this.mails = mails;
    }

    @Override
    public Class<LendingStatusChanged> eventType() {
        return LendingStatusChanged.class;
    }

    @Override
    public void handle(LendingStatusChanged event) {
        mails.statusChanged(event.requestId(), event.status(), event.stationId(), event.reason());
    }
}
