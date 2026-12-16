/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.handler;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.event.events.FieldAnswerSuggested;
import dev.chojo.ember.event.events.FieldSuggestionDecided;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.FieldCareRepository;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.members.service.MemberPermissionResolver;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.question.FieldType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Who hears about a suggested answer, and how it ended. */
class FieldSuggestionHandlersTest {
    private static final int STATION = 1;
    private static final int FIELD = 7;
    private static final int MEMBER = 10;
    private static final int GUARDIAN = 11;
    private static final int CARETAKER = 20;
    private static final int CARETAKER_WITHOUT_LIST = 21;

    private Notifier notifier;
    private FieldCareRepository care;
    private StationMemberRepository members;
    private MemberPermissionResolver permissions;
    private MemberNameResolver names;
    private ProfileFieldRepository fields;

    @BeforeEach
    void setUp() {
        notifier = mock(Notifier.class);
        care = mock(FieldCareRepository.class);
        members = mock(StationMemberRepository.class);
        permissions = mock(MemberPermissionResolver.class);
        names = mock(MemberNameResolver.class);
        fields = mock(ProfileFieldRepository.class);
        when(names.called(MEMBER)).thenReturn("Mia Neu");
        when(fields.findById(FIELD))
                .thenReturn(Optional.of(new ProfileField(
                        FIELD,
                        STATION,
                        "Juleica",
                        FieldType.DATE,
                        ProfileFieldConfig.empty(),
                        false,
                        true,
                        null,
                        false,
                        null,
                        null,
                        0)));
    }

    private StationMember member(int id) {
        var member = new StationMember(
                id, STATION, UUID.randomUUID(), id, false, null, "Member " + id, StationUserType.MEMBER, null);
        when(members.findById(id)).thenReturn(Optional.of(member));
        return member;
    }

    @Test
    void aSuggestionAsksTheEditorsAndTheCaretakersWhoMayListMembers() {
        var caretaker = member(CARETAKER);
        var unlisted = member(CARETAKER_WITHOUT_LIST);
        when(care.findMembersWriting(FIELD)).thenReturn(List.of(CARETAKER, CARETAKER_WITHOUT_LIST));
        when(permissions.resolve(caretaker))
                .thenReturn(EnumSet.of(StationPermission.LOGIN, StationPermission.MEMBER_LIST));
        when(permissions.resolve(unlisted)).thenReturn(EnumSet.of(StationPermission.LOGIN));
        var handler = new FieldAnswerSuggestedHandler(notifier, care, members, permissions, () -> names, fields);

        handler.handle(new FieldAnswerSuggested(STATION, MEMBER, FIELD, GUARDIAN));

        var audience = StationAudience.holders(STATION, StationPermission.MEMBER_EDIT)
                .and(StationAudience.members(List.of(CARETAKER)))
                .except(MEMBER)
                .except(GUARDIAN);
        verify(notifier)
                .notify(
                        audience,
                        NotificationType.FIELD_SUGGESTION_RECEIVED,
                        NotificationData.of(
                                new NotificationParams.FieldSuggestionReceived("Mia Neu", "Juleica"),
                                NotificationLinks.memberChanges()),
                        Delivery.EVERY_TIME);
    }

    @Test
    void theMemberAndTheSuggestingGuardianLearnTheOutcomeEachOnTheirOwnPage() {
        var handler = new FieldSuggestionDecidedHandler(notifier, () -> names, fields);

        handler.handle(new FieldSuggestionDecided(STATION, MEMBER, FIELD, GUARDIAN, false, "Datum fehlt"));

        var params = new NotificationParams.FieldSuggestionDenied("Mia Neu", "Juleica", "Datum fehlt");
        verify(notifier)
                .notify(
                        StationAudience.member(MEMBER),
                        NotificationType.FIELD_SUGGESTION_DENIED,
                        NotificationData.of(params, NotificationLinks.ownProfile()),
                        Delivery.EVERY_TIME);
        verify(notifier)
                .notify(
                        StationAudience.member(GUARDIAN),
                        NotificationType.FIELD_SUGGESTION_DENIED,
                        NotificationData.of(params, NotificationLinks.managedProfile(MEMBER)),
                        Delivery.EVERY_TIME);
    }

    @Test
    void aMemberWhoSuggestedForThemselvesIsToldOnce() {
        var handler = new FieldSuggestionDecidedHandler(notifier, () -> names, fields);

        handler.handle(new FieldSuggestionDecided(STATION, MEMBER, FIELD, MEMBER, true, null));

        verify(notifier)
                .notify(
                        eq(StationAudience.member(MEMBER)),
                        eq(NotificationType.FIELD_SUGGESTION_APPROVED),
                        any(NotificationData.class),
                        eq(Delivery.EVERY_TIME));
        verify(notifier, never())
                .notify(
                        eq(StationAudience.member(GUARDIAN)),
                        any(NotificationType.class),
                        any(NotificationData.class),
                        any(Delivery.class));
    }
}
