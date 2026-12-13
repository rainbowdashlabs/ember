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
import dev.chojo.ember.feature.lending.entity.PriceCover;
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
     * Adds the part of a loan's deposit the station kept at the return as a charge, so the loan's invoice states it,
     * while the loan is not invoiced yet; on a loan invoiced already the charges stay as the invoice states them.
     *
     * @param stationId the station lending the gear
     * @param loan      the loan, one of the station's to a member or a guest
     * @param cents     what was kept, above nothing
     * @param reason    why it was kept
     * @return whether the charge was added, which it is not on a loan invoiced already
     */
    public boolean addKeptDeposit(int stationId, LendingRequest loan, int cents, String reason) {
        var station = stations.findById(stationId).orElse(null);
        String text = LOCALIZER
                .get("lending", StationFormat.languageOf(station), "charge")
                .getOrDefault("keptDeposit", "{reason}")
                .replace("{reason}", Texts.strip(reason));
        var kept = fitted(new LoanCharge(text, BigDecimal.ONE, null, cents, 0));
        return Transactions.call(() -> {
            loans.lockRequest(loan.id());
            if (invoices.get().invoiced(stationId, loan.id())) return false;
            var current = new ArrayList<>(charges.find(loan.id()));
            if (current.size() >= FinanceInvoicePositions.POSITION_LIMIT) return false;
            current.add(kept);
            charges.replace(loan.id(), current);
            return true;
        });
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
     * them. Each line is charged by the cheapest cover of the loan's days ({@link LendingTermsService#cheapest}), one
     * charge per unit it uses: so many weeks, weekends and days, or the flat price once for each piece. Lines without a
     * price or at nothing are left out, and no more charges than an invoice holds.
     *
     * @param loan  the loan, just approved
     * @param lines its lines with their names and prices
     */
    public void seed(LendingRequest loan, List<PricedLine> lines) {
        if (loan.borrowerKind() == BorrowerKind.STATION) return;
        LocalDate from = loan.requestedDateFrom();
        LocalDate to = loan.requestedDateTo();
        var covered = new ArrayList<LineCover>();
        for (var line : lines) {
            LinePrice price = line.price();
            if (price == null || Texts.strip(line.name()).isEmpty() || line.quantity() < 1) continue;
            LendingTermsService.cheapest(price, from, to)
                    .filter(cover -> cover.cents() > 0)
                    .ifPresent(cover -> covered.add(new LineCover(line, cover)));
        }
        if (covered.isEmpty()) return;
        int stationId = borrowerLoans.stationOf(loan);
        var station = stations.findById(stationId).orElse(null);
        var texts = LOCALIZER.get("lending", StationFormat.languageOf(station), "charge");
        int vatRate = vatLiable(stationId) ? STANDARD_VAT : 0;
        var seeded = new ArrayList<LoanCharge>();
        for (var entry : covered) {
            var line = entry.line();
            var cover = entry.cover();
            String name = Texts.strip(line.name());
            for (var part : cover.parts()) {
                if (seeded.size() == FinanceInvoicePositions.POSITION_LIMIT || part.cents() == 0) continue;
                var charge = part.unit() == PriceUnit.PER_RENTAL
                        ? new LoanCharge(
                                name,
                                BigDecimal.valueOf(line.quantity()),
                                texts.get("PER_RENTAL"),
                                part.cents(),
                                vatRate)
                        : new LoanCharge(
                                timesText(texts, line.quantity(), name),
                                BigDecimal.valueOf(part.count()),
                                texts.get(part.unit().name()),
                                (long) part.cents() * line.quantity(),
                                vatRate);
                seeded.add(fitted(charge));
            }
        }
        charges.seed(loan.id(), seeded);
    }

    /** A line of a loan with the cheapest cover of its days. */
    private record LineCover(PricedLine line, PriceCover cover) {}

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
