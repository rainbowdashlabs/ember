/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import AiGradingButton from './AiGradingButton.vue'
import {AiVendor} from '@/api/generated/schema'

const api = vi.hoisted(() => ({pollAiGrading: vi.fn()}))
const credentials = vi.hoisted(() => ({ensureAiCredentials: vi.fn()}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({quiz: api}))
vi.mock('@/util/aiCredentials', () => credentials)

/** The run starts with the station's AI key and reports how many proposals came of it. */
describe('AiGradingButton', () => {
    it('starts a run and counts the proposals made', async () => {
        credentials.ensureAiCredentials.mockResolvedValue({provider: AiVendor.CLAUDE, model: '', available: true})
        api.pollAiGrading.mockResolvedValueOnce({
            results: [{answerId: 1, attemptId: 3, points: 2, reason: 'Ja.', beyondSamples: false, failure: null},
                {answerId: 2, attemptId: 3, points: null, reason: null, beyondSamples: false, failure: 'offline'}],
            done: true,
        })
        const start = vi.fn().mockResolvedValue('grade-1')
        const button = mount(AiGradingButton, {props: {start, pollMillis: 0}})

        await button.get('[data-testid="ai-grade-start"]').trigger('click')
        await vi.waitFor(() => expect(button.emitted('finished')).toBeDefined())
        await flushPromises()

        expect(start).toHaveBeenCalledWith({provider: AiVendor.CLAUDE, model: null})
        expect(button.emitted('finished')).toEqual([[1]])
    })
})
