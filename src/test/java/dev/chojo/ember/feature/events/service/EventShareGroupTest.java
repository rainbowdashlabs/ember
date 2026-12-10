/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.events.entity.PlacesKind;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.SharedEvent;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.transport.ServingPartner;
import dev.chojo.ember.feature.federationgroup.service.GroupFixture;
import dev.chojo.ember.feature.station.entity.Station;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Appointments shared with a federation group: served to the members the group holds a pair with, carrying the
 * group in {@code viaGroups}, reaching a member that joins later, gone for one that leaves and never reaching a
 * member marked as not paired. Places stay per partner and survive a rewrite of the share for a member reached
 * through the group.
 */
class EventShareGroupTest extends EventFederationTestBase {
    private GroupFixture groups;

    @BeforeEach
    void wireGroups() {
        groups = new GroupFixture(stationRepo, clusterRepo);
    }

    private static Station station(String name) {
        return stationRepo.create(name + " " + UUID.randomUUID());
    }

    private static StationEvent appointment(Station owner) {
        Instant start = Instant.now().plus(2, ChronoUnit.DAYS);
        return eventRepo.create(
                owner.id(),
                "Gemeinsame Übung",
                "",
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plus(2, ChronoUnit.HOURS),
                null,
                true,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
    }

    private Optional<SharedEvent> served(Station owner, Station reader, int eventId) {
        var row = federationRepo.findPartnerByStationAndRemoteUid(owner.id(), reader.uid());
        if (row.isEmpty()) return Optional.empty();
        return hostService.serveEvents(new ServingPartner(row.get(), reader.uid())).stream()
                .filter(event -> event.id() == eventId)
                .findFirst();
    }

    @Test
    void anAppointmentSharedWithAGroupReachesItsMembersAsTheyComeAndGo() {
        var owner = station("Termin Halter");
        var member = station("Termin Mitglied");
        var later = station("Termin Später");
        var outsider = station("Termin Außen");
        federationService.acceptInvite(
                outsider.id(), owner.id(), federationService.ensureStationKey(owner.id()), null, null);
        var groupUid = groups.groupOf(owner, member);
        var event = appointment(owner);

        shareService.share(event, ShareScope.SPECIFIC, List.of(), List.of(groupUid));

        assertEquals(
                List.of(groupUid),
                served(owner, member, event.id()).orElseThrow().viaGroups());
        assertTrue(served(owner, outsider, event.id()).isEmpty());
        assertEquals(
                List.of(groupUid),
                shareService.findShareGroups(
                        shareService.findShareByEvent(event.id()).orElseThrow().id()));

        assertEquals(
                List.of(groupUid),
                clientService.browseFederatedEvents(member.id()).stream()
                        .filter(item -> item.event().id() == event.id())
                        .findFirst()
                        .orElseThrow()
                        .event()
                        .viaGroups());

        groups.join(groupUid, owner, later);
        assertTrue(served(owner, later, event.id()).isPresent());

        groups.leave(groupUid, member);
        assertTrue(served(owner, member, event.id()).isEmpty());
    }

    @Test
    void aMemberMarkedAsNotPairedIsNotReached() {
        var owner = station("Termin Halter");
        var member = station("Termin Mitglied");
        var excluded = station("Termin Ausgenommen");
        var groupUid = groups.groupOf(owner, member, excluded);
        groups.exclude(groupUid, owner, excluded, true);
        var event = appointment(owner);

        shareService.share(event, ShareScope.SPECIFIC, List.of(), List.of(groupUid));

        assertTrue(served(owner, member, event.id()).isPresent());
        assertTrue(served(owner, excluded, event.id()).isEmpty());
    }

    @Test
    void anAppointmentSharedByNameOrWithEveryPartnerCarriesNoGroup() {
        var owner = station("Termin Halter");
        var member = station("Termin Mitglied");
        groups.groupOf(owner, member);
        var event = appointment(owner);

        shareService.share(event, ShareScope.ALL_PARTNERS, List.of(), null);
        assertEquals(List.of(), served(owner, member, event.id()).orElseThrow().viaGroups());

        shareService.share(event, ShareScope.SPECIFIC, List.of(groups.pair(owner, member)), null);
        assertEquals(List.of(), served(owner, member, event.id()).orElseThrow().viaGroups());
    }

    @Test
    void onlyGroupsOfTheStationAreNamed() {
        var owner = station("Termin Halter");
        var stranger = station("Termin Fremd");
        var foreign = groups.groupOf(stranger);
        var event = appointment(owner);

        var refusal = assertThrows(
                RefusalResponse.class,
                () -> shareService.share(event, ShareScope.SPECIFIC, List.of(), List.of(foreign)));
        assertEquals(FederationRefusal.SHARE_GROUP_NOT_JOINED, refusal.refusal());
        assertTrue(shareService.findShareByEvent(event.id()).isEmpty());
    }

    @Test
    void placesOfAMemberReachedThroughTheGroupStayWhileTheGroupIsNamed() {
        var owner = station("Termin Halter");
        var member = station("Termin Mitglied");
        var groupUid = groups.groupOf(owner, member);
        var event = appointment(owner);
        int memberRow = groups.pair(owner, member);
        shareService.share(event, ShareScope.SPECIFIC, List.of(), List.of(groupUid));

        placesService.arrange(PlacesKind.APPOINTMENT, owner.id(), event.id(), memberRow, 3, true);
        shareService.share(event, ShareScope.SPECIFIC, List.of(), List.of(groupUid));
        assertEquals(
                3,
                placesService
                        .arrangement(PlacesKind.APPOINTMENT, event.id(), memberRow)
                        .slotBudget());

        shareService.share(event, ShareScope.SPECIFIC, List.of(), List.of());
        assertTrue(
                placesService.arrangements(PlacesKind.APPOINTMENT, event.id()).isEmpty());
    }

    @Test
    void aGroupTheStationLeftIsDroppedWhenTheShareIsSavedAgain() {
        var owner = station("Termin Halter");
        var member = station("Termin Mitglied");
        var host = station("Termin Gastgeber");
        var left = groups.groupOf(host, owner);
        var kept = groups.groupOf(owner, member);
        var event = appointment(owner);
        shareService.share(event, ShareScope.SPECIFIC, List.of(), List.of(left, kept));
        groups.leave(left, owner);
        int shareId = shareService.findShareByEvent(event.id()).orElseThrow().id();
        var readBack = shareService.findShareGroups(shareId);

        shareService.share(event, ShareScope.SPECIFIC, List.of(), readBack);

        assertEquals(List.of(kept), shareService.findShareGroups(shareId));
    }
}
