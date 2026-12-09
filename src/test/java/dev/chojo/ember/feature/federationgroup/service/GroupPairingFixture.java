/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.feature.discovery.repository.DiscoveryBlocklistRepository;
import dev.chojo.ember.feature.discovery.repository.DiscoveryPeerRepository;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.PairRequestPeers;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.federationgroup.repository.FederationGroupRepository;
import dev.chojo.ember.feature.federationgroup.repository.GroupMembershipRepository;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.TestStationKeys;

/** The pairing of group members over the test database, for the tests of every package that needs it. */
public final class GroupPairingFixture {
    private GroupPairingFixture() {}

    /**
     * Pairing over the test database with the test station keys and an empty blocklist.
     *
     * @param stations the station storage
     * @return the pairing
     */
    public static GroupPairing over(StationRepository stations) {
        return new GroupPairing(
                new FederationRepository(),
                new FederationGroupRepository(),
                new GroupMembershipRepository(),
                stations,
                TestStationKeys.signer(),
                new PairRequestPeers(new DiscoveryPeerRepository(), new DiscoveryBlocklistRepository()),
                new ShareGroupTargets());
    }
}
