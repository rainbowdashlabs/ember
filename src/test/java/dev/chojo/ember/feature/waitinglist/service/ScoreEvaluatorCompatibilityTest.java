/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.waitinglist.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Formulas written for the old waiting-list evaluator score the same on the shared engine, so no place on
 * an existing list moves with the update.
 *
 * <p>A field the old formulas quoted, as in {@code "[Erfahrung]" == "fortgeschritten"}, is compared after
 * the release patch took its quotes off. One difference is deliberate and not covered here: texts now compare
 * whatever their case, where the old evaluator told "Fortgeschritten" and "fortgeschritten" apart.
 */
class ScoreEvaluatorCompatibilityTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);

    private static final List<String> FORMULAS = List.of(
            "[Alter] * 2",
            "[Alter] + [Punkte] * 3 - 1",
            "([Alter] + [Punkte]) / 2",
            "[Punkte] / 0",
            "-[Alter] + 100",
            "[Alter] > 10 ? [Alter] * 2 : [Alter]",
            "[Alter] >= 12 ? 1 : 0 ? 5 : 7",
            "[Alter] == 12",
            "[Alter] != 12",
            "[Alter] <= [Punkte]",
            "[Fehlt] * 2 + 3",
            "[wartezeit_tage] / 10 + [wartezeit_monate] * 2",
            "[wartezeit_quartale] + [wartezeit_jahre] * 4",
            "age([Geburtsdatum])",
            "age([Geburtsdatum]) * 2 + [wartezeit_monate]",
            "age([Leer]) + 1",
            "\"[Erfahrung]\" == \"fortgeschritten\"",
            "age([Geburtsdatum]) * (\"[Erfahrung]\" == \"fortgeschritten\" ? 2 : 1)",
            "(\"[Geschlecht]\" == \"w\") * 10 + [Punkte]",
            "\"[Geschlecht]\" != \"m\" ? 3 : 0",
            "1.5 * [Punkte] + .5",
            "((([Alter]))) * 2");

    private static final List<Map<String, String>> ANSWERS = List.of(
            Map.of(
                    "Alter",
                    "12",
                    "Punkte",
                    "7",
                    "Erfahrung",
                    "fortgeschritten",
                    "Geschlecht",
                    "w",
                    "Geburtsdatum",
                    "2014-06-01"),
            Map.of(
                    "Alter",
                    "9",
                    "Punkte",
                    "15",
                    "Erfahrung",
                    "Anfänger",
                    "Geschlecht",
                    "m",
                    "Geburtsdatum",
                    "2016-12-12"),
            Map.of("Alter", "0", "Punkte", "0", "Erfahrung", "0", "Geschlecht", "0", "Geburtsdatum", "0"),
            Map.of());

    private static final Map<String, String> WAITING = Map.of(
            "wartezeit_tage", "400", "wartezeit_monate", "13", "wartezeit_quartale", "4", "wartezeit_jahre", "1");

    /** Every formula scores alike on the old evaluator and the engine, for every set of answers. */
    @Test
    void oldFormulasKeepTheirScores() {
        for (String formula : FORMULAS) {
            for (var answers : ANSWERS) {
                var variables = asTheServiceFillsThem(answers);
                double old = LegacyScoreEvaluator.score(formula, variables, TODAY);
                double now = ScoreEvaluator.evaluate(withoutQuotedFields(formula), variables, TODAY);
                assertEquals(old, now, 1e-9, formula + " with " + answers);
            }
        }
    }

    /**
     * The values as the waiting list hands them over: every field, a field nobody filled in as zero, and the
     * waiting times.
     */
    private static Map<String, String> asTheServiceFillsThem(Map<String, String> answers) {
        var variables = new HashMap<String, String>();
        for (String field : List.of("Alter", "Punkte", "Erfahrung", "Geschlecht", "Geburtsdatum", "Leer")) {
            variables.put(field, answers.getOrDefault(field, "0"));
        }
        variables.putAll(WAITING);
        return variables;
    }

    /** What the release patch does to a stored formula: a field written in quotes loses them. */
    private static String withoutQuotedFields(String formula) {
        return formula.replaceAll("\"(\\[[^]\"]*])\"", "$1");
    }
}
