/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.documents.repository.DocumentRepository;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Withdrawing the running reimbursements of a deleted member. */
class ReimbursementClosingTest extends RepositoryTestBase {
    private static final int STATION = 31;
    private static final int MEMBER = 11;

    /**
     * A reimbursement read as running, submitted or assigned, whose receipt moved on meanwhile is left as it is: the
     * refusal is logged and the erasure goes on with the next one.
     */
    @Test
    void aReimbursementThatMovedOnDoesNotStopTheErasure() {
        var reimbursements = mock(FinanceReimbursementRepository.class);
        var invoices = mock(FinanceInvoiceRepository.class);
        when(reimbursements.findByMember(STATION, MEMBER))
                .thenReturn(List.of(
                        running(5, 40, ReimbursementStatus.SUBMITTED),
                        running(6, 41, ReimbursementStatus.SUBMITTED),
                        running(7, 42, ReimbursementStatus.ASSIGNED)));
        when(invoices.lock(anyInt())).thenReturn(Optional.empty());
        var closing = new ReimbursementClosing(
                reimbursements, invoices, mock(DocumentRepository.class), mock(DocumentService.class));

        assertDoesNotThrow(() -> closing.memberDeleted(STATION, MEMBER));

        verify(invoices).lock(40);
        verify(invoices).lock(41);
        verify(invoices).lock(42);
        verify(reimbursements, never()).close(anyInt(), any(), anyString());
    }

    private static FinanceReimbursement running(int id, int invoiceId, ReimbursementStatus status) {
        return new FinanceReimbursement(
                id,
                STATION,
                MEMBER,
                "Ina Member",
                "Stiefel",
                4590,
                status,
                "",
                invoiceId,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "beleg.pdf",
                "application/pdf",
                Instant.EPOCH,
                Instant.EPOCH,
                0L,
                null,
                null,
                null,
                false,
                null,
                null,
                null,
                null,
                null,
                false,
                false,
                List.of());
    }
}
