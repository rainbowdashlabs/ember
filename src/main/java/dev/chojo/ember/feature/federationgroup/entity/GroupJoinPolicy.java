/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.entity;

/** Who may become a member of a federation group. */
public enum GroupJoinPolicy {
    /** A station with the group code or the discovery entry asks, and a manager answers. */
    REQUEST,
    /** Only an invite code admits a station. */
    INVITE
}
