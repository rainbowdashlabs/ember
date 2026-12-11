/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service;

import dev.chojo.ember.feature.generator.entity.TemplateQuestion;
import dev.chojo.ember.feature.generator.entity.TemplateQuestionKind;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Questions an import makes each take a label of their own, numbered where the form or the catalogue has it. */
class QuestionChecksTest {

    private static TemplateQuestion asked(String key, String label) {
        return new TemplateQuestion(key, label, TemplateQuestionKind.CHECK, "", false);
    }

    @Test
    void twoPlacesOfOneLabelAndALabelOfTheCatalogueAreNumbered() {
        var free = QuestionChecks.withFreeLabels(
                List.of(asked("ja", "Ja"), asked("ja_2", "ja"), asked("rufname", "Rufname"), asked("ort", "Ort")),
                Set.of("rufname", "vorname"));

        assertEquals(
                List.of("Ja", "ja 2", "Rufname 2", "Ort"),
                free.stream().map(TemplateQuestion::label).toList());
        assertEquals(
                List.of("ja", "ja_2", "rufname", "ort"),
                free.stream().map(TemplateQuestion::key).toList());
    }

    @Test
    void aNumberedLabelStaysWithinTheLongestLabel() {
        String longest = "x".repeat(QuestionChecks.MAX_LABEL);

        var free = QuestionChecks.withFreeLabels(List.of(asked("a", longest), asked("b", longest)), Set.of());

        assertEquals(QuestionChecks.MAX_LABEL, free.get(1).label().length());
        assertEquals(
                "x".repeat(QuestionChecks.MAX_LABEL - 2) + " 2", free.get(1).label());
    }
}
