/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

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
     * The logo of a group this instance hosts and discovery lists.
     *
     * @param groupUid the group
     * @param size     the size asked for; {@code 0} for the full logo
     * @return the logo, or empty where the group is not hosted here, is listed nowhere or has no logo
     */
    public Optional<MediaContent> read(UUID groupUid, int size) {
        return groups.findByUid(groupUid)
                .filter(FederationGroup::hostedHere)
                .filter(group -> group.discoveryVisibility() != DiscoveryVisibility.NONE)
                .filter(group -> group.logoKey() != null)
                .flatMap(group -> stations.findByUid(group.hostStationUid())
                        .flatMap(host -> images.read(
                                PROFILE,
                                new StorageScope.Station(host.id(), host.uid()),
                                CATEGORY,
                                storageKey(group.uid()),
                                size)));
    }
}
