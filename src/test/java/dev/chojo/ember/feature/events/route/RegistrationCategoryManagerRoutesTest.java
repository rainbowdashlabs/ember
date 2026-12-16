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
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.attendance.service.AttendanceService;
import dev.chojo.ember.feature.events.entity.EventRegistration;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventBreakRepository;
import dev.chojo.ember.feature.events.repository.EventDateCancellationRepository;
import dev.chojo.ember.feature.events.repository.EventDetachedDateRepository;
import dev.chojo.ember.feature.events.repository.EventRepository;
import dev.chojo.ember.feature.events.service.AwaitingAnswers;
import dev.chojo.ember.feature.events.service.EventAuthority;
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
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.members.service.MemberIdentityFactory;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.members.service.MemberTableRenderer;
import dev.chojo.ember.feature.members.service.MemberTableService;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.StationService;
import io.javalin.testtools.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The managers of a category handle the sign-ups of its appointments without the station-wide right: they
 * see the waiting sign-ups of their categories, decide them, edit the questions and sign others up past the
 * deadline, and are refused all of it on an appointment of another category.
 */
class RegistrationCategoryManagerRoutesTest {
    private static final int STATION_ID = 3;
    private static final int OWN_EVENT = 9;
    private static final int OTHER_EVENT = 10;
    private static final int MANAGED_CATEGORY = 7;
    private static final int OTHER_CATEGORY = 8;
    private static final int OWN_REGISTRATION = 5;
    private static final int OTHER_REGISTRATION = 6;
    private static final int SOMEBODY_ELSE = 99;

    private final LocalDate near = LocalDate.now(ZoneOffset.UTC).plusDays(1);

    private EventCrudService crudService;
    private EventRegistrationService registrationService;
    private EventMemberTableService eventMemberTables;
    private StationMemberRepository memberRepository;
    private WithdrawalDeadlineService withdrawalDeadlines;

    private static UserSession leader() {
        return TestSessions.member(STATION_ID, StationPermission.USER);
    }

    private StationEvent weeklyClosingThreeDaysAhead(int id, int categoryId) {
        Instant start = near.minusWeeks(2).atTime(18, 0).toInstant(ZoneOffset.UTC);
        return new StationEvent(
                id,
                STATION_ID,
                "Jugendabend",
                null,
                StationEvent.EventType.RECURRING,
                near.getDayOfWeek().getValue(),
                start,
                start.plusSeconds(7200),
                null,
                true,
                RegistrationDeadline.relative(3 * 24 * 60, RegistrationDeadline.DeadlineAnchor.EXACT),
                true,
                categoryId,
                RestrictionMode.AND,
                RestrictionMode.AND,
                false,
                null,
                null,
                false,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    @BeforeEach
    void setup() {
        eventMemberTables = mock(EventMemberTableService.class);
        memberRepository = mock(StationMemberRepository.class);
        when(memberRepository.findManaged(anyInt())).thenReturn(List.of());
        crudService = mock(EventCrudService.class);
        when(crudService.findById(OWN_EVENT))
                .thenReturn(Optional.of(weeklyClosingThreeDaysAhead(OWN_EVENT, MANAGED_CATEGORY)));
        when(crudService.findById(OTHER_EVENT))
                .thenReturn(Optional.of(weeklyClosingThreeDaysAhead(OTHER_EVENT, OTHER_CATEGORY)));
        withdrawalDeadlines = mock(WithdrawalDeadlineService.class);
        registrationService = mock(EventRegistrationService.class);
        when(registrationService.withdraw(anyInt())).thenReturn(true);
        when(registrationService.findById(OWN_REGISTRATION))
                .thenReturn(Optional.of(registration(OWN_REGISTRATION, OWN_EVENT, SOMEBODY_ELSE)));
        when(registrationService.findById(OTHER_REGISTRATION))
                .thenReturn(Optional.of(registration(OTHER_REGISTRATION, OTHER_EVENT, SOMEBODY_ELSE)));
        when(registrationService.accept(anyInt(), anyBoolean())).thenReturn(true);
        when(registrationService.register(anyInt(), anyInt(), any(), anyBoolean(), any(), anyBoolean(), any()))
                .thenAnswer(call -> registration(OWN_REGISTRATION, call.getArgument(0), call.getArgument(1)));
    }

    private EventRegistration registration(int id, int eventId, int memberId) {
        return new EventRegistration(id, eventId, memberId, near, RegistrationStatus.PENDING, Instant.now(), null);
    }

    private RouteHarness serving(EventAuthority authority) {
        var visibility = mock(EventVisibility.class);
        when(visibility.requireVisibleEvent(any(), anyInt()))
                .thenAnswer(ask -> crudService.findById(ask.getArgument(1)).orElseThrow());
        var restrictions = mock(EventRestrictionService.class);
        var calendar = new OccurrenceCalendar(
                mock(EventRepository.class),
                mock(EventBreakRepository.class),
                mock(EventDateCancellationRepository.class),
                mock(EventDetachedDateRepository.class),
                mock(StationRepository.class));
        return RouteHarness.serving(new EventRegistrationRoutes(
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
                mock(EventRegistrationFieldService.class),
                mock(RegistrationAnswerReminder.class),
                eventMemberTables,
                mock(MemberTableService.class),
                mock(MemberTableRenderer.class),
                mock(StationService.class),
                calendar,
                visibility,
                new EventSignUpGuards(new GuardianPolicy(memberRepository)),
                mock(AwaitingAnswers.class),
                authority,
                withdrawalDeadlines));
    }

    private static Response get(RouteHarness harness, String path, UserSession session) {
        return harness.request(client -> client.get(RouteHarness.PREFIX + path, harness.as(session)));
    }

    private static Response put(RouteHarness harness, String path, String body, UserSession session) {
        return harness.request(
                client -> client.put(RouteHarness.PREFIX + path, RouteHarness.body(body), harness.as(session)));
    }

    private static Response post(RouteHarness harness, String path, String body, UserSession session) {
        return harness.request(
                client -> client.post(RouteHarness.PREFIX + path, RouteHarness.body(body), harness.as(session)));
    }

    @Test
    void theWaitingSignUpsAreThoseOfTheManagedCategories() {
        var harness = serving(EventAuthorityStub.managing(MANAGED_CATEGORY));

        var listed = get(harness, "/events/registrations/pending", leader());

        assertEquals(200, listed.code(), listed.body().string());
        verify(registrationService).findPendingByStationInCategories(STATION_ID, Set.of(MANAGED_CATEGORY));
        verify(registrationService, never()).findPendingByStation(anyInt());
    }

    @Test
    void whoeverHandlesEverySignUpSeesTheWholeStation() {
        var harness = serving(EventAuthorityStub.managing(MANAGED_CATEGORY));

        var listed = get(
                harness,
                "/events/registrations/pending",
                TestSessions.member(STATION_ID, StationPermission.EVENT_REGISTRATION));

        assertEquals(200, listed.code(), listed.body().string());
        verify(registrationService).findPendingByStation(STATION_ID);
        verify(registrationService, never()).findPendingByStationInCategories(anyInt(), any());
    }

    @Test
    void aMemberWhoManagesNoCategorySeesNoWaitingSignUps() {
        var harness = serving(EventAuthorityStub.none());

        assertEquals(
                EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE,
                RouteHarness.refusalOf(get(harness, "/events/registrations/pending", leader())));
        verify(registrationService, never()).findPendingByStation(anyInt());
    }

    @Test
    void aCategoryManagerDecidesTheSignUpsOfTheirCategoryOnly() {
        var harness = serving(EventAuthorityStub.managing(MANAGED_CATEGORY));
        String accept = "{\"status\": \"ACCEPTED\"}";

        var own = put(harness, "/events/registrations/%d/status".formatted(OWN_REGISTRATION), accept, leader());
        var other = put(harness, "/events/registrations/%d/status".formatted(OTHER_REGISTRATION), accept, leader());

        assertEquals(200, own.code(), own.body().string());
        assertEquals(EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE, RouteHarness.refusalOf(other));
        verify(registrationService).accept(OWN_REGISTRATION, false);
        verify(registrationService, never()).accept(eq(OTHER_REGISTRATION), anyBoolean());
    }

    @Test
    void aCategoryManagerMovesTheSignUpsOfTheirCategoryOnTheWaitingList() {
        var harness = serving(EventAuthorityStub.managing(MANAGED_CATEGORY));

        var own = put(
                harness,
                "/events/registrations/%d/queue-position".formatted(OWN_REGISTRATION),
                "{\"position\": 1}",
                leader());
        var other = put(
                harness,
                "/events/registrations/%d/queue-position".formatted(OTHER_REGISTRATION),
                "{\"position\": 1}",
                leader());
        var mixed = post(
                harness,
                "/events/registrations/queue",
                "{\"registrationIds\": [%d, %d]}".formatted(OWN_REGISTRATION, OTHER_REGISTRATION),
                leader());

        assertEquals(204, own.code(), own.body().string());
        assertEquals(EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE, RouteHarness.refusalOf(other));
        assertEquals(EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE, RouteHarness.refusalOf(mixed));
        verify(registrationService).moveInQueue(OWN_REGISTRATION, 1);
        verify(registrationService, never()).moveInQueue(eq(OTHER_REGISTRATION), anyInt());
        verify(registrationService, never()).moveToQueue(any());
    }

    @Test
    void aCategoryManagerEditsTheQuestionsOfTheirCategoryOnly() {
        var harness = serving(EventAuthorityStub.managing(MANAGED_CATEGORY));
        String none = "{\"fields\": []}";

        var own = put(harness, "/events/%d/registration-fields".formatted(OWN_EVENT), none, leader());
        var other = put(harness, "/events/%d/registration-fields".formatted(OTHER_EVENT), none, leader());

        assertEquals(200, own.code(), own.body().string());
        assertEquals(EventRefusal.EVENT_NOT_YOURS_TO_MANAGE, RouteHarness.refusalOf(other));
    }

    @Test
    void aCategoryManagerReadsTheRankingOfTheirCategoryOnly() {
        when(registrationService.findStatsByEvent(anyInt(), any(), anyInt())).thenReturn(List.of());
        var harness = serving(EventAuthorityStub.managing(MANAGED_CATEGORY));

        var own = get(harness, "/events/%d/registration-stats".formatted(OWN_EVENT), leader());
        var other = get(harness, "/events/%d/registration-stats".formatted(OTHER_EVENT), leader());

        assertEquals(200, own.code(), own.body().string());
        assertEquals(EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE, RouteHarness.refusalOf(other));
    }

    @Test
    void aCategoryManagerSignsSomebodyElseUpPastTheDeadlineOfTheirCategoryOnly() {
        var harness = serving(EventAuthorityStub.managing(MANAGED_CATEGORY));
        String body = "{\"eventDate\": \"%s\", \"memberId\": %d}".formatted(near, SOMEBODY_ELSE);

        var own = post(harness, "/events/%d/register".formatted(OWN_EVENT), body, leader());
        var other = post(harness, "/events/%d/register".formatted(OTHER_EVENT), body, leader());

        assertEquals(201, own.code(), own.body().string());
        assertEquals(EventRefusal.REGISTRATION_CLOSED, RouteHarness.refusalOf(other));
        verify(registrationService)
                .register(eq(OWN_EVENT), eq(SOMEBODY_ELSE), eq(near), anyBoolean(), any(), eq(true), any());
        verify(registrationService, never())
                .register(eq(OTHER_EVENT), anyInt(), any(), anyBoolean(), any(), anyBoolean(), any());
    }

    @Test
    void whoeverRunsTheAppointmentSignsUpOnlyMembersOfTheStation() {
        var harness = serving(EventAuthorityStub.managing(MANAGED_CATEGORY));
        String body = "{\"eventDate\": \"%s\", \"memberId\": %d}".formatted(near, EventAuthorityStub.FOREIGN_MEMBER);

        var signUp = post(harness, "/events/%d/register".formatted(OWN_EVENT), body, leader());
        var decline = post(harness, "/events/%d/decline".formatted(OWN_EVENT), body, leader());

        assertEquals(EventRefusal.SIGN_UP_MEMBER_NOT_HERE, RouteHarness.refusalOf(signUp));
        assertEquals(EventRefusal.SIGN_UP_MEMBER_NOT_HERE, RouteHarness.refusalOf(decline));
        verify(registrationService, never())
                .register(anyInt(), anyInt(), any(), anyBoolean(), any(), anyBoolean(), any());
    }

    @Test
    void theAnswersKeptForOrganisersReachTheManagersOfTheCategoryAndNotWhoeverOnlyHandlesSignUps() {
        var harness = serving(EventAuthorityStub.managing(MANAGED_CATEGORY));

        get(harness, "/events/%d/registration-table/columns".formatted(OWN_EVENT), leader());
        get(
                harness,
                "/events/%d/registration-table/columns".formatted(OTHER_EVENT),
                TestSessions.member(STATION_ID, StationPermission.USER, StationPermission.EVENT_REGISTRATION));

        verify(eventMemberTables).offerableQuestions(OWN_EVENT, true);
        verify(eventMemberTables).offerableQuestions(OTHER_EVENT, false);
    }

    /**
     * A member's own "no" on a date is held to the withdrawal deadline where it would give up a confirmed place;
     * whoever handles the sign-ups declines for somebody past it.
     */
    @Test
    void aMembersOwnNoIsHeldToTheWithdrawalDeadlineAndTheirOrganisersIsNot() {
        doThrow(EventRefusal.WITHDRAWAL_CLOSED.raise())
                .when(withdrawalDeadlines)
                .requireOpenFor(OWN_EVENT, TestSessions.MEMBER_ID, near);
        String no = "{\"eventDate\":\"" + near + "\"}";

        var member = serving(EventAuthorityStub.none());
        assertEquals(
                EventRefusal.WITHDRAWAL_CLOSED,
                RouteHarness.refusalOf(post(member, "/events/" + OWN_EVENT + "/decline", no, leader())));
        verify(registrationService, never()).decline(anyInt(), anyInt(), any(), any());

        var organiser = serving(EventAuthorityStub.managing(MANAGED_CATEGORY));
        String forSomebody = "{\"eventDate\":\"" + near + "\",\"memberId\":" + SOMEBODY_ELSE + "}";
        post(organiser, "/events/" + OWN_EVENT + "/decline", forSomebody, leader());
        verify(withdrawalDeadlines, never()).requireOpenFor(OWN_EVENT, SOMEBODY_ELSE, near);
        verify(registrationService).decline(OWN_EVENT, SOMEBODY_ELSE, near, TestSessions.MEMBER_ID);
    }

    /**
     * A member taking back their own confirmed sign-up is held to the withdrawal deadline; whoever handles the
     * sign-ups withdraws a member past it without being asked.
     */
    @Test
    void aMemberIsHeldToTheWithdrawalDeadlineAndTheirOrganiserIsNot() {
        int own = 21;
        when(registrationService.findById(own))
                .thenReturn(Optional.of(new EventRegistration(
                        own,
                        OWN_EVENT,
                        TestSessions.MEMBER_ID,
                        near,
                        RegistrationStatus.ACCEPTED,
                        Instant.now(),
                        null)));
        doThrow(EventRefusal.WITHDRAWAL_CLOSED.raise())
                .when(withdrawalDeadlines)
                .requireOpen(OWN_EVENT, near, RegistrationStatus.ACCEPTED);

        var member = serving(EventAuthorityStub.none());
        var refused = member.request(client ->
                client.delete(RouteHarness.PREFIX + "/events/registrations/" + own, null, member.as(leader())));
        assertEquals(EventRefusal.WITHDRAWAL_CLOSED, RouteHarness.refusalOf(refused));
        verify(registrationService, never()).withdraw(own);

        var organiser = serving(EventAuthorityStub.managing(MANAGED_CATEGORY));
        var withdrawn = organiser.request(client -> client.delete(
                RouteHarness.PREFIX + "/events/registrations/" + OWN_REGISTRATION, null, organiser.as(leader())));
        assertEquals(200, withdrawn.code());
        verify(withdrawalDeadlines, never()).requireOpen(OWN_EVENT, near, RegistrationStatus.PENDING);
        verify(registrationService).withdraw(OWN_REGISTRATION);
    }
}
