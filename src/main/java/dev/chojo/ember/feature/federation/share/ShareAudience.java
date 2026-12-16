/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.share;

import dev.chojo.ember.feature.federation.entity.ShareScope;

import java.util.List;
import java.util.UUID;

/**
 * Who one shared item reaches, as a station's own sharing screens show it.
 *
 * @param itemId     the shared item, such as a quiz catalog or a test protocol
 * @param scope      every partner, or the partners and groups named
 * @param partnerIds the partners named, empty for every partner
 * @param groupUids  the federation groups named, empty for every partner
 */
public record ShareAudience(int itemId, ShareScope scope, List<Integer> partnerIds, List<UUID> groupUids) {}
