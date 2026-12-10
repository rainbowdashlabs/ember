/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.transport;

import org.jspecify.annotations.Nullable;

/**
 * What the host answers a call about a federation group with.
 *
 * @param roster   the group's roster after the call, sealed by the host, or {@code null} where the caller is no
 *     member
 * @param data     what the call asked for besides, as JSON, or {@code null}
 * @param handover the roster the previous host sealed when it handed the group over, or {@code null}: a member
 *     that still holds the previous host's key takes it first, and then the roster sealed by the current host
 */
public record GroupAnswer(
        @Nullable SignedRoster roster,
        @Nullable String data,
        @Nullable SignedRoster handover) {

    public GroupAnswer(@Nullable SignedRoster roster, @Nullable String data) {
        this(roster, data, null);
    }
}
