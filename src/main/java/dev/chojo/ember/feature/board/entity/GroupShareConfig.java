/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.board.entity;

import dev.chojo.ember.api.auth.StationUserType;

/**
 * A federation group to share a board with, by its local id, with the access it gets.
 *
 * @param groupId          the local id of the group
 * @param shareMode        whether the group's members read the board or also work on it
 * @param requiredUserType the user type a member of a group station needs to see the board
 */
public record GroupShareConfig(int groupId, BoardShareMode shareMode, StationUserType requiredUserType) {}
