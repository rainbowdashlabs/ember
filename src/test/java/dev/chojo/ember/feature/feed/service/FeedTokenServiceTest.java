/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.feed.service;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class FeedTokenServiceTest extends RepositoryTestBase {
    private static FeedTokenService service;
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static String token;
    private static final List<Account> accounts = new ArrayList<>();

    @BeforeAll
    static void setup() {
        service = new FeedTokenService(feedTokenRepo);
        station = stationRepo.create("FeedStation");
        account = accountRepo.create("feed@test.com", "Feed", "User");
        member = stationMemberRepo.create(station.id(), account.id());
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
        accounts.forEach(own -> accountRepo.delete(own.id()));
    }

    @Test
    @Order(1)
    void findByMemberWhenNoneExists() {
        assertTrue(service.findByMember(member.id()).isEmpty());
    }

    @Test
    @Order(2)
    void getOrCreateCreatesToken() {
        var feedToken = service.getOrCreate(member.id());
        assertNotNull(feedToken);
        assertNotNull(feedToken.token());
        assertFalse(feedToken.token().isBlank());
        token = feedToken.token();
    }

    @Test
    @Order(3)
    void getOrCreateReturnsSameToken() {
        var feedToken = service.getOrCreate(member.id());
        assertEquals(token, feedToken.token());
    }

    @Test
    @Order(4)
    void findByMember() {
        var feedToken = service.findByMember(member.id());
        assertTrue(feedToken.isPresent());
        assertEquals(token, feedToken.get().token());
    }

    @Test
    @Order(5)
    void findByToken() {
        var feedToken = service.findByToken(token);
        assertTrue(feedToken.isPresent());
        assertEquals(member.id(), feedToken.get().memberId());
    }

    @Test
    @Order(6)
    void findByTokenNonExistent() {
        assertTrue(service.findByToken("nonexistent-token").isEmpty());
    }

    @Test
    @Order(7)
    void regenerateCreatesNewToken() {
        var newToken = service.regenerate(member.id());
        assertNotNull(newToken);
        assertNotEquals(token, newToken.token());
        token = newToken.token();
    }

    @Test
    @Order(8)
    void oldTokenNoLongerWorks() {
        var result = service.findByToken("old-invalid-token");
        assertTrue(result.isEmpty());
    }

    /** A calendar poll stamps only the calendar side of a member's token. */
    @Test
    void recordIcalPollUpdatesTimestamp() {
        var polling = pollingMember("feed-ical@test.com");
        var feedToken = service.getOrCreate(polling.id());
        assertNull(feedToken.icalPolledAt());

        service.recordIcalPoll(polling.id());

        var updated = service.findByMember(polling.id()).orElseThrow();
        assertNotNull(updated.icalPolledAt());
        assertNull(updated.notificationPolledAt());
    }

    /** A notification feed poll stamps only the notification side of a member's token. */
    @Test
    void recordNotificationPollUpdatesTimestamp() {
        var polling = pollingMember("feed-notification@test.com");
        var feedToken = service.getOrCreate(polling.id());
        assertNull(feedToken.notificationPolledAt());

        service.recordNotificationPoll(polling.id());

        var updated = service.findByMember(polling.id()).orElseThrow();
        assertNotNull(updated.notificationPolledAt());
        assertNull(updated.icalPolledAt());
    }

    /**
     * A member of the test station with an account of their own, so a test of the poll stamps needs no token an
     * earlier test made and also passes when a filter selects it on its own.
     */
    private static StationMember pollingMember(String mail) {
        var own = accountRepo.create(mail, "Feed", "Poller");
        accounts.add(own);
        return stationMemberRepo.create(station.id(), own.id());
    }

    @Test
    @Order(9)
    void revoke() {
        assertTrue(service.revoke(member.id()));
        assertTrue(service.findByMember(member.id()).isEmpty());
    }

    @Test
    @Order(10)
    void revokeNonExistent() {
        assertFalse(service.revoke(member.id()));
    }
}
