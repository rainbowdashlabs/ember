/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.feature.inventory.entity.Procurement;
import dev.chojo.ember.feature.inventory.repository.ProcurementRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.Objects;

/**
 * Shares the amount of an invoice or of a reimbursement out as the prices of the procurements naming it.
 *
 * <p>A price set by hand stays as it is. The procurements without one share what is left of the amount once the
 * prices set by hand are taken off, never less than nothing: evenly, the cents left over going one each to the
 * oldest, so their prices add up to that rest exactly. Only an incoming invoice with a known amount is shared out.
 *
 * <p>The row of the invoice or reimbursement is locked while it is shared out, so two writers sharing the same one at
 * once, such as two procurements linked to it at the same moment, take turns and the second one sees the first one's
 * link.
 *
 * <p>It reaches the procurements only, so the handlers that price them once an invoice changes stay clear of the
 * services the event bus is built for.
 */
@Singleton
public class ProcurementPrices {
    private final ProcurementRepository procurements;

    @Inject
    public ProcurementPrices(ProcurementRepository procurements) {
        this.procurements = procurements;
    }

    /**
     * Spreads an invoice's amount over the procurements naming it whose price was not set by hand. Called inside the
     * transaction that changed what is shared, it joins that transaction and holds the lock until it ends.
     *
     * @param invoiceId the invoice
     */
    public void shareOut(int invoiceId) {
        Transactions.run(() -> procurements
                .lockAmountToShare(invoiceId)
                .ifPresent(amount -> share(procurements.findByInvoice(invoiceId), amount)));
    }

    /**
     * Spreads a reimbursement's amount over the procurements naming it whose price was not set by hand, joining the
     * running transaction like {@link #shareOut(int)}.
     *
     * @param reimbursementId the reimbursement
     */
    public void shareOutReimbursement(int reimbursementId) {
        Transactions.run(() -> procurements
                .lockReimbursedAmount(reimbursementId)
                .ifPresent(amount -> share(procurements.findByReimbursement(reimbursementId), amount)));
    }

    private void share(List<Procurement> named, long amountCents) {
        long setByHand = named.stream()
                .filter(Procurement::priceSet)
                .mapToLong(procurement -> Objects.requireNonNullElse(procurement.priceCents(), 0L))
                .sum();
        var sharing =
                named.stream().filter(procurement -> !procurement.priceSet()).toList();
        if (sharing.isEmpty()) return;
        long rest = Math.max(0, amountCents - setByHand);
        long share = rest / sharing.size();
        long leftOver = rest % sharing.size();
        for (int index = 0; index < sharing.size(); index++) {
            procurements.setShare(sharing.get(index).id(), share + (index < leftOver ? 1 : 0));
        }
    }
}
