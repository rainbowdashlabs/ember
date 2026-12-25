/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.finance.entity.BudgetLabel;
import dev.chojo.ember.feature.finance.entity.EventBudgetChoice;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.service.FinanceEventBudgetService;
import dev.chojo.ember.feature.finance.service.FinanceInboxArrivals;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceService;
import dev.chojo.ember.feature.finance.service.FinanceInvoiceService.NamedInvoice;
import dev.chojo.ember.feature.finance.service.FinanceReimbursementService;
import dev.chojo.ember.feature.inventory.entity.Procurement;
import dev.chojo.ember.feature.inventory.repository.ProcurementRepository;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.util.sql.Transactions;
import io.javalin.http.UploadedFile;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The price of a procurement, what paid for it, and the budget it is ordered against.
 *
 * <p>A procurement names at most one incoming invoice, and one invoice may cover several procurements. Naming an
 * invoice spreads its gross amount evenly over the procurements naming it, as their prices. A price set by hand stays
 * as it is, and the others share what is left (see {@link ProcurementPrices}). An invoice handed in from the procurement waits in the finance inbox without an amount, so its
 * procurements get their share once it leaves the inbox.
 *
 * <p>Gear a member bought and was reimbursed for names that paid reimbursement instead of an invoice, never both. Its
 * amount is shared out as the prices of the procurements naming it in the same way. Linking it takes somebody who
 * handles the reimbursement or keeps the books of its whole account.
 *
 * <p>The price belongs to the procurement and is seen by everybody who sees procurements. The invoice is seen in full
 * only by those who read it in the finances; everybody else learns its state from it and nothing else. Of a
 * reimbursement, procurement readers learn whether it is paid and nothing else, never its receipt. A procurement is
 * ordered against a budget its manager owns, since what is ordered is the owners' to answer for. The budget shows by
 * name to those who read it in the budget plan, and as named to everybody else.
 */
@Singleton
public class ProcurementInvoiceService {

    private final ProcurementRepository procurements;
    private final FinanceInvoiceService invoices;
    private final ProcurementPrices prices;
    private final ModuleAvailability modules;
    private final FinanceInboxArrivals arrivals;
    private final FinanceReimbursementService reimbursements;
    private final FinanceEventBudgetService budgets;

    @Inject
    public ProcurementInvoiceService(
            ProcurementRepository procurements,
            FinanceInvoiceService invoices,
            ProcurementPrices prices,
            ModuleAvailability modules,
            FinanceInboxArrivals arrivals,
            FinanceReimbursementService reimbursements,
            FinanceEventBudgetService budgets) {
        this.procurements = procurements;
        this.reimbursements = reimbursements;
        this.budgets = budgets;
        this.arrivals = arrivals;
        this.invoices = invoices;
        this.prices = prices;
        this.modules = modules;
    }

    /**
     * Names an invoice the caller reads as the one a procurement was bought on, and shares its amount out again
     * among the procurements naming it. An invoice or reimbursement the procurement named before is shared out again
     * among those left.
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
     * Names one invoice the caller reads as the one several procurements were bought on, such as the pieces of one
     * order for storage, and shares its amount out once among every procurement naming it. Invoices and
     * reimbursements the procurements named before are shared out again among those left. All of it happens in one
     * transaction.
     *
     * @param session      the caller, who manages procurements
     * @param procurements the procurements, of the caller's station
     * @param invoiceId    the invoice, an incoming one that is open or paid and no receipt of a reimbursement
     * @throws RefusalResponse when no procurement is given or the invoice cannot be linked
     */
    public void linkAll(StationSession session, List<Procurement> procurements, int invoiceId) {
        if (procurements.isEmpty()) throw InventoryRefusal.PROCUREMENT_SELECTION_EMPTY.raise();
        var invoice = invoices.requireLinkable(session, invoiceId);
        Transactions.run(() -> nameAll(procurements, invoice.id()));
    }

    /**
     * Hands in one invoice file for several procurements: it goes into the finance inbox once, every procurement
     * names it, and whoever sorts the inbox is notified once.
     *
     * @param session      the caller, who manages procurements
     * @param procurements the procurements, of the caller's station
     * @param file         the uploaded file, or null where the request carried none
     * @param title        what to call it, or null to call it after its file
     * @throws RefusalResponse when no procurement is given or the file is refused
     */
    public void handInAll(
            StationSession session,
            List<Procurement> procurements,
            @Nullable UploadedFile file,
            @Nullable String title) {
        if (procurements.isEmpty()) throw InventoryRefusal.PROCUREMENT_SELECTION_EMPTY.raise();
        var invoice = invoices.receiveForProcurement(session, file, title);
        Transactions.run(() -> nameAll(procurements, invoice.id()));
        arrivals.arrived(session.stationId(), session.member().id());
    }

    /**
     * Lets several procurements name one invoice, then shares out every invoice and reimbursement whose procurements
     * changed, each once and in the same order as every other writer.
     */
    private void nameAll(List<Procurement> named, int invoiceId) {
        List<Integer> touchedInvoices = new ArrayList<>(List.of(invoiceId));
        List<Integer> touchedReimbursements = new ArrayList<>();
        for (Procurement procurement : named) {
            var previous = reread(procurement);
            procurements.setReimbursement(procurement.id(), null);
            procurements.setInvoice(procurement.id(), invoiceId);
            touchedInvoices.add(previous.invoiceId());
            touchedReimbursements.add(previous.reimbursementId());
        }
        shareOutInOrder(touchedInvoices.toArray(Integer[]::new));
        shareOutReimbursements(touchedReimbursements.toArray(Integer[]::new));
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
     * Names the paid reimbursement of the member who bought a procurement's gear as what paid for it, and shares its
     * amount out among the procurements naming it. An invoice or reimbursement the procurement named before is shared
     * out again among those left.
     *
     * @param session         the caller, who manages procurements and handles the reimbursement or keeps the books of
     *                        its whole account
     * @param procurement     the procurement, of the caller's station
     * @param reimbursementId the reimbursement, a paid one of the caller's station
     */
    public void linkReimbursement(StationSession session, Procurement procurement, int reimbursementId) {
        var reimbursement = reimbursements.requireGearLinkable(session, reimbursementId);
        Transactions.run(() -> nameReimbursement(procurement, reimbursement.id()));
    }

    /**
     * Lets a procurement name no reimbursement any more. Its price stays, and the other procurements of the
     * reimbursement share its amount among themselves again.
     *
     * @param procurement the procurement
     */
    public void unlinkReimbursement(Procurement procurement) {
        Transactions.run(() -> nameReimbursement(procurement, null));
    }

    /**
     * Orders a procurement against a budget the caller owns, or any budget for a finance manager, of the financial
     * year running today or a later one; or against none. Saving the budget the procurement already names keeps it
     * without these checks, so a budget chosen by somebody else, or one whose year is over, stays as it is.
     *
     * @param session     the caller, who manages procurements
     * @param procurement the procurement, of the caller's station
     * @param budgetId    the budget, or null for none
     */
    public void chooseBudget(StationSession session, Procurement procurement, @Nullable Integer budgetId) {
        if (Objects.equals(budgetId, procurement.budgetId())) return;
        Integer chosen = budgetId == null
                ? null
                : budgets.requireProcurementChoice(session, budgetId).id();
        procurements.setBudget(procurement.id(), chosen);
    }

    /**
     * The budgets the caller may order procurements against.
     *
     * @param session the caller, who manages procurements
     * @return the budgets, by name
     */
    public List<EventBudgetChoice> budgetChoices(StationSession session) {
        return budgets.procurementChoices(session);
    }

    /**
     * The paid reimbursements the caller may name as what paid for the gear of a procurement.
     *
     * @param session the caller, who manages procurements
     * @return the reimbursements, the newest first
     */
    public List<FinanceReimbursement> reimbursementChoices(StationSession session) {
        return reimbursements.gearChoices(session);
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
            var current = reread(procurement);
            shareOutInOrder(current.invoiceId());
            shareOutReimbursements(current.reimbursementId());
        });
    }

    /**
     * Lets a procurement name an invoice, or none, and shares out every invoice whose procurements changed: the one it
     * names now and the one it named before.
     */
    private void name(Procurement procurement, @Nullable Integer invoiceId) {
        var previous = reread(procurement);
        if (invoiceId != null) procurements.setReimbursement(procurement.id(), null);
        procurements.setInvoice(procurement.id(), invoiceId);
        shareOutInOrder(invoiceId, previous.invoiceId());
        if (invoiceId != null) shareOutReimbursements(previous.reimbursementId());
    }

    /**
     * Lets a procurement name a reimbursement, or none, which takes the place of any invoice it named, and shares out
     * every invoice and reimbursement whose procurements changed.
     */
    private void nameReimbursement(Procurement procurement, @Nullable Integer reimbursementId) {
        var previous = reread(procurement);
        if (reimbursementId != null) procurements.setInvoice(procurement.id(), null);
        procurements.setReimbursement(procurement.id(), reimbursementId);
        if (reimbursementId != null) shareOutInOrder(previous.invoiceId());
        shareOutReimbursements(reimbursementId, previous.reimbursementId());
    }

    /** The procurement as the running transaction sees it, rather than as it was handed in. */
    private Procurement reread(Procurement procurement) {
        return procurements.findById(procurement.id()).orElse(procurement);
    }

    /**
     * Shares out each of the given invoices once, the lowest id first. Every writer locks the invoices it shares out in
     * the same order, so two procurements moved across the same two invoices at once wait for each other instead of
     * deadlocking.
     */
    private void shareOutInOrder(@Nullable Integer... invoiceIds) {
        Stream.of(invoiceIds).filter(Objects::nonNull).distinct().sorted().forEach(prices::shareOut);
    }

    /** Shares out each of the given reimbursements once, the lowest id first, for the same reason. */
    private void shareOutReimbursements(@Nullable Integer... reimbursementIds) {
        Stream.of(reimbursementIds).filter(Objects::nonNull).distinct().sorted().forEach(prices::shareOutReimbursement);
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
     * Whether the caller's station keeps its finances, without which procurements show nothing of them.
     *
     * @param session the caller
     * @return true while the finance module runs
     */
    public boolean financesOn(StationSession session) {
        return modules.isOn(session.stationId(), StationModule.FINANCE);
    }

    /**
     * What the budgets procurements of the caller's station are ordered against are called, for the ones the caller
     * reads. While the station keeps no finances, or no procurement names a budget, none are read.
     *
     * @param session      the caller
     * @param procurements the procurements to be shown
     * @return the labels by budget id
     */
    public Map<Integer, BudgetLabel> budgetLabels(StationSession session, List<Procurement> procurements) {
        if (procurements.stream().allMatch(procurement -> procurement.budgetId() == null)) return Map.of();
        if (!modules.isOn(session.stationId(), StationModule.FINANCE)) return Map.of();
        return budgets.readableLabels(session);
    }

    /**
     * Whether each reimbursement procurements of the caller's station name is paid, all that procurement readers
     * learn of it. While the station keeps no finances, none are read.
     *
     * @param session      the caller
     * @param procurements the procurements to be shown
     * @return whether each is paid, by reimbursement id
     */
    public Map<Integer, Boolean> reimbursementsPaid(StationSession session, List<Procurement> procurements) {
        var named = procurements.stream()
                .map(Procurement::reimbursementId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (named.isEmpty() || !modules.isOn(session.stationId(), StationModule.FINANCE)) return Map.of();
        return reimbursements.paidStates(session.stationId(), named);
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
