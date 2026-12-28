/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {afterEach, describe, expect, it, vi} from 'vitest'
import CheckModePanel from './CheckModePanel.vue'
import type {CheckRow} from './useCheckMode'

describe('CheckModePanel', () => {
    const original = Element.prototype.scrollIntoView

    afterEach(() => {
        Element.prototype.scrollIntoView = original
    })

    it('brings the status buttons into view once the check opens', async () => {
        const scrolled = vi.fn()
        Element.prototype.scrollIntoView = scrolled

        const wrapper = await mountSuspended(CheckModePanel, {
            props: {currentRow: {} as CheckRow, checkIndex: 0, totalUnchecked: 3, memberName: 'Anna'},
        })
        await flushPromises()

        expect(scrolled).toHaveBeenCalledTimes(1)
        expect(scrolled.mock.contexts[0]).toBe(wrapper.get('[data-testid="check-status-buttons"]').element)
    })
})
