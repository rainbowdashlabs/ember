/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {memberTotals, monthTotals} from './agentUsage'

const ROWS = [
    {month: '2026-12-01', toolset: 'WIKI' as const, memberId: 1, memberName: 'Eva Ort', runs: 2, inputTokens: 100, outputTokens: 10},
    {month: '2026-12-01', toolset: 'QUESTIONS' as const, memberId: 1, memberName: 'Eva Ort', runs: 1, inputTokens: 50, outputTokens: 5},
    {month: '2026-11-01', toolset: 'WIKI' as const, memberId: 1, memberName: 'Eva Ort', runs: 1, inputTokens: 30, outputTokens: 3},
    {month: '2026-11-01', toolset: 'WIKI' as const, memberId: 2, memberName: null, runs: 4, inputTokens: 400, outputTokens: 40},
]

/** The usage rows sum up per month and per member and kind of task. */
describe('agentUsage', () => {
    it('sums every month, oldest first', () => {
        expect(monthTotals(ROWS)).toEqual([
            {month: '2026-11-01', runs: 5, inputTokens: 430, outputTokens: 43},
            {month: '2026-12-01', runs: 3, inputTokens: 150, outputTokens: 15},
        ])
    })

    it('sums each member per kind of task over the months, a deleted member without a name', () => {
        const totals = new Map(memberTotals(ROWS).map(total => [total.key, total]))

        expect([...totals.keys()].sort()).toEqual(['QUESTIONS:1', 'WIKI:1', 'WIKI:2'])
        expect(totals.get('WIKI:2')!.memberName).toBeNull()
        expect(totals.get('WIKI:1')).toEqual(expect.objectContaining({runs: 3, inputTokens: 130, outputTokens: 13}))
    })
})
