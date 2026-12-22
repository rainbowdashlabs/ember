/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * What the agent used at a station in one month for one kind of task and one member.
 *
 * @param month        the first day of the month
 * @param toolset      the kind of task
 * @param memberId     the member who started the runs
 * @param memberName   the member's name, or {@code null} once the member is deleted
 * @param runs         how many runs were started
 * @param inputTokens  the tokens sent to models
 * @param outputTokens the tokens models wrote
 */
public record AgentUsage(
        LocalDate month,
        AgentToolset toolset,
        int memberId,
        @Nullable String memberName,
        int runs,
        long inputTokens,
        long outputTokens) {

    public static RowMapping<AgentUsage> map() {
        return row -> new AgentUsage(
                row.getObject("month", LocalDate.class),
                row.getEnum("toolset", AgentToolset.class),
                row.getInt("member_id"),
                row.getString("member_name"),
                row.getInt("runs"),
                row.getLong("input_tokens"),
                row.getLong("output_tokens"));
    }
}
