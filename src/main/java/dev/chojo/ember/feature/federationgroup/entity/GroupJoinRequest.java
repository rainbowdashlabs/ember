/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import dev.chojo.ember.feature.federation.entity.FederationContract;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/**
 * A station's request to join a federation group this instance hosts.
 *
 * @param id                  the request
 * @param groupId             the group asked
 * @param stationUid          the asking station
 * @param remoteHost          where its instance is reached, or {@code null} when it lives here
 * @param stationName         its name as sent
 * @param stationPublicKey    its federation key
 * @param remoteInstanceKey   the discovery key of its instance, or {@code null} for a station here
 * @param contract            the contract its instance spoke, or {@code null} for a station here
 * @param message             what it wrote to the managers, empty when nothing
 * @param membershipSignature its signature over the group uid, its uid and its key
 * @param status              whether and how the request was answered
 * @param answeredBy          the manager station that answered, or {@code null}
 * @param createdAt           when it was received
 * @param answeredAt          when it was answered, or {@code null} while pending
 */
public record GroupJoinRequest(
        int id,
        int groupId,
        UUID stationUid,
        @Nullable String remoteHost,
        String stationName,
        String stationPublicKey,
        @Nullable String remoteInstanceKey,
        @Nullable FederationContract contract,
        String message,
        String membershipSignature,
        GroupRequestStatus status,
        @Nullable UUID answeredBy,
        Instant createdAt,
        @Nullable Instant answeredAt) {

    /** How long a decline keeps the same station from asking again. */
    public static final Duration DECLINE_COOLDOWN = Duration.ofDays(30);

    /** How long a request waits for an answer before it is declined for its age. */
    public static final Duration MAX_WAIT = Duration.ofDays(60);

    public static RowMapping<GroupJoinRequest> map() {
        return row -> new GroupJoinRequest(
                row.getInt("id"),
                row.getInt("group_id"),
                row.get("station_uid", UUID_STRING),
                row.getString("remote_host"),
                row.getString("station_name"),
                row.getString("station_public_key"),
                row.getString("remote_instance_key"),
                FederationContract.fromJson(row.getString("contract")),
                row.getString("message"),
                row.getString("membership_signature"),
                row.getEnum("status", GroupRequestStatus.class),
                row.get("answered_by", UUID_STRING),
                row.get("created_at", INSTANT_TIMESTAMP),
                row.get("answered_at", INSTANT_TIMESTAMP));
    }

    /**
     * The same request with the asking station placed at another address, as an instance other than the one that
     * recorded it sees the station.
     *
     * @param remoteHost where the asking station's instance is reached, or {@code null} for the instance reading it
     * @return the request
     */
    public GroupJoinRequest withRemoteHost(@Nullable String remoteHost) {
        return new GroupJoinRequest(
                id,
                groupId,
                stationUid,
                remoteHost,
                stationName,
                stationPublicKey,
                remoteInstanceKey,
                contract,
                message,
                membershipSignature,
                status,
                answeredBy,
                createdAt,
                answeredAt);
    }

    /**
     * Whether a decline of this request still keeps the same station from asking again.
     *
     * @param now the moment asked about
     * @return true for a decline less than {@link #DECLINE_COOLDOWN} ago
     */
    public boolean coolingDown(Instant now) {
        Instant answered = answeredAt;
        return status == GroupRequestStatus.DECLINED
                && answered != null
                && answered.plus(DECLINE_COOLDOWN).isAfter(now);
    }
}
