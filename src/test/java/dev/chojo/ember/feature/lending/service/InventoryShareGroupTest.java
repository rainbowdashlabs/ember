/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.InventoryGroupTarget;
import dev.chojo.ember.feature.federation.entity.InventoryShare;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareLevel;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.federationgroup.service.GroupFixture;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.SharePolicy;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.lending.service.InventoryShareService.ShareChange;
import dev.chojo.ember.feature.lending.service.InventoryShareService.ShareGroup;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lending rules aimed at federation groups: a group's grant reaches the members it holds a pair with, as they
 * join and leave and never across a "not paired" mark. Within one rule a partner the rule names follows the
 * rule's own grant before any group it is a member of, and between two groups the offer wins.
 */
class InventoryShareGroupTest extends RepositoryTestBase {
    private InventoryShareService service;
    private FederationService federation;
    private GroupFixture groups;
    private Station owner;
    private int inventoryId;
    private int radioId;

    @BeforeEach
    void setup() {
        federation = TestFederationServices.of(new FederationRepository(), stationRepo);
        service = new InventoryShareService(
                new InventoryShareRepository(), federation, inventoryRepo, artRepo, new ShareGroupTargets());
        groups = new GroupFixture(stationRepo, clusterRepo);
        owner = station("Leihgeber");
        inventoryId = inventoryRepo
                .create(owner.id(), "Funk " + UUID.randomUUID(), InventoryType.INTERNAL, false)
                .id();
        radioId = inventoryRepo
                .createItem(inventoryId, "FG-" + UUID.randomUUID(), "Funkgerät", null, null)
                .id();
    }

    private static Station station(String name) {
        return stationRepo.create(name + " " + UUID.randomUUID());
    }

    private boolean offered(Station reader) {
        return service.policyFor(owner.id(), reader.uid()).allows(inventoryId, null, radioId);
    }

    private List<UUID> via(Station reader) {
        return service.policyFor(owner.id(), reader.uid()).viaGroups(inventoryId, null, radioId);
    }

    @Test
    void aGroupsOfferReachesItsMembersAsTheyComeAndGo() {
        var fellow = station("Mitglied");
        var later = station("Später");
        var excluded = station("Ausgenommen");
        var outsider = station("Außen");
        federation.acceptInvite(outsider.id(), owner.id(), federation.ensureStationKey(owner.id()), null, null);
        var groupUid = groups.groupOf(owner, fellow, excluded);
        groups.exclude(groupUid, owner, excluded, true);

        service.setInventoryShare(
                owner.id(),
                inventoryId,
                ShareScope.SPECIFIC,
                ShareGrant.GRANT,
                List.of(),
                List.of(new ShareGroup(groupUid, null)));

        assertTrue(offered(fellow));
        assertEquals(List.of(groupUid), via(fellow));
        assertFalse(offered(outsider));
        assertFalse(offered(excluded));
        var share = service.findForInventory(owner.id(), inventoryId).orElseThrow();
        assertEquals(List.of(new ShareGroup(groupUid, ShareGrant.GRANT)), service.findGroupTargets(share.id()));

        groups.join(groupUid, owner, later);
        assertTrue(offered(later));
        groups.leave(groupUid, fellow);
        assertFalse(offered(fellow));
    }

    @Test
    void theRulesReachOnlyTheOwnersPairsWhenOtherMembersLiveHereToo() {
        var fellow = station("Mitglied");
        var neighbour = station("Nachbar");
        var groupUid = groups.groupOf(owner, fellow, neighbour);
        service.setInventoryShare(
                owner.id(),
                inventoryId,
                ShareScope.SPECIFIC,
                ShareGrant.GRANT,
                List.of(),
                List.of(new ShareGroup(groupUid, null)));

        var held = service.findHeldGroupTargets(owner.id()).stream()
                .map(InventoryShareRepository.HeldGroupTarget::partnerId)
                .sorted()
                .toList();
        assertEquals(
                List.of(groups.pair(owner, fellow), groups.pair(owner, neighbour)).stream()
                        .sorted()
                        .toList(),
                held);
    }

    @Test
    void aNamedPartnerFollowsTheRuleBeforeItsGroup() {
        var withheld = station("Ohne Funk");
        var fellow = station("Mit Funk");
        var groupUid = groups.groupOf(owner, withheld, fellow);

        service.setInventoryShare(
                owner.id(),
                inventoryId,
                ShareScope.SPECIFIC,
                ShareGrant.WITHHOLD,
                List.of(groups.pair(owner, withheld)),
                List.of(new ShareGroup(groupUid, ShareGrant.GRANT)));

        assertFalse(offered(withheld), "named, so the rule's own holding back counts");
        assertTrue(offered(fellow));
    }

    @Test
    void betweenTwoGroupsTheOfferWins() {
        var both = station("In beiden");
        var onlyWithholding = station("Nur zurückhaltend");
        var withholding = groups.groupOf(owner, both, onlyWithholding);
        var offering = groups.groupOf(owner, both);

        service.applyAll(
                owner.id(),
                List.of(new ShareChange(
                        ShareLevel.INVENTORY,
                        inventoryId,
                        ShareGrant.GRANT,
                        ShareScope.SPECIFIC,
                        List.of(),
                        List.of(new ShareGroup(withholding, ShareGrant.WITHHOLD), new ShareGroup(offering, null)))));

        assertTrue(offered(both));
        assertEquals(List.of(offering), via(both), "a group that holds the gear back is no way it came");
        assertFalse(offered(onlyWithholding));
    }

    @Test
    void aGroupHoldsOnePieceBackFromAnOfferToEveryPartner() {
        var fellow = station("Mitglied");
        var outsider = station("Außen");
        federation.acceptInvite(outsider.id(), owner.id(), federation.ensureStationKey(owner.id()), null, null);
        var groupUid = groups.groupOf(owner, fellow);
        service.setInventoryShare(owner.id(), inventoryId, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());

        service.setItemShare(
                owner.id(),
                radioId,
                ShareScope.SPECIFIC,
                ShareGrant.GRANT,
                List.of(groups.pair(owner, outsider)),
                List.of(new ShareGroup(groupUid, ShareGrant.WITHHOLD)));

        assertFalse(offered(fellow));
        assertTrue(offered(outsider));
        assertEquals(List.of(), via(outsider));
    }

    @Test
    void aRuleForEveryPartnerKeepsNoGroupsAndForeignGroupsAreRefused() {
        var fellow = station("Mitglied");
        var stranger = station("Fremd");
        var groupUid = groups.groupOf(owner, fellow);
        var foreign = groups.groupOf(stranger);

        var share = service.setInventoryShare(
                owner.id(),
                inventoryId,
                ShareScope.ALL_PARTNERS,
                ShareGrant.GRANT,
                List.of(),
                List.of(new ShareGroup(groupUid, null)));
        assertTrue(service.findGroupTargets(share.id()).isEmpty());
        assertEquals(List.of(), via(fellow));

        var refusal = assertThrows(
                RefusalResponse.class,
                () -> service.setInventoryShare(
                        owner.id(),
                        inventoryId,
                        ShareScope.SPECIFIC,
                        ShareGrant.GRANT,
                        List.of(),
                        List.of(new ShareGroup(foreign, null))));
        assertEquals(FederationRefusal.SHARE_GROUP_NOT_JOINED, refusal.refusal());
    }

    @Test
    void theReachOfARuleIsDecidedNamedFirstThenByTheOfferingGroupsAndCarriesOnlyThoseOffered() {
        var uid = UUID.randomUUID();
        var other = UUID.randomUUID();
        var specific = new InventoryShare(
                1, 1, 1, null, null, ShareScope.SPECIFIC, ShareGrant.WITHHOLD, LendingAudience.PARTNERS);
        var offering = new InventoryGroupTarget(1, 1, uid, ShareGrant.GRANT);
        var withholding = new InventoryGroupTarget(1, 2, other, ShareGrant.WITHHOLD);

        assertEquals(
                new SharePolicy.Reach(ShareGrant.WITHHOLD, List.of(uid)),
                SharePolicy.Reach.of(specific, true, List.of(offering)));
        assertEquals(
                new SharePolicy.Reach(ShareGrant.WITHHOLD, List.of()),
                SharePolicy.Reach.of(specific, true, List.of(withholding)));
        assertEquals(
                new SharePolicy.Reach(ShareGrant.GRANT, List.of(uid)),
                SharePolicy.Reach.of(specific, false, List.of(withholding, offering)));
        assertEquals(
                new SharePolicy.Reach(ShareGrant.WITHHOLD, List.of()),
                SharePolicy.Reach.of(specific, false, List.of(withholding)));
        assertEquals(SharePolicy.Reach.with(ShareGrant.WITHHOLD), SharePolicy.Reach.of(specific, true, List.of()));
        assertEquals(SharePolicy.Reach.NONE, SharePolicy.Reach.of(specific, false, List.of()));
    }
}
