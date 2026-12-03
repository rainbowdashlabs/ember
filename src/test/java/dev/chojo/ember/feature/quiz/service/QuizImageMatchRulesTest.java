/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.api.refusal.QuizRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig.ImageLabel.LabelTerm;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig.ImageMatch;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig.ImageMatch.MatchItem;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The pictures and terms of a matching question fit together, and its pictures are its own.
 */
class QuizImageMatchRulesTest {
    private static final List<LabelTerm> TERMS =
            List.of(new LabelTerm("t1", "Hydrant"), new LabelTerm("t2", "Verteiler"), new LabelTerm("t3", "Ablenker"));
    private static final String KEY = UUID.randomUUID().toString();

    private static ImageMatch match(List<MatchItem> items) {
        return new ImageMatch(items, TERMS, 1);
    }

    @Test
    void aQuestionStillBeingSetUpFits() {
        assertTrue(QuizImageMatchRules.fits(new ImageMatch(null, null, 0)));
        assertTrue(QuizImageMatchRules.fits(match(List.of(new MatchItem("i1", null, "t1")))));
    }

    @Test
    void picturesNamingTermsFitWithADistractorLeftOver() {
        assertTrue(QuizImageMatchRules.fits(
                match(List.of(new MatchItem("i1", KEY, "t1"), new MatchItem("i2", null, "t2")))));
    }

    @Test
    void aPictureNamingAMissingTermOrATermTwiceDoesNotFit() {
        assertFalse(QuizImageMatchRules.fits(match(List.of(new MatchItem("i1", KEY, "t9")))));
        assertFalse(QuizImageMatchRules.fits(
                match(List.of(new MatchItem("i1", null, "t1"), new MatchItem("i2", null, "t1")))));
    }

    @Test
    void anIdGivenTwiceOrSharedWithATermDoesNotFit() {
        assertFalse(QuizImageMatchRules.fits(
                match(List.of(new MatchItem("i1", null, "t1"), new MatchItem("i1", null, "t2")))));
        assertFalse(QuizImageMatchRules.fits(match(List.of(new MatchItem("t2", null, "t1")))));
    }

    @Test
    void aPictureKeyThatIsNoKeyDoesNotFit() {
        assertFalse(QuizImageMatchRules.fits(match(List.of(new MatchItem("i1", "picture.png", "t1")))));
    }

    /** A matching question shows only its own further pictures. */
    @Test
    void aPictureOfAnotherQuestionIsRefused() {
        var config = match(List.of(new MatchItem("i1", KEY, "t1")));

        assertDoesNotThrow(() -> QuizImageMatchRules.requireOwnPictures(config, Set.of(UUID.fromString(KEY))));
        var refused = assertThrows(
                RefusalResponse.class, () -> QuizImageMatchRules.requireOwnPictures(config, Set.of(UUID.randomUUID())));
        assertEquals(QuizRefusal.QUIZ_IMAGE_MATCH_DOES_NOT_FIT, refused.refusal());
    }
}
