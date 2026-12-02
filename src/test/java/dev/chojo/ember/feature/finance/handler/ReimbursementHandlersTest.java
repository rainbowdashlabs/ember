/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.event.events.FinanceInvoicePaid;
import dev.chojo.ember.event.events.ReimbursementRejected;
import dev.chojo.ember.event.events.ReimbursementSubmitted;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.finance.service.ReimbursementHandlers;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Who hears about a reimbursement: its account's bookkeepers or the inbox sorters when filed, the member afterwards. */
class ReimbursementHandlersTest {
    private static final int STATION = 21;

    private final Notifier notifier = mock(Notifier.class);
    private final RestrictionService restrictions = mock(RestrictionService.class);
    private final FinanceAccountRepository accounts = mock(FinanceAccountRepository.class);
    private final FinanceReimbursementRepository reimbursements = mock(FinanceReimbursementRepository.class);

    /** A reimbursement on an account goes to that account's bookkeepers, without the member who filed it. */
    @Test
    void aReimbursementOnAnAccountGoesToItsBookkeepers() {
        var audience = new RestrictionAudience(List.of(), List.of(), List.of(), List.of(4, 9), RestrictionMode.AND);
        when(accounts.findByStation(STATION)).thenReturn(List.of(account(3)));
        when(restrictions.audienceOf(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, 3))
                .thenReturn(audience);
        when(restrictions.membersIn(STATION, Map.of(3, audience))).thenReturn(Map.of(3, List.of(4, 9)));

        submittedHandler().handle(new ReimbursementSubmitted(STATION, 1, 3, 9, "Rolf Member", "Stiefel", 4590));

        verify(notifier)
                .notify(
                        eq(StationAudience.members(Set.of(4)).except(9)),
                        eq(NotificationType.FINANCE_REIMBURSEMENT_SUBMITTED),
                        any(NotificationData.class),
                        eq(Delivery.EVERY_TIME));
    }

    /**
     * One in the inbox, on an account nobody keeps the books of, or on one only its member keeps the books of, goes
     * to the finance managers and the bookkeepers of every account; an account naming nobody adds nobody.
     */
    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {5, 6})
    void aReimbursementNobodyKeepsGoesToTheSorters(Integer accountId) {
        when(accounts.findByStation(STATION)).thenReturn(List.of(account(3), account(5), account(6)));
        var named = new RestrictionAudience(List.of(), List.of(), List.of(), List.of(4), RestrictionMode.AND);
        var filer = new RestrictionAudience(List.of(), List.of(), List.of(), List.of(9), RestrictionMode.AND);
        when(restrictions.audienceOf(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, 6))
                .thenReturn(filer);
        when(restrictions.audienceOf(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, 3))
                .thenReturn(named);
        when(restrictions.audienceOf(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, 5))
                .thenReturn(RestrictionAudience.empty());
        when(restrictions.membersIn(STATION, Map.of(3, named, 6, filer)))
                .thenReturn(Map.of(3, List.of(4), 6, List.of(9)));

        submittedHandler().handle(new ReimbursementSubmitted(STATION, 1, accountId, 9, "Rolf Member", "Stiefel", 4590));

        verify(restrictions, never()).membersIn(STATION, RestrictionAudience.empty());
        verify(notifier)
                .notify(
                        eq(StationAudience.holders(STATION, StationPermission.FINANCE_MANAGER)
                                .and(StationAudience.members(Set.of(4, 9)))
                                .except(9)),
                        eq(NotificationType.FINANCE_REIMBURSEMENT_SUBMITTED),
                        any(NotificationData.class),
                        eq(Delivery.EVERY_TIME));
    }

    /** Paying the receipt notifies the member; paying any other invoice notifies nobody. */
    @Test
    void payingTheReceiptTellsTheMember() {
        when(reimbursements.findByInvoice(7)).thenReturn(Optional.of(reimbursement(7)));
        when(reimbursements.findByInvoice(8)).thenReturn(Optional.empty());
        var handler = new ReceiptInvoicePaidHandler(notifier, reimbursements);

        handler.handle(new FinanceInvoicePaid(STATION, 8));
        handler.handle(new FinanceInvoicePaid(STATION, 7));

        verify(notifier)
                .notify(
                        eq(StationAudience.member(9)),
                        eq(NotificationType.FINANCE_REIMBURSEMENT_PAID),
                        any(NotificationData.class),
                        eq(Delivery.EVERY_TIME));
    }

    /** A rejection notifies the member. */
    @Test
    void aRejectionTellsTheMember() {
        new ReimbursementRejectedHandler(notifier)
                .handle(new ReimbursementRejected(STATION, 1, 9, "Stiefel", "Doppelt"));

        verify(notifier)
                .notify(
                        eq(StationAudience.member(9)),
                        eq(NotificationType.FINANCE_REIMBURSEMENT_REJECTED),
                        any(NotificationData.class),
                        eq(Delivery.EVERY_TIME));
    }

    private ReimbursementSubmittedHandler submittedHandler() {
        return new ReimbursementSubmittedHandler(
                notifier, new ReimbursementHandlers(mock(FinanceAccessService.class), accounts, restrictions));
    }

    private static FinanceAccount account(int id) {
        return new FinanceAccount(
                id, STATION, 1, "Konto " + id, AccountKind.CASH, null, null, null, false, false, Instant.EPOCH);
    }

    private static FinanceReimbursement reimbursement(int invoiceId) {
        return new FinanceReimbursement(
                1,
                STATION,
                9,
                "Rolf Member",
                "Stiefel",
                4590,
                ReimbursementStatus.PAID,
                "",
                invoiceId,
                3,
                null,
                2,
                null,
                null,
                null,
                "beleg.pdf",
                "application/pdf",
                Instant.EPOCH,
                Instant.EPOCH);
    }
}
