/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.members.entity.ProfileFieldScope;

import java.util.HashSet;
import java.util.Set;

/**
 * Which profile fields a reader may see outside the member screens, worked out from what they may do.
 *
 * <p>Screens other rights open, such as an appointment's sign-up table or the attendance check, are used by
 * people who may not read the register. What they see of a profile follows from the kinds of member a field is
 * asked of. On the member screens the right to read the register opens every field instead, as
 * {@link FieldAccess} decides.
 */
public final class ProfileFieldScopes {

    /**
     * The permissions that make somebody part of the team, as opposed to a member or a guardian.
     */
    private static final Set<StationPermission> TEAM_PERMISSIONS = Set.of(
            StationPermission.STATION_ADMINISTRATOR,
            StationPermission.ATTENDANCE_MANAGER,
            StationPermission.INVENTORY_MANAGER,
            StationPermission.EVENT_MANAGER,
            StationPermission.MEMBER_MANAGER);

    private ProfileFieldScopes() {}

    /**
     * The kinds of member a reader holding these permissions may read the questions of.
     *
     * <p>A group is never among them: a question put to a group is answered by who is in that group
     * and not by what anybody may do, so it is decided elsewhere.
     *
     * @param permissions the reader's permissions, already expanded
     * @return the kinds of member whose questions they may read
     */
    public static Set<ProfileFieldScope> readableBy(Set<StationPermission> permissions) {
        var scopes = new HashSet<ProfileFieldScope>();
        if (permissions.contains(StationPermission.USER)) scopes.add(ProfileFieldScope.MEMBER);
        if (permissions.contains(StationPermission.MEMBER_GUARDIAN)) scopes.add(ProfileFieldScope.GUARDIAN);
        if (permissions.stream().anyMatch(TEAM_PERMISSIONS::contains)) scopes.add(ProfileFieldScope.TEAM);
        if (permissions.contains(StationPermission.STATION_ADMINISTRATOR)) scopes.add(ProfileFieldScope.MANAGER);
        return scopes;
    }
}
