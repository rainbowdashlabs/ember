/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.feature.finance.entity.EventBudget;
import dev.chojo.ember.feature.finance.entity.EventBudgetChoice;
import dev.chojo.ember.feature.finance.entity.EventBudgetLink;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetGuards;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The budget of an appointment or event group: read, chosen and offered through its service, the group's by the
 * group's own address.
 */
class FinanceEventBudgetRoutesTest {
    private static final int STATION = 41;
    private static final EventBudget NONE = new EventBudget(null, null, false, false, false, true);
    private static final EventBudgetLink EVENT = new EventBudgetLink(5, STATION, null, null, null);
    private static final EventBudgetLink GROUP = new EventBudgetLink(3, STATION, null, null, null);

    private final FinanceEventBudgetService eventBudgets = mock(FinanceEventBudgetService.class);
    private final FinanceEventBudgetGuards guards = mock(FinanceEventBudgetGuards.class);
    private final RouteHarness harness = RouteHarness.serving(new FinanceEventBudgetRoutes(eventBudgets, guards));

    /** An appointment's budget is read, chosen with the budget's id, removed with none, and its choices listed. */
    @Test
    void anAppointmentsBudgetIsReadAndChosen() {
        when(guards.requireEvent(any(), eq(5))).thenReturn(EVENT);
        when(eventBudgets.ofEvent(any(), eq(EVENT))).thenReturn(NONE);
        when(eventBudgets.chooseForEvent(any(), eq(EVENT), any())).thenReturn(NONE);
        when(eventBudgets.choicesFor(any(), eq(EVENT)))
                .thenReturn(List.of(new EventBudgetChoice(9, "Lager", "Zeltlager", "Giro", true)));
        var session = harness.as(TestSessions.member(STATION));

        var read = harness.request(client -> client.get(PREFIX + "/events/5/budget", session));
        var chosen =
                harness.request(client -> client.put(PREFIX + "/events/5/budget", body("{\"budgetId\":9}"), session));
        var removed = harness.request(
                client -> client.put(PREFIX + "/events/5/budget", body("{\"budgetId\":null}"), session));
        var choices = harness.request(client -> client.get(PREFIX + "/events/5/budget/choices", session));

        assertEquals(200, read.code());
        assertTrue(json(read).get("mayChoose").asBoolean());
        assertEquals(200, chosen.code());
        assertEquals(200, removed.code());
        verify(eventBudgets).chooseForEvent(any(), eq(EVENT), eq(9));
        verify(eventBudgets).chooseForEvent(any(), eq(EVENT), isNull());
        assertEquals(9, json(choices).get(0).get("budgetId").asInt());
        assertTrue(json(choices).get(0).get("sharesCategory").asBoolean());
    }

    /** An event group's budget has addresses of its own beside the appointments'. */
    @Test
    void aGroupsBudgetIsReadAndChosen() {
        when(guards.requireGroup(any(), eq(3))).thenReturn(GROUP);
        when(eventBudgets.ofGroup(any(), eq(GROUP))).thenReturn(NONE);
        when(eventBudgets.chooseForGroup(any(), eq(GROUP), any())).thenReturn(NONE);
        when(eventBudgets.choicesFor(any(), eq(GROUP))).thenReturn(List.of());
        var session = harness.as(TestSessions.member(STATION));

        var read = harness.request(client -> client.get(PREFIX + "/events/groups/3/budget", session));
        var chosen = harness.request(
                client -> client.put(PREFIX + "/events/groups/3/budget", body("{\"budgetId\":4}"), session));
        var choices = harness.request(client -> client.get(PREFIX + "/events/groups/3/budget/choices", session));

        assertEquals(200, read.code());
        assertEquals(200, chosen.code());
        assertEquals(200, choices.code());
        verify(eventBudgets).chooseForGroup(any(), eq(GROUP), eq(4));
        verify(guards, times(3)).requireGroup(any(), eq(3));
    }
}
