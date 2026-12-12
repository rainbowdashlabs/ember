/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.events.DuesOverdue;
import dev.chojo.ember.event.events.DuesOwed;
import dev.chojo.ember.event.events.DuesPaid;
import dev.chojo.ember.event.events.MemberJoinDateChanged;
import dev.chojo.ember.event.events.StationAudienceChanged;
import dev.chojo.ember.feature.finance.service.FinanceDuesPeriodService;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Who hears about dues: the members who owe them, and a member whose dues are paid in full. */
class DuesHandlersTest {
    private static final int STATION = 23;

    private final Notifier notifier = mock(Notifier.class);

    /**
     * Each member a plan takes in is notified once of what they owe, with the amount, the payee, the IBAN and the
     * purpose; dues on an account without an IBAN read with the payee and the purpose only.
     */
    @Test
    void owedDuesGoToEachMemberWithWhereToPay() {
        new DuesOwedHandler(notifier)
                .handle(new DuesOwed(
                        STATION,
                        1,
                        "Beitrag 2027",
                        "MEMBERSHIP_FEE",
                        List.of(
                                new DuesOwed.Owed(4, 6000, "Förderverein", "DE89370400440532013000", "B7K3F9Q Beitrag"),
                                new DuesOwed.Owed(9, 2400, "Kasse", null, "B4MX2PH Beitrag"))));

        var transfer = ArgumentCaptor.forClass(NotificationData.class);
        verify(notifier)
                .notify(
                        eq(StationAudience.member(4)),
                        eq(NotificationType.FINANCE_DUES_OWED),
                        transfer.capture(),
                        eq(Delivery.EVERY_TIME));
        var cash = ArgumentCaptor.forClass(NotificationData.class);
        verify(notifier)
                .notify(
                        eq(StationAudience.member(9)),
                        eq(NotificationType.FINANCE_DUES_OWED),
                        cash.capture(),
                        eq(Delivery.EVERY_TIME));
        assertEquals(
                new NotificationParams.DuesOwed(
                        "Beitrag 2027",
                        "MEMBERSHIP_FEE",
                        6000L,
                        "Förderverein",
                        "DE89370400440532013000",
                        "B7K3F9Q Beitrag"),
                transfer.getValue().params());
        assertEquals("TRANSFER", transfer.getValue().params().variant());
        assertEquals("PAYEE", cash.getValue().params().variant());
        assertNull(new NotificationParams.DuesOwed("Beitrag 2026").variant());
    }

    /** Each member still owing after the due date is reminded once, with where to pay. */
    @Test
    void overdueDuesGoToEachMemberStillOwing() {
        new DuesOverdueHandler(notifier)
                .handle(new DuesOverdue(
                        STATION,
                        1,
                        "Beitrag 2027",
                        "MEMBERSHIP_FEE",
                        List.of(new DuesOwed.Owed(4, 3000, "Förderverein", "DE89370400440532013000", "B7K3F9Q"))));

        verify(notifier)
                .notify(
                        eq(StationAudience.member(4)),
                        eq(NotificationType.FINANCE_DUES_OVERDUE),
                        any(NotificationData.class),
                        eq(Delivery.EVERY_TIME));
    }

    /**
     * A change of a station's people brings its open periods in line; a change of an account alone does not, and a
     * changed join date carries the member.
     */
    @Test
    void peopleAndJoinDatesBringThePeriodsInLine() {
        var periods = mock(FinanceDuesPeriodService.class);

        new DuesPeopleChangedHandler(() -> periods).handle(StationAudienceChanged.at(STATION));
        new DuesPeopleChangedHandler(() -> periods).handle(StationAudienceChanged.ofAccount(7));
        new DuesJoinDateHandler(() -> periods).handle(new MemberJoinDateChanged(STATION, 9));

        verify(periods).reconcile(STATION, null);
        verify(periods).reconcile(STATION, 9);
        verify(periods, never()).reconcile(eq(0), any());
    }

    /** A member whose dues are paid in full is notified. */
    @Test
    void paidDuesGoToTheMember() {
        new DuesPaidHandler(notifier).handle(new DuesPaid(STATION, 3, 9, "Beitrag 2027", "COLLECTION"));

        var paid = ArgumentCaptor.forClass(NotificationData.class);
        verify(notifier)
                .notify(
                        eq(StationAudience.member(9)),
                        eq(NotificationType.FINANCE_DUES_PAID),
                        paid.capture(),
                        eq(Delivery.EVERY_TIME));
        assertEquals(
                new NotificationParams.DuesPaid("Beitrag 2027", "COLLECTION"),
                paid.getValue().params());
    }
}
