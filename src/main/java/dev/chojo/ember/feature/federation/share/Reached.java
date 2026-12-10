/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.share;

import java.util.List;
import java.util.UUID;

/**
 * A share that reaches one partner, with the federation groups it reaches that partner through.
 *
 * @param share     the share
 * @param viaGroups the uids of the groups the share is aimed at that hold the pair, also where the share
 *                  targets the partner directly; empty for a share for every partner
 * @param <T>       the kind of share
 */
public record Reached<T>(T share, List<UUID> viaGroups) {
    public Reached {
        viaGroups = List.copyOf(viaGroups);
    }
}
