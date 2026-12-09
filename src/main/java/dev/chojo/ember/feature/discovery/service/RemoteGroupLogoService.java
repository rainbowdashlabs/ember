/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.discovery.service;

import dev.chojo.ember.feature.discovery.entity.DiscoveryPeer;
import dev.chojo.ember.feature.discovery.repository.DiscoveryGroupCacheRepository;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.lifecycle.TaskScheduler;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;

/**
 * The copies this instance keeps of the logos other instances publish for the federation groups they host,
 * kept as {@link RemoteLogoCopies} describes, apart from the station logos.
 */
@Singleton
public class RemoteGroupLogoService {
    private static final int DISPLAY_SIZE = 128;
    private static final String FOLDER = "groups/";
    private static final String PUBLIC_PATH = "/api/v1/public/discovery/remote/";

    private final RemoteLogoCopies copies;

    @Inject
    public RemoteGroupLogoService(
            DiscoveryHttpClient httpClient,
            ImageVariants images,
            DiscoveryGroupCacheRepository cacheRepository,
            TaskScheduler scheduler) {
        this(httpClient, images, cacheRepository, scheduler.executor());
    }

    /**
     * Builds the service on the given executor, so a test can run the fetches one after the other.
     */
    RemoteGroupLogoService(
            DiscoveryHttpClient httpClient,
            ImageVariants images,
            DiscoveryGroupCacheRepository cacheRepository,
            Executor executor) {
        this.copies = new RemoteLogoCopies(httpClient, images, cacheRepository.logos(), executor, FOLDER);
    }

    /**
     * The short fingerprint of an instance's public key, which addresses its group logo copies and, on the
     * discovery page, the instance a group card came from.
     *
     * @param instancePublicKey the instance's discovery key
     * @return the fingerprint
     */
    public static String fingerprint(String instancePublicKey) {
        return RemoteLogoCopies.fingerprint(instancePublicKey);
    }

    /**
     * Where the discovery page finds the copy of a group's logo kept here.
     *
     * @param instancePublicKey the instance hosting the group
     * @param groupUid          the group
     * @return the address on this instance
     */
    public static String publicAddress(String instancePublicKey, UUID groupUid) {
        return PUBLIC_PATH + fingerprint(instancePublicKey) + "/groups/" + groupUid + "/logo?size=" + DISPLAY_SIZE;
    }

    /**
     * Brings the copies of a peer's group logos up to date, for every card of it that is due.
     *
     * @param peer the peer whose cards were just stored
     * @param now  the time the cards were stored
     */
    public void refresh(DiscoveryPeer peer, Instant now) {
        copies.refresh(peer, now);
    }

    /**
     * The copy of a group's logo kept here.
     *
     * @param fingerprint the instance's fingerprint, as {@link #publicAddress} writes it
     * @param groupUid    the group
     * @param size        the size asked for; {@code 0} for the full copy
     * @return the copy, or empty where none is kept or the fingerprint is none
     */
    public Optional<MediaContent> read(String fingerprint, UUID groupUid, int size) {
        return copies.read(fingerprint, groupUid, size);
    }

    /**
     * Drops the copy of one group's logo, for a card its instance no longer publishes.
     *
     * @param instancePublicKey the instance
     * @param groupUid          the group as the instance sent it
     */
    public void forget(String instancePublicKey, String groupUid) {
        copies.forget(instancePublicKey, groupUid);
    }

    /**
     * Drops the copies of every group logo of an instance, for one that is blocked or removed, and forgets
     * having asked for them, so they are fetched afresh should it be shown again.
     *
     * @param instancePublicKey the instance
     */
    public void forgetInstance(String instancePublicKey) {
        copies.forgetInstance(instancePublicKey);
    }
}
