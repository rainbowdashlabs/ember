/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.text.Collator;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Names of members as a page open to anyone holding its link or code lists them: the first name with the initial of
 * the surname, and the full name where two would read the same.
 */
@Singleton
public class PublicMemberNames {
    private final MemberNameResolver names;

    @Inject
    public PublicMemberNames(MemberNameResolver names) {
        this.names = names;
    }

    /**
     * The shown name of every member given, in name order.
     *
     * @param memberIds the members to name
     * @return each member's shown name, ordered by it
     */
    public Map<Integer, String> of(Collection<Integer> memberIds) {
        var shortNames = new HashMap<Integer, String>();
        var shortCount = new HashMap<String, Integer>();
        for (int memberId : memberIds) {
            var shortName = shortName(names.parts(memberId), memberId);
            shortNames.put(memberId, shortName);
            shortCount.merge(shortName, 1, Integer::sum);
        }
        var collator = Collator.getInstance(Locale.GERMAN);
        var shown = new HashMap<Integer, String>();
        shortNames.forEach((memberId, shortName) -> shown.put(
                memberId, shortCount.getOrDefault(shortName, 0) > 1 ? fullName(memberId, shortName) : shortName));
        var ordered = new LinkedHashMap<Integer, String>();
        shown.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(collator))
                .forEach(entry -> ordered.put(entry.getKey(), entry.getValue()));
        return ordered;
    }

    private String shortName(NameParts parts, int memberId) {
        var first = parts.firstName();
        var last = parts.lastName();
        if (first == null || first.isBlank()) return fullName(memberId, "?");
        if (last == null || last.isBlank()) return first.strip();
        return first.strip() + " " + last.strip().charAt(0) + ".";
    }

    private String fullName(int memberId, String fallback) {
        var official = names.official(memberId);
        return official == null || official.isBlank() ? fallback : official;
    }
}
