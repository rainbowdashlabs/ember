/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Replaces the mentions of members in a text by their initials, so the names of members never reach an AI vendor.
 * A mention is written {@code @[station/member:Name]}; mentions of groups and appointments are left as they are.
 */
public final class MentionInitials {
    private static final Pattern MEMBER_MENTION = Pattern.compile("@\\[([^/\\]]+)/([^:\\]]+):([^\\]]+)]");

    private MentionInitials() {}

    /**
     * The text with every member mention written as the member's initials.
     *
     * @param text the text, as stored
     * @return the text with {@code @[x/y:Anna Beispiel]} written as {@code A. B.}
     */
    public static String apply(String text) {
        return MEMBER_MENTION.matcher(text).replaceAll(match -> Matcher.quoteReplacement(initials(match.group(3))));
    }

    private static String initials(String name) {
        String initials = Arrays.stream(name.strip().split("\\s+"))
                .filter(part -> !part.isEmpty())
                .map(part -> part.codePoints()
                                .limit(1)
                                .mapToObj(Character::toString)
                                .collect(Collectors.joining())
                                .toUpperCase()
                        + ".")
                .collect(Collectors.joining(" "));
        return initials.isEmpty() ? "?" : initials;
    }
}
