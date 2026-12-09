/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.federation.service.FederationSigningService;
import dev.chojo.ember.feature.federation.service.StationSigner;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.service.Roster;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.WebOrigins;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.Optional;

/**
 * Seals the rosters of the groups this instance hosts with the host station's key, and opens the rosters other
 * hosts send.
 *
 * <p>The seal is the host station's signature over the exact text that travels, so nothing is re-encoded
 * between signing and checking.
 */
@Singleton
public class RosterSeal {
    /** The longest roster text read; a group at its member limit stays well below it. */
    static final int MAX_PAYLOAD_LENGTH = 2 * 1024 * 1024;

    private static final Logger log = LoggerFactory.getLogger(RosterSeal.class);
    private static final String DOMAIN = "federation-group-roster\n";

    private final StationSigner signer;
    private final FederationSigningService signing;
    private final StationRepository stations;
    private final String localBaseUrl;

    @Inject
    public RosterSeal(StationSigner signer, FederationSigningService signing, StationRepository stations, Api api) {
        this.signer = signer;
        this.signing = signing;
        this.stations = stations;
        this.localBaseUrl = WebOrigins.stripTrailingSlash(api.baseUrl());
    }

    /**
     * Seals the roster of a group this instance hosts.
     *
     * @param roster the roster
     * @param ended  whether the group is gone with this version
     * @return the sealed roster
     */
    public SignedRoster seal(Roster roster, boolean ended) {
        return seal(roster, ended, Instant.now());
    }

    SignedRoster seal(Roster roster, boolean ended, Instant issuedAt) {
        var group = roster.group();
        int hostStationId = stations.findByUid(group.hostStationUid())
                .orElseThrow(() -> new IllegalStateException("The host of group " + group.uid() + " is not here"))
                .id();
        var document = new RosterDocument(
                group.uid(),
                group.name(),
                group.description(),
                group.hostStationUid(),
                localBaseUrl,
                group.hostPublicKey(),
                group.rosterVersion(),
                group.joinPolicy(),
                group.discoveryVisibility(),
                group.intendedCapabilities(),
                ended,
                roster.members().stream().map(this::member).toList(),
                roster.exclusions().stream()
                        .map(exclusion ->
                                new RosterDocument.Exclusion(exclusion.stationUid(), exclusion.excludedStationUid()))
                        .toList(),
                issuedAt);
        String payload = Json.MAPPER.writeValueAsString(document);
        return new SignedRoster(payload, signer.signEnrollment(hostStationId, DOMAIN + payload));
    }

    private RosterDocument.Member member(GroupMember member) {
        String remoteHost = member.remoteHost();
        return new RosterDocument.Member(
                member.stationUid(),
                remoteHost == null ? localBaseUrl : remoteHost,
                member.stationName(),
                member.stationPublicKey(),
                member.role(),
                member.joinedAt(),
                member.membershipSignature());
    }

    /**
     * Reads a roster without checking its seal.
     *
     * @param signed the roster as it arrived
     * @return the roster, or empty when it cannot be read
     */
    public Optional<RosterDocument> open(SignedRoster signed) {
        String payload = signed.payload();
        if (payload == null || payload.length() > MAX_PAYLOAD_LENGTH) return Optional.empty();
        try {
            var document = Json.MAPPER.readValue(payload, RosterDocument.class);
            if (document.groupUid() == null
                    || document.hostStationUid() == null
                    || document.hostBaseUrl() == null
                    || document.hostPublicKey() == null
                    || document.members() == null
                    || document.exclusions() == null
                    || document.members().stream().anyMatch(RosterSeal::incomplete)
                    || document.exclusions().stream()
                            .anyMatch(exclusion -> exclusion == null
                                    || exclusion.stationUid() == null
                                    || exclusion.excludedStationUid() == null)) {
                return Optional.empty();
            }
            return Optional.of(document);
        } catch (RuntimeException e) {
            log.warn("A roster of a federation group could not be read: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private static boolean incomplete(RosterDocument.@Nullable Member member) {
        return member == null
                || member.stationUid() == null
                || member.baseUrl() == null
                || member.stationName() == null
                || member.stationPublicKey() == null
                || member.role() == null
                || member.joinedAt() == null
                || member.membershipSignature() == null;
    }

    /**
     * Whether a roster is sealed with a key.
     *
     * @param signed the roster as it arrived
     * @param key    the host station's key
     * @return true when the seal fits
     */
    public boolean sealedBy(SignedRoster signed, String key) {
        return signing.enrollmentSignatureHolds(DOMAIN + signed.payload(), signed.signature(), key);
    }

    /**
     * Where this instance is reached, as rosters name it.
     *
     * @return the base URL
     */
    public String localBaseUrl() {
        return localBaseUrl;
    }
}
