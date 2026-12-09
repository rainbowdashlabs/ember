/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.handler;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.event.events.FinanceInvoiceApproved;
import dev.chojo.ember.event.events.FinanceInvoicePaid;
import dev.chojo.ember.event.events.ForwardedReimbursementMoved;
import dev.chojo.ember.event.events.ReimbursementAssigned;
import dev.chojo.ember.event.events.ReimbursementRejected;
import dev.chojo.ember.event.events.ReimbursementSubmitted;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.entity.ReimbursementStatus;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.service.FormerClaimantMail;
import dev.chojo.ember.feature.finance.service.ReimbursementHandlers;
import dev.chojo.ember.feature.mail.entity.ReimbursementMailStep;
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

/**
 * Who hears about a reimbursement: whoever sorts reimbursements when it is filed, its fund's or account's bookkeepers
 * once it is assigned, and the member afterwards.
 */
class ReimbursementHandlersTest {
    private static final int STATION = 21;

    private final Notifier notifier = mock(Notifier.class);
    private final RestrictionService restrictions = mock(RestrictionService.class);
    private final FinanceAccountRepository accounts = mock(FinanceAccountRepository.class);
    private final FinanceFundRepository funds = mock(FinanceFundRepository.class);
    private final FinanceReimbursementRepository reimbursements = mock(FinanceReimbursementRepository.class);
    private final FormerClaimantMail formerMail = mock(FormerClaimantMail.class);

    /**
     * A new reimbursement goes to the finance managers and the bookkeepers of every account, without the member who
     * filed it; an account naming nobody adds nobody.
     */
    @Test
    void aNewReimbursementGoesToTheSorters() {
        when(accounts.findByStation(STATION)).thenReturn(List.of(account(3), account(5), account(6)));
        var named = audience(4);
        var filer = audience(9);
        when(restrictions.audienceOf(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, 6))
                .thenReturn(filer);
        when(restrictions.audienceOf(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, 3))
                .thenReturn(named);
        when(restrictions.audienceOf(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, 5))
                .thenReturn(RestrictionAudience.empty());
        when(restrictions.membersIn(STATION, Map.of(3, named, 6, filer)))
                .thenReturn(Map.of(3, List.of(4), 6, List.of(9)));

        new ReimbursementSubmittedHandler(notifier, handlers())
                .handle(new ReimbursementSubmitted(STATION, 1, 9, "Rolf Member", "Stiefel", 4590));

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

    /** An assigned reimbursement goes to its fund's own bookkeepers, without the member who filed it. */
    @Test
    void anAssignedReimbursementGoesToItsFundsBookkeepers() {
        keepers(List.of(4), List.of(7, 9));

        assignedHandler().handle(new ReimbursementAssigned(STATION, 1, 3, 30, 9, "Rolf Member", "Stiefel", 5));

        verify(notifier)
                .notify(
                        eq(StationAudience.members(List.of(7)).except(9).except(5)),
                        eq(NotificationType.FINANCE_REIMBURSEMENT_ASSIGNED),
                        any(NotificationData.class),
                        eq(Delivery.EVERY_TIME));
    }

    /** On a fund only the member keeps the books of, it goes to the bookkeepers of the whole account. */
    @Test
    void aFundKeptOnlyByTheMemberFallsBackToTheAccount() {
        keepers(List.of(4, 9), List.of(9));

        assignedHandler().handle(new ReimbursementAssigned(STATION, 1, 3, 30, 9, "Rolf Member", "Stiefel", 5));

        verify(notifier)
                .notify(
                        eq(StationAudience.members(List.of(4)).except(9).except(5)),
                        eq(NotificationType.FINANCE_REIMBURSEMENT_ASSIGNED),
                        any(NotificationData.class),
                        eq(Delivery.EVERY_TIME));
    }

    /**
     * Where nobody but the member keeps the fund or the account, it goes to whoever sorts reimbursements, without the
     * sorter who assigned it.
     */
    @Test
    void aPlaceNobodyElseKeepsFallsBackToTheSorters() {
        keepers(List.of(9), List.of());

        assignedHandler().handle(new ReimbursementAssigned(STATION, 1, 3, 30, 9, "Rolf Member", "Stiefel", 5));

        verify(notifier)
                .notify(
                        eq(StationAudience.holders(STATION, StationPermission.FINANCE_MANAGER)
                                .and(StationAudience.members(Set.of(9)))
                                .except(9)
                                .except(5)),
                        eq(NotificationType.FINANCE_REIMBURSEMENT_ASSIGNED),
                        any(NotificationData.class),
                        eq(Delivery.EVERY_TIME));
    }

    /**
     * Paying the receipt notifies the member, and mails a member who left at the address kept for it; paying any other
     * invoice notifies nobody.
     */
    @Test
    void payingTheReceiptTellsTheMember() {
        when(reimbursements.findByInvoice(7)).thenReturn(Optional.of(reimbursement(7)));
        when(reimbursements.findByInvoice(8)).thenReturn(Optional.empty());
        var handler = new ReceiptInvoicePaidHandler(notifier, reimbursements, () -> formerMail);

        handler.handle(new FinanceInvoicePaid(STATION, 8));
        handler.handle(new FinanceInvoicePaid(STATION, 7));

        verify(notifier)
                .notify(
                        eq(StationAudience.member(9)),
                        eq(NotificationType.FINANCE_REIMBURSEMENT_PAID),
                        any(NotificationData.class),
                        eq(Delivery.EVERY_TIME));
        verify(formerMail).send(STATION, 1, 9, ReimbursementMailStep.PAID, "Stiefel", "");
    }

    /** Approving the receipt notifies the member and mails a member who left. */
    @Test
    void approvingTheReceiptTellsTheMember() {
        when(reimbursements.findByInvoice(7)).thenReturn(Optional.of(reimbursement(7)));

        new ReceiptInvoiceApprovedHandler(notifier, reimbursements, () -> formerMail)
                .handle(new FinanceInvoiceApproved(STATION, 7));

        verify(notifier)
                .notify(
                        eq(StationAudience.member(9)),
                        eq(NotificationType.FINANCE_REIMBURSEMENT_APPROVED),
                        any(NotificationData.class),
                        eq(Delivery.EVERY_TIME));
        verify(formerMail).send(STATION, 1, 9, ReimbursementMailStep.APPROVED, "Stiefel", "");
    }

    /** What the partner station it was forwarded to reports reaches the member, and a member who left by mail. */
    @Test
    void aForwardedReimbursementMovingOnTellsTheMember() {
        var handler = new ForwardedReimbursementMovedHandler(notifier, () -> formerMail);

        handler.handle(new ForwardedReimbursementMoved(STATION, 1, 9, "Stiefel", false));
        handler.handle(new ForwardedReimbursementMoved(STATION, 1, 9, "Stiefel", true));

        verify(formerMail).send(STATION, 1, 9, ReimbursementMailStep.APPROVED, "Stiefel", "");
        verify(formerMail).send(STATION, 1, 9, ReimbursementMailStep.PAID, "Stiefel", "");
    }

    /** A rejection notifies the member, and mails a member who left with the reason. */
    @Test
    void aRejectionTellsTheMember() {
        new ReimbursementRejectedHandler(notifier, () -> formerMail)
                .handle(new ReimbursementRejected(STATION, 1, 9, "Stiefel", "Doppelt"));

        verify(notifier)
                .notify(
                        eq(StationAudience.member(9)),
                        eq(NotificationType.FINANCE_REIMBURSEMENT_REJECTED),
                        any(NotificationData.class),
                        eq(Delivery.EVERY_TIME));
        verify(formerMail).send(STATION, 1, 9, ReimbursementMailStep.REJECTED, "Stiefel", "Doppelt");
    }

    private ReimbursementHandlers handlers() {
        return new ReimbursementHandlers(accounts, funds, restrictions);
    }

    private ReimbursementAssignedHandler assignedHandler() {
        return new ReimbursementAssignedHandler(notifier, handlers());
    }

    /** Account 3 with its keepers and its fund 30 with its own keepers. */
    private void keepers(List<Integer> ofAccount, List<Integer> ofFund) {
        when(accounts.findByStation(STATION)).thenReturn(List.of(account(3)));
        when(funds.findByStation(STATION))
                .thenReturn(List.of(new FinanceFund(30, 3, 1, "Jugend", 0, false, Instant.EPOCH)));
        var accountAudience = audience(ofAccount.toArray(Integer[]::new));
        var fundAudience = ofFund.isEmpty() ? RestrictionAudience.empty() : audience(ofFund.toArray(Integer[]::new));
        when(restrictions.audienceOf(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, 3))
                .thenReturn(accountAudience);
        when(restrictions.audienceOf(RestrictionType.FINANCE_FUND_BOOKKEEPERS, 30))
                .thenReturn(fundAudience);
        when(restrictions.membersIn(STATION, Map.of(3, accountAudience))).thenReturn(Map.of(3, ofAccount));
        if (!ofFund.isEmpty()) {
            when(restrictions.membersIn(STATION, Map.of(30, fundAudience))).thenReturn(Map.of(30, ofFund));
        }
    }

    private static RestrictionAudience audience(Integer... members) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(members), RestrictionMode.AND);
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
                null,
                2,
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
