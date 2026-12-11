/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceParty;
import dev.chojo.ember.feature.finance.entity.FinancePartyPanel;
import dev.chojo.ember.feature.finance.service.FinancePartyGuards;
import dev.chojo.ember.feature.finance.service.FinancePartyService;
import dev.chojo.ember.feature.station.entity.StationModule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The finance panel of a member or an address book entry is answered for the party the guards find at the caller's
 * station, carries no IBAN, and is closed while the station's finances are switched off.
 */
class FinancePartyRoutesTest {
    private static final int STATION = 41;

    private final FinancePartyService parties = mock(FinancePartyService.class);
    private final FinancePartyGuards guards = mock(FinancePartyGuards.class);
    private final RouteHarness harness = RouteHarness.serving(new FinancePartyRoutes(parties, guards));

    /** Both panels answer for the party of the path, as the guards hand it on. */
    @Test
    void bothPanelsAnswerForTheGuardedParty() {
        var member = FinanceParty.member(5);
        var entry = FinanceParty.counterparty(6);
        when(guards.requireMember(any(StationSession.class), eq(5))).thenReturn(member);
        when(guards.requireCounterparty(any(StationSession.class), eq(6))).thenReturn(entry);
        when(parties.panel(any(), eq(member))).thenReturn(panel("Paula"));
        when(parties.panel(any(), eq(entry))).thenReturn(panel("Lieferant"));
        var session = harness.as(TestSessions.member(STATION));

        var read = json(harness.request(client -> client.get(PREFIX + "/finance/parties/members/5", session)));
        var entryRead =
                json(harness.request(client -> client.get(PREFIX + "/finance/parties/counterparties/6", session)));

        assertEquals("Paula", read.get("name").asText());
        assertFalse(read.has("iban"));
        assertEquals("Lieferant", entryRead.get("name").asText());
    }

    /** A refusal of the guards reaches the caller, and switched off finances answer nothing. */
    @Test
    void refusalsAndSwitchedOffFinancesReachTheCaller() {
        when(guards.requireMember(any(StationSession.class), eq(9))).thenThrow(FinanceRefusal.MEMBER_NOT_HERE.raise());
        var session = harness.as(TestSessions.member(STATION));

        var foreign = harness.request(client -> client.get(PREFIX + "/finance/parties/members/9", session));
        assertEquals(FinanceRefusal.MEMBER_NOT_HERE, refusalOf(foreign));

        harness.withModulesOff(StationModule.FINANCE);
        var off = harness.request(client -> client.get(PREFIX + "/finance/parties/counterparties/6", session));
        assertEquals(GeneralRefusal.MODULE_SWITCHED_OFF, refusalOf(off));
        verify(parties, never()).panel(any(), any());
    }

    private static FinancePartyPanel panel(String name) {
        return new FinancePartyPanel(name, List.of(), List.of(), List.of(), List.of(), true, false);
    }
}
