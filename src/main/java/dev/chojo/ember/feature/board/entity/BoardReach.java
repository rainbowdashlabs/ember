/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.board.entity;

import dev.chojo.ember.api.auth.StationUserType;

import java.util.List;
import java.util.UUID;

/**
 * How a shared board reaches one partner: the grants its members get, and the federation groups it reached the
 * partner through.
 *
 * <p>A target aimed at the partner directly is its only grant. Without one, every federation group the board targets that
 * holds the pair adds its grant, and the grants add up per person: a member sees the board where some grant
 * admits their user type, and works on it where some full grant does.
 *
 * @param grants    the grants, never empty
 * @param viaGroups the uids of the federation groups the board targets that hold the pair, also where the board
 *                  targets the partner directly
 */
public record BoardReach(List<BoardGrant> grants, List<UUID> viaGroups) {
    public BoardReach {
        grants = List.copyOf(grants);
        viaGroups = List.copyOf(viaGroups);
    }

    /**
     * The widest mode any grant gives, the access of the partner station as a whole.
     *
     * @return full where some grant is full, reading only otherwise
     */
    public BoardShareMode shareMode() {
        return grants.stream().anyMatch(grant -> grant.shareMode() == BoardShareMode.FULL)
                ? BoardShareMode.FULL
                : BoardShareMode.READ_ONLY;
    }

    /**
     * Whether a member of the given user type may see the board.
     *
     * @param userType the member's user type
     * @return true where some grant admits it
     */
    public boolean readableBy(StationUserType userType) {
        return grants.stream().anyMatch(grant -> grant.admits(userType));
    }

    /**
     * Whether a member of the given user type may work on the board.
     *
     * @param userType the member's user type
     * @return true where some full grant admits it
     */
    public boolean writableBy(StationUserType userType) {
        return grants.stream().anyMatch(grant -> grant.shareMode() == BoardShareMode.FULL && grant.admits(userType));
    }

    /**
     * The one user type a partner that reads a single grant is told: every member where some grant of the
     * widest mode admits everybody, otherwise the user type of the first grant of that mode.
     *
     * @return the user type
     */
    public StationUserType summaryUserType() {
        var widest = grants.stream()
                .filter(grant -> grant.shareMode() == shareMode())
                .toList();
        return widest.stream().anyMatch(grant -> grant.requiredUserType() == StationUserType.MEMBER)
                ? StationUserType.MEMBER
                : widest.getFirst().requiredUserType();
    }
}
