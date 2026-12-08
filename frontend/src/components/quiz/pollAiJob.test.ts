/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {pollAiJob} from './pollAiJob'

/** A job is polled until done; a poll that fails is tried again before the failure is passed on. */
describe('pollAiJob', () => {
    it('hands on every batch until the job is done and rides out a short failure', async () => {
        const poll = vi.fn()
            .mockResolvedValueOnce({results: [1], done: false})
            .mockRejectedValueOnce(new Error('network'))
            .mockResolvedValueOnce({results: [2, 3], done: true})
        const received: number[] = []

        await pollAiJob<number>(poll, batch => received.push(...batch), 0)

        expect(received).toEqual([1, 2, 3])
        expect(poll).toHaveBeenCalledTimes(3)
    })

    it('passes the failure on once every attempt failed', async () => {
        const poll = vi.fn().mockRejectedValue(new Error('down'))

        await expect(pollAiJob(poll, () => {}, 0, 2)).rejects.toThrow('down')
        expect(poll).toHaveBeenCalledTimes(2)
    })
})
