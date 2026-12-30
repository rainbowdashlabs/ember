/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.events.entity.EventGroupContent;
import dev.chojo.ember.feature.events.entity.EventGroupDetails;
import dev.chojo.ember.feature.events.entity.EventGroupSetDraft;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventGroupRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static dev.chojo.ember.repository.EventGroupFixtures.part;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A station with a list of appointments for its beginners and one for its advanced members: each has its
 * own drills, and the summer party and the end of the year belong to both.
 */
class EventAudienceFilterTest extends RepositoryTestBase {
    private final EventAudienceFilter filter = new EventAudienceFilter(restrictionService, new EventGroupRepository());

    private Station station;
    private int beginners;
    private int advanced;

    @BeforeEach
    void setup() {
        station = stationRepo.create("Audience filter Station");
        beginners = memberGroupRepo.create(station.id(), "Anfänger").id();
        advanced = memberGroupRepo.create(station.id(), "Fortgeschritten").id();
    }

    @AfterEach
    void cleanup() {
        stationRepo.delete(station.id());
    }

    private static RestrictionAudience audience(
            RestrictionMode mode, List<StationUserType> userTypes, Integer... groupIds) {
        return new RestrictionAudience(userTypes, List.of(groupIds), List.of(), List.of(), mode);
    }

    private static RestrictionAudience groups(Integer... groupIds) {
        return audience(RestrictionMode.OR, List.of(), groupIds);
    }

    private StationEvent appointment(String name) {
        var start = Instant.now().plus(Duration.ofDays(3));
        return eventRepo.create(
                station.id(),
                name,
                null,
                StationEvent.EventType.ONE_TIME,
                null,
                start,
                start.plus(Duration.ofHours(2)),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
    }

    private StationEvent appointmentFor(String name, RestrictionAudience register) {
        var event = appointment(name);
        restrictionService.setAudience(RestrictionType.EVENT, event.id(), register);
        return event;
    }

    private List<String> meantFor(RestrictionAudience chosen, boolean openToAll) {
        return filter.meantFor(station.id(), eventRepo.findByStation(station.id()), chosen, openToAll).stream()
                .map(StationEvent::name)
                .sorted()
                .toList();
    }

    @Test
    void eachGroupGetsItsOwnDrillsAndWhatBothShare() {
        appointmentFor("Dienst Anfänger", audience(RestrictionMode.AND, List.of(StationUserType.TRIAL), beginners));
        appointmentFor("Dienst Fortgeschritten", groups(advanced));
        appointmentFor("Jahresabschluss", groups(beginners, advanced));
        appointment("Sommerfest");

        assertEquals(List.of("Dienst Anfänger", "Jahresabschluss", "Sommerfest"), meantFor(groups(beginners), true));
        assertEquals(
                List.of("Dienst Fortgeschritten", "Jahresabschluss", "Sommerfest"), meantFor(groups(advanced), true));
        assertEquals(List.of("Dienst Anfänger", "Jahresabschluss"), meantFor(groups(beginners), false));
    }

    @Test
    void aMemberTypeChosenBesideAGroupAddsItsAppointments() {
        appointmentFor("Ausflug", audience(RestrictionMode.AND, List.of(StationUserType.MEMBER)));
        appointmentFor("Dienst Fortgeschritten", groups(advanced));

        assertEquals(List.of(), meantFor(groups(beginners), true));
        assertEquals(
                List.of("Ausflug"),
                meantFor(audience(RestrictionMode.OR, List.of(StationUserType.MEMBER), beginners), true));
    }

    @Test
    void anAppointmentOnlySomeMaySeeIsNotForEverybody() {
        var hidden = appointment("Versammlung der Leitung");
        restrictionService.setAudience(
                RestrictionType.EVENT_VIEW,
                hidden.id(),
                audience(RestrictionMode.AND, List.of(StationUserType.MANAGER)));

        assertEquals(List.of(), meantFor(groups(beginners), true));
    }

    @Test
    void choosingNobodyKeepsEveryAppointment() {
        appointmentFor("Dienst Fortgeschritten", groups(advanced));
        appointment("Sommerfest");

        assertEquals(List.of("Dienst Fortgeschritten", "Sommerfest"), meantFor(RestrictionAudience.empty(), false));
    }

    @Test
    void anAppointmentOfAnEventGroupFollowsTheAudienceOfItsGroup() {
        var group = newEventGroupService()
                .create(
                        station.id(),
                        new EventGroupDetails("Zeltlager", null, null, RegistrationDeadline.none(), false, null),
                        List.of(new EventGroupSetDraft(null, "Tage", 1)),
                        groups(advanced),
                        RestrictionAudience.empty(),
                        new EventGroupContent(null, List.of()));
        var day = part(group, 20);

        assertEquals(List.of(day.name()), meantFor(groups(advanced), false));
        assertEquals(List.of(), meantFor(groups(beginners), true));
    }
}
