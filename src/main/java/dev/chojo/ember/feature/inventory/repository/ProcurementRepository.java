/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.repository;

import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.entity.Procurement;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * Repository for managing equipment procurement requests.
 */
@Singleton
public class ProcurementRepository {
    private static final String EQUIPMENT_PROCUREMENT_COLUMNS =
            "id, station_id, inventory_id, member_id, size_id, notes, requested_at, fulfilled_at, movement_id, owner_kind, ordered_at, "
                    + "ordered_by, replaces_item_id, invoice_id, price_cents, price_set, finance_budget_id, reimbursement_id";

    /**
     * Creates a new procurement request, linked to the swap whose replacement it brings where there is one.
     *
     * @param stationId   the station ID
     * @param inventoryId the inventory the equipment is from
     * @param memberId    the member the equipment is being procured for, or {@code null}
     * @param sizeId      the requested size, or {@code null} if not applicable
     * @param notes       additional notes
     * @param movementId  the swap waiting for this order, or {@code null} for an order of its own
     * @param ownerKind   whose piece the order brings, for a mixed inventory; {@code null} otherwise
     * @param replacesItemId the lost or damaged piece the order replaces, or {@code null}
     * @return the created procurement
     */
    public Procurement create(
            int stationId,
            int inventoryId,
            @Nullable Integer memberId,
            @Nullable Integer sizeId,
            @Nullable String notes,
            @Nullable Integer movementId,
            @Nullable ItemOwner ownerKind,
            @Nullable Integer replacesItemId) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO equipment_procurement(station_id, inventory_id, member_id, size_id, notes, movement_id,
                                                  owner_kind, replaces_item_id)
                VALUES(:station_id, :inventory_id, :member_id, :size_id, :notes, :movement_id, :owner_kind,
                       :replaces_item_id)
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("inventory_id", inventoryId)
                        .bind("member_id", memberId)
                        .bind("size_id", sizeId)
                        .bind("notes", notes != null ? notes : "")
                        .bind("movement_id", movementId)
                        .bind("owner_kind", ownerKind == null ? null : ownerKind.name())
                        .bind("replaces_item_id", replacesItemId),
                Procurement.map(),
                EQUIPMENT_PROCUREMENT_COLUMNS);
    }

    /**
     * Finds a procurement request by its ID.
     *
     * @param id the procurement ID
     * @return the procurement, or empty if not found
     */
    public Optional<Procurement> findById(int id) {
        return SqlSupport.findById("equipment_procurement", EQUIPMENT_PROCUREMENT_COLUMNS, id, Procurement.map());
    }

    /**
     * Finds all procurement requests for a station, ordered by most recent first.
     *
     * @param stationId the station ID
     * @return list of procurements
     */
    public List<Procurement> findByStation(int stationId) {
        return query("""
                SELECT %s FROM equipment_procurement WHERE station_id = :station_id ORDER BY requested_at DESC;""", EQUIPMENT_PROCUREMENT_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(Procurement.map())
                .all();
    }

    /**
     * Finds open (unfulfilled) procurement requests for a station, ordered by oldest first.
     *
     * @param stationId the station ID
     * @return list of open procurements
     */
    public List<Procurement> findOpen(int stationId) {
        return query("""
                SELECT %s FROM equipment_procurement WHERE station_id = :station_id AND fulfilled_at IS NULL ORDER BY requested_at ASC;""", EQUIPMENT_PROCUREMENT_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(Procurement.map())
                .all();
    }

    /**
     * The open order a swap waits for, if it waits for one.
     *
     * @param movementId the swap
     * @return the order that is to bring its replacement, or empty
     */
    public Optional<Procurement> findOpenByMovement(int movementId) {
        return query("""
                SELECT %s FROM equipment_procurement WHERE movement_id = :movement_id AND fulfilled_at IS NULL;""", EQUIPMENT_PROCUREMENT_COLUMNS)
                .single(call().bind("movement_id", movementId))
                .map(Procurement.map())
                .first();
    }

    /**
     * The open order that replaces a piece, if one does.
     *
     * @param itemId the lost or damaged piece
     * @return the order that is to replace it, or empty
     */
    public Optional<Procurement> findOpenReplacing(int itemId) {
        return query("""
                SELECT %s FROM equipment_procurement WHERE replaces_item_id = :item_id AND fulfilled_at IS NULL;""", EQUIPMENT_PROCUREMENT_COLUMNS)
                .single(call().bind("item_id", itemId))
                .map(Procurement.map())
                .first();
    }

    /**
     * Marks an open order as ordered, or back as only planned.
     *
     * @param id        the order
     * @param orderedBy the member marking it ordered, or {@code null} to put it back to planned
     * @return {@code true} when an open order changed
     */
    public boolean setOrdered(int id, @Nullable Integer orderedBy) {
        return query("""
                UPDATE equipment_procurement
                SET ordered_at = CASE WHEN :ordered THEN coalesce(ordered_at, :now) END,
                    ordered_by = CASE WHEN :ordered THEN coalesce(ordered_by, :ordered_by) END
                WHERE id = :id AND fulfilled_at IS NULL;""")
                .single(call().bind("id", id)
                        .bind("ordered", orderedBy != null)
                        .bind("now", Instant.now(), INSTANT_TIMESTAMP)
                        .bind("ordered_by", orderedBy))
                .update()
                .changed();
    }

    /**
     * Marks a procurement request as fulfilled by setting the fulfilled timestamp. An order already
     * fulfilled keeps the time it was fulfilled at.
     *
     * @param id the procurement ID
     * @return {@code true} if the procurement was open and is now fulfilled
     */
    public boolean fulfill(int id) {
        return query(
                        "UPDATE equipment_procurement SET fulfilled_at = :fulfilled_at WHERE id = :id AND fulfilled_at IS NULL;")
                .single(call().bind("id", id).bind("fulfilled_at", Instant.now(), INSTANT_TIMESTAMP))
                .update()
                .changed();
    }

    /**
     * Names the invoice a procurement was bought on, or clears it.
     *
     * @param id        the procurement
     * @param invoiceId the invoice, or {@code null} to name none
     * @return {@code true} when the procurement changed
     */
    public boolean setInvoice(int id, @Nullable Integer invoiceId) {
        return query("UPDATE equipment_procurement SET invoice_id = :invoice_id WHERE id = :id;")
                .single(call().bind("id", id).bind("invoice_id", invoiceId))
                .update()
                .changed();
    }

    /**
     * Names the paid reimbursement of the member who bought a procurement, or clears it.
     *
     * @param id              the procurement
     * @param reimbursementId the reimbursement, or {@code null} to name none
     * @return {@code true} when the procurement changed
     */
    public boolean setReimbursement(int id, @Nullable Integer reimbursementId) {
        return query("UPDATE equipment_procurement SET reimbursement_id = :reimbursement_id WHERE id = :id;")
                .single(call().bind("id", id).bind("reimbursement_id", reimbursementId))
                .update()
                .changed();
    }

    /**
     * Names the budget a procurement is ordered against, or clears it.
     *
     * @param id       the procurement
     * @param budgetId the budget, or {@code null} to name none
     * @return {@code true} when the procurement changed
     */
    public boolean setBudget(int id, @Nullable Integer budgetId) {
        return query("UPDATE equipment_procurement SET finance_budget_id = :budget_id WHERE id = :id;")
                .single(call().bind("id", id).bind("budget_id", budgetId))
                .update()
                .changed();
    }

    /**
     * Locks a reimbursement for sharing its amount out and reads that amount, so two procurements linked to it at the
     * same time share it one after the other. The amount is its receipt's while the receipt is kept.
     *
     * @param reimbursementId the reimbursement
     * @return its amount in euro cents, empty for a reimbursement that is gone
     */
    public Optional<Long> lockReimbursedAmount(int reimbursementId) {
        return query("""
                SELECT COALESCE(c.amount_cents, r.amount_cents) AS amount_cents
                FROM finance_reimbursement r LEFT JOIN finance_claim c ON c.invoice_id = r.invoice_id
                WHERE r.id = :id
                FOR UPDATE OF r;""")
                .single(call().bind("id", reimbursementId))
                .map(row -> row.getLong("amount_cents"))
                .first();
    }

    /**
     * The procurements that name a reimbursement.
     *
     * @param reimbursementId the reimbursement
     * @return the procurements, the oldest first
     */
    public List<Procurement> findByReimbursement(int reimbursementId) {
        return query("""
                SELECT %s FROM equipment_procurement WHERE reimbursement_id = :reimbursement_id ORDER BY id;""", EQUIPMENT_PROCUREMENT_COLUMNS)
                .single(call().bind("reimbursement_id", reimbursementId))
                .map(Procurement.map())
                .all();
    }

    /**
     * Locks an invoice for sharing its amount out and reads that amount, so two procurements linked to it at the same
     * time share it one after the other. Only an incoming invoice with a known amount is shared out.
     *
     * @param invoiceId the invoice
     * @return its gross amount in euro cents, empty for an invoice that is gone, outgoing or without an amount
     */
    public Optional<Long> lockAmountToShare(int invoiceId) {
        return query("""
                SELECT c.amount_cents
                FROM finance_invoice i JOIN finance_claim c ON c.invoice_id = i.id
                WHERE i.id = :id AND i.direction = 'INCOMING' AND c.amount_cents IS NOT NULL
                FOR UPDATE OF i;""")
                .single(call().bind("id", invoiceId))
                .map(row -> row.getLong("amount_cents"))
                .first();
    }

    /**
     * Sets a procurement's share of its invoice or reimbursement, leaving it a price not set by hand.
     *
     * @param id         the procurement
     * @param priceCents the share in euro cents
     * @return {@code true} when the procurement changed
     */
    public boolean setShare(int id, long priceCents) {
        return query("UPDATE equipment_procurement SET price_cents = :price_cents, price_set = FALSE WHERE id = :id;")
                .single(call().bind("id", id).bind("price_cents", priceCents))
                .update()
                .changed();
    }

    /**
     * Sets what a procurement cost by hand. A price set by hand is kept when the amount of its invoice or reimbursement
     * is shared out again;
     * clearing it hands the procurement back to the sharing.
     *
     * @param id         the procurement
     * @param priceCents the price in euro cents, or {@code null} when it is not known
     * @return {@code true} when the procurement changed
     */
    public boolean setPrice(int id, @Nullable Long priceCents) {
        return query("""
                UPDATE equipment_procurement SET price_cents = :price_cents, price_set = :price_set WHERE id = :id;""")
                .single(call().bind("id", id).bind("price_cents", priceCents).bind("price_set", priceCents != null))
                .update()
                .changed();
    }

    /**
     * The procurements that name an invoice.
     *
     * @param invoiceId the invoice
     * @return the procurements, the oldest first
     */
    public List<Procurement> findByInvoice(int invoiceId) {
        return query("""
                SELECT %s FROM equipment_procurement WHERE invoice_id = :invoice_id ORDER BY id;""", EQUIPMENT_PROCUREMENT_COLUMNS)
                .single(call().bind("invoice_id", invoiceId))
                .map(Procurement.map())
                .all();
    }

    /**
     * How many procurements of a station name each invoice they name.
     *
     * @param stationId the station
     * @return the number of procurements per invoice
     */
    public Map<Integer, Integer> sharesOfInvoices(int stationId) {
        Map<Integer, Integer> shares = new HashMap<>();
        query("""
                SELECT invoice_id, count(*) AS procurements FROM equipment_procurement
                WHERE station_id = :station_id AND invoice_id IS NOT NULL GROUP BY invoice_id;""")
                .single(call().bind("station_id", stationId))
                .map(row -> Map.entry(row.getInt("invoice_id"), row.getInt("procurements")))
                .all()
                .forEach(entry -> shares.put(entry.getKey(), entry.getValue()));
        return shares;
    }

    /**
     * Deletes a procurement request by its ID.
     *
     * @param id the procurement ID
     * @return {@code true} if the procurement was deleted
     */
    public boolean delete(int id) {
        return SqlSupport.deleteById("equipment_procurement", id);
    }
}
