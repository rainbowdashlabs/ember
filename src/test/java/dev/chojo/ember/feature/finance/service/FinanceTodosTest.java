/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceTodoCounts;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * What waits in the finances: nothing while they are switched off, own open amounts for every member, and invoices
 * and reimbursements only for whoever sorts or keeps books.
 */
class FinanceTodosTest {
    private static final int STATION = 7;

    private final ModuleAvailability modules = mock(ModuleAvailability.class);
    private final FinanceAccessService access = mock(FinanceAccessService.class);
    private final FinanceClaimRepository claims = mock(FinanceClaimRepository.class);
    private final FinanceReimbursementService reimbursements = mock(FinanceReimbursementService.class);
    private final GuardianPolicy guardians = mock(GuardianPolicy.class);
    private final StationRepository stations = mock(StationRepository.class);
    private final FinanceTodos todos = new FinanceTodos(modules, access, claims, reimbursements, guardians, stations);
    private final StationSession session = StationSession.of(TestSessions.member(STATION));

    /** Switched off finances count nothing and ask nothing. */
    @Test
    void switchedOffFinancesCountNothing() {
        when(modules.isOn(STATION, StationModule.FINANCE)).thenReturn(false);

        assertEquals(FinanceTodoCounts.NONE, todos.countsOf(session));
        verifyNoInteractions(claims, reimbursements);
    }

    /** A member without a role gets their own open amounts only. */
    @Test
    void aMemberWithoutARoleCountsTheirOwn() {
        when(modules.isOn(STATION, StationModule.FINANCE)).thenReturn(true);
        when(guardians.householdOf(TestSessions.MEMBER_ID)).thenReturn(List.of(TestSessions.MEMBER_ID, 12));
        when(claims.countOwedBy(STATION, List.of(TestSessions.MEMBER_ID, 12))).thenReturn(2);
        when(access.actorOf(any())).thenReturn(actor(false));

        assertEquals(new FinanceTodoCounts(0, 0, 2), todos.countsOf(session));
        verify(claims, never()).countWaitingInvoices(anyInt(), anyBoolean(), any(), any(), any());
        verify(reimbursements, never()).waitingCount(anyInt(), any());
    }

    /** A sorter gets the waiting invoices and the reimbursements to sort or handle. */
    @Test
    void aSorterCountsInvoicesAndReimbursements() {
        when(modules.isOn(STATION, StationModule.FINANCE)).thenReturn(true);
        when(guardians.householdOf(TestSessions.MEMBER_ID)).thenReturn(List.of(TestSessions.MEMBER_ID));
        when(access.actorOf(any())).thenReturn(actor(true));
        when(stations.findById(STATION)).thenReturn(Optional.empty());
        when(claims.countWaitingInvoices(eq(STATION), eq(true), eq(Set.of()), eq(Set.of()), any()))
                .thenReturn(4);
        when(reimbursements.waitingCount(eq(STATION), any())).thenReturn(3);

        assertEquals(new FinanceTodoCounts(4, 3, 0), todos.countsOf(session));
    }

    private static FinanceActor actor(boolean sorts) {
        return new FinanceActor(
                STATION,
                TestSessions.MEMBER_ID,
                sorts,
                List.of(),
                List.of(),
                Set.of(),
                sorts,
                false,
                ChangeActor.system("test"));
    }
}
