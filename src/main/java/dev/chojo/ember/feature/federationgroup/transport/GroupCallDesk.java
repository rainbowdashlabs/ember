/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.auth.signing.DatabaseReplayStore;
import dev.chojo.ember.auth.signing.SignedRequests;
import dev.chojo.ember.feature.federation.service.PairRequestPeers;
import dev.chojo.ember.feature.federation.service.PairRequestRateLimiter;
import dev.chojo.ember.feature.federation.service.RemoteUrlValidator;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.service.FederationGroupService;
import dev.chojo.ember.feature.federationgroup.service.Roster;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.WebOrigins;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

/**
 * Takes the calls stations of other instances make to the groups this instance hosts, checks who signed them,
 * and runs them on the group.
 *
 * <p>A station asking to join is a stranger: its call must be signed by its instance, which this instance
 * knows from discovery and does not block, and its own key comes with the call. A member's call is checked
 * against the key the host keeps for it, and every member's call also counts as hearing from its instance.
 * Every answer to a member carries the roster as it stands afterwards.
 */
@Singleton
public class GroupCallDesk {
    /** How far the moment a call was signed may lie from now, either way. */
    static final Duration MAX_DRIFT = Duration.ofMinutes(5);

    static final int MAX_PAYLOAD_LENGTH = 16 * 1024;
    static final int MAX_KEY_LENGTH = 2048;
    static final int MAX_TOKEN_LENGTH = 128;
    static final int MAX_NAME_LENGTH = 200;
    static final int MAX_URL_LENGTH = 500;

    private final FederationGroupService service;
    private final FederationGroupRepository groups;
    private final GroupMembershipRepository memberships;
    private final GroupCallSigner signer;
    private final RosterSeal seal;
    private final DatabaseReplayStore replays;
    private final PairRequestPeers peers;
    private final PairRequestRateLimiter limiter;
    private final RemoteUrlValidator urls;
    private final GroupHandovers handovers;

    @Inject
    public GroupCallDesk(
            FederationGroupService service,
            FederationGroupRepository groups,
            GroupMembershipRepository memberships,
            GroupCallSigner signer,
            RosterSeal seal,
            DatabaseReplayStore replays,
            PairRequestPeers peers,
            PairRequestRateLimiter limiter,
            RemoteUrlValidator urls,
            GroupHandovers handovers) {
        this.service = service;
        this.groups = groups;
        this.memberships = memberships;
        this.signer = signer;
        this.seal = seal;
        this.replays = replays;
        this.peers = peers;
        this.limiter = limiter;
        this.urls = urls;
        this.handovers = handovers;
    }

    /**
     * Runs a call.
     *
     * @param call the signed call
     * @return the answer
     */
    public GroupAnswer handle(GroupCall call) {
        requireComplete(call);
        if (!SignedRequests.withinDrift(call.issuedAt(), Instant.now(), MAX_DRIFT)) {
            throw FederationRefusal.GROUP_CALL_OUT_OF_TIME.raise();
        }
        if (!replays.firstSighting(
                "federation-group-call",
                call.nonce(),
                call.issuedAt().plus(MAX_DRIFT).plus(MAX_DRIFT))) {
            throw FederationRefusal.GROUP_CALL_OUT_OF_TIME.raise();
        }
        if (groups.findByUid(call.groupUid())
                .filter(FederationGroup::hostedHere)
                .isEmpty()) {
            var movedTo = handovers.movedTo(call.groupUid());
            if (movedTo.isPresent()) return movedAway(call, movedTo.get());
        }
        if (GroupCallSigner.joining(call.action())) return join(call);
        var member = requireSignedMember(call);
        groups.findByUid(call.groupUid()).ifPresent(group -> memberships.markSeen(group.id(), member.remoteHost()));
        return switch (call.action()) {
            case PULL ->
                new GroupAnswer(
                        seal.seal(service.roster(call.groupUid()), false),
                        null,
                        handovers.redirect(call.groupUid()).orElse(null));
            case LEAVE -> {
                var after = service.leave(call.groupUid(), call.stationUid());
                yield new GroupAnswer(seal.seal(after, after.members().isEmpty()), null);
            }
            case EXCLUDE -> {
                var exclude = read(call.payload(), ExcludePayload.class);
                yield answer(
                        service.setExcluded(
                                call.groupUid(), call.stationUid(), exclude.otherStationUid(), exclude.notPaired()),
                        null);
            }
            case MANAGE -> manage(call, read(call.payload(), ManageCommand.class));
            case ANNOUNCE -> {
                var announce = read(call.payload(), AnnouncePayload.class);
                String moved = announce.baseUrl();
                if (moved == null
                        || moved.isBlank()
                        || moved.length() > MAX_URL_LENGTH
                        || !urls.isAllowed(moved)
                        || WebOrigins.sameOrigin(moved, seal.localBaseUrl())) {
                    throw FederationRefusal.GROUP_CALL_INCOMPLETE.raise();
                }
                yield answer(
                        service.relocate(call.groupUid(), call.stationUid(), WebOrigins.stripTrailingSlash(moved)),
                        null);
            }
            case REQUEST, JOIN -> throw new IllegalStateException("Handled above");
        };
    }

    private GroupAnswer join(GroupCall call) {
        var payload = read(call.payload(), JoinPayload.class);
        if (anyBlank(payload.baseUrl(), payload.stationName(), payload.publicKey(), payload.membershipSignature())
                || payload.contract() == null
                || longer(MAX_NAME_LENGTH, payload.stationName())
                || longer(MAX_URL_LENGTH, payload.baseUrl())
                || longer(MAX_KEY_LENGTH, payload.publicKey(), payload.membershipSignature())
                || longer(MAX_TOKEN_LENGTH, payload.token())) {
            throw FederationRefusal.GROUP_CALL_INCOMPLETE.raise();
        }
        String instanceKey = call.instanceKey();
        if (instanceKey == null || !signer.instanceHolds(call)) {
            throw FederationRefusal.GROUP_INSTANCE_NOT_KNOWN.raise();
        }
        var peer = peers.atAddress(WebOrigins.hostAndPort(payload.baseUrl()))
                .filter(found -> found.publicKey().equals(instanceKey))
                .orElseThrow(FederationRefusal.GROUP_INSTANCE_NOT_KNOWN::raise);
        if (!(peers.standingOf(instanceKey) instanceof PairRequestPeers.Standing.Known)
                || !urls.isAllowed(peer.baseUrl())) {
            throw FederationRefusal.GROUP_INSTANCE_NOT_KNOWN.raise();
        }
        if (!signer.stationHolds(call, payload.publicKey())) {
            throw FederationRefusal.GROUP_CALL_SIGNATURE_NOT_GOOD.raise();
        }
        if (limiter.tryInstance(instanceKey).isPresent()) throw FederationRefusal.GROUP_CALLS_TOO_MANY.raise();
        var applicant = new FederationGroupService.Applicant(
                call.stationUid(),
                WebOrigins.stripTrailingSlash(peer.baseUrl()),
                payload.stationName().strip(),
                payload.publicKey(),
                instanceKey,
                payload.contract(),
                payload.message() == null ? "" : FederationGroupService.settleMessage(payload.message()),
                payload.membershipSignature());
        if (call.action() == GroupAction.JOIN) {
            String token = payload.token();
            if (token == null || token.isBlank()) throw FederationRefusal.GROUP_INVITE_NOT_VALID.raise();
            return answer(service.joinByInvite(call.groupUid(), token, applicant), null);
        }
        var request = service.request(call.groupUid(), applicant);
        return new GroupAnswer(null, Json.MAPPER.writeValueAsString(Map.of("requestId", request.id())));
    }

    private GroupAnswer manage(GroupCall call, ManageCommand command) {
        var group = call.groupUid();
        var manager = call.stationUid();
        return switch (command.operation()) {
            case LIST_REQUESTS -> current(group, service.waitingRequests(group, manager));
            case ACCEPT -> answer(service.accept(group, manager, requireId(command.requestId())), null);
            case DECLINE -> {
                service.decline(group, manager, requireId(command.requestId()));
                yield current(group, null);
            }
            case ISSUE_INVITE -> current(group, Map.of("code", service.issueInvite(group, manager)));
            case LIST_INVITES -> current(group, service.openInvites(group, manager));
            case WITHDRAW_INVITE -> {
                service.withdrawInvite(group, manager, requireId(command.inviteId()));
                yield current(group, null);
            }
            case REMOVE -> answer(service.remove(group, manager, requireStation(command)), null);
            case LIST_BANS -> current(group, service.bans(group, manager));
            case LIFT_BAN -> {
                service.liftBan(group, manager, requireStation(command));
                yield current(group, null);
            }
            case SET_ROLE -> {
                var role = command.role();
                if (role == null) throw FederationRefusal.GROUP_CALL_INCOMPLETE.raise();
                yield answer(service.setRole(group, manager, requireStation(command), role), null);
            }
            case SETTINGS -> answer(service.updateSettings(group, manager, settings(command)), null);
            case DISSOLVE -> new GroupAnswer(seal.seal(service.dissolve(group, manager), true), null);
            case HAND_OVER -> {
                handovers.handOver(group, manager, requireStation(command));
                yield new GroupAnswer(handovers.redirect(group).orElse(null), null);
            }
        };
    }

    /**
     * Answers a call about a group this instance handed to another host. A station asking to join learns where
     * the group went. A member fetching the roster gets the roster that names the new host, once its signature
     * fits the key that roster holds for it; any other member call is turned away with the new address. Anybody
     * else learns nothing about the group.
     */
    private GroupAnswer movedAway(GroupCall call, String newHostBaseUrl) {
        if (GroupCallSigner.joining(call.action())) throw FederationRefusal.GROUP_MOVED.raise(newHostBaseUrl);
        var handover = handovers.redirect(call.groupUid()).orElseThrow(FederationRefusal.GROUP_NOT_HERE::raise);
        boolean member = seal.open(handover)
                .flatMap(document -> document.members().stream()
                        .filter(found -> found.stationUid().equals(call.stationUid()))
                        .findFirst())
                .filter(found -> signer.stationHolds(call, found.stationPublicKey()))
                .isPresent();
        if (!member) throw FederationRefusal.GROUP_NOT_HERE.raise();
        if (call.action() == GroupAction.PULL) return new GroupAnswer(null, null, handover);
        throw FederationRefusal.GROUP_MOVED.raise(newHostBaseUrl);
    }

    private GroupMember requireSignedMember(GroupCall call) {
        var member = service.hostedMember(call.groupUid(), call.stationUid())
                .orElseThrow(FederationRefusal.GROUP_NOT_A_MEMBER::raise);
        if (!signer.stationHolds(call, member.stationPublicKey())) {
            throw FederationRefusal.GROUP_CALL_SIGNATURE_NOT_GOOD.raise();
        }
        return member;
    }

    private GroupAnswer current(UUID groupUid, @Nullable Object data) {
        return answer(service.roster(groupUid), data);
    }

    private GroupAnswer answer(Roster roster, @Nullable Object data) {
        return new GroupAnswer(seal.seal(roster, false), data == null ? null : Json.MAPPER.writeValueAsString(data));
    }

    private static FederationGroupRepository.Settings settings(ManageCommand command) {
        String name = command.name();
        String description = command.description();
        var joinPolicy = command.joinPolicy();
        var visibility = command.discoveryVisibility();
        var capabilities = command.intendedCapabilities();
        if (name == null || joinPolicy == null || visibility == null || capabilities == null) {
            throw FederationRefusal.GROUP_CALL_INCOMPLETE.raise();
        }
        return new FederationGroupRepository.Settings(
                name, description == null ? "" : description, joinPolicy, visibility, capabilities);
    }

    private static int requireId(@Nullable Integer id) {
        if (id == null) throw FederationRefusal.GROUP_CALL_INCOMPLETE.raise();
        return id;
    }

    private static UUID requireStation(ManageCommand command) {
        var station = command.stationUid();
        if (station == null) throw FederationRefusal.GROUP_CALL_INCOMPLETE.raise();
        return station;
    }

    private static <T> T read(String payload, Class<T> type) {
        try {
            var value = Json.MAPPER.readValue(payload, type);
            if (value == null) throw FederationRefusal.GROUP_CALL_INCOMPLETE.raise();
            return value;
        } catch (RuntimeException e) {
            if (e instanceof RefusalResponse refusal) throw refusal;
            throw FederationRefusal.GROUP_CALL_INCOMPLETE.raise();
        }
    }

    private static void requireComplete(GroupCall call) {
        if (call.groupUid() == null
                || call.stationUid() == null
                || call.action() == null
                || call.issuedAt() == null
                || call.payload() == null
                || anyBlank(call.nonce(), call.stationSignature())) {
            throw FederationRefusal.GROUP_CALL_INCOMPLETE.raise();
        }
        if (call.payload().length() > MAX_PAYLOAD_LENGTH
                || longer(MAX_TOKEN_LENGTH, call.nonce())
                || longer(MAX_KEY_LENGTH, call.instanceKey(), call.stationSignature(), call.instanceSignature())) {
            throw FederationRefusal.GROUP_CALL_INCOMPLETE.raise();
        }
    }

    private static boolean anyBlank(@Nullable String... values) {
        return Arrays.stream(values).anyMatch(value -> value == null || value.isBlank());
    }

    private static boolean longer(int max, @Nullable String... values) {
        return Arrays.stream(values).anyMatch(value -> value != null && value.length() > max);
    }
}
