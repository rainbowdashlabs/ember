/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.event.events.EventAnswerRecorded;
import dev.chojo.ember.event.events.EventDateMoved;
import dev.chojo.ember.event.events.EventSignUpsChanged;
import dev.chojo.ember.feature.events.entity.RegistrationStatus;
import dev.chojo.ember.feature.finance.service.EventDuesService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Every way a sign-up of an appointment changes brings its payment requests in line. */
class EventDuesHandlerTest {
    private static final LocalDate DAY = LocalDate.of(2027, 7, 10);

    /** A recorded answer follows the member and the date it is about. */
    @Test
    void aRecordedAnswerFollowsItsMemberAndDate() {
        var eventDues = mock(EventDuesService.class);
        var answer = new EventDuesAnswerHandler(() -> eventDues);

        answer.handle(new EventAnswerRecorded(4, 17, 9, DAY, RegistrationStatus.ACCEPTED));

        assertEquals(EventAnswerRecorded.class, answer.eventType());
        verify(eventDues).follow(4, 17, 9, DAY);
    }

    /** Places changed together follow all their members, and a moved appointment takes its requests along. */
    @Test
    void placesChangedTogetherAndMovedDatesFollow() {
        var eventDues = mock(EventDuesService.class);
        var signUps = new EventDuesSignUpsHandler(() -> eventDues);
        var moved = new EventDuesDateMovedHandler(() -> eventDues);

        signUps.handle(new EventSignUpsChanged(
                4,
                17,
                List.of(new EventSignUpsChanged.SignUp(8, DAY), new EventSignUpsChanged.SignUp(9, DAY.plusDays(7)))));
        moved.handle(new EventDateMoved(4, 17, DAY, DAY.plusDays(7)));

        assertEquals(EventSignUpsChanged.class, signUps.eventType());
        assertEquals(EventDateMoved.class, moved.eventType());
        verify(eventDues).follow(4, 17, 8, DAY);
        verify(eventDues).follow(4, 17, 9, DAY.plusDays(7));
        verify(eventDues).moveDate(17, DAY, DAY.plusDays(7));
    }
}
