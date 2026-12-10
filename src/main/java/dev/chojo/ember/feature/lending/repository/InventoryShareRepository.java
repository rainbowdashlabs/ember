/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import de.chojo.sadu.mapper.wrapper.Row;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.feature.federation.entity.InventoryGroupTarget;
import dev.chojo.ember.feature.federation.entity.InventoryShare;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.share.ShareReachSql;
import dev.chojo.ember.feature.federation.share.ShareTargetKind;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import jakarta.inject.Singleton;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/**
 * Data access for what a station puts on offer to its lending partners. One row per inventory and
 * one per item, so writing a share twice for the same gear overwrites rather than piles up.
 */
@Singleton
public class InventoryShareRepository {
    private static final String GROUP_TARGET_COLUMNS = "t.share_id, t.group_id, fg.uid, t.share_grant";

    public List<InventoryShare> findByStation(int stationId, LendingAudience audience) {
        return query("""
                SELECT %s FROM inventory_share
                WHERE station_id = :station_id AND audience = :audience
                ORDER BY inventory_id NULLS LAST, art_id NULLS LAST, item_id NULLS LAST;""", InventoryShare.COLUMNS)
                .single(call().bind("station_id", stationId).bind("audience", audience))
                .map(InventoryShare.map())
                .all();
    }

    public Optional<InventoryShare> findForInventory(int stationId, LendingAudience audience, int inventoryId) {
        return query("""
                SELECT %s FROM inventory_share
                WHERE station_id = :station_id AND audience = :audience AND inventory_id = :inventory_id;""", InventoryShare.COLUMNS)
                .single(call().bind("station_id", stationId)
                        .bind("audience", audience)
                        .bind("inventory_id", inventoryId))
                .map(InventoryShare.map())
                .first();
    }

    public Optional<InventoryShare> findForArt(int stationId, LendingAudience audience, int artId) {
        return query("""
                SELECT %s FROM inventory_share
                WHERE station_id = :station_id AND audience = :audience AND art_id = :art_id;""", InventoryShare.COLUMNS)
                .single(call().bind("station_id", stationId)
                        .bind("audience", audience)
                        .bind("art_id", artId))
                .map(InventoryShare.map())
                .first();
    }

    public Optional<InventoryShare> findForItem(int stationId, LendingAudience audience, int itemId) {
        return query("""
                SELECT %s FROM inventory_share
                WHERE station_id = :station_id AND audience = :audience AND item_id = :item_id;""", InventoryShare.COLUMNS)
                .single(call().bind("station_id", stationId)
                        .bind("audience", audience)
                        .bind("item_id", itemId))
                .map(InventoryShare.map())
                .first();
    }

    public InventoryShare upsertInventoryShare(
            int stationId, LendingAudience audience, int inventoryId, ShareScope scope, ShareGrant grant) {
        return insertReturning(
                """
                INSERT INTO inventory_share(station_id, audience, inventory_id, share_scope, share_grant)
                VALUES (:station_id, :audience, :inventory_id, :share_scope, :share_grant)
                ON CONFLICT (station_id, audience, inventory_id) WHERE inventory_id IS NOT NULL
                DO UPDATE SET share_scope = :share_scope, share_grant = :share_grant
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("audience", audience)
                        .bind("inventory_id", inventoryId)
                        .bind("share_scope", scope)
                        .bind("share_grant", grant),
                InventoryShare.map(),
                InventoryShare.COLUMNS);
    }

    public InventoryShare upsertArtShare(
            int stationId, LendingAudience audience, int artId, ShareScope scope, ShareGrant grant) {
        return insertReturning(
                """
                INSERT INTO inventory_share(station_id, audience, art_id, share_scope, share_grant)
                VALUES (:station_id, :audience, :art_id, :share_scope, :share_grant)
                ON CONFLICT (station_id, audience, art_id) WHERE art_id IS NOT NULL
                DO UPDATE SET share_scope = :share_scope, share_grant = :share_grant
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("audience", audience)
                        .bind("art_id", artId)
                        .bind("share_scope", scope)
                        .bind("share_grant", grant),
                InventoryShare.map(),
                InventoryShare.COLUMNS);
    }

    public InventoryShare upsertItemShare(
            int stationId, LendingAudience audience, int itemId, ShareScope scope, ShareGrant grant) {
        return insertReturning(
                """
                INSERT INTO inventory_share(station_id, audience, item_id, share_scope, share_grant)
                VALUES (:station_id, :audience, :item_id, :share_scope, :share_grant)
                ON CONFLICT (station_id, audience, item_id) WHERE item_id IS NOT NULL
                DO UPDATE SET share_scope = :share_scope, share_grant = :share_grant
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("audience", audience)
                        .bind("item_id", itemId)
                        .bind("share_scope", scope)
                        .bind("share_grant", grant),
                InventoryShare.map(),
                InventoryShare.COLUMNS);
    }

    public boolean deleteInventoryShare(int stationId, LendingAudience audience, int inventoryId) {
        return query("""
                DELETE FROM inventory_share
                WHERE station_id = :station_id AND audience = :audience AND inventory_id = :inventory_id;""")
                .single(call().bind("station_id", stationId)
                        .bind("audience", audience)
                        .bind("inventory_id", inventoryId))
                .delete()
                .changed();
    }

    /**
     * Removes what the kinds of an inventory grant, and with {@code pieces} what its single pieces grant,
     * in one statement. What they hold back stays.
     *
     * @param stationId   the station
     * @param inventoryId the inventory
     * @param pieces      whether the grants of its pieces go too
     * @return how many rules were removed
     */
    public int deleteGrantsBelow(int stationId, LendingAudience audience, int inventoryId, boolean pieces) {
        return query("""
                DELETE FROM inventory_share
                WHERE station_id = :station_id AND audience = :audience
                  AND share_grant = 'GRANT'
                  AND (art_id IN (SELECT id FROM inventory_art WHERE inventory_id = :inventory_id)
                       OR (:pieces AND item_id IN (SELECT id FROM inventory_item WHERE inventory_id = :inventory_id)));""")
                .single(call().bind("station_id", stationId)
                        .bind("audience", audience)
                        .bind("inventory_id", inventoryId)
                        .bind("pieces", pieces))
                .delete()
                .rows();
    }

    public boolean deleteArtShare(int stationId, LendingAudience audience, int artId) {
        return query("""
                DELETE FROM inventory_share
                WHERE station_id = :station_id AND audience = :audience AND art_id = :art_id;""")
                .single(call().bind("station_id", stationId)
                        .bind("audience", audience)
                        .bind("art_id", artId))
                .delete()
                .changed();
    }

    public boolean deleteItemShare(int stationId, LendingAudience audience, int itemId) {
        return query("""
                DELETE FROM inventory_share
                WHERE station_id = :station_id AND audience = :audience AND item_id = :item_id;""")
                .single(call().bind("station_id", stationId)
                        .bind("audience", audience)
                        .bind("item_id", itemId))
                .delete()
                .changed();
    }

    /**
     * Replaces the partners one share is aimed at.
     *
     * <p>Only read when the share's scope is {@code SPECIFIC}. An empty list with that scope reaches
     * nobody, which is a thing somebody may legitimately write: it is how a whole inventory is taken
     * off the market without deleting the row that records what it was.
     *
     * @param shareId    the share
     * @param partnerIds the partnerships it is for
     */
    public void setTargets(int shareId, List<Integer> partnerIds) {
        query("DELETE FROM inventory_share_target WHERE share_id = :share_id;")
                .single(call().bind("share_id", shareId))
                .delete();
        for (int partnerId : partnerIds) {
            query("""
                    INSERT INTO inventory_share_target(share_id, partner_id)
                    VALUES (:share_id, :partner_id);""")
                    .single(call().bind("share_id", shareId).bind("partner_id", partnerId))
                    .insert();
        }
    }

    /** The partners one share is aimed at, empty when it is for everybody. */
    public List<Integer> findTargets(int shareId) {
        return query("SELECT partner_id FROM inventory_share_target WHERE share_id = :share_id;")
                .single(call().bind("share_id", shareId))
                .map(row -> row.getInt("partner_id"))
                .all();
    }

    /**
     * Every target row of every share a station holds, so a resolution over a whole station reads
     * the targets once instead of once per share.
     */
    public List<ShareTarget> findTargetsByStation(int stationId) {
        return query("""
                SELECT t.share_id, t.partner_id
                FROM inventory_share_target t
                    JOIN inventory_share s ON s.id = t.share_id
                WHERE s.station_id = :station_id AND s.audience = 'PARTNERS';""")
                .single(call().bind("station_id", stationId))
                .map(row -> new ShareTarget(row.getInt("share_id"), row.getInt("partner_id")))
                .all();
    }

    /** One partner a share is aimed at. */
    public record ShareTarget(int shareId, int partnerId) {}

    /**
     * Replaces the federation groups one share is aimed at, each with its own grant.
     *
     * <p>Only read when the share's scope is {@code SPECIFIC}, like its partners.
     *
     * @param shareId the share
     * @param groups  the groups by local id, with the grant each gets
     */
    public void setGroupTargets(int shareId, List<GroupGrant> groups) {
        query("DELETE FROM inventory_share_target_group WHERE share_id = :share_id;")
                .single(call().bind("share_id", shareId))
                .delete();
        for (var group : groups) {
            query("""
                    INSERT INTO inventory_share_target_group(share_id, group_id, share_grant)
                    VALUES (:share_id, :group_id, :share_grant)
                    ON CONFLICT (share_id, group_id) DO UPDATE SET share_grant = excluded.share_grant;""")
                    .single(call().bind("share_id", shareId)
                            .bind("group_id", group.groupId())
                            .bind("share_grant", group.grant()))
                    .insert();
        }
    }

    /** The federation groups one share is aimed at, ordered by uid. */
    public List<InventoryGroupTarget> findGroupTargets(int shareId) {
        return query("""
                SELECT %s FROM inventory_share_target_group t
                    JOIN federation_group fg ON fg.id = t.group_id
                WHERE t.share_id = :share_id
                ORDER BY fg.uid;""", GROUP_TARGET_COLUMNS)
                .single(call().bind("share_id", shareId))
                .map(InventoryShareRepository::groupTarget)
                .all();
    }

    /** Every group target of every share a station holds, read once for a resolution over the station. */
    public List<InventoryGroupTarget> findGroupTargetsByStation(int stationId) {
        return query("""
                SELECT %s FROM inventory_share_target_group t
                    JOIN federation_group fg ON fg.id = t.group_id
                    JOIN inventory_share s ON s.id = t.share_id
                WHERE s.station_id = :station_id AND s.audience = 'PARTNERS'
                ORDER BY t.share_id, fg.uid;""", GROUP_TARGET_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(InventoryShareRepository::groupTarget)
                .all();
    }

    /**
     * Every group target of a station's shares together with each partner the named group holds: the partners
     * the station's rules reach through groups, and the grant each group gives them.
     *
     * @param stationId the station whose rules these are
     * @return one row per group target and held partner
     */
    public List<HeldGroupTarget> findHeldGroupTargets(int stationId) {
        return query("""
                SELECT fpg.partner_id, gt.share_id, gt.group_id, fg.uid, gt.share_grant
                FROM %s
                    JOIN inventory_share s ON s.id = gt.share_id
                WHERE s.station_id = :station_id AND s.audience = 'PARTNERS'
                ORDER BY fpg.partner_id, gt.share_id, fg.uid;""", ShareReachSql.heldGroupTargets(ShareTargetKind.INVENTORY, ":station_id"))
                .single(call().bind("station_id", stationId))
                .map(row -> new HeldGroupTarget(row.getInt("partner_id"), groupTarget(row)))
                .all();
    }

    private static InventoryGroupTarget groupTarget(Row row) throws SQLException {
        return new InventoryGroupTarget(
                row.getInt("share_id"),
                row.getInt("group_id"),
                row.get("uid", StandardValueConverter.UUID_STRING),
                row.getEnum("share_grant", ShareGrant.class));
    }

    /**
     * A federation group to aim a share at, by local id, with the grant it gets.
     *
     * @param groupId the local id of the group
     * @param grant   whether the gear goes to the group's members or is held back from them
     */
    public record GroupGrant(int groupId, ShareGrant grant) {}

    /**
     * A group target together with one partner its group holds.
     *
     * @param partnerId the station's row of the partner
     * @param target    the group target
     */
    public record HeldGroupTarget(int partnerId, InventoryGroupTarget target) {}
}
