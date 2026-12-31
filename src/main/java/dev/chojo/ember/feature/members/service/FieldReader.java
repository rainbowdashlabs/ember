/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;

import java.util.Set;

/**
 * Somebody reading other members' profile answers, and from where.
 *
 * <p>Where decides what opens the answers. On the member screens the right to read the register opens all of
 * them, and nothing else does. A screen other rights open, such as an appointment's sign-up table, shows the
 * answers the reader's role opens.
 * The fields a reader's groups look after are open everywhere.
 *
 * @param stationId     the station read at
 * @param memberId      the reader's own membership there
 * @param permissions   the reader's permissions, expanded
 * @param memberScreens whether the answers are read on the member screens
 */
public record FieldReader(int stationId, int memberId, Set<StationPermission> permissions, boolean memberScreens) {

    /**
     * The reader of a member screen.
     *
     * @param session the reader
     * @return the reader on the member screens
     */
    public static FieldReader onMemberScreens(StationSession session) {
        return new FieldReader(
                session.stationId(), session.member().id(), session.user().permissions(), true);
    }

    /**
     * The reader of a screen other rights open.
     *
     * @param session the reader
     * @return the reader elsewhere
     */
    public static FieldReader elsewhere(StationSession session) {
        return new FieldReader(
                session.stationId(), session.member().id(), session.user().permissions(), false);
    }

    /**
     * Whether the reader holds a permission.
     *
     * @param permission the permission
     * @return whether it is among theirs
     */
    public boolean holds(StationPermission permission) {
        return permissions.contains(permission);
    }
}
