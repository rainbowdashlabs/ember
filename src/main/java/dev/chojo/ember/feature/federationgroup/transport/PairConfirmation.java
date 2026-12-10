/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.feature.federation.entity.FederationContract;

import java.time.Instant;
import java.util.UUID;

/**
 * A member station's request to the instance of another member to confirm their group pair.
 *
 * @param groupUid       the group holding the pair
 * @param fromStationUid the asking station
 * @param toStationUid   the station asked
 * @param contract       the federation contract the asking instance speaks
 * @param issuedAt       when it was signed
 * @param nonce          a value used once
 * @param signature      the asking station's signature, under the key the roster holds for it
 */
public record PairConfirmation(
        UUID groupUid,
        UUID fromStationUid,
        UUID toStationUid,
        FederationContract contract,
        Instant issuedAt,
        String nonce,
        String signature) {}
