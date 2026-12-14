/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.feature.messages.repository.MessageRepository;
import dev.chojo.ember.feature.notifications.repository.NotificationRepository;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * The last band of the demo seed marks every seeded notification and message as mailed, so no digest mails the demo
 * accounts what the seed wrote.
 */
class DemoMailCaughtUpSeederTest {

    @Test
    void theSeedIsMarkedAsMailedInTheLastBand() {
        var notifications = mock(NotificationRepository.class);
        var messages = mock(MessageRepository.class);
        var seeder = new DemoMailCaughtUpSeeder(notifications, messages);

        seeder.seed(null);

        assertEquals(DemoSeeder.MAILS_CAUGHT_UP, seeder.order());
        verify(notifications).markAllEmailed();
        verify(messages).markDigestedUpTo(any(Instant.class), eq(List.of()));
    }
}
