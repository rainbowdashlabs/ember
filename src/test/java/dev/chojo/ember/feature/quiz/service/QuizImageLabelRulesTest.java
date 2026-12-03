/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.service;

import dev.chojo.ember.feature.quiz.entity.QuestionConfig.ImageLabel;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig.ImageLabel.LabelMode;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig.ImageLabel.LabelPlace;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig.ImageLabel.LabelTerm;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig.ImageLabel.LabelZone;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The places and terms of a picture to label fit together, or the question is not saved.
 */
class QuizImageLabelRulesTest {
    private static final List<LabelTerm> TERMS = List.of(
            new LabelTerm("t1", "Strahlrohr"), new LabelTerm("t2", "Verteiler"), new LabelTerm("t3", "Ablenker"));

    private static ImageLabel markers(List<LabelPlace> places) {
        return new ImageLabel(LabelMode.MARKERS, places, TERMS, 1);
    }

    @Test
    void aQuestionStillBeingSetUpFits() {
        assertTrue(QuizImageLabelRules.fits(new ImageLabel(null, null, null, 0)));
    }

    @Test
    void placesNamingTermsOnThePictureFitWithADistractorLeftOver() {
        assertTrue(QuizImageLabelRules.fits(markers(
                List.of(new LabelPlace("p1", 0.2, 0.3, null, "t1"), new LabelPlace("p2", 0.8, 0.6, null, "t2")))));
    }

    @Test
    void aPlaceNamingAMissingTermDoesNotFit() {
        assertFalse(QuizImageLabelRules.fits(markers(List.of(new LabelPlace("p1", 0.2, 0.3, null, "t9")))));
    }

    @Test
    void twoPlacesNamingOneTermDoNotFit() {
        assertFalse(QuizImageLabelRules.fits(markers(
                List.of(new LabelPlace("p1", 0.2, 0.3, null, "t1"), new LabelPlace("p2", 0.4, 0.3, null, "t1")))));
    }

    @Test
    void anIdGivenTwiceDoesNotFit() {
        assertFalse(QuizImageLabelRules.fits(markers(
                List.of(new LabelPlace("p1", 0.2, 0.3, null, "t1"), new LabelPlace("p1", 0.4, 0.3, null, "t2")))));
        assertFalse(QuizImageLabelRules.fits(new ImageLabel(
                LabelMode.MARKERS, List.of(), List.of(new LabelTerm("t1", "A"), new LabelTerm("t1", "B")), 1)));
    }

    @Test
    void aMarkerOffThePictureDoesNotFit() {
        assertFalse(QuizImageLabelRules.fits(markers(List.of(new LabelPlace("p1", 1.2, 0.3, null, "t1")))));
    }

    @Test
    void aTermWithoutTextDoesNotFit() {
        assertFalse(QuizImageLabelRules.fits(
                new ImageLabel(LabelMode.MARKERS, List.of(), List.of(new LabelTerm("t1", " ")), 1)));
    }

    /** A marker's id reaches the learner, so it may not be the id of a term. */
    @Test
    void aPlaceSharingItsIdWithATermDoesNotFit() {
        assertFalse(QuizImageLabelRules.fits(markers(List.of(new LabelPlace("t2", 0.2, 0.3, null, "t1")))));
    }

    @Test
    void aMarkerAtNoNumberDoesNotFit() {
        assertFalse(QuizImageLabelRules.fits(markers(List.of(new LabelPlace("p1", Double.NaN, 0.3, null, "t1")))));
    }

    @Test
    void aZoneOffThePictureOrWithoutSizeDoesNotFit() {
        var off = new LabelPlace("p1", 0.2, 0.3, new LabelZone(1.4, 0.3, 0.1, 0.1), "t1");
        var flat = new LabelPlace("p1", 0.2, 0.3, new LabelZone(0.2, 0.3, 0, 0.1), "t1");
        assertFalse(QuizImageLabelRules.fits(new ImageLabel(LabelMode.ZONES, List.of(off), TERMS, 1)));
        assertFalse(QuizImageLabelRules.fits(new ImageLabel(LabelMode.ZONES, List.of(flat), TERMS, 1)));
    }

    /** A zone left over from zone mode does not matter while the places are markers. */
    @Test
    void aZoneIsIgnoredInMarkerMode() {
        var flat = new LabelPlace("p1", 0.2, 0.3, new LabelZone(0.2, 0.3, 0, 0), "t1");
        assertTrue(QuizImageLabelRules.fits(markers(List.of(flat))));
    }

    @Test
    void inZoneModeEveryPlaceNeedsAZoneOnThePicture() {
        var withZone = new LabelPlace("p1", 0.2, 0.3, new LabelZone(0.2, 0.3, 0.1, 0.1), "t1");
        var withoutZone = new LabelPlace("p2", 0.5, 0.5, null, "t2");
        assertTrue(QuizImageLabelRules.fits(new ImageLabel(LabelMode.ZONES, List.of(withZone), TERMS, 1)));
        assertFalse(
                QuizImageLabelRules.fits(new ImageLabel(LabelMode.ZONES, List.of(withZone, withoutZone), TERMS, 1)));
    }
}
