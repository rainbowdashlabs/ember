/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A statement with its lines, each open one with what it most likely is.
 *
 * @param lines the lines in the order of the file
 */
public record FinanceStatementView(FinanceStatement statement, List<FinanceStatementLineView> lines) {

    /**
     * One line of the statement.
     *
     * @param suggestion what the line most likely is, null once it is confirmed
     */
    public record FinanceStatementLineView(
            FinanceStatementLine line, @Nullable FinanceStatementSuggestion suggestion) {}
}
