/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.federationgroup.entity.GroupBan;
import dev.chojo.ember.feature.federationgroup.entity.GroupExclusion;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.util.sql.SqlSupport;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * Who belongs to a federation group: its member stations, the pairs members do not want, and on the host the
 * stations removed from it.
 */
@Singleton
public class GroupMembershipRepository {
    private static final String MEMBER_COLUMNS = """
            group_id, station_uid, remote_host, station_name, station_public_key, role, joined_at, \
            membership_signature, last_seen_at""";
    private static final String EXCLUSION_COLUMNS = "group_id, station_uid, excluded_station_uid, created_at";
    private static final String BAN_COLUMNS = "group_id, station_uid, station_name, banned_by, created_at";

    /**
     * A member station as it is written.
     *
     * @param stationUid          the station
     * @param remoteHost          where its instance is reached, or {@code null} when it lives here
     * @param stationName         its name
     * @param stationPublicKey    its federation key
     * @param role                what it may do in the group
     * @param joinedAt            when it joined
     * @param membershipSignature its signature over the group uid, its uid and its key
     */
    public record NewMember(
            UUID stationUid,
            @Nullable String remoteHost,
            String stationName,
            String stationPublicKey,
            GroupRole role,
            Instant joinedAt,
            String membershipSignature) {}

    /**
     * The members of a group, managers first, then by name.
     *
     * @param groupId the group
     * @return its members
     */
    public List<GroupMember> findMembers(int groupId) {
        return query("""
                SELECT %s FROM federation_group_member
                WHERE group_id = :group_id
                ORDER BY role = 'MANAGER' DESC, lower(station_name), station_uid;""", MEMBER_COLUMNS)
                .single(call().bind("group_id", groupId))
                .map(GroupMember.map())
                .all();
    }

    /**
     * One member of a group.
     *
     * @param groupId    the group
     * @param stationUid the station
     * @return the membership, or empty when the station is no member
     */
    public Optional<GroupMember> findMember(int groupId, UUID stationUid) {
        return query("""
                SELECT %s FROM federation_group_member
                WHERE group_id = :group_id AND station_uid = :station_uid::UUID;""", MEMBER_COLUMNS)
                .single(call().bind("group_id", groupId).bind("station_uid", stationUid, UUID_STRING))
                .map(GroupMember.map())
                .first();
    }

    /**
     * Writes a member, or replaces what is known of it.
     *
     * @param groupId the group
     * @param member  the member
     */
    public void saveMember(int groupId, NewMember member) {
        query("""
                INSERT INTO federation_group_member(group_id, station_uid, remote_host, station_name,
                                                    station_public_key, role, joined_at, membership_signature)
                VALUES (:group_id, :station_uid::UUID, :remote_host, :station_name, :station_public_key, :role,
                        :joined_at, :membership_signature)
                ON CONFLICT (group_id, station_uid) DO UPDATE
                SET remote_host          = excluded.remote_host,
                    station_name         = excluded.station_name,
                    station_public_key   = excluded.station_public_key,
                    role                 = excluded.role,
                    joined_at            = excluded.joined_at,
                    membership_signature = excluded.membership_signature;""")
                .single(call().bind("group_id", groupId)
                        .bind("station_uid", member.stationUid(), UUID_STRING)
                        .bind("remote_host", member.remoteHost())
                        .bind("station_name", member.stationName())
                        .bind("station_public_key", member.stationPublicKey())
                        .bind("role", member.role())
                        .bind("joined_at", member.joinedAt(), INSTANT_TIMESTAMP)
                        .bind("membership_signature", member.membershipSignature()))
                .insert();
    }

    /**
     * Makes the members of a group the given ones: those missing are removed, the others written. This is how
     * a member instance takes over a roster. It runs as one transaction, or joins the caller's.
     *
     * @param groupId the group
     * @param members every member of the roster
     */
    public void replaceMembers(int groupId, List<NewMember> members) {
        Transactions.run(() -> replaceMembersNow(groupId, members));
    }

    private void replaceMembersNow(int groupId, List<NewMember> members) {
        query("""
                DELETE FROM federation_group_member
                WHERE group_id = :group_id AND NOT (station_uid::TEXT = ANY(:station_uids));""")
                .single(call().bind("group_id", groupId)
                        .bind(
                                "station_uids",
                                members.stream()
                                        .map(member -> member.stationUid().toString())
                                        .toList(),
                                PostgreSqlTypes.TEXT))
                .delete();
        members.forEach(member -> saveMember(groupId, member));
    }

    /**
     * Removes a member from a group.
     *
     * @param groupId    the group
     * @param stationUid the station
     * @return true when it was a member
     */
    public boolean removeMember(int groupId, UUID stationUid) {
        return query("""
                DELETE FROM federation_group_member
                WHERE group_id = :group_id AND station_uid = :station_uid::UUID;""")
                .single(call().bind("group_id", groupId).bind("station_uid", stationUid, UUID_STRING))
                .delete()
                .changed();
    }

    /**
     * Changes what a member may do in the group.
     *
     * @param groupId    the group
     * @param stationUid the member
     * @param role       its new role
     * @return true when it was a member
     */
    public boolean setRole(int groupId, UUID stationUid, GroupRole role) {
        return query("""
                UPDATE federation_group_member SET role = :role
                WHERE group_id = :group_id AND station_uid = :station_uid::UUID;""")
                .single(call().bind("group_id", groupId)
                        .bind("station_uid", stationUid, UUID_STRING)
                        .bind("role", role))
                .update()
                .changed();
    }

    /**
     * Notes on the host that the members living on one instance were just heard from.
     *
     * @param groupId    the group
     * @param remoteHost the instance, or {@code null} for the members living here
     */
    public void markSeen(int groupId, @Nullable String remoteHost) {
        query("""
                UPDATE federation_group_member SET last_seen_at = now()
                WHERE group_id = :group_id AND remote_host IS NOT DISTINCT FROM :remote_host;""")
                .single(call().bind("group_id", groupId).bind("remote_host", remoteHost))
                .update();
    }

    /**
     * The members of a group living on another instance that was last heard from before the given moment.
     *
     * @param groupId    the group
     * @param seenBefore the moment a member counts as gone
     * @return the members unseen since then
     */
    public List<GroupMember> findUnseenSince(int groupId, Instant seenBefore) {
        return query("""
                SELECT %s FROM federation_group_member
                WHERE group_id = :group_id AND remote_host IS NOT NULL AND last_seen_at < :before
                ORDER BY last_seen_at;""", MEMBER_COLUMNS)
                .single(call().bind("group_id", groupId).bind("before", seenBefore, INSTANT_TIMESTAMP))
                .map(GroupMember.map())
                .all();
    }

    /**
     * How many stations a group has.
     *
     * @param groupId the group
     * @return the number of members
     */
    public int countMembers(int groupId) {
        return SqlSupport.count(
                "SELECT count(*) FROM federation_group_member WHERE group_id = :group_id;",
                call().bind("group_id", groupId));
    }

    /**
     * How many groups a station is a member of.
     *
     * @param stationUid the station
     * @return the number of its groups
     */
    public int countGroupsOf(UUID stationUid) {
        return SqlSupport.count(
                "SELECT count(*) FROM federation_group_member WHERE station_uid = :station_uid::UUID;",
                call().bind("station_uid", stationUid, UUID_STRING));
    }

    /**
     * The "not paired" marks in a group.
     *
     * @param groupId the group
     * @return every mark
     */
    public List<GroupExclusion> findExclusions(int groupId) {
        return query("""
                SELECT %s FROM federation_group_exclusion
                WHERE group_id = :group_id
                ORDER BY created_at, station_uid, excluded_station_uid;""", EXCLUSION_COLUMNS)
                .single(call().bind("group_id", groupId))
                .map(GroupExclusion.map())
                .all();
    }

    /**
     * Sets a member's mark that it does not want a pair with another member.
     *
     * @param groupId            the group
     * @param stationUid         the member setting it
     * @param excludedStationUid the member it does not want
     * @return true when the mark is new
     */
    public boolean addExclusion(int groupId, UUID stationUid, UUID excludedStationUid) {
        return query("""
                INSERT INTO federation_group_exclusion(group_id, station_uid, excluded_station_uid)
                VALUES (:group_id, :station_uid::UUID, :excluded_station_uid::UUID)
                ON CONFLICT DO NOTHING;""")
                .single(call().bind("group_id", groupId)
                        .bind("station_uid", stationUid, UUID_STRING)
                        .bind("excluded_station_uid", excludedStationUid, UUID_STRING))
                .insert()
                .changed();
    }

    /**
     * Takes a member's mark back.
     *
     * @param groupId            the group
     * @param stationUid         the member that set it
     * @param excludedStationUid the member it named
     * @return true when there was such a mark
     */
    public boolean removeExclusion(int groupId, UUID stationUid, UUID excludedStationUid) {
        return query("""
                DELETE FROM federation_group_exclusion
                WHERE group_id = :group_id AND station_uid = :station_uid::UUID
                  AND excluded_station_uid = :excluded_station_uid::UUID;""")
                .single(call().bind("group_id", groupId)
                        .bind("station_uid", stationUid, UUID_STRING)
                        .bind("excluded_station_uid", excludedStationUid, UUID_STRING))
                .delete()
                .changed();
    }

    /**
     * Removes every mark a station set or is named in, once it left the group.
     *
     * @param groupId    the group
     * @param stationUid the station
     */
    public void removeExclusionsOf(int groupId, UUID stationUid) {
        query("""
                DELETE FROM federation_group_exclusion
                WHERE group_id = :group_id
                  AND (station_uid = :station_uid::UUID OR excluded_station_uid = :station_uid::UUID);""")
                .single(call().bind("group_id", groupId).bind("station_uid", stationUid, UUID_STRING))
                .delete();
    }

    /**
     * Makes the marks of a group the given ones, as a roster carries them. It runs as one transaction, or joins
     * the caller's.
     *
     * @param groupId    the group
     * @param exclusions every mark of the roster
     */
    public void replaceExclusions(int groupId, List<GroupExclusion> exclusions) {
        Transactions.run(() -> replaceExclusionsNow(groupId, exclusions));
    }

    private void replaceExclusionsNow(int groupId, List<GroupExclusion> exclusions) {
        query("DELETE FROM federation_group_exclusion WHERE group_id = :group_id;")
                .single(call().bind("group_id", groupId))
                .delete();
        exclusions.forEach(exclusion -> addExclusion(groupId, exclusion.stationUid(), exclusion.excludedStationUid()));
    }

    /**
     * The stations removed from a group, the latest first.
     *
     * @param groupId the group
     * @return its bans
     */
    public List<GroupBan> findBans(int groupId) {
        return query("""
                SELECT %s FROM federation_group_ban
                WHERE group_id = :group_id
                ORDER BY created_at DESC;""", BAN_COLUMNS)
                .single(call().bind("group_id", groupId))
                .map(GroupBan.map())
                .all();
    }

    /**
     * Whether a station was removed from a group and not let back.
     *
     * @param groupId    the group
     * @param stationUid the station
     * @return true while it is banned
     */
    public boolean isBanned(int groupId, UUID stationUid) {
        return SqlSupport.exists("""
                SELECT 1 FROM federation_group_ban
                WHERE group_id = :group_id AND station_uid = :station_uid::UUID;""", call().bind("group_id", groupId).bind("station_uid", stationUid, UUID_STRING));
    }

    /**
     * Bans a station removed from a group.
     *
     * @param groupId     the group
     * @param stationUid  the removed station
     * @param stationName its name
     * @param bannedBy    the manager station that removed it
     */
    public void ban(int groupId, UUID stationUid, String stationName, UUID bannedBy) {
        query("""
                INSERT INTO federation_group_ban(group_id, station_uid, station_name, banned_by)
                VALUES (:group_id, :station_uid::UUID, :station_name, :banned_by::UUID)
                ON CONFLICT DO NOTHING;""")
                .single(call().bind("group_id", groupId)
                        .bind("station_uid", stationUid, UUID_STRING)
                        .bind("station_name", stationName)
                        .bind("banned_by", bannedBy, UUID_STRING))
                .insert();
    }

    /**
     * Lets a removed station back: it may ask again and use invites.
     *
     * @param groupId    the group
     * @param stationUid the station
     * @return true when it was banned
     */
    public boolean liftBan(int groupId, UUID stationUid) {
        return query("""
                DELETE FROM federation_group_ban
                WHERE group_id = :group_id AND station_uid = :station_uid::UUID;""")
                .single(call().bind("group_id", groupId).bind("station_uid", stationUid, UUID_STRING))
                .delete()
                .changed();
    }

    /**
     * Removes every ban of a group, once another instance hosts it.
     *
     * @param groupId the group
     */
    public void deleteBansOf(int groupId) {
        query("DELETE FROM federation_group_ban WHERE group_id = :group_id;")
                .single(call().bind("group_id", groupId))
                .delete();
    }

    /**
     * Changes where a member's instance is reached, after the station moved.
     *
     * @param groupId    the group
     * @param stationUid the member
     * @param remoteHost where its instance is reached now, or {@code null} when it lives here now
     * @return true when it was a member
     */
    public boolean moveMember(int groupId, UUID stationUid, @Nullable String remoteHost) {
        return query("""
                UPDATE federation_group_member SET remote_host = :remote_host, last_seen_at = now()
                WHERE group_id = :group_id AND station_uid = :station_uid::UUID;""")
                .single(call().bind("group_id", groupId)
                        .bind("station_uid", stationUid, UUID_STRING)
                        .bind("remote_host", remoteHost))
                .update()
                .changed();
    }
}
