/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.repository;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.ChangeType;
import dev.chojo.ember.feature.federation.entity.ContentType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationCapability;
import dev.chojo.ember.feature.federation.entity.FederationChangeLog;
import dev.chojo.ember.feature.federation.entity.FederationContract;
import dev.chojo.ember.feature.federation.entity.FederationMetadataCache;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.entity.FederationShare;
import dev.chojo.ember.feature.federation.entity.PublicPartnerSummary;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.share.Reached;
import dev.chojo.ember.feature.federation.share.ShareReachSql;
import dev.chojo.ember.feature.federation.share.ShareTargetKind;
import dev.chojo.ember.util.sql.SqlSupport;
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
import static dev.chojo.ember.util.sql.SqlSupport.alias;
import static dev.chojo.ember.util.sql.SqlSupport.count;
import static dev.chojo.ember.util.sql.SqlSupport.deleteById;
import static dev.chojo.ember.util.sql.SqlSupport.findById;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

@Singleton
public class FederationRepository {
    private static final String FEDERATION_PARTNER_COLUMNS = """
            id, station_id, partner_station_id, invite_code, public_key, partner_public_key, status, \
            federation_contract, created_at, updated_at, remote_host, partner_station_name, \
            cluster_managed, cluster_home, direct""";
    private static final String FEDERATION_CAPABILITY_COLUMNS = "id, partner_id, capability, direction, enabled";
    private static final String FEDERATION_KB_SHARE_COLUMNS = "id, station_id, file_id, folder_id, share_scope";
    private static final String FEDERATION_QUIZ_SHARE_COLUMNS = "id, station_id, catalog_id, share_scope";
    private static final String FEDERATION_PROTOCOL_SHARE_COLUMNS = "id, station_id, protocol_id, share_scope";
    private static final String FEDERATION_METADATA_CACHE_COLUMNS =
            "id, partner_id, content_type, remote_id, title, description, cached_at";
    private static final String FEDERATION_CHANGE_LOG_COLUMNS =
            "id, station_id, content_type, content_id, change_type, changed_at";

    public List<FederationPartner> findPartners(int stationId) {
        return query(
                        "SELECT %s FROM federation_partner WHERE station_id = :station_id ORDER BY created_at DESC;",
                        FEDERATION_PARTNER_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(FederationPartner.map())
                .all();
    }

    /**
     * Public summary of every active federation partner for a station: name, slug (when set) and
     * great-circle distance in km when both coordinates are known.
     */
    public List<PublicPartnerSummary> findActivePartnerSummaries(int stationId) {
        return query("""
                SELECT s.uid AS partner_uid,
                       s.name AS partner_name,
                       s.public_slug AS partner_slug,
                       CASE
                           WHEN home.latitude IS NOT NULL AND home.longitude IS NOT NULL
                            AND s.latitude IS NOT NULL AND s.longitude IS NOT NULL
                           THEN haversine_km(
                                    home.latitude, home.longitude,
                                    s.latitude, s.longitude)
                           ELSE NULL
                       END AS distance_km
                FROM federation_partner fp
                JOIN station s ON s.uid = fp.partner_station_id
                JOIN station home ON home.id = fp.station_id
                WHERE fp.station_id = :station_id AND fp.status = 'ACTIVE'
                ORDER BY distance_km NULLS LAST, partner_name;""")
                .single(call().bind("station_id", stationId))
                .map(row -> new PublicPartnerSummary(
                        row.get("partner_uid", StandardValueConverter.UUID_STRING),
                        row.getString("partner_name"),
                        row.getString("partner_slug"),
                        row.getObject("distance_km", Double.class)))
                .all();
    }

    public Optional<FederationPartner> findPartnerById(int id) {
        return findById("federation_partner", FEDERATION_PARTNER_COLUMNS, id, FederationPartner.map());
    }

    public Optional<FederationPartner> findByInviteCode(String code) {
        return query("SELECT %s FROM federation_partner WHERE invite_code = :code;", FEDERATION_PARTNER_COLUMNS)
                .single(call().bind("code", code))
                .map(FederationPartner.map())
                .first();
    }

    public void createInviteToken(int stationId, String token) {
        query("INSERT INTO federation_invite_token(station_id, token) VALUES(:station_id, :token);")
                .single(call().bind("station_id", stationId).bind("token", token))
                .insert();
    }

    public boolean deleteInviteToken(int stationId, String token) {
        return query("DELETE FROM federation_invite_token WHERE station_id = :station_id AND token = :token;")
                .single(call().bind("station_id", stationId).bind("token", token))
                .delete()
                .changed();
    }

    public List<FederationPartner> findPendingRequestsForStation(UUID targetStationUid) {
        return query(
                        "SELECT %s FROM federation_partner WHERE partner_station_id = :target_id::UUID AND status = 'PENDING';",
                        FEDERATION_PARTNER_COLUMNS)
                .single(call().bind("target_id", targetStationUid, UUID_STRING))
                .map(FederationPartner.map())
                .all();
    }

    public FederationPartner createPartner(
            int stationId,
            UUID partnerStationUid,
            @Nullable String inviteCode,
            @Nullable String publicKey,
            @Nullable String remoteHost) {
        return insertReturning(
                """
                INSERT INTO federation_partner(station_id, partner_station_id, invite_code, public_key, status, remote_host, partner_station_name)
                VALUES (:station_id, :partner_station_id::UUID, :invite_code, :public_key, 'PENDING', :remote_host,
                        (SELECT name FROM station WHERE uid = :partner_station_id::UUID))
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("partner_station_id", partnerStationUid, UUID_STRING)
                        .bind("invite_code", inviteCode)
                        .bind("public_key", publicKey)
                        .bind("remote_host", remoteHost),
                FederationPartner.map(),
                FEDERATION_PARTNER_COLUMNS);
    }

    /**
     * Writes this instance's half of a partnership with a station that lives on another instance.
     *
     * <p>The row is finished the moment it exists. The handshake it comes out of already carried the
     * other side's consent, both public keys and the contract vector, so there is no pending state to
     * activate afterwards. The partner's name travels in the handshake as well, because the station it
     * names is in another instance's database and no subquery here can find it.
     *
     * <p>A pair that is made a second time overwrites the first rather than failing: a station that
     * ended the connection on its side left this row behind, and a fresh code is the two of them
     * deciding to start over.
     *
     * @param stationId          the local station the row belongs to
     * @param partnerStationUid  the remote station on the other end
     * @param publicKey          the local station's public key, which the partner will verify against
     * @param partnerPublicKey   the remote station's public key
     * @param remoteHost         the base URL the remote instance is reached at
     * @param partnerStationName the remote station's name, for display
     * @param contract           the contract vector the remote instance presented
     */
    public FederationPartner createRemotePartner(
            int stationId,
            UUID partnerStationUid,
            String publicKey,
            String partnerPublicKey,
            String remoteHost,
            String partnerStationName,
            FederationContract contract) {
        return insertReturning(
                """
                INSERT INTO federation_partner(station_id, partner_station_id, public_key, partner_public_key, status,
                                               remote_host, partner_station_name, federation_contract)
                VALUES (:station_id, :partner_station_id::UUID, :public_key, :partner_public_key, 'ACTIVE',
                        :remote_host, :partner_station_name, :contract::jsonb)
                ON CONFLICT (station_id, partner_station_id) DO UPDATE
                SET public_key = excluded.public_key,
                    partner_public_key = excluded.partner_public_key,
                    status = 'ACTIVE',
                    invite_code = NULL,
                    remote_host = excluded.remote_host,
                    partner_station_name = excluded.partner_station_name,
                    federation_contract = excluded.federation_contract,
                    direct = TRUE,
                    updated_at = now()
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("partner_station_id", partnerStationUid, UUID_STRING)
                        .bind("public_key", publicKey)
                        .bind("partner_public_key", partnerPublicKey)
                        .bind("remote_host", remoteHost)
                        .bind("partner_station_name", partnerStationName)
                        .bind("contract", contract == null ? null : contract.toJson()),
                FederationPartner.map(),
                FEDERATION_PARTNER_COLUMNS);
    }

    /**
     * Creates a pair a cluster made, already active and already trusted.
     *
     * <p>No invite, no acceptance and no key exchange. Both stations are on this instance and both answer to
     * the same cluster, so there is nobody to ask: the cluster has already decided, and an invite code that
     * neither side would ever type would be theatre.
     *
     * <p>A pair only a federation group made becomes the cluster's as well, so it stays when the group lets
     * go. As a mesh pair it keeps its status and capabilities, as a pair the stations made themselves does. As
     * the pair carrying the cluster's own content it is made active and returned, so every capability is
     * switched on as on a new one.
     *
     * @param stationId        the station this row belongs to
     * @param partnerStationId the station on the other end
     * @param clusterHome      whether this is the pair that carries the cluster's own content
     * @return the pair when it is new or became the cluster's home pair, otherwise empty
     */
    public Optional<FederationPartner> createClusterPartner(int stationId, UUID partnerStationId, boolean clusterHome) {
        var created = query("""
                INSERT INTO federation_partner(station_id, partner_station_id, status, partner_station_name,
                                               cluster_managed, cluster_home, direct)
                VALUES (:station_id, :partner_station_id::UUID, 'ACTIVE',
                        (SELECT name FROM station WHERE uid = :partner_station_id::UUID), TRUE, :cluster_home, FALSE)
                ON CONFLICT DO NOTHING
                RETURNING %s;""", FEDERATION_PARTNER_COLUMNS)
                .single(call().bind("station_id", stationId)
                        .bind("partner_station_id", partnerStationId, UUID_STRING)
                        .bind("cluster_home", clusterHome))
                .map(FederationPartner.map())
                .first();
        if (created.isPresent()) return created;
        var adopted = query("""
                UPDATE federation_partner
                SET cluster_managed = TRUE, cluster_home = :cluster_home,
                    status = CASE WHEN :cluster_home THEN 'ACTIVE' ELSE status END, updated_at = now()
                WHERE station_id = :station_id AND partner_station_id = :partner_station_id::UUID
                  AND NOT direct AND NOT cluster_managed
                RETURNING %s;""", FEDERATION_PARTNER_COLUMNS)
                .single(call().bind("station_id", stationId)
                        .bind("partner_station_id", partnerStationId, UUID_STRING)
                        .bind("cluster_home", clusterHome))
                .map(FederationPartner.map())
                .first();
        return clusterHome ? adopted : Optional.empty();
    }

    /**
     * Whether a federation group holds a pair.
     *
     * @param partnerId the pair, as the local station's row
     * @return true when at least one group holds it
     */
    public boolean groupHeld(int partnerId) {
        return SqlSupport.exists(
                "SELECT 1 FROM federation_partner_group WHERE partner_id = :partner_id;",
                call().bind("partner_id", partnerId));
    }

    /**
     * Marks a pair as one the station made itself, which keeps it when the groups or cluster holding it let go.
     *
     * @param partnerId the pair
     */
    public void markDirect(int partnerId) {
        query("UPDATE federation_partner SET direct = TRUE, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", partnerId))
                .update();
    }

    /**
     * Takes a cluster's hold off a pair that a federation group still holds, which leaves it to the group.
     *
     * @param partnerId the pair
     */
    public void releaseClusterHold(int partnerId) {
        query("""
                UPDATE federation_partner SET cluster_managed = FALSE, cluster_home = FALSE, updated_at = now()
                WHERE id = :id;""").single(call().bind("id", partnerId)).update();
    }

    /**
     * Creates a pair a federation group made, which exists only while a group holds it.
     *
     * <p>A pair with a station on this instance starts active, as a cluster pair does: both stations joined
     * the same group, so there is nobody left to ask. A pair with a station of another instance starts
     * pending with the key the roster carried, until that station answers under it.
     *
     * @param stationId          the station this row belongs to
     * @param partnerStationUid  the station on the other end
     * @param publicKey          the local station's key, or {@code null} for a partner on this instance
     * @param partnerPublicKey   the partner's key from the roster, or {@code null} for a partner on this instance
     * @param remoteHost         where the partner's instance is reached, or {@code null} when it is this one
     * @param partnerStationName the partner's name from the roster
     * @return the pair, or empty when the two stations already have one in this direction
     */
    public Optional<FederationPartner> createGroupPartner(
            int stationId,
            UUID partnerStationUid,
            @Nullable String publicKey,
            @Nullable String partnerPublicKey,
            @Nullable String remoteHost,
            String partnerStationName) {
        return query("""
                INSERT INTO federation_partner(station_id, partner_station_id, public_key, partner_public_key, status,
                                               remote_host, partner_station_name, direct)
                VALUES (:station_id, :partner_station_id::UUID, :public_key, :partner_public_key,
                        CASE WHEN :remote_host::TEXT IS NULL THEN 'ACTIVE' ELSE 'PENDING' END,
                        :remote_host, :partner_station_name, FALSE)
                ON CONFLICT DO NOTHING
                RETURNING %s;""", FEDERATION_PARTNER_COLUMNS)
                .single(call().bind("station_id", stationId)
                        .bind("partner_station_id", partnerStationUid, UUID_STRING)
                        .bind("public_key", publicKey)
                        .bind("partner_public_key", partnerPublicKey)
                        .bind("remote_host", remoteHost)
                        .bind("partner_station_name", partnerStationName))
                .map(FederationPartner.map())
                .first();
    }

    /**
     * The pairs a cluster made that run to or from a given station, in both directions.
     *
     * @param stationId the station
     * @return every cluster-managed row naming it, whichever end it sits on
     */
    public List<FederationPartner> findClusterManagedFor(int stationId) {
        return query("""
                SELECT %s FROM federation_partner fp
                WHERE fp.cluster_managed
                  AND (fp.station_id = :station_id
                       OR fp.partner_station_id = (SELECT uid FROM station WHERE id = :station_id));""", SqlSupport.alias("fp", FEDERATION_PARTNER_COLUMNS))
                .single(call().bind("station_id", stationId))
                .map(FederationPartner.map())
                .all();
    }

    /**
     * Whether these two stations already have a pair in this direction, cluster-made or not.
     *
     * @param stationId        the station the row would belong to
     * @param partnerStationId the station on the other end
     * @return {@code true} when one is already there
     */
    public boolean partnerExists(int stationId, UUID partnerStationId) {
        return SqlSupport.exists(
                """
                SELECT 1 FROM federation_partner
                WHERE station_id = :station_id AND partner_station_id = :partner_station_id::UUID;""", call().bind("station_id", stationId).bind("partner_station_id", partnerStationId, UUID_STRING));
    }

    public boolean updateRemoteHost(int id, String remoteHost) {
        return query("UPDATE federation_partner SET remote_host = :remote_host, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", id).bind("remote_host", remoteHost))
                .update()
                .changed();
    }

    public boolean activatePartner(int id, String partnerPublicKey) {
        return query(
                        "UPDATE federation_partner SET status = 'ACTIVE', partner_public_key = :key, invite_code = NULL, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", id).bind("key", partnerPublicKey))
                .update()
                .changed();
    }

    /**
     * The active partnerships stations of this instance hold with the given station as a station of
     * this instance, cluster pairs aside.
     *
     * @param partnerStationUid the station on the other end
     * @return the rows naming it as partner
     */
    public List<FederationPartner> findLocalPartnershipsWith(UUID partnerStationUid) {
        return query("""
                SELECT %s FROM federation_partner
                WHERE partner_station_id = :partner_station_id::UUID
                  AND remote_host IS NULL
                  AND status = 'ACTIVE'
                  AND NOT cluster_managed
                ORDER BY id;""", FEDERATION_PARTNER_COLUMNS)
                .single(call().bind("partner_station_id", partnerStationUid, UUID_STRING))
                .map(FederationPartner.map())
                .all();
    }

    /**
     * The active partnerships a station holds with stations of this instance, cluster pairs aside.
     *
     * @param stationId the station holding them
     * @return the rows, in the order they were made
     */
    public List<FederationPartner> findLocalPartnerships(int stationId) {
        return query("""
                SELECT %s FROM federation_partner
                WHERE station_id = :station_id
                  AND remote_host IS NULL
                  AND status = 'ACTIVE'
                  AND NOT cluster_managed
                ORDER BY id;""", FEDERATION_PARTNER_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(FederationPartner.map())
                .all();
    }

    /**
     * A station's partnership with a station on another instance, cluster pairs aside.
     *
     * @param stationId         the station holding it
     * @param partnerStationUid the station on the other end
     * @return the row, or empty when the two are not partners across instances
     */
    public Optional<FederationPartner> findRemotePartnership(int stationId, UUID partnerStationUid) {
        return query("""
                SELECT %s FROM federation_partner
                WHERE station_id = :station_id
                  AND partner_station_id = :partner_station_id::UUID
                  AND remote_host IS NOT NULL
                  AND NOT cluster_managed;""", FEDERATION_PARTNER_COLUMNS)
                .single(call().bind("station_id", stationId).bind("partner_station_id", partnerStationUid, UUID_STRING))
                .map(FederationPartner.map())
                .first();
    }

    /**
     * Records the key a partner signs with and, where the row has none, its name.
     *
     * <p>Between two stations of this instance nothing is signed, so the row may hold no key or a key
     * nobody signs with. Once one of the two has moved to another instance, every request between them
     * is verified against this key.
     *
     * @param id                 the partnership
     * @param partnerPublicKey   the partner's public key
     * @param partnerStationName the partner's name, kept only where the row records none
     * @return {@code true} when the row was updated
     */
    public boolean adoptPartnerKey(int id, String partnerPublicKey, String partnerStationName) {
        return query("""
                UPDATE federation_partner
                SET partner_public_key   = :key,
                    partner_station_name = coalesce(nullif(partner_station_name, ''), :name),
                    updated_at           = now()
                WHERE id = :id;""")
                .single(call().bind("id", id).bind("key", partnerPublicKey).bind("name", partnerStationName))
                .update()
                .changed();
    }

    public void updateFederationContract(int id, FederationContract contract) {
        query(
                        "UPDATE federation_partner SET federation_contract = :contract::jsonb, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", id).bind("contract", contract.toJson()))
                .update();
    }

    /**
     * Returns all active remote partners (across all stations) for version broadcasting.
     */
    public List<FederationPartner> findAllActiveRemotePartners() {
        return query(
                        "SELECT %s FROM federation_partner WHERE status = 'ACTIVE' AND remote_host IS NOT NULL;",
                        FEDERATION_PARTNER_COLUMNS)
                .single(call())
                .map(FederationPartner.map())
                .all();
    }

    public boolean updatePartnerStatus(int id, FederationPartner.FederationStatus status) {
        return query("UPDATE federation_partner SET status = :status, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", id).bind("status", status))
                .update()
                .changed();
    }

    public boolean deletePartner(int id) {
        return deleteById("federation_partner", id);
    }

    /**
     * Drops a request the station still has open towards the given partner.
     *
     * <p>An unanswered request and a finished partnership are the same connection at two moments,
     * so once the partnership stands the request has nothing left to add.
     *
     * @return how many open requests were dropped
     */
    public int deletePendingRequest(int stationId, UUID partnerStationUid) {
        return query("""
                        DELETE FROM federation_partner
                        WHERE station_id = :station_id
                          AND partner_station_id = :partner_station_id::UUID
                          AND status = 'PENDING';""")
                .single(call().bind("station_id", stationId).bind("partner_station_id", partnerStationUid, UUID_STRING))
                .delete()
                .rows();
    }

    /**
     * Updates the remote_host on all partner records where the given station is the partner.
     */
    public void updateRemoteHostForPartnerStation(UUID partnerStationUid, String remoteHost) {
        query(
                        "UPDATE federation_partner SET remote_host = :remote_host, updated_at = now() WHERE partner_station_id = :partner_station_id::uuid;")
                .single(call().bind("partner_station_id", partnerStationUid, UUID_STRING)
                        .bind("remote_host", remoteHost))
                .update();
    }

    public List<FederationCapability> findCapabilities(int partnerId) {
        return query(
                        "SELECT %s FROM federation_capability WHERE partner_id = :partner_id;",
                        FEDERATION_CAPABILITY_COLUMNS)
                .single(call().bind("partner_id", partnerId))
                .map(FederationCapability.map())
                .all();
    }

    public void upsertCapability(int partnerId, CapabilityType capability, Direction direction, boolean enabled) {
        query("""
                INSERT INTO federation_capability(partner_id, capability, direction, enabled)
                VALUES (:partner_id, :capability, :direction, :enabled)
                ON CONFLICT (partner_id, capability, direction) DO UPDATE SET enabled = :enabled;""")
                .single(call().bind("partner_id", partnerId)
                        .bind("capability", capability)
                        .bind("direction", direction)
                        .bind("enabled", enabled))
                .insert();
    }

    public List<FederationShare> findKbShares(int stationId) {
        return query("SELECT %s FROM federation_kb_share WHERE station_id = :station_id;", FEDERATION_KB_SHARE_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(FederationShare.mapKb())
                .all();
    }

    public FederationShare createKbShare(
            int stationId, @Nullable Integer fileId, @Nullable Integer folderId, ShareScope shareScope) {
        return insertReturning(
                """
                INSERT INTO federation_kb_share(station_id, file_id, folder_id, share_scope)
                VALUES (:station_id, :file_id, :folder_id, :share_scope) RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("file_id", fileId)
                        .bind("folder_id", folderId)
                        .bind("share_scope", shareScope),
                FederationShare.mapKb(),
                FEDERATION_KB_SHARE_COLUMNS);
    }

    /**
     * Replaces the stations one knowledge share is aimed at.
     *
     * <p>Only read when the share's scope is {@code SPECIFIC}. An empty list with that scope reaches
     * nobody, which is a thing somebody may legitimately write.
     *
     * @param shareId    the share
     * @param partnerIds the partnerships it is for
     */
    public void setKbShareTargets(int shareId, List<Integer> partnerIds) {
        query("DELETE FROM federation_kb_share_target WHERE share_id = :share_id;")
                .single(call().bind("share_id", shareId))
                .delete();
        for (int partnerId : partnerIds) {
            query("INSERT INTO federation_kb_share_target(share_id, partner_id) VALUES (:share_id, :partner_id);")
                    .single(call().bind("share_id", shareId).bind("partner_id", partnerId))
                    .insert();
        }
    }

    /** The stations one knowledge share is aimed at. */
    public List<Integer> findKbShareTargets(int shareId) {
        return query("SELECT partner_id FROM federation_kb_share_target WHERE share_id = :share_id;")
                .single(call().bind("share_id", shareId))
                .map(row -> row.getInt("partner_id"))
                .all();
    }

    /**
     * Replaces the federation groups one knowledge share is aimed at.
     *
     * @param shareId  the share
     * @param groupIds the local ids of the groups
     */
    public void setKbShareGroups(int shareId, List<Integer> groupIds) {
        ShareReachSql.replaceGroups(ShareTargetKind.KNOWLEDGE, shareId, groupIds);
    }

    /** The local ids of the federation groups one knowledge share is aimed at. */
    public List<Integer> findKbShareGroupIds(int shareId) {
        return ShareReachSql.findGroupIds(ShareTargetKind.KNOWLEDGE, shareId);
    }

    /** The uids of the federation groups one knowledge share is aimed at. */
    public List<UUID> findKbShareGroupUids(int shareId) {
        return ShareReachSql.findGroupUids(ShareTargetKind.KNOWLEDGE, shareId);
    }

    /**
     * The knowledge shares of a station that reach one partner, each with the federation groups it reaches
     * the partner through.
     *
     * @param stationId the serving station
     * @param partnerId the serving station's row of the partner
     * @return the shares reaching it
     */
    public List<Reached<FederationShare>> findKbSharesReaching(int stationId, int partnerId) {
        return sharesReaching(
                "federation_kb_share",
                FEDERATION_KB_SHARE_COLUMNS,
                ShareTargetKind.KNOWLEDGE,
                FederationShare.mapKb(),
                stationId,
                partnerId);
    }

    /**
     * The quiz catalog shares of a station that reach one partner, each with the federation groups it
     * reaches the partner through.
     *
     * @param stationId the serving station
     * @param partnerId the serving station's row of the partner
     * @return the shares reaching it
     */
    public List<Reached<FederationShare>> findQuizSharesReaching(int stationId, int partnerId) {
        return sharesReaching(
                "federation_quiz_share",
                FEDERATION_QUIZ_SHARE_COLUMNS,
                ShareTargetKind.QUIZ,
                FederationShare.mapQuiz(),
                stationId,
                partnerId);
    }

    /**
     * The test protocol shares of a station that reach one partner, each with the federation groups it
     * reaches the partner through.
     *
     * @param stationId the serving station
     * @param partnerId the serving station's row of the partner
     * @return the shares reaching it
     */
    public List<Reached<FederationShare>> findProtocolSharesReaching(int stationId, int partnerId) {
        return sharesReaching(
                "federation_protocol_share",
                FEDERATION_PROTOCOL_SHARE_COLUMNS,
                ShareTargetKind.PROTOCOL,
                FederationShare.mapProtocol(),
                stationId,
                partnerId);
    }

    private static List<Reached<FederationShare>> sharesReaching(
            String table,
            String columns,
            ShareTargetKind kind,
            RowMapping<FederationShare> mapping,
            int stationId,
            int partnerId) {
        return query(
                        "SELECT %s, %s FROM %s s WHERE s.station_id = :station_id AND %s ORDER BY s.id;",
                        SqlSupport.alias("s", columns),
                        ShareReachSql.viaGroups(kind, "s.share_scope", "s.id", ":partner_id"),
                        table,
                        ShareReachSql.reaches(kind, "s.share_scope", "s.id", ":partner_id"))
                .single(call().bind("station_id", stationId).bind("partner_id", partnerId))
                .map(row -> new Reached<>(mapping.map(row), ShareReachSql.viaGroups(row)))
                .all();
    }

    /**
     * Sets who one quiz catalog share reaches: its scope, the partners and the federation groups it targets.
     *
     * @param shareId    the share
     * @param scope      every partner, or the ones named
     * @param partnerIds the partners named, kept only with a specific scope
     * @param groupIds   the local ids of the groups named, kept only with a specific scope
     */
    public void setQuizShareAudience(int shareId, ShareScope scope, List<Integer> partnerIds, List<Integer> groupIds) {
        setAudience("federation_quiz_share", ShareTargetKind.QUIZ, shareId, scope, partnerIds, groupIds);
    }

    /**
     * Sets who one test protocol share reaches: its scope, the partners and the federation groups it targets.
     *
     * @param shareId    the share
     * @param scope      every partner, or the ones named
     * @param partnerIds the partners named, kept only with a specific scope
     * @param groupIds   the local ids of the groups named, kept only with a specific scope
     */
    public void setProtocolShareAudience(
            int shareId, ShareScope scope, List<Integer> partnerIds, List<Integer> groupIds) {
        setAudience("federation_protocol_share", ShareTargetKind.PROTOCOL, shareId, scope, partnerIds, groupIds);
    }

    private static void setAudience(
            String table,
            ShareTargetKind kind,
            int shareId,
            ShareScope scope,
            List<Integer> partnerIds,
            List<Integer> groupIds) {
        query("UPDATE %s SET share_scope = :share_scope WHERE id = :id;", table)
                .single(call().bind("id", shareId).bind("share_scope", scope))
                .update();
        boolean specific = scope == ShareScope.SPECIFIC;
        ShareReachSql.replacePartners(kind, shareId, specific ? partnerIds : List.of());
        ShareReachSql.replaceGroups(kind, shareId, specific ? groupIds : List.of());
    }

    /** The partners one quiz catalog share is aimed at. */
    public List<Integer> findQuizShareTargets(int shareId) {
        return ShareReachSql.findPartnerIds(ShareTargetKind.QUIZ, shareId);
    }

    /** The uids of the federation groups one quiz catalog share is aimed at. */
    public List<UUID> findQuizShareGroupUids(int shareId) {
        return ShareReachSql.findGroupUids(ShareTargetKind.QUIZ, shareId);
    }

    /** The partners one test protocol share is aimed at. */
    public List<Integer> findProtocolShareTargets(int shareId) {
        return ShareReachSql.findPartnerIds(ShareTargetKind.PROTOCOL, shareId);
    }

    /** The uids of the federation groups one test protocol share is aimed at. */
    public List<UUID> findProtocolShareGroupUids(int shareId) {
        return ShareReachSql.findGroupUids(ShareTargetKind.PROTOCOL, shareId);
    }

    public boolean deleteKbShare(int id, int stationId) {
        return query("DELETE FROM federation_kb_share WHERE id = :id AND station_id = :station_id;")
                .single(call().bind("id", id).bind("station_id", stationId))
                .delete()
                .changed();
    }

    public List<FederationShare> findQuizShares(int stationId) {
        return query(
                        "SELECT %s FROM federation_quiz_share WHERE station_id = :station_id;",
                        FEDERATION_QUIZ_SHARE_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(FederationShare.mapQuiz())
                .all();
    }

    public FederationShare createQuizShare(int stationId, int catalogId, ShareScope shareScope) {
        return insertReturning(
                """
                INSERT INTO federation_quiz_share(station_id, catalog_id, share_scope)
                VALUES (:station_id, :catalog_id, :share_scope) RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("catalog_id", catalogId)
                        .bind("share_scope", shareScope),
                FederationShare.mapQuiz(),
                FEDERATION_QUIZ_SHARE_COLUMNS);
    }

    public boolean deleteQuizShare(int id, int stationId) {
        return query("DELETE FROM federation_quiz_share WHERE id = :id AND station_id = :station_id;")
                .single(call().bind("id", id).bind("station_id", stationId))
                .delete()
                .changed();
    }

    public List<FederationShare> findProtocolShares(int stationId) {
        return query(
                        "SELECT %s FROM federation_protocol_share WHERE station_id = :station_id;",
                        FEDERATION_PROTOCOL_SHARE_COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(FederationShare.mapProtocol())
                .all();
    }

    public FederationShare createProtocolShare(int stationId, int protocolId, ShareScope shareScope) {
        return insertReturning(
                """
                INSERT INTO federation_protocol_share(station_id, protocol_id, share_scope)
                VALUES (:station_id, :protocol_id, :share_scope) RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("protocol_id", protocolId)
                        .bind("share_scope", shareScope),
                FederationShare.mapProtocol(),
                FEDERATION_PROTOCOL_SHARE_COLUMNS);
    }

    public boolean deleteProtocolShare(int id, int stationId) {
        return query("DELETE FROM federation_protocol_share WHERE id = :id AND station_id = :station_id;")
                .single(call().bind("id", id).bind("station_id", stationId))
                .delete()
                .changed();
    }

    public List<FederationMetadataCache> findCachedMetadata(int partnerId, ContentType contentType) {
        return query(
                        "SELECT %s FROM federation_metadata_cache WHERE partner_id = :partner_id AND content_type = :content_type ORDER BY title;",
                        FEDERATION_METADATA_CACHE_COLUMNS)
                .single(call().bind("partner_id", partnerId).bind("content_type", contentType))
                .map(FederationMetadataCache.map())
                .all();
    }

    public void upsertMetadataCache(
            int partnerId, ContentType contentType, int remoteId, String title, String description) {
        query("""
                INSERT INTO federation_metadata_cache(partner_id, content_type, remote_id, title, description, cached_at)
                VALUES (:partner_id, :content_type, :remote_id, :title, :description, now())
                ON CONFLICT (partner_id, content_type, remote_id)
                DO UPDATE SET title = :title, description = :description, cached_at = now();""")
                .single(call().bind("partner_id", partnerId)
                        .bind("content_type", contentType)
                        .bind("remote_id", remoteId)
                        .bind("title", title)
                        .bind("description", description))
                .insert();
    }

    public void clearMetadataCache(int partnerId) {
        query("DELETE FROM federation_metadata_cache WHERE partner_id = :partner_id;")
                .single(call().bind("partner_id", partnerId))
                .delete();
    }

    public Optional<FederationPartner> findPartnerByRemoteStationUid(UUID remoteStationUid) {
        return query(
                        "SELECT %s FROM federation_partner WHERE partner_station_id = :partner_station_id::UUID AND status = 'ACTIVE' LIMIT 1;",
                        FEDERATION_PARTNER_COLUMNS)
                .single(call().bind("partner_station_id", remoteStationUid, UUID_STRING))
                .map(FederationPartner.map())
                .first();
    }

    /**
     * Looks up the federation partner row for a specific (local, remote) station pair. Used by
     * the request authenticator to disambiguate when more than one local station partners with
     * the same remote station - a situation that arises after a cross-instance transfer turns
     * several previously-local partnerships of the moved station into cross-instance ones.
     */
    public Optional<FederationPartner> findPartnerByLocalAndRemoteStationUid(
            UUID localStationUid, UUID remoteStationUid) {
        return query("""
                        SELECT %s FROM federation_partner fp
                        JOIN station s ON s.id = fp.station_id
                        WHERE s.uid = :local_station_uid::UUID
                          AND fp.partner_station_id = :remote_station_uid::UUID
                          AND fp.status = 'ACTIVE'
                        LIMIT 1;
                        """, alias("fp", FEDERATION_PARTNER_COLUMNS))
                .single(call().bind("local_station_uid", localStationUid, UUID_STRING)
                        .bind("remote_station_uid", remoteStationUid, UUID_STRING))
                .map(FederationPartner.map())
                .first();
    }

    public Optional<FederationPartner> findPartnerByStationAndRemoteUid(int stationId, UUID remoteStationUid) {
        return query(
                        "SELECT %s FROM federation_partner WHERE station_id = :station_id AND partner_station_id = :partner_station_id::uuid LIMIT 1;",
                        FEDERATION_PARTNER_COLUMNS)
                .single(call().bind("station_id", stationId).bind("partner_station_id", remoteStationUid, UUID_STRING))
                .map(FederationPartner.map())
                .first();
    }

    public String getWebhookUrl(int partnerId) {
        return query("SELECT webhook_url FROM federation_partner WHERE id = :id;")
                .single(call().bind("id", partnerId))
                .map(row -> row.getString("webhook_url"))
                .first()
                .orElse(null);
    }

    public void setWebhookUrl(int partnerId, String webhookUrl) {
        query("UPDATE federation_partner SET webhook_url = :webhook_url, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", partnerId).bind("webhook_url", webhookUrl))
                .update();
    }

    public void updateLastSyncAt(int partnerId) {
        query("UPDATE federation_partner SET last_sync_at = now(), updated_at = now() WHERE id = :id;")
                .single(call().bind("id", partnerId))
                .update();
    }

    public void logChange(int stationId, ContentType contentType, int contentId, ChangeType changeType) {
        query("""
                INSERT INTO federation_change_log(station_id, content_type, content_id, change_type)
                VALUES (:station_id, :content_type, :content_id, :change_type);""")
                .single(call().bind("station_id", stationId)
                        .bind("content_type", contentType)
                        .bind("content_id", contentId)
                        .bind("change_type", changeType))
                .insert();
    }

    public List<FederationChangeLog> findChangesSince(int stationId, Instant since) {
        return query(
                        "SELECT %s FROM federation_change_log WHERE station_id = :station_id AND changed_at > :since ORDER BY changed_at;",
                        FEDERATION_CHANGE_LOG_COLUMNS)
                .single(call().bind("station_id", stationId).bind("since", since, INSTANT_TIMESTAMP))
                .map(FederationChangeLog.map())
                .all();
    }

    public int countPendingRequests(UUID stationUid) {
        return count(
                "SELECT count(*) AS cnt FROM federation_partner WHERE partner_station_id = :uid::UUID AND status = 'PENDING';",
                call().bind("uid", stationUid, UUID_STRING));
    }
}
