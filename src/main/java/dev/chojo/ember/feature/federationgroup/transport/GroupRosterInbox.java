/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.service.StationSigner;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupExclusion;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoin;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupJoinRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.service.GroupPairing;
import dev.chojo.ember.feature.federationgroup.service.GroupSignatures;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.WebOrigins;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Takes the rosters of groups hosted elsewhere into this instance's copy.
 *
 * <p>A roster is taken only when the key this instance holds for the group's host sealed it, when the host it
 * names is a managing member under that host's key and address (a roster sealed by the known host may hand the
 * group to another host, whose key counts from then on), when every
 * membership in it is signed by the station it names, and when every member it places on this instance is a
 * station here under its own key with its own signature over the membership. The very first roster of a group
 * has no key to check against yet; it is taken only while a station here has an open request to join that group
 * at that host, sent before the roster was sealed, and only when it names that station. So nobody can plant a
 * group here, or bring back one this instance left, by sending an old roster.
 *
 * <p>A copy is kept only while a station of this instance is a member. A roster that ends the group, or no
 * longer names any station here, removes the copy.
 */
@Singleton
public class GroupRosterInbox {
    /** How much earlier than a request to join a roster may be sealed and still count, for clocks apart. */
    static final Duration CLOCK_SKEW = Duration.ofMinutes(5);

    private static final Logger log = LoggerFactory.getLogger(GroupRosterInbox.class);

    private final RosterSeal seal;
    private final FederationGroupRepository groups;
    private final GroupMembershipRepository memberships;
    private final GroupJoinRepository joins;
    private final GroupPairing pairing;
    private final GroupPairConfirmer confirmer;
    private final GroupSignatures signatures;
    private final StationRepository stations;
    private final StationSigner signer;

    @Inject
    public GroupRosterInbox(
            RosterSeal seal,
            FederationGroupRepository groups,
            GroupMembershipRepository memberships,
            GroupJoinRepository joins,
            GroupPairing pairing,
            GroupPairConfirmer confirmer,
            GroupSignatures signatures,
            StationRepository stations,
            StationSigner signer) {
        this.seal = seal;
        this.groups = groups;
        this.memberships = memberships;
        this.joins = joins;
        this.pairing = pairing;
        this.confirmer = confirmer;
        this.signatures = signatures;
        this.stations = stations;
        this.signer = signer;
    }

    /** What taking a roster did to this instance's copy. */
    public enum RosterIntake {
        /** The copy now holds this roster. */
        TAKEN,
        /** The copy already held this version or a newer one. */
        UNCHANGED,
        /** No station here is a member any more, or the group ended, so the copy is gone. */
        DROPPED,
        /** The roster is of a group this instance hosts itself, which keeps its own copy. */
        HOSTED_HERE
    }

    /**
     * Takes a roster.
     *
     * @param signed the roster as it arrived
     * @return what it did
     */
    public RosterIntake receive(SignedRoster signed) {
        var document = seal.open(signed).orElseThrow(FederationRefusal.GROUP_ROSTER_NOT_GOOD::raise);
        if (WebOrigins.sameOrigin(document.hostBaseUrl(), seal.localBaseUrl())) return RosterIntake.HOSTED_HERE;
        var existing = groups.findByUid(document.groupUid());
        if (existing.filter(FederationGroup::hostedHere).isPresent()) return RosterIntake.HOSTED_HERE;
        var local = localMembers(document);
        if (!everyLocalPlacementGenuine(document, local) || !everyMembershipSigned(document)) {
            throw FederationRefusal.GROUP_ROSTER_NOT_GOOD.raise();
        }
        if (existing.isEmpty() && awaitedJoins(document, local).isEmpty()) {
            throw FederationRefusal.GROUP_ROSTER_NOT_GOOD.raise();
        }
        String trusted = existing.map(FederationGroup::hostPublicKey).orElse(document.hostPublicKey());
        if (!seal.sealedBy(signed, trusted) || !hostIsAManagingMember(document)) {
            throw FederationRefusal.GROUP_ROSTER_NOT_GOOD.raise();
        }
        if (existing.isPresent() && existing.get().rosterVersion() >= document.rosterVersion()) {
            if (existing.get().rosterVersion() == document.rosterVersion()) {
                groups.markFetched(existing.get().id());
            }
            closeJoins(document, local);
            return RosterIntake.UNCHANGED;
        }
        if (document.ended() || local.isEmpty()) {
            existing.ifPresent(pairing::dropGroup);
            log.info("Dropped the copy of federation group {}", document.groupUid());
            return RosterIntake.DROPPED;
        }
        boolean kept = Transactions.call(() -> keep(document));
        closeJoins(document, local);
        if (kept) {
            groups.findByUid(document.groupUid()).ifPresent(group -> confirmer.confirmLater(pairing.apply(group)));
        }
        return kept ? RosterIntake.TAKEN : RosterIntake.UNCHANGED;
    }

    /** Closes the requests to join of the stations here the roster counts as members, which are in. */
    private void closeJoins(RosterDocument document, List<RosterDocument.Member> local) {
        for (var member : local) {
            stations.findByUid(member.stationUid())
                    .ifPresent(station -> joins.close(station.id(), document.groupUid()));
        }
    }

    /**
     * Forgets a group hosted elsewhere that this instance's stations are no longer part of, as its host
     * answered.
     *
     * @param group the copy
     */
    public void forget(FederationGroup group) {
        if (group.hostedHere()) return;
        pairing.dropGroup(group);
        log.info("Forgot federation group {}, its host no longer counts a station here", group.uid());
    }

    private boolean keep(RosterDocument document) {
        var saved = groups.saveMirror(
                document.groupUid(),
                new FederationGroupRepository.Host(
                        document.hostStationUid(), document.hostBaseUrl(), document.hostPublicKey()),
                new FederationGroupRepository.Settings(
                        document.name(),
                        document.description(),
                        document.joinPolicy(),
                        document.discoveryVisibility(),
                        document.intendedCapabilities()),
                null,
                document.rosterVersion());
        if (saved.isEmpty()) return false;
        var group = saved.get();
        memberships.replaceMembers(
                group.id(),
                document.members().stream()
                        .map(member -> new GroupMembershipRepository.NewMember(
                                member.stationUid(),
                                remoteHostOf(member.baseUrl()),
                                member.stationName(),
                                member.stationPublicKey(),
                                member.role(),
                                member.joinedAt(),
                                member.membershipSignature()))
                        .toList());
        memberships.replaceExclusions(
                group.id(),
                document.exclusions().stream()
                        .map(exclusion -> new GroupExclusion(
                                group.id(), exclusion.stationUid(), exclusion.excludedStationUid(), Instant.now()))
                        .toList());
        log.info("Took roster version {} of federation group {}", document.rosterVersion(), document.groupUid());
        return true;
    }

    private @Nullable String remoteHostOf(String baseUrl) {
        return WebOrigins.sameOrigin(baseUrl, seal.localBaseUrl()) ? null : WebOrigins.stripTrailingSlash(baseUrl);
    }

    /**
     * The members of a roster that are stations of this instance, held under their own key and with their own
     * signature over the membership.
     */
    private List<RosterDocument.Member> localMembers(RosterDocument document) {
        return document.members().stream()
                .filter(member -> WebOrigins.sameOrigin(member.baseUrl(), seal.localBaseUrl()))
                .filter(member -> ownKeyOf(member)
                        .filter(member.stationPublicKey()::equals)
                        .isPresent())
                .filter(member -> signatures.membershipHolds(
                        document.groupUid(),
                        member.stationUid(),
                        member.stationPublicKey(),
                        member.membershipSignature()))
                .toList();
    }

    private Optional<String> ownKeyOf(RosterDocument.Member member) {
        return stations.findByUid(member.stationUid()).map(station -> signer.ensurePublicKey(station.id()));
    }

    /**
     * Whether the host a roster names is one of its managing members, under the key and at the address the
     * roster gives the host. A roster sealed by the host this instance knows may name another host; the group
     * then moved, and the next roster is checked against the new host's key.
     */
    private static boolean hostIsAManagingMember(RosterDocument document) {
        return document.members().stream()
                .anyMatch(member -> member.stationUid().equals(document.hostStationUid())
                        && member.role() == GroupRole.MANAGER
                        && member.stationPublicKey().equals(document.hostPublicKey())
                        && WebOrigins.sameOrigin(member.baseUrl(), document.hostBaseUrl()));
    }

    /** Whether every member the roster places on this instance is one of the genuine stations here. */
    private boolean everyLocalPlacementGenuine(RosterDocument document, List<RosterDocument.Member> local) {
        return document.members().stream()
                .filter(member -> WebOrigins.sameOrigin(member.baseUrl(), seal.localBaseUrl()))
                .allMatch(local::contains);
    }

    /**
     * The open requests to join this group at this host from stations the roster names, sent before the roster
     * was sealed.
     */
    private List<GroupJoin> awaitedJoins(RosterDocument document, List<RosterDocument.Member> local) {
        var named = local.stream().map(RosterDocument.Member::stationUid).toList();
        return joins.findOpen(document.groupUid()).stream()
                .filter(join -> WebOrigins.sameOrigin(join.hostBaseUrl(), document.hostBaseUrl()))
                .filter(join -> document.issuedAt() != null
                        && !document.issuedAt().isBefore(join.createdAt().minus(CLOCK_SKEW)))
                .filter(join -> stations.findById(join.stationId())
                        .map(station -> named.contains(station.uid()))
                        .orElse(false))
                .toList();
    }

    private boolean everyMembershipSigned(RosterDocument document) {
        return document.members().stream()
                .allMatch(member -> member.stationUid() != null
                        && member.stationPublicKey() != null
                        && signatures.membershipHolds(
                                document.groupUid(),
                                member.stationUid(),
                                member.stationPublicKey(),
                                member.membershipSignature()));
    }
}
