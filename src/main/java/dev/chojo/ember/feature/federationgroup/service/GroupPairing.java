/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.Direction;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.PairRequestPeers;
import dev.chojo.ember.feature.federation.service.StationSigner;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupExclusion;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Makes the pairs of this instance's stations match the groups they are members of.
 *
 * <p>Every station here that is a member gets a pair with every other member, held by the group. A pair that
 * already exists, made by the stations, a cluster or another group, gains the group's hold and keeps its status
 * and capabilities. A new pair starts with the group's intended features switched on in both directions and the
 * others off; with a station here it is active at once, with a station elsewhere it waits until that station
 * confirms it. No pair is made across a "not paired" mark or to a station on an instance this one refuses.
 * A pair a station here still waits to have accepted by another station here becomes active, since both are in
 * the group now.
 *
 * <p>A station here that is no longer a member loses the group from the targets of its shares, so a station that
 * joins again aims its shares at the group anew rather than finding old ones live again.
 *
 * <p>Every run locks the group's row first, so two runs for the same group, or a run and the group going, take
 * turns and never undo each other's pairs.
 *
 * <p>A pair the group holds but should not, because a member left, a mark was set or an instance blocked, loses
 * the group's hold, and goes when nothing else holds it: no other group, no cluster, and not the stations
 * themselves.
 */
@Singleton
public class GroupPairing {
    private static final Logger log = LoggerFactory.getLogger(GroupPairing.class);

    private final FederationRepository partners;
    private final FederationGroupRepository groups;
    private final GroupMembershipRepository memberships;
    private final StationRepository stations;
    private final StationSigner signer;
    private final PairRequestPeers peers;
    private final ShareGroupTargets shareTargets;

    @Inject
    public GroupPairing(
            FederationRepository partners,
            FederationGroupRepository groups,
            GroupMembershipRepository memberships,
            StationRepository stations,
            StationSigner signer,
            PairRequestPeers peers,
            ShareGroupTargets shareTargets) {
        this.partners = partners;
        this.groups = groups;
        this.memberships = memberships;
        this.stations = stations;
        this.signer = signer;
        this.peers = peers;
        this.shareTargets = shareTargets;
    }

    /**
     * Makes the pairs of this instance's stations match a group as this instance holds it now.
     *
     * @param group the group, hosted here or a copy
     * @return the pairs that wait for their confirmation, which only pairs with stations elsewhere do
     */
    public List<FederationPartner> apply(FederationGroup group) {
        return Transactions.call(() -> groups.lock(group.id()) ? applyLocked(group) : List.of());
    }

    private List<FederationPartner> applyLocked(FederationGroup group) {
        var members = memberships.findMembers(group.id());
        var exclusions = memberships.findExclusions(group.id());
        Map<String, Boolean> refusedHosts = new HashMap<>();
        Set<Integer> wanted = new HashSet<>();
        Set<Integer> memberStations = new HashSet<>();
        List<FederationPartner> waiting = new ArrayList<>();
        for (var self : members) {
            if (!self.local()) continue;
            Optional<Station> station = stations.findByUid(self.stationUid());
            if (station.isEmpty()) continue;
            memberStations.add(station.get().id());
            Map<UUID, FederationPartner> existing = new HashMap<>();
            partners.findPartners(station.get().id())
                    .forEach(partner -> existing.putIfAbsent(partner.partnerStationId(), partner));
            for (var other : members) {
                if (!pairable(self, other, exclusions, refusedHosts)) continue;
                var pair = holdOrMake(group, station.get(), other, existing.get(other.stationUid()));
                wanted.add(pair.id());
                if (pair.status() == FederationPartner.FederationStatus.PENDING) waiting.add(pair);
            }
        }
        Set<Integer> departed = new HashSet<>();
        for (int held : groups.findHeldPartnerIds(group.id())) {
            if (wanted.contains(held)) continue;
            partners.findPartnerById(held)
                    .map(FederationPartner::stationId)
                    .filter(stationId -> !memberStations.contains(stationId))
                    .ifPresent(departed::add);
            groups.unlink(held, group.id());
            releaseIfUnheld(held);
        }
        departed.forEach(stationId -> shareTargets.forget(stationId, group.id()));
        return waiting;
    }

    /**
     * Lets go of the pairs a group held, after the group itself is gone here: each goes unless something else
     * still holds it.
     *
     * @param heldPartnerIds the pairs the group held before it went
     */
    public void release(Collection<Integer> heldPartnerIds) {
        Transactions.run(() -> heldPartnerIds.forEach(this::releaseIfUnheld));
    }

    /**
     * Removes a group's copy or hosted row here together with the pairs only it held, in one transaction.
     *
     * @param group the group
     */
    public void dropGroup(FederationGroup group) {
        Transactions.run(() -> {
            if (!groups.lock(group.id())) return;
            var held = groups.findHeldPartnerIds(group.id());
            groups.delete(group.id());
            held.forEach(this::releaseIfUnheld);
        });
    }

    private boolean pairable(
            GroupMember self, GroupMember other, List<GroupExclusion> exclusions, Map<String, Boolean> refusedHosts) {
        if (self.stationUid().equals(other.stationUid())) return false;
        if (exclusions.stream().anyMatch(mark -> mark.separates(self.stationUid(), other.stationUid()))) return false;
        String remoteHost = other.remoteHost();
        return remoteHost == null || !refusedHosts.computeIfAbsent(remoteHost, peers::refusesAddress);
    }

    private FederationPartner holdOrMake(
            FederationGroup group, Station self, GroupMember other, @Nullable FederationPartner existing) {
        if (existing != null) {
            if (other.local() && existing.status() == FederationPartner.FederationStatus.PENDING) {
                partners.updatePartnerStatus(existing.id(), FederationPartner.FederationStatus.ACTIVE);
                grantIntended(group, existing.id());
                existing = partners.findPartnerById(existing.id()).orElse(existing);
            }
            groups.link(existing.id(), group.id());
            return existing;
        }
        boolean remote = !other.local();
        var made = partners.createGroupPartner(
                self.id(),
                other.stationUid(),
                remote ? signer.ensurePublicKey(self.id()) : null,
                remote ? other.stationPublicKey() : null,
                other.remoteHost(),
                other.stationName());
        if (made.isEmpty()) {
            var raced = partners.findPartnerByStationAndRemoteUid(self.id(), other.stationUid())
                    .orElseThrow(() -> new IllegalStateException("A pair vanished while it was made"));
            groups.link(raced.id(), group.id());
            return raced;
        }
        var pair = made.get();
        grantIntended(group, pair.id());
        groups.link(pair.id(), group.id());
        log.info("Federation group {} paired station {} with station {}", group.uid(), self.uid(), other.stationUid());
        return pair;
    }

    private void grantIntended(FederationGroup group, int partnerId) {
        for (var capability : CapabilityType.values()) {
            boolean on = group.intendedCapabilities().contains(capability);
            partners.upsertCapability(partnerId, capability, Direction.EXPORT, on);
            partners.upsertCapability(partnerId, capability, Direction.IMPORT, on);
        }
    }

    private void releaseIfUnheld(int partnerId) {
        partners.findPartnerById(partnerId).ifPresent(pair -> {
            if (pair.direct() || pair.clusterManaged() || partners.groupHeld(pair.id())) return;
            partners.deletePartner(pair.id());
            log.info("Ended the pair {} no group holds any more", pair.id());
        });
    }
}
