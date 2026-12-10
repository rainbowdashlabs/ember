/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.discovery.entity.DiscoveryGroupCard;
import dev.chojo.ember.feature.discovery.entity.PublishedRemoteGroup;
import dev.chojo.ember.feature.discovery.repository.DiscoveryGroupCacheRepository;
import dev.chojo.ember.feature.discovery.service.DiscoveryPingService;
import dev.chojo.ember.feature.discovery.service.RemoteGroupLogoService;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.service.PairRequestPeers;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.ListedGroup;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.transport.RemoteGroupMembership;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.WebOrigins;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The federation groups this instance's discovery page lists, and asking to join one of them from there.
 *
 * <p>The page lists the groups hosted here that discovery lists on this instance, then the public groups other
 * instances host, read from the local cache only. A group hosted on an instance this one refuses to deal with,
 * by its address or its key, is neither listed nor joined. A group that admits only by invite shows so, and
 * asking to join it is refused.
 *
 * <p>A group hosted elsewhere is listed once per instance publishing it, since two instances may claim the same
 * group, and is identified on the page by the group together with the fingerprint of that instance's key. Asking to
 * join it goes to exactly that instance, at the address this one knows it by and never one the card gives, so an
 * instance claiming somebody else's group cannot take over requests meant for the other.
 */
@Singleton
public class GroupDiscoveryService {
    private final HostedGroupCards hosted;
    private final FederationGroupRepository groups;
    private final DiscoveryGroupCacheRepository cache;
    private final DiscoveryPingService identity;
    private final PairRequestPeers peers;
    private final StationRepository stations;
    private final FederationGroupService service;
    private final RemoteGroupMembership remote;

    @Inject
    public GroupDiscoveryService(
            HostedGroupCards hosted,
            FederationGroupRepository groups,
            DiscoveryGroupCacheRepository cache,
            DiscoveryPingService identity,
            PairRequestPeers peers,
            StationRepository stations,
            FederationGroupService service,
            RemoteGroupMembership remote) {
        this.hosted = hosted;
        this.groups = groups;
        this.cache = cache;
        this.identity = identity;
        this.peers = peers;
        this.stations = stations;
        this.service = service;
        this.remote = remote;
    }

    /**
     * One federation group on the discovery page.
     *
     * @param groupUid             the group
     * @param name                 its name
     * @param description          its description, empty when none
     * @param logoUrl              where this instance serves its logo, or {@code null} where it shows none
     * @param memberCount          how many stations are members
     * @param intendedCapabilities the features it is meant for, as far as this instance knows them
     * @param joinPolicy           how a station becomes a member; {@link GroupJoinPolicy#INVITE INVITE} shows an
     *                             invite is needed
     * @param hostStationName      the name of the station hosting it
     * @param instance             the fingerprint of the key of the instance publishing it, or {@code null} for
     *                             this one; asking to join passes it back
     * @param instanceHost         the host and port of the instance publishing it, or {@code null} for this one
     * @param member               whether the reading station is a member
     */
    public record DiscoveredGroup(
            UUID groupUid,
            String name,
            String description,
            @Nullable String logoUrl,
            int memberCount,
            Set<CapabilityType> intendedCapabilities,
            GroupJoinPolicy joinPolicy,
            String hostStationName,
            @Nullable String instance,
            @Nullable String instanceHost,
            boolean member) {}

    /**
     * The groups the discovery page lists: those hosted here, then those other instances host, each by name. A group
     * two instances claim is listed once for each.
     *
     * @param stationId the reading station, or {@code null} for a reader without one
     * @param signedIn  whether the reader is signed in, which adds the groups listed on this instance only
     * @return the groups
     */
    public List<DiscoveredGroup> list(@Nullable Integer stationId, boolean signedIn) {
        Set<UUID> memberOf = memberships(stationId);
        List<DiscoveredGroup> listed = new ArrayList<>();
        for (var group : hosted.listedHere(signedIn)) {
            listed.add(toEntry(group, memberOf));
        }
        Map<String, Boolean> refused = new HashMap<>();
        for (var published : publishedElsewhere()) {
            if (refused.computeIfAbsent(published.instanceBaseUrl(), peers::refusesAddress)) continue;
            toEntry(published, memberOf).ifPresent(listed::add);
        }
        return listed;
    }

    /**
     * Asks to join a group the discovery page lists, as the entry the station saw identifies it. A group hosted here
     * takes the request at once; for one hosted elsewhere it goes to the instance whose card the entry shows.
     *
     * @param stationId the asking station
     * @param groupUid  the group
     * @param instance  the entry's instance fingerprint, or {@code null} for a group hosted here
     * @param message   what the station writes to the managers
     * @return the request number, when the host answered with one
     */
    public Optional<Integer> askToJoin(int stationId, UUID groupUid, @Nullable String instance, String message) {
        if (instance == null) {
            var here = groups.findByUid(groupUid)
                    .filter(FederationGroup::hostedHere)
                    .orElseThrow(FederationRefusal.GROUP_NOT_IN_DISCOVERY::raise);
            return Optional.of(askHere(stationId, here, message));
        }
        var published = findPublished(groupUid, instance).orElseThrow(FederationRefusal.GROUP_NOT_IN_DISCOVERY::raise);
        if (joinPolicyOf(published.card()) != GroupJoinPolicy.REQUEST) {
            throw FederationRefusal.GROUP_INVITE_ONLY.raise();
        }
        return remote.join(stationId, published.instanceBaseUrl(), groupUid, message);
    }

    /**
     * Where this instance shows the logo of a group hosted elsewhere: the copy it keeps of the logo on the group's
     * card, as the instance at the given address publishes it.
     *
     * @param groupUid    the group
     * @param hostBaseUrl where the instance hosting it is reached
     * @return the address of the copy, or empty where no card of that instance has a logo kept here
     */
    public Optional<String> logoOf(UUID groupUid, String hostBaseUrl) {
        var self = identity.selfIdentity();
        return cache.findPublishedElsewhere(self.publicKey(), self.baseUrl(), groupUid).stream()
                .filter(published -> WebOrigins.sameOrigin(published.instanceBaseUrl(), hostBaseUrl))
                .filter(PublishedRemoteGroup::logoStored)
                .findFirst()
                .map(published -> RemoteGroupLogoService.publicAddress(published.instancePublicKey(), groupUid));
    }

    private int askHere(int stationId, FederationGroup group, String message) {
        if (group.discoveryVisibility() == DiscoveryVisibility.NONE) {
            throw FederationRefusal.GROUP_NOT_IN_DISCOVERY.raise();
        }
        return service.request(group.uid(), service.applicantHere(stationId, group.uid(), message))
                .id();
    }

    /**
     * The card one instance publishes for a group, as {@link #list} shows it.
     */
    private Optional<PublishedRemoteGroup> findPublished(UUID groupUid, String instance) {
        var self = identity.selfIdentity();
        return cache.findPublishedElsewhere(self.publicKey(), self.baseUrl(), groupUid).stream()
                .filter(published -> RemoteGroupLogoService.fingerprint(published.instancePublicKey())
                        .equals(instance))
                .filter(published ->
                        WebOrigins.webAddress(published.instanceBaseUrl()).isPresent())
                .filter(published -> !peers.refusesAddress(published.instanceBaseUrl()))
                .findFirst();
    }

    private List<PublishedRemoteGroup> publishedElsewhere() {
        var self = identity.selfIdentity();
        return cache.findPublishedElsewhere(self.publicKey(), self.baseUrl());
    }

    private Set<UUID> memberships(@Nullable Integer stationId) {
        if (stationId == null) return Set.of();
        return stations.findById(stationId)
                .map(station -> groups.findOfStation(station.uid()).stream()
                        .map(FederationGroup::uid)
                        .collect(Collectors.toSet()))
                .orElse(Set.of());
    }

    private DiscoveredGroup toEntry(ListedGroup listed, Set<UUID> memberOf) {
        var group = listed.group();
        return new DiscoveredGroup(
                group.uid(),
                group.name(),
                group.description(),
                hosted.hasLogo(listed) ? GroupLogoService.localAddress(group.uid()) : null,
                listed.memberCount(),
                group.intendedCapabilities(),
                group.joinPolicy(),
                listed.hostStationName(),
                null,
                null,
                memberOf.contains(group.uid()));
    }

    private static Optional<DiscoveredGroup> toEntry(PublishedRemoteGroup published, Set<UUID> memberOf) {
        var card = published.card();
        if (WebOrigins.webAddress(published.instanceBaseUrl()).isEmpty()) return Optional.empty();
        UUID groupUid = UUID.fromString(card.groupUid());
        return Optional.of(new DiscoveredGroup(
                groupUid,
                card.name(),
                card.description(),
                published.logoStored()
                        ? RemoteGroupLogoService.publicAddress(published.instancePublicKey(), groupUid)
                        : null,
                card.memberCount(),
                capabilitiesOf(card),
                joinPolicyOf(card),
                card.hostStationName(),
                RemoteGroupLogoService.fingerprint(published.instancePublicKey()),
                WebOrigins.hostAndPort(published.instanceBaseUrl()),
                memberOf.contains(groupUid)));
    }

    /**
     * The features a card lists that this instance knows.
     */
    private static Set<CapabilityType> capabilitiesOf(DiscoveryGroupCard card) {
        Set<CapabilityType> known = EnumSet.noneOf(CapabilityType.class);
        for (String name : card.intendedCapabilities()) {
            Arrays.stream(CapabilityType.values())
                    .filter(type -> type.name().equals(name))
                    .findFirst()
                    .ifPresent(known::add);
        }
        return known;
    }

    /**
     * The policy a card carries. One this instance does not know reads as needing an invite, so nobody asks
     * under rules this instance cannot show.
     */
    private static GroupJoinPolicy joinPolicyOf(DiscoveryGroupCard card) {
        return Arrays.stream(GroupJoinPolicy.values())
                .filter(policy -> policy.name().equals(card.joinPolicy()))
                .findFirst()
                .orElse(GroupJoinPolicy.INVITE);
    }
}
