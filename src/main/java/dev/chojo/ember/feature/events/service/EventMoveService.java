/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.EventDateMoved;
import dev.chojo.ember.event.events.EventSignUpsChanged;
import dev.chojo.ember.feature.events.entity.EventRegistration;
import dev.chojo.ember.feature.events.entity.OccurrenceRule;
import dev.chojo.ember.feature.events.entity.StationCalendar;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventDateCancellationRepository;
import dev.chojo.ember.feature.events.repository.EventFieldRepository;
import dev.chojo.ember.feature.events.repository.EventRegistrationRepository;
import dev.chojo.ember.feature.events.repository.EventReminderRepository;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.List;
import java.util.TreeSet;

/**
 * What moving an appointment does to everything filed against its dates.
 *
 * <p>Registrations, the answers a question carries per date and the record of reminders already sent
 * are all filed against the day an occasion falls on. Moving the appointment used to leave all of it
 * where it was, so a member stayed signed up for a Tuesday a series now held on Wednesdays no longer
 * has, and whatever still pointed at that Tuesday kept pointing at it.
 *
 * <p>A one-off appointment is one occasion whichever day it falls on, so what is filed against it
 * moves along to the new day; notifying them of the new time is left to the save that moved it. A series
 * is many occasions, and a date it leaves is an occasion that no longer happens: the places still held on it
 * are withdrawn, their members and whoever looks after them are notified, with the next date the series
 * now falls on, and the answers, reminder records and cancellation filed against it go. The same holds for a series
 * whose end moved closer and for a one-off appointment that became a series or the other way round.
 * Dates the appointment still falls on are left exactly as they are, and so is a place already given
 * up or turned down, which shows the member is not coming either way.
 *
 * <p>A date a series gave away to an appointment of its own is not a date it left: what was filed
 * against it went along to that appointment, and anything still found there is left alone.
 *
 * <p>Dates before today are never touched. They are what happened, and an appointment moved today
 * does not change who was there last week.
 */
@Singleton
public class EventMoveService {
    private static final Logger log = LoggerFactory.getLogger(EventMoveService.class);

    private final EventRegistrationRepository registrationRepository;
    private final EventFieldRepository fieldRepository;
    private final EventReminderRepository reminderRepository;
    private final EventDateCancellationRepository cancellationRepository;
    private final OccurrenceCalendar occurrenceCalendar;
    private final MemberNameResolver nameResolver;
    private final Notifier notifier;
    private final DomainEventBus eventBus;

    @Inject
    public EventMoveService(
            EventRegistrationRepository registrationRepository,
            EventFieldRepository fieldRepository,
            EventReminderRepository reminderRepository,
            EventDateCancellationRepository cancellationRepository,
            OccurrenceCalendar occurrenceCalendar,
            MemberNameResolver nameResolver,
            Notifier notifier,
            DomainEventBus eventBus) {
        this.registrationRepository = registrationRepository;
        this.fieldRepository = fieldRepository;
        this.reminderRepository = reminderRepository;
        this.cancellationRepository = cancellationRepository;
        this.occurrenceCalendar = occurrenceCalendar;
        this.nameResolver = nameResolver;
        this.notifier = notifier;
        this.eventBus = eventBus;
    }

    /**
     * Brings what is filed against an appointment's dates in line with the dates it now falls on.
     *
     * @param before the appointment as it stood
     * @param after  the appointment as it now stands
     */
    public void followMove(StationEvent before, StationEvent after) {
        var calendar = occurrenceCalendar.forStation(after.stationId());
        LocalDate today = calendar.today();
        if (!before.isRecurring() && !after.isRecurring()) carryOneOffDate(before, after, calendar, today);
        withdrawDatesGone(after, calendar, today);
    }

    /**
     * Withdraws the places held from today on that an appointment does not fall on, for an appointment
     * that just took over dates of another one and may not fall on all of them. Nobody is notified yet:
     * the caller notifies them with {@link #tellDropped} once what it writes is saved.
     *
     * @param event the appointment as it now stands
     * @return the places withdrawn
     */
    public List<EventRegistration> settle(StationEvent event) {
        var calendar = occurrenceCalendar.forStation(event.stationId());
        return withdrawOnDatesGone(event, calendar, calendar.today());
    }

    /**
     * Notifies the members whose places were withdrawn, and whoever looks after them, that their date
     * went away, with the next date the appointment falls on.
     *
     * @param event     the appointment as it now stands
     * @param withdrawn the places withdrawn
     */
    public void tellDropped(StationEvent event, List<EventRegistration> withdrawn) {
        var calendar = occurrenceCalendar.forStation(event.stationId());
        for (var registration : withdrawn) {
            LocalDate nextDate = calendar.next(event, registration.eventDate()).orElse(null);
            tell(
                    registration.memberId(),
                    NotificationType.EVENT_DATE_DROPPED,
                    new NotificationParams.EventDateDropped(
                            event.name(),
                            registration.eventDate(),
                            nameResolver.called(registration.memberId()),
                            nextDate),
                    nextDate != null
                            ? NotificationLinks.eventDate(event.id(), nextDate)
                            : NotificationLinks.event(event.id()));
        }
    }

    /**
     * Moves the registrations and answers of a one-off appointment to its new day. Notifying the people
     * holding a place of when it now starts is {@link EventChangeNotifier}'s, once the whole save landed.
     */
    private void carryOneOffDate(StationEvent before, StationEvent after, StationCalendar calendar, LocalDate today) {
        LocalDate from = calendar.ruleOf(before).map(OccurrenceRule::first).orElse(null);
        LocalDate to = calendar.ruleOf(after).map(OccurrenceRule::first).orElse(null);
        if (from == null || to == null || from.isBefore(today)) return;
        if (!from.equals(to)) {
            int moved = registrationRepository.moveDate(after.id(), from, to);
            fieldRepository.moveDateValues(after.id(), from, to);
            cancellationRepository.moveDate(after.id(), from, to);
            log.info("Event {} moved from {} to {}, taking {} registrations along", after.id(), from, to, moved);
            eventBus.publish(new EventDateMoved(after.stationId(), after.id(), from, to));
        }
    }

    /**
     * Withdraws the places on dates from today on that the appointment no longer falls on, and drops
     * what else is filed against those dates.
     *
     * <p>The dates looked at are the ones something is actually filed against, so however far ahead
     * somebody signed up, that date is checked, and nothing is asked about dates nobody used.
     */
    private void withdrawDatesGone(StationEvent after, StationCalendar calendar, LocalDate today) {
        tellDropped(after, withdrawOnDatesGone(after, calendar, today));
    }

    private List<EventRegistration> withdrawOnDatesGone(StationEvent after, StationCalendar calendar, LocalDate today) {
        var filed = new TreeSet<LocalDate>();
        filed.addAll(registrationRepository.findDatesFrom(after.id(), today));
        filed.addAll(fieldRepository.findDateValueDatesFrom(after.id(), today));
        filed.addAll(reminderRepository.findSentDatesFrom(after.id(), today));
        List<LocalDate> gone = filed.stream()
                .filter(date -> !calendar.occursOn(after, date) && !calendar.isDetached(after, date))
                .toList();
        if (gone.isEmpty()) return List.of();

        var withdrawn = registrationRepository.withdrawOnDates(after.id(), gone);
        fieldRepository.deleteDateValuesOn(after.id(), gone);
        reminderRepository.deleteSentOn(after.id(), gone);
        cancellationRepository.deleteOn(after.id(), gone);
        log.info("Event {} no longer falls on {}, withdrew {} registrations there", after.id(), gone, withdrawn.size());
        if (!withdrawn.isEmpty()) {
            eventBus.publish(new EventSignUpsChanged(
                    after.stationId(),
                    after.id(),
                    withdrawn.stream()
                            .map(registration ->
                                    new EventSignUpsChanged.SignUp(registration.memberId(), registration.eventDate()))
                            .toList()));
        }
        return withdrawn;
    }

    /**
     * Notifies a member, and everyone who answers for them, the way every other word about a
     * registration reaches a household. The member is named in the message, because a guardian has
     * to know which of their children it is about.
     */
    private void tell(
            int memberId, NotificationType type, NotificationParams params, NotificationData.NotificationLink link) {
        notifier.notify(
                StationAudience.household(List.of(memberId)),
                type,
                NotificationData.of(params, link),
                Delivery.EVERY_TIME);
    }
}
