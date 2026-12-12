/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.handler;

import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.LendingStatusChanged;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.lending.service.RentalAgreements;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;

/**
 * Draws the rental agreement of a guest loan once the loan is approved, after the approval is committed, so an
 * agreement that cannot be drawn never takes the approval back.
 *
 * <p>The agreements are reached through a provider: drawing one goes through the loans, whose service publishes the
 * very events this handler receives.
 */
@Singleton
public class RentalAgreementApprovalHandler implements DomainEventHandler<LendingStatusChanged> {
    private final Provider<RentalAgreements> agreements;

    @Inject
    public RentalAgreementApprovalHandler(Provider<RentalAgreements> agreements) {
        this.agreements = agreements;
    }

    @Override
    public Class<LendingStatusChanged> eventType() {
        return LendingStatusChanged.class;
    }

    @Override
    public void handle(LendingStatusChanged event) {
        if (event.status() != LendingStatus.APPROVED) return;
        Transactions.afterCommit(() -> agreements.get().draftOnApproval(event.requestId()));
    }
}
