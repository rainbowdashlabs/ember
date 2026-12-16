/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.handler;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.FieldAnswerSuggested;
import dev.chojo.ember.feature.members.entity.ProfileField;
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
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

import java.util.Optional;

/**
 * Asks the people who write a field for a member to decide a suggested answer: the holders of
 * {@link StationPermission#MEMBER_EDIT}, and the members of the groups looking after the field with writing who may
 * sign in and list members, without which their group's care opens nothing. Neither the member nor whoever
 * suggested it is asked.
 */
@Singleton
public class FieldAnswerSuggestedHandler implements DomainEventHandler<FieldAnswerSuggested> {
    private final Notifier notifier;
    private final FieldCareRepository care;
    private final StationMemberRepository members;
    private final MemberPermissionResolver permissions;
    private final Provider<MemberNameResolver> names;
    private final ProfileFieldRepository fields;

    @Inject
    public FieldAnswerSuggestedHandler(
            Notifier notifier,
            FieldCareRepository care,
            StationMemberRepository members,
            MemberPermissionResolver permissions,
            Provider<MemberNameResolver> names,
            ProfileFieldRepository fields) {
        this.notifier = notifier;
        this.care = care;
        this.members = members;
        this.permissions = permissions;
        this.names = names;
        this.fields = fields;
    }

    @Override
    public Class<FieldAnswerSuggested> eventType() {
        return FieldAnswerSuggested.class;
    }

    @Override
    public void handle(FieldAnswerSuggested event) {
        var field = fields.findById(event.fieldId()).orElse(null);
        if (field == null) return;
        var caretakers = care.findMembersWriting(event.fieldId()).stream()
                .map(members::findById)
                .flatMap(Optional::stream)
                .filter(this::reachesCaredFields)
                .map(StationMember::id)
                .toList();
        var audience = StationAudience.holders(event.stationId(), StationPermission.MEMBER_EDIT)
                .and(StationAudience.members(caretakers))
                .except(event.memberId())
                .except(event.suggestedBy());
        notifier.notify(
                audience,
                NotificationType.FIELD_SUGGESTION_RECEIVED,
                NotificationData.of(paramsOf(event, field), NotificationLinks.memberChanges()),
                Delivery.EVERY_TIME);
    }

    private NotificationParams.FieldSuggestionReceived paramsOf(FieldAnswerSuggested event, ProfileField field) {
        return new NotificationParams.FieldSuggestionReceived(names.get().called(event.memberId()), field.name());
    }

    private boolean reachesCaredFields(StationMember member) {
        if (member.former() || member.accountId() == null) return false;
        var held = permissions.resolve(member);
        return held.contains(StationPermission.LOGIN) && held.contains(StationPermission.MEMBER_LIST);
    }
}
