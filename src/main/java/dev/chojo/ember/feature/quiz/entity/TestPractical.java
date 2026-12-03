/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

/**
 * The practical part of a quiz test.
 *
 * @param runId         the protocol run whose points count into the test, null without a practical part
 * @param passThreshold percent of theory and practice together needed to pass, null when the test sets none
 */
public record TestPractical(
        @Nullable Integer runId, @Nullable Integer passThreshold) {

    public static RowMapping<TestPractical> map() {
        return row -> new TestPractical(
                row.getObject("run_id", Integer.class), row.getObject("pass_threshold", Integer.class));
    }
}
