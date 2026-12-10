/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.handler;

import dev.chojo.ember.event.events.LendingStatusChanged;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingRequestItem;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.service.LoanChargeService;
import dev.chojo.ember.feature.lending.service.LoanChargeService.PricedLine;
import dev.chojo.ember.feature.lending.service.LoanService;
import dev.chojo.ember.feature.lending.service.LoanService.LineNamer;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LoanChargeSeedHandlerTest {
    private static final LocalDate DAY = LocalDate.of(2030, 6, 12);

    /** An approved loan to a member or a guest seeds its charges from its lines; any other step or a station loan does not. */
    @Test
    void anApprovedLoanToABorrowerSeedsItsCharges() {
        var loans = mock(LendingRepository.class);
        var loanService = mock(LoanService.class);
        var charges = mock(LoanChargeService.class);
        var loan = loan(BorrowerKind.GUEST);
        var line = new LendingRequestItem(5, 9, 7, null, null, 2, null, "");
        var namer = mock(LineNamer.class);
        when(namer.nameOf(loan, line)).thenReturn("Zelt");
        when(loans.findRequestById(9)).thenReturn(Optional.of(loan));
        when(loanService.findRequestItems(9)).thenReturn(List.of(line));
        when(loanService.lineNamer(anyList(), anyList())).thenReturn(namer);
        var price = new LinePrice(1500, PriceUnit.PER_DAY, null);
        when(loans.findLinePrices(9)).thenReturn(Map.of(5, price));
        var handler = new LoanChargeSeedHandler(loans, () -> loanService, charges);

        handler.handle(event(LendingStatus.LENT));
        verifyNoInteractions(charges);
        handler.handle(event(LendingStatus.APPROVED));

        verify(charges).seed(loan, List.of(new PricedLine("Zelt", 2, price)));
    }

    /** A loan between stations is never seeded. */
    @Test
    void aLoanBetweenStationsIsLeftAlone() {
        var loans = mock(LendingRepository.class);
        var charges = mock(LoanChargeService.class);
        when(loans.findRequestById(9)).thenReturn(Optional.of(loan(BorrowerKind.STATION)));

        new LoanChargeSeedHandler(loans, () -> mock(LoanService.class), charges).handle(event(LendingStatus.APPROVED));

        verifyNoInteractions(charges);
    }

    private static LendingStatusChanged event(LendingStatus status) {
        return new LendingStatusChanged(3, 3, 9, NotificationType.LENDING_STATUS_CHANGE, "FF", status, null);
    }

    private static LendingRequest loan(BorrowerKind kind) {
        return new LendingRequest(
                9,
                null,
                UUID.randomUUID(),
                LendingStatus.APPROVED,
                DAY,
                DAY,
                null,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                "",
                UUID.randomUUID(),
                kind,
                null,
                null,
                "Erika",
                null);
    }
}
