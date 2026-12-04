/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.handler;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.EventGroupRegistrationStatusChanged;
import dev.chojo.ember.event.events.EventRegistrationStatusChanged;
import dev.chojo.ember.event.events.RegistrationDeadlineExpired;
import dev.chojo.ember.feature.comment.entity.CommentEntityType;
import dev.chojo.ember.feature.comment.entity.CommentOrigin;
import dev.chojo.ember.feature.comment.entity.TargetInfo;
import dev.chojo.ember.feature.documents.repository.DocumentRepository;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.route.EventVisibility;
import dev.chojo.ember.feature.events.service.EventCommentTarget;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventGroupCommentTarget;
import dev.chojo.ember.feature.events.service.EventGroupGuards;
import dev.chojo.ember.feature.events.service.EventGroupService;
import dev.chojo.ember.feature.events.service.EventRunners;
import dev.chojo.ember.feature.events.service.TestEventRunners;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.mail.service.MailRecipientService;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.NotificationText;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.signing.service.SignatureNotices;
import dev.chojo.ember.feature.station.repository.StationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * The notices that reach whoever runs every event about one appointment or event group also reach the
 * managers of its category, once each, and never the managers of another category.
 */
class CategoryManagerNoticesTest {
    private static final int STATION_ID = 3;
    private static final int YOUTH = 1;
    private static final int DRILLS = 2;
    private static final int LEADER = 20;
    private static final int DRILL_LEADER = 21;
    private static final int SIGNED_UP = 11;
    private static final StationAudience STATION_WIDE =
            StationAudience.holders(STATION_ID, StationPermission.EVENT_MANAGER);

    private Notifier notifier;

    @BeforeEach
    void wire() {
        notifier = mock(Notifier.class);
    }

    private static EventRunners youthRunners() {
        return TestEventRunners.filedUnder(
                STATION_ID, YOUTH, Map.of(YOUTH, Set.of(LEADER), DRILLS, Set.of(DRILL_LEADER)));
    }

    private static StationAudience withLeader() {
        return STATION_WIDE.and(StationAudience.member(LEADER));
    }

    private void verifyTold(StationAudience audience, NotificationType type) {
        verify(notifier).notify(eq(audience), eq(type), any(), any(Delivery.class));
    }

    @Test
    void aWaitingSignUpReachesTheManagersOfTheAppointmentsCategoryOnly() {
        new EventRegistrationStatusHandler(notifier, youthRunners())
                .handle(new EventRegistrationStatusChanged(
                        STATION_ID, 9, "Jugendabend", SIGNED_UP, "Anna", RegistrationStatus.PENDING));

        verifyTold(withLeader().except(SIGNED_UP), NotificationType.EVENT_REGISTRATION_STATUS);
    }

    @Test
    void aWaitingGroupSignUpReachesTheManagersOfTheGroupsCategoryOnly() {
        new EventGroupRegistrationStatusHandler(notifier, youthRunners())
                .handle(new EventGroupRegistrationStatusChanged(
                        STATION_ID, 70, "Jugendflamme 1", SIGNED_UP, "Anna", RegistrationStatus.PENDING));

        verifyTold(withLeader().except(SIGNED_UP), NotificationType.EVENT_REGISTRATION_STATUS);
    }

    @Test
    void anAppointmentWithoutACategoryReachesWhoeverRunsEveryEventOnly() {
        var runners = TestEventRunners.filedUnder(STATION_ID, null, Map.of(YOUTH, Set.of(LEADER)));
        new EventRegistrationStatusHandler(notifier, runners)
                .handle(new EventRegistrationStatusChanged(
                        STATION_ID, 9, "Übungsabend", SIGNED_UP, "Anna", RegistrationStatus.PENDING));

        verifyTold(STATION_WIDE.except(SIGNED_UP), NotificationType.EVENT_REGISTRATION_STATUS);
    }

    @Test
    void aPassedDeadlineReachesTheManagersOfTheAppointmentOrGroup() {
        var handler = new RegistrationDeadlineExpiredHandler(notifier, youthRunners());

        handler.handle(new RegistrationDeadlineExpired(
                STATION_ID, "Jugendabend", 2, null, NotificationLinks.eventRegistrations(9), 9, null));
        handler.handle(new RegistrationDeadlineExpired(
                STATION_ID, "Jugendflamme 1", 2, null, NotificationLinks.eventGroup(70), null, 70));

        verify(notifier, times(2))
                .notify(
                        eq(withLeader()),
                        eq(NotificationType.REGISTRATION_DEADLINE_EXPIRED),
                        any(),
                        any(Delivery.class));
    }

    @Test
    void aNewThreadReachesTheManagersOfTheAppointmentOrGroup() {
        var runners = youthRunners();
        var onEvent = new EventCommentTarget(mock(EventCrudService.class), mock(EventVisibility.class), runners)
                .audienceFor(TargetInfo.of(CommentEntityType.EVENT, 9, STATION_ID, "Jugendabend"), CommentOrigin.LOCAL);
        var onGroup = new EventGroupCommentTarget(mock(EventGroupService.class), mock(EventGroupGuards.class), runners)
                .audienceFor(
                        TargetInfo.of(CommentEntityType.EVENT_GROUP, 70, STATION_ID, "Jugendflamme 1"),
                        CommentOrigin.PARTNER);

        assertEquals(withLeader(), onEvent.newThreads());
        assertEquals(withLeader(), onGroup.newThreads());
    }

    @Test
    void aPartnersWithdrawnAgreementReachesTheManagersOfTheAppointment() {
        var notices = new SignatureNotices(
                notifier,
                mock(NotificationText.class),
                mock(EmailService.class),
                mock(MailRecipientService.class),
                mock(StationRepository.class),
                mock(StationMemberRepository.class),
                mock(DocumentRepository.class),
                mock(DomainEventBus.class),
                youthRunners());

        notices.partnerWithdrawn(STATION_ID, 9, "Einverständnis", "Nachbarwache", null);

        verifyTold(withLeader(), NotificationType.PARTNER_SIGNATURE_WITHDRAWN);
    }

    @Test
    void aMemberWhoAlsoRunsEveryEventIsNotifiedOnce() {
        new EventRegistrationStatusHandler(notifier, youthRunners())
                .handle(new EventRegistrationStatusChanged(
                        STATION_ID, 9, "Jugendabend", SIGNED_UP, "Anna", RegistrationStatus.PENDING));

        var audience = ArgumentCaptor.forClass(StationAudience.class);
        verify(notifier, times(2))
                .notify(audience.capture(), eq(NotificationType.EVENT_REGISTRATION_STATUS), any(), any(Delivery.class));
        var runners = audience.getAllValues().get(1);
        assertEquals(Set.of(LEADER), runners.memberIds());
        assertEquals(Set.of(StationPermission.EVENT_MANAGER), runners.permissions());
        assertEquals(STATION_ID, runners.holdersStationId());
    }
}
