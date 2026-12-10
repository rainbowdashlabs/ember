/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

/**
 * Who a station lends to. Each level has share rules of its own, set independently: sharing the tent
 * with the public shares it neither with partner stations nor with members.
 */
public enum LendingAudience {
    /** Partner stations, through the federation. Only this level names single partners or groups. */
    PARTNERS,
    /** The station's own members. */
    MEMBERS,
    /** Anybody, as guests on the station's public pages. */
    PUBLIC
}
