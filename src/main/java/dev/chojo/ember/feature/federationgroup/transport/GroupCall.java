/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.UUID;

/**
 * A station's signed call to the instance hosting a federation group.
 *
 * <p>No partnership carries it: a station asking to join has none yet, and a member's pairs may still wait for
 * their first answer. What stands in for a partner session is the station's signature over the call, checked
 * against the key the host keeps for the member, and for a station asking to join also the discovery key of
 * its instance, which the host knows from discovery.
 *
 * @param groupUid          the group
 * @param stationUid        the calling station
 * @param action            what it asks
 * @param payload           the details of the call as JSON, empty when it has none
 * @param issuedAt          when it was signed
 * @param nonce             a value used once
 * @param instanceKey       the discovery key of the calling instance, for a station asking to join
 * @param stationSignature  the station's signature
 * @param instanceSignature the calling instance's signature, for a station asking to join
 */
public record GroupCall(
        UUID groupUid,
        UUID stationUid,
        GroupAction action,
        String payload,
        Instant issuedAt,
        String nonce,
        @Nullable String instanceKey,
        String stationSignature,
        @Nullable String instanceSignature) {

    GroupCall withSignatures(String stationSignature, @Nullable String instanceSignature) {
        return new GroupCall(
                groupUid,
                stationUid,
                action,
                payload,
                issuedAt,
                nonce,
                instanceKey,
                stationSignature,
                instanceSignature);
    }
}
