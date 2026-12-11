/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * Represents an equipment procurement request for a member.
 *
 * @param id          the unique procurement identifier
 * @param stationId   the station this procurement belongs to
 * @param inventoryId the inventory the procurement is for
 * @param memberId    the member the equipment is being procured for, or {@code null} for an order a
 *                    cluster places for its own store
 * @param sizeId      the requested size, or {@code null} if not applicable
 * @param notes       additional notes for the procurement
 * @param requestedAt when the procurement was requested
 * @param fulfilledAt when the procurement was fulfilled, or {@code null} if still open
 * @param movementId  the swap waiting for this order to bring its replacement, or {@code null} for an
 *                    order of its own
 * @param ownerKind   whose piece the order brings, stored for a mixed inventory only; {@code null} where
 *                    the inventory's type settles it, or for an order placed before the choice existed
 * @param orderedAt      when it was ordered, or {@code null} while it is only planned
 * @param orderedBy      the member who marked it ordered, or {@code null}
 * @param replacesItemId the lost or damaged piece it replaces, or {@code null} for an order of its own
 * @param invoiceId      the incoming invoice it was bought on, or {@code null} while none is named
 * @param priceCents     what it cost in euro cents, or {@code null} while no price is known
 * @param priceSet       whether the price was set by hand, which sharing out the invoice's amount leaves as it is
 * @param budgetId       the budget it is ordered against, or {@code null} for none
 * @param reimbursementId the paid reimbursement of the member who bought it, or {@code null} for none; never set
 *                       together with an invoice
 */
public record Procurement(
        int id,
        int stationId,
        int inventoryId,
        Integer memberId,
        Integer sizeId,
        String notes,
        Instant requestedAt,
        Instant fulfilledAt,
        Integer movementId,
        @Nullable ItemOwner ownerKind,
        @Nullable Instant orderedAt,
        @Nullable Integer orderedBy,
        @Nullable Integer replacesItemId,
        @Nullable Integer invoiceId,
        @Nullable Long priceCents,
        boolean priceSet,
        @Nullable Integer budgetId,
        @Nullable Integer reimbursementId) {
    /**
     * Creates a row mapping for database result set conversion.
     */
    public static RowMapping<Procurement> map() {
        return row -> new Procurement(
                row.getInt("id"),
                row.getInt("station_id"),
                row.getInt("inventory_id"),
                row.getObject("member_id", Integer.class),
                row.getObject("size_id", Integer.class),
                row.getString("notes"),
                row.get("requested_at", INSTANT_TIMESTAMP),
                row.get("fulfilled_at", INSTANT_TIMESTAMP),
                row.getObject("movement_id", Integer.class),
                ownerOf(row.getString("owner_kind")),
                row.get("ordered_at", INSTANT_TIMESTAMP),
                row.getObject("ordered_by", Integer.class),
                row.getObject("replaces_item_id", Integer.class),
                row.getObject("invoice_id", Integer.class),
                row.getObject("price_cents", Long.class),
                row.getBoolean("price_set"),
                row.getObject("finance_budget_id", Integer.class),
                row.getObject("reimbursement_id", Integer.class));
    }

    /** How far it has come while open: planned until somebody marks it ordered. */
    public ProcurementStage stage() {
        return orderedAt == null ? ProcurementStage.PLANNED : ProcurementStage.ORDERED;
    }

    private static @Nullable ItemOwner ownerOf(@Nullable String stored) {
        return stored == null ? null : ItemOwner.valueOf(stored);
    }
}
