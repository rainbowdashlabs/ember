/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.feature.messages.repository.MessageRepository;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The last band of the demo seed marks every seeded notification as mailed, so no digest mails the demo accounts
 * what the seed wrote.
 */
class DemoMailCaughtUpSeederTest extends RepositoryTestBase {

    @Test
    void theSeededNotificationsAreLeftForNoDigest() {
        var station = stationRepo.create("Caught Up " + System.nanoTime());
        var account = accountRepo.create("caught-up-" + System.nanoTime() + "@test.com", "Caught", "Up");
        var member = stationMemberRepo.create(station.id(), account.id());
        notificationRepo.insertForStation(
                StationAudience.member(member.id()),
                NotificationType.NEW_NEWS,
                NotificationData.of(new NotificationParams.NewNews("Geseedet", null, null)),
                Delivery.EVERY_TIME);
        var seeder = new DemoMailCaughtUpSeeder(notificationRepo, new MessageRepository());

        seeder.seed(null);

        assertEquals(DemoSeeder.MAILS_CAUGHT_UP, seeder.order());
        assertTrue(notificationRepo.findWaitingForDigest().isEmpty());
    }
}
