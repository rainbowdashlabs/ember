/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.discovery.service;

import dev.chojo.ember.feature.discovery.entity.DiscoveryGroupCard;
import dev.chojo.ember.feature.discovery.entity.DiscoveryPeer;
import dev.chojo.ember.feature.discovery.entity.DiscoveryStationCard;
import dev.chojo.ember.feature.discovery.protocol.DiscoveryStationsResponse;
import dev.chojo.ember.feature.discovery.repository.DiscoveryGroupCacheRepository;
import dev.chojo.ember.feature.discovery.repository.DiscoveryPeerRepository;
import dev.chojo.ember.feature.discovery.repository.DiscoveryStationCacheRepository;
import dev.chojo.ember.feature.federation.service.PairRequestPeers;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Fetches the {@code /public/discovery/stations} endpoint of every reachable peer and
 * refreshes the local cache of its station cards and of the federation group cards it hosts.
 *
 * <p>Failures bump {@code reachable=false} and decrement reputation. Successful fetches
 * upsert each card, prune entries the peer no longer reports together with their logo copies, and
 * bring the logo copies of the remaining cards up to date through {@link RemoteStationLogoService} and
 * {@link RemoteGroupLogoService}. A group card without a name or with an identifier that is none is passed
 * over, and no group card of an instance this one refuses to deal with is kept, since none of its groups may
 * be joined.
 */
@Singleton
public class DiscoveryStationFetcher {
    private static final Logger log = LoggerFactory.getLogger(DiscoveryStationFetcher.class);
    private static final String STATIONS_PATH = "/api/v1/public/discovery/stations";

    private final DiscoveryHttpClient httpClient;
    private final DiscoveryPeerRepository peerRepository;
    private final DiscoveryStationCacheRepository cacheRepository;
    private final DiscoveryReputationService reputationService;
    private final DiscoverySettingsService settingsService;
    private final RemoteStationLogoService logos;
    private final DiscoveryGroupCacheRepository groupCache;
    private final RemoteGroupLogoService groupLogos;
    private final PairRequestPeers pairPeers;

    @Inject
    public DiscoveryStationFetcher(
            DiscoveryHttpClient httpClient,
            DiscoveryPeerRepository peerRepository,
            DiscoveryStationCacheRepository cacheRepository,
            DiscoveryReputationService reputationService,
            DiscoverySettingsService settingsService,
            RemoteStationLogoService logos,
            DiscoveryGroupCacheRepository groupCache,
            RemoteGroupLogoService groupLogos,
            PairRequestPeers pairPeers) {
        this.httpClient = httpClient;
        this.peerRepository = peerRepository;
        this.cacheRepository = cacheRepository;
        this.reputationService = reputationService;
        this.settingsService = settingsService;
        this.logos = logos;
        this.groupCache = groupCache;
        this.groupLogos = groupLogos;
        this.pairPeers = pairPeers;
    }

    /**
     * Refreshes the station cache for one peer. Safe to call concurrently for different
     * peers; do not call concurrently for the same peer.
     *
     * @return number of cards fetched, or -1 on failure
     */
    public int refresh(DiscoveryPeer peer) {
        if (!settingsService.isEnabled()) return 0;
        if (peer.blocked()) return 0;

        var response = httpClient.get(peer.baseUrl(), STATIONS_PATH, DiscoveryStationsResponse.class);
        if (response == null) {
            peerRepository.markUnreachable(peer.publicKey());
            reputationService.recordTimeout(peer.publicKey());
            return -1;
        }

        Instant now = Instant.now();
        List<String> presentUids = new ArrayList<>();
        List<DiscoveryStationCard> cards = response.stations();
        for (var card : cards) {
            if (card == null || card.stationUid() == null) continue;
            cacheRepository.upsert(peer.publicKey(), card, now);
            presentUids.add(card.stationUid());
        }
        for (var dropped : cacheRepository.deleteMissing(peer.publicKey(), presentUids)) {
            logos.forget(peer.publicKey(), dropped);
        }
        refreshGroups(peer, response.groups(), now);
        peerRepository.markReached(peer.publicKey(), now);
        reputationService.recordSuccessfulFetch(peer.publicKey());
        logos.refresh(peer, now);
        groupLogos.refresh(peer, now);
        return cards.size();
    }

    private void refreshGroups(DiscoveryPeer peer, List<DiscoveryGroupCard> cards, Instant now) {
        List<String> present = new ArrayList<>();
        for (var card : refuses(peer) ? List.<DiscoveryGroupCard>of() : cards) {
            groupUidOf(card).ifPresent(groupUid -> {
                groupCache.upsert(peer.publicKey(), groupUid, card, now);
                present.add(groupUid.toString());
            });
        }
        for (var dropped : groupCache.deleteMissing(peer.publicKey(), present)) {
            groupLogos.forget(peer.publicKey(), dropped);
        }
    }

    private static Optional<UUID> groupUidOf(@Nullable DiscoveryGroupCard card) {
        if (card == null || !card.complete()) return Optional.empty();
        try {
            return Optional.of(UUID.fromString(card.groupUid()));
        } catch (IllegalArgumentException notAnIdentifier) {
            return Optional.empty();
        }
    }

    private boolean refuses(DiscoveryPeer peer) {
        return pairPeers.standingOf(peer.publicKey()) instanceof PairRequestPeers.Standing.Blocked
                || pairPeers.refusesAddress(peer.baseUrl());
    }

    /**
     * Walks every reachable peer once. Errors per peer are isolated.
     */
    public int refreshAll() {
        if (!settingsService.isEnabled()) return 0;
        int total = 0;
        for (var peer : peerRepository.findReachable()) {
            try {
                int n = refresh(peer);
                if (n > 0) total += n;
            } catch (Exception e) {
                log.warn("Failed to refresh stations for peer {}: {}", peer.baseUrl(), e.getMessage());
            }
        }
        return total;
    }
}
