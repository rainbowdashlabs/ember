/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.share;

import de.chojo.sadu.mapper.wrapper.Row;
import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.converter.StandardValueConverter;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * Shared SQL for the question every share answers: does it reach a partner. A share reaches the partner a
 * station keeps as row P when its scope is {@code ALL_PARTNERS}, or its scope is {@code SPECIFIC} and it targets
 * P, or it targets a federation group that holds P.
 *
 * <p>A group holds a pair exactly while both stations are members of it, neither marked the other as not to be
 * paired, and neither instance refuses the other; applying the roster links and unlinks the pair accordingly.
 * So a station that joins after something was shared reaches it from the moment its pair is linked, and one
 * that leaves or is marked loses it when the link goes, without a share ever being rewritten. Whether the pair
 * is active and whether its capability is on stays with each feature, as it did before groups.
 *
 * <p>Every share kind has the same two target tables, described by {@link ShareTargetKind}, so the predicates
 * only differ in the table names. All expression arguments must be trusted SQL: column references or named
 * binds, never user values.
 */
public final class ShareReachSql {

    /** The result column of {@link #viaGroups}, read back by {@link #viaGroups(Row)}. */
    public static final String VIA_GROUPS = "via_groups";

    private ShareReachSql() {}

    /**
     * A predicate matching a share that reaches a partner.
     *
     * @param kind                the share kind
     * @param scopeExpression     the SQL expression yielding the share's scope, e.g. {@code s.scope}
     * @param shareIdExpression   the SQL expression yielding the share's key in the target tables, e.g. {@code s.id}
     * @param partnerIdExpression the SQL expression yielding the serving station's partner row, e.g. {@code :partner_id}
     * @return the predicate
     */
    public static String reaches(
            ShareTargetKind kind, String scopeExpression, String shareIdExpression, String partnerIdExpression) {
        return "(%1$s = 'ALL_PARTNERS' OR (%1$s = 'SPECIFIC' AND (%2$s OR %3$s)))"
                .formatted(
                        scopeExpression,
                        targetsPartner(kind, shareIdExpression, partnerIdExpression),
                        reachesThroughGroup(kind, shareIdExpression, partnerIdExpression));
    }

    /**
     * A predicate matching a share that targets a partner directly, whatever its scope.
     *
     * @param kind                the share kind
     * @param shareIdExpression   the SQL expression yielding the share's key
     * @param partnerIdExpression the SQL expression yielding the partner row
     * @return the predicate
     */
    public static String targetsPartner(ShareTargetKind kind, String shareIdExpression, String partnerIdExpression) {
        return "EXISTS(SELECT 1 FROM %s pt WHERE pt.%s = %s AND pt.partner_id = %s)"
                .formatted(kind.partnerTable(), kind.shareColumn(), shareIdExpression, partnerIdExpression);
    }

    /**
     * A predicate matching a share that targets a federation group holding the pair, whatever its scope.
     *
     * @param kind                the share kind
     * @param shareIdExpression   the SQL expression yielding the share's key
     * @param partnerIdExpression the SQL expression yielding the partner row
     * @return the predicate
     */
    public static String reachesThroughGroup(
            ShareTargetKind kind, String shareIdExpression, String partnerIdExpression) {
        return """
                EXISTS(SELECT 1 FROM %s gt
                           JOIN federation_partner_group fpg ON fpg.group_id = gt.group_id
                       WHERE gt.%s = %s AND fpg.partner_id = %s)""".formatted(kind.groupTable(), kind.shareColumn(), shareIdExpression, partnerIdExpression);
    }

    /**
     * A {@value #VIA_GROUPS} result column: the uids of the federation groups a share is aimed at that hold the
     * pair with a partner, ordered, as text, also where the share targets the partner directly. Empty for a
     * share for every partner.
     *
     * @param kind                the share kind
     * @param scopeExpression     the SQL expression yielding the share's scope
     * @param shareIdExpression   the SQL expression yielding the share's key
     * @param partnerIdExpression the SQL expression yielding the partner row
     * @return the select expression, aliased
     */
    public static String viaGroups(
            ShareTargetKind kind, String scopeExpression, String shareIdExpression, String partnerIdExpression) {
        return """
                CASE WHEN %s = 'SPECIFIC'
                     THEN ARRAY(SELECT fg.uid::TEXT
                                FROM %s gt
                                    JOIN federation_partner_group fpg ON fpg.group_id = gt.group_id
                                    JOIN federation_group fg ON fg.id = gt.group_id
                                WHERE gt.%s = %s AND fpg.partner_id = %s
                                ORDER BY fg.uid)
                     ELSE ARRAY[]::TEXT[] END AS %s""".formatted(
                        scopeExpression,
                        kind.groupTable(),
                        kind.shareColumn(),
                        shareIdExpression,
                        partnerIdExpression,
                        VIA_GROUPS);
    }

    /**
     * A {@code FROM} source of the group targets of a share kind together with the pairs of one station each
     * targeted group holds: one row per group target and held pair, as {@code gt} (the target row), {@code fpg}
     * (the held pair, {@code fpg.partner_id}) and {@code fg} (the group, {@code fg.uid}). A group holds the pairs
     * of every member station on this instance, so the pairs are limited to the sharing station's own rows. A
     * caller that needs more than the yes or no of {@link #reachesThroughGroup}, such as the grant a lending
     * rule gives each group, reads the reach from it.
     *
     * @param kind              the share kind
     * @param stationExpression the SQL expression yielding the sharing station, e.g. {@code :station_id}
     * @return the join, without the {@code FROM} keyword
     */
    public static String heldGroupTargets(ShareTargetKind kind, String stationExpression) {
        return """
                %s gt
                    JOIN federation_partner_group fpg ON fpg.group_id = gt.group_id
                    JOIN federation_partner fp ON fp.id = fpg.partner_id AND fp.station_id = %s
                    JOIN federation_group fg ON fg.id = gt.group_id""".formatted(kind.groupTable(), stationExpression);
    }

    /**
     * Reads the {@value #VIA_GROUPS} column {@link #viaGroups(ShareTargetKind, String, String, String)} selects.
     *
     * @param row the row
     * @return the group uids, empty where there are none
     * @throws SQLException when the column cannot be read
     */
    public static List<UUID> viaGroups(Row row) throws SQLException {
        var array = row.getArray(VIA_GROUPS);
        if (array == null) return List.of();
        return Arrays.stream((String[]) array.getArray()).map(UUID::fromString).toList();
    }

    /**
     * A predicate matching a partner row one of the given federation groups holds, for the arrangements that
     * belong to the partners a share reaches. The partner rows checked are already the sharing station's own,
     * so no station is needed here.
     *
     * @param partnerIdExpression the SQL expression yielding the partner row
     * @param groupIdsExpression  the SQL expression yielding an integer array of group ids, e.g. {@code :groups}
     * @return the predicate
     */
    public static String heldByAnyOf(String partnerIdExpression, String groupIdsExpression) {
        return "EXISTS(SELECT 1 FROM federation_partner_group fpg WHERE fpg.partner_id = %s AND fpg.group_id = ANY(%s))"
                .formatted(partnerIdExpression, groupIdsExpression);
    }

    /**
     * Replaces the partners a share targets.
     *
     * @param kind       the share kind
     * @param shareId    the share's key
     * @param partnerIds the partner rows, none to name no partner
     */
    public static void replacePartners(ShareTargetKind kind, int shareId, Collection<Integer> partnerIds) {
        query("DELETE FROM %s WHERE %s = :share_id;", kind.partnerTable(), kind.shareColumn())
                .single(call().bind("share_id", shareId))
                .delete();
        for (int partnerId : partnerIds.stream().distinct().toList()) {
            query(
                            "INSERT INTO %s (%s, partner_id) VALUES (:share_id, :partner_id);",
                            kind.partnerTable(), kind.shareColumn())
                    .single(call().bind("share_id", shareId).bind("partner_id", partnerId))
                    .insert();
        }
    }

    /**
     * The partners a share targets, ordered.
     *
     * @param kind    the share kind
     * @param shareId the share's key
     * @return the partner rows
     */
    public static List<Integer> findPartnerIds(ShareTargetKind kind, int shareId) {
        return query(
                        "SELECT partner_id FROM %s WHERE %s = :share_id ORDER BY partner_id;",
                        kind.partnerTable(), kind.shareColumn())
                .single(call().bind("share_id", shareId))
                .map(row -> row.getInt("partner_id"))
                .all();
    }

    /**
     * The rows of one station's pairs the given federation groups hold, the partners a share of that station
     * aimed at those groups reaches.
     *
     * @param stationId the sharing station
     * @param groupIds  the local ids of the groups
     * @return the partner rows, each once
     */
    public static List<Integer> findHeldPartnerIds(int stationId, Collection<Integer> groupIds) {
        if (groupIds.isEmpty()) return List.of();
        return query("""
                SELECT DISTINCT fpg.partner_id
                FROM federation_partner_group fpg
                    JOIN federation_partner fp ON fp.id = fpg.partner_id
                WHERE fpg.group_id = ANY(:groups) AND fp.station_id = :station_id
                ORDER BY fpg.partner_id;""")
                .single(call().bind("groups", List.copyOf(groupIds), PostgreSqlTypes.INTEGER)
                        .bind("station_id", stationId))
                .map(row -> row.getInt("partner_id"))
                .all();
    }

    /**
     * Replaces the federation groups a share targets.
     *
     * @param kind     the share kind
     * @param shareId  the share's key
     * @param groupIds the local ids of the groups, none to name no group
     */
    public static void replaceGroups(ShareTargetKind kind, int shareId, Collection<Integer> groupIds) {
        query("DELETE FROM %s WHERE %s = :share_id;", kind.groupTable(), kind.shareColumn())
                .single(call().bind("share_id", shareId))
                .delete();
        for (int groupId : groupIds.stream().distinct().toList()) {
            query("INSERT INTO %s (%s, group_id) VALUES (:share_id, :group_id);", kind.groupTable(), kind.shareColumn())
                    .single(call().bind("share_id", shareId).bind("group_id", groupId))
                    .insert();
        }
    }

    /**
     * The uids of the federation groups a share targets, ordered.
     *
     * @param kind    the share kind
     * @param shareId the share's key
     * @return the group uids
     */
    public static List<UUID> findGroupUids(ShareTargetKind kind, int shareId) {
        return query("""
                SELECT fg.uid FROM %s gt JOIN federation_group fg ON fg.id = gt.group_id
                WHERE gt.%s = :share_id ORDER BY fg.uid;""", kind.groupTable(), kind.shareColumn())
                .single(call().bind("share_id", shareId))
                .map(row -> row.get("uid", StandardValueConverter.UUID_STRING))
                .all();
    }

    /**
     * The local ids of the federation groups a share targets, ordered.
     *
     * @param kind    the share kind
     * @param shareId the share's key
     * @return the group ids
     */
    public static List<Integer> findGroupIds(ShareTargetKind kind, int shareId) {
        return query(
                        "SELECT group_id FROM %s WHERE %s = :share_id ORDER BY group_id;",
                        kind.groupTable(), kind.shareColumn())
                .single(call().bind("share_id", shareId))
                .map(row -> row.getInt("group_id"))
                .all();
    }
}
