/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {PaperSheetSummary} from '@/api/generated/schema'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import PaperSheetList from './PaperSheetList.vue'
import PaperSheetTable from './papersheetlist/PaperSheetTable.vue'

const api = vi.hoisted(() => ({listPaperSheets: vi.fn(), voidPaperSheet: vi.fn()}))
const granted = vi.hoisted(() => ({permissions: [] as string[]}))
vi.mock('@/api', () => ({quiz: api}))
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({hasPermission: (permission: string) => granted.permissions.includes(permission)}),
}))
vi.mock('@/composables/useDataTable', () => ({useDataTable: () => ({rows: []})}))

const OPEN: PaperSheetSummary = {code: 'B3X9T1', memberId: null, printedAt: '2026-03-02T18:00:00Z', attemptId: null, voided: false}

function mounted(reloadKey = 0) {
    return shallowMount(PaperSheetList, {props: {testId: 3, members: [], reloadKey}})
}

/** The sheet list is for reviewers, voids only after a question, and reads again after voiding or printing. */
describe('PaperSheetList', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        granted.permissions = ['TEST_REVIEW']
        api.listPaperSheets.mockResolvedValue([OPEN])
        api.voidPaperSheet.mockResolvedValue(undefined)
    })

    it('shows nothing and loads nothing without the right to review', async () => {
        granted.permissions = []
        const wrapper = mounted()
        await flushPromises()

        expect(wrapper.find('[data-testid="paper-sheet-list"]').exists()).toBe(false)
        expect(api.listPaperSheets).not.toHaveBeenCalled()
    })

    it('offers voiding only to whoever configures the test', async () => {
        const reviewer = mounted()
        await flushPromises()
        expect(reviewer.findComponent(PaperSheetTable).props('canConfigure')).toBe(false)

        granted.permissions = ['TEST_REVIEW', 'TEST_CONFIGURE']
        const configurer = mounted()
        await flushPromises()
        expect(configurer.findComponent(PaperSheetTable).props('canConfigure')).toBe(true)
    })

    it('voids a sheet only once the question is confirmed, then reads the list again', async () => {
        granted.permissions = ['TEST_REVIEW', 'TEST_CONFIGURE']
        const wrapper = mounted()
        await flushPromises()

        wrapper.findComponent(PaperSheetTable).vm.$emit('void', OPEN)
        await flushPromises()
        expect(api.voidPaperSheet).not.toHaveBeenCalled()
        expect(wrapper.findComponent(ConfirmDeleteModal).props('modelValue')).toBe(true)

        wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()
        expect(api.voidPaperSheet).toHaveBeenCalledWith('B3X9T1')
        expect(api.listPaperSheets).toHaveBeenCalledTimes(2)
    })

    it('reads the list again after more sheets were printed', async () => {
        const wrapper = mounted()
        await flushPromises()
        await wrapper.setProps({reloadKey: 1})
        await flushPromises()

        expect(api.listPaperSheets).toHaveBeenCalledTimes(2)
    })
})
