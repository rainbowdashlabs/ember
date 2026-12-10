/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.InvoicePositionDraft;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.LoanCharge;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LoanChargeRepository;
import dev.chojo.ember.feature.lending.service.LoanChargeService.PricedLine;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The charges of a loan to a guest or a member: seeded once from the prices on its lines, checked like an invoice's
 * positions, totalled the way finance totals them, with VAT only where the issuing holder charges it, and kept to the
 * lending station's own loans to members and guests.
 */
class LoanChargeServiceTest extends RepositoryTestBase {
    private static final LocalDate FRIDAY = LocalDate.of(2030, 6, 14);
    private static final LocalDate SUNDAY = LocalDate.of(2030, 6, 16);
    private static final LendingRepository loans = new LendingRepository();
    private static final LoanChargeRepository chargeRepo = new LoanChargeRepository();
    private static final LendingGuestRepository guests = new LendingGuestRepository();
    private static final LendingInvoicingService invoicing = mock(LendingInvoicingService.class);
    private static final LoanInvoiceService invoices = mock(LoanInvoiceService.class);
    private static LoanChargeService service;
    private static Station lender;
    private static Station other;
    private static Account borrowerAccount;
    private static StationMember borrower;

    @BeforeAll
    static void setup() {
        service = new LoanChargeService(
                chargeRepo, loans, stationRepo, invoicing, () -> invoices, new BorrowerLoans(loans, stationRepo));
        lender = stationRepo.create("Loan Charge Lender");
        other = stationRepo.create("Loan Charge Other");
        borrowerAccount = accountRepo.create("loan-charge-borrower@test.com", "Bert", "Borrower");
        borrower = stationMemberRepo.create(lender.id(), borrowerAccount.id());
    }

    @BeforeEach
    void noVat() {
        when(invoicing.holderOf(anyInt())).thenReturn(Optional.empty());
        when(invoices.invoiced(anyInt(), anyInt())).thenReturn(false);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(lender.id());
        stationRepo.delete(other.id());
        accountRepo.delete(borrowerAccount.id());
    }

    /**
     * A price per day counts every day, one per weekend every weekend touched, one per week every week begun, one per
     * rental each piece once; the charges are seeded only once, and their totals are the invoice's.
     */
    @Test
    void thePricesOnTheLinesBecomeTheFirstChargesOnce() {
        var loan = memberLoan(4200);

        service.seed(
                loan,
                List.of(
                        new PricedLine("Zelt", 2, LinePrice.of(PriceUnit.PER_DAY, 1500, null)),
                        new PricedLine("Bänke", 3, LinePrice.of(PriceUnit.PER_WEEKEND, 800, null)),
                        new PricedLine("Grill", 1, LinePrice.of(PriceUnit.PER_RENTAL, 2000, null)),
                        new PricedLine("Bierbank", 10, LinePrice.of(PriceUnit.PER_WEEK, 500, null)),
                        new PricedLine("Kabeltrommel", 1, null)));
        service.seed(loan, List.of(new PricedLine("Anderes", 1, LinePrice.of(PriceUnit.PER_RENTAL, 1, null))));

        var view = service.view(lender.id(), loan.id());
        assertEquals(
                List.of(
                        new LoanCharge("2 × Zelt", BigDecimal.valueOf(3), "Tage", 3000, 0),
                        new LoanCharge("3 × Bänke", BigDecimal.ONE, "Wochenenden", 2400, 0),
                        new LoanCharge("Grill", BigDecimal.ONE, "Stück", 2000, 0),
                        new LoanCharge("10 × Bierbank", BigDecimal.ONE, "Wochen", 5000, 0)),
                view.charges());
        assertEquals(9000 + 2400 + 2000 + 5000, view.grossCents());
        assertEquals(4200, view.estimateCents());
        assertTrue(view.editable());
    }

    /**
     * A line priced per day, weekend and week is charged by its cheapest cover, one charge per unit it uses: eleven
     * days from a Friday to the Monday after next are a week and a long weekend rather than eleven days.
     */
    @Test
    void aLineIsChargedOnceForEachUnitItsCoverUses() {
        var loan = loans.createBorrowerLoan(
                lender.uid(),
                new LoanBorrower.Member(borrower.id(), "Bert Borrower"),
                FRIDAY,
                FRIDAY.plusDays(10),
                null,
                "Zeltlager",
                null);

        service.seed(loan, List.of(new PricedLine("Bierbank", 4, new LinePrice(300, 700, 1500, null, null))));

        assertEquals(
                List.of(
                        new LoanCharge("4 × Bierbank", BigDecimal.ONE, "Wochen", 6000, 0),
                        new LoanCharge("4 × Bierbank", BigDecimal.ONE, "Wochenenden", 2800, 0)),
                service.view(lender.id(), loan.id()).charges());
    }

    /** Two lines named and priced alike are two lines, and both are charged. */
    @Test
    void linesAlikeAreEachCharged() {
        var loan = memberLoan(null);
        var bench = new PricedLine("Bierbank", 1, LinePrice.of(PriceUnit.PER_DAY, 200, null));

        service.seed(loan, List.of(bench, bench));

        assertEquals(
                List.of(
                        new LoanCharge("Bierbank", BigDecimal.valueOf(3), "Tage", 200, 0),
                        new LoanCharge("Bierbank", BigDecimal.valueOf(3), "Tage", 200, 0)),
                service.view(lender.id(), loan.id()).charges());
    }

    /** A holder charging VAT seeds the standard rate and lets charges carry it; one charging none refuses any rate. */
    @Test
    void vatFollowsTheIssuingHolder() {
        var loan = memberLoan(null);
        assertRefused(
                FederationRefusal.LENDING_CHARGE_VAT_NOT_CHARGED,
                () -> service.replace(lender.id(), loan.id(), List.of(charge("Reinigung", 1, 2000, 19))));

        var holder = mock(FinanceHolder.class);
        when(holder.vatLiable()).thenReturn(true);
        when(invoicing.holderOf(anyInt())).thenReturn(Optional.of(holder));
        var view = service.replace(
                lender.id(), loan.id(), List.of(charge("Reinigung", 1, 2000, 19), charge("Transport", 2, 1000, 7)));

        assertTrue(view.vatLiable());
        assertEquals(4000, view.netCents());
        assertEquals(380 + 140, view.vatCents());
        assertEquals(4520, view.grossCents());
        assertEquals(2, view.vat().size());
    }

    /** Once the loan is invoiced, its charges stay as the invoice states them. */
    @Test
    void anInvoicedLoanKeepsItsCharges() {
        var loan = memberLoan(null);
        when(invoices.invoiced(lender.id(), loan.id())).thenReturn(true);

        assertFalse(service.view(lender.id(), loan.id()).editable());
        assertRefused(
                FederationRefusal.LENDING_CHARGES_INVOICED,
                () -> service.replace(lender.id(), loan.id(), List.of(charge("Reinigung", 1, 100, 0))));
        var guest = guests.saveConfirmed(lender.id(), "Ina Invoiced", "ina-invoiced@example.test", null, "[]");
        var guestLoan = loans.createBorrowerLoan(
                lender.uid(), new LoanBorrower.Guest(guest.id(), guest.name()), FRIDAY, SUNDAY, null, "", null);
        when(invoices.invoiced(lender.id(), guestLoan.id())).thenReturn(true);
        assertRefused(
                FederationRefusal.LENDING_CHARGES_INVOICED,
                () -> service.setBillingAddress(lender.id(), guestLoan.id(), "Weg 2"));
    }

    /** Charges are checked as an invoice's positions are, and an empty list removes them all. */
    @Test
    void chargesAreCheckedLikePositionsAndCanAllGo() {
        var loan = memberLoan(null);
        assertRefused(
                FinanceRefusal.INVOICE_POSITION_TEXT,
                () -> service.replace(lender.id(), loan.id(), List.of(charge(" ", 1, 100, 0))));
        assertRefused(
                FinanceRefusal.INVOICE_POSITION_QUANTITY,
                () -> service.replace(lender.id(), loan.id(), List.of(charge("Reinigung", 0, 100, 0))));

        service.replace(lender.id(), loan.id(), List.of(charge("Reinigung", 1, 100, 0)));
        assertTrue(service.replace(lender.id(), loan.id(), List.of()).charges().isEmpty());
    }

    /**
     * A guest's billing address is kept stripped, forgotten when blank, refused above what an invoice prints, and
     * forgotten with the guest's data; a member's loan keeps none.
     */
    @Test
    void aGuestsBillingAddressIsKeptStripped() {
        var guest = guests.saveConfirmed(lender.id(), "Erika Gast", "erika-charges@example.test", null, "[]");
        var loan = loans.createBorrowerLoan(
                lender.uid(), new LoanBorrower.Guest(guest.id(), guest.name()), FRIDAY, SUNDAY, null, "", null);
        assertRefused(
                FederationRefusal.LENDING_BILLING_ADDRESS_GUESTS_ONLY,
                () -> service.setBillingAddress(lender.id(), memberLoan(null).id(), "Weg 1"));

        assertEquals(
                "Bert Borrower\nWeg 1",
                service.setBillingAddress(lender.id(), loan.id(), "  Bert Borrower\nWeg 1 ")
                        .billingAddress());
        assertNull(service.setBillingAddress(lender.id(), loan.id(), "  ").billingAddress());
        assertRefused(
                FederationRefusal.LENDING_BILLING_ADDRESS_TOO_LONG,
                () -> service.setBillingAddress(lender.id(), loan.id(), "x".repeat(501)));

        service.setBillingAddress(lender.id(), loan.id(), "Erika Gast\nWeg 1");
        loans.moveStatus(loan.id(), Set.of(LendingStatus.REQUESTED), LendingStatus.DECLINED);
        assertTrue(guests.deleteNow(guest.id()));
        assertTrue(loans.billingAddress(loan.id()).isEmpty(), "the address goes with the guest's data");
    }

    /** A holder charging VAT seeds the standard rate onto the first charges. */
    @Test
    void aVatLiableHolderSeedsTheStandardRate() {
        var holder = mock(FinanceHolder.class);
        when(holder.vatLiable()).thenReturn(true);
        when(invoicing.holderOf(anyInt())).thenReturn(Optional.of(holder));
        var loan = memberLoan(null);

        service.seed(
                loan,
                List.of(
                        new PricedLine("Zelt", 1, LinePrice.of(PriceUnit.PER_RENTAL, 1000, null)),
                        new PricedLine("Gratis", 1, LinePrice.of(PriceUnit.PER_RENTAL, 0, null))));

        var view = service.view(lender.id(), loan.id());
        assertEquals(List.of(new LoanCharge("Zelt", BigDecimal.ONE, "Stück", 1000, 19)), view.charges());
        assertEquals(1190, view.grossCents());
        assertFalse(view.guestLoan());
        assertNull(view.billingAddress());
    }

    /** Another station's loan is not there, and a loan between stations carries no charges. */
    @Test
    void onlyTheLendersOwnLoansToMembersAndGuestsCarryCharges() {
        var loan = memberLoan(null);
        assertRefused(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS, () -> service.view(other.id(), loan.id()));

        var between = loans.createRequest(
                UUID.randomUUID(), other.uid(), lender.uid(), FRIDAY, SUNDAY, null, null, null, "Übung");
        assertRefused(
                FederationRefusal.LENDING_CHARGES_ONLY_FOR_BORROWERS, () -> service.view(lender.id(), between.id()));
        service.seed(between, List.of(new PricedLine("Zelt", 1, LinePrice.of(PriceUnit.PER_RENTAL, 100, null))));
        assertFalse(chargeRepo.find(between.id()).iterator().hasNext());
    }

    private static LendingRequest memberLoan(Integer estimateCents) {
        return loans.createBorrowerLoan(
                lender.uid(),
                new LoanBorrower.Member(borrower.id(), "Bert Borrower"),
                FRIDAY,
                SUNDAY,
                null,
                "Sommerfest",
                estimateCents);
    }

    private static InvoicePositionDraft charge(String text, int quantity, long cents, int vat) {
        return new InvoicePositionDraft(text, BigDecimal.valueOf(quantity), null, cents, vat);
    }
}
