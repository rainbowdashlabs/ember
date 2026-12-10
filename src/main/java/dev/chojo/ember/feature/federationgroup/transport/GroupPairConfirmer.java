/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.auth.signing.DatabaseReplayStore;
import dev.chojo.ember.auth.signing.SignedRequests;
import dev.chojo.ember.feature.federation.contract.FederationContractVersions;
import dev.chojo.ember.feature.federation.entity.FederationContract;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationSigningService;
import dev.chojo.ember.feature.federation.service.StationSigner;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.service.GroupPairing;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.lifecycle.TaskScheduler;
import dev.chojo.ember.util.RandomTokens;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Confirms the pairs a group made between a station here and a station of another instance.
 *
 * <p>Such a pair starts pending, with the key the roster carried. The station here asks the instance at the
 * address its roster names for the other station to confirm it, signed under its own key; that instance checks
 * the signature against the key its own copy of the roster holds and answers signed by the other station. Only
 * an answer that fits the key this instance's roster holds for the other station, from a station speaking the
 * same federation core, activates the pair here. Answering never activates anything: each side activates its
 * half only through its own request, so a key a host made up is never trusted, because nobody at the station's
 * address answers under it. A host that forged the address as well as the key is beyond this check.
 *
 * <p>No partner session carries this, since neither half is active yet. A request that cannot be answered now,
 * because the other instance has not taken the roster yet or did not answer, is asked again on a later round.
 */
@Singleton
public class GroupPairConfirmer {
    /** Where an instance asks another to confirm a group pair, below the API prefix. */
    public static final String CONFIRM = "/public/federation-groups/confirm";

    static final Duration MAX_DRIFT = Duration.ofMinutes(5);

    private static final Logger log = LoggerFactory.getLogger(GroupPairConfirmer.class);

    private final FederationRepository partners;
    private final FederationGroupRepository groups;
    private final GroupMembershipRepository memberships;
    private final GroupPairing pairing;
    private final StationRepository stations;
    private final StationSigner signer;
    private final FederationSigningService signing;
    private final DatabaseReplayStore replays;
    private final GroupHostClient client;
    private final TaskScheduler scheduler;

    @Inject
    public GroupPairConfirmer(
            FederationRepository partners,
            FederationGroupRepository groups,
            GroupMembershipRepository memberships,
            GroupPairing pairing,
            StationRepository stations,
            StationSigner signer,
            FederationSigningService signing,
            DatabaseReplayStore replays,
            GroupHostClient client,
            TaskScheduler scheduler) {
        this.partners = partners;
        this.groups = groups;
        this.memberships = memberships;
        this.pairing = pairing;
        this.stations = stations;
        this.signer = signer;
        this.signing = signing;
        this.replays = replays;
        this.client = client;
        this.scheduler = scheduler;
    }

    /**
     * Asks for the confirmation of pending pairs in the background.
     *
     * @param pending the pairs that wait
     */
    public void confirmLater(Collection<FederationPartner> pending) {
        for (var pair : pending) {
            scheduler.background("federation-group-confirm", () -> confirm(pair.id()));
        }
    }

    /**
     * Asks the other station's instance to confirm a pending group pair, and activates it here when the answer
     * fits.
     *
     * @param partnerId the pair
     * @return true when the pair is active now
     */
    public boolean confirm(int partnerId) {
        var pair = partners.findPartnerById(partnerId).orElse(null);
        if (pair == null || pair.status() != FederationPartner.FederationStatus.PENDING || !pair.isRemote()) {
            return false;
        }
        var station = stations.findById(pair.stationId()).orElse(null);
        if (station == null) return false;
        for (var group : groups.findHolding(pair.id())) {
            var other = memberships.findMember(group.id(), pair.partnerStationId());
            if (other.isEmpty() || !other.get().stationPublicKey().equals(pair.partnerPublicKey())) continue;
            var request = signed(pair.stationId(), group.uid(), station.uid(), pair.partnerStationId());
            Optional<PairConfirmed> answer = client.confirm(pair.requireRemoteHost(), request);
            if (answer.isEmpty() || !holds(request, answer.get(), other.get().stationPublicKey())) continue;
            if (!FederationContractVersions.current()
                    .core()
                    .equals(answer.get().contract().core())) {
                log.info(
                        "Group pair {} stays unconfirmed, the other instance speaks another federation core",
                        pair.id());
                return false;
            }
            partners.activatePartner(pair.id(), other.get().stationPublicKey());
            partners.updateFederationContract(pair.id(), answer.get().contract());
            log.info("Group pair {} of federation group {} is confirmed", pair.id(), group.uid());
            return true;
        }
        return false;
    }

    /**
     * Answers another instance's request to confirm a group pair with a station here by signing the
     * confirmation. A half here that still waits asks for its own confirmation in turn; the request it answers
     * proves nothing about the asking station's key.
     *
     * @param request the signed request
     * @return the confirmation
     */
    public PairConfirmed answer(PairConfirmation request) {
        requireComplete(request);
        if (!SignedRequests.withinDrift(request.issuedAt(), Instant.now(), MAX_DRIFT)
                || !replays.firstSighting(
                        "federation-group-confirm",
                        request.nonce(),
                        request.issuedAt().plus(MAX_DRIFT).plus(MAX_DRIFT))) {
            throw FederationRefusal.GROUP_CALL_OUT_OF_TIME.raise();
        }
        var group = groups.findByUid(request.groupUid()).orElseThrow(FederationRefusal.GROUP_NOT_HERE::raise);
        var asking = memberOf(group, request.fromStationUid());
        var asked = memberOf(group, request.toStationUid());
        if (!asked.local() || asking.local()) throw FederationRefusal.GROUP_NOT_A_MEMBER.raise();
        if (!signing.enrollmentSignatureHolds(textOf(request), request.signature(), asking.stationPublicKey())) {
            throw FederationRefusal.GROUP_CALL_SIGNATURE_NOT_GOOD.raise();
        }
        var station = stations.findByUid(asked.stationUid()).orElseThrow(FederationRefusal.GROUP_NOT_A_MEMBER::raise);
        var half = partners.findPartnerByStationAndRemoteUid(station.id(), asking.stationUid());
        if (half.isEmpty()) {
            pairing.apply(group);
            half = partners.findPartnerByStationAndRemoteUid(station.id(), asking.stationUid());
        }
        var mine = half.filter(found -> asking.stationPublicKey().equals(found.partnerPublicKey()))
                .orElseThrow(FederationRefusal.GROUP_NOT_A_MEMBER::raise);
        if (mine.status() == FederationPartner.FederationStatus.PENDING) confirmLater(List.of(mine));
        var contract = FederationContractVersions.current();
        return new PairConfirmed(contract, signer.signEnrollment(station.id(), answerText(request, contract)));
    }

    private GroupMember memberOf(FederationGroup group, UUID stationUid) {
        return memberships.findMember(group.id(), stationUid).orElseThrow(FederationRefusal.GROUP_NOT_A_MEMBER::raise);
    }

    private PairConfirmation signed(int stationId, UUID groupUid, UUID from, UUID to) {
        var unsigned = new PairConfirmation(
                groupUid, from, to, FederationContractVersions.current(), Instant.now(), RandomTokens.urlSafe(24), "");
        return new PairConfirmation(
                unsigned.groupUid(),
                unsigned.fromStationUid(),
                unsigned.toStationUid(),
                unsigned.contract(),
                unsigned.issuedAt(),
                unsigned.nonce(),
                signer.signEnrollment(stationId, textOf(unsigned)));
    }

    private boolean holds(PairConfirmation request, PairConfirmed answer, String key) {
        return answer.contract() != null
                && signing.enrollmentSignatureHolds(answerText(request, answer.contract()), answer.signature(), key);
    }

    static String textOf(PairConfirmation request) {
        return SignedText.of(
                "federation-group-pair-confirmation",
                request.groupUid(),
                request.fromStationUid(),
                request.toStationUid(),
                request.contract() == null ? null : request.contract().toJson(),
                request.issuedAt(),
                request.nonce());
    }

    static String answerText(PairConfirmation request, FederationContract contract) {
        return SignedText.of("federation-group-pair-confirmed", textOf(request), contract.toJson());
    }

    private static void requireComplete(PairConfirmation request) {
        if (request.groupUid() == null
                || request.fromStationUid() == null
                || request.toStationUid() == null
                || request.contract() == null
                || request.contract().core() == null
                || request.issuedAt() == null
                || request.nonce() == null
                || request.nonce().isBlank()
                || request.nonce().length() > 128
                || request.signature() == null
                || request.signature().isBlank()
                || request.signature().length() > 2048
                || request.contract().features().size() > 64) {
            throw FederationRefusal.GROUP_CALL_INCOMPLETE.raise();
        }
    }
}
