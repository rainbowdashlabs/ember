/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {AgentToolset, AgentUsage} from '@/api/generated/schema'

/** What the agent used in one month, over every kind of task and member. */
export interface MonthTotal {
    /** The first day of the month, as an ISO day. */
    month: string
    runs: number
    inputTokens: number
    outputTokens: number
}

/** What one member used for one kind of task over the months shown. */
export interface MemberTotal {
    key: string
    toolset: AgentToolset
    memberId: number
    /** The member's name, or null once the member is deleted. */
    memberName: string | null
    runs: number
    inputTokens: number
    outputTokens: number
}

/** The months in order, oldest first, each summed over its kinds of task and members. */
export function monthTotals(rows: readonly AgentUsage[]): MonthTotal[] {
    const byMonth = new Map<string, MonthTotal>()
    for (const row of rows) {
        const total = byMonth.get(row.month) ?? {month: row.month, runs: 0, inputTokens: 0, outputTokens: 0}
        total.runs += row.runs
        total.inputTokens += row.inputTokens
        total.outputTokens += row.outputTokens
        byMonth.set(row.month, total)
    }
    return [...byMonth.values()].sort((a, b) => a.month.localeCompare(b.month))
}

/** Each member's use per kind of task, summed over the months; the table showing them decides their order. */
export function memberTotals(rows: readonly AgentUsage[]): MemberTotal[] {
    const byMember = new Map<string, MemberTotal>()
    for (const row of rows) {
        const key = `${row.toolset}:${row.memberId}`
        const total = byMember.get(key) ?? {
            key, toolset: row.toolset, memberId: row.memberId, memberName: row.memberName ?? null,
            runs: 0, inputTokens: 0, outputTokens: 0,
        }
        total.runs += row.runs
        total.inputTokens += row.inputTokens
        total.outputTokens += row.outputTokens
        byMember.set(key, total)
    }
    return [...byMember.values()]
}
