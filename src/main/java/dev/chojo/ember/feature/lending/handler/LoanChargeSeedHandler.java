/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.LendingStatusChanged;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.service.LoanChargeService;
import dev.chojo.ember.feature.lending.service.LoanChargeService.PricedLine;
import dev.chojo.ember.feature.lending.service.LoanService;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

import java.util.List;

/**
 * Turns the prices on the lines of a loan to a guest or a member into its first charges once it is approved. The loan
 * service is reached through a provider, since it publishes the events this handler is bound to.
 */
@Singleton
public class LoanChargeSeedHandler implements DomainEventHandler<LendingStatusChanged> {
    private final LendingRepository loans;
    private final Provider<LoanService> loanService;
    private final LoanChargeService charges;

    @Inject
    public LoanChargeSeedHandler(
            LendingRepository loans, Provider<LoanService> loanService, LoanChargeService charges) {
        this.loans = loans;
        this.loanService = loanService;
        this.charges = charges;
    }

    @Override
    public Class<LendingStatusChanged> eventType() {
        return LendingStatusChanged.class;
    }

    @Override
    public void handle(LendingStatusChanged event) {
        if (event.status() != LendingStatus.APPROVED) return;
        var loan = loans.findRequestById(event.requestId()).orElse(null);
        if (loan == null || loan.borrowerKind() == BorrowerKind.STATION) return;
        var service = loanService.get();
        var items = service.findRequestItems(loan.id());
        var prices = loans.findLinePrices(loan.id());
        var namer = service.lineNamer(List.of(loan), items);
        charges.seed(
                loan,
                items.stream()
                        .map(item -> new PricedLine(namer.nameOf(loan, item), item.quantity(), prices.get(item.id())))
                        .toList());
    }
}
