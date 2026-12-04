/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.events.entity.EventRegistrationFieldValue;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.PartnerQuestionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Whoever decides about sign-ups reads the answers partners' members gave, for their own station only. */
class PartnerAnswerRoutesTest {
    private static final int STATION_ID = 3;
    private static final String ANSWERS = PREFIX + "/events/40/partner-answers";
    private static final String OTHER_CATEGORY_ANSWERS = PREFIX + "/events/41/partner-answers";
    private static final int MANAGED_CATEGORY = 7;

    private PartnerQuestionService questions;
    private RouteHarness harness;

    @BeforeEach
    void serve() {
        questions = mock(PartnerQuestionService.class);
        when(questions.answers(eq(STATION_ID), anyInt(), eq(false)))
                .thenReturn(Map.of(9, List.of(new EventRegistrationFieldValue(5, "L"))));
        when(questions.answers(eq(STATION_ID), anyInt(), eq(true)))
                .thenReturn(Map.of(
                        9,
                        List.of(
                                new EventRegistrationFieldValue(5, "L"),
                                new EventRegistrationFieldValue(6, "Allergie"))));
        var crud = mock(EventCrudService.class);
        var own = event(40, MANAGED_CATEGORY);
        var other = event(41, MANAGED_CATEGORY + 1);
        when(crud.findById(40)).thenReturn(Optional.of(own));
        when(crud.findById(41)).thenReturn(Optional.of(other));
        harness = RouteHarness.serving(
                new PartnerAnswerRoutes(questions, crud, EventAuthorityStub.managing(MANAGED_CATEGORY)));
    }

    private static StationEvent event(int id, int categoryId) {
        var event = mock(StationEvent.class);
        when(event.id()).thenReturn(id);
        when(event.stationId()).thenReturn(STATION_ID);
        when(event.categoryId()).thenReturn(categoryId);
        return event;
    }

    @Test
    void theAnswersAreListedPerPartnerRegistration() {
        var listed = json(harness.call(STATION_ID, "GET", ANSWERS, null, StationPermission.EVENT_REGISTRATION));

        assertEquals(9, listed.get(0).get("registrationId").asInt());
        assertEquals(5, listed.get(0).get("answers").get(0).get("fieldId").asInt());
        assertEquals("L", listed.get(0).get("answers").get(0).get("value").asString());
    }

    /** An answer kept for organisers reaches only whoever edits the appointment. */
    @Test
    void anAnswerKeptForOrganisersReachesOnlyWhoeverEditsTheAppointment() {
        var registrar = json(
                harness.call(STATION_ID, "GET", OTHER_CATEGORY_ANSWERS, null, StationPermission.EVENT_REGISTRATION));
        var editor = json(harness.call(
                STATION_ID, "GET", ANSWERS, null, StationPermission.EVENT_REGISTRATION, StationPermission.EVENT_EDIT));

        assertEquals(1, registrar.get(0).get("answers").size());
        assertEquals(2, editor.get(0).get("answers").size());
        assertEquals(
                "Allergie", editor.get(0).get("answers").get(1).get("value").asString());
    }

    /** A manager of the category reads every answer of its appointments, and nothing of another category. */
    @Test
    void aCategoryManagerReadsTheAnswersOfTheirCategoryOnly() {
        var own = json(harness.call(STATION_ID, "GET", ANSWERS, null, StationPermission.USER));

        assertEquals(2, own.get(0).get("answers").size());
        assertEquals(
                EventRefusal.SIGN_UPS_NOT_YOURS_TO_HANDLE,
                refusalOf(harness.call(STATION_ID, "GET", OTHER_CATEGORY_ANSWERS, null, StationPermission.USER)));
        verify(questions, never()).answers(anyInt(), eq(41), anyBoolean());
    }

    @Test
    void aMemberWhoDoesNotHandleRegistrationsReadsNothing() {
        assertEquals(
                403,
                harness.call(STATION_ID, "GET", OTHER_CATEGORY_ANSWERS, null, StationPermission.USER)
                        .code());
        verify(questions, never()).answers(anyInt(), anyInt(), anyBoolean());
    }
}
