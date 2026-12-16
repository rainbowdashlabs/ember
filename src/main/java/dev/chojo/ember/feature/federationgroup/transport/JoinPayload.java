/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.feature.federation.entity.FederationContract;
import org.jspecify.annotations.Nullable;

/**
 * What a station of another instance hands over when it asks to join or joins with an invite.
 *
 * @param baseUrl             where its instance is reached
 * @param stationName         its name
 * @param publicKey           its federation key
 * @param contract            the federation contract its instance speaks
 * @param message             what it writes to the managers, empty when nothing
 * @param membershipSignature its signature over the group uid, its uid and its key
 * @param token               the invite token, for a join with an invite
 */
public record JoinPayload(
        String baseUrl,
        String stationName,
        String publicKey,
        FederationContract contract,
        String message,
        String membershipSignature,
        @Nullable String token) {}
