/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.FieldSuggestionDecided;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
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

/**
 * Tells the member, and a guardian who suggested on their behalf, how a suggested answer ended. The member is led to
 * their own profile, the guardian to the profile of the member in their care. The value is not named.
 */
@Singleton
public class FieldSuggestionDecidedHandler implements DomainEventHandler<FieldSuggestionDecided> {
    private final Notifier notifier;
    private final Provider<MemberNameResolver> names;
    private final ProfileFieldRepository fields;

    @Inject
    public FieldSuggestionDecidedHandler(
            Notifier notifier, Provider<MemberNameResolver> names, ProfileFieldRepository fields) {
        this.notifier = notifier;
        this.names = names;
        this.fields = fields;
    }

    @Override
    public Class<FieldSuggestionDecided> eventType() {
        return FieldSuggestionDecided.class;
    }

    @Override
    public void handle(FieldSuggestionDecided event) {
        var field = fields.findById(event.fieldId()).orElse(null);
        if (field == null) return;
        String memberName = names.get().called(event.memberId());
        NotificationParams params = event.approved()
                ? new NotificationParams.FieldSuggestionApproved(memberName, field.name())
                : new NotificationParams.FieldSuggestionDenied(memberName, field.name(), event.reason());
        var type = event.approved()
                ? NotificationType.FIELD_SUGGESTION_APPROVED
                : NotificationType.FIELD_SUGGESTION_DENIED;
        notifier.notify(
                StationAudience.member(event.memberId()),
                type,
                NotificationData.of(params, NotificationLinks.ownProfile()),
                Delivery.EVERY_TIME);
        Integer suggestedBy = event.suggestedBy();
        if (suggestedBy == null || suggestedBy == event.memberId()) return;
        notifier.notify(
                StationAudience.member(suggestedBy),
                type,
                NotificationData.of(params, NotificationLinks.managedProfile(event.memberId())),
                Delivery.EVERY_TIME);
    }
}
