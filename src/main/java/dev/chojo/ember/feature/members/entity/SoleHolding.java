/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

import dev.chojo.ember.feature.restriction.RestrictionType;

/**
 * A role a member about to leave holds alone: the restricted thing that names nobody else once they are gone.
 *
 * @param type     the restriction naming the holders, such as the bookkeepers of an account
 * @param entityId what it restricts
 */
public record SoleHolding(RestrictionType type, int entityId) {}
