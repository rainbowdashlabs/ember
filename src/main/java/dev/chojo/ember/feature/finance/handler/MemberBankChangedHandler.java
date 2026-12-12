/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.MemberBankChanged;
import dev.chojo.ember.feature.finance.service.ReimbursementHandlers;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.Objects;

/**
 * Notifies the member, their guardians and the other bookkeepers of whole accounts when somebody who keeps the books
 * changed or removed a member's bank details for them, so a payout cannot be redirected unseen. The one who changed
 * them is not notified.
 */
@Singleton
public class MemberBankChangedHandler implements DomainEventHandler<MemberBankChanged> {
    private final Notifier notifier;
    private final ReimbursementHandlers handlers;
    private final Provider<MemberNameResolver> names;

    /**
     * Creates the handler.
     *
     * @param notifier the notifications
     * @param handlers who keeps the books of which account
     * @param names    the member's name as the notice shows it, asked for when a notice goes out, since the names
     *                 depend on services that need the event bus this handler is part of
     */
    @Inject
    public MemberBankChangedHandler(
            Notifier notifier, ReimbursementHandlers handlers, Provider<MemberNameResolver> names) {
        this.notifier = notifier;
        this.handlers = handlers;
        this.names = names;
    }

    @Override
    public Class<MemberBankChanged> eventType() {
        return MemberBankChanged.class;
    }

    @Override
    public void handle(MemberBankChanged event) {
        var bookkeepers = ReimbursementHandlers.anyBookkeeper(handlers.bookkeepers(event.stationId()));
        var audience = StationAudience.household(List.of(event.memberId()))
                .and(StationAudience.members(bookkeepers))
                .except(event.actorMemberId());
        notifier.notify(
                audience,
                NotificationType.FINANCE_BANK_CHANGED,
                NotificationData.of(
                        new NotificationParams.BankChanged(
                                Objects.requireNonNullElse(names.get().called(event.memberId()), ""),
                                event.actorName(),
                                event.maskedIban()),
                        NotificationLinks.ownFinances()),
                Delivery.EVERY_TIME);
    }
}
