/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.LendingMessageSent;
import dev.chojo.ember.feature.lending.service.GuestLoanMails;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/** Writes the guest of a loan that the lending station wrote on. */
@Singleton
public class GuestLoanMessageMailHandler implements DomainEventHandler<LendingMessageSent> {
    private final GuestLoanMails mails;

    @Inject
    public GuestLoanMessageMailHandler(GuestLoanMails mails) {
        this.mails = mails;
    }

    @Override
    public Class<LendingMessageSent> eventType() {
        return LendingMessageSent.class;
    }

    @Override
    public void handle(LendingMessageSent event) {
        mails.stationWrote(event.requestId(), event.stationId());
    }
}
