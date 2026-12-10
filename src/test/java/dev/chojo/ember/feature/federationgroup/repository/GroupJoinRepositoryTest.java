/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.repository;

import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The requests to join groups elsewhere as they are stored: opened, asked about, closed and given up. */
class GroupJoinRepositoryTest extends RepositoryTestBase {
    private final GroupJoinRepository repository = new GroupJoinRepository();
    private Station station;

    @BeforeEach
    void setup() {
        station = stationRepo.create("Beitritt " + UUID.randomUUID());
    }

    @AfterEach
    void cleanup() {
        stationRepo.delete(station.id());
    }

    @Test
    void aRequestIsOpenedAskedAboutAndClosed() {
        var group = UUID.randomUUID();

        var join = repository.open(station.id(), group, "https://host.example");
        assertNull(join.checkedAt());
        assertTrue(repository.findDue(Instant.now()).stream().anyMatch(due -> due.id() == join.id()));

        repository.markChecked(join.id());
        var checked = repository.findOpen(group).getFirst();
        assertNotNull(checked.checkedAt());
        assertTrue(repository.findDue(checked.checkedAt().minusSeconds(1)).stream()
                .noneMatch(due -> due.id() == join.id()));

        var again = repository.open(station.id(), group, "https://moved.example");
        assertEquals(join.id(), again.id());
        assertEquals("https://moved.example", again.hostBaseUrl());
        assertNull(again.checkedAt());

        repository.close(station.id(), group);
        assertTrue(repository.findOpen(group).isEmpty());
    }

    @Test
    void aStationFindsItsOpenRequests() {
        var first = repository.open(station.id(), UUID.randomUUID(), "https://one.example");
        var second = repository.open(station.id(), UUID.randomUUID(), "https://two.example");

        var open = repository.findOfStation(station.id());

        assertEquals(2, open.size());
        assertTrue(open.containsAll(List.of(first, second)));
        repository.close(station.id(), first.groupUid());
        assertEquals(List.of(second), repository.findOfStation(station.id()));
        assertTrue(repository.findOfStation(-1).isEmpty());
    }

    @Test
    void oldRequestsAreGivenUp() {
        var group = UUID.randomUUID();
        repository.open(station.id(), group, "https://host.example");

        repository.closeOpenedBefore(Instant.now().minus(Duration.ofHours(1)));
        assertEquals(1, repository.findOpen(group).size());
        assertTrue(repository.closeOpenedBefore(Instant.now().plus(Duration.ofMinutes(1))) >= 1);
        assertTrue(repository.findOpen(group).isEmpty());
    }
}
