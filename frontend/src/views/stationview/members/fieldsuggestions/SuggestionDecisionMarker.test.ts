/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import SuggestionDecisionMarker from './SuggestionDecisionMarker.vue'
import type {FieldSuggestionView} from '@/api/generated/schema'

const calls = vi.hoisted(() => ({approve: vi.fn(), deny: vi.fn(), refresh: vi.fn()}))

vi.mock('@/api', async (original) => ({
    ...await original<typeof import('@/api')>(),
    fieldSuggestions: {
        approve: (id: number) => calls.approve(id),
        deny: (id: number, reason: string | null) => calls.deny(id, reason),
        downloadDocument: vi.fn(),
    },
}))
vi.mock('@/composables/useSidebarCounts', () => ({useSidebarCounts: () => ({refresh: calls.refresh})}))

const waiting = {
    id: 5, fieldId: 7, fieldName: 'Juleica', fieldType: 'TEXT', currentValue: null, value: '""',
    note: null, suggestedAt: '2026-12-16T10:00:00Z', fileName: null, fileType: null, decidable: true,
} as unknown as FieldSuggestionView

describe('SuggestionDecisionMarker', () => {
    beforeEach(() => vi.clearAllMocks())

    it('shows a suggestion that clears the answer as such and hands an approval to the page', async () => {
        calls.approve.mockResolvedValue(undefined)
        const onDecided = vi.fn()
        const wrapper = await mountSuspended(SuggestionDecisionMarker, {
            props: {suggestion: waiting, onDecided},
            global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
        })

        expect(wrapper.get('[data-testid="suggestion-suggested"]').text()).not.toBe('')
        await wrapper.get('[data-testid="suggestion-decision-approve"]').trigger('click')
        await flushPromises()

        expect(calls.approve).toHaveBeenCalledWith(5)
        expect(onDecided).toHaveBeenCalledWith(waiting, true)
        expect(calls.refresh).toHaveBeenCalled()
    })

    it('keeps the page as it is when the decision is refused', async () => {
        calls.approve.mockRejectedValue(new Error('gone'))
        const onDecided = vi.fn()
        const wrapper = await mountSuspended(SuggestionDecisionMarker, {
            props: {suggestion: waiting, onDecided},
            global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
        })

        await wrapper.get('[data-testid="suggestion-decision-approve"]').trigger('click')
        await flushPromises()

        expect(onDecided).not.toHaveBeenCalled()
    })
})
