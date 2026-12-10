/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.repository;

import dev.chojo.ember.feature.federation.entity.FederationContract;
import dev.chojo.ember.feature.federationgroup.entity.GroupInvite;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinRequest;
import dev.chojo.ember.feature.federationgroup.entity.GroupRequestStatus;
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
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/**
 * How stations get into a federation group this instance hosts: the requests they send and the invite codes
 * its managers issue.
 */
@Singleton
public class GroupAdmissionRepository {
    private static final String REQUEST_TABLE = "federation_group_request";
    private static final String REQUEST_COLUMNS = """
            id, group_id, station_uid, remote_host, station_name, station_public_key, remote_instance_key, \
            contract, message, membership_signature, status, answered_by, created_at, answered_at""";
    private static final String INVITE_COLUMNS =
            "id, group_id, token_hash, created_by, created_at, expires_at, used_at, used_by";

    /**
     * A request as it arrives.
     *
     * @param stationUid          the asking station
     * @param remoteHost          where its instance is reached, or {@code null} when it lives here
     * @param stationName         its name as sent
     * @param stationPublicKey    its federation key
     * @param remoteInstanceKey   the discovery key of its instance, or {@code null} for a station here
     * @param contract            the contract its instance spoke, or {@code null} for a station here
     * @param message             what it wrote to the managers
     * @param membershipSignature its signature over the group uid, its uid and its key
     */
    public record NewRequest(
            UUID stationUid,
            @Nullable String remoteHost,
            String stationName,
            String stationPublicKey,
            @Nullable String remoteInstanceKey,
            @Nullable FederationContract contract,
            String message,
            String membershipSignature) {}

    /**
     * Records a request to join a group. A request the same station sent before, answered or not, is replaced
     * and starts over as pending.
     *
     * @param groupId the group asked
     * @param request the request
     * @return the pending request
     */
    public GroupJoinRequest recordRequest(int groupId, NewRequest request) {
        return insertReturning(
                """
                INSERT INTO federation_group_request(group_id, station_uid, remote_host, station_name,
                                                     station_public_key, remote_instance_key, contract, message,
                                                     membership_signature)
                VALUES (:group_id, :station_uid::UUID, :remote_host, :station_name, :station_public_key,
                        :remote_instance_key, :contract::JSONB, :message, :membership_signature)
                ON CONFLICT (group_id, station_uid) DO UPDATE
                SET remote_host          = excluded.remote_host,
                    station_name         = excluded.station_name,
                    station_public_key   = excluded.station_public_key,
                    remote_instance_key  = excluded.remote_instance_key,
                    contract             = excluded.contract,
                    message              = excluded.message,
                    membership_signature = excluded.membership_signature,
                    status               = 'PENDING',
                    answered_by          = NULL,
                    created_at           = now(),
                    answered_at          = NULL
                RETURNING %s;""",
                call().bind("group_id", groupId)
                        .bind("station_uid", request.stationUid(), UUID_STRING)
                        .bind("remote_host", request.remoteHost())
                        .bind("station_name", request.stationName())
                        .bind("station_public_key", request.stationPublicKey())
                        .bind("remote_instance_key", request.remoteInstanceKey())
                        .bind("contract", contractJson(request.contract()))
                        .bind("message", request.message())
                        .bind("membership_signature", request.membershipSignature()),
                GroupJoinRequest.map(),
                REQUEST_COLUMNS);
    }

    /**
     * One request by its id.
     *
     * @param id the request
     * @return the request, or empty when there is none
     */
    public Optional<GroupJoinRequest> findRequest(int id) {
        return SqlSupport.findById(REQUEST_TABLE, REQUEST_COLUMNS, id, GroupJoinRequest.map());
    }

    /**
     * The request a station sent to a group.
     *
     * @param groupId    the group
     * @param stationUid the station
     * @return its request, or empty when it sent none
     */
    public Optional<GroupJoinRequest> findRequest(int groupId, UUID stationUid) {
        return query("""
                SELECT %s FROM federation_group_request
                WHERE group_id = :group_id AND station_uid = :station_uid::UUID;""", REQUEST_COLUMNS)
                .single(call().bind("group_id", groupId).bind("station_uid", stationUid, UUID_STRING))
                .map(GroupJoinRequest.map())
                .first();
    }

    /**
     * The requests a station sent to groups this instance hosts that still wait for an answer.
     *
     * @param stationUid the station
     * @return its pending requests, the newest first
     */
    public List<GroupJoinRequest> findPendingOfStation(UUID stationUid) {
        return query("""
                SELECT %s FROM federation_group_request
                WHERE station_uid = :station_uid::UUID AND status = 'PENDING'
                ORDER BY created_at DESC, id;""", REQUEST_COLUMNS)
                .single(call().bind("station_uid", stationUid, UUID_STRING))
                .map(GroupJoinRequest.map())
                .all();
    }

    /**
     * The requests waiting for a group's managers, oldest first.
     *
     * @param groupId the group
     * @return its pending requests
     */
    public List<GroupJoinRequest> findPending(int groupId) {
        return query("""
                SELECT %s FROM federation_group_request
                WHERE group_id = :group_id AND status = 'PENDING'
                ORDER BY created_at, id;""", REQUEST_COLUMNS)
                .single(call().bind("group_id", groupId))
                .map(GroupJoinRequest.map())
                .all();
    }

    /**
     * How many requests wait for a group's managers.
     *
     * @param groupId the group
     * @return the number of pending requests
     */
    public int countPending(int groupId) {
        return SqlSupport.count(
                "SELECT count(*) FROM federation_group_request WHERE group_id = :group_id AND status = 'PENDING';",
                call().bind("group_id", groupId));
    }

    /**
     * Answers a pending request. A request answered already keeps its first answer.
     *
     * @param id         the request
     * @param status     the answer
     * @param answeredBy the manager station that answered
     * @return true when this call answered it
     */
    public boolean answer(int id, GroupRequestStatus status, UUID answeredBy) {
        return query("""
                UPDATE federation_group_request
                SET status = :status, answered_by = :answered_by::UUID, answered_at = now()
                WHERE id = :id AND status = 'PENDING';""")
                .single(call().bind("id", id).bind("status", status).bind("answered_by", answeredBy, UUID_STRING))
                .update()
                .changed();
    }

    /**
     * Declines every request that has waited since before the given moment.
     *
     * @param createdBefore the latest arrival that is declined
     * @param answeredAt    the moment the declines count from
     * @return the requests declined by this call
     */
    public List<GroupJoinRequest> declineWaitingSince(Instant createdBefore, Instant answeredAt) {
        return query("""
                UPDATE federation_group_request
                SET status = 'DECLINED', answered_at = :answered_at
                WHERE status = 'PENDING' AND created_at < :before
                RETURNING %s;""", REQUEST_COLUMNS)
                .single(call().bind("before", createdBefore, INSTANT_TIMESTAMP)
                        .bind("answered_at", answeredAt, INSTANT_TIMESTAMP))
                .map(GroupJoinRequest.map())
                .all();
    }

    /**
     * Removes the request a station still has waiting at a group, once it got in another way or was removed.
     *
     * @param groupId    the group
     * @param stationUid the station
     * @return true when one was waiting
     */
    public boolean deletePendingRequest(int groupId, UUID stationUid) {
        return query("""
                DELETE FROM federation_group_request
                WHERE group_id = :group_id AND station_uid = :station_uid::UUID AND status = 'PENDING';""")
                .single(call().bind("group_id", groupId).bind("station_uid", stationUid, UUID_STRING))
                .delete()
                .changed();
    }

    /**
     * Removes the requests answered before the given moment. Once the cooldown after a decline has passed, an
     * answered request keeps nobody from anything.
     *
     * @param answeredBefore the latest answer that is removed
     * @return how many requests were removed
     */
    public int deleteAnsweredBefore(Instant answeredBefore) {
        return query("""
                DELETE FROM federation_group_request
                WHERE status IN ('ACCEPTED', 'DECLINED') AND answered_at < :before;""")
                .single(call().bind("before", answeredBefore, INSTANT_TIMESTAMP))
                .delete()
                .rows();
    }

    /**
     * Issues an invite code.
     *
     * @param groupId   the group it admits to
     * @param tokenHash the SHA-256 of its token
     * @param createdBy the manager station issuing it
     * @param expiresAt after this it admits nobody
     * @return the invite
     */
    public GroupInvite createInvite(int groupId, String tokenHash, UUID createdBy, Instant expiresAt) {
        return insertReturning(
                """
                INSERT INTO federation_group_invite(group_id, token_hash, created_by, expires_at)
                VALUES (:group_id, :token_hash, :created_by::UUID, :expires_at)
                RETURNING %s;""",
                call().bind("group_id", groupId)
                        .bind("token_hash", tokenHash)
                        .bind("created_by", createdBy, UUID_STRING)
                        .bind("expires_at", expiresAt, INSTANT_TIMESTAMP),
                GroupInvite.map(),
                INVITE_COLUMNS);
    }

    /**
     * One invite by the hash of its token.
     *
     * @param tokenHash the SHA-256 of the token
     * @return the invite, or empty when there is none
     */
    public Optional<GroupInvite> findInvite(String tokenHash) {
        return query("SELECT %s FROM federation_group_invite WHERE token_hash = :token_hash;", INVITE_COLUMNS)
                .single(call().bind("token_hash", tokenHash))
                .map(GroupInvite.map())
                .first();
    }

    /**
     * The invites of a group that still admit a station, the newest first.
     *
     * @param groupId the group
     * @return its open invites
     */
    public List<GroupInvite> findOpenInvites(int groupId) {
        return query("""
                SELECT %s FROM federation_group_invite
                WHERE group_id = :group_id AND used_at IS NULL AND expires_at > now()
                ORDER BY created_at DESC, id DESC;""", INVITE_COLUMNS)
                .single(call().bind("group_id", groupId))
                .map(GroupInvite.map())
                .all();
    }

    /**
     * Uses an invite for a station. An invite admits one station, so a second use fails.
     *
     * @param id     the invite
     * @param usedBy the station joining with it
     * @return true when the invite was open and is now used
     */
    public boolean useInvite(int id, UUID usedBy) {
        return query("""
                UPDATE federation_group_invite SET used_at = now(), used_by = :used_by::UUID
                WHERE id = :id AND used_at IS NULL AND expires_at > now();""")
                .single(call().bind("id", id).bind("used_by", usedBy, UUID_STRING))
                .update()
                .changed();
    }

    /**
     * Withdraws an invite of a group that nobody used yet. A used invite stays as the record of who joined
     * with it.
     *
     * @param groupId the group
     * @param id      the invite
     * @return true when the group had it unused
     */
    public boolean deleteInvite(int groupId, int id) {
        return query("""
                DELETE FROM federation_group_invite
                WHERE id = :id AND group_id = :group_id AND used_at IS NULL;""")
                .single(call().bind("id", id).bind("group_id", groupId))
                .delete()
                .changed();
    }

    /**
     * Removes the invites used or expired before the given moment.
     *
     * @param before the latest use or expiry that is removed
     * @return how many invites were removed
     */
    public int deleteClosedBefore(Instant before) {
        return query("""
                DELETE FROM federation_group_invite
                WHERE coalesce(used_at, expires_at) < :before;""")
                .single(call().bind("before", before, INSTANT_TIMESTAMP))
                .delete()
                .rows();
    }

    /**
     * Removes every request and invite of a group, once another instance hosts it.
     *
     * @param groupId the group
     */
    public void deleteAllOf(int groupId) {
        query("DELETE FROM federation_group_request WHERE group_id = :group_id;")
                .single(call().bind("group_id", groupId))
                .delete();
        query("DELETE FROM federation_group_invite WHERE group_id = :group_id;")
                .single(call().bind("group_id", groupId))
                .delete();
    }

    /**
     * Every request of a group, answered or not, for handing the group to another host.
     *
     * @param groupId the group
     * @return the requests
     */
    public List<GroupJoinRequest> findAllRequests(int groupId) {
        return query("SELECT %s FROM federation_group_request WHERE group_id = :group_id ORDER BY id;", REQUEST_COLUMNS)
                .single(call().bind("group_id", groupId))
                .map(GroupJoinRequest.map())
                .all();
    }

    /**
     * Every invite of a group, used or not, for handing the group to another host.
     *
     * @param groupId the group
     * @return the invites
     */
    public List<GroupInvite> findAllInvites(int groupId) {
        return query("SELECT %s FROM federation_group_invite WHERE group_id = :group_id ORDER BY id;", INVITE_COLUMNS)
                .single(call().bind("group_id", groupId))
                .map(GroupInvite.map())
                .all();
    }

    /**
     * Takes over a request as the previous host kept it.
     *
     * @param groupId the group
     * @param request the request
     */
    public void restoreRequest(int groupId, GroupJoinRequest request) {
        query("""
                INSERT INTO federation_group_request(group_id, station_uid, remote_host, station_name,
                                                     station_public_key, remote_instance_key, contract, message,
                                                     membership_signature, status, answered_by, created_at,
                                                     answered_at)
                VALUES (:group_id, :station_uid::UUID, :remote_host, :station_name, :station_public_key,
                        :remote_instance_key, :contract::JSONB, :message, :membership_signature, :status,
                        :answered_by::UUID, :created_at, :answered_at)
                ON CONFLICT (group_id, station_uid) DO NOTHING;""")
                .single(call().bind("group_id", groupId)
                        .bind("station_uid", request.stationUid(), UUID_STRING)
                        .bind("remote_host", request.remoteHost())
                        .bind("station_name", request.stationName())
                        .bind("station_public_key", request.stationPublicKey())
                        .bind("remote_instance_key", request.remoteInstanceKey())
                        .bind("contract", contractJson(request.contract()))
                        .bind("message", request.message())
                        .bind("membership_signature", request.membershipSignature())
                        .bind("status", request.status())
                        .bind("answered_by", request.answeredBy(), UUID_STRING)
                        .bind("created_at", request.createdAt(), INSTANT_TIMESTAMP)
                        .bind("answered_at", request.answeredAt(), INSTANT_TIMESTAMP))
                .insert();
    }

    /**
     * Takes over an invite as the previous host kept it.
     *
     * @param groupId the group
     * @param invite  the invite
     */
    public void restoreInvite(int groupId, GroupInvite invite) {
        query("""
                INSERT INTO federation_group_invite(group_id, token_hash, created_by, created_at, expires_at,
                                                    used_at, used_by)
                VALUES (:group_id, :token_hash, :created_by::UUID, :created_at, :expires_at, :used_at,
                        :used_by::UUID)
                ON CONFLICT (token_hash) DO NOTHING;""")
                .single(call().bind("group_id", groupId)
                        .bind("token_hash", invite.tokenHash())
                        .bind("created_by", invite.createdBy(), UUID_STRING)
                        .bind("created_at", invite.createdAt(), INSTANT_TIMESTAMP)
                        .bind("expires_at", invite.expiresAt(), INSTANT_TIMESTAMP)
                        .bind("used_at", invite.usedAt(), INSTANT_TIMESTAMP)
                        .bind("used_by", invite.usedBy(), UUID_STRING))
                .insert();
    }

    private static @Nullable String contractJson(@Nullable FederationContract contract) {
        return contract == null ? null : contract.toJson();
    }
}
