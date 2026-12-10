/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

/**
 * The new host's word that it took a group over.
 *
 * @param signature the new host station's signature over the group and the version it took it at
 */
public record TransferTaken(String signature) {}
