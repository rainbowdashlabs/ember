/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.feature.discovery.service.DiscoverySigningService;
import dev.chojo.ember.feature.federation.service.FederationSigningService;
import dev.chojo.ember.feature.federation.service.StationSigner;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.RandomTokens;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;

/**
 * Signs and checks the calls stations make to the instance hosting a federation group. The signed text is the
 * call's fields as a JSON array, so no value can run into the next.
 */
@Singleton
public class GroupCallSigner {
    private static final Logger log = LoggerFactory.getLogger(GroupCallSigner.class);

    private final StationSigner signer;
    private final FederationSigningService federationSigning;
    private final DiscoverySigningService discoverySigning;

    @Inject
    public GroupCallSigner(
            StationSigner signer,
            FederationSigningService federationSigning,
            DiscoverySigningService discoverySigning) {
        this.signer = signer;
        this.federationSigning = federationSigning;
        this.discoverySigning = discoverySigning;
    }

    /**
     * A call of a station of this instance, signed by the station and, for a station asking to join, by this
     * instance as well.
     *
     * @param stationId  the calling station
     * @param stationUid its identity
     * @param groupUid   the group
     * @param action     what it asks
     * @param payload    the details as JSON, empty when none
     * @return the signed call
     */
    public GroupCall sign(int stationId, UUID stationUid, UUID groupUid, GroupAction action, String payload) {
        boolean asInstance = joining(action);
        signer.ensurePublicKey(stationId);
        var unsigned = new GroupCall(
                groupUid,
                stationUid,
                action,
                payload,
                Instant.now(),
                RandomTokens.urlSafe(24),
                asInstance ? discoverySigning.publicKeyBase64() : null,
                "",
                null);
        String text = payloadOf(unsigned);
        return unsigned.withSignatures(
                signer.signEnrollment(stationId, text), asInstance ? discoverySigning.sign(text) : null);
    }

    /**
     * Whether the station signature of a call fits a key.
     *
     * @param call the call
     * @param key  the key the station is held under
     * @return true when it does
     */
    public boolean stationHolds(GroupCall call, String key) {
        return federationSigning.enrollmentSignatureHolds(payloadOf(call), call.stationSignature(), key);
    }

    /**
     * Whether the instance signature of a call fits the instance key it names.
     *
     * @param call the call
     * @return true when it does
     */
    public boolean instanceHolds(GroupCall call) {
        String key = call.instanceKey();
        String signature = call.instanceSignature();
        if (key == null || signature == null) return false;
        try {
            return discoverySigning.verify(payloadOf(call), signature, key);
        } catch (RuntimeException e) {
            log.warn("A call about a federation group carried an instance signature that could not be read");
            return false;
        }
    }

    /**
     * Whether a call is one a station makes before it is a member, and so signs as its instance as well.
     *
     * @param action what the call asks
     * @return true for asking to join and joining with an invite
     */
    public static boolean joining(GroupAction action) {
        return action == GroupAction.REQUEST || action == GroupAction.JOIN;
    }

    static String payloadOf(GroupCall call) {
        return text(
                "federation-group-call",
                call.groupUid(),
                call.stationUid(),
                call.action(),
                call.payload(),
                call.issuedAt(),
                call.nonce(),
                call.instanceKey());
    }

    private static String text(@Nullable Object... parts) {
        return Json.MAPPER.writeValueAsString(Arrays.stream(parts)
                .map(part -> part == null ? "" : part.toString())
                .toList());
    }
}
