/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.share;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.api.refusal.FederationRefusal;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * The federation groups a station shares with.
 *
 * <p>Routes and their callers address a group by its uid, the one identifier that is the same on every
 * instance and the one served items carry in their {@code viaGroups}. Target tables keep the local id, so
 * that a group going here takes its targets with it. A station may only aim a share at groups it is a member
 * of: any other would aim content at stations it has no pairs with.
 *
 * <p>A station that leaves a group keeps the group among the targets of its shares until {@link #forget}
 * takes them off. Saving such a share again with the targets it reads back drops the group rather than
 * refusing the whole save.
 */
@Singleton
public class ShareGroupTargets {

    /**
     * The local ids of the groups a station aims a share at, each checked to have the station as a member. A
     * group the share already targets and the station has left since is dropped instead of refused, so the
     * targets a share reads back can always be saved again.
     *
     * @param stationId the station sharing
     * @param groupUids the groups it shares with, {@code null} or empty for none
     * @param stored    the groups the share targets now, empty for a new share
     * @return the local group ids, each once, in the order given
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the station is no member of a group it chose
     *                                                     that the share did not target already
     */
    public List<Integer> resolve(int stationId, @Nullable Collection<UUID> groupUids, Collection<UUID> stored) {
        return List.copyOf(resolveByUid(stationId, groupUids, stored).values());
    }

    /**
     * The same as {@link #resolve(int, Collection, Collection)}, keyed by the uid each local id belongs to, for
     * a caller that keeps something per group.
     *
     * @param stationId the station sharing
     * @param groupUids the groups it shares with, {@code null} or empty for none
     * @param stored    the groups the share targets now, empty for a new share
     * @return the local group ids by uid, in the order given
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the station is no member of a group it chose
     *                                                     that the share did not target already
     */
    public Map<UUID, Integer> resolveByUid(
            int stationId, @Nullable Collection<UUID> groupUids, Collection<UUID> stored) {
        if (groupUids == null || groupUids.isEmpty()) return Map.of();
        var distinct = groupUids.stream().distinct().toList();
        Map<UUID, Integer> joined = new HashMap<>();
        query("""
                SELECT g.id, g.uid
                FROM federation_group g
                    JOIN federation_group_member m ON m.group_id = g.id AND m.remote_host IS NULL
                    JOIN station s ON s.uid = m.station_uid
                WHERE s.id = :station_id
                  AND g.uid::TEXT = ANY(:uids);""")
                .single(call().bind("station_id", stationId)
                        .bind("uids", distinct.stream().map(UUID::toString).toList(), PostgreSqlTypes.TEXT))
                .map(row -> Map.entry(UUID.fromString(row.getString("uid")), row.getInt("id")))
                .all()
                .forEach(entry -> joined.put(entry.getKey(), entry.getValue()));
        var ids = new LinkedHashMap<UUID, Integer>();
        for (UUID uid : distinct) {
            Integer id = joined.get(uid);
            if (id != null) ids.put(uid, id);
            else if (!stored.contains(uid)) throw FederationRefusal.SHARE_GROUP_NOT_JOINED.raise();
        }
        return ids;
    }

    /**
     * Takes a group off every share of one station, of every kind, as when the station leaves the group. The
     * shares stay with their other targets; a station that joins again aims them at the group anew.
     *
     * @param stationId the station
     * @param groupId   the local id of the group
     * @return how many targets were taken off
     */
    public int forget(int stationId, int groupId) {
        int removed = 0;
        for (var kind : ShareTargetKind.values()) {
            removed += query(
                            "DELETE FROM %s WHERE group_id = :group_id AND %s IN (%s);",
                            kind.groupTable(), kind.shareColumn(), kind.sharesOfStation())
                    .single(call().bind("group_id", groupId).bind("station_id", stationId))
                    .delete()
                    .rows();
        }
        return removed;
    }
}
