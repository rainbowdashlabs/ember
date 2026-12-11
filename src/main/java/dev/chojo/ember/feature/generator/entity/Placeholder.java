/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * One value a template can name, as the catalogue offers it.
 *
 * @param key       the stable key a template writes as {@code {{key}}}
 * @param label     what the editor shows for it, in the station's language
 * @param category  whom or what it is about, the first step the picker offers it under
 * @param path      the steps the picker offers it under in the station's language, from the word of its
 *                  category to its own name there. The name can be shorter than the label, because the
 *                  steps before it already show the rest: "Vorname" under "Erziehungsberechtigte 1"
 * @param informal  whether only informal templates may use it, which is the case for the name a member
 *                  is called by: a legal document names people by their official names
 * @param eventOnly whether it has a value only where a document is generated for an appointment
 * @param dateKind  what kind of date it holds, which decides the formats it can print in, or null where
 *                  it holds no date and takes no format
 * @param values    the texts it can fill in, exactly as a filled text holds them, where it holds one of a
 *                  fixed set: the answers of a choice or a gender question. Empty for every other value,
 *                  which can fill in anything
 * @param offered   whether the picker offers it; an older key a template may still hold, such as
 *                  {@code pronoun.subject} for {@code member.pronoun.subject}, is known and labelled but not
 *                  offered
 */
public record Placeholder(
        String key,
        String label,
        PlaceholderCategory category,
        List<String> path,
        boolean informal,
        boolean eventOnly,
        @Nullable DateKind dateKind,
        List<String> values,
        boolean offered) {

    /**
     * A placeholder the picker offers.
     *
     * @param key       the stable key a template writes as {@code {{key}}}
     * @param label     what the editor shows for it
     * @param category  whom or what it is about
     * @param path      the steps the picker offers it under
     * @param informal  whether only informal templates may use it
     * @param eventOnly whether it has a value only where a document is generated for an appointment
     * @param dateKind  what kind of date it holds, or null where it holds no date
     * @param values    the texts it can fill in, where it holds one of a fixed set
     */
    public Placeholder(
            String key,
            String label,
            PlaceholderCategory category,
            List<String> path,
            boolean informal,
            boolean eventOnly,
            @Nullable DateKind dateKind,
            List<String> values) {
        this(key, label, category, path, informal, eventOnly, dateKind, values, true);
    }

    /**
     * A placeholder that can fill in any text.
     *
     * @param key       the stable key a template writes as {@code {{key}}}
     * @param label     what the editor shows for it
     * @param category  whom or what it is about
     * @param path      the steps the picker offers it under
     * @param informal  whether only informal templates may use it
     * @param eventOnly whether it has a value only where a document is generated for an appointment
     * @param dateKind  what kind of date it holds, or null where it holds no date
     */
    public Placeholder(
            String key,
            String label,
            PlaceholderCategory category,
            List<String> path,
            boolean informal,
            boolean eventOnly,
            @Nullable DateKind dateKind) {
        this(key, label, category, path, informal, eventOnly, dateKind, List.of(), true);
    }

    /**
     * @param shown the words the editor shows for it from now on
     * @return the same placeholder under other words
     */
    public Placeholder withLabel(String shown) {
        return new Placeholder(key, shown, category, path, informal, eventOnly, dateKind, values, offered);
    }

    /** @return the same value, known and labelled but not offered, such as a guardian's where nobody has one */
    public Placeholder notOffered() {
        return new Placeholder(key, label, category, path, informal, eventOnly, dateKind, values, false);
    }

    /**
     * @param older a key templates wrote for the same value before
     * @return the same value under the older key, known and labelled but no longer offered
     */
    public Placeholder underOlderKey(String older) {
        return new Placeholder(older, label, category, path, informal, eventOnly, dateKind, values, false);
    }
}
