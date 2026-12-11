/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.api;

import dev.chojo.ember.api.auth.ClusterPermission;
import dev.chojo.ember.api.auth.InstancePermission;
import dev.chojo.ember.api.auth.InstanceUserType;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.StationRefusal;
import dev.chojo.ember.auth.signing.MemoryReplayStore;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.account.entity.AccountSession;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.cluster.entity.Cluster;
import dev.chojo.ember.feature.cluster.entity.ClusterMember;
import dev.chojo.ember.feature.cluster.repository.ClusterRepository;
import dev.chojo.ember.feature.federation.contract.FederationContractCatalog;
import dev.chojo.ember.feature.federation.contract.FederationSurface;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationContractRefreshService;
import dev.chojo.ember.feature.federation.service.FederationSigningService;
import dev.chojo.ember.feature.federation.transport.FederationBodies;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.MemberPermissionResolver;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import io.javalin.http.Context;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Manages authentication and authorization by resolving session tokens into user sessions
 * and computing effective permission sets for members.
 */
@Singleton
public class AccessManager {
    private static final Logger log = LoggerFactory.getLogger(AccessManager.class);

    /**
     * How long a federation nonce is remembered: twice the timestamp drift the signature check
     * accepts, so no request that could still pass it is forgotten.
     */
    private static final Duration NONCE_WINDOW = Duration.ofMinutes(10);

    private final AccountRepository accountRepository;
    private final StationMemberRepository stationMemberRepository;
    private final FederationRepository federationRepository;
    private final FederationSigningService signingService;
    private final MemoryReplayStore replayStore;
    private final StationRepository stationRepository;
    private final ClusterRepository clusterRepository;
    private final FederationContractRefreshService contractRefreshService;
    private final MemberPermissionResolver permissionResolver;
    private final ModuleAvailability modules;

    @Inject
    public AccessManager(
            AccountRepository accountRepository,
            StationMemberRepository stationMemberRepository,
            FederationRepository federationRepository,
            FederationSigningService signingService,
            MemoryReplayStore replayStore,
            StationRepository stationRepository,
            ClusterRepository clusterRepository,
            FederationContractRefreshService contractRefreshService,
            MemberPermissionResolver permissionResolver,
            ModuleAvailability modules) {
        this.permissionResolver = permissionResolver;
        this.modules = modules;
        this.accountRepository = accountRepository;
        this.stationMemberRepository = stationMemberRepository;
        this.federationRepository = federationRepository;
        this.signingService = signingService;
        this.replayStore = replayStore;
        this.stationRepository = stationRepository;
        this.clusterRepository = clusterRepository;
        this.contractRefreshService = contractRefreshService;
    }

    public Optional<AccountSession> resolveSession(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Optional<AccountSession> session = accountRepository.findSession(token);
        if (session.isPresent() && session.get().isExpired()) {
            accountRepository.deleteSession(token);
            return Optional.empty();
        }
        return session;
    }

    public Optional<UserSession> resolveUserSession(String token, @Nullable Station station) {
        return resolveUserSession(token, station, null);
    }

    /**
     * Resolves a session, optionally for a cluster the request named as well as a station.
     *
     * <p>Both contexts can be live at once: a cluster manager who is also a member of one of its stations is
     * one person wearing two hats, and refusing to carry both would make them log out to switch.
     *
     * @param token   the session token
     * @param station the station the request named, or {@code null}
     * @param cluster the cluster the request named, or {@code null}
     * @return the session, or empty when the token is no good
     */
    public Optional<UserSession> resolveUserSession(
            String token, @Nullable Station station, @Nullable Cluster cluster) {
        Optional<AccountSession> sessionOpt = resolveSession(token);
        if (sessionOpt.isEmpty()) {
            return Optional.empty();
        }

        AccountSession accountSession = sessionOpt.get();
        int accountId = accountSession.accountId();
        Optional<Account> accountOpt = accountRepository.findById(accountId);
        if (accountOpt.isEmpty()) {
            return Optional.empty();
        }

        Account account = accountOpt.get();
        Integer stationId = station != null ? station.id() : null;
        UUID stationUid = station != null ? station.uid() : null;

        Set<InstancePermission> instancePermissions = resolveInstancePermissions(account);

        if (stationId != null) {
            Optional<StationMember> memberOpt = stationMemberRepository.findByStationAndAccount(stationId, accountId);
            if (memberOpt.isPresent()) {
                StationMember member = memberOpt.get();
                Set<StationPermission> permissions = resolveExpandedMemberPermissions(member);
                permissions.add(StationPermission.LOGIN);
                return Optional.of(withCluster(
                        new UserSession(
                                account,
                                accountSession.id(),
                                stationId,
                                stationUid,
                                member,
                                permissions,
                                instancePermissions,
                                accountSession.twoFactorVerifiedAt(),
                                accountSession.twoFactorProof(),
                                accountSession.twoFactorCategory(),
                                accountSession.vouchedFor()),
                        cluster,
                        accountId));
            }
        }

        Set<StationPermission> baseline = EnumSet.noneOf(StationPermission.class);
        baseline.add(StationPermission.LOGIN);
        return Optional.of(withCluster(
                new UserSession(
                        account,
                        accountSession.id(),
                        stationId,
                        stationUid,
                        null,
                        baseline,
                        instancePermissions,
                        accountSession.twoFactorVerifiedAt(),
                        accountSession.twoFactorProof(),
                        accountSession.twoFactorCategory(),
                        accountSession.vouchedFor()),
                cluster,
                accountId));
    }

    /**
     * Hangs the cluster context on a session that already has its station context.
     *
     * <p>Naming a cluster the caller is not a member of leaves them with the cluster's identity and no
     * permissions at all, rather than an error: the request is answered by whatever route roles apply, and
     * every cluster route asks for a permission they will not have.
     */
    private UserSession withCluster(UserSession session, @Nullable Cluster cluster, int accountId) {
        if (cluster == null) return session;
        var memberOpt = clusterRepository.findMember(cluster.id(), accountId);
        Set<ClusterPermission> permissions = memberOpt
                .map(this::resolveExpandedClusterPermissions)
                .orElseGet(() -> EnumSet.noneOf(ClusterPermission.class));
        Integer stationId = session.stationId();
        boolean atOwnStation = stationId != null && stationId == cluster.homeStationId();
        return new UserSession(
                session.account(),
                session.sessionId(),
                session.stationId(),
                session.stationUid(),
                atOwnStation && !permissions.isEmpty()
                        ? byline(cluster, accountId).orElse(session.member())
                        : session.member(),
                atOwnStation ? withOwnStationRights(session, permissions) : session.permissions(),
                session.instancePermissions(),
                session.twoFactorVerifiedAt(),
                session.twoFactorProof(),
                session.twoFactorCategory(),
                session.vouchedFor(),
                cluster.id(),
                cluster.uid(),
                memberOpt.orElse(null),
                permissions);
    }

    /**
     * The member row that signs what somebody writes for a cluster, made the first time they arrive.
     *
     * <p>An article names its author as a station member, and a cluster member is not one. So acting at the
     * cluster's own station gives them a row on it, once and never again. That is not a membership: the
     * cluster's station is one nobody joins, it appears in no switcher, and the row carries no permission
     * anywhere. It is a signature, and it exists so that everything a station writes with can be written with.
     *
     * @param cluster   the cluster being acted for
     * @param accountId the account acting
     * @return their byline on the cluster's own station
     */
    private Optional<StationMember> byline(Cluster cluster, int accountId) {
        int homeStationId = cluster.homeStationId();
        Optional<StationMember> existing = stationMemberRepository.findByStationAndAccount(homeStationId, accountId);
        if (existing.isPresent()) return existing;
        log.info("Gave account {} a byline on the station of cluster {}", accountId, cluster.id());
        return Optional.of(stationMemberRepository.create(homeStationId, accountId));
    }

    /**
     * What the caller may do at the station, once the station in question is the cluster's own.
     *
     * <p>A cluster's knowledge base, news list and calendar are kept on the station it owns, and are edited
     * through the same screens a station edits its own with. Somebody trusted with the cluster's knowledge
     * therefore has to arrive at that station able to edit knowledge there, which no membership gives them:
     * they are not a member of it in any sense that carries rights. Only that station is affected, and only
     * the content rights are translated. A content right of a module the cluster's station does not have
     * grants nothing there, as it would for a member.
     *
     * @param session     the session with its station context already resolved
     * @param permissions what the caller holds at that cluster
     * @return the station permissions the session should carry
     */
    private Set<StationPermission> withOwnStationRights(UserSession session, Set<ClusterPermission> permissions) {
        Set<StationPermission> merged = EnumSet.noneOf(StationPermission.class);
        merged.addAll(session.permissions());
        Integer stationId = session.stationId();
        merged.addAll(ClusterPermission.atOwnStation(
                permissions, stationId == null ? Set.of() : modules.disabledAt(stationId)));
        return merged;
    }

    /**
     * Everything a cluster member may do: their user type's defaults, their own grants and the grants of the
     * groups they are in, expanded.
     *
     * @param member the cluster member
     * @return every permission they hold
     */
    public Set<ClusterPermission> resolveExpandedClusterPermissions(ClusterMember member) {
        Set<ClusterPermission> held = EnumSet.noneOf(ClusterPermission.class);
        held.addAll(clusterRepository.findMemberPermissions(member.id()));
        held.addAll(List.of(member.userType().defaultPermissions()));
        return ClusterPermission.expand(held);
    }

    /**
     * Resolves the expanded permissions for a station member.
     */
    public Set<StationPermission> resolveExpandedMemberPermissions(StationMember member) {
        return permissionResolver.resolve(member);
    }

    /**
     * Resolves the expanded permissions for a station member by their member ID.
     */
    public Set<StationPermission> resolveExpandedMemberPermissions(int memberId) {
        return permissionResolver.resolve(memberId);
    }

    public Optional<FederationSession> resolveFederationSession(Context ctx) {
        String stationIdHeader = ctx.header("X-Federation-Station-Id");
        String signature = ctx.header("X-Federation-Signature");
        String timestampHeader = ctx.header("X-Federation-Timestamp");
        String nonceHeader = ctx.header("X-Federation-Nonce");

        if (stationIdHeader == null || signature == null || timestampHeader == null || nonceHeader == null) {
            return Optional.empty();
        }

        UUID remoteStationUid;
        try {
            remoteStationUid = UUID.fromString(stationIdHeader);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid X-Federation-Station-Id header value: {}", stationIdHeader);
            return Optional.empty();
        }

        Instant timestamp;
        try {
            timestamp = Instant.parse(timestampHeader);
        } catch (Exception e) {
            log.warn("Invalid X-Federation-Timestamp header value: {}", timestampHeader);
            return Optional.empty();
        }

        UUID nonce;
        try {
            nonce = UUID.fromString(nonceHeader);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid X-Federation-Nonce header value: {}", nonceHeader);
            return Optional.empty();
        }

        String targetHeader = ctx.header("X-Federation-Target-Station-Id");
        UUID targetStationUid = null;
        if (targetHeader != null && !targetHeader.isBlank()) {
            try {
                targetStationUid = UUID.fromString(targetHeader);
            } catch (IllegalArgumentException e) {
                log.warn("Invalid X-Federation-Target-Station-Id header value: {}", targetHeader);
                return Optional.empty();
            }
        }
        Optional<FederationPartner> partner = targetStationUid != null
                ? federationRepository.findPartnerByLocalAndRemoteStationUid(targetStationUid, remoteStationUid)
                : federationRepository.findPartnerByRemoteStationUid(remoteStationUid);
        if (partner.isEmpty()) {
            log.warn("Unknown federation partner for station UUID: {}", remoteStationUid);
            return Optional.empty();
        }

        var p = partner.get();
        if (p.status() != FederationPartner.FederationStatus.ACTIVE) {
            log.warn("Federation partner {} is not active (status: {})", p.id(), p.status());
            return Optional.empty();
        }

        String partnerPublicKey = p.partnerPublicKey();
        if (partnerPublicKey == null || partnerPublicKey.isBlank()) {
            log.warn("Federation partner {} has no public key configured", p.id());
            return Optional.empty();
        }

        UUID ourStationUid = stationRepository.resolveUid(p.stationId());
        if (ourStationUid == null) {
            log.warn("Could not resolve receiver station UUID for partner {} (station {})", p.id(), p.stationId());
            return Optional.empty();
        }

        if (FederationSigningService.hasDuplicateQueryKeys(ctx.queryString())) {
            log.warn("Rejecting federation request from partner {} - duplicate query parameter keys", p.id());
            return Optional.empty();
        }

        var publicKey = signingService.decodePublicKey(partnerPublicKey);
        String pathWithQuery = FederationSigningService.canonicalPathWithQuery(ctx.path(), ctx.queryString());
        boolean valid = signingService.verify(
                ctx.method().name(),
                pathWithQuery,
                ourStationUid,
                nonce.toString(),
                FederationBodies.text(ctx),
                signature,
                publicKey,
                timestamp);
        if (!valid) {
            log.warn("Invalid federation signature from partner {} (station {})", p.id(), remoteStationUid);
            return Optional.empty();
        }

        if (!replayStore.firstSighting(
                "federation:" + p.id(), nonce.toString(), Instant.now().plus(NONCE_WINDOW))) {
            log.warn("Replayed federation nonce {} from partner {} (station {})", nonce, p.id(), remoteStationUid);
            return Optional.empty();
        }

        refuseForTheCopyLeftBehind(p);

        if (presentsUnknownContract(ctx, p)) {
            contractRefreshService.refreshAsync(p);
        }

        return Optional.of(new FederationSession(p, remoteStationUid));
    }

    /**
     * Refuses a partner's request that reached the copy a station left here when it moved to another
     * installation. The copy holds what the station had on the day it left and nothing it does since,
     * so answering for it would hand the partner stale data and take changes nobody will see. The
     * refusal names the new address, so the partner can follow the station there.
     *
     * <p>Only a verified partner gets this far, so the address goes to nobody but the station's own
     * partners.
     */
    private void refuseForTheCopyLeftBehind(FederationPartner partner) {
        var moved = stationRepository.movedAway(partner.stationId());
        if (moved.isEmpty()) return;
        String movedTo = moved.get().movedTo();
        log.info(
                "Refusing federation request from partner {}: station {} moved to {}",
                partner.id(),
                partner.stationId(),
                movedTo);
        throw StationRefusal.STATION_MOVED_AWAY.raise(movedTo);
    }

    /**
     * Whether the hashes an incoming request carries disagree with the vector stored for
     * the partner, meaning the partner has redeployed since the last exchange.
     * <p>
     * Both hashes have to be checked: a release that rolls only one feature surface leaves
     * the core hash equal, so a core-only comparison would never notice and that feature
     * would stay paused until a restart - while the pause itself stops the outbound calls
     * whose rejection would otherwise trigger the refresh.
     */
    private boolean presentsUnknownContract(Context ctx, FederationPartner partner) {
        var stored = partner.federationContract();
        String remoteCore = ctx.header(FederationHeaders.HEADER_CORE);
        if (remoteCore != null && !remoteCore.equals(partner.coreHash())) return true;

        String remoteSurface = ctx.header(FederationHeaders.HEADER_SURFACE);
        if (remoteSurface == null || stored == null) return false;
        return FederationContractCatalog.surfaceOfRequestPath(ctx.method(), ctx.path())
                .filter(surface -> surface != FederationSurface.CORE)
                .map(surface -> !remoteSurface.equals(stored.featureHash(surface.requireCapability())))
                .orElse(false);
    }

    private Set<InstancePermission> resolveInstancePermissions(Account account) {
        Set<InstancePermission> permissions = EnumSet.noneOf(InstancePermission.class);
        if (account.instanceUserType() == InstanceUserType.ADMINISTRATOR) {
            permissions.addAll(Arrays.asList(InstanceUserType.ADMINISTRATOR.defaultPermissions()));
        }
        return InstancePermission.expand(permissions);
    }
}
