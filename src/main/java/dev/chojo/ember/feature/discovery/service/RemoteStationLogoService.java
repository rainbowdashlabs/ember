/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.discovery.service;

import dev.chojo.ember.feature.discovery.entity.DiscoveryPeer;
import dev.chojo.ember.feature.discovery.repository.DiscoveryStationCacheRepository;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.lifecycle.TaskScheduler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;

/**
 * The copies this instance keeps of the logos other instances publish for their stations, kept as
 * {@link RemoteLogoCopies} describes.
 *
 * <p>Copies are kept per instance and station, under a short fingerprint of the instance's public key
 * followed by the station identifier. That fingerprint is also how a copy is addressed from the page.
 */
@Singleton
public class RemoteStationLogoService {
    /** How long a logo is taken as it is before it is asked for again: as long as the cards are. */
    public static final Duration RECHECK_AFTER = RemoteLogoCopies.RECHECK_AFTER;

    static final int MAX_LOGO_BYTES = RemoteLogoCopies.MAX_LOGO_BYTES;
    static final int PARALLEL_FETCHES = RemoteLogoCopies.PARALLEL_FETCHES;
    private static final int DISPLAY_SIZE = 128;
    private static final String PUBLIC_PATH = "/api/v1/public/discovery/remote/";

    private final RemoteLogoCopies copies;

    @Inject
    public RemoteStationLogoService(
            DiscoveryHttpClient httpClient,
            ImageVariants images,
            DiscoveryStationCacheRepository cacheRepository,
            TaskScheduler scheduler) {
        this(httpClient, images, cacheRepository, scheduler.executor());
    }

    /**
     * Builds the service on the given executor, so a test can run the fetches one after the other.
     */
    RemoteStationLogoService(
            DiscoveryHttpClient httpClient,
            ImageVariants images,
            DiscoveryStationCacheRepository cacheRepository,
            Executor executor) {
        this.copies = new RemoteLogoCopies(httpClient, images, cacheRepository.logos(), executor, "");
    }

    /**
     * The short fingerprint of an instance's public key its logo copies are filed and addressed under.
     */
    public static String fingerprint(String instancePublicKey) {
        return RemoteLogoCopies.fingerprint(instancePublicKey);
    }

    /**
     * Where the discovery page finds the copy of a station's logo kept here.
     */
    public static String publicAddress(String instancePublicKey, UUID stationUid) {
        return PUBLIC_PATH + fingerprint(instancePublicKey) + "/" + stationUid + "/logo?size=" + DISPLAY_SIZE;
    }

    /**
     * Brings the copies of a peer's station logos up to date, for every card of it that is due.
     *
     * @param peer the peer whose cards were just stored
     * @param now  the time the cards were stored
     */
    public void refresh(DiscoveryPeer peer, Instant now) {
        copies.refresh(peer, now);
    }

    /**
     * The copy of a station's logo kept here.
     *
     * @param fingerprint the instance's fingerprint, as {@link #publicAddress} writes it
     * @param stationUid  the station
     * @param size        the size asked for; {@code 0} for the full copy
     * @return the copy, or empty where none is kept or the fingerprint is none
     */
    public Optional<MediaContent> read(String fingerprint, UUID stationUid, int size) {
        return copies.read(fingerprint, stationUid, size);
    }

    /**
     * Drops the copy of one station's logo, for a card its instance no longer publishes.
     */
    public void forget(String instancePublicKey, String stationUid) {
        copies.forget(instancePublicKey, stationUid);
    }

    /**
     * Drops the copies of every station logo of an instance, for one that is blocked or removed, and forgets
     * having asked for them, so they are fetched afresh should it be shown again.
     */
    public void forgetInstance(String instancePublicKey) {
        copies.forgetInstance(instancePublicKey);
    }
}
