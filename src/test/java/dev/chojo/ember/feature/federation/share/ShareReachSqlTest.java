/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.share;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.FederationShare;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federationgroup.service.GroupFixture;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Who a share reaches once it names federation groups: the members its group holds a pair with now, so a
 * station that joins later sees it, one that leaves loses it, and one marked as not paired does not see it
 * even over a pair of its own. Read through the test protocol shares, whose reach is nothing but
 * {@link ShareReachSql}.
 */
class ShareReachSqlTest extends RepositoryTestBase {
    private static final AtomicInteger NAMES = new AtomicInteger();

    private final FederationRepository partners = new FederationRepository();
    private final ShareGroupTargets groupTargets = new ShareGroupTargets();
    private GroupFixture groups;
    private FederationService federation;

    @BeforeEach
    void setup() {
        groups = new GroupFixture(stationRepo, clusterRepo);
        federation = TestFederationServices.of(partners, stationRepo);
    }

    private static Station station() {
        return stationRepo.create("Wache Reichweite " + NAMES.incrementAndGet());
    }

    private FederationShare share(Station owner, ShareScope scope, List<Integer> partnerIds, List<Integer> groupIds) {
        var protocol = testProtocolRepo.createProtocol(owner.id(), "Prüfung " + NAMES.incrementAndGet(), "", null);
        var share = partners.createProtocolShare(owner.id(), protocol.id(), scope);
        partners.setProtocolShareAudience(share.id(), scope, partnerIds, groupIds);
        return share;
    }

    private Optional<List<UUID>> reach(Station owner, Station reader, FederationShare share) {
        var pair = partners.findPartnerByStationAndRemoteUid(owner.id(), reader.uid());
        if (pair.isEmpty()) return Optional.empty();
        return partners.findProtocolSharesReaching(owner.id(), pair.get().id()).stream()
                .filter(reached -> reached.share().id() == share.id())
                .findFirst()
                .map(Reached::viaGroups);
    }

    private void pairDirectly(Station one, Station other) {
        federation.acceptInvite(other.id(), one.id(), federation.ensureStationKey(one.id()), null, null);
    }

    @Test
    void aShareToAGroupReachesItsMembersAndNamesTheGroup() {
        var owner = station();
        var member = station();
        var outsider = station();
        pairDirectly(owner, outsider);
        var groupUid = groups.groupOf(owner, member);
        var share = share(owner, ShareScope.SPECIFIC, List.of(), List.of(groups.localId(groupUid)));

        assertEquals(Optional.of(List.of(groupUid)), reach(owner, member, share));
        assertEquals(Optional.empty(), reach(owner, outsider, share), "a partner outside the group");
        assertEquals(Optional.empty(), reach(member, owner, share), "only the owner's shares count");
    }

    @Test
    void aMemberThatJoinsLaterSeesItAndOneThatLeavesLosesIt() {
        var owner = station();
        var leaving = station();
        var later = station();
        var groupUid = groups.groupOf(owner, leaving);
        var share = share(owner, ShareScope.SPECIFIC, List.of(), List.of(groups.localId(groupUid)));
        assertTrue(reach(owner, leaving, share).isPresent());

        groups.join(groupUid, owner, later);
        assertEquals(Optional.of(List.of(groupUid)), reach(owner, later, share));

        pairDirectly(owner, leaving);
        groups.leave(groupUid, leaving);
        assertEquals(Optional.empty(), reach(owner, leaving, share), "its own pair is no member of the group");
    }

    @Test
    void anExcludedPairIsNotReachedEvenOverAPairOfItsOwn() {
        var owner = station();
        var member = station();
        var excluded = station();
        pairDirectly(owner, excluded);
        var groupUid = groups.groupOf(owner, member, excluded);
        groups.exclude(groupUid, excluded, owner, true);
        var share = share(owner, ShareScope.SPECIFIC, List.of(), List.of(groups.localId(groupUid)));

        assertTrue(reach(owner, member, share).isPresent());
        assertEquals(Optional.empty(), reach(owner, excluded, share));
    }

    @Test
    void namingAPartnerOrSharingWithEveryPartnerReachesWithoutAGroup() {
        var owner = station();
        var member = station();
        var named = station();
        pairDirectly(owner, named);
        var groupUid = groups.groupOf(owner, member);

        var both = share(
                owner, ShareScope.SPECIFIC, List.of(groups.pair(owner, named)), List.of(groups.localId(groupUid)));
        assertEquals(Optional.of(List.of()), reach(owner, named, both));
        assertEquals(Optional.of(List.of(groupUid)), reach(owner, member, both));

        var everybody = share(owner, ShareScope.ALL_PARTNERS, List.of(), List.of(groups.localId(groupUid)));
        assertEquals(Optional.of(List.of()), reach(owner, member, everybody));
        assertTrue(
                ShareReachSql.findGroupIds(ShareTargetKind.PROTOCOL, everybody.id())
                        .isEmpty(),
                "a share for every partner keeps no targets");
    }

    @Test
    void theHeldPartnersOfAGroupAreTheSharingStationsCurrentPairs() {
        var owner = station();
        var member = station();
        var third = station();
        var groupUid = groups.groupOf(owner, member, third);

        assertEquals(
                List.of(groups.pair(owner, member), groups.pair(owner, third)).stream()
                        .sorted()
                        .toList(),
                ShareReachSql.findHeldPartnerIds(owner.id(), List.of(groups.localId(groupUid))));
        assertTrue(ShareReachSql.findHeldPartnerIds(owner.id(), List.of()).isEmpty());
    }

    @Test
    void aGroupLeftSinceIsDroppedWhereTheShareHadItAndRefusedWhereItIsNew() {
        var owner = station();
        var member = station();
        var groupUid = groups.groupOf(member, owner);
        var stayUid = groups.groupOf(owner, member);
        groups.leave(groupUid, owner);

        assertEquals(
                List.of(groups.localId(stayUid)),
                groupTargets.resolve(owner.id(), List.of(groupUid, stayUid), List.of(groupUid)));
        var refusal = assertThrows(
                RefusalResponse.class, () -> groupTargets.resolve(owner.id(), List.of(groupUid), List.of()));
        assertEquals(FederationRefusal.SHARE_GROUP_NOT_JOINED, refusal.refusal());
    }

    @Test
    void forgettingAGroupTakesItOffEveryShareOfTheStationOnly() {
        var owner = station();
        var member = station();
        var groupUid = groups.groupOf(owner, member);
        int groupId = groups.localId(groupUid);
        var own = share(owner, ShareScope.SPECIFIC, List.of(), List.of(groupId));
        var others = share(member, ShareScope.SPECIFIC, List.of(), List.of(groupId));

        assertEquals(1, groupTargets.forget(owner.id(), groupId));

        assertTrue(
                ShareReachSql.findGroupIds(ShareTargetKind.PROTOCOL, own.id()).isEmpty());
        assertEquals(List.of(groupId), ShareReachSql.findGroupIds(ShareTargetKind.PROTOCOL, others.id()));
        assertEquals(0, groupTargets.forget(owner.id(), groupId));
    }

    @Test
    void aStationLeavingAGroupLosesItFromItsSharesWhileTheOthersKeepIt() {
        var owner = station();
        var member = station();
        var third = station();
        var groupUid = groups.groupOf(owner, member, third);
        int groupId = groups.localId(groupUid);
        var own = share(member, ShareScope.SPECIFIC, List.of(), List.of(groupId));
        var others = share(third, ShareScope.SPECIFIC, List.of(), List.of(groupId));

        groups.leave(groupUid, member);

        assertTrue(
                ShareReachSql.findGroupIds(ShareTargetKind.PROTOCOL, own.id()).isEmpty());
        assertEquals(List.of(groupId), ShareReachSql.findGroupIds(ShareTargetKind.PROTOCOL, others.id()));
    }

    @Test
    void aStationNamesOnlyGroupsItIsAMemberOf() {
        var owner = station();
        var member = station();
        var stranger = station();
        var groupUid = groups.groupOf(owner, member);
        var foreignUid = groups.groupOf(stranger);

        assertEquals(
                List.of(groups.localId(groupUid)),
                groupTargets.resolve(owner.id(), List.of(groupUid, groupUid), List.of()));
        assertTrue(groupTargets.resolve(owner.id(), null, List.of()).isEmpty());
        var refusal = assertThrows(
                RefusalResponse.class,
                () -> groupTargets.resolve(owner.id(), List.of(groupUid, foreignUid), List.of()));
        assertEquals(FederationRefusal.SHARE_GROUP_NOT_JOINED, refusal.refusal());
    }

    @Test
    void aReaderKeepsOnlyTheGroupsHoldingItsOwnPairWithThePartner() {
        var owner = station();
        var reader = station();
        pairDirectly(owner, reader);
        var groupUid = groups.groupOf(owner, reader);
        var forged = UUID.randomUUID();
        int readerRow = groups.pair(reader, owner);

        assertEquals(List.of(groupUid), ReceivedGroups.of(readerRow).keep(List.of(forged, groupUid, groupUid)));
        assertEquals(List.of(), ReceivedGroups.of(readerRow).keep(null));

        groups.exclude(groupUid, reader, owner, true);
        assertEquals(
                List.of(),
                ReceivedGroups.of(groups.pair(reader, owner)).keep(List.of(groupUid)),
                "the direct pair stays, but the group no longer holds it");
    }
}
