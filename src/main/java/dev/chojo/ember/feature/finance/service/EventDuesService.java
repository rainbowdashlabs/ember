/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.events.entity.EventRegistration;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.repository.EventGroupRegistrationRepository;
import dev.chojo.ember.feature.events.repository.EventGroupRepository;
import dev.chojo.ember.feature.events.repository.EventRegistrationRepository;
import dev.chojo.ember.feature.events.repository.EventRepository;
import dev.chojo.ember.feature.events.service.OccurrenceCalendar;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.DuesPlanDraft;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.SignUpPayment;
import dev.chojo.ember.feature.finance.entity.SignUpPaymentState;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.TreeMap;

import static org.slf4j.LoggerFactory.getLogger;

/**
 * Payment requests for appointments: a dues plan that follows the accepted sign-ups of one date of an appointment,
 * so a camp or a course asks its fee of whoever takes part. Whoever runs appointments and keeps the books of an
 * account sets one up; from then on the plan follows every change of the sign-ups on its own.
 */
@Singleton
public class EventDuesService {
    private static final Logger log = getLogger(EventDuesService.class);

    private final FinanceDuesService dues;
    private final FinanceDuesRepository plans;
    private final EventRepository events;
    private final EventRegistrationRepository registrations;
    private final StationMemberRepository members;
    private final OccurrenceCalendar calendar;
    private final EventGroupRepository groups;
    private final EventGroupRegistrationRepository groupRegistrations;

    @Inject
    public EventDuesService(
            FinanceDuesService dues,
            FinanceDuesRepository plans,
            EventRepository events,
            EventRegistrationRepository registrations,
            StationMemberRepository members,
            OccurrenceCalendar calendar,
            EventGroupRepository groups,
            EventGroupRegistrationRepository groupRegistrations) {
        this.dues = dues;
        this.plans = plans;
        this.events = events;
        this.registrations = registrations;
        this.members = members;
        this.calendar = calendar;
        this.groups = groups;
        this.groupRegistrations = groupRegistrations;
    }

    /**
     * Asks a fee for one date of an appointment of the caller's station: a plan whose payers are the members
     * accepted on that date, and from then on whoever is accepted there.
     *
     * @param session   the caller, who runs appointments and keeps the books of the account
     * @param target    where the fee is paid: an own account, or a partner's it is collected on
     * @param draft     the plan entered
     * @param eventId   the appointment
     * @param date      its date
     * @return the plan
     */
    public FinanceDuesPlan createFor(
            StationSession session,
            FinanceDuesService.DuesTarget target,
            DuesPlanDraft draft,
            int eventId,
            LocalDate date) {
        return createFor(session, target, draft, eventId, date, null);
    }

    /**
     * Asks a fee for one date of an appointment from a day on: before that day its payers see the fee without the way
     * to pay it, and on that day they are told it is asked now.
     *
     * @param session       the caller, who runs appointments and keeps the books of the account
     * @param target        where the fee is paid: an own account, or a partner's it is collected on
     * @param draft         the plan entered
     * @param eventId       the appointment
     * @param date          its date
     * @param requestedFrom the day from which it is asked, not after its due date; null for asked at once
     * @return the plan
     */
    public FinanceDuesPlan createFor(
            StationSession session,
            FinanceDuesService.DuesTarget target,
            DuesPlanDraft draft,
            int eventId,
            LocalDate date,
            @Nullable LocalDate requestedFrom) {
        requireRequestedBeforeDue(requestedFrom, draft.dueOn());
        if (!session.hasPermission(StationPermission.EVENT_EDIT)) throw FinanceRefusal.DUES_EVENT_NOT_RUN.raise();
        var event = events.findById(eventId)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.DUES_EVENT_NOT_HERE::raise);
        var stationCalendar = calendar.forStation(session.stationId());
        if (!stationCalendar.occursOn(event, date)) throw FinanceRefusal.DUES_EVENT_DATE_INVALID.raise();
        var plan = dues.createFor(
                session,
                target,
                draft,
                current(session.stationId(), acceptedOn(eventId, date)),
                FinanceDuesService.EventSource.ofDate(eventId, date, requestedFrom));
        log.info("Asked a fee for appointment {} on {} with dues plan {}", eventId, date, plan.id());
        return plan;
    }

    /**
     * Asks a fee of an event group of the caller's station: a plan whose payers are the members whose group sign-up is
     * accepted, whichever of its appointments they chose, and from then on whoever is accepted. Before the day it is
     * asked from its payers see it without the way to pay it.
     *
     * @param session       the caller, who runs appointments and keeps the books of the account
     * @param target        where the fee is paid: an own account, or a partner's it is collected on
     * @param draft         the plan entered
     * @param groupId       the event group
     * @param requestedFrom the day from which it is asked, not after its due date; null for asked at once
     * @return the plan
     */
    public FinanceDuesPlan createForGroup(
            StationSession session,
            FinanceDuesService.DuesTarget target,
            DuesPlanDraft draft,
            int groupId,
            @Nullable LocalDate requestedFrom) {
        requireRequestedBeforeDue(requestedFrom, draft.dueOn());
        if (!session.hasPermission(StationPermission.EVENT_EDIT)) throw FinanceRefusal.DUES_EVENT_NOT_RUN.raise();
        groups.findById(groupId)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.DUES_EVENT_NOT_HERE::raise);
        var plan = dues.createFor(
                session,
                target,
                draft,
                current(session.stationId(), acceptedInGroup(groupId)),
                FinanceDuesService.EventSource.ofGroup(groupId, requestedFrom));
        log.info("Asked a fee for event group {} with dues plan {}", groupId, plan.id());
        return plan;
    }

    /**
     * How far each sign-up of one date of an appointment of the caller's station paid the fees asked for it, for
     * whoever handles its registrations: a state per member accepted on that date who still belongs to the station,
     * without amounts, accounts or bookings. A member who withdrew, was turned down or left the station is left out
     * whatever they paid, and so is a date without a fee.
     *
     * @param stationId the caller's station, whose appointment it has to be
     * @param eventId   the appointment
     * @param date      its date
     * @return the state per member accepted and owing a fee, by member id
     */
    public List<SignUpPayment> paymentsOf(int stationId, int eventId, LocalDate date) {
        events.findById(eventId)
                .filter(found -> found.stationId() == stationId)
                .orElseThrow(FinanceRefusal.DUES_EVENT_NOT_HERE::raise);
        var entries = new ArrayList<>(plans.findEntriesFollowing(eventId, date));
        groups.findPart(eventId)
                .ifPresent(part -> entries.addAll(plans.findEntriesFollowingGroup(part.eventGroupId())));
        return statesOf(current(stationId, acceptedOn(eventId, date)), entries);
    }

    /**
     * How far each member whose sign-up for an event group of the station is accepted paid the group's fees, for
     * whoever handles its sign-ups: a state per member who still belongs to the station, without amounts. Fees of
     * single appointments of the group are left out; their dates show them.
     *
     * @param stationId the caller's station, whose event group it is, already checked
     * @param groupId   the event group
     * @return the state per member accepted and owing a fee, by member id
     */
    public List<SignUpPayment> groupPaymentsOf(int stationId, int groupId) {
        return statesOf(current(stationId, acceptedInGroup(groupId)), plans.findEntriesFollowingGroup(groupId));
    }

    private static List<SignUpPayment> statesOf(List<Integer> accepted, List<FinanceDuesEntry> entries) {
        var signedUp = new HashSet<>(accepted);
        var byMember = new TreeMap<Integer, List<FinanceDuesEntry>>();
        for (var entry : entries) {
            Integer memberId = entry.memberId();
            if (memberId == null || !signedUp.contains(memberId)) continue;
            byMember.computeIfAbsent(memberId, id -> new ArrayList<>()).add(entry);
        }
        return byMember.entrySet().stream()
                .map(each -> new SignUpPayment(each.getKey(), SignUpPaymentState.of(each.getValue())))
                .toList();
    }

    /**
     * Brings the dues of a member under the plans that follow an appointment on one date in line with their sign-up
     * there, after it changed. A member who left the station owes nothing new; an answer for another date of the
     * appointment touches no plan of this one.
     *
     * @param stationId the station the appointment belongs to
     * @param eventId   the appointment
     * @param memberId  the member whose sign-up changed
     * @param date      the date it changed for
     */
    public void follow(int stationId, int eventId, int memberId, LocalDate date) {
        groups.findPart(eventId).ifPresent(part -> followGroup(stationId, part.eventGroupId(), memberId));
        var following = plans.findFollowing(eventId, date);
        if (following.isEmpty()) return;
        boolean owes = !current(stationId, List.of(memberId)).isEmpty()
                && registrations
                        .findOne(eventId, memberId, date)
                        .map(registration -> registration.status() == RegistrationStatus.ACCEPTED)
                        .orElse(false);
        for (var plan : following) dues.followSignUp(plan, memberId, owes);
    }

    /**
     * Brings the dues of a member under the fees of an event group in line with their group sign-up, after it changed:
     * owed while it is accepted, whichever appointments of the group they chose. A member who left the station owes
     * nothing new.
     *
     * @param stationId the station the event group belongs to
     * @param groupId   the event group
     * @param memberId  the member whose group sign-up changed
     */
    public void followGroup(int stationId, int groupId, int memberId) {
        var following = plans.findFollowingGroup(groupId);
        if (following.isEmpty()) return;
        boolean owes = !current(stationId, List.of(memberId)).isEmpty()
                && groupStatus(groupId, memberId) == RegistrationStatus.ACCEPTED;
        for (var plan : following) dues.followSignUp(plan, memberId, owes);
    }

    /**
     * Keeps a member's fees for one date of an appointment owed after whoever handles its sign-ups turned the member
     * down: the fees the denial let go are owed again, as that person's decision. For a part of an event group whose
     * group sign-up was turned down, the group's fees are kept too. A member who withdrew themselves
     * owes nothing more, so their fee is refused here.
     *
     * @param session  the caller, who handles the appointment's sign-ups
     * @param eventId  the appointment, already checked to be of the caller's station
     * @param memberId the member taken off the date
     * @param date     the date
     */
    public void keepAfterSignOff(StationSession session, int eventId, int memberId, LocalDate date) {
        boolean denied = registrations
                .findOne(eventId, memberId, date)
                .map(registration -> registration.status() == RegistrationStatus.DENIED)
                .orElse(false);
        if (!denied) throw FinanceRefusal.FEE_KEPT_ONLY_AFTER_DENIAL.raise();
        var actor = ChangeActor.of(session);
        for (var plan : plans.findFollowing(eventId, date)) dues.keepAfterSignOff(plan, memberId, actor);
        groups.findPart(eventId)
                .filter(part -> groupStatus(part.eventGroupId(), memberId) == RegistrationStatus.DENIED)
                .ifPresent(part -> plans.findFollowingGroup(part.eventGroupId())
                        .forEach(plan -> dues.keepAfterSignOff(plan, memberId, actor)));
    }

    /**
     * Keeps a member's fees of an event group owed after whoever handles its sign-ups turned the member's group sign-up
     * down, as that person's decision. A member who withdrew themselves owes nothing more, so their fee is refused here.
     *
     * @param session  the caller, who handles the event group's sign-ups
     * @param groupId  the event group, already checked to be of the caller's station
     * @param memberId the member turned down
     */
    public void keepGroupAfterSignOff(StationSession session, int groupId, int memberId) {
        if (groupStatus(groupId, memberId) != RegistrationStatus.DENIED) {
            throw FinanceRefusal.FEE_KEPT_ONLY_AFTER_DENIAL.raise();
        }
        var actor = ChangeActor.of(session);
        for (var plan : plans.findFollowingGroup(groupId)) dues.keepAfterSignOff(plan, memberId, actor);
    }

    /**
     * Moves the plans that follow a one-off appointment along with it to its new day.
     *
     * @param eventId the appointment
     * @param from    the day it was on
     * @param to      the day it is on now
     */
    public void moveDate(int eventId, LocalDate from, LocalDate to) {
        plans.moveDate(eventId, from, to);
    }

    /**
     * Refuses a day from which a fee is asked that lies after the day it is due.
     *
     * @param requestedFrom the day it is asked from, null for at once
     * @param dueOn         the day it is due, null where the plan names none yet
     */
    static void requireRequestedBeforeDue(@Nullable LocalDate requestedFrom, @Nullable LocalDate dueOn) {
        if (requestedFrom != null && dueOn != null && requestedFrom.isAfter(dueOn)) {
            throw FinanceRefusal.DUES_REQUESTED_AFTER_DUE.raise();
        }
    }

    /** The members of a list that belong to the station now, leaving out those who left. */
    private List<Integer> current(int stationId, List<Integer> memberIds) {
        if (memberIds.isEmpty()) return List.of();
        return members.findByIds(memberIds).stream()
                .filter(member -> member.stationId() == stationId && !member.former())
                .map(StationMember::id)
                .toList();
    }

    private @Nullable RegistrationStatus groupStatus(int groupId, int memberId) {
        return groupRegistrations
                .find(groupId, memberId)
                .map(registration -> registration.status())
                .orElse(null);
    }

    private List<Integer> acceptedInGroup(int groupId) {
        return groupRegistrations.findByEventGroup(groupId).stream()
                .filter(registration -> registration.status() == RegistrationStatus.ACCEPTED)
                .map(registration -> registration.memberId())
                .distinct()
                .toList();
    }

    private List<Integer> acceptedOn(int eventId, LocalDate date) {
        return registrations.findByEventAndDate(eventId, date).stream()
                .filter(registration -> registration.status() == RegistrationStatus.ACCEPTED)
                .map(EventRegistration::memberId)
                .distinct()
                .toList();
    }
}
