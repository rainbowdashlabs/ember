/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

import dev.chojo.ember.api.auth.StationPermission;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * Who saves profile answers, which decides which locks they pass.
 *
 * <p>A question can be locked twice. Its own lock means only that the member management writes the answer,
 * and the station's member management passes it the way the association's does. An association's
 * question can also be kept from the station altogether, a lock only the association passes.
 *
 * <p>Passing a question's own lock lets the management change answers a group's rule reads, which moves people in
 * or out of that group. Where the group grants permissions, the writer has to hold them, the same as for moving
 * people by hand, so the station's management brings the permissions it holds.
 *
 * @param management        whether they write as the member management, which passes a question's own lock
 * @param owningAssociation whether they are the association, which passes the lock it keeps against the station
 * @param held              the station permissions of the writer, expanded, empty for the association
 * @param editableFields    the station fields the writer writes only because a group of theirs looks after
 *                          them, passing each one's own lock; null where they write as the member, a guardian,
 *                          the management or the association. Any other answer from them is refused
 */
public record ProfileWriter(
        boolean management,
        boolean owningAssociation,
        Set<StationPermission> held,
        @Nullable Set<Integer> editableFields) {

    /**
     * Somebody at the member's station.
     *
     * @param management whether they write as the station's member management
     * @return the writer
     */
    public static ProfileWriter station(boolean management) {
        return new ProfileWriter(management, false, Set.of(), null);
    }

    /**
     * Somebody at the member's station, holding these permissions.
     *
     * @param management whether they write as the station's member management
     * @param held       their station permissions, expanded
     * @return the writer
     */
    public static ProfileWriter station(boolean management, Set<StationPermission> held) {
        return new ProfileWriter(management, false, Set.copyOf(held), null);
    }

    /**
     * The association the member's station belongs to, through somebody who manages its members.
     *
     * @return the writer
     */
    public static ProfileWriter association() {
        return new ProfileWriter(true, true, Set.of(), null);
    }

    /**
     * Somebody at the member's station who writes only the fields their groups look after.
     *
     * @param editableFields the station fields they write, each past its own lock
     * @param held           their station permissions, expanded
     * @return the writer
     */
    public static ProfileWriter caretaker(Set<Integer> editableFields, Set<StationPermission> held) {
        return new ProfileWriter(false, false, Set.copyOf(held), Set.copyOf(editableFields));
    }

    /**
     * Whether the writer writes only the fields their groups look after.
     *
     * @return {@code true} for a caretaker
     */
    public boolean looksAfterFieldsOnly() {
        return editableFields != null;
    }
}
