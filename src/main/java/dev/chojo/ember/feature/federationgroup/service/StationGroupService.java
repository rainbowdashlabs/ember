/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.PairRequestPeers;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupBan;
import dev.chojo.ember.feature.federationgroup.entity.GroupExclusion;
import dev.chojo.ember.feature.federationgroup.entity.GroupInvite;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinRequest;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupAdmissionRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupHandoverRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupJoinRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.transport.GroupHandovers;
import dev.chojo.ember.feature.federationgroup.transport.ManageCommand;
import dev.chojo.ember.feature.federationgroup.transport.RemoteGroupMembership;
import dev.chojo.ember.feature.federationgroup.transport.RosterDocument;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.WebOrigins;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Federation groups as a station of this instance sees and runs them, whether the group is hosted here or by
 * another instance.
 *
 * <p>A group hosted here is changed through {@link FederationGroupService} and {@link GroupHandovers}; one hosted
 * elsewhere through a signed call to its host, whose answer carries the roster this instance takes. Either way
 * the host decides: who manages, who is banned, and every limit is checked where the group lives, so a refusal
 * from another host reaches the station as it was given there. What a station reads about a group comes from
 * this instance's own copy, the last roster it took.
 */
@Singleton
public class StationGroupService {
    private final FederationGroupService service;
    private final GroupHandovers handovers;
    private final RemoteGroupMembership remote;
    private final GroupDiscoveryService discovery;
    private final GroupLogoService logos;
    private final FederationGroupRepository groups;
    private final GroupMembershipRepository memberships;
    private final GroupJoinRepository joins;
    private final GroupAdmissionRepository admissions;
    private final GroupHandoverRepository handoverRecords;
    private final FederationRepository partners;
    private final StationRepository stations;
    private final PairRequestPeers peers;
    private final String instanceHost;
    private final String localBaseUrl;

    @Inject
    public StationGroupService(
            FederationGroupService service,
            GroupHandovers handovers,
            RemoteGroupMembership remote,
            GroupDiscoveryService discovery,
            GroupLogoService logos,
            FederationGroupRepository groups,
            GroupMembershipRepository memberships,
            GroupJoinRepository joins,
            GroupAdmissionRepository admissions,
            GroupHandoverRepository handoverRecords,
            FederationRepository partners,
            StationRepository stations,
            PairRequestPeers peers,
            Api api) {
        this.service = service;
        this.handovers = handovers;
        this.remote = remote;
        this.discovery = discovery;
        this.logos = logos;
        this.groups = groups;
        this.memberships = memberships;
        this.joins = joins;
        this.admissions = admissions;
        this.handoverRecords = handoverRecords;
        this.partners = partners;
        this.stations = stations;
        this.peers = peers;
        this.instanceHost = WebOrigins.hostAndPort(api.baseUrl());
        this.localBaseUrl = WebOrigins.stripTrailingSlash(api.baseUrl());
    }

    /**
     * What a station sets a group to. A name left out is refused as missing by the group; the join policy, the
     * visibility and the features have to be given.
     *
     * @param name                 its name
     * @param description          its description
     * @param joinPolicy           who may become a member
     * @param discoveryVisibility  who sees it in discovery
     * @param intendedCapabilities the features it is meant for
     */
    public record FederationGroupSettings(
            @Nullable String name,
            @Nullable String description,
            @Nullable GroupJoinPolicy joinPolicy,
            @Nullable DiscoveryVisibility discoveryVisibility,
            @Nullable Set<CapabilityType> intendedCapabilities) {
        FederationGroupRepository.Settings settled() {
            if (joinPolicy == null || discoveryVisibility == null || intendedCapabilities == null) {
                throw FederationRefusal.GROUP_SETTINGS_INCOMPLETE.raise();
            }
            return new FederationGroupRepository.Settings(
                    name == null ? "" : name,
                    description == null ? "" : description,
                    joinPolicy,
                    discoveryVisibility,
                    intendedCapabilities);
        }
    }

    /**
     * A group a station is a member of, as its list and its page show it.
     *
     * @param uid                  the group
     * @param name                 its name
     * @param description          its description, empty when none
     * @param logoUrl              where this instance serves its logo, or {@code null} where it shows none
     * @param role                 the station's role in it
     * @param hostStationName      the station hosting it
     * @param hostInstance         the host and port of the instance hosting it, or {@code null} for this one
     * @param memberCount          how many stations are members
     * @param joinPolicy           who may become a member
     * @param discoveryVisibility  who sees it in discovery
     * @param intendedCapabilities the features it is meant for
     * @param groupCode            the code a station enters to ask to join; every member sees it, since it only
     *                             lets a station ask and the managers still decide
     * @param hosting              whether the reading station hosts the group, which it cannot leave before handing
     *                             the host role on
     * @param handover             the handover to another instance that waits for the new host's answer, or
     *                             {@code null}; only the instance hosting the group knows of one, so a group hosted
     *                             elsewhere always shows none
     */
    public record FederationGroupSummary(
            UUID uid,
            String name,
            String description,
            @Nullable String logoUrl,
            GroupRole role,
            String hostStationName,
            @Nullable String hostInstance,
            int memberCount,
            GroupJoinPolicy joinPolicy,
            DiscoveryVisibility discoveryVisibility,
            Set<CapabilityType> intendedCapabilities,
            String groupCode,
            boolean hosting,
            @Nullable FederationGroupHandover handover) {}

    /**
     * A handover of the host role that waits for the new host to answer. Until it answers the group takes no
     * changes; without an answer for {@link GroupHandovers#UNANSWERED_FOR} the group stays where it is.
     *
     * @param stationName the station that is to host the group
     * @param since       when the handover was made
     */
    public record FederationGroupHandover(String stationName, Instant since) {}

    /**
     * A request of the station to join a group that waits for an answer.
     *
     * @param groupUid     the group
     * @param groupName    its name, or {@code null} for a group hosted elsewhere, whose name comes with its roster
     * @param hostInstance the host and port of the instance hosting it, or {@code null} for this one
     * @param since        when the station asked
     */
    public record FederationGroupWaiting(
            UUID groupUid,
            @Nullable String groupName,
            @Nullable String hostInstance,
            Instant since) {}

    /**
     * The groups of a station and its requests to join further ones.
     *
     * @param groups  its groups, by name
     * @param waiting its requests that wait for an answer, the newest first
     */
    public record StationFederationGroups(List<FederationGroupSummary> groups, List<FederationGroupWaiting> waiting) {}

    /**
     * A group's identity, for pickers and filters.
     *
     * @param uid  the group
     * @param name its name
     */
    public record FederationGroupRef(UUID uid, String name) {}

    /** How the station's pair with another member stands. */
    public enum FederationGroupPairState {
        /** The two are federated. */
        PAIRED,
        /** The station paused the pair. */
        PAUSED,
        /** The pair waits for the other side to confirm it. */
        WAITING,
        /** There is no pair between the two. */
        NOT_PAIRED
    }

    /** Why two members of a group are not paired. */
    public enum FederationGroupNotPairedReason {
        /** One of the two marked the other as not to be paired. */
        EXCLUDED,
        /** This instance refuses to deal with the instance of the other member. */
        BLOCKED_INSTANCE,
        /** The pair is not made yet, or the two instances cannot federate. */
        NOT_YET
    }

    /**
     * A member of a group as the reading station sees it.
     *
     * @param stationUid  the member
     * @param stationName its name
     * @param instance    the host and port of its instance, or {@code null} for this one
     * @param role        its role
     * @param joinedAt    when it joined
     * @param self        whether it is the reading station
     * @param pair        how the reading station's pair with it stands, or {@code null} for the station itself
     * @param reason      why the two are not paired, or {@code null} where they are
     * @param notPaired   whether the reading station marked it as not to be paired
     * @param host        whether it hosts the group, which it cannot leave or lose its role in before handing over
     */
    public record FederationGroupMember(
            UUID stationUid,
            String stationName,
            @Nullable String instance,
            GroupRole role,
            Instant joinedAt,
            boolean self,
            @Nullable FederationGroupPairState pair,
            @Nullable FederationGroupNotPairedReason reason,
            boolean notPaired,
            boolean host) {}

    /**
     * A group's page.
     *
     * @param group     the group
     * @param members   its members, managers first, then by name
     * @param hostedHere whether this instance hosts it, the only place its logo is set
     */
    public record FederationGroupDetail(
            FederationGroupSummary group, List<FederationGroupMember> members, boolean hostedHere) {}

    /**
     * What came of entering a group code.
     *
     * @param groupUid  the group
     * @param joined    whether the station is a member at once, with an invite
     * @param requestId the request that waits for the managers, or {@code null} when it joined at once
     */
    public record FederationGroupJoinOutcome(
            UUID groupUid, boolean joined, @Nullable Integer requestId) {}

    /**
     * A request to join, for the managers.
     *
     * @param id          the request
     * @param stationUid  the asking station
     * @param stationName its name
     * @param instance    the host and port of its instance, or {@code null} for this one
     * @param message     what it wrote to the managers
     * @param createdAt   when it asked
     */
    public record FederationGroupRequestView(
            int id,
            UUID stationUid,
            String stationName,
            @Nullable String instance,
            String message,
            Instant createdAt) {
        static FederationGroupRequestView of(GroupJoinRequest request) {
            return new FederationGroupRequestView(
                    request.id(),
                    request.stationUid(),
                    request.stationName(),
                    hostOf(request.remoteHost()),
                    request.message(),
                    request.createdAt());
        }
    }

    /**
     * An invite that still admits a station, for the managers. Its code is shown once, when it is issued.
     *
     * @param id        the invite
     * @param createdAt when it was issued
     * @param expiresAt when it stops admitting
     */
    public record FederationGroupInvite(int id, Instant createdAt, Instant expiresAt) {
        static FederationGroupInvite of(GroupInvite invite) {
            return new FederationGroupInvite(invite.id(), invite.createdAt(), invite.expiresAt());
        }
    }

    /**
     * A station removed from the group, for the managers.
     *
     * @param stationUid  the station
     * @param stationName its name when it was removed
     * @param removedAt   when it was removed
     */
    public record FederationGroupBan(UUID stationUid, String stationName, Instant removedAt) {
        static FederationGroupBan of(GroupBan ban) {
            return new FederationGroupBan(ban.stationUid(), ban.stationName(), ban.createdAt());
        }
    }

    /**
     * The groups of a station and its requests to join.
     *
     * @param stationId the station
     * @return its groups and requests
     */
    public StationFederationGroups overview(int stationId) {
        var station = requireStation(stationId);
        var mine = groups.findOfStation(station.uid());
        var summaries =
                mine.stream().map(group -> summary(group, station.uid())).toList();
        var memberOf = mine.stream().map(FederationGroup::uid).collect(Collectors.toSet());
        List<FederationGroupWaiting> waiting = new ArrayList<>();
        for (var join : joins.findOfStation(stationId)) {
            if (memberOf.contains(join.groupUid())) continue;
            waiting.add(new FederationGroupWaiting(
                    join.groupUid(), null, WebOrigins.hostAndPort(join.hostBaseUrl()), join.createdAt()));
        }
        for (var request : admissions.findPendingOfStation(station.uid())) {
            groups.findById(request.groupId())
                    .ifPresent(group -> waiting.add(
                            new FederationGroupWaiting(group.uid(), group.name(), null, request.createdAt())));
        }
        return new StationFederationGroups(summaries, waiting);
    }

    /**
     * The groups of a station by name, for the filters of the partner views.
     *
     * @param stationId the station
     * @return its groups
     */
    public List<FederationGroupRef> refs(int stationId) {
        return groups.findOfStation(requireStation(stationId).uid()).stream()
                .map(group -> new FederationGroupRef(group.uid(), group.name()))
                .toList();
    }

    /**
     * The groups that hold each of a station's pairs.
     *
     * @param partnerIds the pairs
     * @return the groups holding each pair; a pair no group holds is left out
     */
    public Map<Integer, List<FederationGroupRef>> holding(Collection<Integer> partnerIds) {
        Map<Integer, List<FederationGroupRef>> holding = new HashMap<>();
        groups.findHolding(partnerIds)
                .forEach((partnerId, held) -> holding.put(
                        partnerId,
                        held.stream()
                                .map(group -> new FederationGroupRef(group.uid(), group.name()))
                                .toList()));
        return holding;
    }

    /**
     * Creates a group hosted by the station, which manages it.
     *
     * @param stationId the founding station
     * @param settings  what it chose
     * @return the new group's page
     */
    public FederationGroupDetail create(int stationId, FederationGroupSettings settings) {
        var roster = service.create(stationId, settings.settled());
        return detail(stationId, roster.group().uid());
    }

    /**
     * Asks to join a group, or joins it at once, with a group or invite code.
     *
     * @param stationId the station
     * @param code      what it entered
     * @param message   what it writes to the managers
     * @return what came of it
     */
    public FederationGroupJoinOutcome join(int stationId, String code, String message) {
        var parts = GroupCodes.parse(code).orElseThrow(FederationRefusal.GROUP_CODE_NOT_A_GROUP_CODE::raise);
        if (!parts.host().equalsIgnoreCase(instanceHost)) {
            var requestId = remote.join(stationId, parts, FederationGroupService.settleMessage(message));
            return new FederationGroupJoinOutcome(parts.groupUid(), requestId.isEmpty(), requestId.orElse(null));
        }
        UUID groupUid = groups.findByUid(parts.groupUid())
                .filter(FederationGroup::hostedHere)
                .map(FederationGroup::uid)
                .orElseThrow(FederationRefusal.GROUP_NOT_HERE::raise);
        var applicant = service.applicantHere(stationId, groupUid, message);
        String token = parts.token();
        if (token != null) {
            service.joinByInvite(groupUid, token, applicant);
            return new FederationGroupJoinOutcome(groupUid, true, null);
        }
        return new FederationGroupJoinOutcome(
                groupUid, false, service.request(groupUid, applicant).id());
    }

    /**
     * The groups the discovery page lists, as the station sees them.
     *
     * @param stationId the station
     * @return the groups
     */
    public List<GroupDiscoveryService.DiscoveredGroup> discover(int stationId) {
        return discovery.list(stationId, true);
    }

    /**
     * Asks to join a group the discovery page lists.
     *
     * @param stationId the station
     * @param groupUid  the group
     * @param instance  the fingerprint of the instance whose entry the station chose, or {@code null} for a group
     *                  hosted here
     * @param message   what it writes to the managers
     * @return what came of it
     */
    public FederationGroupJoinOutcome askFromDiscovery(
            int stationId, UUID groupUid, @Nullable String instance, String message) {
        var requestId =
                discovery.askToJoin(stationId, groupUid, instance, FederationGroupService.settleMessage(message));
        return new FederationGroupJoinOutcome(groupUid, false, requestId.orElse(null));
    }

    /**
     * A group's page, for a member station.
     *
     * @param stationId the reading station
     * @param groupUid  the group
     * @return the page
     */
    public FederationGroupDetail detail(int stationId, UUID groupUid) {
        var station = requireStation(stationId);
        var group = requireGroup(groupUid);
        var members = memberships.findMembers(group.id());
        var me = members.stream()
                .filter(member -> member.stationUid().equals(station.uid()))
                .findFirst()
                .orElseThrow(FederationRefusal.GROUP_NOT_HERE::raise);
        var exclusions = memberships.findExclusions(group.id());
        Map<UUID, FederationPartner> pairs = new HashMap<>();
        partners.findPartners(stationId).forEach(pair -> pairs.putIfAbsent(pair.partnerStationId(), pair));
        Map<String, Boolean> refused = new HashMap<>();
        var views = members.stream()
                .sorted((one, other) -> one.role() != other.role()
                        ? one.role() == GroupRole.MANAGER ? -1 : 1
                        : one.stationName().compareToIgnoreCase(other.stationName()))
                .map(member -> view(group, me, member, pairs.get(member.stationUid()), exclusions, refused))
                .toList();
        return new FederationGroupDetail(summary(group, me, members), views, group.hostedHere());
    }

    /**
     * Leaves a group.
     *
     * @param stationId the leaving station
     * @param groupUid  the group
     */
    public void leave(int stationId, UUID groupUid) {
        var station = requireStation(stationId);
        var group = requireMemberOf(station, groupUid);
        if (group.hostedHere()) {
            service.leave(groupUid, station.uid());
        } else {
            remote.leave(stationId, group);
        }
    }

    /**
     * Marks or unmarks another member as not to be paired with.
     *
     * @param stationId the marking station
     * @param groupUid  the group
     * @param otherUid  the other member
     * @param notPaired whether the two are not to be paired
     */
    public void setNotPaired(int stationId, UUID groupUid, UUID otherUid, boolean notPaired) {
        var station = requireStation(stationId);
        var group = requireMemberOf(station, groupUid);
        if (group.hostedHere()) {
            service.setExcluded(groupUid, station.uid(), otherUid, notPaired);
        } else {
            remote.exclude(stationId, group, otherUid, notPaired);
        }
    }

    /**
     * The requests waiting at a group, for a managing station.
     *
     * @param stationId the managing station
     * @param groupUid  the group
     * @return the requests, oldest first
     */
    public List<FederationGroupRequestView> requests(int stationId, UUID groupUid) {
        return managed(
                        stationId,
                        groupUid,
                        manager -> service.waitingRequests(groupUid, manager),
                        ManageCommand.Operation.LIST_REQUESTS,
                        GroupJoinRequest[].class)
                .stream()
                .map(request -> FederationGroupRequestView.of(seenHere(groupUid, request)))
                .toList();
    }

    /**
     * Lets a waiting station in.
     *
     * @param stationId the managing station
     * @param groupUid  the group
     * @param requestId the request
     */
    public void accept(int stationId, UUID groupUid, int requestId) {
        act(
                stationId,
                groupUid,
                manager -> service.accept(groupUid, manager, requestId),
                withRequest(ManageCommand.Operation.ACCEPT, requestId));
    }

    /**
     * Turns a waiting station away.
     *
     * @param stationId the managing station
     * @param groupUid  the group
     * @param requestId the request
     */
    public void decline(int stationId, UUID groupUid, int requestId) {
        act(
                stationId,
                groupUid,
                manager -> service.decline(groupUid, manager, requestId),
                withRequest(ManageCommand.Operation.DECLINE, requestId));
    }

    /**
     * The invites of a group that still admit a station, for a managing station.
     *
     * @param stationId the managing station
     * @param groupUid  the group
     * @return the open invites
     */
    public List<FederationGroupInvite> invites(int stationId, UUID groupUid) {
        return managed(
                        stationId,
                        groupUid,
                        manager -> service.openInvites(groupUid, manager),
                        ManageCommand.Operation.LIST_INVITES,
                        GroupInvite[].class)
                .stream()
                .map(FederationGroupInvite::of)
                .toList();
    }

    /**
     * Issues an invite code.
     *
     * @param stationId the managing station
     * @param groupUid  the group
     * @return the code, shown once
     */
    public String issueInvite(int stationId, UUID groupUid) {
        var station = requireStation(stationId);
        var group = requireMemberOf(station, groupUid);
        if (group.hostedHere()) return service.issueInvite(groupUid, station.uid());
        return codeOf(remote.manage(stationId, group, ManageCommand.of(ManageCommand.Operation.ISSUE_INVITE)));
    }

    private static String codeOf(@Nullable String data) {
        if (data == null || data.isBlank()) throw FederationRefusal.GROUP_HOST_UNREACHABLE.raise();
        String issued;
        try {
            issued = Json.MAPPER.readTree(data).path("code").asString();
        } catch (RuntimeException e) {
            throw FederationRefusal.GROUP_HOST_UNREACHABLE.raise();
        }
        if (issued == null || issued.isBlank()) throw FederationRefusal.GROUP_HOST_UNREACHABLE.raise();
        return issued;
    }

    /**
     * Withdraws an invite.
     *
     * @param stationId the managing station
     * @param groupUid  the group
     * @param inviteId  the invite
     */
    public void withdrawInvite(int stationId, UUID groupUid, int inviteId) {
        act(
                stationId,
                groupUid,
                manager -> service.withdrawInvite(groupUid, manager, inviteId),
                new ManageCommand(
                        ManageCommand.Operation.WITHDRAW_INVITE,
                        null,
                        null,
                        null,
                        inviteId,
                        null,
                        null,
                        null,
                        null,
                        null));
    }

    /**
     * The stations removed from a group, for a managing station.
     *
     * @param stationId the managing station
     * @param groupUid  the group
     * @return the bans
     */
    public List<FederationGroupBan> bans(int stationId, UUID groupUid) {
        return managed(
                        stationId,
                        groupUid,
                        manager -> service.bans(groupUid, manager),
                        ManageCommand.Operation.LIST_BANS,
                        GroupBan[].class)
                .stream()
                .map(FederationGroupBan::of)
                .toList();
    }

    /**
     * Lets a removed station back.
     *
     * @param stationId the managing station
     * @param groupUid  the group
     * @param bannedUid the removed station
     */
    public void liftBan(int stationId, UUID groupUid, UUID bannedUid) {
        act(
                stationId,
                groupUid,
                manager -> service.liftBan(groupUid, manager, bannedUid),
                withStation(ManageCommand.Operation.LIFT_BAN, bannedUid, null));
    }

    /**
     * Removes a member, which bans it.
     *
     * @param stationId the managing station
     * @param groupUid  the group
     * @param memberUid the member
     */
    public void remove(int stationId, UUID groupUid, UUID memberUid) {
        act(
                stationId,
                groupUid,
                manager -> service.remove(groupUid, manager, memberUid),
                withStation(ManageCommand.Operation.REMOVE, memberUid, null));
    }

    /**
     * Gives a member another role.
     *
     * @param stationId the managing station
     * @param groupUid  the group
     * @param memberUid the member
     * @param role      its new role
     */
    public void setRole(int stationId, UUID groupUid, UUID memberUid, GroupRole role) {
        act(
                stationId,
                groupUid,
                manager -> service.setRole(groupUid, manager, memberUid, role),
                withStation(ManageCommand.Operation.SET_ROLE, memberUid, role));
    }

    /**
     * Changes a group's settings.
     *
     * @param stationId the managing station
     * @param groupUid  the group
     * @param input     the new settings, as the station sent them
     */
    public void updateSettings(int stationId, UUID groupUid, FederationGroupSettings input) {
        var settings = input.settled();
        act(
                stationId,
                groupUid,
                manager -> service.updateSettings(groupUid, manager, settings),
                new ManageCommand(
                        ManageCommand.Operation.SETTINGS,
                        null,
                        null,
                        null,
                        null,
                        settings.name(),
                        settings.description(),
                        settings.joinPolicy(),
                        settings.discoveryVisibility(),
                        settings.intendedCapabilities()));
    }

    /**
     * Hands the host role to another managing station.
     *
     * @param stationId  the managing station
     * @param groupUid   the group
     * @param newHostUid the managing station that hosts the group from now on
     * @return whether the new host took the group at once, or the handover waits until the new host answers
     */
    public GroupHandovers.HandOver handOver(int stationId, UUID groupUid, UUID newHostUid) {
        var station = requireStation(stationId);
        var group = requireMemberOf(station, groupUid);
        if (group.hostedHere()) return handovers.handOver(groupUid, station.uid(), newHostUid);
        remote.manage(stationId, group, withStation(ManageCommand.Operation.HAND_OVER, newHostUid, null));
        return groups.findByUid(groupUid)
                        .filter(now -> now.hostStationUid().equals(newHostUid))
                        .isPresent()
                ? GroupHandovers.HandOver.DONE
                : GroupHandovers.HandOver.PENDING;
    }

    /**
     * Dissolves a group.
     *
     * @param stationId the managing station
     * @param groupUid  the group
     */
    public void dissolve(int stationId, UUID groupUid) {
        act(
                stationId,
                groupUid,
                manager -> service.dissolve(groupUid, manager),
                ManageCommand.of(ManageCommand.Operation.DISSOLVE));
    }

    /**
     * Sets the logo of a group this instance hosts. Only a managing station sets it, and only here: a group
     * hosted elsewhere gets its logo where it lives.
     *
     * @param stationId the managing station
     * @param groupUid  the group
     * @param data      the uploaded picture
     * @throws IOException when the picture cannot be encoded; nothing stored has changed
     */
    public void storeLogo(int stationId, UUID groupUid, byte[] data) throws IOException {
        logos.store(requireManagedHere(stationId, groupUid), data);
    }

    /**
     * Removes the logo of a group this instance hosts.
     *
     * @param stationId the managing station
     * @param groupUid  the group
     */
    public void removeLogo(int stationId, UUID groupUid) {
        logos.remove(requireManagedHere(stationId, groupUid));
    }

    private FederationGroup requireManagedHere(int stationId, UUID groupUid) {
        var station = requireStation(stationId);
        var group = requireMemberOf(station, groupUid);
        if (!group.hostedHere()) throw FederationRefusal.GROUP_LOGO_ONLY_ON_HOST.raise();
        service.hostedMember(groupUid, station.uid())
                .filter(GroupMember::manager)
                .orElseThrow(FederationRefusal.GROUP_MANAGERS_ONLY::raise);
        return group;
    }

    /** What a managing station does to a group hosted here, as the station it is. */
    @FunctionalInterface
    private interface HereAction {
        void run(UUID managerUid);
    }

    /** What a managing station reads of a group hosted here, as the station it is. */
    @FunctionalInterface
    private interface HereRead<T> {
        List<T> read(UUID managerUid);
    }

    private void act(int stationId, UUID groupUid, HereAction here, ManageCommand elsewhere) {
        var station = requireStation(stationId);
        var group = requireMemberOf(station, groupUid);
        if (group.hostedHere()) {
            here.run(station.uid());
        } else {
            remote.manage(stationId, group, elsewhere);
        }
    }

    private <T> List<T> managed(
            int stationId, UUID groupUid, HereRead<T> here, ManageCommand.Operation operation, Class<T[]> type) {
        var station = requireStation(stationId);
        var group = requireMemberOf(station, groupUid);
        if (group.hostedHere()) return here.read(station.uid());
        return listOf(remote.manage(stationId, group, ManageCommand.of(operation)), type);
    }

    /**
     * A request as the host of a group hosted elsewhere sent it, with the asking station placed as this instance
     * sees it: a station living at the host is at the host's address, one living here is here.
     */
    private GroupJoinRequest seenHere(UUID groupUid, GroupJoinRequest request) {
        String hostRemoteHost =
                groups.findByUid(groupUid).map(FederationGroup::hostRemoteHost).orElse(null);
        if (hostRemoteHost == null) return request;
        String remoteHost = request.remoteHost();
        if (remoteHost == null) return request.withRemoteHost(hostRemoteHost);
        if (WebOrigins.sameOrigin(remoteHost, localBaseUrl)) return request.withRemoteHost(null);
        return request.withRemoteHost(WebOrigins.stripTrailingSlash(remoteHost));
    }

    private static <T> List<T> listOf(@Nullable String data, Class<T[]> type) {
        if (data == null || data.isBlank()) return List.of();
        try {
            return Arrays.asList(Json.LENIENT.readValue(data, type));
        } catch (RuntimeException e) {
            throw FederationRefusal.GROUP_HOST_UNREACHABLE.raise();
        }
    }

    private static ManageCommand withRequest(ManageCommand.Operation operation, int requestId) {
        return new ManageCommand(operation, requestId, null, null, null, null, null, null, null, null);
    }

    private static ManageCommand withStation(
            ManageCommand.Operation operation, UUID stationUid, @Nullable GroupRole role) {
        return new ManageCommand(operation, null, stationUid, role, null, null, null, null, null, null);
    }

    private FederationGroupMember view(
            FederationGroup group,
            GroupMember me,
            GroupMember member,
            @Nullable FederationPartner pair,
            List<GroupExclusion> exclusions,
            Map<String, Boolean> refused) {
        boolean self = member.stationUid().equals(me.stationUid());
        boolean marked = exclusions.stream()
                .anyMatch(mark -> mark.stationUid().equals(me.stationUid())
                        && mark.excludedStationUid().equals(member.stationUid()));
        FederationGroupPairState state = self ? null : stateOf(pair);
        FederationGroupNotPairedReason reason =
                state == FederationGroupPairState.NOT_PAIRED ? reasonOf(me, member, exclusions, refused) : null;
        return new FederationGroupMember(
                member.stationUid(),
                member.stationName(),
                hostOf(member.remoteHost()),
                member.role(),
                member.joinedAt(),
                self,
                state,
                reason,
                marked,
                member.stationUid().equals(group.hostStationUid()));
    }

    private static FederationGroupPairState stateOf(@Nullable FederationPartner pair) {
        if (pair == null) return FederationGroupPairState.NOT_PAIRED;
        return switch (pair.status()) {
            case ACTIVE -> FederationGroupPairState.PAIRED;
            case SUSPENDED -> FederationGroupPairState.PAUSED;
            case PENDING -> FederationGroupPairState.WAITING;
        };
    }

    private FederationGroupNotPairedReason reasonOf(
            GroupMember me, GroupMember member, List<GroupExclusion> exclusions, Map<String, Boolean> refused) {
        if (exclusions.stream().anyMatch(mark -> mark.separates(me.stationUid(), member.stationUid()))) {
            return FederationGroupNotPairedReason.EXCLUDED;
        }
        String remoteHost = member.remoteHost();
        if (remoteHost != null && refused.computeIfAbsent(remoteHost, peers::refusesAddress)) {
            return FederationGroupNotPairedReason.BLOCKED_INSTANCE;
        }
        return FederationGroupNotPairedReason.NOT_YET;
    }

    private FederationGroupSummary summary(FederationGroup group, UUID stationUid) {
        var members = memberships.findMembers(group.id());
        var me = members.stream()
                .filter(member -> member.stationUid().equals(stationUid))
                .findFirst()
                .orElseThrow(FederationRefusal.GROUP_NOT_HERE::raise);
        return summary(group, me, members);
    }

    private FederationGroupSummary summary(FederationGroup group, GroupMember me, List<GroupMember> members) {
        String hostName = members.stream()
                .filter(member -> member.stationUid().equals(group.hostStationUid()))
                .map(GroupMember::stationName)
                .findFirst()
                .orElse("");
        return new FederationGroupSummary(
                group.uid(),
                group.name(),
                group.description(),
                logoOf(group).orElse(null),
                me.role(),
                hostName,
                hostOf(group.hostRemoteHost()),
                members.size(),
                group.joinPolicy(),
                group.discoveryVisibility(),
                group.intendedCapabilities(),
                GroupCodes.groupCode(group.uid(), hostInstanceOf(group)),
                me.stationUid().equals(group.hostStationUid()),
                pendingHandover(group, members).orElse(null));
    }

    /**
     * The handover of a group hosted here that waits for its new host, with the new host's name as the roster it
     * sends names it.
     */
    private Optional<FederationGroupHandover> pendingHandover(FederationGroup group, List<GroupMember> members) {
        if (!group.hostedHere()) return Optional.empty();
        return handoverRecords
                .find(group.uid())
                .filter(GroupHandoverRepository.Handover::pending)
                .map(pending -> new FederationGroupHandover(newHostName(pending, members), pending.handedOverAt()));
    }

    private static String newHostName(GroupHandoverRepository.Handover pending, List<GroupMember> members) {
        UUID newHost;
        try {
            newHost = Json.LENIENT
                    .readValue(pending.rosterPayload(), RosterDocument.class)
                    .hostStationUid();
        } catch (RuntimeException unreadable) {
            return WebOrigins.hostAndPort(pending.newHostBaseUrl());
        }
        return members.stream()
                .filter(member -> member.stationUid().equals(newHost))
                .map(GroupMember::stationName)
                .findFirst()
                .orElse(WebOrigins.hostAndPort(pending.newHostBaseUrl()));
    }

    private String hostInstanceOf(FederationGroup group) {
        String remoteHost = group.hostRemoteHost();
        return remoteHost == null ? instanceHost : WebOrigins.hostAndPort(remoteHost);
    }

    /**
     * Where the station's page shows a group's logo: served here to members for a group hosted here, whoever
     * discovery shows it to; for a group hosted elsewhere, the copy this instance keeps from the group's card.
     */
    private Optional<String> logoOf(FederationGroup group) {
        String remoteHost = group.hostRemoteHost();
        if (remoteHost != null) return discovery.logoOf(group.uid(), remoteHost);
        if (group.logoKey() == null) return Optional.empty();
        return stations.findByUid(group.hostStationUid())
                .filter(host -> logos.exists(group, host.id()))
                .map(host -> GroupLogoService.memberAddress(group.uid()));
    }

    /**
     * The logo of a group hosted here, for a member station, whoever discovery shows the group to.
     *
     * @param stationId the reading station
     * @param groupUid  the group
     * @param size      the size asked for; {@code 0} for the full logo
     * @return the logo
     */
    public MediaContent logo(int stationId, UUID groupUid, int size) {
        var group = requireMemberOf(requireStation(stationId), groupUid);
        return logos.readHosted(group, size).orElseThrow(FederationRefusal.GROUP_LOGO_NOT_HERE::raise);
    }

    private FederationGroup requireMemberOf(Station station, UUID groupUid) {
        var group = requireGroup(groupUid);
        memberships.findMember(group.id(), station.uid()).orElseThrow(FederationRefusal.GROUP_NOT_HERE::raise);
        return group;
    }

    private FederationGroup requireGroup(UUID groupUid) {
        return groups.findByUid(groupUid).orElseThrow(FederationRefusal.GROUP_NOT_HERE::raise);
    }

    private Station requireStation(int stationId) {
        return stations.findById(stationId).orElseThrow(FederationRefusal.FEDERATION_STATION_NOT_HERE::raise);
    }

    private static @Nullable String hostOf(@Nullable String remoteHost) {
        return remoteHost == null ? null : WebOrigins.hostAndPort(remoteHost);
    }
}
