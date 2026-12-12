/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.feature.federation.service.FederationSigningService;
import dev.chojo.ember.feature.federation.service.StationSigner;
import dev.chojo.ember.util.Json;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Signs and checks a station's statement that it is a member of a federation group under a given key.
 *
 * <p>The statement is made by the station itself and kept by the host with the membership, so a host cannot
 * enter a station into its roster, or swap the key of a member, without the signature failing to fit.
 */
@Singleton
public class GroupSignatures {
    private final StationSigner signer;
    private final FederationSigningService signing;

    @Inject
    public GroupSignatures(StationSigner signer, FederationSigningService signing) {
        this.signer = signer;
        this.signing = signing;
    }

    /**
     * A station of this instance states that it is a member of a group, under its federation key.
     *
     * @param stationId  the station
     * @param stationUid its identity
     * @param groupUid   the group
     * @return the station's key and its signature over the statement
     */
    public SignedMembership signMembership(int stationId, UUID stationUid, UUID groupUid) {
        String key = signer.ensurePublicKey(stationId);
        return new SignedMembership(key, signer.signStatement(stationId, statement(groupUid, stationUid, key)));
    }

    /**
     * The federation key of a station of this instance.
     *
     * @param stationId the station
     * @return its public key
     */
    public String publicKeyOf(int stationId) {
        return signer.ensurePublicKey(stationId);
    }

    /**
     * Whether a membership statement fits the key it names.
     *
     * @param groupUid   the group
     * @param stationUid the member station
     * @param publicKey  the key the membership is held under
     * @param signature  the station's signature
     * @return true when the station signed exactly this membership with that key
     */
    public boolean membershipHolds(UUID groupUid, UUID stationUid, String publicKey, @Nullable String signature) {
        return signing.statementHolds(statement(groupUid, stationUid, publicKey), signature, publicKey);
    }

    static String statement(UUID groupUid, UUID stationUid, String publicKey) {
        return Json.MAPPER.writeValueAsString(
                List.of("federation-group-membership", groupUid.toString(), stationUid.toString(), publicKey));
    }

    /**
     * A key and the station's signature over its membership under it.
     *
     * @param publicKey the station's federation key
     * @param signature its signature over the membership statement
     */
    public record SignedMembership(String publicKey, String signature) {}
}
