/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.service.FinanceInboxArrivals;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceService;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceService.NamedInvoice;
import dev.chojo.ember.feature.inventory.entity.Procurement;
import dev.chojo.ember.feature.inventory.repository.ProcurementRepository;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.util.sql.Transactions;
import io.javalin.http.UploadedFile;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * The price of a procurement and the invoice it was bought on.
 *
 * <p>A procurement names at most one incoming invoice, and one invoice may cover several procurements. Naming an
 * invoice spreads its gross amount evenly over the procurements naming it, as their prices. A price set by hand stays
 * as it is, and the others share what is left (see {@link ProcurementPrices}). An invoice handed in from the procurement waits in the finance inbox without an amount, so its
 * procurements get their share once it leaves the inbox.
 *
 * <p>The price belongs to the procurement and is seen by everybody who sees procurements. The invoice is seen in full
 * only by those who read it in the finances; everybody else learns its state from it and nothing else.
 */
@Singleton
public class ProcurementInvoiceService {

    private final ProcurementRepository procurements;
    private final FinanceInvoiceService invoices;
    private final ProcurementPrices prices;
    private final ModuleAvailability modules;
    private final FinanceInboxArrivals arrivals;

    @Inject
    public ProcurementInvoiceService(
            ProcurementRepository procurements,
            FinanceInvoiceService invoices,
            ProcurementPrices prices,
            ModuleAvailability modules,
            FinanceInboxArrivals arrivals) {
        this.procurements = procurements;
        this.arrivals = arrivals;
        this.invoices = invoices;
        this.prices = prices;
        this.modules = modules;
    }

    /**
     * Names an invoice the caller reads as the one a procurement was bought on, and shares its amount out again
     * among the procurements naming it. An invoice the procurement named before is shared out again among those left.
     *
     * @param session     the caller, who manages procurements
     * @param procurement the procurement, of the caller's station
     * @param invoiceId   the invoice, an incoming one that is open or paid and no receipt of a reimbursement
     */
    public void link(StationSession session, Procurement procurement, int invoiceId) {
        var invoice = invoices.requireLinkable(session, invoiceId);
        Transactions.run(() -> name(procurement, invoice.id()));
    }

    /**
     * Hands in the file of a procurement's invoice: it goes into the finance inbox as an incoming invoice, the
     * procurement names it, and whoever sorts the inbox is notified. An invoice the procurement named before is shared
     * out again among those left.
     *
     * @param session     the caller, who manages procurements
     * @param procurement the procurement, of the caller's station
     * @param file        the uploaded file, or null where the request carried none
     * @param title       what to call it, or null to call it after its file
     */
    public void handIn(
            StationSession session, Procurement procurement, @Nullable UploadedFile file, @Nullable String title) {
        var invoice = invoices.receiveForProcurement(session, file, title);
        Transactions.run(() -> name(procurement, invoice.id()));
        arrivals.arrived(session.stationId(), session.member().id());
    }

    /**
     * Lets a procurement name no invoice any more. Its price stays, and the other procurements of the invoice share
     * its amount among themselves again.
     *
     * @param procurement the procurement
     */
    public void unlink(Procurement procurement) {
        Transactions.run(() -> name(procurement, null));
    }

    /**
     * Sets what a procurement cost by hand. The other procurements of its invoice share what is left of the invoice's
     * amount from then on; clearing the price gives the procurement its share again.
     *
     * @param procurement the procurement
     * @param priceCents  the price in euro cents, or null when it is not known
     */
    public void setPrice(Procurement procurement, @Nullable Long priceCents) {
        if (priceCents != null && (priceCents < 0 || priceCents > FinanceAmounts.LIMIT_CENTS)) {
            throw InventoryRefusal.PROCUREMENT_PRICE_INVALID.raise();
        }
        Transactions.run(() -> {
            procurements.setPrice(procurement.id(), priceCents);
            shareOutInOrder(currentInvoiceOf(procurement));
        });
    }

    /**
     * Lets a procurement name an invoice, or none, and shares out every invoice whose procurements changed: the one it
     * names now and the one it named before.
     */
    private void name(Procurement procurement, @Nullable Integer invoiceId) {
        var previous = currentInvoiceOf(procurement);
        procurements.setInvoice(procurement.id(), invoiceId);
        shareOutInOrder(invoiceId, previous);
    }

    /** The invoice a procurement names as the running transaction sees it, rather than as it was handed in. */
    private @Nullable Integer currentInvoiceOf(Procurement procurement) {
        return procurements
                .findById(procurement.id())
                .map(Procurement::invoiceId)
                .orElse(null);
    }

    /**
     * Shares out each of the given invoices once, the lowest id first. Every writer locks the invoices it shares out in
     * the same order, so two procurements moved across the same two invoices at once wait for each other instead of
     * deadlocking.
     */
    private void shareOutInOrder(@Nullable Integer... invoiceIds) {
        Stream.of(invoiceIds).filter(Objects::nonNull).distinct().sorted().forEach(prices::shareOut);
    }

    /**
     * The invoices the procurements of the caller's station name, as the caller may see them, with how many
     * procurements name each. While the station keeps no finances, none are shown.
     *
     * @param session the caller
     * @return the invoices by id
     */
    public Map<Integer, LinkedInvoice> linkedInvoices(StationSession session) {
        if (!modules.isOn(session.stationId(), StationModule.FINANCE)) return Map.of();
        var shares = procurements.sharesOfInvoices(session.stationId());
        if (shares.isEmpty()) return Map.of();
        var linked = new HashMap<Integer, LinkedInvoice>();
        invoices.namedByProcurements(session)
                .forEach((id, named) -> linked.put(id, new LinkedInvoice(named, shares.getOrDefault(id, 0))));
        return linked;
    }

    /**
     * The procurements of a station naming an invoice.
     *
     * @param stationId the station
     * @param invoiceId the invoice, already known to be read by the caller
     * @return the procurements, the oldest first
     */
    public List<Procurement> onInvoice(int stationId, int invoiceId) {
        return procurements.findByInvoice(invoiceId).stream()
                .filter(procurement -> procurement.stationId() == stationId)
                .toList();
    }

    /**
     * An invoice procurements name.
     *
     * @param named        the invoice, with whether the caller reads it
     * @param procurements how many procurements of the station name it
     */
    public record LinkedInvoice(NamedInvoice named, int procurements) {}
}
