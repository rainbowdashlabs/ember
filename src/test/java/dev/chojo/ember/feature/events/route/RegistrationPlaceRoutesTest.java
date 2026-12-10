/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.attendance.service.AttendanceService;
import dev.chojo.ember.feature.events.entity.EventRegistration;
import dev.chojo.ember.feature.events.entity.Places;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.entity.WhenFull;
import dev.chojo.ember.feature.events.service.AwaitingAnswers;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventFieldService;
import dev.chojo.ember.feature.events.service.EventMemberTableService;
import dev.chojo.ember.feature.events.service.EventRegistrationFieldService;
import dev.chojo.ember.feature.events.service.EventRegistrationService;
import dev.chojo.ember.feature.events.service.EventRestrictionService;
import dev.chojo.ember.feature.events.service.EventSignUpGuards;
import dev.chojo.ember.feature.events.service.OccurrenceCalendar;
import dev.chojo.ember.feature.events.service.RegistrationAnswerReminder;
import dev.chojo.ember.feature.events.service.RegistrationRowLookups;
import dev.chojo.ember.feature.events.service.WithdrawalDeadlineService;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.members.service.MemberIdentityFactory;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.members.service.MemberTableRenderer;
import dev.chojo.ember.feature.members.service.MemberTableService;
import dev.chojo.ember.feature.station.service.StationService;
import io.javalin.testtools.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** What whoever runs an appointment chooses when they let somebody in on a full date, as the routes pass it on. */
class RegistrationPlaceRoutesTest {
    private static final int STATION_ID = 3;
    private static final int EVENT_ID = 9;
    private static final int REGISTRATION_ID = 5;
    private static final int ASKING_MEMBER_ID = TestSessions.MEMBER_ID;
    private static final int OTHER_MEMBER_ID = 12;

    private StationMemberRepository memberRepository;
    private EventRegistrationService registrationService;
    private EventRegistrationFieldService registrationFieldService;
    private EventRegistrationRoutes routes;
    private EventCrudService crudService;
    private EventVisibility visibility;

    private static StationMember member(int id) {
        return new StationMember(
                id, STATION_ID, UUID.randomUUID(), id, false, null, "Mitglied " + id, StationUserType.MEMBER, null);
    }

    private static UserSession sessionWith(StationPermission... permissions) {
        return TestSessions.member(
                STATION_ID,
                Stream.concat(Stream.of(StationPermission.USER), Arrays.stream(permissions))
                        .toArray(StationPermission[]::new));
    }

    private static EventRegistration registrationOf(int memberId) {
        return new EventRegistration(
                REGISTRATION_ID,
                EVENT_ID,
                memberId,
                LocalDate.of(2026, 9, 2),
                RegistrationStatus.ACCEPTED,
                Instant.now(),
                null);
    }

    @BeforeEach
    void setup() {
        memberRepository = mock(StationMemberRepository.class);
        when(memberRepository.findManaged(anyInt())).thenReturn(List.of());
        registrationService = mock(EventRegistrationService.class);
        var restrictions = mock(EventRestrictionService.class);
        when(restrictions.canRegister(anyInt(), anyInt(), any())).thenReturn(true);
        registrationFieldService = mock(EventRegistrationFieldService.class);
        crudService = mock(EventCrudService.class);
        visibility = mock(EventVisibility.class);
        var event = mock(StationEvent.class);
        when(event.registrationDeadline()).thenReturn(RegistrationDeadline.none());
        when(event.stationId()).thenReturn(STATION_ID);
        when(event.requiresRegistration()).thenReturn(true);
        when(crudService.findById(EVENT_ID)).thenReturn(Optional.of(event));
        routes = new EventRegistrationRoutes(
                crudService,
                registrationService,
                restrictions,
                mock(MemberNameResolver.class),
                new GuardianPolicy(memberRepository),
                new RegistrationRowLookups.Reader(
                        memberRepository,
                        crudService,
                        mock(EventFieldService.class),
                        mock(MemberNameResolver.class),
                        mock(MemberIdentityFactory.class)),
                mock(AttendanceService.class),
                registrationFieldService,
                mock(RegistrationAnswerReminder.class),
                mock(EventMemberTableService.class),
                mock(MemberTableService.class),
                mock(MemberTableRenderer.class),
                mock(StationService.class),
                mock(OccurrenceCalendar.class),
                visibility,
                new EventSignUpGuards(new GuardianPolicy(memberRepository)),
                mock(AwaitingAnswers.class),
                EventAuthorityStub.none(),
                mock(WithdrawalDeadlineService.class));
    }

    private Response send(String path, String json, UserSession session, boolean post) {
        when(registrationService.findById(REGISTRATION_ID)).thenReturn(Optional.of(registrationOf(OTHER_MEMBER_ID)));
        var harness = RouteHarness.serving(routes);
        return harness.request(client -> post
                ? client.post(RouteHarness.PREFIX + path, RouteHarness.body(json), harness.as(session))
                : client.put(RouteHarness.PREFIX + path, RouteHarness.body(json), harness.as(session)));
    }

    @Test
    void acceptingBeyondTheLimitIsPassedOn() {
        when(registrationService.accept(REGISTRATION_ID, true)).thenReturn(true);

        var answer = send(
                "/events/registrations/%d/status".formatted(REGISTRATION_ID),
                "{\"status\": \"ACCEPTED\", \"overLimit\": true}",
                sessionWith(StationPermission.EVENT_REGISTRATION),
                false);

        assertEquals(200, answer.code(), answer.body().string());
        verify(registrationService).accept(REGISTRATION_ID, true);
    }

    @Test
    void acceptingWithoutSayingSoStaysWithinTheLimit() {
        when(registrationService.accept(REGISTRATION_ID, false)).thenReturn(true);

        var answer = send(
                "/events/registrations/%d/status".formatted(REGISTRATION_ID),
                "{\"status\": \"ACCEPTED\"}",
                sessionWith(StationPermission.EVENT_REGISTRATION),
                false);

        assertEquals(200, answer.code(), answer.body().string());
        verify(registrationService).accept(REGISTRATION_ID, false);
    }

    @Test
    void turningDownStaysAPlainStatusChange() {
        when(registrationService.updateStatus(REGISTRATION_ID, RegistrationStatus.DENIED))
                .thenReturn(true);

        var answer = send(
                "/events/registrations/%d/status".formatted(REGISTRATION_ID),
                "{\"status\": \"DENIED\"}",
                sessionWith(StationPermission.EVENT_REGISTRATION),
                false);

        assertEquals(200, answer.code(), answer.body().string());
        verify(registrationService).updateStatus(REGISTRATION_ID, RegistrationStatus.DENIED);
    }

    @Test
    void whoeverRunsTheAppointmentAnswersComingWithTheirChoice() {
        when(registrationService.answerComing(REGISTRATION_ID, true, WhenFull.QUEUE))
                .thenReturn(true);

        var answer = send(
                "/events/registrations/%d/answer".formatted(REGISTRATION_ID),
                "{\"attending\": true, \"whenFull\": \"QUEUE\"}",
                sessionWith(StationPermission.EVENT_MANAGER),
                false);

        assertEquals(204, answer.code(), answer.body().string());
        verify(registrationService).answerComing(REGISTRATION_ID, true, WhenFull.QUEUE);
    }

    @Test
    void aGuardianAnswersComingLikeTheMember() {
        when(memberRepository.findManaged(ASKING_MEMBER_ID)).thenReturn(List.of(member(OTHER_MEMBER_ID)));
        when(registrationService.answerComing(REGISTRATION_ID, false, null)).thenReturn(true);

        var answer = send(
                "/events/registrations/%d/answer".formatted(REGISTRATION_ID),
                "{\"attending\": true}",
                sessionWith(),
                false);

        assertEquals(204, answer.code(), answer.body().string());
        verify(registrationService).answerComing(REGISTRATION_ID, false, null);
    }

    @Test
    void whoeverRunsTheAppointmentSignsSomebodyUpWithTheirChoice() {
        when(registrationService.register(
                        eq(EVENT_ID),
                        eq(OTHER_MEMBER_ID),
                        any(),
                        eq(true),
                        eq(ASKING_MEMBER_ID),
                        eq(true),
                        eq(WhenFull.OVER_LIMIT)))
                .thenReturn(registrationOf(OTHER_MEMBER_ID));

        var answer = send(
                "/events/%d/register".formatted(EVENT_ID),
                "{\"memberId\": %d, \"whenFull\": \"OVER_LIMIT\"}".formatted(OTHER_MEMBER_ID),
                sessionWith(StationPermission.EVENT_MANAGER),
                true);

        assertEquals(201, answer.code(), answer.body().string());
        verify(registrationService)
                .register(
                        eq(EVENT_ID),
                        eq(OTHER_MEMBER_ID),
                        any(),
                        eq(true),
                        eq(ASKING_MEMBER_ID),
                        eq(true),
                        eq(WhenFull.OVER_LIMIT));
    }

    /**
     * Whatever a member sends, the route marks the sign-up as their own, which the service never lets
     * beyond the limit.
     */
    @Test
    void aMemberSigningThemselvesUpHasNoChoiceToMake() {
        when(registrationService.register(
                        eq(EVENT_ID), eq(ASKING_MEMBER_ID), any(), eq(true), isNull(), eq(false), any()))
                .thenReturn(registrationOf(ASKING_MEMBER_ID));

        var answer =
                send("/events/%d/register".formatted(EVENT_ID), "{\"whenFull\": \"OVER_LIMIT\"}", sessionWith(), true);

        assertEquals(201, answer.code(), answer.body().string());
        verify(registrationService)
                .register(eq(EVENT_ID), eq(ASKING_MEMBER_ID), any(), eq(true), isNull(), eq(false), any());
    }

    @Test
    void whoeverDecidesPlacesPutsSignUpsOntoTheWaitingList() {
        var queued = new EventRegistration(
                REGISTRATION_ID,
                EVENT_ID,
                OTHER_MEMBER_ID,
                LocalDate.of(2026, 9, 2),
                RegistrationStatus.QUEUED,
                Instant.now(),
                null);
        when(registrationService.moveToQueue(List.of(REGISTRATION_ID))).thenReturn(List.of(queued));
        when(registrationService.queueRanksOf(List.of(REGISTRATION_ID))).thenReturn(Map.of(REGISTRATION_ID, 1));

        var answer = send(
                "/events/registrations/queue",
                "{\"registrationIds\": [%d]}".formatted(REGISTRATION_ID),
                sessionWith(StationPermission.EVENT_REGISTRATION),
                true);

        var body = answer.body().string();
        assertEquals(200, answer.code(), body);
        assertTrue(body.contains("\"status\":\"QUEUED\""), body);
        assertTrue(body.contains("\"queuePosition\":1"), body);
        verify(registrationService).moveToQueue(List.of(REGISTRATION_ID));
    }

    @Test
    void aPlainMemberCannotPutSignUpsOntoTheList() {
        var answer = send(
                "/events/registrations/queue",
                "{\"registrationIds\": [%d]}".formatted(REGISTRATION_ID),
                sessionWith(),
                true);

        assertEquals(403, answer.code(), answer.body().string());
        verify(registrationService, never()).moveToQueue(any());
    }

    @Test
    void aSignUpOfAnotherStationIsNotMovedInLine() {
        var foreign = mock(StationEvent.class);
        when(foreign.registrationDeadline()).thenReturn(RegistrationDeadline.none());
        when(foreign.stationId()).thenReturn(STATION_ID + 1);
        when(crudService.findById(EVENT_ID)).thenReturn(Optional.of(foreign));

        var answer = send(
                "/events/registrations/%d/queue-position".formatted(REGISTRATION_ID),
                "{\"position\": 1}",
                sessionWith(StationPermission.EVENT_REGISTRATION),
                false);

        assertEquals(404, answer.code(), answer.body().string());
        verify(registrationService, never()).moveInQueue(anyInt(), anyInt());
    }

    @Test
    void aPlaceInLineHasToBeNamed() {
        var answer = send(
                "/events/registrations/%d/queue-position".formatted(REGISTRATION_ID),
                "{}",
                sessionWith(StationPermission.EVENT_REGISTRATION),
                false);

        assertEquals(EventRefusal.QUEUE_POSITION_MISSING, RouteHarness.refusalOf(answer));
        verify(registrationService, never()).moveInQueue(anyInt(), anyInt());
    }

    @Test
    void aSignUpOfAnotherStationIsNotPutOntoTheList() {
        var foreign = mock(StationEvent.class);
        when(foreign.registrationDeadline()).thenReturn(RegistrationDeadline.none());
        when(foreign.stationId()).thenReturn(STATION_ID + 1);
        when(crudService.findById(EVENT_ID)).thenReturn(Optional.of(foreign));

        var answer = send(
                "/events/registrations/queue",
                "{\"registrationIds\": [%d]}".formatted(REGISTRATION_ID),
                sessionWith(StationPermission.EVENT_REGISTRATION),
                true);

        assertEquals(404, answer.code(), answer.body().string());
        verify(registrationService, never()).moveToQueue(any());
    }

    @Test
    void aPlainMemberCannotTouchTheWaitingList() {
        var answer = send(
                "/events/registrations/%d/queue-position".formatted(REGISTRATION_ID),
                "{\"position\": 1}",
                sessionWith(),
                false);

        assertEquals(403, answer.code(), answer.body().string());
        verify(registrationService, never()).moveInQueue(anyInt(), anyInt());
    }

    @Test
    void whoeverDecidesPlacesMovesASignUpInLine() {
        var answer = send(
                "/events/registrations/%d/queue-position".formatted(REGISTRATION_ID),
                "{\"position\": 2}",
                sessionWith(StationPermission.EVENT_REGISTRATION),
                false);

        assertEquals(204, answer.code(), answer.body().string());
        verify(registrationService).moveInQueue(REGISTRATION_ID, 2);
    }

    @Test
    void anyMemberReadsThePlacesOfADate() {
        when(registrationService.placesOf(EVENT_ID, LocalDate.of(2026, 9, 2))).thenReturn(new Places(12, 12, 4));
        var harness = RouteHarness.serving(routes);

        var answer = harness.request(client -> client.get(
                RouteHarness.PREFIX + "/events/%d/sign-up-places?date=2026-09-02".formatted(EVENT_ID),
                harness.as(sessionWith())));

        var body = answer.body().string();
        assertEquals(200, answer.code(), body);
        assertTrue(body.contains("\"queued\":4"), body);
    }

    private Response placesOn(String query) {
        var harness = RouteHarness.serving(routes);
        return harness.request(client -> client.get(
                RouteHarness.PREFIX + "/events/%d/sign-up-places%s".formatted(EVENT_ID, query),
                harness.as(sessionWith())));
    }

    @Test
    void placesWithoutADateOrWithSomethingElseAreRefused() {
        assertEquals(EventRefusal.PLACES_DATE_NOT_A_DATE, RouteHarness.refusalOf(placesOn("")));
        assertEquals(EventRefusal.PLACES_DATE_NOT_A_DATE, RouteHarness.refusalOf(placesOn("?date=morgen")));
    }

    @Test
    void placesOfAnAppointmentTheMemberMayNotSeeAreNotFound() {
        when(visibility.requireVisibleEvent(any(), anyInt())).thenThrow(EventRefusal.EVENT_NOT_YOURS_TO_SEE.raise());

        var answer = placesOn("?date=2026-09-02");

        assertEquals(404, answer.code());
        verify(registrationService, never()).placesOf(anyInt(), any());
    }
}
