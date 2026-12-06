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
     * @param suggestion  what the line most likely is, null once it is confirmed
     * @param duesEntryId the dues a confirmed line paid, so the payment can be undone there, null otherwise
     * @param expectedId  the payment a partner station expects that a line marked EXPECTED took, which undoing
     *                    goes through; null otherwise
     */
    public record FinanceStatementLineView(
            FinanceStatementLine line,
            @Nullable FinanceStatementSuggestion suggestion,
            @Nullable Integer duesEntryId,
            @Nullable Integer expectedId) {}
}
