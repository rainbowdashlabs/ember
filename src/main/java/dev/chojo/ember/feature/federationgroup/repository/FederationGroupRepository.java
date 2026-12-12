/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.api.call.Call;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.ListedGroup;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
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
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;
import static dev.chojo.ember.util.sql.SqlSupport.deleteById;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/**
 * The federation groups this instance knows, hosted here or mirrored from their host, and the pairs they
 * hold.
 */
@Singleton
public class FederationGroupRepository {
    private static final String TABLE = "federation_group";
    private static final String COLUMNS = """
            id, uid, name, description, logo_key, host_station_uid, host_remote_host, host_public_key, \
            roster_version, join_policy, discovery_visibility, intended_capabilities, roster_fetched_at, \
            created_at""";

    /**
     * The settings a group's managers choose.
     *
     * @param name                 its name
     * @param description          its description, empty when none
     * @param joinPolicy           who may become a member
     * @param discoveryVisibility  who sees it in discovery
     * @param intendedCapabilities the features it is meant for
     */
    public record Settings(
            String name,
            String description,
            GroupJoinPolicy joinPolicy,
            DiscoveryVisibility discoveryVisibility,
            Set<CapabilityType> intendedCapabilities) {}

    /**
     * Where a group is hosted.
     *
     * @param stationUid the host station
     * @param remoteHost where its instance is reached, or {@code null} when it is this one
     * @param publicKey  the host station's key, which signs every roster
     */
    public record Host(UUID stationUid, @Nullable String remoteHost, String publicKey) {}

    /**
     * Creates a group this instance hosts, at its first roster version.
     *
     * @param uid      the new group's identifier
     * @param host     the host station, which lives here
     * @param settings what its managers chose
     * @return the group
     */
    public FederationGroup create(UUID uid, Host host, Settings settings) {
        return insertReturning(
                """
                INSERT INTO federation_group(uid, name, description, host_station_uid, host_remote_host,
                                             host_public_key, join_policy, discovery_visibility,
                                             intended_capabilities)
                VALUES (:uid::UUID, :name, :description, :host_station_uid::UUID, :host_remote_host,
                        :host_public_key, :join_policy, :discovery_visibility, :intended_capabilities::TEXT[])
                RETURNING %s;""",
                bindSettings(call().bind("uid", uid, UUID_STRING), settings)
                        .bind("host_station_uid", host.stationUid(), UUID_STRING)
                        .bind("host_remote_host", host.remoteHost())
                        .bind("host_public_key", host.publicKey()),
                FederationGroup.map(),
                COLUMNS);
    }

    /**
     * Writes the copy of a group hosted elsewhere, as a roster carries it. The copy is created on the first
     * roster and replaced by every newer one; an older roster changes nothing, and neither does any roster for
     * a group this instance hosts itself.
     *
     * @param uid           the group
     * @param host          where it is hosted
     * @param settings      its settings as the roster carries them
     * @param logoKey       its logo in the host station's storage, or {@code null}
     * @param rosterVersion the version of the roster
     * @return the copy as it is now, or empty when the roster was not newer than the one held
     */
    public Optional<FederationGroup> saveMirror(
            UUID uid, Host host, Settings settings, @Nullable String logoKey, long rosterVersion) {
        if (host.remoteHost() == null) throw new IllegalArgumentException("A group hosted here is not mirrored");
        return query("""
                INSERT INTO federation_group(uid, name, description, logo_key, host_station_uid, host_remote_host,
                                             host_public_key, roster_version, join_policy, discovery_visibility,
                                             intended_capabilities, roster_fetched_at)
                VALUES (:uid::UUID, :name, :description, :logo_key, :host_station_uid::UUID, :host_remote_host,
                        :host_public_key, :roster_version, :join_policy, :discovery_visibility,
                        :intended_capabilities::TEXT[], now())
                ON CONFLICT (uid) DO UPDATE
                SET name                  = excluded.name,
                    description           = excluded.description,
                    logo_key              = excluded.logo_key,
                    host_station_uid      = excluded.host_station_uid,
                    host_remote_host      = excluded.host_remote_host,
                    host_public_key       = excluded.host_public_key,
                    roster_version        = excluded.roster_version,
                    join_policy           = excluded.join_policy,
                    discovery_visibility  = excluded.discovery_visibility,
                    intended_capabilities = excluded.intended_capabilities,
                    roster_fetched_at     = now()
                WHERE federation_group.roster_version < excluded.roster_version
                  AND federation_group.host_remote_host IS NOT NULL
                RETURNING %s;""", COLUMNS)
                .single(bindSettings(call().bind("uid", uid, UUID_STRING), settings)
                        .bind("logo_key", logoKey)
                        .bind("host_station_uid", host.stationUid(), UUID_STRING)
                        .bind("host_remote_host", host.remoteHost())
                        .bind("host_public_key", host.publicKey())
                        .bind("roster_version", rosterVersion))
                .map(FederationGroup.map())
                .first();
    }

    private static Call bindSettings(Call call, Settings settings) {
        return call.bind("name", settings.name())
                .bind("description", settings.description())
                .bind("join_policy", settings.joinPolicy())
                .bind("discovery_visibility", settings.discoveryVisibility())
                .bind(
                        "intended_capabilities",
                        settings.intendedCapabilities().stream()
                                .map(Enum::name)
                                .sorted()
                                .toList(),
                        PostgreSqlTypes.TEXT);
    }

    /**
     * One group by its id on this instance.
     *
     * @param id the group
     * @return the group, or empty when there is none
     */
    public Optional<FederationGroup> findById(int id) {
        return SqlSupport.findById(TABLE, COLUMNS, id, FederationGroup.map());
    }

    /**
     * One group by its identifier.
     *
     * @param uid the group
     * @return the group, or empty when this instance does not know it
     */
    public Optional<FederationGroup> findByUid(UUID uid) {
        return query("SELECT %s FROM federation_group WHERE uid = :uid::UUID;", COLUMNS)
                .single(call().bind("uid", uid, UUID_STRING))
                .map(FederationGroup.map())
                .first();
    }

    /**
     * The groups a station is a member of, by name.
     *
     * @param stationUid the station
     * @return its groups
     */
    public List<FederationGroup> findOfStation(UUID stationUid) {
        return query("""
                SELECT %s
                FROM federation_group g
                WHERE EXISTS(SELECT 1 FROM federation_group_member m
                             WHERE m.group_id = g.id AND m.station_uid = :station_uid::UUID)
                ORDER BY lower(g.name), g.id;""", SqlSupport.alias("g", COLUMNS))
                .single(call().bind("station_uid", stationUid, UUID_STRING))
                .map(FederationGroup.map())
                .all();
    }

    /**
     * The groups this instance hosts.
     *
     * @return every group whose host station lives here
     */
    public List<FederationGroup> findHostedHere() {
        return query("SELECT %s FROM federation_group WHERE host_remote_host IS NULL ORDER BY id;", COLUMNS)
                .single()
                .map(FederationGroup.map())
                .all();
    }

    /**
     * The groups this instance hosts that discovery lists under one of the given visibilities, with their host
     * station and their member count, by name.
     *
     * @param visibilities the visibilities listed
     * @return the listed groups
     */
    public List<ListedGroup> findHostedListed(Collection<DiscoveryVisibility> visibilities) {
        return query("""
                SELECT %s, s.id AS host_station_id, s.name AS host_station_name,
                       (SELECT count(*) FROM federation_group_member m WHERE m.group_id = g.id) AS member_count
                FROM federation_group g
                JOIN station s ON s.uid = g.host_station_uid
                WHERE g.host_remote_host IS NULL
                  AND g.discovery_visibility = ANY(:visibilities)
                ORDER BY lower(g.name), g.id;""", SqlSupport.alias("g", COLUMNS))
                .single(call().bind(
                                "visibilities",
                                visibilities.stream().map(Enum::name).toList(),
                                PostgreSqlTypes.TEXT))
                .map(ListedGroup.map())
                .all();
    }

    /**
     * The groups hosted elsewhere whose roster this instance received before the given moment, or never.
     *
     * @param fetchedBefore the moment a roster counts as due again
     * @return the copies due for a pull, the longest unfetched first
     */
    public List<FederationGroup> findMirrorsFetchedBefore(Instant fetchedBefore) {
        return query("""
                SELECT %s
                FROM federation_group
                WHERE host_remote_host IS NOT NULL
                  AND (roster_fetched_at IS NULL OR roster_fetched_at < :before)
                ORDER BY roster_fetched_at NULLS FIRST;""", COLUMNS)
                .single(call().bind("before", fetchedBefore, INSTANT_TIMESTAMP))
                .map(FederationGroup.map())
                .all();
    }

    /**
     * Changes the settings of a group hosted here. The roster version is raised separately, once per change.
     *
     * @param id       the group
     * @param settings the new settings
     * @return true when there was such a group
     */
    public boolean updateSettings(int id, Settings settings) {
        return query("""
                UPDATE federation_group
                SET name = :name, description = :description, join_policy = :join_policy,
                    discovery_visibility = :discovery_visibility,
                    intended_capabilities = :intended_capabilities::TEXT[]
                WHERE id = :id;""")
                .single(bindSettings(call().bind("id", id), settings))
                .update()
                .changed();
    }

    /**
     * Sets or clears the logo of a group hosted here.
     *
     * @param id      the group
     * @param logoKey the storage key, or {@code null} to clear it
     */
    public void setLogo(int id, @Nullable String logoKey) {
        query("UPDATE federation_group SET logo_key = :logo_key WHERE id = :id;")
                .single(call().bind("id", id).bind("logo_key", logoKey))
                .update();
    }

    /**
     * Raises the roster version of a group hosted here. Inside a transaction this also locks the group, so
     * two changes to it run one after the other.
     *
     * @param id the group
     * @return the new version, or empty when the group is gone
     */
    public Optional<Long> raiseVersion(int id) {
        return query("""
                UPDATE federation_group SET roster_version = roster_version + 1
                WHERE id = :id
                RETURNING roster_version;""")
                .single(call().bind("id", id))
                .map(row -> row.getLong("roster_version"))
                .first();
    }

    /**
     * Notes that this instance has just received a roster for a group hosted elsewhere, also when it was not
     * newer than the one held.
     *
     * @param id the group
     */
    public void markFetched(int id) {
        query("UPDATE federation_group SET roster_fetched_at = now() WHERE id = :id;")
                .single(call().bind("id", id))
                .update();
    }

    /**
     * Moves a group to another host.
     *
     * @param id   the group
     * @param host the new host
     */
    public void moveHost(int id, Host host) {
        query("""
                UPDATE federation_group
                SET host_station_uid = :host_station_uid::UUID, host_remote_host = :host_remote_host,
                    host_public_key = :host_public_key
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("host_station_uid", host.stationUid(), UUID_STRING)
                        .bind("host_remote_host", host.remoteHost())
                        .bind("host_public_key", host.publicKey()))
                .update();
    }

    /**
     * Removes a group with its members, requests, invites, bans, exclusions and links to pairs. The pairs
     * themselves stay; whoever removes the group decides about them.
     *
     * @param id the group
     * @return true when there was one
     */
    public boolean delete(int id) {
        return deleteById(TABLE, id);
    }

    /**
     * Marks a pair as held by a group.
     *
     * @param partnerId the pair, as the local station's row
     * @param groupId   the group
     */
    public void link(int partnerId, int groupId) {
        query("""
                INSERT INTO federation_partner_group(partner_id, group_id) VALUES (:partner_id, :group_id)
                ON CONFLICT DO NOTHING;""")
                .single(call().bind("partner_id", partnerId).bind("group_id", groupId))
                .insert();
    }

    /**
     * Takes a group's hold off a pair.
     *
     * @param partnerId the pair
     * @param groupId   the group
     * @return true when the group held it
     */
    public boolean unlink(int partnerId, int groupId) {
        return query("DELETE FROM federation_partner_group WHERE partner_id = :partner_id AND group_id = :group_id;")
                .single(call().bind("partner_id", partnerId).bind("group_id", groupId))
                .delete()
                .changed();
    }

    /**
     * The groups that hold a pair, by name.
     *
     * @param partnerId the pair
     * @return the groups holding it, empty for a pair no group holds
     */
    public List<FederationGroup> findHolding(int partnerId) {
        return query("""
                SELECT %s
                FROM federation_group g
                JOIN federation_partner_group pg ON pg.group_id = g.id
                WHERE pg.partner_id = :partner_id
                ORDER BY lower(g.name), g.id;""", SqlSupport.alias("g", COLUMNS))
                .single(call().bind("partner_id", partnerId))
                .map(FederationGroup.map())
                .all();
    }

    /**
     * The groups that hold each of several pairs, by name.
     *
     * @param partnerIds the pairs
     * @return the groups holding each pair; a pair no group holds is left out
     */
    public Map<Integer, List<FederationGroup>> findHolding(Collection<Integer> partnerIds) {
        if (partnerIds.isEmpty()) return Map.of();
        Map<Integer, List<FederationGroup>> holding = new HashMap<>();
        var groups = FederationGroup.map();
        query("""
                SELECT pg.partner_id, %s
                FROM federation_group g
                JOIN federation_partner_group pg ON pg.group_id = g.id
                WHERE pg.partner_id = ANY(:partner_ids)
                ORDER BY lower(g.name), g.id;""", SqlSupport.alias("g", COLUMNS))
                .single(call().bind("partner_ids", List.copyOf(partnerIds), PostgreSqlTypes.INTEGER))
                .map(row -> Map.entry(row.getInt("partner_id"), groups.map(row)))
                .all()
                .forEach(held -> holding.computeIfAbsent(held.getKey(), key -> new ArrayList<>())
                        .add(held.getValue()));
        return holding;
    }

    /**
     * The pairs a group holds on this instance.
     *
     * @param groupId the group
     * @return the ids of the local stations' rows it holds
     */
    public List<Integer> findHeldPartnerIds(int groupId) {
        return query("SELECT partner_id FROM federation_partner_group WHERE group_id = :group_id ORDER BY partner_id;")
                .single(call().bind("group_id", groupId))
                .map(row -> row.getInt("partner_id"))
                .all();
    }

    /**
     * The pairs groups hold with stations of other instances that wait for their confirmation.
     *
     * @return the ids of the local stations' rows
     */
    public List<Integer> findPendingHeldRemotePartnerIds() {
        return query("""
                SELECT DISTINCT p.id
                FROM federation_partner p
                JOIN federation_partner_group pg ON pg.partner_id = p.id
                WHERE p.status = 'PENDING' AND p.remote_host IS NOT NULL
                ORDER BY p.id;""").single().map(row -> row.getInt("id")).all();
    }

    /**
     * Locks a group's row for the rest of the running transaction, so changes to the group and to the pairs it
     * holds take turns.
     *
     * @param id the group
     * @return true when the group is still there
     */
    public boolean lock(int id) {
        return query("SELECT id FROM federation_group WHERE id = :id FOR UPDATE;")
                .single(call().bind("id", id))
                .map(row -> row.getInt("id"))
                .first()
                .isPresent();
    }

    /**
     * Every group this instance knows, hosted here or a copy.
     *
     * @return the groups
     */
    public List<FederationGroup> findAll() {
        return query("SELECT %s FROM federation_group ORDER BY id;", COLUMNS)
                .single()
                .map(FederationGroup.map())
                .all();
    }

    /**
     * The groups a station of this instance hosts.
     *
     * @param hostStationUid the station
     * @return its hosted groups
     */
    public List<FederationGroup> findHostedBy(UUID hostStationUid) {
        return query("""
                SELECT %s FROM federation_group
                WHERE host_station_uid = :host::UUID AND host_remote_host IS NULL
                ORDER BY id;""", COLUMNS)
                .single(call().bind("host", hostStationUid, UUID_STRING))
                .map(FederationGroup.map())
                .all();
    }

    /**
     * Makes a group this instance hosted a copy of the group hosted elsewhere. Its roster is due for a fetch
     * at once.
     *
     * @param id   the group
     * @param host where it is hosted now, with the key this instance still checks the next roster against
     */
    public void turnIntoMirror(int id, Host host) {
        query("""
                UPDATE federation_group
                SET host_station_uid = :host_station_uid::UUID, host_remote_host = :host_remote_host,
                    host_public_key = :host_public_key, roster_fetched_at = NULL
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("host_station_uid", host.stationUid(), UUID_STRING)
                        .bind("host_remote_host", host.remoteHost())
                        .bind("host_public_key", host.publicKey()))
                .update();
    }

    /**
     * Makes this instance the host of a group: a copy it held becomes the hosted group, or the group is created
     * here, with the given settings and version.
     *
     * @param uid      the group
     * @param host     the host station, which lives here
     * @param settings the group's settings
     * @param logoKey  the storage key of its logo, or {@code null}
     * @param version  the roster version it continues at
     * @return the hosted group
     */
    public FederationGroup adoptHosted(UUID uid, Host host, Settings settings, @Nullable String logoKey, long version) {
        return query("""
                INSERT INTO federation_group(uid, name, description, logo_key, host_station_uid, host_remote_host,
                                             host_public_key, roster_version, join_policy, discovery_visibility,
                                             intended_capabilities)
                VALUES (:uid::UUID, :name, :description, :logo_key, :host_station_uid::UUID, NULL,
                        :host_public_key, :roster_version, :join_policy, :discovery_visibility,
                        :intended_capabilities::TEXT[])
                ON CONFLICT (uid) DO UPDATE
                SET name                  = excluded.name,
                    description           = excluded.description,
                    logo_key              = excluded.logo_key,
                    host_station_uid      = excluded.host_station_uid,
                    host_remote_host      = NULL,
                    host_public_key       = excluded.host_public_key,
                    roster_version        = excluded.roster_version,
                    join_policy           = excluded.join_policy,
                    discovery_visibility  = excluded.discovery_visibility,
                    intended_capabilities = excluded.intended_capabilities,
                    roster_fetched_at     = NULL
                RETURNING %s;""", COLUMNS)
                .single(bindSettings(call().bind("uid", uid, UUID_STRING), settings)
                        .bind("logo_key", logoKey)
                        .bind("host_station_uid", host.stationUid(), UUID_STRING)
                        .bind("host_public_key", host.publicKey())
                        .bind("roster_version", version))
                .map(FederationGroup.map())
                .first()
                .orElseThrow();
    }
}
