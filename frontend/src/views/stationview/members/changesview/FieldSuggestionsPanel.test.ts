/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import FieldSuggestionsPanel from './FieldSuggestionsPanel.vue'
import type {FieldSuggestionView} from '@/api/generated/schema'

const calls = vi.hoisted(() => ({listDecidable: vi.fn(), approve: vi.fn(), deny: vi.fn(), refresh: vi.fn()}))

vi.mock('@/api', async (original) => ({
    ...await original<typeof import('@/api')>(),
    fieldSuggestions: {
        listDecidable: () => calls.listDecidable(),
        approve: (id: number) => calls.approve(id),
        deny: (id: number, reason: string | null) => calls.deny(id, reason),
        downloadDocument: vi.fn(),
    },
}))
vi.mock('@/composables/useSidebarCounts', () => ({useSidebarCounts: () => ({refresh: calls.refresh})}))

const waiting = {
    id: 5, fieldId: 7, fieldName: 'Juleica', fieldType: 'DATE', currentValue: '"2026-01-01"', value: '"2027-01-01"',
    note: 'neue Karte', suggestedAt: '2026-12-16T10:00:00Z', fileName: null, fileType: null, decidable: true,
    member: {memberUid: 'm', stationUid: 's', name: 'Mia Neu', displayTag: null, nameColor: null, stationName: null},
    suggestedBy: null,
} as unknown as FieldSuggestionView

async function mountPanel() {
    const wrapper = await mountSuspended(FieldSuggestionsPanel, {
        global: {stubs: {Modal: {template: '<div><slot/></div>'}, MemberName: true}},
    })
    await flushPromises()
    return wrapper
}

describe('FieldSuggestionsPanel', () => {
    beforeEach(() => vi.clearAllMocks())

    it('shows nothing while nothing waits for the reader', async () => {
        calls.listDecidable.mockResolvedValue([])

        expect((await mountPanel()).find('[data-testid="field-suggestions"]').exists()).toBe(false)
    })

    it('approves a suggestion and reads the list and the counts again', async () => {
        calls.listDecidable.mockResolvedValueOnce([waiting]).mockResolvedValueOnce([])
        calls.approve.mockResolvedValue(undefined)
        const wrapper = await mountPanel()

        expect(wrapper.get('[data-testid="field-suggestion-row"]').text()).toContain('Juleica')
        await wrapper.get('[data-testid="approve-suggestion"]').trigger('click')
        await flushPromises()

        expect(calls.approve).toHaveBeenCalledWith(5)
        expect(calls.listDecidable).toHaveBeenCalledTimes(2)
        expect(calls.refresh).toHaveBeenCalled()
    })

    it('denies a suggestion with the reason given', async () => {
        calls.listDecidable.mockResolvedValue([waiting])
        calls.deny.mockResolvedValue(undefined)
        const wrapper = await mountPanel()

        await wrapper.get('[data-testid="deny-suggestion"]').trigger('click')
        await wrapper.get('[data-testid="deny-suggestion-reason"]').setValue('  Datum fehlt ')
        await wrapper.get('form').trigger('submit')
        await flushPromises()

        expect(calls.deny).toHaveBeenCalledWith(5, 'Datum fehlt')
    })
})
