/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.ClaimDirection;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * When an invoice comes due for its notice: an incoming one from three days before its due day until that day, an
 * outgoing one from the day after it for two weeks; and the sweep is scheduled as its own task.
 */
class FinanceDueNoticesTest {
    private static final LocalDate DUE = LocalDate.of(2026, 12, 15);

    /** An incoming invoice is notified in the three days before its due day and on it, not before nor after. */
    @Test
    void incomingInvoicesAreNotifiedAheadOfTheirDay() {
        var claim = claim(ClaimDirection.PAYABLE);

        assertFalse(FinanceDueNotices.due(claim, DUE.minusDays(4)));
        assertTrue(FinanceDueNotices.due(claim, DUE.minusDays(3)));
        assertTrue(FinanceDueNotices.due(claim, DUE));
        assertFalse(FinanceDueNotices.due(claim, DUE.plusDays(1)));
    }

    /** An outgoing invoice is notified from the day after its due day, for two weeks. */
    @Test
    void outgoingInvoicesAreNotifiedOnceOverdue() {
        var claim = claim(ClaimDirection.RECEIVABLE);

        assertFalse(FinanceDueNotices.due(claim, DUE));
        assertTrue(FinanceDueNotices.due(claim, DUE.plusDays(1)));
        assertTrue(FinanceDueNotices.due(claim, DUE.plusDays(14)));
        assertFalse(FinanceDueNotices.due(claim, DUE.plusDays(15)));
    }

    /** The sweep runs as its own scheduled task, every hour. */
    @Test
    void theSweepIsScheduled() {
        var notices = new FinanceDueNotices(
                mock(FinanceClaimRepository.class),
                mock(ReimbursementHandlers.class),
                mock(StationRepository.class),
                mock(Notifier.class),
                mock(ModuleAvailability.class));
        var task = notices.scheduledTasks().getFirst();

        assertEquals("finance-due-notices", task.name());
        assertEquals(Duration.ofHours(1), task.schedule().period());
        task.work().run();
    }

    /**
     * A station whose finances are switched off gets no notice, and its invoices stay unmarked so they are notified
     * once the finances are on again; whether they are on is asked once per station and sweep.
     */
    @Test
    void switchedOffFinancesGetNoNotice() {
        var claims = mock(FinanceClaimRepository.class);
        var notifier = mock(Notifier.class);
        var modules = mock(ModuleAvailability.class);
        when(claims.dueNoticeCandidates(any(), any()))
                .thenReturn(List.of(claim(ClaimDirection.PAYABLE), claim(ClaimDirection.PAYABLE)));
        when(modules.isOn(2, StationModule.FINANCE)).thenReturn(false);
        var notices = new FinanceDueNotices(
                claims, mock(ReimbursementHandlers.class), mock(StationRepository.class), notifier, modules);

        assertEquals(0, notices.sweep(DUE.atStartOfDay(ZoneOffset.UTC).toInstant()));
        verify(modules, times(1)).isOn(2, StationModule.FINANCE);
        verify(claims, never()).markDueNoticeSent(anyInt());
        verifyNoInteractions(notifier);
    }

    private static FinanceClaim claim(ClaimDirection direction) {
        return new FinanceClaim(
                1,
                2,
                null,
                3,
                direction,
                4,
                5,
                6,
                null,
                1000L,
                null,
                null,
                "Lieferant",
                "RE-1",
                null,
                "",
                DUE,
                null,
                "",
                0,
                ClaimState.OPEN,
                null,
                null,
                null);
    }
}
