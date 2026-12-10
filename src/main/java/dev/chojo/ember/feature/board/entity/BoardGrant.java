/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.board.entity;

import dev.chojo.ember.api.auth.StationUserType;

/**
 * One grant a shared board gives the members of a partner station: an access mode for the members of one user
 * type, or for every member.
 *
 * @param shareMode        whether the members it admits read the board or also work on it
 * @param requiredUserType the user type a member needs to be admitted; MEMBER admits everybody
 */
public record BoardGrant(BoardShareMode shareMode, StationUserType requiredUserType) {

    /**
     * Whether this grant admits a member of the given user type.
     *
     * @param userType the member's user type
     * @return true where the grant is for everybody or for that user type
     */
    public boolean admits(StationUserType userType) {
        return requiredUserType == StationUserType.MEMBER || requiredUserType == userType;
    }
}
