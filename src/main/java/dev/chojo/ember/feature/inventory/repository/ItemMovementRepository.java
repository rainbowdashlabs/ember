/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.inventory.entity.AckKind;
import dev.chojo.ember.feature.inventory.entity.ItemMovement;
import dev.chojo.ember.feature.inventory.entity.ItemMovementLog;
import dev.chojo.ember.feature.inventory.entity.MovementPurpose;
import dev.chojo.ember.feature.inventory.entity.MovementState;
import dev.chojo.ember.feature.inventory.entity.StepActor;
import dev.chojo.ember.util.sql.MemberNameSql;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * Repository for movements and the log of what was acknowledged on them.
 */
@Singleton
public class ItemMovementRepository {
    private static final String MOVEMENT_COLUMNS = """
            id, station_id, purpose, flow_id, current_step_id, member_id, outgoing_item_id, incoming_item_id, \
            inventory_id, old_size_id, new_size_id, state, reason, created_by, created_at, updated_at, closed_at, \
            close_reason, lost_report""";
    private static final String LOG_COLUMNS =
            "id, movement_id, step_id, step_label, ack_kind, changed_by, changed_at, note";

    public Optional<ItemMovement> findById(int id) {
        return SqlSupport.findById("item_movement", MOVEMENT_COLUMNS, id, ItemMovement.map());
    }

    public List<ItemMovement> findByStation(int stationId) {
        return query("""
                SELECT %s FROM item_movement WHERE station_id = :station_id ORDER BY created_at DESC;""", MOVEMENT_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(ItemMovement.map())
                .all();
    }

    /**
     * The movements of a station that are still running, newest first.
     *
     * <p>What a screen asking which pieces are spoken for reads. The closed ones are most of a station's
     * history and show nothing about that.
     *
     * @param stationId the station
     * @return its open movements
     */
    public List<ItemMovement> findOpenByStation(int stationId) {
        return query("""
                SELECT %s FROM item_movement WHERE station_id = :station_id AND state = :open \
                ORDER BY created_at DESC;""", MOVEMENT_COLUMNS)
                .single(call().bind("station_id", stationId).bind("open", MovementState.OPEN))
                .map(ItemMovement.map())
                .all();
    }

    /**
     * The movements standing on a step the cluster has to answer.
     *
     * <p>Its queue. A cluster does not browse its stations' movements; it wants the ones waiting on it, which
     * is the current step naming the owner as the party whose turn it is.
     *
     * @param clusterId the cluster
     * @return the open movements waiting for it, oldest first, because the oldest has waited longest
     */
    public List<ItemMovement> findWaitingForCluster(int clusterId) {
        return query("""
                SELECT %s FROM item_movement m
                JOIN movement_flow_step step ON step.id = m.current_step_id
                JOIN station s ON s.id = m.station_id
                WHERE m.state = :open
                  AND step.actor = :owner
                  AND s.cluster_id = :cluster_id
                ORDER BY m.created_at;""", SqlSupport.alias("m", MOVEMENT_COLUMNS))
                .single(call().bind("cluster_id", clusterId)
                        .bind("open", MovementState.OPEN)
                        .bind("owner", StepActor.OWNER))
                .map(ItemMovement.map())
                .all();
    }

    public List<ItemMovement> findByMember(int memberId) {
        return query("""
                SELECT %s FROM item_movement WHERE member_id = :member_id ORDER BY created_at DESC;""", MOVEMENT_COLUMNS)
                .single(call().bind("member_id", memberId))
                .map(ItemMovement.map())
                .all();
    }

    /**
     * Whether any movement that is still walking its flow uses this flow. Reordering or removing a
     * step is refused while one does, because the movement would find itself somewhere else.
     */
    public boolean hasOpenMovementOnFlow(int flowId) {
        return SqlSupport.exists(
                "SELECT 1 FROM item_movement WHERE flow_id = :flow_id AND state = :open LIMIT 1;",
                call().bind("flow_id", flowId).bind("open", MovementState.OPEN));
    }

    /**
     * The movements that are still walking this flow, oldest first, under the words they can be
     * called by.
     *
     * <p>What a chain written again has to take with it. Each of them stands on a step of the chain
     * as it is now, so a rewrite that ignored them would leave them standing on nothing. Whoever is
     * asked where one of them is to land is asked about a jacket and the member holding it rather
     * than about a number, so the piece and the member are read here rather than looked up one
     * movement at a time afterwards.
     *
     * @param flowId the chain
     * @return the open movements on it
     */
    public List<OpenMovementOnFlow> findOpenOnFlow(int flowId) {
        return query("""
                SELECT m.id,
                       m.current_step_id,
                       i.name AS item_name,
                       %s AS member_name
                FROM item_movement m
                         LEFT JOIN inventory_item i ON i.id = coalesce(m.outgoing_item_id, m.incoming_item_id)
                         LEFT JOIN station_member sm ON sm.id = m.member_id
                         LEFT JOIN account a ON a.id = sm.account_id
                WHERE m.flow_id = :flow_id AND m.state = :open
                ORDER BY m.created_at, m.id;""".formatted(MemberNameSql.ofMemberOrNull("sm", "a")))
                .single(call().bind("flow_id", flowId).bind("open", MovementState.OPEN))
                .map(row -> new OpenMovementOnFlow(
                        row.getInt("id"),
                        row.getObject("current_step_id", Integer.class),
                        row.getString("item_name"),
                        row.getString("member_name")))
                .all();
    }

    /**
     * The open movement that has promised or received this piece, if one has.
     *
     * <p>A piece promised to one member must not be promised to another, or handed over the counter to
     * a third.
     *
     * @param itemId the piece
     * @return the open movement that names it as arriving, or empty
     */
    public Optional<ItemMovement> findOpenByIncomingItem(int itemId) {
        return query("""
                SELECT %s FROM item_movement WHERE incoming_item_id = :item_id AND state = :open \
                ORDER BY created_at LIMIT 1;""", MOVEMENT_COLUMNS)
                .single(call().bind("item_id", itemId).bind("open", MovementState.OPEN))
                .map(ItemMovement.map())
                .first();
    }

    /**
     * Every open movement carrying this piece: naming it as setting out or as promised, or carrying it
     * among the further pieces of a dispatch.
     *
     * @param itemId the piece
     * @return the ids of those movements, oldest first
     */
    public List<Integer> findOpenCarrying(int itemId) {
        return query("""
                SELECT m.id FROM item_movement m
                WHERE m.state = :open
                  AND (:item_id IN (m.outgoing_item_id, m.incoming_item_id)
                       OR EXISTS (SELECT 1 FROM item_movement_item carried
                                  WHERE carried.movement_id = m.id AND carried.item_id = :item_id))
                ORDER BY m.created_at, m.id;""")
                .single(call().bind("item_id", itemId).bind("open", MovementState.OPEN))
                .map(row -> row.getInt("id"))
                .all();
    }

    /**
     * Whether an open movement carries this piece, setting out, promised or as one of the further
     * pieces of a dispatch.
     *
     * @param itemId the piece
     * @return {@code true} when an open movement carries it
     */
    public boolean isOnAMovement(int itemId) {
        return SqlSupport.exists(
                "SELECT 1 FROM inventory_item WHERE id = :item_id AND NOT %s;",
                call().bind("item_id", itemId), ItemCustodySql.notOnAMovement("inventory_item"));
    }

    /**
     * The oldest open movement carrying each of these pieces, read at once for a list of pieces: naming it
     * as setting out or as promised, or carrying it among the further pieces of a dispatch.
     *
     * @param itemIds the pieces
     * @return the movement per piece, holding only the pieces an open movement carries
     */
    public Map<Integer, Integer> oldestOpenCarrying(Collection<Integer> itemIds) {
        if (itemIds.isEmpty()) return Map.of();
        var carrying = new HashMap<Integer, Integer>();
        query("""
                SELECT DISTINCT ON (piece.id) piece.id AS item_id, m.id AS movement_id
                FROM unnest(:item_ids) AS piece(id)
                JOIN item_movement m ON m.state = :open
                  AND (piece.id IN (m.outgoing_item_id, m.incoming_item_id)
                       OR EXISTS (SELECT 1 FROM item_movement_item carried
                                  WHERE carried.movement_id = m.id AND carried.item_id = piece.id))
                ORDER BY piece.id, m.created_at, m.id;""")
                .single(call().bind("item_ids", List.copyOf(itemIds), PostgreSqlTypes.INTEGER)
                        .bind("open", MovementState.OPEN))
                .map(row -> Map.entry(row.getInt("item_id"), row.getInt("movement_id")))
                .all()
                .forEach(entry -> carrying.put(entry.getKey(), entry.getValue()));
        return carrying;
    }

    /**
     * Reads a movement and holds its row until the transaction ends, so nothing closes or walks it while
     * the caller decides on it.
     *
     * @param id the movement
     * @return the movement, or empty
     */
    public Optional<ItemMovement> findByIdForUpdate(int id) {
        return query("SELECT %s FROM item_movement WHERE id = :id FOR UPDATE;", MOVEMENT_COLUMNS)
                .single(call().bind("id", id))
                .map(ItemMovement.map())
                .first();
    }

    /**
     * The order not yet delivered that is to bring this swap its replacement.
     *
     * @param movementId the swap
     * @return the order's id while the swap waits for it, or empty
     */
    public Optional<Integer> findOpenOrderId(int movementId) {
        return query("SELECT id FROM equipment_procurement WHERE movement_id = :movement_id AND fulfilled_at IS NULL;")
                .single(call().bind("movement_id", movementId))
                .map(row -> row.getInt("id"))
                .first();
    }

    /**
     * Lets go of the order a swap was waiting for, which then stands as an order of its own.
     *
     * <p>Happens when the swap ends before the order arrives: nothing ordered is thrown away with it.
     *
     * @param movementId the swap
     */
    private void releaseOpenOrder(int movementId) {
        query(
                        "UPDATE equipment_procurement SET movement_id = NULL WHERE movement_id = :movement_id AND fulfilled_at IS NULL;")
                .single(call().bind("movement_id", movementId))
                .update();
    }

    public int countOpenByStation(int stationId) {
        return SqlSupport.count(
                "SELECT count(*) FROM item_movement WHERE station_id = :station_id AND state = :open;",
                call().bind("station_id", stationId).bind("open", MovementState.OPEN));
    }

    /**
     * Writes down a movement, with the piece that is arriving where one is already known.
     *
     * <p>A planned hand-out names its piece before anything moves, so the column is written at creation
     * and the step that names the arrival confirms what is already there.
     *
     * @param incomingItemId the piece arriving, or {@code null} when nobody has named one yet
     */
    public ItemMovement create(
            int stationId,
            MovementPurpose purpose,
            int flowId,
            Integer currentStepId,
            @Nullable Integer memberId,
            @Nullable Integer outgoingItemId,
            @Nullable Integer incomingItemId,
            @Nullable Integer inventoryId,
            @Nullable Integer oldSizeId,
            @Nullable Integer newSizeId,
            String reason,
            @Nullable Integer createdBy,
            boolean lostReport) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO item_movement(station_id, purpose, flow_id, current_step_id, member_id, outgoing_item_id,
                                          incoming_item_id, inventory_id, old_size_id, new_size_id, reason,
                                          created_by, lost_report)
                VALUES (:station_id, :purpose, :flow_id, :current_step_id, :member_id, :outgoing_item_id,
                        :incoming_item_id, :inventory_id, :old_size_id, :new_size_id, :reason,
                        :created_by, :lost_report)
                RETURNING %s;""",
                call().bind("lost_report", lostReport)
                        .bind("station_id", stationId)
                        .bind("purpose", purpose)
                        .bind("flow_id", flowId)
                        .bind("current_step_id", currentStepId)
                        .bind("member_id", memberId)
                        .bind("outgoing_item_id", outgoingItemId)
                        .bind("incoming_item_id", incomingItemId)
                        .bind("inventory_id", inventoryId)
                        .bind("old_size_id", oldSizeId)
                        .bind("new_size_id", newSizeId)
                        .bind("reason", reason != null ? reason : "")
                        .bind("created_by", createdBy),
                ItemMovement.map(),
                MOVEMENT_COLUMNS);
    }

    /**
     * Moves a movement onto its next step, or off the end of its flow. An order it was waiting for on the
     * step it leaves is let go.
     *
     * @param id     the movement
     * @param stepId the step it now stands on, or {@code null} when it has reached the end
     */
    public boolean moveToStep(int id, Integer stepId) {
        boolean moved = query("UPDATE item_movement SET current_step_id = :step_id, updated_at = NOW() WHERE id = :id;")
                .single(call().bind("step_id", stepId).bind("id", id))
                .update()
                .changed();
        releaseOpenOrder(id);
        return moved;
    }

    /**
     * Puts a movement on another chain, standing on one of its steps.
     *
     * <p>The chain a movement walks is decided when it is started and never afterwards, because the
     * answer does not change under it. Where the answer was wrong to begin with it does have to
     * change, and the step comes with it: a step belongs to one chain, so a movement that keeps the
     * one it stood on would be standing on somebody else's chain.
     *
     * <p>An order it was waiting for is let go, since the step that order was to answer is behind it.
     *
     * @param id     the movement
     * @param flowId the chain it walks from now on
     * @param stepId the step of that chain it stands on
     * @return whether it moved
     */
    public boolean moveToFlow(int id, int flowId, Integer stepId) {
        boolean moved = query("""
                UPDATE item_movement
                SET flow_id = :flow_id, current_step_id = :step_id, updated_at = NOW()
                WHERE id = :id;""")
                .single(call().bind("flow_id", flowId).bind("step_id", stepId).bind("id", id))
                .update()
                .changed();
        releaseOpenOrder(id);
        return moved;
    }

    /**
     * Names the arriving piece of a movement, or unhooks it. Once a piece is named, an order that was to
     * bring one is let go.
     *
     * @param id     the movement
     * @param itemId the arriving piece, or {@code null} to unhook it
     * @return whether the movement was found
     */
    public boolean setIncomingItem(int id, @Nullable Integer itemId) {
        boolean set = query("UPDATE item_movement SET incoming_item_id = :item_id, updated_at = NOW() WHERE id = :id;")
                .single(call().bind("item_id", itemId).bind("id", id))
                .update()
                .changed();
        if (itemId != null) releaseOpenOrder(id);
        return set;
    }

    /**
     * Closes a movement, whichever way it ended. The step it was standing on is cleared, because a
     * closed movement stands on nothing, and an order it was waiting for is let go, so it stands as an
     * order of its own.
     */
    public boolean close(int id, MovementState state, @Nullable String closeReason) {
        boolean closed = query("""
                UPDATE item_movement
                SET state           = :state,
                    current_step_id = NULL,
                    closed_at       = :closed_at,
                    close_reason    = :close_reason,
                    updated_at      = NOW()
                WHERE id = :id;""")
                .single(call().bind("state", state)
                        .bind("closed_at", Instant.now(), INSTANT_TIMESTAMP)
                        .bind("close_reason", closeReason)
                        .bind("id", id))
                .update()
                .changed();
        releaseOpenOrder(id);
        return closed;
    }

    /**
     * Sets a movement walking again, clearing how it ended last time.
     *
     * <p>Only a correction does this: a chain does not reopen on its own, and one that closed keeps its
     * closing reason until somebody says out loud that it should never have closed.
     */
    public boolean reopen(int id) {
        return query("""
                UPDATE item_movement
                SET state        = :state,
                    closed_at    = NULL,
                    close_reason = NULL,
                    updated_at   = NOW()
                WHERE id = :id;""")
                .single(call().bind("state", MovementState.OPEN).bind("id", id))
                .update()
                .changed();
    }

    public boolean delete(int id) {
        return SqlSupport.deleteById("item_movement", id);
    }

    public ItemMovementLog createLog(
            int movementId,
            @Nullable Integer stepId,
            String stepLabel,
            AckKind ackKind,
            @Nullable Integer changedBy,
            @Nullable String note) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO item_movement_log(movement_id, step_id, step_label, ack_kind, changed_by, note)
                VALUES (:movement_id, :step_id, :step_label, :ack_kind, :changed_by, :note)
                RETURNING %s;""",
                call().bind("movement_id", movementId)
                        .bind("step_id", stepId)
                        .bind("step_label", stepLabel)
                        .bind("ack_kind", ackKind)
                        .bind("changed_by", changedBy)
                        .bind("note", note != null ? note : ""),
                ItemMovementLog.map(),
                LOG_COLUMNS);
    }

    public List<ItemMovementLog> findLogs(int movementId) {
        return query("""
                SELECT %s FROM item_movement_log WHERE movement_id = :movement_id ORDER BY changed_at, id;""", LOG_COLUMNS)
                .single(call().bind("movement_id", movementId))
                .map(ItemMovementLog.map())
                .all();
    }

    /**
     * One movement still walking a chain, reduced to the few things a list has to show about it.
     *
     * @param id            the movement
     * @param currentStepId the step it stands on, or {@code null} where the step it stood on has gone
     * @param itemName      what the piece is called, or {@code null} where no piece has been named yet
     * @param memberName    whose it is, or {@code null} where the movement is about nobody in particular
     */
    public record OpenMovementOnFlow(int id, Integer currentStepId, String itemName, String memberName) {}
}
