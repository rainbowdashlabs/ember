/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util.formula;

import java.time.LocalDate;
import java.util.function.Function;

/**
 * What a formula is evaluated against.
 *
 * <p>Where {@code missingAsZero} is set, a missing value reads as zero wherever it is compared or
 * calculated with, which is how the waiting list has always scored a field nobody filled in. Without it a
 * comparison with a missing value is false, so a box for "neither of these" stays empty where nothing is
 * known at all.
 *
 * @param lookup        the value of a reference by its name, {@link Value.Missing} where it has none
 * @param today         the day ages and other spans are counted to
 * @param missingAsZero whether a missing value reads as zero in comparisons and arithmetic
 */
public record Evaluation(Function<String, Value> lookup, LocalDate today, boolean missingAsZero) {

    /**
     * @param lookup the value of a reference by its name
     * @return an evaluation for today in which a missing value stays missing
     */
    public static Evaluation of(Function<String, Value> lookup) {
        return new Evaluation(lookup, LocalDate.now(), false);
    }

    /**
     * @param value a value about to be compared or calculated with
     * @return the value, or zero where it is missing and missing values read as zero
     */
    Value operand(Value value) {
        return missingAsZero && value.missing() ? new Value.Number(0) : value;
    }
}
