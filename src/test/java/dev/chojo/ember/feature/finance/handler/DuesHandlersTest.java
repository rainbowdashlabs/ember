/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.events.DuesOwed;
import dev.chojo.ember.event.events.DuesPaid;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Who hears about dues: the members who owe them, and a member whose dues are paid in full. */
class DuesHandlersTest {
    private static final int STATION = 23;

    private final Notifier notifier = mock(Notifier.class);

    /** The members a plan takes in are notified of what they owe. */
    @Test
    void owedDuesGoToTheMembersWhoOweThem() {
        new DuesOwedHandler(notifier).handle(new DuesOwed(STATION, 1, "Beitrag 2027", List.of(4, 9)));

        verify(notifier)
                .notify(
                        eq(StationAudience.members(List.of(4, 9))),
                        eq(NotificationType.FINANCE_DUES_OWED),
                        any(NotificationData.class),
                        eq(Delivery.EVERY_TIME));
    }

    /** A member whose dues are paid in full is notified. */
    @Test
    void paidDuesGoToTheMember() {
        new DuesPaidHandler(notifier).handle(new DuesPaid(STATION, 3, 9, "Beitrag 2027"));

        verify(notifier)
                .notify(
                        eq(StationAudience.member(9)),
                        eq(NotificationType.FINANCE_DUES_PAID),
                        any(NotificationData.class),
                        eq(Delivery.EVERY_TIME));
    }
}
