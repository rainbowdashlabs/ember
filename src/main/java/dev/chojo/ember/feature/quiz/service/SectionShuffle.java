/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.Function;

/**
 * Shuffles the questions of a test within their sections. The sections keep the order they come in, so a test
 * built in parts still reads part by part, and only the questions of one part change places among themselves.
 */
final class SectionShuffle {
    private SectionShuffle() {}

    /**
     * The entries shuffled within their sections, the sections in the order of their first entry.
     *
     * @param entries   the questions in their places
     * @param sectionOf the section of an entry, null for one without a section, which counts as a section of its own
     * @param random    what the entries of each section are shuffled with
     */
    static <T> List<T> within(List<T> entries, Function<T, @Nullable Integer> sectionOf, Random random) {
        var sections = new LinkedHashMap<Integer, List<T>>();
        var withoutSection = new ArrayList<T>();
        for (var entry : entries) {
            var section = sectionOf.apply(entry);
            if (section == null) withoutSection.add(entry);
            else sections.computeIfAbsent(section, key -> new ArrayList<>()).add(entry);
        }
        var ordered = new ArrayList<T>(entries.size());
        boolean withoutSectionPlaced = false;
        var seen = new HashSet<Integer>();
        for (var entry : entries) {
            var section = sectionOf.apply(entry);
            if (section == null) {
                if (withoutSectionPlaced) continue;
                withoutSectionPlaced = true;
                ordered.addAll(shuffled(withoutSection, random));
            } else if (seen.add(section)) {
                ordered.addAll(shuffled(Objects.requireNonNull(sections.get(section)), random));
            }
        }
        return ordered;
    }

    private static <T> List<T> shuffled(List<T> list, Random random) {
        var copy = new ArrayList<>(list);
        Collections.shuffle(copy, random);
        return copy;
    }
}
