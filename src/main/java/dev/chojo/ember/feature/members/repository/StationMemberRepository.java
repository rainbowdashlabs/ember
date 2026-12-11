/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.repository;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.api.MemberIdentity;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.cluster.entity.StationKind;
import dev.chojo.ember.feature.members.entity.MemberCompletion;
import dev.chojo.ember.feature.members.entity.Permission;
import dev.chojo.ember.feature.members.entity.RichMember;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.util.sql.MemberNameSql;
import dev.chojo.ember.util.sql.PermissionHolderSql;
import dev.chojo.ember.util.sql.SqlSupport;
import dev.chojo.ember.util.sql.WhereBuilder;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * Repository for station members, their roles, manager relations, and avatars.
 */
@Singleton
public class StationMemberRepository {
    private static final String STATION_MEMBER_COLUMNS = StationMember.COLUMNS;

    private static final String PRIMARY_TAG_NAME_SUBQUERY = """
            (SELECT ut.name FROM user_tag_entry ute JOIN user_tag ut ON ut.id = ute.tag_id
             WHERE ute.member_id = sm.id AND ut.visibility = 'BADGE'
             ORDER BY ut.position DESC LIMIT 1)""";
    private static final String PRIMARY_TAG_COLOR_SUBQUERY = """
            (SELECT ut.color FROM user_tag_entry ute JOIN user_tag ut ON ut.id = ute.tag_id
             WHERE ute.member_id = sm.id AND ut.visibility = 'BADGE'
             ORDER BY ut.position DESC LIMIT 1)""";
    private static final String PRIMARY_GROUP_COLOR_SUBQUERY = """
            (SELECT mg.color FROM member_group_entry mge JOIN member_group mg ON mg.id = mge.group_id
             WHERE mge.member_id = sm.id AND mg.color IS NOT NULL AND mg.color <> ''
             ORDER BY mg.position DESC LIMIT 1)""";
    private static final String PICKER_MEMBER_COLUMNS = """
            sm.uid AS member_uid,
            a.uid AS account_uid,
            %s AS display_name,
            sm.user_type,
            %s AS name_color,
            %s AS display_tag,
            %s AS display_tag_color,
            sm.join_date AS join_date""".formatted(
                    MemberNameSql.ofMember("sm", "a"),
                    PRIMARY_GROUP_COLOR_SUBQUERY,
                    PRIMARY_TAG_NAME_SUBQUERY,
                    PRIMARY_TAG_COLOR_SUBQUERY);

    /**
     * Reads the UUID of an internal member ID.
     */
    public Optional<UUID> selectUid(int memberId) {
        return query("SELECT uid FROM station_member WHERE id = :id;")
                .single(call().bind("id", memberId))
                .map(row -> row.get("uid", StandardValueConverter.UUID_STRING))
                .first();
    }

    /**
     * Reads the internal ID of a member UUID within a station.
     */
    public Optional<Integer> selectId(int stationId, UUID memberUid) {
        return query("SELECT id FROM station_member WHERE station_id = :station_id AND uid = :uid::UUID;")
                .single(call().bind("station_id", stationId).bind("uid", memberUid, StandardValueConverter.UUID_STRING))
                .map(row -> row.getInt("id"))
                .first();
    }

    /**
     * Resolves a member ID to a full MemberIdentity (station UID + member UID).
     */
    public MemberIdentity resolveIdentity(int memberId) {
        return query(
                        "SELECT sm.uid AS member_uid, s.uid AS station_uid FROM station_member sm JOIN station s ON s.id = sm.station_id WHERE sm.id = :id;")
                .single(call().bind("id", memberId))
                .map(row -> new MemberIdentity(
                        row.get("station_uid", StandardValueConverter.UUID_STRING),
                        row.get("member_uid", StandardValueConverter.UUID_STRING)))
                .first()
                .orElse(null);
    }

    /**
     * Finds a station member by its identifier.
     */
    public Optional<StationMember> findById(int id) {
        return SqlSupport.findById("station_member", STATION_MEMBER_COLUMNS, id, StationMember.map());
    }

    /**
     * A current member of a station: one who belongs to it and has not left it.
     *
     * @param stationId the station
     * @param memberId  the member
     * @return the member, or empty where they are of another station, have left or do not exist
     */
    public Optional<StationMember> findCurrentAt(int stationId, int memberId) {
        return query("""
                SELECT %s FROM station_member
                WHERE id = :id AND station_id = :station_id AND NOT former;""", STATION_MEMBER_COLUMNS)
                .single(call().bind("id", memberId).bind("station_id", stationId))
                .map(StationMember.map())
                .first();
    }

    /**
     * The name a member is shown by, for a line that names whoever did something.
     *
     * @param id       the member
     * @param fallback what to show where the member no longer exists
     * @return the member's display name, or the fallback
     */
    public String displayNameOr(int id, String fallback) {
        return findById(id).map(StationMember::displayName).orElse(fallback);
    }

    /**
     * Finds the station members with the given identifiers in one round trip, for a list that would
     * otherwise read them one row at a time. Identifiers that no longer resolve are simply absent.
     */
    public List<StationMember> findByIds(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        return query("""
                SELECT %s FROM station_member WHERE id = ANY(:ids);""", STATION_MEMBER_COLUMNS)
                .single(call().bind("ids", ids, PostgreSqlTypes.INTEGER))
                .map(StationMember.map())
                .all();
    }

    /**
     * Finds a station member by its UUID within a station.
     */
    public Optional<StationMember> findByUid(int stationId, UUID uid) {
        return query("""
                SELECT %s FROM station_member WHERE station_id = :station_id AND uid = :uid::uuid;""", STATION_MEMBER_COLUMNS)
                .single(call().bind("station_id", stationId).bind("uid", uid, StandardValueConverter.UUID_STRING))
                .map(StationMember.map())
                .first();
    }

    /**
     * Finds all station memberships for an account across all stations.
     */
    public List<StationMember> findAllByAccountId(int accountId) {
        return query("""
                SELECT %s FROM station_member WHERE account_id = :account_id;""", STATION_MEMBER_COLUMNS)
                .single(call().bind("account_id", accountId))
                .map(StationMember.map())
                .all();
    }

    /**
     * Finds a member by their station and account combination.
     */
    public Optional<StationMember> findByStationAndAccount(int stationId, int accountId) {
        return query("""
                SELECT %s FROM station_member WHERE station_id = :station_id AND account_id = :account_id;""", STATION_MEMBER_COLUMNS)
                .single(call().bind("station_id", stationId).bind("account_id", accountId))
                .map(StationMember.map())
                .first();
    }

    /**
     * Finds a member of a station by the name on their account, ignoring case and outer spaces.
     *
     * <p>What an import falls back on when a row carries no address. Two people of that name at one
     * station cannot be distinguished by anything the row holds, so the first is answered and the row is
     * taken to be about somebody already here: importing the same list twice should leave one of
     * each, and inventing a second Max Müller because the list came round again is the worse mistake.
     *
     * <p>Former members count. Somebody who left is still recorded, and an import that overlooked
     * them would put a second row next to the first.
     *
     * @param stationId the station
     * @param firstName the given name as the row spells it
     * @param lastName  the surname as the row spells it
     * @return the member, or empty when nobody of that name is here
     */
    public Optional<StationMember> findByStationAndName(int stationId, String firstName, String lastName) {
        return query("""
                SELECT %s FROM station_member sm
                JOIN account a ON a.id = sm.account_id
                WHERE sm.station_id = :station_id
                  AND lower(btrim(a.first_name)) = lower(btrim(:first_name))
                  AND lower(btrim(a.last_name)) = lower(btrim(:last_name))
                ORDER BY sm.id;""", SqlSupport.alias("sm", STATION_MEMBER_COLUMNS))
                .single(call().bind("station_id", stationId)
                        .bind("first_name", firstName)
                        .bind("last_name", lastName))
                .map(StationMember.map())
                .first();
    }

    /**
     * Find active (non-former) members of a station.
     */
    public List<StationMember> findByStation(int stationId) {
        return findByStation(stationId, false);
    }

    /**
     * Finds members of a station, optionally including former members.
     *
     * @param stationId     the station identifier
     * @param includeFormer whether to include former members
     * @return the list of matching members
     */
    public List<StationMember> findByStation(int stationId, boolean includeFormer) {
        return query("""
                SELECT %s FROM station_member WHERE station_id = :station_id AND (former = FALSE OR :include_former);""", STATION_MEMBER_COLUMNS)
                .single(call().bind("station_id", stationId).bind("include_former", includeFormer))
                .map(StationMember.map())
                .all();
    }

    /**
     * How many current members each of the given stations has, in one query.
     *
     * @param stationIds the stations
     * @return the count by station id; a station without current members is left out
     */
    public Map<Integer, Integer> countCurrent(Collection<Integer> stationIds) {
        if (stationIds.isEmpty()) return Map.of();
        Map<Integer, Integer> counts = new HashMap<>();
        query("""
                SELECT station_id, count(*) AS members
                FROM station_member
                WHERE station_id = ANY(:station_ids) AND former = FALSE
                GROUP BY station_id;""")
                .single(call().bind("station_ids", List.copyOf(stationIds), PostgreSqlTypes.INTEGER))
                .map(row -> Map.entry(row.getInt("station_id"), row.getInt("members")))
                .all()
                .forEach(entry -> counts.put(entry.getKey(), entry.getValue()));
        return counts;
    }

    /**
     * Finds members of a station with all associated data (roles, groups, tags, profile values and
     * whether their profile is complete) aggregated in a single query. Avoids N+1 queries when loading
     * the member list.
     *
     * @param stationId     the station identifier
     * @param includeFormer whether to include former members
     * @return the list of rich members
     */
    public List<RichMember> findRichMembers(int stationId, boolean includeFormer) {
        return query("""
                SELECT sm.id, sm.station_id, sm.uid, sm.account_id, sm.former, sm.user_type, sm.join_date,
                       (SELECT s.uid FROM station s WHERE s.id = sm.station_id) AS station_uid,
                       %s AS name,
                       coalesce(a.first_name, sm.display_name, '') AS first_name,
                       coalesce(a.last_name, '') AS last_name,
                       sm.nickname,
                       coalesce(a.email, '') AS email,
                       (a.id IS NOT NULL AND a.setup_completed_at IS NULL
                            AND NOT EXISTS (SELECT 1 FROM account_credential ac
                                            WHERE ac.account_id = a.id
                                              AND ac.force_password_change = FALSE)) AS account_setup_pending,
                       (SELECT max(at.expires_at) FROM account_token at WHERE at.account_id = a.id AND at.token_type = 'SET_PASSWORD') AS setup_mail_expires_at,
                       CASE
                           WHEN a.email IS NOT NULL AND a.email <> '' AND lower(a.email) NOT LIKE '%%.local'
                               THEN 'SELF'
                           WHEN EXISTS (SELECT 1
                                        FROM member_manager mm
                                        JOIN station_member mgr ON mgr.id = mm.manager_id
                                        JOIN account ma ON ma.id = mgr.account_id
                                        WHERE mm.managed_id = sm.id
                                          AND ma.email IS NOT NULL AND ma.email <> ''
                                          AND lower(ma.email) NOT LIKE '%%.local')
                               THEN 'GUARDIANS'
                           ELSE 'NOBODY'
                       END AS mail_reaches,
                       coalesce((SELECT json_agg(sp.name) FROM station_member_permission smp JOIN station_permission sp ON sp.id = smp.permission_id WHERE smp.member_id = sm.id), '[]'::JSON)::TEXT AS roles,
                       coalesce((SELECT json_agg(json_build_object('id', mg.id, 'name', mg.name)) FROM member_group_entry mge JOIN member_group mg ON mg.id = mge.group_id WHERE mge.member_id = sm.id), '[]'::JSON)::TEXT AS groups,
                       coalesce((SELECT json_agg(json_build_object('id', ut.id, 'name', ut.name, 'visibility', ut.visibility)) FROM user_tag_entry ute JOIN user_tag ut ON ut.id = ute.tag_id WHERE ute.member_id = sm.id), '[]'::JSON)::TEXT AS tags,
                       coalesce((SELECT json_object_agg(pfv.field_id, pfv.value) FROM profile_field_value pfv WHERE pfv.member_id = sm.id), '{}'::JSON)::TEXT AS profile_values,
                       NOT %s AS profile_complete
                FROM station_member sm
                LEFT JOIN account a ON a.id = sm.account_id
                WHERE sm.station_id = :station_id AND (sm.former = FALSE OR :include_former)
                ORDER BY %s;""".formatted(
                                MemberNameSql.identifiedOfMember("sm", "a"),
                                ProfileCompletenessSql.incomplete("sm"),
                                MemberNameSql.order("sm", "a")))
                .single(call().bind("station_id", stationId).bind("include_former", includeFormer))
                .map(RichMember.map())
                .all();
    }

    /**
     * Members across every station of one cluster, for the people who look after all of them at once.
     *
     * <p>One query rather than a loop over the stations: a cluster manager browsing thirty stations should
     * not cost thirty round trips, and the paging has to be over the whole set to mean anything.
     *
     * @param clusterId   the cluster whose stations to search
     * @param search      a name or email fragment, or {@code null} for everybody
     * @param stationId   narrow to one station, or {@code null} for all of them
     * @param userType    narrow to one user type, or {@code null} for all
     * @param includeFormer whether people who have left are listed too
     * @param limit       page size
     * @param offset      how many to skip
     * @return the members, with the station each belongs to
     */
    public List<ClusterMemberRow> findClusterMembers(
            int clusterId,
            @Nullable String search,
            @Nullable Integer stationId,
            @Nullable StationUserType userType,
            boolean includeFormer,
            int limit,
            int offset) {
        return query("""
                SELECT sm.id, sm.uid, sm.station_id, s.uid AS station_uid, s.name AS station_name,
                       sm.former, sm.user_type, sm.join_date,
                       %s AS name,
                       coalesce(a.first_name, sm.display_name, '') AS first_name,
                       coalesce(a.last_name, '') AS last_name,
                       coalesce(a.email, '') AS email,
                       (s.owner_member_id = sm.id) AS station_owner,
                       coalesce((SELECT string_agg(DISTINCT s2.name, ', ' ORDER BY s2.name)
                                 FROM station_member sm2
                                 JOIN station s2 ON s2.id = sm2.station_id
                                 WHERE s2.cluster_id = :cluster_id
                                   AND s2.station_kind = :kind
                                   AND sm2.account_id IS NOT NULL
                                   AND sm2.account_id = sm.account_id
                                   AND (sm2.former = FALSE OR :include_former)), s.name) AS station_names
                FROM station_member sm
                JOIN station s ON s.id = sm.station_id
                LEFT JOIN account a ON a.id = sm.account_id
                WHERE s.cluster_id = :cluster_id
                  AND s.station_kind = :kind
                  AND (:station_id::int IS NULL OR sm.station_id = :station_id)
                  AND (:user_type::text IS NULL OR sm.user_type = :user_type)
                  AND (sm.former = FALSE OR :include_former)
                  AND (:search::text IS NULL
                       OR %s ILIKE '%%' || :search || '%%'
                       OR coalesce(a.email, '') ILIKE '%%' || :search || '%%')
                ORDER BY s.name, name
                LIMIT :limit OFFSET :offset;""".formatted(
                                MemberNameSql.identifiedOfMember("sm", "a"), MemberNameSql.ofMemberOrBlank("sm", "a")))
                .single(call().bind("cluster_id", clusterId)
                        .bind("kind", StationKind.REGULAR)
                        .bind("station_id", stationId)
                        .bind("user_type", userType != null ? userType.name() : null)
                        .bind("include_former", includeFormer)
                        .bind("search", search != null && !search.isBlank() ? search.trim() : null)
                        .bind("limit", limit)
                        .bind("offset", offset))
                .map(ClusterMemberRow.map())
                .all();
    }

    /**
     * How many members that same search would find, for the paging.
     */
    public int countClusterMembers(
            int clusterId,
            @Nullable String search,
            @Nullable Integer stationId,
            @Nullable StationUserType userType,
            boolean includeFormer) {
        return SqlSupport.count(
                """
                SELECT count(*) AS cnt
                FROM station_member sm
                JOIN station s ON s.id = sm.station_id
                LEFT JOIN account a ON a.id = sm.account_id
                WHERE s.cluster_id = :cluster_id
                  AND s.station_kind = :kind
                  AND (:station_id::int IS NULL OR sm.station_id = :station_id)
                  AND (:user_type::text IS NULL OR sm.user_type = :user_type)
                  AND (sm.former = FALSE OR :include_former)
                  AND (:search::text IS NULL
                       OR %s ILIKE '%%' || :search || '%%'
                       OR coalesce(a.email, '') ILIKE '%%' || :search || '%%');""".formatted(MemberNameSql.ofMemberOrBlank("sm", "a")),
                call().bind("cluster_id", clusterId)
                        .bind("kind", StationKind.REGULAR)
                        .bind("station_id", stationId)
                        .bind("user_type", userType != null ? userType.name() : null)
                        .bind("include_former", includeFormer)
                        .bind("search", search != null && !search.isBlank() ? search.trim() : null));
    }

    /**
     * One member as a cluster manager sees them: who they are, and which station they belong to.
     *
     * @param stationOwner whether they are their station's owner, which a cluster manager may not touch
     * @param stationNames every station of this association the person behind the row belongs to, because
     *                     the search returns one row per membership and somebody at two stations is
     *                     otherwise two rows that never show they are the same person
     */
    public record ClusterMemberRow(
            int id,
            UUID uid,
            int stationId,
            UUID stationUid,
            String stationName,
            boolean former,
            StationUserType userType,
            LocalDate joinDate,
            String name,
            String email,
            boolean stationOwner,
            String stationNames) {
        public static RowMapping<ClusterMemberRow> map() {
            return row -> new ClusterMemberRow(
                    row.getInt("id"),
                    row.get("uid", StandardValueConverter.UUID_STRING),
                    row.getInt("station_id"),
                    row.get("station_uid", StandardValueConverter.UUID_STRING),
                    row.getString("station_name"),
                    row.getBoolean("former"),
                    row.getEnum("user_type", StationUserType.class),
                    row.getObject("join_date", LocalDate.class),
                    row.getString("name"),
                    row.getString("email"),
                    row.getBoolean("station_owner"),
                    row.getString("station_names"));
        }
    }

    /**
     * Finds active members of a station for autocomplete, returning only id and display name.
     *
     * @param stationId  the station identifier
     * @param stationUid the UUID of that station, stamped onto every completion
     * @return list of member completion entries
     */
    public List<MemberCompletion> findCompletions(int stationId, UUID stationUid) {
        return query("""
                        SELECT sm.id, sm.uid, %s AS display_name
                        FROM station_member sm
                        LEFT JOIN account a ON sm.account_id = a.id
                        WHERE sm.station_id = :station_id AND sm.former = FALSE
                        ORDER BY display_name;""".formatted(MemberNameSql.ofMember("sm", "a")))
                .single(call().bind("station_id", stationId))
                .map(row -> new MemberCompletion(
                        row.getInt("id"),
                        row.getString("display_name"),
                        stationUid,
                        row.get("uid", StandardValueConverter.UUID_STRING),
                        null,
                        null,
                        null))
                .all();
    }

    /**
     * Page-editor picker: case-insensitive substring search on the resolved display name with a
     * small cap. Empty {@code search} returns the most recently joined active members so the
     * picker has something to show on first focus. Returns active members only (former excluded).
     */
    public List<PickerMember> searchForPicker(int stationId, @Nullable String search, int limit) {
        boolean hasSearch = search != null && !search.isBlank();
        String order = hasSearch ? "display_name" : "sm.join_date DESC";
        var where = WhereBuilder.create()
                .like("AND LOWER(COALESCE(a.full_name, sm.display_name, '')) LIKE :q", "q", search);
        return query("""
                SELECT %s
                FROM station_member sm
                LEFT JOIN account a ON sm.account_id = a.id
                WHERE sm.station_id = :station_id AND sm.former = FALSE
                  %s
                ORDER BY %s
                LIMIT :limit;""", PICKER_MEMBER_COLUMNS, where.fragment(), order)
                .single(where.apply(call().bind("station_id", stationId).bind("limit", limit)))
                .map(PickerMember.map())
                .all();
    }

    /**
     * Single-lookup variant of {@link #searchForPicker} used to resolve a stored {@code memberUid}
     * back to its picker shape. Scoped to the same station and active-only predicate so editors
     * cannot accidentally reveal former-member rows by guessing a UUID.
     */
    public Optional<PickerMember> findPickerByUid(int stationId, UUID memberUid) {
        return query("""
                SELECT %s
                FROM station_member sm
                LEFT JOIN account a ON sm.account_id = a.id
                WHERE sm.station_id = :station_id
                  AND sm.uid = :uid::UUID
                  AND sm.former = FALSE;""", PICKER_MEMBER_COLUMNS)
                .single(call().bind("station_id", stationId).bind("uid", memberUid, StandardValueConverter.UUID_STRING))
                .map(PickerMember.map())
                .first();
    }

    /**
     * Active members of the given group, ordered by the membership's stored sort order.
     */
    public List<PickerMember> findOfficersByGroup(int stationId, int groupId) {
        return query("""
                SELECT %s
                FROM station_member sm
                LEFT JOIN account a ON sm.account_id = a.id
                JOIN member_group_entry mge ON mge.member_id = sm.id
                WHERE sm.station_id = :station_id
                  AND sm.former = FALSE
                  AND mge.group_id = :group_id
                ORDER BY display_name;""", PICKER_MEMBER_COLUMNS)
                .single(call().bind("station_id", stationId).bind("group_id", groupId))
                .map(PickerMember.map())
                .all();
    }

    /**
     * Active members carrying the given tag, ordered alphabetically. A private tag lists nobody,
     * because the list is shown on pages anybody may read.
     */
    public List<PickerMember> findOfficersByTag(int stationId, int tagId) {
        return query("""
                SELECT %s
                FROM station_member sm
                LEFT JOIN account a ON sm.account_id = a.id
                JOIN user_tag_entry ute ON ute.member_id = sm.id
                JOIN user_tag ut ON ut.id = ute.tag_id
                WHERE sm.station_id = :station_id
                  AND sm.former = FALSE
                  AND ute.tag_id = :tag_id
                  AND ut.visibility <> 'PRIVATE'
                ORDER BY display_name;""", PICKER_MEMBER_COLUMNS)
                .single(call().bind("station_id", stationId).bind("tag_id", tagId))
                .map(PickerMember.map())
                .all();
    }

    /**
     * Active members for an explicit list of UUIDs (manual officers source).
     */
    public List<PickerMember> findOfficersByUids(int stationId, List<UUID> memberUids) {
        if (memberUids == null || memberUids.isEmpty()) return List.of();
        var uidStrings = memberUids.stream().map(UUID::toString).toList();
        return query("""
                SELECT %s
                FROM station_member sm
                LEFT JOIN account a ON sm.account_id = a.id
                WHERE sm.station_id = :station_id
                  AND sm.former = FALSE
                  AND sm.uid::TEXT = ANY(:uids);""", PICKER_MEMBER_COLUMNS)
                .single(call().bind("station_id", stationId).bind("uids", uidStrings, PostgreSqlTypes.VARCHAR))
                .map(PickerMember.map())
                .all();
    }

    /**
     * Resolves member IDs to the names a reader knows them by, in one round trip. Former members are
     * included: a field someone filled in last year still has to show who filled it. IDs that no longer
     * resolve are simply absent from the map, so the caller decides what to show in their place.
     */
    public Map<Integer, String> findDisplayNames(List<Integer> memberIds) {
        if (memberIds == null || memberIds.isEmpty()) return Map.of();
        var rows = query("""
                SELECT sm.id, %s AS display_name
                FROM station_member sm
                LEFT JOIN account a ON sm.account_id = a.id
                WHERE sm.id = ANY(:ids);""".formatted(MemberNameSql.ofMember("sm", "a")))
                .single(call().bind("ids", memberIds, PostgreSqlTypes.INTEGER))
                .map(row -> Map.entry(row.getInt("id"), row.getString("display_name")))
                .all();
        var names = new HashMap<Integer, String>();
        for (var row : rows) {
            names.put(row.getKey(), row.getValue());
        }
        return names;
    }

    /**
     * Find former members of a station.
     */
    public List<StationMember> findFormerByStation(int stationId) {
        return query("""
                SELECT %s FROM station_member WHERE station_id = :station_id AND former;""", STATION_MEMBER_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(StationMember.map())
                .all();
    }

    /**
     * Finds active members of a station that have a specific user type.
     */
    public List<StationMember> findByStationAndUserType(int stationId, StationUserType userType) {
        return query("""
                SELECT %s FROM station_member WHERE station_id = :station_id AND user_type = :user_type AND NOT former;""", STATION_MEMBER_COLUMNS)
                .single(call().bind("station_id", stationId).bind("user_type", userType))
                .map(StationMember.map())
                .all();
    }

    /**
     * Finds all station memberships for an account.
     */
    public List<StationMember> findByAccount(int accountId) {
        return query("""
                SELECT %s FROM station_member WHERE account_id = :account_id;""", STATION_MEMBER_COLUMNS)
                .single(call().bind("account_id", accountId))
                .map(StationMember.map())
                .all();
    }

    public StationMember create(int stationId, int accountId) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO station_member(station_id, account_id) VALUES(:station_id, :account_id)
                RETURNING %s;""",
                call().bind("station_id", stationId).bind("account_id", accountId),
                StationMember.map(),
                STATION_MEMBER_COLUMNS);
    }

    /**
     * Creates a member without an account, which waits for the person to link theirs. The name is all
     * the station knows of them until then.
     *
     * @param stationId   the station
     * @param displayName the name the member is shown by
     * @return the member
     */
    public StationMember createWithoutAccount(int stationId, String displayName) {
        return SqlSupport.insertReturning(
                """
                INSERT INTO station_member(station_id, display_name) VALUES(:station_id, :display_name)
                RETURNING %s;""",
                call().bind("station_id", stationId).bind("display_name", displayName),
                StationMember.map(),
                STATION_MEMBER_COLUMNS);
    }

    /**
     * Links an account to a member that waits without one, which the person behind the account agreed
     * to. The name the member waited under is cleared, since the account's name is the member's from
     * now on.
     *
     * @param memberId  the member
     * @param accountId the account
     * @return whether the member still waited without an account
     */
    public boolean linkAccount(int memberId, int accountId) {
        return query("""
                UPDATE station_member
                SET account_id = :account_id, display_name = ''
                WHERE id = :id AND account_id IS NULL AND former = FALSE;""")
                .single(call().bind("id", memberId).bind("account_id", accountId))
                .update()
                .changed();
    }

    /**
     * Replaces the {@code uid} column for the member. Used by the demo seeder to pin
     * deterministic UUIDs so demo media does not accumulate on disk across restarts. Callers must
     * go through the lookup service so the cached translations are dropped along with it.
     */
    public void updateUid(int id, UUID uid) {
        query("UPDATE station_member SET uid = :uid::uuid WHERE id = :id;")
                .single(call().bind("uid", uid, StandardValueConverter.UUID_STRING)
                        .bind("id", id))
                .update();
    }

    public boolean delete(int id) {
        return SqlSupport.deleteById("station_member", id);
    }

    public void setFormer(int id, boolean former) {
        query(
                        "UPDATE station_member SET former = :former, former_at = CASE WHEN :former THEN now() ELSE NULL END WHERE id = :id;")
                .single(call().bind("id", id).bind("former", former))
                .update()
                .changed();
    }

    public void setDisplayNameAndClearAccount(int id, String displayName) {
        query("UPDATE station_member SET display_name = :display_name, account_id = NULL WHERE id = :id;")
                .single(call().bind("id", id).bind("display_name", displayName))
                .update();
    }

    /**
     * Writes the name a member is called by, and who wrote it.
     *
     * <p>Whoever wrote it is kept because a member may set their own and a manager may set one for
     * somebody they look after: a name nobody chose for themselves has to be traceable to the person
     * who chose it.
     *
     * @param id the member
     * @param nickname the name, or null to give them their register name back
     * @param setBy the member who wrote it
     */
    public void setNickname(int id, @Nullable String nickname, int setBy) {
        query("""
                UPDATE station_member
                SET nickname = :nickname, nickname_set_by = :set_by, nickname_set_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", id).bind("nickname", nickname).bind("set_by", setBy))
                .update();
    }

    public List<Permission> findAllPermissions() {
        return query("SELECT id, name FROM station_permission ORDER BY id;")
                .single()
                .map(Permission.map())
                .all();
    }

    public List<Permission> findPermissions(int memberId) {
        return query("""
                SELECT sp.id, sp.name
                FROM station_permission sp JOIN station_member_permission smp ON sp.id = smp.permission_id
                WHERE smp.member_id = :member_id;""")
                .single(call().bind("member_id", memberId))
                .map(Permission.map())
                .all();
    }

    /**
     * Whether this member holds one particular permission of their own.
     */
    public boolean hasPermission(int memberId, StationPermission permission) {
        return findPermissions(memberId).stream().anyMatch(held -> held.permission() == permission);
    }

    public Optional<Permission> findPermissionByName(StationPermission permission) {
        return query("SELECT id, name FROM station_permission WHERE name = :name;")
                .single(call().bind("name", permission))
                .map(Permission.map())
                .first();
    }

    public void grantPermission(int memberId, int permissionId) {
        query(
                        "INSERT INTO station_member_permission(member_id, permission_id) VALUES(:member_id, :permission_id) ON CONFLICT DO NOTHING;")
                .single(call().bind("member_id", memberId).bind("permission_id", permissionId))
                .insert();
    }

    public boolean revokePermission(int memberId, int permissionId) {
        return query(
                        "DELETE FROM station_member_permission WHERE member_id = :member_id AND permission_id = :permission_id;")
                .single(call().bind("member_id", memberId).bind("permission_id", permissionId))
                .delete()
                .changed();
    }

    public void revokeAllPermissions(int memberId) {
        query("DELETE FROM station_member_permission WHERE member_id = :member_id;")
                .single(call().bind("member_id", memberId))
                .delete();
    }

    /**
     * Find all active members of a station who hold the given permission, by the same rule the
     * member permission resolver applies to one member: what their user type carries everywhere,
     * what the station grants their user type, what was granted to them directly or through a
     * group, and the guardian right that follows from looking after somebody.
     *
     * <p>A wider right that carries the asked-for one counts. Somebody holding only the station
     * administrator right may do everything a manager may do, and a search by the manager's name
     * alone passed them over: the screens let them in and the notifications about that work never
     * reached them. The same holds for a station manager whose right comes from their user type
     * and was never written down as a grant.
     *
     * <p>The rule itself is {@link PermissionHolderSql}, shared with the notifications.
     */
    public List<StationMember> findMembersWithPermission(int stationId, StationPermission permission) {
        return query("""
                SELECT %s FROM station_member sm
                WHERE sm.station_id = :station_id AND sm.former = FALSE
                  AND (%s);""", SqlSupport.alias("sm", STATION_MEMBER_COLUMNS), PermissionHolderSql.HOLDS_PERMISSION)
                .single(PermissionHolderSql.bind(call().bind("station_id", stationId), Set.of(permission)))
                .map(StationMember.map())
                .all();
    }

    public boolean setUserType(int memberId, StationUserType userType) {
        return query("UPDATE station_member SET user_type = :user_type WHERE id = :id;")
                .single(call().bind("user_type", userType).bind("id", memberId))
                .update()
                .changed();
    }

    public void setJoinDate(int memberId, LocalDate joinDate) {
        query("UPDATE station_member SET join_date = :join_date WHERE id = :id;")
                .single(call().bind("join_date", joinDate).bind("id", memberId))
                .update()
                .changed();
    }

    public List<Permission> findUserTypePermissions(int stationId, StationUserType userType) {
        return query("""
                SELECT sp.id, sp.name
                FROM station_permission sp
                JOIN station_user_type_permission sutp ON sp.id = sutp.permission_id
                WHERE sutp.station_id = :station_id AND sutp.user_type = :user_type;""")
                .single(call().bind("station_id", stationId).bind("user_type", userType))
                .map(Permission.map())
                .all();
    }

    public void setUserTypePermissions(int stationId, StationUserType userType, List<Integer> permissionIds) {
        query("DELETE FROM station_user_type_permission WHERE station_id = :station_id AND user_type = :user_type;")
                .single(call().bind("station_id", stationId).bind("user_type", userType))
                .delete();
        for (int permissionId : permissionIds) {
            query(
                            "INSERT INTO station_user_type_permission(station_id, user_type, permission_id) VALUES(:station_id, :user_type, :permission_id) ON CONFLICT DO NOTHING;")
                    .single(call().bind("station_id", stationId)
                            .bind("user_type", userType)
                            .bind("permission_id", permissionId))
                    .insert();
        }
    }

    public List<StationMember> findManaged(int managerId) {
        return query("""
                SELECT %s FROM station_member sm
                JOIN member_manager mm ON sm.id = mm.managed_id
                WHERE mm.manager_id = :manager_id AND sm.former = FALSE;""", SqlSupport.alias("sm", STATION_MEMBER_COLUMNS))
                .single(call().bind("manager_id", managerId))
                .map(StationMember.map())
                .all();
    }

    /**
     * Whether this member looks after anybody who is still at the station.
     *
     * <p>Asked instead of {@link #findManaged(int)} where only the yes or no is wanted, which is the
     * case on every request that resolves what somebody may do. It reads the primary key of the
     * relation and stops at the first row.
     *
     * @param managerId the member who might be looking after somebody
     * @return {@code true} where at least one member in their care has not left
     */
    /**
     * Whether a current member of the station has a guardian who is still there.
     *
     * @param stationId the station
     * @return {@code true} where at least one member is looked after by a guardian who has not left
     */
    public boolean hasGuardians(int stationId) {
        return query("""
                SELECT EXISTS (SELECT 1
                               FROM member_manager mm
                               JOIN station_member managed ON managed.id = mm.managed_id
                               JOIN station_member manager ON manager.id = mm.manager_id
                               WHERE managed.station_id = :station_id
                                 AND managed.former = FALSE
                                 AND manager.former = FALSE) AS guarded;""")
                .single(call().bind("station_id", stationId))
                .map(row -> row.getBoolean("guarded"))
                .first()
                .orElse(false);
    }

    public boolean managesAnybody(int managerId) {
        return query("""
                SELECT EXISTS (SELECT 1
                               FROM member_manager mm
                               JOIN station_member sm ON sm.id = mm.managed_id
                               WHERE mm.manager_id = :manager_id AND sm.former = FALSE) AS manages;""")
                .single(call().bind("manager_id", managerId))
                .map(row -> row.getBoolean("manages"))
                .first()
                .orElse(false);
    }

    /**
     * The guardians of a member who are still at the station.
     *
     * <p>A guardian who has left is nobody's guardian any more, the same as a ward who has left is
     * nobody's ward in {@link #findManaged(int)}: they are neither notified about the member nor listed
     * as looking after them.
     *
     * <p>They come in the order the member page sets, the first guardian first, which is the order
     * documents name them in.
     *
     * @param managedId the member looked after
     * @return their guardians who have not left
     */
    public List<StationMember> findManagers(int managedId) {
        return query("""
                SELECT %s FROM station_member sm
                JOIN member_manager mm ON sm.id = mm.manager_id
                WHERE mm.managed_id = :managed_id AND sm.former = FALSE
                ORDER BY mm.position, mm.created_at NULLS FIRST, mm.manager_id;""", SqlSupport.alias("sm", STATION_MEMBER_COLUMNS))
                .single(call().bind("managed_id", managedId))
                .map(StationMember.map())
                .all();
    }

    /**
     * The guardians of several members who are still at the station, as {@link #findManagers(int)} reads
     * them for one, in one read.
     *
     * @param managedIds the members looked after
     * @return the guardians of each member in the order the member page sets, by member; a member without
     *         any guardian is absent
     */
    public Map<Integer, List<StationMember>> findManagersOf(Collection<Integer> managedIds) {
        if (managedIds.isEmpty()) return Map.of();
        var guardians = new HashMap<Integer, List<StationMember>>();
        query("""
                SELECT mm.managed_id, %s FROM station_member sm
                JOIN member_manager mm ON sm.id = mm.manager_id
                WHERE mm.managed_id = ANY(:managed_ids) AND sm.former = FALSE
                ORDER BY mm.managed_id, mm.position, mm.created_at NULLS FIRST, mm.manager_id;""", SqlSupport.alias("sm", STATION_MEMBER_COLUMNS))
                .single(call().bind("managed_ids", List.copyOf(managedIds), PostgreSqlTypes.INTEGER))
                .map(row ->
                        Map.entry(row.getInt("managed_id"), StationMember.map().map(row)))
                .all()
                .forEach(guardian -> guardians
                        .computeIfAbsent(guardian.getKey(), ignored -> new ArrayList<>())
                        .add(guardian.getValue()));
        return guardians;
    }

    /**
     * Adds a manager relation between two members that nobody in particular made, as an import or a
     * waiting list does. Adding an already existing relation is a no-op.
     */
    public void addManager(int managerId, int managedId) {
        addManager(managerId, managedId, null);
    }

    /**
     * Adds a manager relation between two members, behind the guardians the member already has.
     * Adding an already existing relation is a no-op and keeps who made it and when.
     *
     * @param createdBy the member who links them, or null where nobody does
     */
    public void addManager(int managerId, int managedId, @Nullable Integer createdBy) {
        query("""
                INSERT INTO member_manager(manager_id, managed_id, position, created_at, created_by)
                VALUES (:manager_id, :managed_id,
                        (SELECT coalesce(max(position) + 1, 0) FROM member_manager WHERE managed_id = :managed_id),
                        now(), :created_by)
                ON CONFLICT DO NOTHING;""")
                .single(call().bind("manager_id", managerId)
                        .bind("managed_id", managedId)
                        .bind("created_by", createdBy))
                .insert();
    }

    /**
     * Puts the guardians of a member in the given order, the first one first. Guardians the list
     * leaves out keep their place behind the ones it names.
     *
     * @param managedId  the member looked after
     * @param managerIds their guardians in order
     */
    public void orderManagers(int managedId, List<Integer> managerIds) {
        query("""
                UPDATE member_manager mm
                SET position = coalesce(
                        (SELECT (ordered.place - 1)::int
                         FROM unnest(:manager_ids) WITH ORDINALITY AS ordered(manager_id, place)
                         WHERE ordered.manager_id = mm.manager_id),
                        cardinality(:manager_ids) + mm.position)
                WHERE mm.managed_id = :managed_id;""")
                .single(call().bind("managed_id", managedId).bind("manager_ids", managerIds, PostgreSqlTypes.INTEGER))
                .update();
    }

    public boolean removeManager(int managerId, int managedId) {
        return query("DELETE FROM member_manager WHERE manager_id = :manager_id AND managed_id = :managed_id;")
                .single(call().bind("manager_id", managerId).bind("managed_id", managedId))
                .delete()
                .changed();
    }

    public void removeAllManagers(int managedId) {
        query("DELETE FROM member_manager WHERE managed_id = :managed_id;")
                .single(call().bind("managed_id", managedId))
                .delete();
    }

    public void removeAllManaged(int managerId) {
        query("DELETE FROM member_manager WHERE manager_id = :manager_id;")
                .single(call().bind("manager_id", managerId))
                .delete();
    }

    /**
     * Lightweight result row for the editor's member-search picker. Exposes the member UUID -
     * never the internal id - so cell configs survive station transfer. {@code displayTag}
     * carries the member's highest-priority visible tag name (and color), or {@code null} when
     * the member has no visible tag. {@code nameColor} carries the colour of their highest-priority
     * coloured group, which is what paints a name in a picker, or {@code null} where no group of
     * theirs sets one.
     */
    public record PickerMember(
            UUID memberUid,
            UUID accountUid,
            String displayName,
            StationUserType userType,
            String nameColor,
            String displayTag,
            String displayTagColor,
            LocalDate joinDate) {
        public static RowMapping<PickerMember> map() {
            return row -> new PickerMember(
                    row.get("member_uid", StandardValueConverter.UUID_STRING),
                    row.get("account_uid", StandardValueConverter.UUID_STRING),
                    row.getString("display_name"),
                    row.getEnum("user_type", StationUserType.class),
                    row.getString("name_color"),
                    row.getString("display_tag"),
                    row.getString("display_tag_color"),
                    row.getObject("join_date", LocalDate.class));
        }
    }
}
