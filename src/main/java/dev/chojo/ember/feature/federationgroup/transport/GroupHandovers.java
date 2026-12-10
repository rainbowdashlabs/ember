/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.service.FederationSigningService;
import dev.chojo.ember.feature.federation.service.StationSigner;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupExclusion;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinRequest;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupAdmissionRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupHandoverRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.service.FederationGroupService;
import dev.chojo.ember.feature.federationgroup.service.GroupLogoService;
import dev.chojo.ember.feature.federationgroup.service.GroupNotices;
import dev.chojo.ember.feature.federationgroup.service.GroupPairing;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.WebOrigins;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

/**
 * Moves the host role of a federation group from one instance to another.
 *
 * <p>The host it leaves seals one last roster that names the new host and its key; members take it because the
 * key they hold sealed it, and check every later roster against the new key. The new host takes everything the
 * old one kept: members, marks, requests, invites and bans. The old host keeps that last roster for
 * {@link #REDIRECT_FOR} and answers a member fetching the roster with it, so a member that missed the push
 * follows the group all the same.
 *
 * <p>Three things move a group: a manager handing the host role to another managing station of this instance or
 * of another, and the host station itself moving to another instance, which takes its key along. Every host keeps
 * the last handover roster and hands it along when a member fetches the roster, so a member still holding the
 * previous key takes it first.
 *
 * <p>The logo file of a group lives in the host station's storage. It moves with a host station that moves; a
 * handover to another station leaves the new host without a logo until it sets one.
 */
@Singleton
public class GroupHandovers {
    /** Where a host hands a group to its new host, below the API prefix. */
    public static final String HANDOVER = "/public/federation-groups/handover";

    /** How long the old host answers fetches of the roster with the roster that names the new host. */
    public static final Duration REDIRECT_FOR = Duration.ofDays(90);

    /**
     * How long a handover to another instance is sent again without an answer before the group stays here. A
     * new host that took the group over answers every repeat, so only an instance that stays silent this long is
     * given up on.
     */
    public static final Duration UNANSWERED_FOR = Duration.ofDays(7);

    private static final Logger log = LoggerFactory.getLogger(GroupHandovers.class);

    private final FederationGroupRepository groups;
    private final GroupMembershipRepository memberships;
    private final GroupAdmissionRepository admissions;
    private final GroupHandoverRepository handovers;
    private final FederationGroupService service;
    private final RosterSeal seal;
    private final GroupRosterInbox inbox;
    private final GroupRosterPush push;
    private final GroupPairing pairing;
    private final GroupPairConfirmer confirmer;
    private final GroupHostClient client;
    private final StationRepository stations;
    private final StationSigner signer;
    private final FederationSigningService signing;
    private final GroupNotices notices;
    private final GroupActingStations acting;
    private final GroupLogoService logos;

    @Inject
    public GroupHandovers(
            FederationGroupRepository groups,
            GroupMembershipRepository memberships,
            GroupAdmissionRepository admissions,
            GroupHandoverRepository handovers,
            FederationGroupService service,
            RosterSeal seal,
            GroupRosterInbox inbox,
            GroupRosterPush push,
            GroupPairing pairing,
            GroupPairConfirmer confirmer,
            GroupHostClient client,
            StationRepository stations,
            StationSigner signer,
            FederationSigningService signing,
            GroupNotices notices,
            GroupActingStations acting,
            GroupLogoService logos) {
        this.groups = groups;
        this.memberships = memberships;
        this.admissions = admissions;
        this.handovers = handovers;
        this.service = service;
        this.seal = seal;
        this.inbox = inbox;
        this.push = push;
        this.pairing = pairing;
        this.confirmer = confirmer;
        this.client = client;
        this.stations = stations;
        this.signer = signer;
        this.signing = signing;
        this.notices = notices;
        this.acting = acting;
        this.logos = logos;
    }

    /**
     * Hands the host role of a group this instance hosts to another managing station.
     *
     * <p>To a station of this instance the change is one step. To a station of another instance it is prepared
     * under the group's lock: the roster that names the new host is sealed at the next version, and the group
     * takes no changes until the new host confirms. Then the group is sent; a send without an answer is tried again
     * on a later round, and a refusal releases the group again. A new host that cannot be reached now leaves the
     * handover pending, which is no failure: it is sent again until it is answered.
     *
     * <p>The logo stays with the station that hosted the group; the new host sets its own.
     *
     * @param groupUid   the group
     * @param managerUid the manager station deciding
     * @param newHostUid the managing station that hosts the group from now on
     * @return whether the new host took the group at once or the handover waits for it
     */
    public HandOver handOver(UUID groupUid, UUID managerUid, UUID newHostUid) {
        service.hostedMember(groupUid, managerUid)
                .filter(GroupMember::manager)
                .orElseThrow(FederationRefusal.GROUP_MANAGERS_ONLY::raise);
        var next = service.hostedMember(groupUid, newHostUid).orElseThrow(FederationRefusal.GROUP_NOT_A_MEMBER::raise);
        if (!next.manager()) throw FederationRefusal.GROUP_NEW_HOST_NOT_MANAGER.raise();
        String newHostBaseUrl = next.remoteHost();
        if (newHostBaseUrl == null) {
            handOverHere(groupUid, managerUid, newHostUid);
            return HandOver.DONE;
        }
        Transactions.run(() -> {
            var group = groups.findByUid(groupUid)
                    .filter(FederationGroup::hostedHere)
                    .orElseThrow(FederationRefusal.GROUP_NOT_HERE::raise);
            if (!groups.lock(group.id())) throw FederationRefusal.GROUP_NOT_HERE.raise();
            if (handovers
                    .find(groupUid)
                    .filter(GroupHandoverRepository.Handover::pending)
                    .isPresent()) {
                throw FederationRefusal.GROUP_HANDOVER_RUNNING.raise();
            }
            var roster = service.roster(groupUid);
            long version = roster.group().rosterVersion() + 1;
            var handover = seal.sealHandover(roster, version, newHostUid, next.stationPublicKey(), newHostBaseUrl);
            handovers.recordPending(
                    groupUid,
                    newHostBaseUrl,
                    handover.payload(),
                    handover.signature(),
                    Json.MAPPER.writeValueAsString(stateOf(roster.group())));
        });
        try {
            acting.during(groupUid, managerUid, () -> {
                send(groupUid);
                return null;
            });
            return HandOver.DONE;
        } catch (RefusalResponse refused) {
            if (refused.refusal() == FederationRefusal.GROUP_HOST_UNREACHABLE) return HandOver.PENDING;
            throw refused;
        }
    }

    /** What came of handing a group over. */
    public enum HandOver {
        /** The new host took the group. */
        DONE,
        /** The new host did not answer yet; the handover is sent again until it does. */
        PENDING
    }

    /**
     * Sends every handover that still waits for its answer again.
     */
    public void resendPending() {
        resendPending(Instant.now());
    }

    void resendPending(Instant now) {
        for (UUID groupUid : handovers.findPending()) {
            var waiting = handovers.find(groupUid);
            if (waiting.isPresent()
                    && waiting.get().handedOverAt().plus(UNANSWERED_FOR).isBefore(now)) {
                handovers.forget(groupUid);
                log.warn("The handover of federation group {} got no answer in time, the group stays here", groupUid);
                continue;
            }
            try {
                send(groupUid);
            } catch (RuntimeException e) {
                log.warn("The handover of federation group {} still waits: {}", groupUid, e.getMessage());
            }
        }
    }

    private void send(UUID groupUid) {
        var pending = handovers
                .find(groupUid)
                .filter(GroupHandoverRepository.Handover::pending)
                .orElseThrow(FederationRefusal.GROUP_NOT_HERE::raise);
        var group = groups.findByUid(groupUid)
                .filter(FederationGroup::hostedHere)
                .orElseThrow(FederationRefusal.GROUP_NOT_HERE::raise);
        var handover = new SignedRoster(pending.rosterPayload(), pending.rosterSignature());
        var document = seal.open(handover).orElseThrow();
        var state = Json.MAPPER.readValue(pending.statePayload(), HostedGroupState.class);
        TransferTaken taken;
        try {
            taken = client.transfer(pending.newHostBaseUrl(), new GroupTransfer(state, handover));
        } catch (RefusalResponse refused) {
            if (refused.refusal() != FederationRefusal.GROUP_HOST_UNREACHABLE) {
                handovers.forget(groupUid);
                log.info("The new host did not take federation group {}, which stays here", groupUid);
            }
            throw refused;
        }
        if (!signing.enrollmentSignatureHolds(
                takenText(groupUid, document.rosterVersion()), taken.signature(), document.hostPublicKey())) {
            throw FederationRefusal.GROUP_HOST_UNREACHABLE.raise();
        }
        retire(group, pending.newHostBaseUrl(), handover);
        log.info("Handed federation group {} to {}", groupUid, pending.newHostBaseUrl());
    }

    private void handOverHere(UUID groupUid, UUID managerUid, UUID newHostUid) {
        var before = groups.findByUid(groupUid).orElseThrow(FederationRefusal.GROUP_NOT_HERE::raise);
        var roster = service.handOverHere(groupUid, managerUid, newHostUid);
        var sealed = seal.sealAs(roster, false, before.hostStationUid());
        handovers.record(groupUid, seal.localBaseUrl(), sealed.payload(), sealed.signature());
    }

    /**
     * Takes over a group the host hands to a managing station of this instance. The same handover sent again,
     * after its answer went missing, is answered again.
     *
     * @param transfer the group and the roster that hands it over
     * @return the new host's word that it took the group
     */
    public TransferTaken takeOver(GroupTransfer transfer) {
        var document = seal.open(transfer.roster()).orElseThrow(FederationRefusal.GROUP_ROSTER_NOT_GOOD::raise);
        var host = stations.findByUid(document.hostStationUid())
                .filter(station -> signer.ensurePublicKey(station.id()).equals(document.hostPublicKey()))
                .orElseThrow(FederationRefusal.GROUP_ROSTER_NOT_GOOD::raise);
        var known = groups.findByUid(document.groupUid()).orElseThrow(FederationRefusal.GROUP_ROSTER_NOT_GOOD::raise);
        var taken = new TransferTaken(
                signer.signEnrollment(host.id(), takenText(document.groupUid(), document.rosterVersion())));
        if (known.hostedHere()) {
            if (known.hostStationUid().equals(host.uid()) && known.rosterVersion() >= document.rosterVersion()) {
                return taken;
            }
            throw FederationRefusal.GROUP_ROSTER_NOT_GOOD.raise();
        }
        if (transfer.state() == null
                || !document.groupUid().equals(transfer.state().groupUid())
                || !seal.sealedBy(transfer.roster(), known.hostPublicKey())
                || !WebOrigins.sameOrigin(document.hostBaseUrl(), seal.localBaseUrl())
                || document.rosterVersion() <= known.rosterVersion()
                || document.members().stream()
                        .noneMatch(member ->
                                member.stationUid().equals(host.uid()) && member.role() == GroupRole.MANAGER)) {
            throw FederationRefusal.GROUP_ROSTER_NOT_GOOD.raise();
        }
        var state = transfer.state();
        var signed = new HostedGroupState(
                state.groupUid(),
                document.name(),
                document.description(),
                null,
                document.joinPolicy(),
                document.discoveryVisibility(),
                document.intendedCapabilities(),
                document.rosterVersion(),
                document.members(),
                document.exclusions(),
                state.requests(),
                state.invites(),
                state.bans());
        adopt(signed, host, document.rosterVersion(), false);
        handovers.record(
                document.groupUid(),
                seal.localBaseUrl(),
                transfer.roster().payload(),
                transfer.roster().signature());
        push.deliverSealed(
                transfer.roster(),
                document.members().stream()
                        .map(RosterDocument.Member::baseUrl)
                        .filter(url -> !WebOrigins.sameOrigin(url, seal.localBaseUrl()))
                        .toList());
        notices.hostChanged(
                document.members().stream()
                        .filter(member -> WebOrigins.sameOrigin(member.baseUrl(), seal.localBaseUrl()))
                        .map(RosterDocument.Member::stationUid)
                        .filter(uid -> !uid.equals(host.uid()))
                        .toList(),
                document.groupUid(),
                document.name(),
                host.name());
        return taken;
    }

    /**
     * Makes this instance the host of a group, with everything the previous host kept of it.
     *
     * @param state    what the previous host kept
     * @param host     the station of this instance hosting it from now on
     * @param version  the version it continues at
     * @param announce whether to hand the roster to the members, which is right when the host station itself
     *     moved here: its key did not change, so the members take the roster at once
     * @return the hosted group
     */
    public FederationGroup adopt(HostedGroupState state, Station host, long version, boolean announce) {
        var group = Transactions.call(() -> {
            var adopted = groups.adoptHosted(
                    state.groupUid(),
                    new FederationGroupRepository.Host(host.uid(), null, signer.ensurePublicKey(host.id())),
                    new FederationGroupRepository.Settings(
                            state.name(),
                            state.description(),
                            state.joinPolicy(),
                            state.discoveryVisibility(),
                            state.intendedCapabilities()),
                    state.logoKey(),
                    version);
            memberships.replaceMembers(
                    adopted.id(),
                    state.members().stream()
                            .map(member -> new GroupMembershipRepository.NewMember(
                                    member.stationUid(),
                                    member.stationUid().equals(host.uid()) ? null : remoteHostOf(member.baseUrl()),
                                    member.stationName(),
                                    member.stationPublicKey(),
                                    member.role(),
                                    member.joinedAt(),
                                    member.membershipSignature()))
                            .toList());
            memberships.replaceExclusions(
                    adopted.id(),
                    state.exclusions().stream()
                            .map(mark -> new GroupExclusion(
                                    adopted.id(), mark.stationUid(), mark.excludedStationUid(), Instant.now()))
                            .toList());
            admissions.deleteAllOf(adopted.id());
            state.requests().forEach(request -> admissions.restoreRequest(adopted.id(), localized(request)));
            state.invites().forEach(invite -> admissions.restoreInvite(adopted.id(), invite));
            memberships.deleteBansOf(adopted.id());
            state.bans()
                    .forEach(ban -> memberships.ban(adopted.id(), ban.stationUid(), ban.stationName(), ban.bannedBy()));
            handovers.forget(state.groupUid());
            return adopted;
        });
        confirmer.confirmLater(pairing.apply(group));
        if (announce) {
            var formerHosts = new ArrayList<String>();
            state.members().stream()
                    .map(RosterDocument.Member::baseUrl)
                    .filter(url -> !WebOrigins.sameOrigin(url, seal.localBaseUrl()))
                    .forEach(formerHosts::add);
            push.publish(service.roster(group.uid()), false, formerHosts);
        }
        log.info("This instance hosts federation group {} now, at version {}", group.uid(), version);
        return group;
    }

    /**
     * Gives up hosting a group: this instance keeps a copy while a station of it is a member, keeps the roster
     * that names the new host for members that fetch it here, and hands that roster to every other member
     * instance.
     *
     * @param group          the group this instance hosted
     * @param newHostBaseUrl where the new host is reached
     * @param handover       the roster that hands the group over, sealed by the host it leaves
     */
    public void retire(FederationGroup group, String newHostBaseUrl, SignedRoster handover) {
        var document = seal.open(handover).orElseThrow();
        boolean retired = Transactions.call(() -> {
            if (!groups.lock(group.id())) return false;
            var current = groups.findById(group.id()).orElseThrow();
            if (!current.hostedHere() || current.rosterVersion() != document.rosterVersion() - 1) return false;
            admissions.deleteAllOf(group.id());
            memberships.deleteBansOf(group.id());
            groups.turnIntoMirror(
                    group.id(),
                    new FederationGroupRepository.Host(group.hostStationUid(), newHostBaseUrl, group.hostPublicKey()));
            handovers.record(group.uid(), newHostBaseUrl, handover.payload(), handover.signature());
            return true;
        });
        if (!retired) return;
        logos.discard(group);
        inbox.receive(handover);
        push.deliverSealed(
                handover,
                document.members().stream()
                        .map(RosterDocument.Member::baseUrl)
                        .filter(url -> !WebOrigins.sameOrigin(url, seal.localBaseUrl()))
                        .filter(url -> !WebOrigins.sameOrigin(url, newHostBaseUrl))
                        .toList());
    }

    /**
     * Hands every group a station of this instance hosts to the instance it moved to, where it hosts them with
     * the key it took along.
     *
     * @param moved          the copy the station left here
     * @param destinationUrl where it lives now
     */
    public void hostMovedAway(Station moved, String destinationUrl) {
        for (var group : groups.findHostedBy(moved.uid())) {
            try {
                var roster = service.roster(group.uid());
                var handover = seal.sealHandover(
                        roster, roster.group().rosterVersion() + 1, moved.uid(), group.hostPublicKey(), destinationUrl);
                retire(group, destinationUrl, handover);
            } catch (RuntimeException e) {
                log.warn("Could not hand federation group {} to {}: {}", group.uid(), destinationUrl, e.getMessage());
            }
        }
    }

    /**
     * The roster that names the new host of a group this instance handed over, for a member fetching it here.
     *
     * @param groupUid the group
     * @return the roster, or empty when the group was not handed over from here lately
     */
    public Optional<SignedRoster> redirect(UUID groupUid) {
        return recent(groupUid).map(handover -> new SignedRoster(handover.rosterPayload(), handover.rosterSignature()));
    }

    /**
     * Where a group this instance handed over is hosted now.
     *
     * @param groupUid the group
     * @return the new host's address, or empty when the group was not handed over from here lately
     */
    public Optional<String> movedTo(UUID groupUid) {
        return recent(groupUid)
                .map(GroupHandoverRepository.Handover::newHostBaseUrl)
                .filter(url -> !WebOrigins.sameOrigin(url, seal.localBaseUrl()));
    }

    private Optional<GroupHandoverRepository.Handover> recent(UUID groupUid) {
        return handovers
                .find(groupUid)
                .filter(handover -> !handover.pending())
                .filter(handover -> handover.handedOverAt().plus(REDIRECT_FOR).isAfter(Instant.now()));
    }

    /**
     * Everything this instance keeps of a group it hosts, with absolute addresses.
     *
     * @param group the group
     * @return the state that travels to a new host
     */
    public HostedGroupState stateOf(FederationGroup group) {
        String here = seal.localBaseUrl();
        return new HostedGroupState(
                group.uid(),
                group.name(),
                group.description(),
                group.logoKey(),
                group.joinPolicy(),
                group.discoveryVisibility(),
                group.intendedCapabilities(),
                group.rosterVersion(),
                memberships.findMembers(group.id()).stream()
                        .map(member -> new RosterDocument.Member(
                                member.stationUid(),
                                addressOf(member.remoteHost(), here),
                                member.stationName(),
                                member.stationPublicKey(),
                                member.role(),
                                member.joinedAt(),
                                member.membershipSignature()))
                        .toList(),
                memberships.findExclusions(group.id()).stream()
                        .map(mark -> new RosterDocument.Exclusion(mark.stationUid(), mark.excludedStationUid()))
                        .toList(),
                admissions.findAllRequests(group.id()).stream()
                        .map(request -> request.withRemoteHost(addressOf(request.remoteHost(), here)))
                        .toList(),
                admissions.findAllInvites(group.id()),
                memberships.findBans(group.id()));
    }

    private static String addressOf(@Nullable String remoteHost, String here) {
        return remoteHost == null ? here : remoteHost;
    }

    static String takenText(UUID groupUid, long version) {
        return SignedText.of("federation-group-transfer-taken", groupUid, version);
    }

    private GroupJoinRequest localized(GroupJoinRequest request) {
        String host = request.remoteHost();
        return request.withRemoteHost(host == null ? null : remoteHostOf(host));
    }

    private @Nullable String remoteHostOf(String baseUrl) {
        return WebOrigins.sameOrigin(baseUrl, seal.localBaseUrl()) ? null : WebOrigins.stripTrailingSlash(baseUrl);
    }
}
