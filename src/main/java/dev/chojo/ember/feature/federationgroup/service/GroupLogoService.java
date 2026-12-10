/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.media.image.ImageProfile;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
import dev.chojo.ember.feature.storage.entity.StorageScope;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;

/**
 * The logos of the federation groups this instance hosts, as discovery shows them.
 *
 * <p>A group's logo is kept with the logos of its host station, as a variant set under
 * {@link #storageKey(UUID) groups/&lt;group uid&gt;}, the same way the station keeps its own. The key is derived
 * from the group and never read from the group's row: the row's logo key only shows that a logo exists. The key
 * never starts with {@code logo}, because removing the station's own logo removes everything under that prefix.
 *
 * <p>The logo is served without signing in, so other instances can copy it for their discovery pages, and only
 * for a group that discovery lists at all: a group listed nowhere shows its logo nowhere.
 */
@Singleton
public class GroupLogoService {
    private static final String PATH = "/api/v1/public/federation-groups/%s/logo";
    private static final int DISPLAY_SIZE = 128;
    private static final int MAX_LOGO_BYTES = 2 * 1024 * 1024;
    private static final ImageProfile PROFILE = ImageProfile.ICON_SET;
    private static final StorageCategory CATEGORY = StorageCategory.IMAGE_STATION_LOGO;

    private final FederationGroupRepository groups;
    private final StationRepository stations;
    private final ImageVariants images;

    @Inject
    public GroupLogoService(FederationGroupRepository groups, StationRepository stations, ImageVariants images) {
        this.groups = groups;
        this.stations = stations;
        this.images = images;
    }

    /**
     * Where a group's logo is kept among the logos of its host station.
     *
     * @param groupUid the group
     * @return the storage key
     */
    public static String storageKey(UUID groupUid) {
        return "groups/" + groupUid;
    }

    /**
     * Where a group's logo is served on its host instance.
     *
     * @param baseUrl  the host instance's base URL, without a trailing slash
     * @param groupUid the group
     * @return the address
     */
    public static String address(String baseUrl, UUID groupUid) {
        return baseUrl + PATH.formatted(groupUid);
    }

    /**
     * Where this instance's discovery page finds the logo of a group it hosts.
     *
     * @param groupUid the group
     * @return the path on this instance
     */
    public static String localAddress(UUID groupUid) {
        return PATH.formatted(groupUid) + "?size=" + DISPLAY_SIZE;
    }

    /**
     * Whether a group hosted here has a logo to show.
     *
     * @param group         the group
     * @param hostStationId its host station, on this instance
     * @return true when its logo is kept
     */
    public boolean exists(FederationGroup group, int hostStationId) {
        if (group.logoKey() == null || !group.hostedHere()) return false;
        var scope = new StorageScope.Station(hostStationId, group.hostStationUid());
        return images.exists(PROFILE, scope, CATEGORY, storageKey(group.uid()));
    }

    /**
     * Sets the logo of a group this instance hosts, kept with the logos of its host station.
     *
     * @param group the group, hosted here
     * @param data  the uploaded picture
     * @throws IOException when the picture cannot be encoded; nothing stored has changed
     */
    public void store(FederationGroup group, byte[] data) throws IOException {
        var host = hostScope(group);
        images.store(PROFILE, host, CATEGORY, storageKey(group.uid()), data, MAX_LOGO_BYTES);
        groups.setLogo(group.id(), storageKey(group.uid()));
    }

    /**
     * Removes the logo of a group this instance hosts.
     *
     * @param group the group, hosted here
     */
    public void remove(FederationGroup group) {
        images.delete(hostScope(group), CATEGORY, storageKey(group.uid()));
        groups.setLogo(group.id(), null);
    }

    private StorageScope.Station hostScope(FederationGroup group) {
        if (!group.hostedHere()) throw FederationRefusal.GROUP_LOGO_ONLY_ON_HOST.raise();
        return stations.findByUid(group.hostStationUid())
                .map(host -> new StorageScope.Station(host.id(), host.uid()))
                .orElseThrow(FederationRefusal.GROUP_NOT_HERE::raise);
    }

    /**
     * Lets go of the logo of a group whose host station no longer hosts it here: the group ended, or another
     * station hosts it now and sets its own logo. Removes the file kept with the station that hosted it and clears
     * the group's logo key where its row is still there.
     *
     * @param asItWas the group as it was while the station hosted it
     */
    public void discard(FederationGroup asItWas) {
        if (asItWas.logoKey() == null) return;
        stations.findByUid(asItWas.hostStationUid())
                .ifPresent(host -> images.delete(
                        new StorageScope.Station(host.id(), host.uid()), CATEGORY, storageKey(asItWas.uid())));
        groups.setLogo(asItWas.id(), null);
    }

    /**
     * The logo of a group this instance hosts and discovery lists.
     *
     * @param groupUid the group
     * @param size     the size asked for; {@code 0} for the full logo
     * @return the logo, or empty where the group is not hosted here, is listed nowhere or has no logo
     */
    public Optional<MediaContent> read(UUID groupUid, int size) {
        return groups.findByUid(groupUid)
                .filter(group -> group.discoveryVisibility() != DiscoveryVisibility.NONE)
                .flatMap(group -> readHosted(group, size));
    }

    /**
     * The logo of a group this instance hosts, whoever discovery shows it to, for its members.
     *
     * @param group the group
     * @param size  the size asked for; {@code 0} for the full logo
     * @return the logo, or empty where the group is not hosted here or has no logo
     */
    public Optional<MediaContent> readHosted(FederationGroup group, int size) {
        if (!group.hostedHere() || group.logoKey() == null) return Optional.empty();
        return stations.findByUid(group.hostStationUid())
                .flatMap(host -> images.read(
                        PROFILE,
                        new StorageScope.Station(host.id(), host.uid()),
                        CATEGORY,
                        storageKey(group.uid()),
                        size));
    }

    /**
     * Where a member station's page finds the logo of a group this instance hosts.
     *
     * @param groupUid the group
     * @return the path on this instance
     */
    public static String memberAddress(UUID groupUid) {
        return "/api/v1/federation/groups/" + groupUid + "/logo?size=" + DISPLAY_SIZE;
    }
}
