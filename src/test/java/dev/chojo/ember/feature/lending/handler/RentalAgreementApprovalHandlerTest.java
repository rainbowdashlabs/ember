/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.handler;

import dev.chojo.ember.event.events.LendingStatusChanged;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.lending.service.RentalAgreements;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** A loan's rental agreement is drawn when the loan is approved, and at no other step. */
class RentalAgreementApprovalHandlerTest {

    @Test
    void anApprovalDrawsTheAgreement() {
        var agreements = mock(RentalAgreements.class);
        var handler = new RentalAgreementApprovalHandler(() -> agreements);

        handler.handle(event(LendingStatus.LENT));
        verify(agreements, never()).draftOnApproval(anyInt());

        handler.handle(event(LendingStatus.APPROVED));
        verify(agreements).draftOnApproval(9);
    }

    private static LendingStatusChanged event(LendingStatus status) {
        return new LendingStatusChanged(3, 3, 9, NotificationType.LENDING_STATUS_CHANGE, "Organisation", status, null);
    }
}
