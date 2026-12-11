/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.feature.members.entity.StationMember;

/**
 * What a reader who may only list members reaches of one member.
 *
 * <p>The list shows who is a member today. Somebody who has left belongs to the register, which is
 * {@link StationPermission#MEMBER_READ}, so a list-only reader finds them neither in the list nor by
 * their id.
 */
public final class MemberListGuards {

    private MemberListGuards() {}

    /**
     * Refuses a former member to a reader who may not read the register, as if they were not there.
     *
     * @param session the reader
     * @param member  the member asked about, already known to be of the reader's station
     */
    public static void requireListed(StationSession session, StationMember member) {
        if (member.former() && !session.hasPermission(StationPermission.MEMBER_READ)) {
            throw GeneralRefusal.NOT_HERE_OR_NOT_YOURS.raise();
        }
    }
}
