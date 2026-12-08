/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {AiVendor} from '@/api/generated/schema'
import {ensureAiCredentials} from './aiCredentials'
import {useAiSettingsPrompt} from './aiSettingsPrompt'

const api = vi.hoisted(() => ({getAiCredential: vi.fn(), getSettings: vi.fn()}))
vi.mock('@/api/ai', () => api)

const noKey = {usable: false, provider: null, model: null}
const ownKey = {usable: true, provider: AiVendor.CLAUDE, model: 'sonnet'}

describe('ensureAiCredentials', () => {
    beforeEach(() => {
        api.getAiCredential.mockReset()
        api.getSettings.mockReset().mockResolvedValue({providers: []})
    })

    it('goes on without asking when a key is there', async () => {
        api.getAiCredential.mockResolvedValue(ownKey)

        expect(await ensureAiCredentials()).toEqual({provider: AiVendor.CLAUDE, model: 'sonnet', available: true})
        expect(useAiSettingsPrompt().open.value).toBe(false)
    })

    it('opens the settings without a key and goes on with the one saved there', async () => {
        api.getAiCredential.mockResolvedValueOnce(noKey).mockResolvedValueOnce(ownKey)
        const prompt = useAiSettingsPrompt()

        const pending = ensureAiCredentials()
        await vi.waitFor(() => expect(prompt.open.value).toBe(true))
        prompt.saved()

        expect(await pending).toMatchObject({available: true, provider: AiVendor.CLAUDE})
        expect(prompt.open.value).toBe(false)
    })

    it('stays without a key when the settings are closed without one', async () => {
        api.getAiCredential.mockResolvedValue(noKey)
        const prompt = useAiSettingsPrompt()

        const pending = ensureAiCredentials()
        await vi.waitFor(() => expect(prompt.open.value).toBe(true))
        prompt.dismissed()

        expect((await pending).available).toBe(false)
        expect(api.getAiCredential).toHaveBeenCalledOnce()
    })
})
