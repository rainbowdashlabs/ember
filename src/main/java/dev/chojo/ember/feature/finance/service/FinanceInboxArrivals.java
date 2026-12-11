/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.documents.service.DocumentIntake;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Notifies whoever sorts the invoice inbox that new invoices arrived there: through the inbox upload, through mail
 * filed by a rule, through the invoice handed in for a procurement and through a partner station's upload onto a
 * shared account. The receipts of reimbursements pass the inbox too but are announced as reimbursements. The notice
 * carries nothing about the invoice, so the sorters keep one unread notice however many invoices came; whoever
 * uploaded them is not notified.
 */
@Singleton
public class FinanceInboxArrivals {
    private final FinanceInvoiceService invoices;
    private final FinanceAccessService access;
    private final ReimbursementHandlers handlers;
    private final Notifier notifier;

    @Inject
    public FinanceInboxArrivals(
            FinanceInvoiceService invoices,
            FinanceAccessService access,
            ReimbursementHandlers handlers,
            Notifier notifier) {
        this.invoices = invoices;
        this.access = access;
        this.handlers = handlers;
        this.notifier = notifier;
    }

    /**
     * Puts an uploaded file into the inbox and notifies the other sorters.
     *
     * @param session   the caller, who sorts the inbox
     * @param file      the file
     * @param title     the title, or null for the file's name
     * @param direction whether the invoice was received or sent
     * @return the invoice
     */
    public InvoiceView upload(
            StationSession session,
            Supplier<DocumentIntake.Upload> file,
            @Nullable String title,
            InvoiceDirection direction) {
        var created = invoices.upload(access.actorOf(session), null, null, file, title, direction);
        arrived(session.stationId(), session.member().id());
        return created;
    }

    /**
     * Notifies the sorters of a station that invoices arrived in its inbox.
     *
     * @param stationId the station
     * @param uploader  the member who put them there, who is not notified, or null where a mail rule or a partner station put them there
     */
    public void arrived(int stationId, @Nullable Integer uploader) {
        notifier.notify(
                handlers.sorters(stationId).except(uploader),
                NotificationType.FINANCE_INBOX_ARRIVED,
                NotificationData.of(new NotificationParams.InboxArrived(), NotificationLinks.financeInvoices()),
                Delivery.ONCE_WHILE_UNREAD);
    }
}
