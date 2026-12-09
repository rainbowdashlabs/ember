/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

/**
 * A roster as it travels: the exact text the host signed, and its signature.
 *
 * @param payload   the roster as JSON
 * @param signature the host station's signature over it
 */
public record SignedRoster(String payload, String signature) {}
