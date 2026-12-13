/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.LoanCharge;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LoanChargeRepository;
import dev.chojo.ember.feature.lending.repository.LoanDepositRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The deposit of a loan to a member or a guest: taken in once the loan is agreed, settled once at the return, all of
 * it back or a part kept with a reason, which becomes a charge while the loan is not invoiced. Each step leaves a
 * message on the loan.
 */
class LoanDepositServiceTest extends RepositoryTestBase {
    private static final LocalDate FRIDAY = LocalDate.of(2030, 7, 12);
    private static final LocalDate SUNDAY = LocalDate.of(2030, 7, 14);
    private static final LendingRepository loans = new LendingRepository();
    private static final LoanChargeRepository chargeRepo = new LoanChargeRepository();
    private static final LoanDepositRepository depositRepo = new LoanDepositRepository();
    private static final LendingInvoicingService invoicing = mock(LendingInvoicingService.class);
    private static final LoanInvoiceService invoices = mock(LoanInvoiceService.class);
    private static LoanDepositService service;
    private static Station lender;
    private static StationMember borrower;
    private static StationMember manager;

    @BeforeAll
    static void setup() {
        var borrowerLoans = new BorrowerLoans(loans, stationRepo);
        var charges = new LoanChargeService(chargeRepo, loans, stationRepo, invoicing, () -> invoices, borrowerLoans);
        service = new LoanDepositService(borrowerLoans, depositRepo, charges, loans);
        lender = stationRepo.create("Loan Deposit Lender");
        borrower = stationMemberRepo.create(
                lender.id(),
                accountRepo
                        .create("loan-deposit-borrower@test.com", "Bert", "Borrower")
                        .id());
        manager = stationMemberRepo.create(
                lender.id(),
                accountRepo
                        .create("loan-deposit-manager@test.com", "Mara", "Manager")
                        .id());
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(lender.id());
    }

    @BeforeEach
    void notInvoiced() {
        when(invoicing.holderOf(anyInt())).thenReturn(Optional.empty());
        when(invoices.invoiced(anyInt(), anyInt())).thenReturn(false);
    }

    private static void refused(FederationRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    /** A loan of the member asking a deposit, moved to the status given. */
    private static LendingRequest loan(LendingStatus status, Integer depositCents) {
        var loan = loans.createBorrowerLoan(
                lender.uid(),
                new LoanBorrower.Member(borrower.id(), "Bert Borrower"),
                FRIDAY,
                SUNDAY,
                null,
                "Fest",
                null);
        depositRepo.fix(loan.id(), depositCents);
        loans.updateRequestStatus(loan.id(), status);
        return loans.findRequestById(loan.id()).orElseThrow();
    }

    @Test
    void aDepositIsTakenInOnceTheLoanIsAgreedAndCanBeTakenBack() {
        var requested = loan(LendingStatus.REQUESTED, 5000);
        refused(
                FederationRefusal.LENDING_DEPOSIT_NOT_AGREED,
                () -> service.receive(lender.id(), requested.id(), manager.id(), true));

        var agreed = loan(LendingStatus.APPROVED, 5000);
        assertNotNull(
                service.receive(lender.id(), agreed.id(), manager.id(), true).receivedAt());
        assertTrue(service.of(lender.id(), agreed.id()).held());
        assertNull(
                service.receive(lender.id(), agreed.id(), manager.id(), false).receivedAt());
        assertTrue(loans.findMessagesByRequest(agreed.id()).stream()
                .anyMatch(message -> message.isSystem() && message.message().startsWith("Kaution erhalten")));

        var without = loan(LendingStatus.APPROVED, null);
        refused(
                FederationRefusal.LENDING_DEPOSIT_NONE,
                () -> service.receive(lender.id(), without.id(), manager.id(), true));
    }

    @Test
    void aHeldDepositGoesBackWhole() {
        var lent = loan(LendingStatus.LENT, 4000);
        refused(
                FederationRefusal.LENDING_DEPOSIT_NOT_HELD,
                () -> service.settle(lender.id(), lent.id(), manager.id(), null, null));
        service.receive(lender.id(), lent.id(), manager.id(), true);

        var settled = service.settle(lender.id(), lent.id(), manager.id(), null, null);
        assertEquals(4000, settled.deposit().returnedCents());
        assertEquals(0, settled.deposit().keptCents());
        assertFalse(settled.keptNotCharged());
        assertFalse(settled.deposit().held());
        assertTrue(chargeRepo.find(lent.id()).isEmpty());

        refused(
                FederationRefusal.LENDING_DEPOSIT_SETTLED,
                () -> service.settle(lender.id(), lent.id(), manager.id(), null, null));
        refused(
                FederationRefusal.LENDING_DEPOSIT_SETTLED,
                () -> service.receive(lender.id(), lent.id(), manager.id(), false));
    }

    @Test
    void aKeptPartNeedsAReasonStaysWithinTheDepositAndBecomesACharge() {
        var returned = loan(LendingStatus.LENT, 6000);
        service.receive(lender.id(), returned.id(), manager.id(), true);
        loans.updateRequestStatus(returned.id(), LendingStatus.RETURNED);

        refused(
                FederationRefusal.LENDING_DEPOSIT_KEPT_INVALID,
                () -> service.settle(lender.id(), returned.id(), manager.id(), 1000, "  "));
        refused(
                FederationRefusal.LENDING_DEPOSIT_KEPT_INVALID,
                () -> service.settle(lender.id(), returned.id(), manager.id(), 7000, "Riss"));
        refused(
                FederationRefusal.LENDING_DEPOSIT_KEPT_INVALID,
                () -> service.settle(lender.id(), returned.id(), manager.id(), -1, "Riss"));

        var settled = service.settle(lender.id(), returned.id(), manager.id(), 1500, " Riss in der Plane ");
        assertEquals(4500, settled.deposit().returnedCents());
        assertEquals(1500, settled.deposit().keptCents());
        assertEquals("Riss in der Plane", settled.deposit().note());
        assertFalse(settled.keptNotCharged());
        List<LoanCharge> charged = chargeRepo.find(returned.id());
        assertEquals(1, charged.size());
        assertEquals(
                "Einbehaltene Kaution: Riss in der Plane", charged.getFirst().text());
        assertEquals(1500, charged.getFirst().unitPriceCents());
    }

    @Test
    void aKeptPartOfAnInvoicedLoanIsRecordedOnly() {
        var lent = loan(LendingStatus.LENT, 3000);
        service.receive(lender.id(), lent.id(), manager.id(), true);
        when(invoices.invoiced(lender.id(), lent.id())).thenReturn(true);

        var settled = service.settle(lender.id(), lent.id(), manager.id(), 3000, "Verloren");
        assertEquals(0, settled.deposit().returnedCents());
        assertEquals(3000, settled.deposit().keptCents());
        assertTrue(settled.keptNotCharged());
        assertTrue(chargeRepo.find(lent.id()).isEmpty());
    }

    /** A loan withdrawn after its deposit was taken in gives the deposit back, so it does not stay held. */
    @Test
    void aWithdrawnLoanSettlesTheDepositItHeld() {
        var agreed = loan(LendingStatus.APPROVED, 2500);
        service.receive(lender.id(), agreed.id(), manager.id(), true);
        loans.updateRequestStatus(agreed.id(), LendingStatus.DECLINED);

        refused(
                FederationRefusal.LENDING_DEPOSIT_NOT_AGREED,
                () -> service.receive(lender.id(), agreed.id(), manager.id(), false));
        var settled = service.settle(lender.id(), agreed.id(), manager.id(), null, null);
        assertEquals(2500, settled.deposit().returnedCents());
        assertFalse(settled.deposit().held());
    }

    /** A receipt forgotten at the handout is recorded after the return, and the deposit is then settled. */
    @Test
    void aForgottenReceiptIsRecordedAfterTheReturn() {
        var returned = loan(LendingStatus.RETURNED, 2000);

        assertNotNull(
                service.receive(lender.id(), returned.id(), manager.id(), true).receivedAt());
        assertEquals(
                2000,
                service.settle(lender.id(), returned.id(), manager.id(), null, null)
                        .deposit()
                        .returnedCents());
    }
}
