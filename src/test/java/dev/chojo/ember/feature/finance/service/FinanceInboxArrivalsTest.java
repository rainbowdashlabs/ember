/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Invoices arriving in the inbox notify the sorters with one notice while it is unread: an upload leaves out its
 * uploader, a mail rule nobody.
 */
class FinanceInboxArrivalsTest {
    private static final int STATION = 9;

    private final FinanceInvoiceService invoices = mock(FinanceInvoiceService.class);
    private final FinanceAccessService access = mock(FinanceAccessService.class);
    private final ReimbursementHandlers handlers = mock(ReimbursementHandlers.class);
    private final Notifier notifier = mock(Notifier.class);
    private final StationAudience sorters = mock(StationAudience.class);
    private final StationAudience others = mock(StationAudience.class);
    private final FinanceInboxArrivals arrivals = new FinanceInboxArrivals(invoices, access, handlers, notifier);

    /** An upload puts the file into the inbox and notifies the sorters but the uploader, once while unread. */
    @Test
    void anUploadNotifiesTheOtherSorters() {
        var view = mock(InvoiceView.class);
        when(handlers.sorters(STATION)).thenReturn(sorters);
        when(sorters.except(TestSessions.MEMBER_ID)).thenReturn(others);
        when(invoices.upload(any(), isNull(), isNull(), any(), eq("Rechnung"), eq(InvoiceDirection.INCOMING)))
                .thenReturn(view);
        var session = StationSession.of(TestSessions.member(STATION));

        assertSame(view, arrivals.upload(session, () -> null, "Rechnung", InvoiceDirection.INCOMING));
        verify(notifier)
                .notify(
                        eq(others),
                        eq(NotificationType.FINANCE_INBOX_ARRIVED),
                        argThat(data -> data.params() instanceof NotificationParams.InboxArrived),
                        eq(Delivery.ONCE_WHILE_UNREAD));
    }

    /** A mail rule notifies every sorter. */
    @Test
    void aMailRuleNotifiesEverySorter() {
        when(handlers.sorters(STATION)).thenReturn(sorters);
        when(sorters.except(null)).thenReturn(sorters);

        arrivals.arrived(STATION, null);

        verify(notifier)
                .notify(eq(sorters), eq(NotificationType.FINANCE_INBOX_ARRIVED), any(), eq(Delivery.ONCE_WHILE_UNREAD));
    }
}
