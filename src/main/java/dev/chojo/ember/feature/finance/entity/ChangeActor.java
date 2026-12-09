/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import dev.chojo.ember.api.StationSession;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Who changes a station's finances, recorded with every change: a member of the station, a person of a partner
 * station as the partner reported them, or the system doing work on its own.
 */
public sealed interface ChangeActor {

    /**
     * The member who acts, as their own id, or null for a partner's person or the system. A booking records it as
     * whoever booked it.
     *
     * @return the member, or null
     */
    @Nullable
    Integer memberId();

    /**
     * The kind of actor as it is stored.
     *
     * @return the kind
     */
    ChangeActorKind kind();

    /**
     * The member a session belongs to.
     *
     * @param session the session
     * @return the member as actor
     */
    static ChangeActor of(StationSession session) {
        var member = session.member();
        return new Member(member.id(), member.displayName());
    }

    /**
     * The system doing work on its own, for sweeps, sign-ups following an appointment and the like.
     *
     * @param reason what the system does, for the log
     * @return the system as actor
     */
    static ChangeActor system(String reason) {
        return new Automatic(reason);
    }

    /**
     * A member of the station.
     *
     * @param id   the member
     * @param name the name they go by, as it is now
     */
    record Member(int id, String name) implements ChangeActor {
        @Override
        public Integer memberId() {
            return id;
        }

        @Override
        public ChangeActorKind kind() {
            return ChangeActorKind.MEMBER;
        }
    }

    /**
     * A person of a partner station, acting on what the partner shares.
     *
     * @param stationUid   the partner station
     * @param partnerName  the partner station's name as it is now
     * @param reportedName the person's name as the partner reported it
     */
    record Partner(UUID stationUid, String partnerName, String reportedName) implements ChangeActor {
        @Override
        public @Nullable Integer memberId() {
            return null;
        }

        @Override
        public ChangeActorKind kind() {
            return ChangeActorKind.PARTNER;
        }
    }

    /**
     * The system, doing work nobody started by hand.
     *
     * @param reason what it does
     */
    record Automatic(String reason) implements ChangeActor {
        @Override
        public @Nullable Integer memberId() {
            return null;
        }

        @Override
        public ChangeActorKind kind() {
            return ChangeActorKind.SYSTEM;
        }
    }
}
