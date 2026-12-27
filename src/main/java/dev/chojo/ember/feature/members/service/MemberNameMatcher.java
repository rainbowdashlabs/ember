/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import org.jspecify.annotations.Nullable;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Finds the person a name in a list means, among the people of a station, however the name stands in
 * the list.
 *
 * <p>Both sides are normalised before they are compared: case does not count, an umlaut, its spelling
 * with an e and its bare letter are the same ({@code Müller}, {@code Mueller} and {@code Muller}), as
 * the mail import folds them, other accents are dropped, and punctuation separates words, so
 * {@code Müller, Hans} and {@code Hans Müller} are the same two words.
 * A person's words are their first name, their last name and the name they are called by.
 *
 * <p>Three levels of agreement, the best first:
 *
 * <ol>
 *   <li>{@link Level#EXACT}: the list holds exactly the person's first and last name, or the name
 *       they are called by and their last name, in any order.
 *   <li>{@link Level#PARTIAL}: every word of the list is the start of a different word of the person,
 *       and at least one is a whole word: {@code Müller}, {@code H. Müller}, {@code Joh Müller}. A single
 *       letter is an initial, two letters or more the start of the name.
 *   <li>{@link Level#CONTAINS}: the list holds the person's first and last name, or the name they are
 *       called by and their last name, and more besides: {@code Müller, Hans (JF)},
 *       {@code Hans Peter Müller}.
 * </ol>
 *
 * <p>The best level any person reaches decides. One person on it is the match; several are a choice
 * nobody but the reader can make.
 */
public final class MemberNameMatcher {
    private static final Pattern NOT_A_LETTER = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    private final List<Person> people;

    /**
     * @param candidates the people a name may mean
     */
    public MemberNameMatcher(Collection<Candidate> candidates) {
        this.people = candidates.stream().map(Person::of).toList();
    }

    /** How closely a name in a list agrees with a person. */
    public enum Level {
        EXACT,
        PARTIAL,
        CONTAINS
    }

    /**
     * Somebody a name may mean.
     *
     * @param memberId  the member
     * @param firstName their first name, or the whole name where it is not kept in parts
     * @param lastName  their last name, empty where the name is not kept in parts
     * @param nickname  the name they are called by, if any
     */
    public record Candidate(
            int memberId,
            String firstName,
            String lastName,
            @Nullable String nickname) {}

    /**
     * What a name in a list agrees with.
     *
     * @param level   the best level reached, or empty where nobody fits
     * @param members the members on that level, in the order the candidates were given
     */
    public record Result(Optional<Level> level, List<Integer> members) {
        static final Result NONE = new Result(Optional.empty(), List.of());

        /** The one member the name means, if it means exactly one. */
        public Optional<Integer> unique() {
            return members.size() == 1 ? Optional.of(members.getFirst()) : Optional.empty();
        }
    }

    /**
     * The members a name in a list may mean.
     *
     * @param name the name as it stands in the list, possibly spread over several cells and joined
     * @return the best level reached and the members on it
     */
    public Result match(String name) {
        var row = words(name);
        if (row.isEmpty()) return Result.NONE;
        for (var level : Level.values()) {
            var found = people.stream()
                    .filter(person -> person.reaches(level, row))
                    .map(Person::memberId)
                    .toList();
            if (!found.isEmpty()) return new Result(Optional.of(level), found);
        }
        return Result.NONE;
    }

    /**
     * A name as the words it is compared by.
     *
     * @param name the name
     * @return its normalised words, in order
     */
    public static List<String> words(@Nullable String name) {
        if (name == null) return List.of();
        String lower = Normalizer.normalize(name, Normalizer.Form.NFC)
                .toLowerCase(Locale.ROOT)
                .replace("ß", "ss")
                .replace('ä', 'a')
                .replace('ö', 'o')
                .replace('ü', 'u');
        String plain = MARKS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD))
                .replaceAll("")
                .replace("ae", "a")
                .replace("oe", "o")
                .replace("ue", "u");
        return Arrays.stream(NOT_A_LETTER.split(plain))
                .filter(word -> !word.isEmpty())
                .toList();
    }

    private record Person(int memberId, List<String> first, List<String> last, List<String> nickname) {
        static Person of(Candidate candidate) {
            return new Person(
                    candidate.memberId(),
                    words(candidate.firstName()),
                    words(candidate.lastName()),
                    words(candidate.nickname()));
        }

        boolean reaches(Level level, List<String> row) {
            return switch (level) {
                case EXACT -> sameWords(row, full()) || (!nickname.isEmpty() && sameWords(row, called()));
                case PARTIAL -> fitsDistinctly(row, every());
                case CONTAINS ->
                    (row.size() > full().size() && holds(row, full()))
                            || (!nickname.isEmpty() && row.size() > called().size() && holds(row, called()));
            };
        }

        private List<String> full() {
            return concat(first, last);
        }

        private List<String> called() {
            return concat(nickname, last);
        }

        private List<String> every() {
            return concat(concat(first, last), nickname);
        }

        private static List<String> concat(List<String> a, List<String> b) {
            var both = new ArrayList<>(a);
            both.addAll(b);
            return both;
        }
    }

    private static boolean sameWords(List<String> row, List<String> person) {
        return !person.isEmpty() && counts(row).equals(counts(person));
    }

    private static boolean holds(List<String> row, List<String> person) {
        if (person.isEmpty()) return false;
        var available = counts(row);
        for (var word : person) {
            int left = available.getOrDefault(word, 0);
            if (left == 0) return false;
            available.put(word, left - 1);
        }
        return true;
    }

    private static Map<String, Integer> counts(List<String> words) {
        var counts = new HashMap<String, Integer>();
        words.forEach(word -> counts.merge(word, 1, Integer::sum));
        return counts;
    }

    /**
     * Whether every word of the row starts a different word of the person, at least one of them whole.
     * Lists of names are a handful of words, so trying every assignment is cheap.
     */
    private static boolean fitsDistinctly(List<String> row, List<String> person) {
        if (row.size() > person.size()) return false;
        if (row.stream().noneMatch(person::contains)) return false;
        return assign(row, 0, person, new boolean[person.size()]);
    }

    private static boolean assign(List<String> row, int at, List<String> person, boolean[] taken) {
        if (at == row.size()) return true;
        for (int i = 0; i < person.size(); i++) {
            if (taken[i] || !person.get(i).startsWith(row.get(at))) continue;
            taken[i] = true;
            if (assign(row, at + 1, person, taken)) return true;
            taken[i] = false;
        }
        return false;
    }
}
