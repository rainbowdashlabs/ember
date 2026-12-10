/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.repository;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import dev.chojo.ember.feature.inventory.entity.LineTarget;
import dev.chojo.ember.feature.inventory.entity.ResolvedTarget;
import dev.chojo.ember.feature.inventory.repository.ItemCustodySql;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * The raw reads behind one definition of free: the stock a station could bring along, and the two
 * claims on it that already live in the database.
 *
 * <p>The third claim, an appointment's own need, is never a row while it is merely planned and is
 * derived from the recurrence rule instead, which is why it is not here.
 */
@Singleton
public class EquipmentAvailabilityRepository {

    /**
     * Holds the station's reservations of its own gear to one writer at a time, until the running transaction ends.
     * Whoever comes second waits here and then reads what the first one wrote, so two reservations never count the
     * same free pieces. Outside a transaction the lock would end with the statement, so call it inside one, before
     * reading what is free.
     *
     * @param stationId the station whose own gear is set aside
     */
    public void lockReservations(int stationId) {
        query("SELECT pg_advisory_xact_lock(hashtext(:key));")
                .single(call().bind("key", "equipment_reservation:" + stationId))
                .map(row -> Boolean.TRUE)
                .first();
    }

    /**
     * How many pieces of one target a station could put its hands on.
     *
     * <p>The predicate is {@link ItemCustodySql#atHand(String, String)} rather than free stock: radios
     * permanently handed to a group leader are the ordinary case, and a list reporting them missing
     * because somebody at the station is holding them is worse than no list. Gear that is lost or in the post
     * is out, because it cannot be brought along. Gear lent to a partner counts, and its loan's claim takes it
     * out for the days it is gone.
     *
     * @param stationId the station asking
     * @param target    what is being asked about
     * @return the count
     */
    public int stockOf(int stationId, LineTarget target) {
        return SqlSupport.count(
                """
                SELECT count(*) AS cnt FROM inventory_item ii
                %1$s
                WHERE (ii.id = :item_id::INT OR ii.art_id = :art_id::INT OR ii.inventory_id = :inventory_id::INT)
                  AND %2$s;""",
                call().bind("item_id", target.itemId())
                        .bind("art_id", target.artId())
                        .bind("inventory_id", target.inventoryId())
                        .bind(ItemCustodySql.STATION_BIND, stationId),
                ItemCustodySql.joinInventory("ii", "iinv"),
                ItemCustodySql.atHand("ii", "iinv"));
    }

    /**
     * How many pieces a station could put its hands on, per inventory and kind, read at once: what
     * {@link #stockOf(int, LineTarget)} counts for each inventory and kind of the station.
     *
     * @param stationId the station asking
     * @return one count per inventory and kind with stock; {@code artId} is {@code null} for the pieces
     *     without a kind
     */
    public List<StockCount> stockByStation(int stationId) {
        return query(
                        """
                SELECT ii.inventory_id, ii.art_id, count(*) AS cnt FROM inventory_item ii
                %1$s
                WHERE (iinv.station_id = :%3$s OR ii.custody_station_id = :%3$s)
                  AND %2$s
                GROUP BY ii.inventory_id, ii.art_id;""",
                        ItemCustodySql.joinInventory("ii", "iinv"),
                        ItemCustodySql.atHand("ii", "iinv"),
                        ItemCustodySql.STATION_BIND)
                .single(call().bind(ItemCustodySql.STATION_BIND, stationId))
                .map(row -> new StockCount(
                        row.getInt("inventory_id"), (Integer) row.getObject("art_id"), row.getInt("cnt")))
                .all();
    }

    /**
     * How many pieces of one kind of one inventory a station has at hand.
     *
     * @param inventoryId the inventory
     * @param artId       the kind, or {@code null} for the pieces without one
     * @param count       the count
     */
    public record StockCount(int inventoryId, @Nullable Integer artId, int count) {}

    /**
     * The damaged pieces of a station's own inventories, which its stock leaves out.
     *
     * @param stationId the station
     * @return the ids of those pieces
     */
    public Set<Integer> damagedPieces(int stationId) {
        return Set.copyOf(query("""
                        SELECT ii.id FROM inventory_item ii
                        JOIN inventory i ON i.id = ii.inventory_id
                        WHERE i.station_id = :station AND ii.defect_at IS NOT NULL;""")
                .single(call().bind("station", stationId))
                .map(row -> row.getInt("id"))
                .all());
    }

    /**
     * The pieces of one target a station could put its hands on, in a stable order.
     *
     * @param stationId the station asking
     * @param target    what is being asked about
     * @return the piece IDs
     */
    public List<Integer> piecesOf(int stationId, LineTarget target) {
        return query("""
                SELECT ii.id FROM inventory_item ii
                %1$s
                WHERE (ii.id = :item_id::INT OR ii.art_id = :art_id::INT OR ii.inventory_id = :inventory_id::INT)
                  AND %2$s
                ORDER BY ii.id;""", ItemCustodySql.joinInventory("ii", "iinv"), ItemCustodySql.atHand("ii", "iinv"))
                .single(call().bind("item_id", target.itemId())
                        .bind("art_id", target.artId())
                        .bind("inventory_id", target.inventoryId())
                        .bind(ItemCustodySql.STATION_BIND, stationId))
                .map(row -> row.getInt("id"))
                .all();
    }

    /**
     * Fills in the levels above a target and reads its name.
     *
     * @param target what to resolve
     * @return the resolved target, or empty when it points at something that no longer exists
     */
    public Optional<ResolvedTarget> resolve(LineTarget target) {
        return query("""
                SELECT it.id                                     AS item_id,
                       coalesce(it.art_id, art.id)               AS art_id,
                       coalesce(it.inventory_id, art.inventory_id, inv.id) AS inventory_id,
                       coalesce(it.name, art.name, inv.name, '') AS label
                FROM (SELECT 1) one
                LEFT JOIN inventory_item it ON it.id = :item_id::INT
                LEFT JOIN inventory_art art ON art.id = coalesce(:art_id::INT, it.art_id)
                LEFT JOIN inventory inv ON inv.id = coalesce(:inventory_id::INT, it.inventory_id, art.inventory_id);""")
                .single(call().bind("item_id", target.itemId())
                        .bind("art_id", target.artId())
                        .bind("inventory_id", target.inventoryId()))
                .map(resolvedTarget())
                .first()
                .filter(resolved ->
                        resolved.itemId() != null || resolved.artId() != null || resolved.inventoryId() != null);
    }

    /**
     * What a partner station has been promised or already has, over a window.
     *
     * <p>A line with pieces set aside claims those pieces, one row each. A line still asking for a
     * count claims that count out of whatever it named, which is the honest reading before anybody has
     * picked.
     *
     * <p>One request may be left out. A request being filled must not count itself as competition for
     * the gear it is asking for, and by the time it is filled it is already approved and therefore
     * already one of these rows.
     *
     * @param stationId       the station whose gear it is
     * @param from            the first day of the window
     * @param to              the last day of the window, or {@code null} to reach forward without an end
     * @param ignoreRequestId the request not to count, or {@code null} to count every one
     * @return the loans overlapping the window
     */
    public List<LoanClaim> loanClaims(int stationId, LocalDate from, LocalDate to, @Nullable Integer ignoreRequestId) {
        return query("""
                SELECT ri.id                    AS request_item_id,
                       ri.quantity,
                       a.item_id                AS assigned_item_id,
                       ri.item_id,
                       ri.art_id,
                       ri.inventory_id,
                       held.date_from,
                       held.date_to,
                       coalesce(s.name, r.borrower_name, '') AS partner_name
                FROM lending_request_item ri
                JOIN lending_request r ON r.id = ri.request_id
                JOIN station owner ON owner.uid = r.owning_station_uid
                LEFT JOIN lending_request_item_assignment a ON a.request_item_id = ri.id
                LEFT JOIN station s ON s.uid = r.requesting_station_uid
                CROSS JOIN LATERAL (SELECT station_day(owner.timezone) AS day) owner_today
                CROSS JOIN LATERAL (SELECT CASE WHEN r.status = 'LENT'
                                                THEN least(r.requested_date_from, owner_today.day)
                                                ELSE r.requested_date_from END    AS date_from,
                                           CASE WHEN r.status = 'LENT'
                                                THEN greatest(r.requested_date_to, owner_today.day)
                                                ELSE r.requested_date_to END      AS date_to) held
                WHERE owner.id = :station_id
                  AND r.status IN ('APPROVED', 'LENT')
                  AND (:ignore_request::INT IS NULL OR r.id <> :ignore_request::INT)
                  AND (:date_to::DATE IS NULL OR held.date_from <= :date_to::DATE)
                  AND (:date_from::DATE IS NULL OR held.date_to >= :date_from::DATE)
                ORDER BY ri.id, a.item_id;""")
                .single(call().bind("station_id", stationId)
                        .bind("date_from", from)
                        .bind("date_to", to)
                        .bind("ignore_request", ignoreRequestId))
                .map(row -> new LoanClaim(
                        row.getInt("request_item_id"),
                        row.getInt("quantity"),
                        row.getObject("assigned_item_id", Integer.class),
                        row.getObject("item_id", Integer.class),
                        row.getObject("art_id", Integer.class),
                        row.getObject("inventory_id", Integer.class),
                        row.getObject("date_from", LocalDate.class),
                        row.getObject("date_to", LocalDate.class),
                        row.getString("partner_name")))
                .all();
    }

    /**
     * The periods a station has set aside on purpose, over a window.
     *
     * @param stationId the station
     * @param from      the first day of the window
     * @param to        the last day of the window, or {@code null} to reach forward without an end
     * @return the blocks overlapping the window
     */
    public List<BlockClaim> blockClaims(int stationId, LocalDate from, LocalDate to) {
        return query("""
                SELECT b.id, b.inventory_id, b.art_id, b.quantity, b.block_from, b.block_to,
                       coalesce(b.reason, '') AS reason, b.event_id, b.event_date, b.need_id,
                       coalesce((SELECT array_agg(bi.item_id ORDER BY bi.item_id)
                                 FROM inventory_block_item bi
                                 WHERE bi.block_id = b.id), '{}') AS item_ids
                FROM inventory_block b
                WHERE b.station_id = :station_id
                  AND (:date_to::DATE IS NULL OR b.block_from <= :date_to::DATE)
                  AND (:date_from::DATE IS NULL OR b.block_to >= :date_from::DATE)
                ORDER BY b.block_from, b.id;""")
                .single(call().bind("station_id", stationId)
                        .bind("date_from", from)
                        .bind("date_to", to))
                .map(row -> new BlockClaim(
                        row.getInt("id"),
                        row.getObject("inventory_id", Integer.class),
                        row.getObject("art_id", Integer.class),
                        List.of((Integer[]) row.getArray("item_ids").getArray()),
                        row.getObject("quantity", Integer.class),
                        row.getObject("block_from", LocalDate.class),
                        row.getObject("block_to", LocalDate.class),
                        row.getString("reason"),
                        row.getObject("event_id", Integer.class),
                        row.getObject("event_date", LocalDate.class),
                        row.getObject("need_id", Integer.class)))
                .all();
    }

    /**
     * What is here on loan against one line of an appointment's needs.
     *
     * <p>A borrowed piece is an ordinary row at the borrowing station, so it counts towards the need
     * like any of the station's own pieces do. That is what makes "fourteen needed, ten our own, four
     * borrowed" one answer rather than two.
     *
     * @param needId the line
     * @return how many borrowed pieces are here against it
     */
    public int borrowedAgainstNeed(int needId) {
        return SqlSupport.count("""
                SELECT count(*) AS cnt FROM inventory_item ii
                JOIN lending_request_item ri ON ri.id = ii.loan_request_item_id
                WHERE ri.need_id = :need_id AND ii.owner_kind = 'PARTNER_STATION';""", call().bind("need_id", needId));
    }

    /**
     * How many pieces have been asked of a partner against one line and have not arrived yet.
     *
     * @param needId the line
     * @return the outstanding count
     */
    public int outstandingAgainstNeed(int needId) {
        return SqlSupport.count("""
                SELECT coalesce(sum(ri.quantity), 0) AS cnt
                FROM lending_request_item ri
                JOIN lending_request r ON r.id = ri.request_id
                WHERE ri.need_id = :need_id AND r.status IN ('REQUESTED', 'APPROVED');""", call().bind("need_id", needId));
    }

    private static RowMapping<ResolvedTarget> resolvedTarget() {
        return row -> new ResolvedTarget(
                row.getObject("item_id", Integer.class),
                row.getObject("art_id", Integer.class),
                row.getObject("inventory_id", Integer.class),
                row.getString("label"));
    }

    /**
     * One line of a lending request, as the availability arithmetic reads it.
     *
     * @param assignedItemId the piece set aside, or {@code null} while the line is still a count
     */
    public record LoanClaim(
            int requestItemId,
            int quantity,
            Integer assignedItemId,
            Integer itemId,
            Integer artId,
            Integer inventoryId,
            LocalDate dateFrom,
            LocalDate dateTo,
            String partnerName) {}

    /**
     * One period a station has set aside, as the availability arithmetic reads it. A block naming
     * neither an inventory nor a piece holds everything the station has.
     *
     * @param inventoryId the inventory covered or holding the chosen pieces, or {@code null}
     * @param artId       the kind covered, or {@code null}
     * @param itemIds     the chosen pieces, empty for none
     * @param quantity    how many pieces of the inventory or kind, or {@code null} for all
     */
    public record BlockClaim(
            int id,
            @Nullable Integer inventoryId,
            @Nullable Integer artId,
            List<Integer> itemIds,
            @Nullable Integer quantity,
            LocalDate blockFrom,
            LocalDate blockTo,
            String reason,
            @Nullable Integer eventId,
            @Nullable LocalDate eventDate,
            @Nullable Integer needId) {}
}
