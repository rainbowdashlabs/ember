/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.feature.messages.repository.MessageRepository;
import dev.chojo.ember.feature.notifications.repository.NotificationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.time.Instant;
import java.util.List;

/**
 * Marks the seeded notifications and messages as already mailed.
 *
 * <p>The seed writes notifications and messages for every demo account. Left unmailed, the digests would mail all
 * of them on their next sweep, one mail per account, which is what a demo that sends mail through a dev mail server
 * must not do on every reset.
 */
@Singleton
public class DemoMailCaughtUpSeeder implements DemoSeeder {
    private final NotificationRepository notifications;
    private final MessageRepository messages;

    @Inject
    public DemoMailCaughtUpSeeder(NotificationRepository notifications, MessageRepository messages) {
        this.notifications = notifications;
        this.messages = messages;
    }

    @Override
    public int order() {
        return MAILS_CAUGHT_UP;
    }

    @Override
    public void seed(DemoRunContext run) {
        notifications.markAllEmailed();
        messages.markDigestedUpTo(Instant.now(), List.of());
    }
}
