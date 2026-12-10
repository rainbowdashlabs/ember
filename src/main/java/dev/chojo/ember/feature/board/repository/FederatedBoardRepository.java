/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.board.repository;

import de.chojo.sadu.mapper.wrapper.Row;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.board.entity.AccessData;
import dev.chojo.ember.feature.board.entity.BoardGrant;
import dev.chojo.ember.feature.board.entity.BoardReach;
import dev.chojo.ember.feature.board.entity.BoardShareMode;
import dev.chojo.ember.feature.board.entity.FederationBoardBookmark;
import dev.chojo.ember.feature.board.entity.FederationBoardShare;
import dev.chojo.ember.feature.board.entity.FederationBoardShareGroupTarget;
import dev.chojo.ember.feature.board.entity.FederationBoardShareTarget;
import dev.chojo.ember.feature.board.entity.GroupShareConfig;
import dev.chojo.ember.feature.federation.share.ShareReachSql;
import dev.chojo.ember.feature.federation.share.ShareTargetKind;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

@Singleton
public class FederatedBoardRepository {

    private static final String SHARE_COLUMNS = "id, board_id";
    private static final String SHARE_TARGET_COLUMNS = "share_id, partner_id, share_mode, required_user_type";
    private static final String BOOKMARK_COLUMNS =
            "id, member_id, partner_id, remote_board_uid, remote_board_name, remote_board_short_key, share_mode, created_at";

    public FederationBoardShare createShare(int boardId) {
        return SqlSupport.insertReturning(
                "INSERT INTO federation_board_share(board_id) VALUES (:board_id) RETURNING %s;",
                call().bind("board_id", boardId), FederationBoardShare.map(), SHARE_COLUMNS);
    }

    public Optional<FederationBoardShare> findShare(int boardId) {
        return query("SELECT %s FROM federation_board_share WHERE board_id = :board_id;", SHARE_COLUMNS)
                .single(call().bind("board_id", boardId))
                .map(FederationBoardShare.map())
                .first();
    }

    public void deleteShare(int boardId) {
        query("DELETE FROM federation_board_share WHERE board_id = :board_id;")
                .single(call().bind("board_id", boardId))
                .delete();
    }

    public void setShareTarget(int shareId, int partnerId, BoardShareMode shareMode, StationUserType requiredUserType) {
        query("""
                INSERT
                INTO
                    federation_board_share_target(share_id, partner_id, share_mode, required_user_type)
                VALUES
                    (:share_id, :partner_id, :share_mode, :required_user_type)
                ON CONFLICT (share_id, partner_id) DO UPDATE SET
                                                                 share_mode         = :share_mode,
                                                                 required_user_type = :required_user_type;""")
                .single(call().bind("share_id", shareId)
                        .bind("partner_id", partnerId)
                        .bind("share_mode", shareMode)
                        .bind("required_user_type", requiredUserType))
                .insert();
    }

    public void removeShareTarget(int shareId, int partnerId) {
        query("DELETE FROM federation_board_share_target WHERE share_id = :share_id AND partner_id = :partner_id;")
                .single(call().bind("share_id", shareId).bind("partner_id", partnerId))
                .delete();
    }

    public void clearShareTargets(int shareId) {
        query("DELETE FROM federation_board_share_target WHERE share_id = :share_id;")
                .single(call().bind("share_id", shareId))
                .delete();
    }

    public List<FederationBoardShareTarget> findShareTargets(int shareId) {
        return query("SELECT %s FROM federation_board_share_target WHERE share_id = :share_id;", SHARE_TARGET_COLUMNS)
                .single(call().bind("share_id", shareId))
                .map(FederationBoardShareTarget.map())
                .all();
    }

    /**
     * Replaces the federation groups a board share targets, each with its own access.
     *
     * @param shareId the board share
     * @param groups  the groups by local id with the access each gets
     */
    public void setShareGroupTargets(int shareId, List<GroupShareConfig> groups) {
        query("DELETE FROM federation_board_share_target_group WHERE share_id = :share_id;")
                .single(call().bind("share_id", shareId))
                .delete();
        for (var group : groups) {
            query("""
                    INSERT INTO federation_board_share_target_group(share_id, group_id, share_mode, required_user_type)
                    VALUES (:share_id, :group_id, :share_mode, :required_user_type)
                    ON CONFLICT (share_id, group_id) DO UPDATE SET share_mode         = excluded.share_mode,
                                                                   required_user_type = excluded.required_user_type;""")
                    .single(call().bind("share_id", shareId)
                            .bind("group_id", group.groupId())
                            .bind("share_mode", group.shareMode())
                            .bind("required_user_type", group.requiredUserType()))
                    .insert();
        }
    }

    /**
     * The federation groups a board share targets, ordered by uid.
     *
     * @param shareId the board share
     * @return the group targets
     */
    public List<FederationBoardShareGroupTarget> findShareGroupTargets(int shareId) {
        return query("""
                SELECT gt.share_id, fg.uid, gt.share_mode, gt.required_user_type
                FROM federation_board_share_target_group gt
                    JOIN federation_group fg ON fg.id = gt.group_id
                WHERE gt.share_id = :share_id
                ORDER BY fg.uid;""")
                .single(call().bind("share_id", shareId))
                .map(FederationBoardShareGroupTarget.map())
                .all();
    }

    /**
     * How a board reaches one partner, as {@link BoardReach} describes: the target aimed at the partner, or the
     * grants of the federation groups the board targets that hold the owning station's pair with the partner.
     *
     * @param boardId   the board
     * @param partnerId the owning station's row of the partner
     * @return the reach, empty where the board does not reach the partner
     */
    public Optional<BoardReach> findReach(int boardId, int partnerId) {
        var named = query("""
                SELECT t.share_mode, t.required_user_type
                FROM federation_board_share_target t
                    JOIN federation_board_share s ON s.id = t.share_id
                    JOIN board b ON b.id = s.board_id
                    JOIN federation_partner fp ON fp.id = t.partner_id AND fp.station_id = b.station_id
                WHERE s.board_id = :board_id
                  AND t.partner_id = :partner_id;""")
                .single(call().bind("board_id", boardId).bind("partner_id", partnerId))
                .map(FederatedBoardRepository::grant)
                .first();
        var throughGroups = query("""
                SELECT fg.uid, gt.share_mode, gt.required_user_type
                FROM federation_board_share_target_group gt
                    JOIN federation_board_share s ON s.id = gt.share_id
                    JOIN board b ON b.id = s.board_id
                    JOIN federation_partner_group fpg ON fpg.group_id = gt.group_id
                    JOIN federation_partner fp ON fp.id = fpg.partner_id AND fp.station_id = b.station_id
                    JOIN federation_group fg ON fg.id = gt.group_id
                WHERE s.board_id = :board_id
                  AND fpg.partner_id = :partner_id
                ORDER BY fg.uid;""")
                .single(call().bind("board_id", boardId).bind("partner_id", partnerId))
                .map(row -> Map.entry(row.get("uid", StandardValueConverter.UUID_STRING), grant(row)))
                .all();
        var via = throughGroups.stream().map(Map.Entry::getKey).toList();
        if (named.isPresent()) return Optional.of(new BoardReach(List.of(named.get()), via));
        if (throughGroups.isEmpty()) return Optional.empty();
        var grants = throughGroups.stream().map(Map.Entry::getValue).distinct().toList();
        return Optional.of(new BoardReach(grants, via));
    }

    private static BoardGrant grant(Row row) throws SQLException {
        return new BoardGrant(
                row.getEnum("share_mode", BoardShareMode.class),
                row.getEnum("required_user_type", StationUserType.class));
    }

    /**
     * The boards of the station owning a partner row that reach that partner, by a target aimed at it or through a
     * federation group holding the pair.
     *
     * @param partnerId the owning station's row of the partner
     * @return the board ids
     */
    public List<Integer> findSharedBoardIds(int partnerId) {
        return query("""
                SELECT s.board_id
                FROM federation_board_share s
                    JOIN board b ON b.id = s.board_id
                    JOIN federation_partner fp ON fp.id = :partner_id AND fp.station_id = b.station_id
                WHERE %s
                ORDER BY s.board_id;""", ShareReachSql.reaches(ShareTargetKind.BOARD, "'SPECIFIC'", "s.id", ":partner_id"))
                .single(call().bind("partner_id", partnerId))
                .map(row -> row.getInt("board_id"))
                .all();
    }

    /**
     * Every partner a board reaches with the widest mode it reaches it in, through targets aimed at it and through
     * the federation groups the board targets that hold the owning station's pairs.
     *
     * @param boardId the board
     * @return the widest share mode per partner row
     */
    public Map<Integer, BoardShareMode> findReachedPartners(int boardId) {
        var named = new LinkedHashMap<Integer, BoardShareMode>();
        query("""
                SELECT t.partner_id, t.share_mode
                FROM federation_board_share_target t
                    JOIN federation_board_share s ON s.id = t.share_id
                WHERE s.board_id = :board_id
                ORDER BY t.partner_id;""")
                .single(call().bind("board_id", boardId))
                .map(row -> Map.entry(row.getInt("partner_id"), row.getEnum("share_mode", BoardShareMode.class)))
                .all()
                .forEach(entry -> named.put(entry.getKey(), entry.getValue()));
        var reached = new LinkedHashMap<Integer, BoardShareMode>(named);
        query(
                        """
                SELECT fpg.partner_id, gt.share_mode
                FROM %s
                    JOIN federation_board_share s ON s.id = gt.share_id
                WHERE s.board_id = :board_id
                ORDER BY fpg.partner_id;""",
                        ShareReachSql.heldGroupTargets(
                                ShareTargetKind.BOARD, "(SELECT station_id FROM board WHERE id = :board_id)"))
                .single(call().bind("board_id", boardId))
                .map(row -> Map.entry(row.getInt("partner_id"), row.getEnum("share_mode", BoardShareMode.class)))
                .all()
                .stream()
                .filter(entry -> !named.containsKey(entry.getKey()))
                .forEach(entry -> reached.merge(entry.getKey(), entry.getValue(), FederatedBoardRepository::wider));
        return reached;
    }

    private static BoardShareMode wider(BoardShareMode first, BoardShareMode second) {
        return first == BoardShareMode.FULL || second == BoardShareMode.FULL ? BoardShareMode.FULL : first;
    }

    public void setFederatedEditUserTypes(int boardId, List<StationUserType> userTypes) {
        query("DELETE FROM federation_board_edit_user_type WHERE board_id = :board_id;")
                .single(call().bind("board_id", boardId))
                .delete();
        for (StationUserType userType : userTypes) {
            query("INSERT INTO federation_board_edit_user_type(board_id, user_type) VALUES (:board_id, :user_type);")
                    .single(call().bind("board_id", boardId).bind("user_type", userType))
                    .insert();
        }
    }

    public List<StationUserType> findFederatedEditUserTypes(int boardId) {
        return query("SELECT user_type FROM federation_board_edit_user_type WHERE board_id = :board_id;")
                .single(call().bind("board_id", boardId))
                .map(row -> row.getEnum("user_type", StationUserType.class))
                .all();
    }

    public boolean hasFederatedEditUserTypes(int boardId) {
        return SqlSupport.exists(
                "SELECT 1 FROM federation_board_edit_user_type WHERE board_id = :board_id LIMIT 1;",
                call().bind("board_id", boardId));
    }

    public FederationBoardBookmark createBookmark(
            int memberId,
            int partnerId,
            UUID remoteBoardUid,
            String remoteBoardName,
            String remoteBoardShortKey,
            BoardShareMode shareMode) {
        return SqlSupport.insertReturning(
                """
                INSERT
                INTO
                    federation_board_bookmark(member_id, partner_id, remote_board_uid, remote_board_name, remote_board_short_key,
                                              share_mode)
                VALUES
                    (:member_id, :partner_id, :remote_board_uid::UUID, :remote_board_name, :remote_board_short_key, :share_mode)
                RETURNING %s;""",
                call().bind("member_id", memberId)
                        .bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING)
                        .bind("remote_board_name", remoteBoardName)
                        .bind("remote_board_short_key", remoteBoardShortKey)
                        .bind("share_mode", shareMode),
                FederationBoardBookmark.map(),
                BOOKMARK_COLUMNS);
    }

    /**
     * Deletes a bookmark of the given member. A bookmark belongs to whoever made it, and naming
     * the member in the statement is what keeps one member from deleting another's, in this
     * station or any other.
     */
    public void deleteBookmark(int bookmarkId, int memberId) {
        query("DELETE FROM federation_board_bookmark WHERE id = :id AND member_id = :member_id;")
                .single(call().bind("id", bookmarkId).bind("member_id", memberId))
                .delete();
    }

    public void deleteBookmarkByBoard(int memberId, int partnerId, UUID remoteBoardUid) {
        query("""
                DELETE
                FROM
                    federation_board_bookmark
                WHERE member_id = :member_id
                  AND partner_id = :partner_id
                  AND remote_board_uid = :remote_board_uid::UUID;""")
                .single(call().bind("member_id", memberId)
                        .bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING))
                .delete();
    }

    public List<FederationBoardBookmark> findBookmarks(int memberId) {
        return query(
                        "SELECT %s FROM federation_board_bookmark WHERE member_id = :member_id ORDER BY created_at;",
                        BOOKMARK_COLUMNS)
                .single(call().bind("member_id", memberId))
                .map(FederationBoardBookmark.map())
                .all();
    }

    public void updateBookmarkName(int partnerId, UUID remoteBoardUid, String newName, String newShortKey) {
        query("""
                UPDATE federation_board_bookmark
                SET
                    remote_board_name      = :name,
                    remote_board_short_key = :short_key
                WHERE partner_id = :partner_id
                  AND remote_board_uid = :remote_board_uid::UUID;""")
                .single(call().bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING)
                        .bind("name", newName)
                        .bind("short_key", newShortKey))
                .update();
    }

    public void deleteBookmarksByBoard(int partnerId, UUID remoteBoardUid) {
        query(
                        "DELETE FROM federation_board_bookmark WHERE partner_id = :partner_id AND remote_board_uid = :remote_board_uid::UUID;")
                .single(call().bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING))
                .delete();
    }

    public void updateBookmarkShareMode(int partnerId, UUID remoteBoardUid, BoardShareMode shareMode) {
        query("""
                UPDATE federation_board_bookmark
                SET
                    share_mode = :share_mode
                WHERE partner_id = :partner_id
                  AND remote_board_uid = :remote_board_uid::UUID;""")
                .single(call().bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING)
                        .bind("share_mode", shareMode))
                .update();
    }

    public void setLocalViewOverride(int partnerId, UUID remoteBoardUid, AccessData access) {
        query("""
                DELETE
                FROM
                    federation_board_local_view_override
                WHERE partner_id = :partner_id
                  AND remote_board_uid = :remote_board_uid::UUID;""")
                .single(call().bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING))
                .delete();
        for (StationUserType userType : access.userTypes()) {
            query("""
                    INSERT INTO federation_board_local_view_override(partner_id, remote_board_uid, user_type)
                    VALUES (:partner_id, :remote_board_uid::UUID, :user_type);""")
                    .single(call().bind("partner_id", partnerId)
                            .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING)
                            .bind("user_type", userType))
                    .insert();
        }
        for (int groupId : access.groupIds()) {
            query("""
                    INSERT
                    INTO
                        federation_board_local_view_override(partner_id, remote_board_uid, group_id)
                    VALUES
                        (:partner_id, :remote_board_uid::UUID, :group_id);""")
                    .single(call().bind("partner_id", partnerId)
                            .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING)
                            .bind("group_id", groupId))
                    .insert();
        }
        for (int tagId : access.tagIds()) {
            query("""
                    INSERT INTO federation_board_local_view_override(partner_id, remote_board_uid, tag_id)
                    VALUES (:partner_id, :remote_board_uid::UUID, :tag_id);""")
                    .single(call().bind("partner_id", partnerId)
                            .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING)
                            .bind("tag_id", tagId))
                    .insert();
        }
    }

    public void setLocalEditOverride(int partnerId, UUID remoteBoardUid, AccessData access) {
        query("""
                DELETE
                FROM
                    federation_board_local_edit_override
                WHERE partner_id = :partner_id
                  AND remote_board_uid = :remote_board_uid::UUID;""")
                .single(call().bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING))
                .delete();
        for (StationUserType userType : access.userTypes()) {
            query("""
                    INSERT INTO federation_board_local_edit_override(partner_id, remote_board_uid, user_type)
                    VALUES (:partner_id, :remote_board_uid::UUID, :user_type);""")
                    .single(call().bind("partner_id", partnerId)
                            .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING)
                            .bind("user_type", userType))
                    .insert();
        }
        for (int groupId : access.groupIds()) {
            query("""
                    INSERT INTO federation_board_local_edit_override(partner_id, remote_board_uid, group_id)
                    VALUES (:partner_id, :remote_board_uid::UUID, :group_id);""")
                    .single(call().bind("partner_id", partnerId)
                            .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING)
                            .bind("group_id", groupId))
                    .insert();
        }
        for (int tagId : access.tagIds()) {
            query("""
                    INSERT INTO federation_board_local_edit_override(partner_id, remote_board_uid, tag_id)
                    VALUES (:partner_id, :remote_board_uid::UUID, :tag_id);""")
                    .single(call().bind("partner_id", partnerId)
                            .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING)
                            .bind("tag_id", tagId))
                    .insert();
        }
    }

    public AccessData findLocalViewOverride(int partnerId, UUID remoteBoardUid) {
        var userTypes = query("""
                SELECT
                    user_type
                FROM
                    federation_board_local_view_override
                WHERE partner_id = :partner_id
                  AND remote_board_uid = :remote_board_uid::UUID
                  AND user_type IS NOT NULL
                ORDER BY user_type;""")
                .single(call().bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING))
                .map(row -> row.getEnum("user_type", StationUserType.class))
                .all();
        var groupIds = query("""
                SELECT
                    group_id
                FROM
                    federation_board_local_view_override
                WHERE partner_id = :partner_id
                  AND remote_board_uid = :remote_board_uid::UUID
                  AND group_id IS NOT NULL;""")
                .single(call().bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING))
                .map(row -> row.getInt("group_id"))
                .all();
        var tagIds = query("""
                SELECT
                    tag_id
                FROM
                    federation_board_local_view_override
                WHERE partner_id = :partner_id
                  AND remote_board_uid = :remote_board_uid::UUID
                  AND tag_id IS NOT NULL;""")
                .single(call().bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING))
                .map(row -> row.getInt("tag_id"))
                .all();
        return new AccessData(userTypes, groupIds, tagIds);
    }

    public AccessData findLocalEditOverride(int partnerId, UUID remoteBoardUid) {
        var userTypes = query("""
                SELECT
                    user_type
                FROM
                    federation_board_local_edit_override
                WHERE partner_id = :partner_id
                  AND remote_board_uid = :remote_board_uid::UUID
                  AND user_type IS NOT NULL
                ORDER BY user_type;""")
                .single(call().bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING))
                .map(row -> row.getEnum("user_type", StationUserType.class))
                .all();
        var groupIds = query("""
                SELECT
                    group_id
                FROM
                    federation_board_local_edit_override
                WHERE partner_id = :partner_id
                  AND remote_board_uid = :remote_board_uid::UUID
                  AND group_id IS NOT NULL;""")
                .single(call().bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING))
                .map(row -> row.getInt("group_id"))
                .all();
        var tagIds = query("""
                SELECT
                    tag_id
                FROM
                    federation_board_local_edit_override
                WHERE partner_id = :partner_id
                  AND remote_board_uid = :remote_board_uid::UUID
                  AND tag_id IS NOT NULL;""")
                .single(call().bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING))
                .map(row -> row.getInt("tag_id"))
                .all();
        return new AccessData(userTypes, groupIds, tagIds);
    }

    public boolean hasLocalViewOverride(int partnerId, UUID remoteBoardUid) {
        return SqlSupport.exists(
                """
                SELECT
                    1
                FROM
                    federation_board_local_view_override
                WHERE partner_id = :partner_id
                  AND remote_board_uid = :remote_board_uid::UUID
                LIMIT 1;""",
                call().bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING));
    }

    public boolean hasLocalEditOverride(int partnerId, UUID remoteBoardUid) {
        return SqlSupport.exists(
                """
                SELECT
                    1
                FROM
                    federation_board_local_edit_override
                WHERE partner_id = :partner_id
                  AND remote_board_uid = :remote_board_uid::UUID
                LIMIT 1;""",
                call().bind("partner_id", partnerId)
                        .bind("remote_board_uid", remoteBoardUid, StandardValueConverter.UUID_STRING));
    }
}
