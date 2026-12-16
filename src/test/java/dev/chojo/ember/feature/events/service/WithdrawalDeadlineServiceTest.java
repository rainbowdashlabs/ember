/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.EventGroupSetDraft;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline.DeadlineAnchor;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.events.entity.WithdrawalDeadlineOwner;
import dev.chojo.ember.feature.events.repository.EventHandoverRepository;
import dev.chojo.ember.feature.events.repository.WithdrawalDeadlineRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Until when a member takes back their own confirmed sign-up: an appointment's deadline is placed before each date,
 * an event group's before its first part and holding for every part, and only a confirmed place is held back.
 */
class WithdrawalDeadlineServiceTest extends EventGroupServiceTestBase {
    private static final RegistrationDeadline THREE_DAYS =
            RegistrationDeadline.relative(3 * 24 * 60, DeadlineAnchor.EXACT);

    private WithdrawalDeadlineService deadlines;

    @BeforeEach
    void deadlines() {
        deadlines = new WithdrawalDeadlineService(
                new WithdrawalDeadlineRepository(),
                eventRepo,
                occurrenceCalendar,
                eventRegistrationRepo,
                eventGroupRepo);
    }

    /**
     * Three days before an appointment two days ahead have passed: a member's confirmed place is held, one waiting for
     * a decision or on the waiting list is not, and an appointment without a deadline is never held.
     */
    @Test
    void aConfirmedPlaceIsHeldOnceTheDeadlinePassed() {
        var camp = oneTime(2);
        var date = camp.startTime().atZone(ZoneId.of("Europe/Berlin")).toLocalDate();
        assertDoesNotThrow(() -> deadlines.requireOpen(camp.id(), date, RegistrationStatus.ACCEPTED));

        deadlines.set(WithdrawalDeadlineOwner.EVENT, camp.id(), THREE_DAYS);

        assertEquals(
                camp.startTime().minus(Duration.ofDays(3)),
                deadlines.closesAt(camp.id(), date).orElseThrow());
        assertRefused(
                EventRefusal.WITHDRAWAL_CLOSED,
                () -> deadlines.requireOpen(camp.id(), date, RegistrationStatus.ACCEPTED));
        assertDoesNotThrow(() -> deadlines.requireOpen(camp.id(), date, RegistrationStatus.PENDING));
        assertDoesNotThrow(() -> deadlines.requireOpen(camp.id(), date, RegistrationStatus.QUEUED));

        eventRegistrationRepo.create(camp.id(), anna.id(), date, RegistrationStatus.ACCEPTED, null);
        assertRefused(EventRefusal.WITHDRAWAL_CLOSED, () -> deadlines.requireOpenFor(camp.id(), anna.id(), date));
    }

    /** A deadline still ahead lets a member withdraw, and removing the deadline lifts it. */
    @Test
    void aDeadlineAheadOrRemovedLetsAMemberWithdraw() {
        var camp = oneTime(10);
        var date = camp.startTime().atZone(ZoneId.of("Europe/Berlin")).toLocalDate();
        deadlines.set(WithdrawalDeadlineOwner.EVENT, camp.id(), THREE_DAYS);
        assertDoesNotThrow(() -> deadlines.requireOpen(camp.id(), date, RegistrationStatus.ACCEPTED));

        deadlines.set(
                WithdrawalDeadlineOwner.EVENT,
                camp.id(),
                RegistrationDeadline.fixed(Instant.now().minus(Duration.ofHours(1))));
        assertRefused(
                EventRefusal.WITHDRAWAL_CLOSED,
                () -> deadlines.requireOpen(camp.id(), date, RegistrationStatus.ACCEPTED));

        assertEquals(
                RegistrationDeadline.none(),
                deadlines.set(WithdrawalDeadlineOwner.EVENT, camp.id(), RegistrationDeadline.none()));
        assertTrue(deadlines.closesAt(camp.id(), date).isEmpty());
    }

    /**
     * An event group's deadline is placed before its first part and holds for a later part too, even where that
     * part's own date is still far off.
     */
    @Test
    void anEventGroupClosesBeforeItsFirstPart() {
        var eventGroup = create(details("Wochenende", false), List.of(new EventGroupSetDraft(null, "Tage", 1)));
        var first = oneTime(2);
        var later = oneTime(20);
        service.addPart(
                station.id(),
                eventGroup.id(),
                first.id(),
                set(eventGroup, "Tage").id());
        service.addPart(
                station.id(),
                eventGroup.id(),
                later.id(),
                set(eventGroup, "Tage").id());
        deadlines.set(WithdrawalDeadlineOwner.EVENT_GROUP, eventGroup.id(), THREE_DAYS);

        var laterDate = later.startTime().atZone(ZoneId.of("Europe/Berlin")).toLocalDate();
        assertEquals(
                first.startTime().minus(Duration.ofDays(3)),
                deadlines.closesAtForGroup(eventGroup.id(), station.id()).orElseThrow());
        assertRefused(
                EventRefusal.WITHDRAWAL_CLOSED,
                () -> deadlines.requireOpen(later.id(), laterDate, RegistrationStatus.ACCEPTED));
        assertRefused(
                EventRefusal.WITHDRAWAL_CLOSED,
                () -> deadlines.requireOpenForGroup(eventGroup.id(), station.id(), RegistrationStatus.ACCEPTED));
        assertDoesNotThrow(
                () -> deadlines.requireOpenForGroup(eventGroup.id(), station.id(), RegistrationStatus.QUEUED));
    }

    /** A template knows no date, so a fixed instant is refused there; an incomplete rule is refused anywhere. */
    @Test
    void aTemplateTakesNoFixedInstantAndNoRuleMayBeIncomplete() {
        assertRefused(
                EventRefusal.WITHDRAWAL_DEADLINE_INVALID,
                () -> deadlines.set(WithdrawalDeadlineOwner.TEMPLATE, 1, RegistrationDeadline.fixed(Instant.now())));
        assertRefused(
                EventRefusal.WITHDRAWAL_DEADLINE_INVALID,
                () -> deadlines.set(
                        WithdrawalDeadlineOwner.EVENT,
                        1,
                        new RegistrationDeadline(RegistrationDeadline.DeadlineKind.RELATIVE, null, -5, null)));
    }

    /** An appointment a change of one date was saved into takes the withdrawal deadline along. */
    @Test
    void aNewAppointmentTakenOverTakesTheDeadlineAlong() {
        var source = oneTime(30);
        var target = oneTime(31);
        deadlines.set(WithdrawalDeadlineOwner.EVENT, source.id(), THREE_DAYS);

        new EventHandoverRepository().copyConfiguration(source.id(), target.id());

        assertEquals(THREE_DAYS, deadlines.get(WithdrawalDeadlineOwner.EVENT, target.id()));
    }
}
