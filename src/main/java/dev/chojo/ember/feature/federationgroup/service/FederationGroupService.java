/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.cluster.repository.ClusterRepository;
import dev.chojo.ember.feature.federation.entity.FederationContract;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupBan;
import dev.chojo.ember.feature.federationgroup.entity.GroupInvite;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinRequest;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.entity.GroupRequestStatus;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupAdmissionRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupHandoverRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.transport.GroupPairConfirmer;
import dev.chojo.ember.feature.federationgroup.transport.GroupRosterPush;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.RandomTokens;
import dev.chojo.ember.util.Sha256;
import dev.chojo.ember.util.WebOrigins;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Runs the federation groups this instance hosts: who gets in, who leaves or is removed, who manages, which
 * members do not want to be paired, and the group's settings.
 *
 * <p>The station hosting the group stays a member and a manager until it hands the host role to another
 * manager station.
 *
 * <p>Every change raises the roster version first, which also locks the group for the rest of the
 * transaction, so two managers acting at once produce two versions one after the other and never a lost
 * change. Members are named by their station identity; a station of another instance reaches these methods
 * only through a signed call that proves it is that station.
 */
@Singleton
public class FederationGroupService {
    /** The most member stations a group may have. */
    public static final int MAX_MEMBERS = 200;

    /** The most groups a station may be a member of. */
    public static final int MAX_GROUPS_PER_STATION = 20;

    /** The most requests that may wait at a group at once. */
    public static final int MAX_WAITING_REQUESTS = 50;

    /** The most invites of a group that may be open at once. */
    public static final int MAX_OPEN_INVITES = 50;

    /** The longest name a group may have. */
    public static final int MAX_NAME_LENGTH = 100;

    /** The longest description a group may have. */
    public static final int MAX_DESCRIPTION_LENGTH = 2000;

    /** The longest message a station asking to join may write to the managers. */
    public static final int MAX_MESSAGE_LENGTH = 1000;

    private static final Logger log = LoggerFactory.getLogger(FederationGroupService.class);

    private final FederationGroupRepository groups;
    private final GroupMembershipRepository memberships;
    private final GroupAdmissionRepository admissions;
    private final StationRepository stations;
    private final ClusterRepository clusters;
    private final GroupSignatures signatures;
    private final GroupRosterPush push;
    private final GroupPairing pairing;
    private final GroupPairConfirmer confirmer;
    private final GroupHandoverRepository handovers;
    private final GroupNotices notices;
    private final GroupLogoService logos;
    private final String instanceHost;

    @Inject
    public FederationGroupService(
            FederationGroupRepository groups,
            GroupMembershipRepository memberships,
            GroupAdmissionRepository admissions,
            StationRepository stations,
            ClusterRepository clusters,
            GroupSignatures signatures,
            GroupRosterPush push,
            GroupPairing pairing,
            GroupPairConfirmer confirmer,
            GroupHandoverRepository handovers,
            GroupNotices notices,
            GroupLogoService logos,
            Api api) {
        this.groups = groups;
        this.memberships = memberships;
        this.admissions = admissions;
        this.stations = stations;
        this.clusters = clusters;
        this.signatures = signatures;
        this.push = push;
        this.pairing = pairing;
        this.confirmer = confirmer;
        this.handovers = handovers;
        this.notices = notices;
        this.logos = logos;
        this.instanceHost = WebOrigins.hostAndPort(api.baseUrl());
    }

    /**
     * A station that wants to become a member, with everything the host keeps of it.
     *
     * @param stationUid          the station
     * @param remoteHost          where its instance is reached, or {@code null} when it lives here
     * @param stationName         its name
     * @param publicKey           its federation key
     * @param remoteInstanceKey   the discovery key of its instance, or {@code null} for a station here
     * @param contract            the contract its instance speaks, or {@code null} for a station here
     * @param message             what it writes to the managers, empty when nothing
     * @param membershipSignature its signature over the group uid, its uid and its key
     */
    public record Applicant(
            UUID stationUid,
            @Nullable String remoteHost,
            String stationName,
            String publicKey,
            @Nullable String remoteInstanceKey,
            @Nullable FederationContract contract,
            String message,
            String membershipSignature) {}

    /**
     * Creates a group hosted by a station of this instance, which becomes its first manager.
     *
     * @param stationId the founding station
     * @param settings  what it chose for the group
     * @return the roster of the new group
     */
    public Roster create(int stationId, FederationGroupRepository.Settings settings) {
        var settled = settle(settings);
        Station station = requireStation(stationId);
        requireNoClusterHome(stationId);
        requireRoomForAnotherGroup(station.uid());
        UUID groupUid = UUID.randomUUID();
        var membership = signatures.signMembership(stationId, station.uid(), groupUid);
        var group = Transactions.call(() -> {
            var created = groups.create(
                    groupUid, new FederationGroupRepository.Host(station.uid(), null, membership.publicKey()), settled);
            memberships.saveMember(
                    created.id(),
                    new GroupMembershipRepository.NewMember(
                            station.uid(),
                            null,
                            station.name(),
                            membership.publicKey(),
                            GroupRole.MANAGER,
                            Instant.now(),
                            membership.signature()));
            return created;
        });
        log.info("Station {} created federation group {}", stationId, group.uid());
        return roster(group);
    }

    /**
     * Refuses a station of this instance that may not join another group: the station a cluster keeps its own
     * things on, or one that is in as many groups as a station may be, hosted here or elsewhere.
     *
     * @param stationId the station
     */
    public void requireMayJoinAnother(int stationId) {
        requireNoClusterHome(stationId);
        requireRoomForAnotherGroup(requireStation(stationId).uid());
    }

    /**
     * A station of this instance as it asks to join a group, signed by itself.
     *
     * @param stationId the station
     * @param groupUid  the group it wants to join
     * @param message   what it writes to the managers
     * @return the applicant
     */
    public Applicant applicantHere(int stationId, UUID groupUid, String message) {
        Station station = requireStation(stationId);
        requireNoClusterHome(stationId);
        String settled = settleMessage(message);
        var membership = signatures.signMembership(stationId, station.uid(), groupUid);
        return new Applicant(
                station.uid(),
                null,
                station.name(),
                membership.publicKey(),
                null,
                null,
                settled,
                membership.signature());
    }

    /**
     * A message to the managers as it is kept: without surrounding blanks, and refused when longer than
     * {@link #MAX_MESSAGE_LENGTH}.
     *
     * @param message what the station wrote
     * @return the message to keep
     */
    public static String settleMessage(String message) {
        String settled = message.strip();
        if (settled.length() > MAX_MESSAGE_LENGTH) throw FederationRefusal.GROUP_MESSAGE_TOO_LONG.raise();
        return settled;
    }

    /**
     * The roster of a group this instance hosts, at its current version.
     *
     * @param groupUid the group
     * @return the roster
     */
    public Roster roster(UUID groupUid) {
        return roster(requireHosted(groupUid));
    }

    private Roster roster(FederationGroup group) {
        return new Roster(
                groups.findById(group.id()).orElse(group),
                memberships.findMembers(group.id()),
                memberships.findExclusions(group.id()));
    }

    /**
     * The code a station enters to ask to join a group this instance hosts.
     *
     * @param groupUid the group
     * @return its group code
     */
    public String groupCode(UUID groupUid) {
        return GroupCodes.groupCode(requireHosted(groupUid).uid(), instanceHost);
    }

    /**
     * Records a station's request to join. A station asking again after a decline starts over, once the
     * cooldown has passed.
     *
     * @param groupUid  the group
     * @param applicant the asking station
     * @return the pending request
     */
    public GroupJoinRequest request(UUID groupUid, Applicant applicant) {
        var group = requireHosted(groupUid);
        if (group.joinPolicy() == GroupJoinPolicy.INVITE) {
            throw FederationRefusal.GROUP_INVITE_ONLY.raise();
        }
        requireSigned(group, applicant);
        requireAdmissible(group, applicant);
        var earlier = admissions.findRequest(group.id(), applicant.stationUid());
        earlier.ifPresent(found -> {
            if (found.coolingDown(Instant.now())) throw FederationRefusal.GROUP_REQUEST_COOLING_DOWN.raise();
        });
        boolean waitedAlready = earlier.filter(found -> found.status() == GroupRequestStatus.PENDING)
                .isPresent();
        if (admissions.countPending(group.id()) >= MAX_WAITING_REQUESTS && !waitedAlready) {
            throw FederationRefusal.GROUP_TOO_MANY_WAITING.raise();
        }
        var request = admissions.recordRequest(
                group.id(),
                new GroupAdmissionRepository.NewRequest(
                        applicant.stationUid(),
                        applicant.remoteHost(),
                        applicant.stationName(),
                        applicant.publicKey(),
                        applicant.remoteInstanceKey(),
                        applicant.contract(),
                        applicant.message(),
                        applicant.membershipSignature()));
        log.info("Station {} asked to join federation group {}", applicant.stationUid(), groupUid);
        if (!waitedAlready) {
            notices.requestReceived(group, memberships.findMembers(group.id()), applicant.stationName());
        }
        return request;
    }

    /**
     * The requests waiting at a group, for its managers.
     *
     * @param groupUid   the group
     * @param managerUid the asking manager station
     * @return the pending requests, oldest first
     */
    public List<GroupJoinRequest> waitingRequests(UUID groupUid, UUID managerUid) {
        var group = requireHosted(groupUid);
        requireManager(group, managerUid);
        return admissions.findPending(group.id());
    }

    /**
     * Lets a waiting station in.
     *
     * @param groupUid   the group
     * @param managerUid the manager station answering
     * @param requestId  the request
     * @return the roster with the new member
     */
    public Roster accept(UUID groupUid, UUID managerUid, int requestId) {
        var group = requireHosted(groupUid);
        var request = change(group, () -> {
            requireManager(group, managerUid);
            var pending = requirePendingRequest(group, requestId);
            requireOutsideAndWelcome(group, pending.stationUid());
            requireRoomInGroup(group);
            if (pending.remoteHost() == null) requireRoomForAnotherGroup(pending.stationUid());
            if (!admissions.answer(pending.id(), GroupRequestStatus.ACCEPTED, managerUid)) {
                throw FederationRefusal.GROUP_REQUEST_NOT_HERE.raise();
            }
            memberships.saveMember(
                    group.id(),
                    new GroupMembershipRepository.NewMember(
                            pending.stationUid(),
                            pending.remoteHost(),
                            pending.stationName(),
                            pending.stationPublicKey(),
                            GroupRole.MEMBER,
                            Instant.now(),
                            pending.membershipSignature()));
            return pending;
        });
        log.info("Federation group {} let in station {}", groupUid, request.stationUid());
        var after = roster(group);
        if (request.remoteHost() == null) {
            notices.requestAnswered(
                    request.stationUid(), group.uid(), after.group().name(), true);
        }
        return after;
    }

    /**
     * Turns a waiting station away. It may ask again once the cooldown has passed.
     *
     * @param groupUid   the group
     * @param managerUid the manager station answering
     * @param requestId  the request
     */
    public void decline(UUID groupUid, UUID managerUid, int requestId) {
        var group = requireHosted(groupUid);
        requireManager(group, managerUid);
        var request = requirePendingRequest(group, requestId);
        if (!admissions.answer(request.id(), GroupRequestStatus.DECLINED, managerUid)) {
            throw FederationRefusal.GROUP_REQUEST_NOT_HERE.raise();
        }
        log.info("Federation group {} declined station {}", groupUid, request.stationUid());
        if (request.remoteHost() == null) {
            notices.requestAnswered(request.stationUid(), group.uid(), group.name(), false);
        }
    }

    /**
     * Issues an invite code, which admits one station at once.
     *
     * @param groupUid   the group
     * @param managerUid the manager station issuing it
     * @return the invite code, shown once; only the hash of its token is kept
     */
    public String issueInvite(UUID groupUid, UUID managerUid) {
        var group = requireHosted(groupUid);
        requireManager(group, managerUid);
        if (admissions.findOpenInvites(group.id()).size() >= MAX_OPEN_INVITES) {
            throw FederationRefusal.GROUP_TOO_MANY_INVITES.raise();
        }
        String token = RandomTokens.urlSafe(24);
        admissions.createInvite(
                group.id(), Sha256.hex(token), managerUid, Instant.now().plus(GroupInvite.LIFETIME));
        return GroupCodes.inviteCode(group.uid(), instanceHost, token);
    }

    /**
     * The invites of a group that still admit a station, for its managers.
     *
     * @param groupUid   the group
     * @param managerUid the asking manager station
     * @return the open invites, newest first
     */
    public List<GroupInvite> openInvites(UUID groupUid, UUID managerUid) {
        var group = requireHosted(groupUid);
        requireManager(group, managerUid);
        return admissions.findOpenInvites(group.id());
    }

    /**
     * Withdraws an invite before anybody used it.
     *
     * @param groupUid   the group
     * @param managerUid the manager station withdrawing it
     * @param inviteId   the invite
     */
    public void withdrawInvite(UUID groupUid, UUID managerUid, int inviteId) {
        var group = requireHosted(groupUid);
        requireManager(group, managerUid);
        if (!admissions.deleteInvite(group.id(), inviteId)) throw FederationRefusal.GROUP_INVITE_NOT_HERE.raise();
    }

    /**
     * Admits a station holding an invite, whatever the group's join policy. A request the station still has
     * waiting is closed with it.
     *
     * @param groupUid  the group
     * @param token     the invite token
     * @param applicant the joining station
     * @return the roster with the new member
     */
    public Roster joinByInvite(UUID groupUid, String token, Applicant applicant) {
        var group = requireHosted(groupUid);
        requireSigned(group, applicant);
        var invite = admissions
                .findInvite(Sha256.hex(token))
                .filter(found -> found.groupId() == group.id() && found.open(Instant.now()))
                .orElseThrow(FederationRefusal.GROUP_INVITE_NOT_VALID::raise);
        change(group, () -> {
            requireAdmissible(group, applicant);
            if (!admissions.useInvite(invite.id(), applicant.stationUid())) {
                throw FederationRefusal.GROUP_INVITE_NOT_VALID.raise();
            }
            memberships.saveMember(
                    group.id(),
                    new GroupMembershipRepository.NewMember(
                            applicant.stationUid(),
                            applicant.remoteHost(),
                            applicant.stationName(),
                            applicant.publicKey(),
                            GroupRole.MEMBER,
                            Instant.now(),
                            applicant.membershipSignature()));
            admissions.deletePendingRequest(group.id(), applicant.stationUid());
            return null;
        });
        log.info("Station {} joined federation group {} by invite", applicant.stationUid(), groupUid);
        return roster(group);
    }

    /**
     * A member leaves the group on its own, which bans nothing. The last member leaving ends the group.
     *
     * @param groupUid   the group
     * @param stationUid the leaving member
     * @return the roster without it; when the group ended, its last roster at the raised version with no
     *     members
     */
    public Roster leave(UUID groupUid, UUID stationUid) {
        var group = requireHosted(groupUid);
        var last = change(group, () -> {
            var member = requireMember(group, stationUid);
            var everyone = memberships.findMembers(group.id());
            if (everyone.size() == 1) return endGroup(group);
            if (member.stationUid().equals(group.hostStationUid())) {
                throw FederationRefusal.GROUP_HOST_HANDS_OVER.raise();
            }
            if (member.manager() && managerCount(everyone) == 1) throw FederationRefusal.GROUP_LAST_MANAGER.raise();
            memberships.removeMember(group.id(), stationUid);
            memberships.removeExclusionsOf(group.id(), stationUid);
            return null;
        });
        log.info("Station {} left federation group {}", stationUid, groupUid);
        return last != null ? withoutMembers(last.last()) : roster(group);
    }

    /**
     * Removes a member, which bans it until a manager lets it back.
     *
     * @param groupUid   the group
     * @param managerUid the manager station removing it
     * @param stationUid the removed member
     * @return the roster without it
     */
    public Roster remove(UUID groupUid, UUID managerUid, UUID stationUid) {
        var group = requireHosted(groupUid);
        if (managerUid.equals(stationUid)) throw FederationRefusal.GROUP_REMOVES_ITSELF.raise();
        var removed = change(group, () -> {
            requireManager(group, managerUid);
            var member = requireMember(group, stationUid);
            if (member.stationUid().equals(group.hostStationUid())) {
                throw FederationRefusal.GROUP_HOST_HANDS_OVER.raise();
            }
            memberships.removeMember(group.id(), stationUid);
            memberships.removeExclusionsOf(group.id(), stationUid);
            memberships.ban(group.id(), stationUid, member.stationName(), managerUid);
            admissions.deletePendingRequest(group.id(), stationUid);
            return member;
        });
        log.info("Station {} was removed from federation group {}", stationUid, groupUid);
        var after = roster(group);
        if (removed.local()) notices.removed(stationUid, after.group().name());
        return after;
    }

    /**
     * Lets a removed station back: it may ask again and use invites.
     *
     * @param groupUid   the group
     * @param managerUid the manager station
     * @param stationUid the removed station
     */
    public void liftBan(UUID groupUid, UUID managerUid, UUID stationUid) {
        var group = requireHosted(groupUid);
        requireManager(group, managerUid);
        if (!memberships.liftBan(group.id(), stationUid)) throw FederationRefusal.GROUP_BAN_NOT_HERE.raise();
    }

    /**
     * The stations removed from a group, for its managers.
     *
     * @param groupUid   the group
     * @param managerUid the asking manager station
     * @return the bans, the latest first
     */
    public List<GroupBan> bans(UUID groupUid, UUID managerUid) {
        var group = requireHosted(groupUid);
        requireManager(group, managerUid);
        return memberships.findBans(group.id());
    }

    /**
     * Makes a member a manager of the group, or a manager a plain member again. The last manager stays one.
     *
     * @param groupUid   the group
     * @param managerUid the manager station deciding
     * @param stationUid the member
     * @param role       its new role
     * @return the roster with the change
     */
    public Roster setRole(UUID groupUid, UUID managerUid, UUID stationUid, GroupRole role) {
        var group = requireHosted(groupUid);
        requireManager(group, managerUid);
        if (requireMember(group, stationUid).role() == role) return roster(group);
        change(group, () -> {
            requireManager(group, managerUid);
            var member = requireMember(group, stationUid);
            if (member.role() == role) return null;
            if (role == GroupRole.MEMBER) {
                if (stationUid.equals(group.hostStationUid())) throw FederationRefusal.GROUP_HOST_HANDS_OVER.raise();
                if (managerCount(memberships.findMembers(group.id())) == 1) {
                    throw FederationRefusal.GROUP_LAST_MANAGER.raise();
                }
            }
            memberships.setRole(group.id(), stationUid, role);
            return null;
        });
        return roster(group);
    }

    /**
     * Sets or takes back a member's mark that it does not want a pair with another member.
     *
     * @param groupUid   the group
     * @param stationUid the member setting the mark
     * @param otherUid   the member it names
     * @param notPaired  whether the two are not to be paired
     * @return the roster with the change
     */
    public Roster setExcluded(UUID groupUid, UUID stationUid, UUID otherUid, boolean notPaired) {
        var group = requireHosted(groupUid);
        if (stationUid.equals(otherUid)) throw FederationRefusal.GROUP_EXCLUDES_ITSELF.raise();
        requireMember(group, stationUid);
        requireMember(group, otherUid);
        boolean marked = memberships.findExclusions(group.id()).stream()
                .anyMatch(exclusion -> exclusion.stationUid().equals(stationUid)
                        && exclusion.excludedStationUid().equals(otherUid));
        if (marked == notPaired) return roster(group);
        change(group, () -> {
            requireMember(group, stationUid);
            requireMember(group, otherUid);
            if (notPaired) {
                memberships.addExclusion(group.id(), stationUid, otherUid);
            } else {
                memberships.removeExclusion(group.id(), stationUid, otherUid);
            }
            return null;
        });
        return roster(group);
    }

    /**
     * Changes the settings of a group.
     *
     * @param groupUid   the group
     * @param managerUid the manager station changing them
     * @param settings   the new settings
     * @return the roster with the change
     */
    public Roster updateSettings(UUID groupUid, UUID managerUid, FederationGroupRepository.Settings settings) {
        var group = requireHosted(groupUid);
        var settled = settle(settings);
        change(group, () -> {
            requireManager(group, managerUid);
            groups.updateSettings(group.id(), settled);
            return null;
        });
        return roster(group);
    }

    /**
     * Dissolves a group: it is gone, with every member, request, invite and ban.
     *
     * @param groupUid   the group
     * @param managerUid the manager station dissolving it
     * @return the last roster at a raised version, with the members that are to drop the group
     */
    public Roster dissolve(UUID groupUid, UUID managerUid) {
        var group = requireHosted(groupUid);
        var ended = change(group, () -> {
            requireManager(group, managerUid);
            return endGroup(group);
        });
        log.info("Station {} dissolved federation group {}", managerUid, groupUid);
        notices.dissolved(
                localOthers(ended.last().members(), managerUid),
                ended.last().group().name());
        return ended.last();
    }

    /**
     * Runs a change to a group in one transaction that first raises its roster version, which also locks the
     * group: every check inside sees the group as no concurrent change can alter it any more, and a refusal
     * rolls the raise back.
     */
    private <T> T change(FederationGroup group, Supplier<T> body) {
        return Transactions.call(() -> {
            if (groups.raiseVersion(group.id()).isEmpty()) throw FederationRefusal.GROUP_NOT_HERE.raise();
            if (handovers
                    .find(group.uid())
                    .filter(GroupHandoverRepository.Handover::pending)
                    .isPresent()) {
                throw FederationRefusal.GROUP_HANDOVER_RUNNING.raise();
            }
            var formerHosts = memberships.findMembers(group.id()).stream()
                    .map(GroupMember::remoteHost)
                    .filter(Objects::nonNull)
                    .toList();
            T result = body.get();
            Transactions.afterCommit(() -> {
                if (result instanceof Ended ended) {
                    push.publish(ended.last(), true, formerHosts, group.hostStationUid());
                    pairing.release(ended.heldPairs());
                    logos.discard(group);
                } else {
                    push.publish(roster(group), false, formerHosts, group.hostStationUid());
                    groups.findById(group.id()).ifPresent(now -> confirmer.confirmLater(pairing.apply(now)));
                }
            });
            return result;
        });
    }

    /** Reads the last roster under the lock and removes the group with everything it holds. */
    private Ended endGroup(FederationGroup group) {
        var last = roster(group);
        var held = groups.findHeldPartnerIds(group.id());
        groups.delete(group.id());
        return new Ended(last, held);
    }

    /**
     * A group that is gone, with the roster it last had and the pairs it held here.
     *
     * @param last      the last roster, at the version that ended the group
     * @param heldPairs the pairs it held, which go unless something else holds them
     */
    private record Ended(Roster last, List<Integer> heldPairs) {}

    /** The members that live on this instance, without the station that caused the change. */
    private static List<UUID> localOthers(List<GroupMember> members, UUID actingUid) {
        return members.stream()
                .filter(GroupMember::local)
                .map(GroupMember::stationUid)
                .filter(uid -> !uid.equals(actingUid))
                .toList();
    }

    private static Roster withoutMembers(Roster last) {
        return new Roster(last.group(), List.of(), List.of());
    }

    /**
     * Hands the host role to another managing station of this instance. The roster that names it is sealed by
     * the host it leaves, so the members take it.
     *
     * @param groupUid   the group
     * @param managerUid the manager station deciding
     * @param newHostUid the managing station that hosts the group from now on
     * @return the roster with the new host
     */
    public Roster handOverHere(UUID groupUid, UUID managerUid, UUID newHostUid) {
        var group = requireHosted(groupUid);
        change(group, () -> {
            requireManager(group, managerUid);
            var next = requireMember(group, newHostUid);
            if (!next.manager()) throw FederationRefusal.GROUP_NEW_HOST_NOT_MANAGER.raise();
            boolean here = next.local()
                    && stations.findByUid(newHostUid)
                            .map(station -> signatures.publicKeyOf(station.id()).equals(next.stationPublicKey()))
                            .orElse(false);
            if (!here) throw FederationRefusal.GROUP_NOT_A_MEMBER.raise();
            groups.moveHost(group.id(), new FederationGroupRepository.Host(newHostUid, null, next.stationPublicKey()));
            return null;
        });
        log.info("Federation group {} is hosted by station {} now", groupUid, newHostUid);
        logos.discard(group);
        var after = roster(group);
        after.member(newHostUid)
                .ifPresent(host -> notices.hostChanged(
                        localOthers(after.members(), managerUid).stream()
                                .filter(uid -> !uid.equals(newHostUid))
                                .toList(),
                        group.uid(),
                        after.group().name(),
                        host.stationName()));
        return after;
    }

    /**
     * Records that a member station moved to another instance, or to this one.
     *
     * @param groupUid   the group
     * @param stationUid the member
     * @param remoteHost where its instance is reached now, or {@code null} for this instance
     * @return the roster with the member at its new address
     */
    public Roster relocate(UUID groupUid, UUID stationUid, @Nullable String remoteHost) {
        var group = requireHosted(groupUid);
        change(group, () -> {
            requireMember(group, stationUid);
            memberships.moveMember(group.id(), stationUid, remoteHost);
            return null;
        });
        log.info("Station {} of federation group {} moved to {}", stationUid, groupUid, remoteHost);
        return roster(group);
    }

    /**
     * A member of a group this instance hosts.
     *
     * @param groupUid   the group
     * @param stationUid the station
     * @return its membership, or empty when it is no member
     * @throws RefusalResponse {@link FederationRefusal#GROUP_NOT_HERE} for a group not hosted here
     */
    public Optional<GroupMember> hostedMember(UUID groupUid, UUID stationUid) {
        return memberships.findMember(requireHosted(groupUid).id(), stationUid);
    }

    /**
     * Notes on the host that the members of one instance were just heard from.
     *
     * @param groupUid   the group
     * @param remoteHost the instance, or {@code null} for this one
     */
    public void seen(UUID groupUid, @Nullable String remoteHost) {
        memberships.markSeen(requireHosted(groupUid).id(), remoteHost);
    }

    /**
     * Lets go of the members of the hosted groups whose instance was not heard from since the given moment, as
     * if they had left. A station dropped this way may ask again.
     *
     * @param seenBefore the moment a member counts as gone
     * @return how many members were let go
     */
    public int dropUnseen(Instant seenBefore) {
        int dropped = 0;
        for (var group : groups.findHostedHere()) {
            for (var member : memberships.findUnseenSince(group.id(), seenBefore)) {
                change(group, () -> {
                    memberships.removeMember(group.id(), member.stationUid());
                    memberships.removeExclusionsOf(group.id(), member.stationUid());
                    return null;
                });
                dropped++;
                log.info(
                        "Let go of station {} in federation group {}, its instance was not heard from",
                        member.stationUid(),
                        group.uid());
            }
        }
        return dropped;
    }

    private FederationGroup requireHosted(UUID groupUid) {
        return groups.findByUid(groupUid)
                .filter(FederationGroup::hostedHere)
                .orElseThrow(FederationRefusal.GROUP_NOT_HERE::raise);
    }

    private GroupMember requireMember(FederationGroup group, UUID stationUid) {
        return memberships.findMember(group.id(), stationUid).orElseThrow(FederationRefusal.GROUP_NOT_A_MEMBER::raise);
    }

    private void requireManager(FederationGroup group, UUID stationUid) {
        boolean manager = memberships
                .findMember(group.id(), stationUid)
                .map(GroupMember::manager)
                .orElse(false);
        if (!manager) throw FederationRefusal.GROUP_MANAGERS_ONLY.raise();
    }

    private GroupJoinRequest requirePendingRequest(FederationGroup group, int requestId) {
        return admissions
                .findRequest(requestId)
                .filter(request -> request.groupId() == group.id() && request.status() == GroupRequestStatus.PENDING)
                .orElseThrow(FederationRefusal.GROUP_REQUEST_NOT_HERE::raise);
    }

    private void requireSigned(FederationGroup group, Applicant applicant) {
        if (!signatures.membershipHolds(
                group.uid(), applicant.stationUid(), applicant.publicKey(), applicant.membershipSignature())) {
            throw FederationRefusal.GROUP_MEMBERSHIP_SIGNATURE_NOT_GOOD.raise();
        }
    }

    private void requireAdmissible(FederationGroup group, Applicant applicant) {
        requireOutsideAndWelcome(group, applicant.stationUid());
        if (applicant.remoteHost() == null) requireRoomForAnotherGroup(applicant.stationUid());
        requireRoomInGroup(group);
    }

    private void requireOutsideAndWelcome(FederationGroup group, UUID stationUid) {
        if (memberships.findMember(group.id(), stationUid).isPresent()) {
            throw FederationRefusal.GROUP_ALREADY_MEMBER.raise();
        }
        if (memberships.isBanned(group.id(), stationUid)) throw FederationRefusal.GROUP_STATION_REMOVED.raise();
    }

    private void requireRoomInGroup(FederationGroup group) {
        if (memberships.countMembers(group.id()) >= MAX_MEMBERS) throw FederationRefusal.GROUP_FULL.raise();
    }

    private void requireRoomForAnotherGroup(UUID stationUid) {
        if (memberships.countGroupsOf(stationUid) >= MAX_GROUPS_PER_STATION) {
            throw FederationRefusal.GROUP_LIMIT_OF_STATION.raise();
        }
    }

    private void requireNoClusterHome(int stationId) {
        if (clusters.findByHomeStation(stationId).isPresent()) throw FederationRefusal.GROUP_CLUSTER_HOME.raise();
    }

    private Station requireStation(int stationId) {
        return stations.findById(stationId).orElseThrow(FederationRefusal.FEDERATION_STATION_NOT_HERE::raise);
    }

    private static long managerCount(List<GroupMember> members) {
        return members.stream().filter(GroupMember::manager).count();
    }

    private static FederationGroupRepository.Settings settle(FederationGroupRepository.Settings settings) {
        String name = settings.name().strip();
        String description = settings.description().strip();
        if (name.isEmpty()) throw FederationRefusal.GROUP_NAME_MISSING.raise();
        if (name.length() > MAX_NAME_LENGTH || description.length() > MAX_DESCRIPTION_LENGTH) {
            throw FederationRefusal.GROUP_TEXT_TOO_LONG.raise();
        }
        return new FederationGroupRepository.Settings(
                name,
                description,
                settings.joinPolicy(),
                settings.discoveryVisibility(),
                settings.intendedCapabilities());
    }
}
