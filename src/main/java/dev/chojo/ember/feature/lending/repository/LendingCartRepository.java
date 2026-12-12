/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.api.call.Call;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.feature.federation.entity.LendingCart;
import dev.chojo.ember.feature.federation.entity.LendingCartLine;
import dev.chojo.ember.feature.lending.entity.CartOwner;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.count;

/**
 * The lists of gear to borrow and their lines: the one a station keeps for its partners and the one each member
 * keeps for their own station. A list's row is written the first time anything is put in it and goes, with its
 * lines, once it is sent in full.
 *
 * <p>Every query names the list by its owner, so one owner's call never reaches another's list or lines.
 */
@Singleton
public class LendingCartRepository {
    private static final String CART_COLUMNS = "station_id, date_from, date_to, occasion, note";
    private static final String LINE_COLUMNS = """
            line.id, line.lending_station_uid, line.inventory_id, line.art_id, line.item_id, line.quantity,
            line.inventory_name, line.line_name, line.picture_key, line.set_id""";
    /** Picks the list of an owner, bound with {@code :station_id} and {@code :member_id}. */
    private static final String OWNED = "station_id = :station_id AND member_id IS NOT DISTINCT FROM :member_id";
    /** Picks the list of an owner from the lines, the list read as {@code cart}. */
    private static final String OWNED_LINE = """
            line.cart_id = cart.id AND cart.station_id = :station_id
            AND cart.member_id IS NOT DISTINCT FROM :member_id""";

    private static Call owner(CartOwner owner) {
        return call().bind("station_id", owner.stationId()).bind("member_id", owner.memberId());
    }

    public Optional<LendingCart> find(CartOwner owner) {
        return query("SELECT %s FROM lending_cart WHERE %s;", CART_COLUMNS, OWNED)
                .single(owner(owner))
                .map(LendingCart.map())
                .first();
    }

    /** The id of an owner's list, writing the list where it had none. */
    private int ensure(CartOwner owner) {
        String conflict = owner.ofMember()
                ? "(station_id, member_id) WHERE member_id IS NOT NULL"
                : "(station_id) WHERE member_id IS NULL";
        return query("""
                INSERT INTO lending_cart(station_id, member_id) VALUES (:station_id, :member_id)
                ON CONFLICT %s DO UPDATE SET updated_at = now()
                RETURNING id;""", conflict)
                .single(owner(owner))
                .map(row -> row.getInt("id"))
                .first()
                .orElseThrow();
    }

    /** Sets what the list asks every lending station, writing the list where it had none. */
    public void setDetails(
            CartOwner owner, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo, String occasion, String note) {
        int cartId = ensure(owner);
        query("""
                UPDATE lending_cart
                SET date_from  = :date_from,
                    date_to    = :date_to,
                    occasion   = :occasion,
                    note       = :note,
                    updated_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", cartId)
                        .bind("date_from", dateFrom)
                        .bind("date_to", dateTo)
                        .bind("occasion", occasion)
                        .bind("note", note))
                .update();
    }

    public List<LendingCartLine> lines(CartOwner owner) {
        return query("""
                SELECT %s
                FROM lending_cart_line line, lending_cart cart
                WHERE %s
                ORDER BY line.added_at, line.id;""", LINE_COLUMNS, OWNED_LINE)
                .single(owner(owner))
                .map(LendingCartLine.map())
                .all();
    }

    /**
     * Puts something in the list. Where the list already holds the same count, the quantities add up
     * to at most 999, the most a line asks for; a piece already in it stays one piece. The names and the photo follow
     * what was shown last.
     */
    public void addLine(
            CartOwner owner,
            UUID lendingStationUid,
            int inventoryId,
            @Nullable Integer artId,
            @Nullable Integer itemId,
            @Nullable Integer setId,
            int quantity,
            String inventoryName,
            String lineName,
            @Nullable String pictureKey) {
        int cartId = ensure(owner);
        query("""
                INSERT INTO lending_cart_line(cart_id, lending_station_uid, inventory_id, art_id, item_id, set_id,
                                              quantity, inventory_name, line_name, picture_key)
                VALUES (:cart_id, :lending_station_uid::uuid, :inventory_id, :art_id, :item_id, :set_id, :quantity,
                        :inventory_name, :line_name, :picture_key)
                ON CONFLICT ON CONSTRAINT lending_cart_line_unique DO UPDATE
                    SET quantity       = CASE
                                             WHEN lending_cart_line.item_id IS NULL
                                                 THEN least(lending_cart_line.quantity + excluded.quantity, 999)
                                             ELSE 1 END,
                        inventory_name = excluded.inventory_name,
                        line_name      = excluded.line_name,
                        picture_key    = excluded.picture_key;""")
                .single(call().bind("cart_id", cartId)
                        .bind("lending_station_uid", lendingStationUid, StandardValueConverter.UUID_STRING)
                        .bind("inventory_id", inventoryId)
                        .bind("art_id", artId)
                        .bind("item_id", itemId)
                        .bind("set_id", setId)
                        .bind("quantity", quantity)
                        .bind("inventory_name", inventoryName)
                        .bind("line_name", lineName)
                        .bind("picture_key", pictureKey))
                .insert();
    }

    /** Sets how many of a counted line are wanted; a piece line is never changed. */
    public boolean setQuantity(CartOwner owner, int lineId, int quantity) {
        boolean changed = query("""
                UPDATE lending_cart_line line SET quantity = :quantity
                FROM lending_cart cart
                WHERE line.id = :id AND line.item_id IS NULL AND %s;""", OWNED_LINE)
                .single(owner(owner).bind("id", lineId).bind("quantity", quantity))
                .update()
                .changed();
        if (changed) touch(owner);
        return changed;
    }

    public boolean removeLine(CartOwner owner, int lineId) {
        boolean changed = query("""
                DELETE FROM lending_cart_line line
                USING lending_cart cart
                WHERE line.id = :id AND %s;""", OWNED_LINE)
                .single(owner(owner).bind("id", lineId))
                .delete()
                .changed();
        if (changed) touch(owner);
        return changed;
    }

    /** Takes lines out of the list once they were sent, leaving any put in since. */
    public void removeLines(CartOwner owner, List<Integer> lineIds) {
        if (lineIds.isEmpty()) return;
        query("""
                DELETE FROM lending_cart_line line
                USING lending_cart cart
                WHERE line.id = ANY(:ids::INT[]) AND %s;""", OWNED_LINE)
                .single(owner(owner).bind("ids", lineIds, PostgreSqlTypes.INTEGER))
                .delete();
        touch(owner);
    }

    /** Throws the list away with its days and its note, where it holds no line any more. */
    public void clearIfEmpty(CartOwner owner) {
        query("""
                DELETE FROM lending_cart cart
                WHERE %s
                  AND NOT EXISTS (SELECT 1 FROM lending_cart_line line WHERE line.cart_id = cart.id);""", OWNED).single(owner(owner)).delete();
    }

    /** Throws the list away with its lines, its days and its note. */
    public void clear(CartOwner owner) {
        query("DELETE FROM lending_cart WHERE %s;", OWNED).single(owner(owner)).delete();
    }

    /**
     * Claims the list for one sending. Fails while another sending holds it, unless that one started
     * so long ago that it can only have been cut off.
     *
     * @return whether the list is now this sending's
     */
    public boolean claimSending(CartOwner owner) {
        return query("""
                UPDATE lending_cart SET sending_at = now()
                WHERE %s
                  AND (sending_at IS NULL OR sending_at < now() - INTERVAL '5 minutes');""", OWNED).single(owner(owner)).update().changed();
    }

    public void releaseSending(CartOwner owner) {
        query("UPDATE lending_cart SET sending_at = NULL WHERE %s;", OWNED)
                .single(owner(owner))
                .update();
    }

    public int countLines(CartOwner owner) {
        return count(
                "SELECT count(*) FROM lending_cart_line line, lending_cart cart WHERE %s;", owner(owner), OWNED_LINE);
    }

    private void touch(CartOwner owner) {
        query("UPDATE lending_cart SET updated_at = now() WHERE %s;", OWNED)
                .single(owner(owner))
                .update();
    }
}
