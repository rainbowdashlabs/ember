/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

/**
 * A member's word that it moved to another instance.
 *
 * @param baseUrl where its instance is reached now
 */
public record AnnouncePayload(String baseUrl) {}
