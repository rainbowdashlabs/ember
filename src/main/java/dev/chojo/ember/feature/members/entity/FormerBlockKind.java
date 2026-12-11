/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

/** Why a member cannot be marked former yet. */
public enum FormerBlockKind {
    /** They already are a former member. */
    ALREADY_FORMER,
    /** They still hold pieces of the inventory, which have to come back first. */
    INVENTORY,
    /** They look after other members or run the station, which has to be handed on first. */
    ROLE
}
