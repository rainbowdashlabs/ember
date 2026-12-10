/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.service;

import dev.chojo.ember.util.CodeSegments;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * The codes a federation group is joined by: {@code ember-group-B64(uid)-B64(host)} to ask, and the same with
 * an invite token appended to join at once.
 */
public final class GroupCodes {
    private static final String PREFIX = "ember-group-";

    private GroupCodes() {}

    /**
     * The code a station enters to ask to join a group.
     *
     * @param groupUid the group
     * @param host     the host and port of the instance hosting it
     * @return the group code
     */
    public static String groupCode(UUID groupUid, String host) {
        return PREFIX + CodeSegments.encode(groupUid.toString()) + "-" + CodeSegments.encode(host);
    }

    /**
     * The code a station enters to join a group at once.
     *
     * @param groupUid the group
     * @param host     the host and port of the instance hosting it
     * @param token    the invite token
     * @return the invite code
     */
    public static String inviteCode(UUID groupUid, String host, String token) {
        return groupCode(groupUid, host) + "-" + token;
    }

    /**
     * Reads a group or invite code.
     *
     * @param code what the station entered
     * @return its parts, or empty when it is no group code
     */
    public static Optional<Parts> parse(String code) {
        String trimmed = code.trim();
        if (!trimmed.startsWith(PREFIX)) return Optional.empty();
        String[] segments = trimmed.substring(PREFIX.length()).split("-", 3);
        if (segments.length < 2) return Optional.empty();
        try {
            UUID uid = UUID.fromString(CodeSegments.decode(segments[0]));
            String host = CodeSegments.decode(segments[1]);
            if (host.isBlank()) return Optional.empty();
            String token = segments.length == 3 && !segments[2].isBlank() ? segments[2] : null;
            return Optional.of(new Parts(uid, host, token));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * What a group or invite code names.
     *
     * @param groupUid the group
     * @param host     the host and port of the instance hosting it
     * @param token    the invite token, or {@code null} for a plain group code
     */
    public record Parts(
            UUID groupUid, String host, @Nullable String token) {}
}
