/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.repository;

import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The groups handed to another host, as they are recorded, replaced, forgotten and swept away. */
class GroupHandoverRepositoryTest extends RepositoryTestBase {
    private final GroupHandoverRepository repository = new GroupHandoverRepository();

    @Test
    void aHandoverIsRecordedReplacedAndForgotten() {
        var group = UUID.randomUUID();

        repository.record(group, "https://first.example", "{}", "sig");
        repository.record(group, "https://second.example", "{\"v\":2}", "sig2");

        var handover = repository.find(group).orElseThrow();
        assertEquals("https://second.example", handover.newHostBaseUrl());
        assertEquals("{\"v\":2}", handover.rosterPayload());
        assertEquals("sig2", handover.rosterSignature());
        repository.forget(group);
        assertTrue(repository.find(group).isEmpty());
    }

    @Test
    void oldHandoversAreSweptAway() {
        var group = UUID.randomUUID();
        repository.record(group, "https://host.example", "{}", "sig");

        repository.deleteBefore(Instant.now().minus(Duration.ofHours(1)));
        assertTrue(repository.find(group).isPresent());
        assertTrue(repository.deleteBefore(Instant.now().plus(Duration.ofMinutes(1))) >= 1);
        assertTrue(repository.find(group).isEmpty());
    }
}
