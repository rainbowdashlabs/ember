/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.entity;

import java.util.UUID;

/**
 * A federation group one lending rule is aimed at, with the grant the rule gives the members of that group.
 *
 * @param shareId  the lending rule, which fixes the inventory, kind or piece
 * @param groupId  the local id of the group
 * @param groupUid the group's uid
 * @param grant    whether the rule offers the gear to the group's members or holds it back from them
 */
public record InventoryGroupTarget(int shareId, int groupId, UUID groupUid, ShareGrant grant) {}
