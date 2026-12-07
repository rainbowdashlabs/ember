/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What an invoice's positions add up to: the net amount of every position, the VAT per rate, and the net, VAT and gross
 * totals. This is the one place these amounts are worked out.
 *
 * <p>A position's net amount is its quantity times its unit price, rounded half up to the cent. The VAT of a rate is
 * the sum of the net amounts at that rate times the rate, divided by a hundred and rounded half up to the cent, once
 * per rate and not per position, as an invoice states it. The gross is the net total plus the VAT of every rate; it is
 * what the invoice states as owed and what is paid and booked.
 *
 * @param lines      every position with its net amount, in the order of the invoice
 * @param vat        the VAT per rate that occurs, the lowest rate first, rates of 0 % included
 * @param netCents   the sum of the net amounts
 * @param vatCents   the sum of the VAT of every rate
 * @param grossCents the net total plus the VAT, what is owed
 */
public record FinanceInvoiceTotals(
        List<Line> lines, List<VatShare> vat, long netCents, long vatCents, long grossCents) {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public FinanceInvoiceTotals {
        lines = List.copyOf(lines);
        vat = List.copyOf(vat);
    }

    /**
     * The totals of positions.
     *
     * @param positions the positions, in the order of the invoice
     * @return what they add up to
     */
    public static FinanceInvoiceTotals of(List<FinanceInvoicePosition> positions) {
        var lines = positions.stream()
                .map(position -> new Line(position, netOf(position)))
                .toList();
        Map<Integer, Long> netByRate = new TreeMap<>();
        for (var line : lines) netByRate.merge(line.position().vatRate(), line.netCents(), Long::sum);
        var vat = netByRate.entrySet().stream()
                .map(rate -> new VatShare(rate.getKey(), rate.getValue(), vatOf(rate.getValue(), rate.getKey())))
                .toList();
        long net = lines.stream().mapToLong(Line::netCents).sum();
        long tax = vat.stream().mapToLong(VatShare::vatCents).sum();
        return new FinanceInvoiceTotals(lines, vat, net, tax, net + tax);
    }

    /**
     * The net amount of one position: its quantity times its unit price, rounded half up to the cent.
     *
     * @param position the position
     * @return the net amount in euro cents
     */
    public static long netOf(FinanceInvoicePosition position) {
        return position.quantity()
                .multiply(BigDecimal.valueOf(position.unitPriceCents()))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }

    private static long vatOf(long netCents, int rate) {
        return BigDecimal.valueOf(netCents)
                .multiply(BigDecimal.valueOf(rate))
                .divide(HUNDRED, 0, RoundingMode.HALF_UP)
                .longValueExact();
    }

    /**
     * The one VAT rate above zero the taxed positions share, in tenths of a percent as an outgoing invoice records it,
     * or null where no position is taxed or the taxed ones carry several rates.
     *
     * @return the rate in tenths of a percent, or null
     */
    public @Nullable Integer singleRatePermille() {
        var taxed = vat.stream().filter(share -> share.rate() > 0).toList();
        return taxed.size() == 1 ? taxed.getFirst().rate() * 10 : null;
    }

    /**
     * One position with its net amount.
     *
     * @param position the position
     * @param netCents its quantity times its unit price, in euro cents
     */
    public record Line(FinanceInvoicePosition position, long netCents) {}

    /**
     * The VAT of one rate.
     *
     * @param rate     the rate in percent
     * @param netCents the sum of the net amounts at that rate
     * @param vatCents the VAT on that sum, rounded half up to the cent
     */
    public record VatShare(int rate, long netCents, long vatCents) {}
}
