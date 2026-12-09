/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import dev.chojo.ember.feature.federation.entity.FederationContract;

/**
 * The asked station's confirmation of a group pair.
 *
 * @param contract  the federation contract its instance speaks
 * @param signature its signature over the request it answers and this contract, under the key the roster holds
 *     for it
 */
public record PairConfirmed(FederationContract contract, String signature) {}
