/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.media.image.ImageProfile;
import dev.chojo.ember.feature.media.service.ImageVariants;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
import dev.chojo.ember.feature.storage.entity.StorageScope;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Set;
import java.util.UUID;

import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The logo of a federation group hosted here, kept with its host station's logos and shown only while
 * discovery lists the group.
 */
class GroupLogoServiceTest extends RepositoryTestBase {
    private static FederationGroupRepository groups;
    private static ImageVariants images;
    private static GroupLogoService logos;

    @BeforeAll
    static void setup() {
        groups = new FederationGroupRepository();
        var backend = localStorage();
        images = new ImageVariants(new StorageService(new StorageBackendResolver(backend), backend));
        logos = new GroupLogoService(groups, stationRepo, images);
    }

    private static FederationGroup group(Station host, DiscoveryVisibility visibility) {
        return groups.create(
                UUID.randomUUID(),
                new FederationGroupRepository.Host(host.uid(), null, "host-key"),
                new FederationGroupRepository.Settings(
                        "Logo", "", GroupJoinPolicy.REQUEST, visibility, Set.of(CapabilityType.EVENT_SHARE)));
    }

    private static void withLogo(Station host, FederationGroup group) throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB), "png", out);
        String key = GroupLogoService.storageKey(group.uid());
        images.store(
                ImageProfile.ICON_SET,
                new StorageScope.Station(host.id(), host.uid()),
                StorageCategory.IMAGE_STATION_LOGO,
                key,
                out.toByteArray(),
                0);
        groups.setLogo(group.id(), key);
    }

    private static FederationGroup reread(FederationGroup group) {
        return groups.findById(group.id()).orElseThrow();
    }

    @Test
    void theLogoOfAListedGroupIsServedFromItsHostStationsLogos() throws IOException {
        var host = stationRepo.create("Wache Logo " + UUID.randomUUID());
        var group = group(host, DiscoveryVisibility.INSTANCE);
        withLogo(host, group);

        var logo = logos.read(group.uid(), 0);

        assertTrue(logos.exists(reread(group), host.id()));
        assertTrue(logo.isPresent());
        assertEquals("image/png", logo.get().contentType());
        assertTrue(logos.read(group.uid(), 64).isPresent());
    }

    @Test
    void theLogoIsReadUnderTheGroupsOwnKeyAndOutlivesTheStationsLogo() throws IOException {
        var host = stationRepo.create("Wache Logo " + UUID.randomUUID());
        var group = group(host, DiscoveryVisibility.PUBLIC);
        withLogo(host, group);
        groups.setLogo(group.id(), "logo");

        images.delete(new StorageScope.Station(host.id(), host.uid()), StorageCategory.IMAGE_STATION_LOGO, "logo");

        assertTrue(logos.read(group.uid(), 0).isPresent(), "the row's key only shows that a logo exists");
        assertFalse(GroupLogoService.storageKey(group.uid()).startsWith("logo"));
        groups.setLogo(group.id(), null);
        assertTrue(logos.read(group.uid(), 0).isEmpty());
        assertFalse(logos.exists(reread(group), host.id()));
    }

    @Test
    void aGroupListedNowhereShowsNoLogo() throws IOException {
        var host = stationRepo.create("Wache Logo " + UUID.randomUUID());
        var group = group(host, DiscoveryVisibility.NONE);
        withLogo(host, group);

        assertTrue(logos.read(group.uid(), 0).isEmpty());
    }

    @Test
    void aGroupWithoutALogoOrNotHostedHereHasNone() {
        var host = stationRepo.create("Wache Logo " + UUID.randomUUID());
        var bare = group(host, DiscoveryVisibility.PUBLIC);
        var mirror = groups.saveMirror(
                        UUID.randomUUID(),
                        new FederationGroupRepository.Host(host.uid(), "https://host.example", "their-key"),
                        new FederationGroupRepository.Settings(
                                "Fern", "", GroupJoinPolicy.REQUEST, DiscoveryVisibility.PUBLIC, Set.of()),
                        "group-elsewhere",
                        1)
                .orElseThrow();

        assertFalse(logos.exists(bare, host.id()));
        assertTrue(logos.read(bare.uid(), 0).isEmpty());
        assertFalse(logos.exists(mirror, host.id()));
        assertTrue(logos.read(mirror.uid(), 0).isEmpty());
        assertTrue(logos.read(UUID.randomUUID(), 0).isEmpty());
    }
}
