/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.board.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.api.auth.StationUserType;

import java.util.UUID;

/**
 * A federation group a board is shared with, with the access the group's member stations get.
 *
 * @param shareId          the board share
 * @param groupUid         the group
 * @param shareMode        whether the members read the board or also work on it
 * @param requiredUserType the user type a member of a group station needs to see the board
 */
public record FederationBoardShareGroupTarget(
        int shareId, UUID groupUid, BoardShareMode shareMode, StationUserType requiredUserType) {

    public static RowMapping<FederationBoardShareGroupTarget> map() {
        return row -> new FederationBoardShareGroupTarget(
                row.getInt("share_id"),
                row.get("uid", StandardValueConverter.UUID_STRING),
                row.getEnum("share_mode", BoardShareMode.class),
                row.getEnum("required_user_type", StationUserType.class));
    }
}
