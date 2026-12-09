/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Which accepted answers of an enumeration the pieces of a given answer name.
 *
 * <p>A piece is one filled field of the answer, read in order; a line break inside a field starts a further piece. A
 * piece may name several answers ("Erste Hilfe und Sofortmaßnahmen"). An answer is named when a piece holds it from
 * the start of a word, without regard to case and punctuation, or when a run of words of the piece comes close enough
 * to it by Jaro-Winkler similarity to forgive a typo. Only as many pieces as items are expected are read, so a long
 * list of guesses earns nothing beyond them. Every accepted answer counts once, wherever it stands.
 *
 * <p>The client marks answers with the same rules, in {@code enumerationMatch.ts}; both change together.
 *
 * @param named per piece, the indices of the accepted answers it names, in the order they stand in it
 * @param read  per piece, whether it was read, being among the expected number
 */
public record EnumerationMatch(List<List<Integer>> named, List<Boolean> read) {
    static final double SIMILARITY = 0.9;
    static final int FUZZY_MIN_LENGTH = 5;
    private static final Pattern PIECE_SEPARATOR = Pattern.compile("\\n");
    private static final Pattern NOT_A_WORD = Pattern.compile("[^\\p{L}\\p{N}]+");

    private record Hit(int piece, int position, int answer) {}

    /** The pieces of the fields given, in order: trimmed, empty ones left out. */
    public static List<String> pieces(List<String> lines) {
        var pieces = new ArrayList<String>();
        for (String line : lines) {
            for (String part : PIECE_SEPARATOR.split(line)) {
                if (!normalized(part).isEmpty()) pieces.add(part.strip());
            }
        }
        return pieces;
    }

    /**
     * Matches the pieces of the fields against the accepted answers.
     *
     * @param answers  the accepted answers
     * @param lines    the fields given
     * @param expected the number of items expected, the pieces read
     */
    public static EnumerationMatch of(List<String> answers, List<String> lines, int expected) {
        var accepted = answers.stream().map(EnumerationMatch::normalized).toList();
        var pieces = pieces(lines);
        var hits = new ArrayList<Hit>();
        var read = new ArrayList<Boolean>();
        for (int piece = 0; piece < pieces.size(); piece++) {
            read.add(piece < expected);
            if (piece >= expected) continue;
            String text = normalized(pieces.get(piece));
            for (int answer = 0; answer < accepted.size(); answer++) {
                int position = find(accepted.get(answer), text);
                if (position >= 0) hits.add(new Hit(piece, position, answer));
            }
        }
        hits.sort(Comparator.comparingInt(Hit::piece).thenComparingInt(Hit::position));

        var named = new ArrayList<List<Integer>>();
        for (int piece = 0; piece < pieces.size(); piece++) named.add(new ArrayList<>());
        var used = new boolean[accepted.size()];
        for (var hit : hits) {
            if (used[hit.answer()]) continue;
            used[hit.answer()] = true;
            named.get(hit.piece()).add(hit.answer());
        }
        return new EnumerationMatch(named, read);
    }

    /** The number of accepted answers named, each once. */
    public int right() {
        return named.stream().mapToInt(List::size).sum();
    }

    /** The weight of a piece marked right: the answers it names, at least one. */
    public int weightOf(int piece) {
        return piece < named.size() ? Math.max(1, named.get(piece).size()) : 1;
    }

    /**
     * Whether every expected answer is named and all of them in the order of the accepted answers, which earns the
     * points for the order.
     */
    public boolean inOrder(int expected) {
        var order = named.stream().flatMap(List::stream).toList();
        if (order.isEmpty() || order.size() < expected) return false;
        for (int i = 1; i < order.size(); i++) {
            if (order.get(i) < order.get(i - 1)) return false;
        }
        return true;
    }

    /** Lower case, every run of characters other than letters and digits one space. */
    static String normalized(String text) {
        return NOT_A_WORD.matcher(text.toLowerCase(Locale.ROOT)).replaceAll(" ").strip();
    }

    /** Where the answer starts in the piece, both normalized, or -1. */
    static int find(String answer, String piece) {
        if (answer.isEmpty()) return -1;
        for (int at = piece.indexOf(answer); at >= 0; at = piece.indexOf(answer, at + 1)) {
            if (at == 0 || piece.charAt(at - 1) == ' ') return at;
        }
        if (answer.length() < FUZZY_MIN_LENGTH) return -1;
        int size = answer.split(" ").length;
        var words = piece.split(" ");
        int offset = 0;
        for (int start = 0; start + size <= words.length; start++) {
            String window = String.join(" ", Arrays.asList(words).subList(start, start + size));
            if (jaroWinkler(answer, window) >= SIMILARITY) return offset;
            offset += words[start].length() + 1;
        }
        return -1;
    }

    /** The Jaro-Winkler similarity of two texts, from 0 (nothing alike) to 1 (equal). */
    static double jaroWinkler(String a, String b) {
        if (a.equals(b)) return 1;
        if (a.isEmpty() || b.isEmpty()) return 0;
        int range = Math.max(0, Math.max(a.length(), b.length()) / 2 - 1);
        var aMatched = new boolean[a.length()];
        var bMatched = new boolean[b.length()];
        int matches = 0;
        for (int i = 0; i < a.length(); i++) {
            for (int j = Math.max(0, i - range); j < Math.min(b.length(), i + range + 1); j++) {
                if (bMatched[j] || a.charAt(i) != b.charAt(j)) continue;
                aMatched[i] = true;
                bMatched[j] = true;
                matches++;
                break;
            }
        }
        if (matches == 0) return 0;
        int transpositions = 0;
        for (int i = 0, j = 0; i < a.length(); i++) {
            if (!aMatched[i]) continue;
            while (!bMatched[j]) j++;
            if (a.charAt(i) != b.charAt(j)) transpositions++;
            j++;
        }
        double m = matches;
        double jaro = (m / a.length() + m / b.length() + (m - transpositions / 2.0) / m) / 3;
        int prefix = 0;
        while (prefix < Math.min(4, Math.min(a.length(), b.length())) && a.charAt(prefix) == b.charAt(prefix)) {
            prefix++;
        }
        return jaro + prefix * 0.1 * (1 - jaro);
    }
}
