/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.federation.contract.FederationContractVersions;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federation.service.FederationSigningService;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupMember;
import dev.chojo.ember.feature.federationgroup.entity.GroupRequestStatus;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupAdmissionRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupHandoverRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.federationgroup.transport.GroupPairConfirmer;
import dev.chojo.ember.feature.federationgroup.transport.GroupRosterPush;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestStationKeys;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * A federation group as its host runs it: who gets in by request or invite, who leaves or is removed and banned,
 * who manages, which members are not paired, the settings, dissolving, the limits, and the roster version that
 * every change raises.
 */
class FederationGroupServiceTest extends RepositoryTestBase {
    private static final AtomicInteger NAMES = new AtomicInteger();
    private static final FederationGroupRepository.Settings SETTINGS = new FederationGroupRepository.Settings(
            "  Kreisverbund  ",
            " Alle Wehren ",
            GroupJoinPolicy.REQUEST,
            DiscoveryVisibility.PUBLIC,
            Set.of(CapabilityType.EVENT_SHARE));

    private static FederationGroupService service;
    private static GroupMembershipRepository memberships;
    private static GroupAdmissionRepository admissions;
    private static FederationSigningService signing;
    private static GroupRosterPush push;

    @BeforeAll
    static void setup() {
        memberships = new GroupMembershipRepository();
        admissions = new GroupAdmissionRepository();
        signing = new FederationSigningService();
        push = mock(GroupRosterPush.class);
        service = new FederationGroupService(
                new FederationGroupRepository(),
                memberships,
                admissions,
                stationRepo,
                clusterRepo,
                new GroupSignatures(TestStationKeys.signer(), signing),
                push,
                GroupPairingFixture.over(stationRepo),
                mock(GroupPairConfirmer.class),
                new GroupHandoverRepository(),
                mock(GroupNotices.class),
                mock(GroupLogoService.class),
                new Api());
    }

    private static Station station() {
        return stationRepo.create("Wache Verbund " + NAMES.incrementAndGet());
    }

    private static KeyPair rsa() {
        try {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A station of another instance asking, signed with its own key. */
    private static FederationGroupService.Applicant remote(UUID groupUid) {
        var key = rsa();
        var stationUid = UUID.randomUUID();
        String publicKey = Base64.getEncoder().encodeToString(key.getPublic().getEncoded());
        String signature =
                signing.signStatement(GroupSignatures.statement(groupUid, stationUid, publicKey), key.getPrivate());
        return new FederationGroupService.Applicant(
                stationUid,
                "https://far.example",
                "Wache Fern",
                publicKey,
                "instance-key",
                FederationContractVersions.current(),
                "Hallo",
                signature);
    }

    private static void refused(FederationRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    @Test
    void theFounderHostsAndManagesTheNewGroup() {
        var founder = station();

        var roster = service.create(founder.id(), SETTINGS);

        assertEquals("Kreisverbund", roster.group().name());
        assertEquals("Alle Wehren", roster.group().description());
        assertTrue(roster.group().hostedHere());
        assertEquals(founder.uid(), roster.group().hostStationUid());
        var member = roster.member(founder.uid()).orElseThrow();
        assertTrue(member.manager());
        assertEquals(roster.group().hostPublicKey(), member.stationPublicKey());
        assertTrue(new GroupSignatures(TestStationKeys.signer(), signing)
                .membershipHolds(
                        roster.group().uid(), founder.uid(), member.stationPublicKey(), member.membershipSignature()));
        var code = GroupCodes.parse(service.groupCode(roster.group().uid())).orElseThrow();
        assertEquals(roster.group().uid(), code.groupUid());
    }

    @Test
    void settingsNeedANameAndShortTexts() {
        var founder = station();
        refused(
                FederationRefusal.GROUP_NAME_MISSING,
                () -> service.create(
                        founder.id(),
                        new FederationGroupRepository.Settings(
                                " ", "", GroupJoinPolicy.REQUEST, DiscoveryVisibility.NONE, Set.of())));
        refused(
                FederationRefusal.GROUP_TEXT_TOO_LONG,
                () -> service.create(
                        founder.id(),
                        new FederationGroupRepository.Settings(
                                "x".repeat(101), "", GroupJoinPolicy.REQUEST, DiscoveryVisibility.NONE, Set.of())));
    }

    @Test
    void aClustersOwnStationJoinsNoGroup() {
        var home = station();
        var cluster = clusterRepo.create("Cluster Verbund " + NAMES.incrementAndGet(), null, home.id());
        var group = service.create(station().id(), SETTINGS).group();

        refused(FederationRefusal.GROUP_CLUSTER_HOME, () -> service.create(home.id(), SETTINGS));
        refused(FederationRefusal.GROUP_CLUSTER_HOME, () -> service.applicantHere(home.id(), group.uid(), ""));
        clusterRepo.delete(cluster.id());
    }

    @Test
    void aRequestIsAcceptedByAManagerAndRaisesTheVersion() {
        var founder = station();
        var group = service.create(founder.id(), SETTINGS).group();
        var asking = station();

        var request = service.request(group.uid(), service.applicantHere(asking.id(), group.uid(), " Hallo "));
        assertEquals("Hallo", request.message());
        assertEquals(
                List.of(request.id()),
                service.waitingRequests(group.uid(), founder.uid()).stream()
                        .map(r -> r.id())
                        .toList());
        refused(FederationRefusal.GROUP_MANAGERS_ONLY, () -> service.accept(group.uid(), asking.uid(), request.id()));

        var roster = service.accept(group.uid(), founder.uid(), request.id());

        assertEquals(group.rosterVersion() + 1, roster.group().rosterVersion());
        assertEquals(GroupRole.MEMBER, roster.member(asking.uid()).orElseThrow().role());
        assertEquals(
                GroupRequestStatus.ACCEPTED,
                admissions.findRequest(request.id()).orElseThrow().status());
        refused(
                FederationRefusal.GROUP_REQUEST_NOT_HERE,
                () -> service.accept(group.uid(), founder.uid(), request.id()));
        refused(
                FederationRefusal.GROUP_ALREADY_MEMBER,
                () -> service.request(group.uid(), service.applicantHere(asking.id(), group.uid(), "")));
    }

    @Test
    void aStationOfAnotherInstanceJoinsWithItsOwnSignature() {
        var founder = station();
        var group = service.create(founder.id(), SETTINGS).group();
        var applicant = remote(group.uid());

        var request = service.request(group.uid(), applicant);
        var roster = service.accept(group.uid(), founder.uid(), request.id());

        var member = roster.member(applicant.stationUid()).orElseThrow();
        assertEquals("https://far.example", member.remoteHost());
        assertEquals(applicant.publicKey(), member.stationPublicKey());
        assertEquals(applicant.membershipSignature(), member.membershipSignature());
    }

    @Test
    void aForgedMembershipIsRefused() {
        var group = service.create(station().id(), SETTINGS).group();
        var genuine = remote(group.uid());
        var swapped = new FederationGroupService.Applicant(
                genuine.stationUid(),
                genuine.remoteHost(),
                genuine.stationName(),
                remote(group.uid()).publicKey(),
                genuine.remoteInstanceKey(),
                genuine.contract(),
                "",
                genuine.membershipSignature());
        var otherGroup = remote(UUID.randomUUID());

        refused(FederationRefusal.GROUP_MEMBERSHIP_SIGNATURE_NOT_GOOD, () -> service.request(group.uid(), swapped));
        refused(FederationRefusal.GROUP_MEMBERSHIP_SIGNATURE_NOT_GOOD, () -> service.request(group.uid(), otherGroup));
    }

    @Test
    void aDeclineKeepsTheStationAwayForTheCooldown() {
        var founder = station();
        var group = service.create(founder.id(), SETTINGS).group();
        var applicant = remote(group.uid());
        var request = service.request(group.uid(), applicant);

        service.decline(group.uid(), founder.uid(), request.id());

        refused(FederationRefusal.GROUP_REQUEST_COOLING_DOWN, () -> service.request(group.uid(), applicant));
        refused(
                FederationRefusal.GROUP_REQUEST_NOT_HERE,
                () -> service.decline(group.uid(), founder.uid(), request.id()));
    }

    @Test
    void anInviteOnlyGroupTakesNoRequestsButInvites() {
        var founder = station();
        var group = service.create(
                        founder.id(),
                        new FederationGroupRepository.Settings(
                                "Geschlossen", "", GroupJoinPolicy.INVITE, DiscoveryVisibility.NONE, Set.of()))
                .group();
        var joining = station();
        refused(
                FederationRefusal.GROUP_INVITE_ONLY,
                () -> service.request(group.uid(), service.applicantHere(joining.id(), group.uid(), "")));

        var code = GroupCodes.parse(service.issueInvite(group.uid(), founder.uid()))
                .orElseThrow();
        assertEquals(1, service.openInvites(group.uid(), founder.uid()).size());
        var roster =
                service.joinByInvite(group.uid(), code.token(), service.applicantHere(joining.id(), group.uid(), ""));

        assertTrue(roster.member(joining.uid()).isPresent());
        assertTrue(service.openInvites(group.uid(), founder.uid()).isEmpty());
        refused(
                FederationRefusal.GROUP_INVITE_NOT_VALID,
                () -> service.joinByInvite(group.uid(), code.token(), remote(group.uid())));
        refused(
                FederationRefusal.GROUP_INVITE_NOT_VALID,
                () -> service.joinByInvite(group.uid(), "made-up", remote(group.uid())));
    }

    @Test
    void everyCommittedChangeIsHandedToTheInstancesBeforeAndAfter() {
        var founder = station();
        var group = service.create(founder.id(), SETTINGS).group();
        var applicant = remote(group.uid());
        clearInvocations(push);

        var accepted = service.accept(
                group.uid(),
                founder.uid(),
                service.request(group.uid(), applicant).id());
        verify(push).publish(eq(accepted), eq(false), eq(List.of()), eq(founder.uid()));

        var removed = service.remove(group.uid(), founder.uid(), applicant.stationUid());
        verify(push).publish(eq(removed), eq(false), eq(List.of("https://far.example")), eq(founder.uid()));

        clearInvocations(push);
        refused(
                FederationRefusal.GROUP_REMOVES_ITSELF,
                () -> service.remove(group.uid(), founder.uid(), founder.uid()));
        refused(
                FederationRefusal.GROUP_NOT_A_MEMBER,
                () -> service.remove(group.uid(), founder.uid(), applicant.stationUid()));
        verify(push, never()).publish(any(), eq(false), any(), any());

        var last = service.dissolve(group.uid(), founder.uid());
        verify(push).publish(eq(last), eq(true), eq(List.of()), eq(founder.uid()));
    }

    @Test
    void membersOfAnInstanceUnheardOfForLongAreLetGo() {
        var founder = station();
        var group = service.create(founder.id(), SETTINGS).group();
        var applicant = remote(group.uid());
        service.accept(
                group.uid(),
                founder.uid(),
                service.request(group.uid(), applicant).id());

        assertEquals(0, service.dropUnseen(Instant.now().minus(Duration.ofDays(1))));
        assertTrue(service.dropUnseen(Instant.now().plus(Duration.ofDays(1))) >= 1);

        var roster = service.roster(group.uid());
        assertTrue(roster.member(applicant.stationUid()).isEmpty());
        assertTrue(roster.member(founder.uid()).isPresent(), "a station here is never unheard of");
        assertTrue(service.bans(group.uid(), founder.uid()).isEmpty(), "let go, not removed");
    }

    @Test
    void aWithdrawnInviteAdmitsNobody() {
        var founder = station();
        var group = service.create(founder.id(), SETTINGS).group();
        var code = GroupCodes.parse(service.issueInvite(group.uid(), founder.uid()))
                .orElseThrow();
        int inviteId =
                service.openInvites(group.uid(), founder.uid()).getFirst().id();

        service.withdrawInvite(group.uid(), founder.uid(), inviteId);

        refused(
                FederationRefusal.GROUP_INVITE_NOT_VALID,
                () -> service.joinByInvite(group.uid(), code.token(), remote(group.uid())));
        refused(
                FederationRefusal.GROUP_INVITE_NOT_HERE,
                () -> service.withdrawInvite(group.uid(), founder.uid(), inviteId));
    }

    @Test
    void aRemovedStationIsBannedUntilLetBack() {
        var founder = station();
        var group = service.create(founder.id(), SETTINGS).group();
        var removed = station();
        service.accept(
                group.uid(),
                founder.uid(),
                service.request(group.uid(), service.applicantHere(removed.id(), group.uid(), ""))
                        .id());

        var roster = service.remove(group.uid(), founder.uid(), removed.uid());

        assertTrue(roster.member(removed.uid()).isEmpty());
        assertEquals(1, service.bans(group.uid(), founder.uid()).size());
        refused(
                FederationRefusal.GROUP_STATION_REMOVED,
                () -> service.request(group.uid(), service.applicantHere(removed.id(), group.uid(), "")));
        var code = GroupCodes.parse(service.issueInvite(group.uid(), founder.uid()))
                .orElseThrow();
        refused(
                FederationRefusal.GROUP_STATION_REMOVED,
                () -> service.joinByInvite(
                        group.uid(), code.token(), service.applicantHere(removed.id(), group.uid(), "")));

        service.liftBan(group.uid(), founder.uid(), removed.uid());
        service.joinByInvite(group.uid(), code.token(), service.applicantHere(removed.id(), group.uid(), ""));
        refused(FederationRefusal.GROUP_BAN_NOT_HERE, () -> service.liftBan(group.uid(), founder.uid(), removed.uid()));
        refused(
                FederationRefusal.GROUP_REMOVES_ITSELF,
                () -> service.remove(group.uid(), founder.uid(), founder.uid()));
    }

    @Test
    void aRequestLeftWaitingDoesNotGetAStationPastItsBan() {
        var founder = station();
        var group = service.create(founder.id(), SETTINGS).group();
        var station = station();
        var request = service.request(group.uid(), service.applicantHere(station.id(), group.uid(), ""));
        var code = GroupCodes.parse(service.issueInvite(group.uid(), founder.uid()))
                .orElseThrow();
        service.joinByInvite(group.uid(), code.token(), service.applicantHere(station.id(), group.uid(), ""));

        refused(
                FederationRefusal.GROUP_REQUEST_NOT_HERE,
                () -> service.accept(group.uid(), founder.uid(), request.id()));

        service.remove(group.uid(), founder.uid(), station.uid());
        var again = admissions.recordRequest(
                group.id(),
                new GroupAdmissionRepository.NewRequest(
                        station.uid(), null, station.name(), "key", null, null, "", "sig"));
        refused(FederationRefusal.GROUP_STATION_REMOVED, () -> service.accept(group.uid(), founder.uid(), again.id()));
    }

    @Test
    void aGroupTakesAtMostFiftyOpenInvites() {
        var founder = station();
        var group = service.create(founder.id(), SETTINGS).group();
        for (int i = 0; i < FederationGroupService.MAX_OPEN_INVITES; i++) {
            service.issueInvite(group.uid(), founder.uid());
        }

        refused(FederationRefusal.GROUP_TOO_MANY_INVITES, () -> service.issueInvite(group.uid(), founder.uid()));
    }

    @Test
    void leavingBansNothingAndTheLastMemberLeavingEndsTheGroup() {
        var founder = station();
        var group = service.create(founder.id(), SETTINGS).group();
        var leaving = station();
        service.joinByInvite(
                group.uid(),
                GroupCodes.parse(service.issueInvite(group.uid(), founder.uid()))
                        .orElseThrow()
                        .token(),
                service.applicantHere(leaving.id(), group.uid(), ""));

        service.leave(group.uid(), leaving.uid());

        assertTrue(service.bans(group.uid(), founder.uid()).isEmpty());
        var again = service.request(group.uid(), service.applicantHere(leaving.id(), group.uid(), ""));
        assertEquals(GroupRequestStatus.PENDING, again.status());
        refused(FederationRefusal.GROUP_NOT_A_MEMBER, () -> service.leave(group.uid(), leaving.uid()));

        long version = service.roster(group.uid()).group().rosterVersion();
        var last = service.leave(group.uid(), founder.uid());
        assertTrue(last.members().isEmpty());
        assertEquals(version + 1, last.group().rosterVersion());
        refused(FederationRefusal.GROUP_NOT_HERE, () -> service.roster(group.uid()));
    }

    @Test
    void theHostAndTheLastManagerStay() {
        var founder = station();
        var group = service.create(founder.id(), SETTINGS).group();
        var second = station();
        service.joinByInvite(
                group.uid(),
                GroupCodes.parse(service.issueInvite(group.uid(), founder.uid()))
                        .orElseThrow()
                        .token(),
                service.applicantHere(second.id(), group.uid(), ""));

        refused(FederationRefusal.GROUP_HOST_HANDS_OVER, () -> service.leave(group.uid(), founder.uid()));
        refused(
                FederationRefusal.GROUP_HOST_HANDS_OVER,
                () -> service.setRole(group.uid(), founder.uid(), founder.uid(), GroupRole.MEMBER));
        refused(
                FederationRefusal.GROUP_MANAGERS_ONLY,
                () -> service.setRole(group.uid(), second.uid(), second.uid(), GroupRole.MANAGER));

        var promoted = service.setRole(group.uid(), founder.uid(), second.uid(), GroupRole.MANAGER);
        assertTrue(promoted.member(second.uid()).orElseThrow().manager());
        refused(
                FederationRefusal.GROUP_HOST_HANDS_OVER,
                () -> service.setRole(group.uid(), second.uid(), founder.uid(), GroupRole.MEMBER));
        refused(
                FederationRefusal.GROUP_HOST_HANDS_OVER,
                () -> service.remove(group.uid(), second.uid(), founder.uid()));

        var demoted = service.setRole(group.uid(), founder.uid(), second.uid(), GroupRole.MEMBER);
        assertFalse(demoted.member(second.uid()).orElseThrow().manager());
        assertEquals(demoted, service.setRole(group.uid(), founder.uid(), second.uid(), GroupRole.MEMBER));
    }

    @Test
    void aMemberMarksAnotherAsNotPaired() {
        var founder = station();
        var group = service.create(founder.id(), SETTINGS).group();
        var applicant = remote(group.uid());
        service.accept(
                group.uid(),
                founder.uid(),
                service.request(group.uid(), applicant).id());
        long before = service.roster(group.uid()).group().rosterVersion();

        var marked = service.setExcluded(group.uid(), founder.uid(), applicant.stationUid(), true);
        assertTrue(marked.separated(applicant.stationUid(), founder.uid()));
        assertEquals(before + 1, marked.group().rosterVersion());
        assertEquals(marked, service.setExcluded(group.uid(), founder.uid(), applicant.stationUid(), true));

        var unmarked = service.setExcluded(group.uid(), founder.uid(), applicant.stationUid(), false);
        assertFalse(unmarked.separated(applicant.stationUid(), founder.uid()));
        refused(
                FederationRefusal.GROUP_EXCLUDES_ITSELF,
                () -> service.setExcluded(group.uid(), founder.uid(), founder.uid(), true));
        refused(
                FederationRefusal.GROUP_NOT_A_MEMBER,
                () -> service.setExcluded(group.uid(), founder.uid(), UUID.randomUUID(), true));

        service.setExcluded(group.uid(), founder.uid(), applicant.stationUid(), true);
        service.leave(group.uid(), applicant.stationUid());
        assertTrue(service.roster(group.uid()).exclusions().isEmpty());
    }

    @Test
    void managersChangeTheSettingsAndDissolveTheGroup() {
        var founder = station();
        var group = service.create(founder.id(), SETTINGS).group();
        var changed = new FederationGroupRepository.Settings(
                "Neuer Name", "", GroupJoinPolicy.INVITE, DiscoveryVisibility.INSTANCE, Set.of());

        var roster = service.updateSettings(group.uid(), founder.uid(), changed);
        assertEquals("Neuer Name", roster.group().name());
        assertEquals(GroupJoinPolicy.INVITE, roster.group().joinPolicy());
        assertEquals(group.rosterVersion() + 1, roster.group().rosterVersion());
        refused(
                FederationRefusal.GROUP_MANAGERS_ONLY,
                () -> service.updateSettings(group.uid(), UUID.randomUUID(), changed));

        var last = service.dissolve(group.uid(), founder.uid());
        assertEquals(
                List.of(founder.uid()),
                last.members().stream().map(GroupMember::stationUid).toList());
        assertEquals(roster.group().rosterVersion() + 1, last.group().rosterVersion(), "members take it as news");
        refused(FederationRefusal.GROUP_NOT_HERE, () -> service.roster(group.uid()));
    }

    @Test
    void aGroupHostedElsewhereIsNotRunHere() {
        var mirror = new FederationGroupRepository()
                .saveMirror(
                        UUID.randomUUID(),
                        new FederationGroupRepository.Host(UUID.randomUUID(), "https://host.example", "key"),
                        SETTINGS,
                        null,
                        1)
                .orElseThrow();

        refused(FederationRefusal.GROUP_NOT_HERE, () -> service.roster(mirror.uid()));
        refused(FederationRefusal.GROUP_NOT_HERE, () -> service.request(mirror.uid(), remote(mirror.uid())));
        new FederationGroupRepository().delete(mirror.id());
    }

    @Test
    void aStationIsInAtMostTwentyGroups() {
        var busy = station();
        for (int i = 0; i < FederationGroupService.MAX_GROUPS_PER_STATION; i++) {
            service.create(busy.id(), SETTINGS);
        }
        var other = service.create(station().id(), SETTINGS).group();

        refused(FederationRefusal.GROUP_LIMIT_OF_STATION, () -> service.create(busy.id(), SETTINGS));
        refused(
                FederationRefusal.GROUP_LIMIT_OF_STATION,
                () -> service.request(other.uid(), service.applicantHere(busy.id(), other.uid(), "")));
    }

    @Test
    void aGroupTakesAtMostFiftyWaitingRequests() {
        var group = service.create(station().id(), SETTINGS).group();
        for (int i = 0; i < FederationGroupService.MAX_WAITING_REQUESTS; i++) {
            admissions.recordRequest(
                    group.id(),
                    new GroupAdmissionRepository.NewRequest(
                            UUID.randomUUID(), "https://far.example", "Wache", "key", null, null, "", "sig"));
        }

        refused(FederationRefusal.GROUP_TOO_MANY_WAITING, () -> service.request(group.uid(), remote(group.uid())));
    }

    @Test
    void aFullGroupTakesNobody() {
        var founder = station();
        var group = service.create(founder.id(), SETTINGS).group();
        var request = service.request(group.uid(), remote(group.uid()));
        for (int i = 1; i < FederationGroupService.MAX_MEMBERS; i++) {
            memberships.saveMember(
                    group.id(),
                    new GroupMembershipRepository.NewMember(
                            UUID.randomUUID(), null, "Wache", "key", GroupRole.MEMBER, Instant.now(), "sig"));
        }

        refused(FederationRefusal.GROUP_FULL, () -> service.request(group.uid(), remote(group.uid())));
        refused(FederationRefusal.GROUP_FULL, () -> service.accept(group.uid(), founder.uid(), request.id()));
    }
}
