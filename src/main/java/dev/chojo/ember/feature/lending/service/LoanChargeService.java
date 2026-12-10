/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FinanceInvoiceTotals;
import dev.chojo.ember.feature.finance.entity.FinanceInvoiceTotals.VatShare;
import dev.chojo.ember.feature.finance.entity.InvoicePositionDraft;
import dev.chojo.ember.feature.finance.service.FinanceInvoicePositions;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.LoanCharge;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LoanChargeRepository;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.i18n.Localizer;
import dev.chojo.ember.util.Texts;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Provider;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What a loan to a guest or a member charges, and the address its invoice goes to. The charges have the shape of an
 * invoice's positions and add up the way finance adds them up, so the loan shows what its invoice will state. When a
 * loan is approved, the prices copied onto its lines become its first charges; the lending managers then add, change
 * or remove charges, such as cleaning or transport. VAT goes on a charge only where the holder issuing the station's
 * loan invoices charges it.
 */
@Singleton
public class LoanChargeService {
    private static final Localizer LOCALIZER = new Localizer();
    private static final int ADDRESS_LIMIT = 500;
    private static final int STANDARD_VAT = 19;

    private final LoanChargeRepository charges;
    private final LendingRepository loans;
    private final StationRepository stations;
    private final LendingInvoicingService invoicing;
    private final Provider<LoanInvoiceService> invoices;
    private final BorrowerLoans borrowerLoans;

    @Inject
    public LoanChargeService(
            LoanChargeRepository charges,
            LendingRepository loans,
            StationRepository stations,
            LendingInvoicingService invoicing,
            Provider<LoanInvoiceService> invoices,
            BorrowerLoans borrowerLoans) {
        this.charges = charges;
        this.loans = loans;
        this.stations = stations;
        this.invoicing = invoicing;
        this.invoices = invoices;
        this.borrowerLoans = borrowerLoans;
    }

    /**
     * The charges of a loan of the station, with what they add up to.
     *
     * @param stationId the station lending the gear
     * @param requestId the loan
     * @return the charges
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan is not the station's or is a loan between
     *                                                     stations
     */
    public ChargesView view(int stationId, int requestId) {
        return viewOf(stationId, borrowerLoans.requireOwned(stationId, requestId));
    }

    /**
     * Replaces the charges of a loan of the station with the ones given, in their order. Each is checked the way an
     * invoice's position is.
     *
     * @param stationId the station lending the gear
     * @param requestId the loan
     * @param drafts    the charges as entered, none to remove every one
     * @return the charges as written
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan is not the station's, a charge is not one an
     *                                                     invoice takes, or a charge carries VAT the issuing holder
     *                                                     does not charge
     */
    public ChargesView replace(int stationId, int requestId, @Nullable List<InvoicePositionDraft> drafts) {
        var loan = borrowerLoans.requireOwned(stationId, requestId);
        var given = Objects.requireNonNullElse(drafts, List.<InvoicePositionDraft>of());
        List<LoanCharge> checked = given.isEmpty()
                ? List.of()
                : FinanceInvoicePositions.checked(given).positions().stream()
                        .map(LoanCharge::of)
                        .toList();
        if (!vatLiable(stationId) && checked.stream().anyMatch(charge -> charge.vatRate() != 0)) {
            throw FederationRefusal.LENDING_CHARGE_VAT_NOT_CHARGED.raise();
        }
        Transactions.run(() -> {
            loans.lockRequest(loan.id());
            if (invoices.get().invoiced(stationId, loan.id())) throw FederationRefusal.LENDING_CHARGES_INVOICED.raise();
            charges.replace(loan.id(), checked);
        });
        return viewOf(stationId, loan);
    }

    /**
     * Writes the address the invoice of a loan of the station to a guest goes to; a member's invoice goes to the
     * address on their record.
     *
     * @param stationId the station lending the gear
     * @param requestId the loan
     * @param address   the address, blank to forget it
     * @return the charges with the address
     */
    public ChargesView setBillingAddress(int stationId, int requestId, @Nullable String address) {
        var loan = borrowerLoans.requireOwned(stationId, requestId);
        if (loan.borrowerKind() != BorrowerKind.GUEST)
            throw FederationRefusal.LENDING_BILLING_ADDRESS_GUESTS_ONLY.raise();
        String checked = checkedAddress(address);
        Transactions.run(() -> {
            loans.lockRequest(loan.id());
            if (invoices.get().invoiced(stationId, loan.id())) throw FederationRefusal.LENDING_CHARGES_INVOICED.raise();
            loans.setBillingAddress(loan.id(), checked);
        });
        return viewOf(stationId, loan);
    }

    /**
     * A billing address as it is kept: stripped, blank for none, refused above the length an invoice prints.
     *
     * @param address the address as entered
     * @return the address, or {@code null} for none
     */
    public static @Nullable String checkedAddress(@Nullable String address) {
        String stripped = Texts.strippedOrNull(address);
        if (stripped != null && stripped.length() > ADDRESS_LIMIT) {
            throw FederationRefusal.LENDING_BILLING_ADDRESS_TOO_LONG.raise();
        }
        return stripped;
    }

    /**
     * Turns the prices copied onto the lines of a loan into its first charges, once: a loan that has charges keeps
     * them. Each line is charged in the unit that prices it cheapest over the loan's days: a price per day for every
     * day, a price per weekend for every weekend touched, a price per week for every week begun, a price per rental
     * once for each piece. Lines without a price or at nothing are left out, and no more lines than an invoice holds.
     *
     * @param loan  the loan, just approved
     * @param lines its lines with their names and prices
     */
    public void seed(LendingRequest loan, List<PricedLine> lines) {
        if (loan.borrowerKind() == BorrowerKind.STATION) return;
        LocalDate from = loan.requestedDateFrom();
        LocalDate to = loan.requestedDateTo();
        var priced = lines.stream()
                .filter(line -> line.price() != null
                        && LendingTermsService.priceOf(Objects.requireNonNull(line.price()), from, to) > 0)
                .filter(line -> !Texts.strip(line.name()).isEmpty() && line.quantity() > 0)
                .limit(FinanceInvoicePositions.POSITION_LIMIT)
                .toList();
        if (priced.isEmpty()) return;
        int stationId = borrowerLoans.stationOf(loan);
        var station = stations.findById(stationId).orElse(null);
        var texts = LOCALIZER.get("lending", StationFormat.languageOf(station), "charge");
        int vatRate = vatLiable(stationId) ? STANDARD_VAT : 0;
        var seeded = new ArrayList<LoanCharge>();
        for (var line : priced) {
            LinePrice price = Objects.requireNonNull(line.price());
            PriceUnit unit = LendingTermsService.cheapestUnit(price, from, to).orElseThrow();
            int cents = Objects.requireNonNull(price.cents(unit));
            String name = Texts.strip(line.name());
            var charge = unit == PriceUnit.PER_RENTAL
                    ? new LoanCharge(name, BigDecimal.valueOf(line.quantity()), texts.get("PER_RENTAL"), cents, vatRate)
                    : new LoanCharge(
                            timesText(texts, line.quantity(), name),
                            BigDecimal.valueOf(LendingTermsService.unitsOf(unit, from, to)),
                            texts.get(unit.name()),
                            (long) cents * line.quantity(),
                            vatRate);
            seeded.add(fitted(charge));
        }
        charges.seed(loan.id(), seeded);
    }

    private static String timesText(Map<String, String> texts, int quantity, String name) {
        if (quantity == 1) return name;
        return texts.getOrDefault("times", "{quantity} × {name}")
                .replace("{quantity}", Integer.toString(quantity))
                .replace("{name}", name);
    }

    private static LoanCharge fitted(LoanCharge charge) {
        String text = charge.text().length() > 200 ? charge.text().substring(0, 200) : charge.text();
        return new LoanCharge(text, charge.quantity(), charge.unit(), charge.unitPriceCents(), charge.vatRate());
    }

    private ChargesView viewOf(int stationId, LendingRequest loan) {
        var current = charges.find(loan.id());
        var totals = FinanceInvoiceTotals.of(
                current.stream().map(LoanCharge::position).toList());
        return new ChargesView(
                current,
                totals.vat(),
                totals.netCents(),
                totals.vatCents(),
                totals.grossCents(),
                loan.estimateCents(),
                vatLiable(stationId),
                !invoices.get().invoiced(stationId, loan.id()),
                loan.borrowerKind() == BorrowerKind.GUEST,
                loan.borrowerKind() == BorrowerKind.GUEST
                        ? loans.billingAddress(loan.id()).orElse(null)
                        : null);
    }

    private boolean vatLiable(int stationId) {
        return invoicing.holderOf(stationId).map(FinanceHolder::vatLiable).orElse(false);
    }

    /**
     * A line of a loan as its charges are seeded from it.
     *
     * @param name     what the line asks for
     * @param quantity how many
     * @param price    the price copied onto it, or {@code null}
     */
    public record PricedLine(
            String name, int quantity, @Nullable LinePrice price) {}

    /**
     * The charges of a loan with what they add up to.
     *
     * @param charges        the charges, in their order
     * @param vat            the VAT per rate that occurs
     * @param netCents       the sum of the net amounts
     * @param vatCents       the VAT of every rate
     * @param grossCents     what is owed
     * @param estimateCents  the price the borrower was shown when asking, for comparison, or {@code null}
     * @param vatLiable      whether the holder issuing the station's loan invoices charges VAT
     * @param editable       whether the charges can still change, which ends once an invoice is issued
     * @param guestLoan      whether the loan is to a guest, whose invoice goes to the billing address kept here; a
     *                       member's invoice goes to the address on their record
     * @param billingAddress the address the invoice goes to, or {@code null} until known and on a member's loan
     */
    public record ChargesView(
            List<LoanCharge> charges,
            List<VatShare> vat,
            long netCents,
            long vatCents,
            long grossCents,
            @Nullable Integer estimateCents,
            boolean vatLiable,
            boolean editable,
            boolean guestLoan,
            @Nullable String billingAddress) {}
}
