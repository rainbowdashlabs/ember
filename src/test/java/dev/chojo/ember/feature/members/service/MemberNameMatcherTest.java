/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.feature.members.service.MemberNameMatcher.Candidate;
import dev.chojo.ember.feature.members.service.MemberNameMatcher.Level;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MemberNameMatcherTest {
    private static final Candidate HANS = new Candidate(1, "Hans", "Müller", null);
    private static final Candidate JOHANNES = new Candidate(2, "Johannes", "Müller", "Jo");
    private static final Candidate ERIKA = new Candidate(3, "Erika", "Mustermann-Groß", null);
    private static final Candidate WAITING = new Candidate(4, "Lena Marie Schulz", "", null);

    private final MemberNameMatcher matcher = new MemberNameMatcher(List.of(HANS, JOHANNES, ERIKA, WAITING));

    private void assertMatch(String name, Level level, Integer... members) {
        var result = matcher.match(name);
        assertEquals(Optional.of(level), result.level(), name);
        assertEquals(List.of(members), result.members(), name);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Hans Müller",
                "Müller, Hans",
                "MÜLLER HANS",
                " hans  mueller ",
                "Müller; Hans.",
                "Hans Muller",
                "Mu\u0308ller Hans"
            })
    void theWholeNameInAnyOrderAndSpellingIsExact(String name) {
        assertMatch(name, Level.EXACT, 1);
    }

    @Test
    void theNameSomebodyIsCalledByWithTheLastNameIsExact() {
        assertMatch("Jo Müller", Level.EXACT, 2);
    }

    @Test
    void aDoubleNameAndAnSzAreWordsLikeAnyOther() {
        assertMatch("Erika Mustermann-Gross", Level.EXACT, 3);
        assertMatch("Mustermann Groß, Érika", Level.EXACT, 3);
    }

    @Test
    void aNameKeptWholeMatchesItsWordsInAnyOrder() {
        assertMatch("Schulz, Lena Marie", Level.EXACT, 4);
        assertMatch("Lena Schulz", Level.PARTIAL, 4);
    }

    @Test
    void initialsAndTheStartOfANameArePartial() {
        assertMatch("H. Müller", Level.PARTIAL, 1);
        assertMatch("Joh Müller", Level.PARTIAL, 2);
        assertMatch("Erika M", Level.PARTIAL, 3);
    }

    @Test
    void aLastNameAloneMeansEveryoneWhoCarriesIt() {
        assertMatch("Müller", Level.PARTIAL, 1, 2);
        assertTrue(matcher.match("Müller").unique().isEmpty());
    }

    @Test
    void anInitialAloneMatchesNobody() {
        assertEquals(MemberNameMatcher.Result.NONE, matcher.match("M."));
    }

    @Test
    void aNameWithMoreBesidesContainsThePerson() {
        assertMatch("Müller, Hans (JF)", Level.CONTAINS, 1);
        assertMatch("Hans Peter Müller", Level.CONTAINS, 1);
    }

    @Test
    void theBestLevelDecidesEvenWhereAWorseOneFitsMore() {
        var nearly = new Candidate(5, "Hans", "Müllerschön", null);
        var withNearly = new MemberNameMatcher(List.of(nearly, HANS));

        assertEquals(List.of(1), withNearly.match("Hans Müller").members());
        assertEquals(Optional.of(1), withNearly.match("Hans Müller").unique());
        assertEquals(Optional.of(5), withNearly.match("H. Müllerschön").unique());
    }

    @Test
    void twoPeopleOfTheSameNameAreBothExactAndNeitherIsTheMatch() {
        var namesake = new Candidate(6, "Hans", "Müller", null);
        var result = new MemberNameMatcher(List.of(HANS, namesake)).match("Müller, Hans");

        assertEquals(Optional.of(Level.EXACT), result.level());
        assertEquals(List.of(1, 6), result.members());
        assertTrue(result.unique().isEmpty());
    }

    @Test
    void theNameSomebodyIsCalledByCountsOnEveryLevel() {
        assertMatch("Jo", Level.PARTIAL, 2);
        assertMatch("Müller, H.", Level.PARTIAL, 1);
        assertMatch("Jo Müller (JF)", Level.CONTAINS, 2);
    }

    @Test
    void somebodyWithoutANameMatchesNothing() {
        var nameless = new MemberNameMatcher(List.of(new Candidate(7, "", "", null)));

        assertEquals(MemberNameMatcher.Result.NONE, nameless.match("Hans"));
    }

    @Test
    void aNameNobodyCarriesMatchesNobody() {
        assertEquals(MemberNameMatcher.Result.NONE, matcher.match("Klaus Meier"));
        assertEquals(MemberNameMatcher.Result.NONE, matcher.match(" ;, "));
        assertEquals(MemberNameMatcher.Result.NONE, matcher.match("Hans Müllerin"));
    }

    @Test
    void wordsAreNormalised() {
        assertEquals(List.of("jorg", "strasser", "ole"), MemberNameMatcher.words("Jörg Straßer (Olé)"));
        assertEquals(MemberNameMatcher.words("Müller"), MemberNameMatcher.words("Mueller"));
        assertEquals(List.of(), MemberNameMatcher.words(null));
    }
}
