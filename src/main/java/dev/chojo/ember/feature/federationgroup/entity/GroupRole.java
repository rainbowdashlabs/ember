/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.entity;

/** What a member station may do in a federation group. */
public enum GroupRole {
    /** Is paired with every other member and receives what is shared with the group. */
    MEMBER,
    /** Also answers requests, removes members, issues invites and changes the group. */
    MANAGER
}
