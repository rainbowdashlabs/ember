/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.api.MemberIdentity;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.util.Json;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import tools.jackson.core.type.TypeReference;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.slf4j.LoggerFactory.getLogger;

/**
 * A station member with all associated data (roles, groups, tags, profile values) aggregated
 * from a single SQL query. Used by the rich member list endpoint to avoid N+1 queries.
 *
 * @param id                   the station member identifier
 * @param stationId            the station this member belongs to
 * @param uid                  the stable UUID for federation identity
 * @param accountId            the linked account identifier, or null for decoupled former members
 * @param name                 the display name (from account first/last name or display_name fallback)
 * @param email                the account email address, null for a reader who may only list members
 * @param accountSetupPending  {@code true} when nobody has yet made the linked account theirs: no password of
 *                             their own choosing and no sign-in. Flagged in the member list so managers can
 *                             chase the recipient or resend the setup mail
 * @param setupMailExpiresAt   when the most recent password-setup link expires, or null when none was sent
 * @param mailReaches          who a letter about this member actually arrives at: their own address
 *                             where it is a real one, or a guardian's where it is not. The member list offers to
 *                             send the setup mail only where it does, because sending it otherwise cannot work.
 *                             Null for a reader who may only list members
 * @param former               whether this member has been marked as a former member
 * @param userType             the station user type (e.g. MEMBER, TEAM, MANAGER)
 * @param roles                the list of role names assigned to this member
 * @param groups               the list of groups this member belongs to
 * @param tags                 the list of tags assigned to this member
 * @param profileValues        a map of field ID to field value for profile fields
 * @param profileComplete      whether the member has answered every question their profile requires of them,
 *                             which the list marks beside their name when they have not
 * @param identity             who the member is across stations; read bare from the row and given its display
 *                             details before it is sent
 */
public record RichMember(
        int id,
        int stationId,
        UUID uid,
        @Nullable Integer accountId,
        String name,
        String firstName,
        String lastName,
        /** The name this station calls them by, so a screen can show and change it. */
        @Nullable String nickname,
        @Nullable String email,
        boolean accountSetupPending,
        @Nullable Instant setupMailExpiresAt,
        @Nullable MailReaches mailReaches,
        boolean former,
        StationUserType userType,
        @Nullable LocalDate joinDate,
        List<String> roles,
        List<GroupEntry> groups,
        List<TagEntry> tags,
        Map<String, Object> profileValues,
        boolean profileComplete,
        MemberIdentity identity) {

    private static final Logger log = getLogger(RichMember.class);
    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {};
    private static final TypeReference<List<GroupEntry>> GROUP_LIST = new TypeReference<>() {};
    private static final TypeReference<List<TagEntry>> TAG_LIST = new TypeReference<>() {};
    private static final TypeReference<Map<String, Object>> STRING_MAP = new TypeReference<>() {};

    /**
     * Creates a row mapping for database result set conversion.
     */
    public static RowMapping<RichMember> map() {
        return row -> {
            UUID uid = row.get("uid", StandardValueConverter.UUID_STRING);
            return new RichMember(
                    row.getInt("id"),
                    row.getInt("station_id"),
                    uid,
                    row.getObject("account_id", Integer.class),
                    row.getString("name"),
                    row.getString("first_name"),
                    row.getString("last_name"),
                    row.getString("nickname"),
                    row.getString("email"),
                    row.getBoolean("account_setup_pending"),
                    row.get("setup_mail_expires_at", StandardValueConverter.INSTANT_TIMESTAMP),
                    row.getEnum("mail_reaches", MailReaches.class),
                    row.getBoolean("former"),
                    row.getEnum("user_type", StationUserType.class),
                    row.getObject("join_date", LocalDate.class),
                    parseJson(row.getString("roles"), STRING_LIST, List.of()),
                    parseJson(row.getString("groups"), GROUP_LIST, List.of()),
                    parseJson(row.getString("tags"), TAG_LIST, List.of()),
                    parseJson(row.getString("profile_values"), STRING_MAP, Map.of()),
                    row.getBoolean("profile_complete"),
                    new MemberIdentity(row.get("station_uid", StandardValueConverter.UUID_STRING), uid));
        };
    }

    private static <T> T parseJson(String json, TypeReference<T> type, T fallback) {
        if (json == null || json.isBlank()) return fallback;
        try {
            return Json.MAPPER.readValue(json, type);
        } catch (Exception e) {
            log.warn("Failed to parse JSON column: {}", json, e);
            return fallback;
        }
    }

    /**
     * The same member carrying only the answers the reader may read.
     *
     * <p>The row is read whole, because reading every answer once is what makes one query out of
     * hundreds. What a reader may see is a different question, and it is answered here rather than on
     * the screen: a screen that draws the right columns out of a response holding the wrong ones has
     * still sent them, and anybody can read a response.
     *
     * @param readableFieldIds the questions this reader may read, by id
     */
    public RichMember withReadableValues(Set<Integer> readableFieldIds) {
        var kept = new LinkedHashMap<String, Object>();
        for (var entry : profileValues.entrySet()) {
            try {
                if (readableFieldIds.contains(Integer.valueOf(entry.getKey()))) {
                    kept.put(entry.getKey(), entry.getValue());
                }
            } catch (NumberFormatException e) {
                log.warn("A profile answer is filed under something that is not a question: {}", entry.getKey());
            }
        }
        return new RichMember(
                id,
                stationId,
                uid,
                accountId,
                name,
                firstName,
                lastName,
                nickname,
                email,
                accountSetupPending,
                setupMailExpiresAt,
                mailReaches,
                former,
                userType,
                joinDate,
                roles,
                groups,
                tags,
                kept,
                profileComplete,
                identity);
    }

    /**
     * A group entry with id and name.
     */
    public RichMember withIdentity(MemberIdentity identity) {
        return new RichMember(
                id,
                stationId,
                uid,
                accountId,
                name,
                firstName,
                lastName,
                nickname,
                email,
                accountSetupPending,
                setupMailExpiresAt,
                mailReaches,
                former,
                userType,
                joinDate,
                roles,
                groups,
                tags,
                profileValues,
                profileComplete,
                identity);
    }

    /**
     * The same member as a reader who may only list members sees them: who they are, their groups and
     * their public tags, and nothing of the register behind them.
     *
     * <p>The answers are left as they are, because which of them a reader reaches is decided with the
     * fields, by {@link #withReadableValues(Set)}.
     *
     * @return this member without email, account state, whom mail reaches, join date, permissions, private tags
     *         and whether their profile is complete, which hints at answers the reader does not reach
     */
    public RichMember listedOnly() {
        return new RichMember(
                id,
                stationId,
                uid,
                accountId,
                name,
                firstName,
                lastName,
                nickname,
                null,
                false,
                null,
                null,
                former,
                userType,
                null,
                List.of(),
                groups,
                tags.stream().filter(tag -> !tag.visibility().restricted()).toList(),
                profileValues,
                true,
                identity);
    }

    public record GroupEntry(int id, String name) {}

    /**
     * A tag entry with id, name and who sees it.
     */
    public record TagEntry(int id, String name, TagVisibility visibility) {}
}
