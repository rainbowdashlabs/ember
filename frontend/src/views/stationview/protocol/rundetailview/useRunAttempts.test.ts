/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {useRunAttempts} from './useRunAttempts'

const api = vi.hoisted(() => ({listRunAttempts: vi.fn()}))
vi.mock('@/api', () => ({quiz: api}))

/** The run reads its members' quiz attempts only for result readers, and a refusal leaves the links out. */
describe('useRunAttempts', () => {
    beforeEach(() => vi.resetAllMocks())

    it('finds the attempt of a member', async () => {
        api.listRunAttempts.mockResolvedValue([{memberId: 9, testId: 3, attemptId: 41}])
        const attempts = useRunAttempts(() => true)
        await attempts.load(2)

        expect(api.listRunAttempts).toHaveBeenCalledWith(2)
        expect(attempts.attemptOf(9)).toEqual({memberId: 9, testId: 3, attemptId: 41})
        expect(attempts.attemptOf(10)).toBeNull()
    })

    it('asks nothing without the right to read results', async () => {
        const attempts = useRunAttempts(() => false)
        await attempts.load(2)

        expect(api.listRunAttempts).not.toHaveBeenCalled()
    })

    it('shows no links when the request is refused', async () => {
        api.listRunAttempts.mockRejectedValue(new Error('module off'))
        const attempts = useRunAttempts(() => true)
        await attempts.load(2)

        expect(attempts.attemptOf(9)).toBeNull()
    })
})
