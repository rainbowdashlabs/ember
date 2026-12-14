/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** Questions change places within their section only, and one seed always draws the same order. */
class SectionShuffleTest {
    private record Entry(int id, Integer section) {}

    private static final List<Entry> ENTRIES =
            IntStream.range(0, 30).mapToObj(i -> new Entry(i, sectionOf(i))).toList();

    private static Integer sectionOf(int index) {
        if (index < 10) return 1;
        return index < 20 ? 2 : null;
    }

    @Test
    void sectionsKeepTheirOrderAndTheirQuestions() {
        var shuffled = SectionShuffle.within(ENTRIES, Entry::section, new Random(7));

        assertEquals(
                ENTRIES.stream().map(Entry::section).toList(),
                shuffled.stream().map(Entry::section).toList());
        assertEquals(
                ENTRIES.stream().map(Entry::id).sorted().toList(),
                shuffled.stream().map(Entry::id).sorted().toList());
        assertNotEquals(ENTRIES, shuffled);
    }

    @Test
    void oneSeedDrawsOneOrderAndAnotherSeedAnother() {
        assertEquals(
                SectionShuffle.within(ENTRIES, Entry::section, new Random(7)),
                SectionShuffle.within(ENTRIES, Entry::section, new Random(7)));
        assertNotEquals(
                SectionShuffle.within(ENTRIES, Entry::section, new Random(7)),
                SectionShuffle.within(ENTRIES, Entry::section, new Random(8)));
    }
}
