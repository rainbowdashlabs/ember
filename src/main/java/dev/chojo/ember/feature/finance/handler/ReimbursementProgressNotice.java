/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;

/** The one notice a member gets when their reimbursement moves on, approved or paid, wherever that happened. */
final class ReimbursementProgressNotice {
    private ReimbursementProgressNotice() {}

    /**
     * Notifies a member that their reimbursement moved on, with a link to their own finances.
     *
     * @param notifier    where notices go
     * @param memberId    the member who filed it
     * @param type        approved or paid
     * @param description what the money was laid out for
     */
    static void send(Notifier notifier, int memberId, NotificationType type, String description) {
        notifier.notify(
                StationAudience.member(memberId),
                type,
                NotificationData.of(
                        new NotificationParams.ReimbursementProgress(description), NotificationLinks.ownFinances()),
                Delivery.EVERY_TIME);
    }
}
