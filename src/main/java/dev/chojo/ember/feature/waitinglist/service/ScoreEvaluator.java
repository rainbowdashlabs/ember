/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.waitinglist.service;

import dev.chojo.ember.util.formula.Evaluation;
import dev.chojo.ember.util.formula.Formula;
import dev.chojo.ember.util.formula.ReferenceSyntax;
import dev.chojo.ember.util.formula.Value;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.Map;

/**
 * The score formula of a waiting list, written with fields as {@code [Feldname]}.
 *
 * <p>The formula is read by the shared {@link Formula} engine. A field nobody filled in, a waiting time and
 * the age of an empty date read as zero, as they always have, and a formula that cannot be read or comes to
 * no number scores zero.
 */
public final class ScoreEvaluator {

    private ScoreEvaluator() {}

    /**
     * Reads a formula and refuses it where it cannot be read.
     *
     * <p>A field the list does not have is not refused: it reads as zero, as it always has, so renaming a
     * field does not stop the list from being saved.
     *
     * @param formula the formula, or null or blank for none
     * @throws IllegalArgumentException where the formula cannot be read
     */
    public static void validate(@Nullable String formula) {
        if (formula == null || formula.isBlank()) return;
        Formula.parse(formula, ReferenceSyntax.BRACKETED);
    }

    /**
     * @param formula   the formula, or null or blank for none
     * @param variables the values by field label and waiting time; a missing one reads as zero
     * @return the score, zero where the formula is empty, cannot be read or comes to no number
     */
    public static double evaluate(@Nullable String formula, Map<String, String> variables) {
        return evaluate(formula, variables, LocalDate.now());
    }

    /**
     * @param formula   the formula, or null or blank for none
     * @param variables the values by field label and waiting time; a missing one reads as zero
     * @param today     the day ages are counted to
     * @return the score, zero where the formula is empty, cannot be read or comes to no number
     */
    public static double evaluate(@Nullable String formula, Map<String, String> variables, LocalDate today) {
        return score(read(formula), variables, today);
    }

    /**
     * Reads a formula once, so a list scores all its entries without reading it again for each.
     *
     * @param formula the formula, or null or blank for none
     * @return the formula, or null where there is none or it cannot be read, which scores zero
     */
    public static @Nullable Formula read(@Nullable String formula) {
        if (formula == null || formula.isBlank()) return null;
        try {
            return Formula.parse(formula, ReferenceSyntax.BRACKETED);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * @param formula   the formula as {@link #read(String)} gave it, null for none
     * @param variables the values by field label and waiting time; a missing one reads as zero
     * @param today     the day ages are counted to
     * @return the score, zero where there is no formula or it comes to no number
     */
    public static double score(@Nullable Formula formula, Map<String, String> variables, LocalDate today) {
        if (formula == null) return 0.0;
        var evaluation = new Evaluation(name -> Value.of(variables.get(name)), today, true);
        return formula.evaluate(evaluation).number().orElse(0.0);
    }
}
