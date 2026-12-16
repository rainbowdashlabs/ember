/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

/**
 * A host handing a group to a manager station of another instance.
 *
 * @param state  everything the host keeps of the group
 * @param roster the roster that hands it over, sealed by the host it leaves
 */
public record GroupTransfer(HostedGroupState state, SignedRoster roster) {}
