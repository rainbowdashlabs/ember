/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {emptyBlock} from './ruleDraft'
import {useRuleFilter} from './useRuleFilter'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

const MEMBERS = [{id: 1}, {id: 2}, {id: 3}]

/** A member list filtered by a rule: what applying, clearing and a refused rule leave behind. */
describe('useRuleFilter', () => {
    it('keeps everybody while no rule applies, and the matched members once one does', async () => {
        const filter = useRuleFilter(async () => [1, 3])
        expect(filter.keep(MEMBERS)).toEqual(MEMBERS)

        const rule = emptyBlock()
        await filter.apply(rule)

        expect(filter.rule.value).toEqual(rule)
        expect(filter.keep(MEMBERS)).toEqual([{id: 1}, {id: 3}])
    })

    it('keeps everybody again once the rule is cleared', async () => {
        const filter = useRuleFilter(async () => [2])
        await filter.apply(emptyBlock())

        await filter.apply(null)

        expect(filter.rule.value).toBeNull()
        expect(filter.keep(MEMBERS)).toEqual(MEMBERS)
    })

    it('keeps the last applied rule and shows why a refused one was not applied', async () => {
        const match = vi.fn().mockResolvedValueOnce([2]).mockRejectedValueOnce(new Error('refused'))
        const filter = useRuleFilter(match)
        await filter.apply(emptyBlock())

        await filter.apply(emptyBlock())

        expect(filter.failure.value).not.toBeNull()
        expect(filter.keep(MEMBERS)).toEqual([{id: 2}])
    })

    it('lets a later rule win over one still being answered', async () => {
        let answerFirst: (ids: number[]) => void = () => {}
        const match = vi.fn()
            .mockReturnValueOnce(new Promise<number[]>(resolve => { answerFirst = resolve }))
            .mockResolvedValueOnce([3])
        const filter = useRuleFilter(match)

        const first = filter.apply(emptyBlock())
        await filter.apply(emptyBlock())
        answerFirst([1])
        await first

        expect(filter.keep(MEMBERS)).toEqual([{id: 3}])
    })

    it('leaves the list unfiltered when a rule from a saved filter is refused, showing the rule and why', async () => {
        const match = vi.fn().mockResolvedValueOnce([2]).mockRejectedValueOnce(new Error('refused'))
        const filter = useRuleFilter(match)
        await filter.apply(emptyBlock())
        const saved = emptyBlock()

        await filter.apply(saved, true)

        expect(filter.rule.value).toEqual(saved)
        expect(filter.failure.value).not.toBeNull()
        expect(filter.keep(MEMBERS)).toEqual(MEMBERS)
    })
})
