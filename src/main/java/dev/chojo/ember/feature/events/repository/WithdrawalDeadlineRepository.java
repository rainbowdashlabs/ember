/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.repository;

import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline.DeadlineAnchor;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline.DeadlineKind;
import dev.chojo.ember.feature.events.entity.WithdrawalDeadlineOwner;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * The withdrawal deadlines of appointments, event groups and templates: until when a member takes back their own
 * confirmed sign-up. A rule is stored with the same shape as a registration deadline; no row means a member may
 * always withdraw.
 */
@Singleton
public class WithdrawalDeadlineRepository {

    /**
     * The withdrawal deadline of an appointment, event group or template.
     *
     * @param owner what the rule belongs to
     * @param id    its id
     * @return the rule, no deadline where none is stored
     */
    public RegistrationDeadline find(WithdrawalDeadlineOwner owner, int id) {
        return query("SELECT kind, deadline_at, offset_minutes, anchor FROM event_withdrawal_deadline WHERE %s = :id;"
                        .formatted(owner.column()))
                .single(call().bind("id", id))
                .map(row -> new RegistrationDeadline(
                        row.getEnum("kind", DeadlineKind.class),
                        row.get("deadline_at", INSTANT_TIMESTAMP),
                        row.getObject("offset_minutes", Integer.class),
                        row.getEnum("anchor", DeadlineAnchor.class)))
                .first()
                .orElse(RegistrationDeadline.none());
    }

    /**
     * The withdrawal deadline that holds for an appointment: the one of the event group it is a part of, or else its
     * own.
     *
     * @param eventId the appointment
     * @return the rule and the event group it comes from, if any
     */
    public Effective findEffective(int eventId) {
        Optional<Integer> eventGroupId = query("""
                        SELECT gs.event_group_id
                        FROM station_event e
                                 JOIN event_group_set gs ON gs.id = e.event_group_set_id
                        WHERE e.id = :event_id;""")
                .single(call().bind("event_id", eventId))
                .map(row -> row.getInt("event_group_id"))
                .first();
        return eventGroupId
                .map(groupId -> new Effective(find(WithdrawalDeadlineOwner.EVENT_GROUP, groupId), groupId))
                .orElseGet(() -> new Effective(find(WithdrawalDeadlineOwner.EVENT, eventId), null));
    }

    /**
     * Replaces the withdrawal deadline of an appointment, event group or template; no deadline removes it.
     *
     * @param owner    what the rule belongs to
     * @param id       its id
     * @param deadline the rule
     */
    public void set(WithdrawalDeadlineOwner owner, int id, RegistrationDeadline deadline) {
        query("DELETE FROM event_withdrawal_deadline WHERE %s = :id;".formatted(owner.column()))
                .single(call().bind("id", id))
                .delete();
        if (!deadline.isSet()) return;
        query("""
                        INSERT INTO event_withdrawal_deadline (%s, kind, deadline_at, offset_minutes, anchor)
                        VALUES (:id, :kind, :deadline_at, :offset_minutes, :anchor);""".formatted(owner.column()))
                .single(call().bind("id", id)
                        .bind("kind", deadline.kind())
                        .bind("deadline_at", deadline.at(), INSTANT_TIMESTAMP)
                        .bind("offset_minutes", deadline.offsetMinutes())
                        .bind("anchor", deadline.anchor()))
                .insert();
    }

    /**
     * The withdrawal deadline that holds for an appointment.
     *
     * @param deadline     the rule
     * @param eventGroupId the event group the rule comes from, null where it is the appointment's own
     */
    public record Effective(
            RegistrationDeadline deadline, @Nullable Integer eventGroupId) {
        /** Whether the rule is an event group's, which is placed before its first part. */
        public boolean fromEventGroup() {
            return eventGroupId != null;
        }
    }
}
