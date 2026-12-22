/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;

import java.time.LocalDate;

/**
 * What the agent used at a station in one month.
 *
 * @param month        the first day of the month
 * @param runs         how many runs were started in it
 * @param inputTokens  the tokens sent to models in it
 * @param outputTokens the tokens models wrote in it
 */
public record AgentUsageMonth(LocalDate month, int runs, long inputTokens, long outputTokens) {

    public static RowMapping<AgentUsageMonth> map() {
        return row -> new AgentUsageMonth(
                row.getObject("month", LocalDate.class),
                row.getInt("runs"),
                row.getLong("input_tokens"),
                row.getLong("output_tokens"));
    }
}
