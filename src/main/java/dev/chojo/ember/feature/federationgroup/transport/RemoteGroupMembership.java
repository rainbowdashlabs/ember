/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Federation;
import dev.chojo.ember.feature.federation.contract.FederationContractVersions;
import dev.chojo.ember.feature.federation.service.RemoteUrlValidator;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoin;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.repository.GroupJoinRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.service.FederationGroupService;
import dev.chojo.ember.feature.federationgroup.service.GroupCodes;
import dev.chojo.ember.feature.federationgroup.service.GroupNotices;
import dev.chojo.ember.feature.federationgroup.service.GroupSignatures;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.WebOrigins;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;
import java.util.UUID;

/**
 * What a station of this instance does in a federation group hosted by another instance: it asks to join,
 * joins with an invite, leaves, fetches the roster, manages and marks members as not to be paired, each as a
 * signed call to the host. Every roster the host answers with is taken into this instance's copy.
 */
@Singleton
public class RemoteGroupMembership {
    private static final Logger log = LoggerFactory.getLogger(RemoteGroupMembership.class);

    private final GroupHostClient client;
    private final GroupCallSigner signer;
    private final GroupRosterInbox inbox;
    private final GroupSignatures signatures;
    private final GroupMembershipRepository memberships;
    private final GroupJoinRepository joins;
    private final FederationGroupService service;
    private final StationRepository stations;
    private final RemoteUrlValidator urls;
    private final RosterSeal seal;
    private final GroupNotices notices;
    private final GroupActingStations acting;
    private final String remoteScheme;

    @Inject
    public RemoteGroupMembership(
            GroupHostClient client,
            GroupCallSigner signer,
            GroupRosterInbox inbox,
            GroupSignatures signatures,
            GroupMembershipRepository memberships,
            GroupJoinRepository joins,
            FederationGroupService service,
            StationRepository stations,
            RemoteUrlValidator urls,
            RosterSeal seal,
            GroupNotices notices,
            GroupActingStations acting,
            Federation federation) {
        this.client = client;
        this.signer = signer;
        this.inbox = inbox;
        this.signatures = signatures;
        this.memberships = memberships;
        this.joins = joins;
        this.service = service;
        this.stations = stations;
        this.urls = urls;
        this.seal = seal;
        this.notices = notices;
        this.acting = acting;
        this.remoteScheme = federation.allowPrivateHosts() ? "http://" : "https://";
    }

    /**
     * Asks to join a group hosted elsewhere, or joins it at once when the code carries an invite.
     *
     * @param stationId the station
     * @param code      the group or invite code it entered
     * @param message   what it writes to the managers
     * @return the request number when it asked, empty when it joined at once
     */
    public Optional<Integer> join(int stationId, GroupCodes.Parts code, String message) {
        return join(stationId, remoteScheme + code.host(), code.groupUid(), code.token(), message);
    }

    /**
     * Asks to join a group hosted elsewhere at the instance known by the given address, as discovery lists the
     * group.
     *
     * @param stationId   the station
     * @param hostBaseUrl where the instance hosting the group is reached
     * @param groupUid    the group
     * @param message     what it writes to the managers
     * @return the request number, when the host answered with one
     */
    public Optional<Integer> join(int stationId, String hostBaseUrl, UUID groupUid, String message) {
        return join(stationId, WebOrigins.stripTrailingSlash(hostBaseUrl), groupUid, null, message);
    }

    private Optional<Integer> join(
            int stationId, String hostBaseUrl, UUID groupUid, @Nullable String token, String message) {
        service.requireMayJoinAnother(stationId);
        var station = requireStation(stationId);
        return acting.during(
                groupUid, station.uid(), () -> joinAt(stationId, hostBaseUrl, groupUid, token, message, true));
    }

    /**
     * Sends the request to join to the host at an address. A host that handed the group to another instance
     * answers with the new address, which is asked once in its place, so a code a station holds keeps working
     * after the group moved.
     */
    private Optional<Integer> joinAt(
            int stationId,
            String hostBaseUrl,
            UUID groupUid,
            @Nullable String token,
            String message,
            boolean followMove) {
        Station station = requireStation(stationId);
        if (!urls.isAllowed(hostBaseUrl)) throw FederationRefusal.GROUP_HOST_UNREACHABLE.raise();
        var membership = signatures.signMembership(stationId, station.uid(), groupUid);
        var payload = new JoinPayload(
                seal.localBaseUrl(),
                station.name(),
                membership.publicKey(),
                FederationContractVersions.current(),
                message.strip(),
                membership.signature(),
                token);
        GroupAction action = token == null ? GroupAction.REQUEST : GroupAction.JOIN;
        joins.open(stationId, groupUid, hostBaseUrl);
        GroupAnswer answer;
        try {
            answer = client.call(
                    hostBaseUrl,
                    signer.sign(stationId, station.uid(), groupUid, action, Json.MAPPER.writeValueAsString(payload)));
        } catch (RefusalResponse refused) {
            if (refused.refusal() != FederationRefusal.GROUP_HOST_UNREACHABLE) joins.close(stationId, groupUid);
            var detail = refused.detail();
            if (followMove
                    && refused.refusal() == FederationRefusal.GROUP_MOVED
                    && detail instanceof RefusalDetail.TextDetail(String movedTo)
                    && !WebOrigins.sameOrigin(movedTo, hostBaseUrl)) {
                return joinAt(stationId, WebOrigins.stripTrailingSlash(movedTo), groupUid, token, message, false);
            }
            throw refused;
        }
        take(answer);
        if (action == GroupAction.JOIN) return Optional.empty();
        return Optional.ofNullable(answer.data())
                .map(data -> Json.MAPPER.readTree(data).path("requestId").asInt());
    }

    /**
     * Asks the host whether a station's open request to join got it in, and takes the roster when it did. A
     * request to a group that is gone, or that ran out, is closed.
     *
     * @param join the open request
     */
    public void followUp(GroupJoin join) {
        var station = stations.findById(join.stationId());
        if (station.isEmpty()) {
            return;
        }
        joins.markChecked(join.id());
        try {
            var answer = client.call(
                    join.hostBaseUrl(),
                    signer.sign(join.stationId(), station.get().uid(), join.groupUid(), GroupAction.PULL, ""));
            take(answer);
        } catch (RefusalResponse refused) {
            if (refused.refusal() == FederationRefusal.GROUP_NOT_HERE) {
                joins.close(join.stationId(), join.groupUid());
                return;
            }
            if (refused.refusal() != FederationRefusal.GROUP_NOT_A_MEMBER) throw refused;
        }
    }

    /**
     * Tells the host of a group a station of this instance is a member of that the station lives here now, after
     * it moved, and opens the way for the roster that names it here.
     *
     * @param stationId   the station that moved here
     * @param groupUid    the group
     * @param hostBaseUrl where the host is reached
     */
    public void announce(int stationId, UUID groupUid, String hostBaseUrl) {
        Station station = requireStation(stationId);
        joins.open(stationId, groupUid, hostBaseUrl);
        acting.during(groupUid, station.uid(), () -> {
            take(client.call(
                    hostBaseUrl,
                    signer.sign(
                            stationId,
                            station.uid(),
                            groupUid,
                            GroupAction.ANNOUNCE,
                            Json.MAPPER.writeValueAsString(new AnnouncePayload(seal.localBaseUrl())))));
            return null;
        });
    }

    /**
     * Leaves a group hosted elsewhere.
     *
     * @param stationId the leaving station
     * @param group     this instance's copy of the group
     */
    public void leave(int stationId, FederationGroup group) {
        own(stationId, group, GroupAction.LEAVE, "");
    }

    /**
     * Fetches the roster of a group hosted elsewhere, signed by one of this instance's member stations. A
     * station the host no longer counts is taken out of the copy, learns it was removed, and the next one asks;
     * the copy goes when none is left or the group is gone.
     *
     * @param group this instance's copy of the group
     * @return what taking it did
     */
    public GroupRosterInbox.RosterIntake pull(FederationGroup group) {
        var locals = memberships.findMembers(group.id()).stream()
                .filter(GroupMember::local)
                .map(found -> stations.findByUid(found.stationUid()))
                .flatMap(Optional::stream)
                .toList();
        for (Station member : locals) {
            try {
                var answer = call(member.id(), group, GroupAction.PULL, "");
                var handover = answer.handover();
                if (handover != null) {
                    try {
                        inbox.receive(handover);
                    } catch (RefusalResponse refused) {
                        log.debug("The handover roster of group {} was not taken", group.uid());
                    }
                }
                var roster = answer.roster();
                return roster == null ? GroupRosterInbox.RosterIntake.UNCHANGED : inbox.receive(roster);
            } catch (RefusalResponse refused) {
                if (refused.refusal() == FederationRefusal.GROUP_NOT_HERE) break;
                if (refused.refusal() != FederationRefusal.GROUP_NOT_A_MEMBER) throw refused;
                memberships.removeMember(group.id(), member.uid());
                notices.removed(member.uid(), group.name());
            }
        }
        inbox.forget(group);
        return GroupRosterInbox.RosterIntake.DROPPED;
    }

    /**
     * Acts as a managing station in a group hosted elsewhere.
     *
     * @param stationId the managing station
     * @param group     this instance's copy of the group
     * @param command   what it does
     * @return what the host answered besides the roster, as JSON, or {@code null}
     */
    public @Nullable String manage(int stationId, FederationGroup group, ManageCommand command) {
        return own(stationId, group, GroupAction.MANAGE, Json.MAPPER.writeValueAsString(command))
                .data();
    }

    /**
     * Marks or unmarks another member of a group hosted elsewhere as not to be paired with.
     *
     * @param stationId the marking station
     * @param group     this instance's copy of the group
     * @param otherUid  the member it names
     * @param notPaired whether the two are not to be paired
     */
    public void exclude(int stationId, FederationGroup group, UUID otherUid, boolean notPaired) {
        own(
                stationId,
                group,
                GroupAction.EXCLUDE,
                Json.MAPPER.writeValueAsString(new ExcludePayload(otherUid, notPaired)));
    }

    private GroupAnswer call(int stationId, FederationGroup group, GroupAction action, String payload) {
        String host = group.hostRemoteHost();
        if (host == null) throw new IllegalStateException("Group " + group.uid() + " is hosted here");
        Station station = requireStation(stationId);
        return client.call(host, signer.sign(stationId, station.uid(), group.uid(), action, payload));
    }

    /**
     * Makes a station's own call about a group and takes the rosters the host answers with, while the station
     * counts as acting, so it learns nothing of what it did itself.
     */
    private GroupAnswer own(int stationId, FederationGroup group, GroupAction action, String payload) {
        UUID stationUid = requireStation(stationId).uid();
        return acting.during(group.uid(), stationUid, () -> {
            var answer = call(stationId, group, action, payload);
            take(answer);
            return answer;
        });
    }

    private void take(GroupAnswer answer) {
        var handover = answer.handover();
        if (handover != null) {
            try {
                inbox.receive(handover);
            } catch (RefusalResponse refused) {
                log.debug("The handover roster of a group was not taken: {}", refused.getMessage());
            }
        }
        var roster = answer.roster();
        if (roster != null) inbox.receive(roster);
    }

    private Station requireStation(int stationId) {
        return stations.findById(stationId).orElseThrow(FederationRefusal.FEDERATION_STATION_NOT_HERE::raise);
    }
}
