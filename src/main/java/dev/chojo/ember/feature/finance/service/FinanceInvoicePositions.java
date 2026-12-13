/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.FinanceInvoicePosition;
import dev.chojo.ember.feature.finance.entity.FinanceInvoiceTotals;
import dev.chojo.ember.feature.finance.entity.InvoicePositionDraft;
import dev.chojo.ember.feature.generator.entity.FinanceFacts;
import dev.chojo.ember.util.Texts;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/**
 * Checks the positions of an invoice as somebody entered them, and the total they add up to.
 *
 * <p>An invoice holds one to a hundred positions. Each has a text, a quantity above zero of at most a million with at
 * most three decimals, a unit price of zero or more and a VAT rate of 0, 7 or 19 percent; a unit is optional. The
 * positions together have to ask for more than nothing and stay within the largest amount the finances keep.
 */
public final class FinanceInvoicePositions {
    /** The most positions one invoice holds. */
    public static final int POSITION_LIMIT = 100;

    private static final int TEXT_LIMIT = 200;
    private static final int UNIT_LIMIT = 30;
    private static final int QUANTITY_SCALE = 3;
    private static final BigDecimal QUANTITY_LIMIT = BigDecimal.valueOf(1_000_000);
    private static final Set<Integer> VAT_RATES = Set.of(0, 7, 19);

    private FinanceInvoicePositions() {}

    /**
     * The positions as they are issued, each checked, with what they add up to.
     *
     * @param drafts the positions as entered, in the order of the invoice
     * @return the checked positions and their totals
     */
    public static Checked checked(@Nullable List<InvoicePositionDraft> drafts) {
        if (drafts == null || drafts.isEmpty()) throw FinanceRefusal.INVOICE_POSITIONS_MISSING.raise();
        if (drafts.size() > POSITION_LIMIT) throw FinanceRefusal.INVOICE_POSITIONS_TOO_MANY.raise();
        var positions = drafts.stream().map(FinanceInvoicePositions::position).toList();
        for (var position : positions) FinanceAmounts.requireWithinLimit(FinanceInvoiceTotals.netOf(position));
        var totals = FinanceInvoiceTotals.of(positions);
        if (totals.grossCents() <= 0) throw FinanceRefusal.INVOICE_TOTAL_NOT_POSITIVE.raise();
        FinanceAmounts.requireWithinLimit(totals.grossCents());
        return new Checked(positions, totals);
    }

    /**
     * The one position an invoice for an amount owed charges, such as dues: the text once, at the amount, without
     * VAT.
     *
     * @param text        what is charged
     * @param amountCents the amount owed
     * @return the position and its totals
     */
    public static Checked single(String text, long amountCents) {
        return checked(List.of(new InvoicePositionDraft(text, BigDecimal.ONE, null, amountCents, 0)));
    }

    private static FinanceInvoicePosition position(@Nullable InvoicePositionDraft draft) {
        if (draft == null) throw FinanceRefusal.INVOICE_POSITION_TEXT.raise();
        String text = Texts.strip(draft.text());
        if (text.isEmpty() || text.length() > TEXT_LIMIT) throw FinanceRefusal.INVOICE_POSITION_TEXT.raise();
        String unit = Texts.strippedOrNull(draft.unit());
        if (unit != null && unit.length() > UNIT_LIMIT) throw FinanceRefusal.INVOICE_POSITION_UNIT.raise();
        BigDecimal quantity = draft.quantity();
        if (quantity == null
                || quantity.signum() <= 0
                || quantity.compareTo(QUANTITY_LIMIT) > 0
                || quantity.stripTrailingZeros().scale() > QUANTITY_SCALE) {
            throw FinanceRefusal.INVOICE_POSITION_QUANTITY.raise();
        }
        long price = draft.unitPriceCents();
        if (price < 0 || !FinanceAmounts.withinLimit(price)) throw FinanceRefusal.INVOICE_POSITION_PRICE.raise();
        if (!VAT_RATES.contains(draft.vatRate())) throw FinanceRefusal.INVOICE_POSITION_VAT_RATE.raise();
        return new FinanceInvoicePosition(text, quantity.stripTrailingZeros(), unit, price, draft.vatRate());
    }

    /**
     * Positions as they are issued.
     *
     * @param positions the checked positions, in the order of the invoice
     * @param totals    what they add up to
     */
    public record Checked(List<FinanceInvoicePosition> positions, FinanceInvoiceTotals totals) {
        /** @return the positions and what they add up to, as a template prints them */
        public FinanceFacts.Invoice facts() {
            return new FinanceFacts.Invoice(
                    totals.lines().stream()
                            .map(line -> new FinanceFacts.Position(
                                    line.position().text(),
                                    line.position().quantity(),
                                    line.position().unit(),
                                    line.position().unitPriceCents(),
                                    line.position().vatRate(),
                                    line.netCents()))
                            .toList(),
                    totals.vat().stream()
                            .map(share -> new FinanceFacts.Vat(share.rate(), share.netCents(), share.vatCents()))
                            .toList(),
                    totals.netCents(),
                    totals.vatCents(),
                    totals.grossCents());
        }
    }
}
