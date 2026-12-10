/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.auth.signing.DatabaseReplayStore;
import dev.chojo.ember.auth.signing.repository.SignedRequestNonceRepository;
import dev.chojo.ember.feature.federation.contract.FederationContractVersions;
import dev.chojo.ember.feature.federation.entity.FederationContract;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federationgroup.entity.FederationGroup;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.service.GroupPairing;
import dev.chojo.ember.feature.federationgroup.service.GroupPairingFixture;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestStationKeys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.HOST_URL;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.SIGNING;
import static dev.chojo.ember.feature.federationgroup.transport.GroupTransportTestKit.signatures;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Confirming a group pair between a station here and one elsewhere, from both ends: the answer that activates
 * the pair only under the key the roster holds, and the request that is answered only when it is signed under
 * that key.
 *
 * <p>The station elsewhere is played by a key pair that belongs to no station here, in a copy of a group hosted
 * at yet another address.
 */
class GroupPairConfirmerTest extends RepositoryTestBase {
    private static final String FAR_URL = "https://far.example";

    private final FederationRepository partners = new FederationRepository();
    private final FederationGroupRepository groups = new FederationGroupRepository();
    private final GroupMembershipRepository memberships = new GroupMembershipRepository();
    private final GroupHostClient client = mock(GroupHostClient.class);
    private final KeyPair farKey = GroupTransportTestKit.rsa();
    private final UUID farUid = UUID.randomUUID();
    private GroupPairing pairing;
    private GroupPairConfirmer confirmer;
    private Station here;
    private FederationGroup group;

    @BeforeEach
    void setup() {
        pairing = GroupPairingFixture.over(stationRepo);
        confirmer = new GroupPairConfirmer(
                partners,
                groups,
                memberships,
                pairing,
                stationRepo,
                TestStationKeys.signer(),
                SIGNING,
                new DatabaseReplayStore(new SignedRequestNonceRepository()),
                client,
                GroupTransportTestKit.inline());
        here = stationRepo.create("Hier " + UUID.randomUUID());
        var groupUid = UUID.randomUUID();
        group = groups.saveMirror(
                        groupUid,
                        new FederationGroupRepository.Host(UUID.randomUUID(), HOST_URL, "host-key"),
                        new FederationGroupRepository.Settings(
                                "Kreis", "", GroupJoinPolicy.REQUEST, DiscoveryVisibility.NONE, Set.of()),
                        null,
                        1)
                .orElseThrow();
        var mine = signatures().signMembership(here.id(), here.uid(), groupUid);
        memberships.saveMember(
                group.id(),
                new GroupMembershipRepository.NewMember(
                        here.uid(),
                        null,
                        here.name(),
                        mine.publicKey(),
                        GroupRole.MEMBER,
                        Instant.now(),
                        mine.signature()));
        memberships.saveMember(
                group.id(),
                new GroupMembershipRepository.NewMember(
                        farUid,
                        FAR_URL,
                        "Fern",
                        GroupTransportTestKit.encoded(farKey),
                        GroupRole.MEMBER,
                        Instant.now(),
                        GroupTransportTestKit.membershipOf(groupUid, farUid, farKey)));
    }

    @AfterEach
    void cleanup() {
        pairing.dropGroup(group);
        stationRepo.delete(here.id());
    }

    private FederationPartner waiting() {
        pairing.apply(group);
        return partners.findPartnerByStationAndRemoteUid(here.id(), farUid).orElseThrow();
    }

    private PairConfirmed answeredBy(KeyPair key, PairConfirmation request) {
        var contract =
                new FederationContract(FederationContractVersions.current().core(), Map.of());
        return new PairConfirmed(
                contract,
                SIGNING.signEnrollmentPayload(GroupPairConfirmer.answerText(request, contract), key.getPrivate()));
    }

    private PairConfirmation askedByFar(Instant issuedAt, String nonce, KeyPair key) {
        var unsigned = new PairConfirmation(
                group.uid(), farUid, here.uid(), FederationContractVersions.current(), issuedAt, nonce, "");
        return new PairConfirmation(
                unsigned.groupUid(),
                unsigned.fromStationUid(),
                unsigned.toStationUid(),
                unsigned.contract(),
                unsigned.issuedAt(),
                unsigned.nonce(),
                SIGNING.signEnrollmentPayload(GroupPairConfirmer.textOf(unsigned), key.getPrivate()));
    }

    private static FederationRefusal refusalOf(Runnable call) {
        return (FederationRefusal)
                assertThrows(RefusalResponse.class, call::run).refusal();
    }

    @Test
    void aPairIsActiveOnceTheOtherStationAnswersUnderItsKey() {
        var pair = waiting();
        assertEquals(FederationPartner.FederationStatus.PENDING, pair.status());
        when(client.confirm(anyString(), any()))
                .thenAnswer(call -> Optional.of(answeredBy(farKey, call.getArgument(1))));

        assertTrue(confirmer.confirm(pair.id()));

        var confirmed = partners.findPartnerById(pair.id()).orElseThrow();
        assertEquals(FederationPartner.FederationStatus.ACTIVE, confirmed.status());
        assertEquals(FederationContractVersions.current().core(), confirmed.coreHash());
    }

    @Test
    void anAnswerUnderAnotherKeyLeavesThePairWaiting() {
        var pair = waiting();
        var stranger = GroupTransportTestKit.rsa();
        when(client.confirm(anyString(), any()))
                .thenAnswer(call -> Optional.of(answeredBy(stranger, call.getArgument(1))));

        assertFalse(confirmer.confirm(pair.id()));
        doReturn(Optional.empty()).when(client).confirm(anyString(), any());
        assertFalse(confirmer.confirm(pair.id()));

        assertEquals(
                FederationPartner.FederationStatus.PENDING,
                partners.findPartnerById(pair.id()).orElseThrow().status());
    }

    @Test
    void anAnswerFromAnotherFederationCoreLeavesThePairWaiting() {
        var pair = waiting();
        when(client.confirm(anyString(), any())).thenAnswer(call -> {
            PairConfirmation request = call.getArgument(1);
            var contract = new FederationContract("other-core", Map.of());
            return Optional.of(new PairConfirmed(
                    contract,
                    SIGNING.signEnrollmentPayload(
                            GroupPairConfirmer.answerText(request, contract), farKey.getPrivate())));
        });

        assertFalse(confirmer.confirm(pair.id()));
        assertEquals(
                FederationPartner.FederationStatus.PENDING,
                partners.findPartnerById(pair.id()).orElseThrow().status());
    }

    @Test
    void answeringSignsButOnlyTheHalfsOwnRequestActivatesIt() {
        var request = askedByFar(Instant.now(), "nonce-" + UUID.randomUUID(), farKey);
        doReturn(Optional.empty()).when(client).confirm(anyString(), any());

        var answer = confirmer.answer(request);

        var half = partners.findPartnerByStationAndRemoteUid(here.id(), farUid).orElseThrow();
        assertEquals(FederationPartner.FederationStatus.PENDING, half.status(), "nobody at its address answered");
        assertTrue(SIGNING.enrollmentSignatureHolds(
                GroupPairConfirmer.answerText(request, answer.contract()),
                answer.signature(),
                TestStationKeys.signer().ensurePublicKey(here.id())));
        assertEquals(FederationRefusal.GROUP_CALL_OUT_OF_TIME, refusalOf(() -> confirmer.answer(request)));

        doAnswer(call -> Optional.of(answeredBy(farKey, call.getArgument(1))))
                .when(client)
                .confirm(anyString(), any());
        confirmer.answer(askedByFar(Instant.now(), "nonce-" + UUID.randomUUID(), farKey));
        assertEquals(
                FederationPartner.FederationStatus.ACTIVE,
                partners.findPartnerByStationAndRemoteUid(here.id(), farUid)
                        .orElseThrow()
                        .status());
    }

    @Test
    void aRequestNotUnderTheRostersKeyOrFromOutsideIsRefused() {
        assertEquals(
                FederationRefusal.GROUP_CALL_SIGNATURE_NOT_GOOD,
                refusalOf(() -> confirmer.answer(
                        askedByFar(Instant.now(), "n-" + UUID.randomUUID(), GroupTransportTestKit.rsa()))));
        assertEquals(
                FederationRefusal.GROUP_CALL_OUT_OF_TIME,
                refusalOf(() -> confirmer.answer(
                        askedByFar(Instant.now().minus(Duration.ofMinutes(10)), "n-" + UUID.randomUUID(), farKey))));
        var outsider = new PairConfirmation(
                group.uid(),
                UUID.randomUUID(),
                here.uid(),
                FederationContractVersions.current(),
                Instant.now(),
                "n-" + UUID.randomUUID(),
                "sig");
        assertEquals(FederationRefusal.GROUP_NOT_A_MEMBER, refusalOf(() -> confirmer.answer(outsider)));
        assertTrue(partners.findPartnerByStationAndRemoteUid(here.id(), farUid).isEmpty()
                || partners.findPartnerByStationAndRemoteUid(here.id(), farUid)
                                .orElseThrow()
                                .status()
                        == FederationPartner.FederationStatus.PENDING);
    }

    @Test
    void pendingPairsAreHandedToTheBackground() {
        var pair = waiting();
        when(client.confirm(anyString(), any()))
                .thenAnswer(call -> Optional.of(answeredBy(farKey, call.getArgument(1))));

        confirmer.confirmLater(List.of(pair));

        assertEquals(
                FederationPartner.FederationStatus.ACTIVE,
                partners.findPartnerById(pair.id()).orElseThrow().status());
    }
}
