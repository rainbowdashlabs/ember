/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.discovery.entity.DiscoveryGroupCard;
import dev.chojo.ember.feature.federationgroup.entity.ListedGroup;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.util.WebOrigins;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Collection;
import java.util.EnumSet;
import java.util.List;

/**
 * The federation groups this instance hosts as discovery lists them.
 *
 * <p>A group set to {@link DiscoveryVisibility#NONE NONE} is listed nowhere. One set to
 * {@link DiscoveryVisibility#INSTANCE INSTANCE} is listed only on this instance's own discovery page, for those
 * signed in. Only one set to {@link DiscoveryVisibility#PUBLIC PUBLIC} goes out to other instances.
 */
@Singleton
public class HostedGroupCards {
    private final FederationGroupRepository groups;
    private final GroupLogoService logos;
    private final String baseUrl;

    @Inject
    public HostedGroupCards(FederationGroupRepository groups, GroupLogoService logos, Api api) {
        this.groups = groups;
        this.logos = logos;
        this.baseUrl = WebOrigins.stripTrailingSlash(api.baseUrl());
    }

    /**
     * The cards of the groups this instance publishes to other instances.
     *
     * @return the cards of the public groups hosted here, by name
     */
    public List<DiscoveryGroupCard> publicCards() {
        return groups.findHostedListed(EnumSet.of(DiscoveryVisibility.PUBLIC)).stream()
                .map(this::toCard)
                .toList();
    }

    /**
     * The groups hosted here that this instance's own discovery page lists.
     *
     * @param signedIn whether the reader is signed in, which adds the groups listed on this instance only
     * @return the listed groups, by name
     */
    public List<ListedGroup> listedHere(boolean signedIn) {
        Collection<DiscoveryVisibility> visibilities = signedIn
                ? EnumSet.of(DiscoveryVisibility.INSTANCE, DiscoveryVisibility.PUBLIC)
                : EnumSet.of(DiscoveryVisibility.PUBLIC);
        return groups.findHostedListed(visibilities);
    }

    /**
     * Whether a group hosted here shows a logo.
     *
     * @param listed the group
     * @return true when its logo is kept
     */
    public boolean hasLogo(ListedGroup listed) {
        return logos.exists(listed.group(), listed.hostStationId());
    }

    private DiscoveryGroupCard toCard(ListedGroup listed) {
        var group = listed.group();
        return new DiscoveryGroupCard(
                group.uid().toString(),
                group.name(),
                group.description(),
                hasLogo(listed) ? GroupLogoService.address(baseUrl, group.uid()) : null,
                listed.memberCount(),
                group.intendedCapabilities().stream().map(Enum::name).sorted().toList(),
                group.joinPolicy().name(),
                listed.hostStationName());
    }
}
