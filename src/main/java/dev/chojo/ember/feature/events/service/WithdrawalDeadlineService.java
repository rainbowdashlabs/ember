/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.entity.WithdrawalDeadlineOwner;
import dev.chojo.ember.feature.events.repository.EventGroupRepository;
import dev.chojo.ember.feature.events.repository.EventRegistrationRepository;
import dev.chojo.ember.feature.events.repository.EventRepository;
import dev.chojo.ember.feature.events.repository.WithdrawalDeadlineRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Until when a member takes back their own confirmed sign-up. The rule is set on an appointment, an event group or a
 * template, shaped like a registration deadline. A part of an event group follows the group's rule, placed before the
 * group's first part, so the whole group closes at once; any other appointment follows its own, placed before the
 * start of each date.
 *
 * <p>Only a confirmed place is held back: a sign-up waiting for a decision or on the waiting list holds no place
 * anybody planned with, so a member takes it back whenever they like. After the deadline whoever handles the sign-ups
 * still withdraws a member; this service only answers whether the member themselves may.
 */
@Singleton
public class WithdrawalDeadlineService {
    private final WithdrawalDeadlineRepository deadlines;
    private final EventRepository events;
    private final OccurrenceCalendar calendar;
    private final EventRegistrationRepository registrations;
    private final EventGroupRepository eventGroups;

    @Inject
    public WithdrawalDeadlineService(
            WithdrawalDeadlineRepository deadlines,
            EventRepository events,
            OccurrenceCalendar calendar,
            EventRegistrationRepository registrations,
            EventGroupRepository eventGroups) {
        this.eventGroups = eventGroups;
        this.deadlines = deadlines;
        this.events = events;
        this.calendar = calendar;
        this.registrations = registrations;
    }

    /**
     * The withdrawal deadline of an appointment, event group or template as it is set there.
     *
     * @param owner what the rule belongs to
     * @param id    its id
     * @return the rule, no deadline where none is set
     */
    public RegistrationDeadline get(WithdrawalDeadlineOwner owner, int id) {
        return deadlines.find(owner, id);
    }

    /**
     * Sets the withdrawal deadline of an appointment, event group or template; no deadline removes it.
     *
     * @param owner    what the rule belongs to
     * @param id       its id
     * @param deadline the rule
     * @return the rule as stored
     * @throws dev.chojo.ember.api.refusal.RefusalResponse where the rule is incomplete, or fixed on a template
     */
    public RegistrationDeadline set(WithdrawalDeadlineOwner owner, int id, RegistrationDeadline deadline) {
        boolean fixedOnTemplate =
                owner == WithdrawalDeadlineOwner.TEMPLATE && deadline.kind() == RegistrationDeadline.DeadlineKind.FIXED;
        if (!deadline.isValid() || fixedOnTemplate) throw EventRefusal.WITHDRAWAL_DEADLINE_INVALID.raise();
        deadlines.set(owner, id, deadline);
        return deadlines.find(owner, id);
    }

    /**
     * When a member stops being able to take back their own sign-up for one date of an appointment.
     *
     * @param eventId the appointment
     * @param date    the date
     * @return the instant, empty where no deadline holds or a deadline before the start finds no start; a fixed one
     *         holds whatever happened to the date
     */
    public Optional<Instant> closesAt(int eventId, LocalDate date) {
        var effective = deadlines.findEffective(eventId);
        if (!effective.deadline().isSet()) return Optional.empty();
        if (effective.deadline().kind() == RegistrationDeadline.DeadlineKind.FIXED) {
            return Optional.ofNullable(effective.deadline().at());
        }
        var event = events.findById(eventId).orElse(null);
        if (event == null) return Optional.empty();
        var zone = calendar.zoneOf(event.stationId());
        Integer groupId = effective.eventGroupId();
        Optional<Instant> start = effective.fromEventGroup() && groupId != null
                ? firstStartOf(groupId)
                : event.occurrenceOn(date, zone).map(StationEvent.Span::start);
        return start.flatMap(instant -> effective.deadline().closesAt(instant, zone));
    }

    /**
     * When a member stops being able to take back their own sign-up for an event group.
     *
     * @param eventGroupId the event group
     * @param stationId    the station it belongs to, whose clock places midnight
     * @return the instant, empty where no deadline holds or the group has no part
     */
    public Optional<Instant> closesAtForGroup(int eventGroupId, int stationId) {
        var deadline = deadlines.find(WithdrawalDeadlineOwner.EVENT_GROUP, eventGroupId);
        if (!deadline.isSet()) return Optional.empty();
        if (deadline.kind() == RegistrationDeadline.DeadlineKind.FIXED) return Optional.ofNullable(deadline.at());
        var zone = calendar.zoneOf(stationId);
        return firstStartOf(eventGroupId).flatMap(start -> deadline.closesAt(start, zone));
    }

    /**
     * Refuses a member's own withdrawal of a confirmed sign-up for one date once its deadline has passed.
     *
     * @param eventId the appointment
     * @param date    the date
     * @param status  the state the sign-up holds now
     * @throws dev.chojo.ember.api.refusal.RefusalResponse once the deadline has passed for a confirmed sign-up
     */
    public void requireOpen(int eventId, LocalDate date, RegistrationStatus status) {
        if (status != RegistrationStatus.ACCEPTED) return;
        if (passed(closesAt(eventId, date))) throw EventRefusal.WITHDRAWAL_CLOSED.raise();
    }

    /**
     * Refuses a member's own "no" for one date once the deadline has passed, where it would give up a confirmed place.
     *
     * @param eventId  the appointment
     * @param memberId the member answering
     * @param date     the date
     * @throws dev.chojo.ember.api.refusal.RefusalResponse once the deadline has passed for a confirmed sign-up
     */
    public void requireOpenFor(int eventId, int memberId, LocalDate date) {
        registrations
                .findOne(eventId, memberId, date)
                .ifPresent(registration -> requireOpen(eventId, date, registration.status()));
    }

    /**
     * Refuses a member's own withdrawal of a confirmed event group sign-up once the group's deadline has passed.
     *
     * @param eventGroupId the event group
     * @param stationId    the station it belongs to
     * @param status       the state the sign-up holds now
     * @throws dev.chojo.ember.api.refusal.RefusalResponse once the deadline has passed for a confirmed sign-up
     */
    public void requireOpenForGroup(int eventGroupId, int stationId, RegistrationStatus status) {
        if (status != RegistrationStatus.ACCEPTED) return;
        if (passed(closesAtForGroup(eventGroupId, stationId))) throw EventRefusal.WITHDRAWAL_CLOSED.raise();
    }

    private Optional<Instant> firstStartOf(int eventGroupId) {
        return Optional.ofNullable(eventGroups.findTally(eventGroupId).firstStart());
    }

    private static boolean passed(Optional<Instant> closes) {
        return closes.map(close -> !Instant.now().isBefore(close)).orElse(false);
    }
}
