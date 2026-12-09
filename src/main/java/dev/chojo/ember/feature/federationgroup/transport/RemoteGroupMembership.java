/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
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
import dev.chojo.ember.feature.federationgroup.service.GroupSignatures;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Json;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * What a station of this instance does in a federation group hosted by another instance: it asks to join,
 * joins with an invite, leaves, fetches the roster, manages and marks members as not to be paired, each as a
 * signed call to the host. Every roster the host answers with is taken into this instance's copy.
 */
@Singleton
public class RemoteGroupMembership {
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
        service.requireMayJoinAnother(stationId);
        Station station = requireStation(stationId);
        String hostBaseUrl = remoteScheme + code.host();
        if (!urls.isAllowed(hostBaseUrl)) throw FederationRefusal.GROUP_HOST_UNREACHABLE.raise();
        var membership = signatures.signMembership(stationId, station.uid(), code.groupUid());
        var payload = new JoinPayload(
                seal.localBaseUrl(),
                station.name(),
                membership.publicKey(),
                FederationContractVersions.current(),
                message.strip(),
                membership.signature(),
                code.token());
        GroupAction action = code.token() == null ? GroupAction.REQUEST : GroupAction.JOIN;
        joins.open(stationId, code.groupUid(), hostBaseUrl);
        GroupAnswer answer;
        try {
            answer = client.call(
                    hostBaseUrl,
                    signer.sign(
                            stationId,
                            station.uid(),
                            code.groupUid(),
                            action,
                            Json.MAPPER.writeValueAsString(payload)));
        } catch (RefusalResponse refused) {
            if (refused.refusal() != FederationRefusal.GROUP_HOST_UNREACHABLE) joins.close(stationId, code.groupUid());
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
     * Leaves a group hosted elsewhere.
     *
     * @param stationId the leaving station
     * @param group     this instance's copy of the group
     */
    public void leave(int stationId, FederationGroup group) {
        take(call(stationId, group, GroupAction.LEAVE, ""));
    }

    /**
     * Fetches the roster of a group hosted elsewhere, signed by one of this instance's member stations. A
     * station the host no longer counts is taken out of the copy and the next one asks; the copy goes when none
     * is left or the group is gone.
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
                var roster = call(member.id(), group, GroupAction.PULL, "").roster();
                return roster == null ? GroupRosterInbox.RosterIntake.UNCHANGED : inbox.receive(roster);
            } catch (RefusalResponse refused) {
                if (refused.refusal() == FederationRefusal.GROUP_NOT_HERE) break;
                if (refused.refusal() != FederationRefusal.GROUP_NOT_A_MEMBER) throw refused;
                memberships.removeMember(group.id(), member.uid());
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
        var answer = call(stationId, group, GroupAction.MANAGE, Json.MAPPER.writeValueAsString(command));
        take(answer);
        return answer.data();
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
        take(call(
                stationId,
                group,
                GroupAction.EXCLUDE,
                Json.MAPPER.writeValueAsString(new ExcludePayload(otherUid, notPaired))));
    }

    private GroupAnswer call(int stationId, FederationGroup group, GroupAction action, String payload) {
        String host = group.hostRemoteHost();
        if (host == null) throw new IllegalStateException("Group " + group.uid() + " is hosted here");
        Station station = requireStation(stationId);
        return client.call(host, signer.sign(stationId, station.uid(), group.uid(), action, payload));
    }

    private void take(GroupAnswer answer) {
        var roster = answer.roster();
        if (roster != null) inbox.receive(roster);
    }

    private Station requireStation(int stationId) {
        return stations.findById(stationId).orElseThrow(FederationRefusal.FEDERATION_STATION_NOT_HERE::raise);
    }
}
