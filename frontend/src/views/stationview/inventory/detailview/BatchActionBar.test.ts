/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import BatchActionBar from './BatchActionBar.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import {StationPermission} from '@/api/generated/schema'

const calls = vi.hoisted(() => ({clearIdsBatch: vi.fn(), showToast: vi.fn(), permissions: new Set<string>()}))

vi.mock('@/api', () => ({inventory: {clearIdsBatch: calls.clearIdsBatch}}))
vi.mock('@/util/toast', () => ({showToast: calls.showToast}))
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({hasPermission: (permission: string) => calls.permissions.has(permission)}),
}))

function bar() {
    return mount(BatchActionBar, {
        props: {inventoryId: 22, itemIds: [4, 5], arts: [], offersArt: false, hiddenCount: 0},
        global: {stubs: {
            BatchArtModal: true, BatchTagModal: true, BatchPlaceModal: true, BatchFieldModal: true,
            ConfirmDeleteModal: {name: 'ConfirmDeleteModal', props: ['modelValue'], emits: ['confirm'], template: '<div/>'},
        }},
    })
}

/** Taking the ids of the ticked pieces away is confirmed first, then reported with its counts. */
describe('BatchActionBar ids', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        calls.permissions = new Set([StationPermission.INVENTORY_STORAGE])
        calls.clearIdsBatch.mockResolvedValue({set: 1, skipped: 1})
    })

    it('asks before taking the ids away, then takes them and reports both counts', async () => {
        const wrapper = bar()

        await wrapper.find('[data-testid="batch-clear-ids"]').trigger('click')
        expect(calls.clearIdsBatch).not.toHaveBeenCalled()
        expect(wrapper.findComponent(ConfirmDeleteModal).props('modelValue')).toBe(true)

        wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()

        expect(calls.clearIdsBatch).toHaveBeenCalledWith(22, [4, 5])
        expect(calls.showToast).toHaveBeenCalledWith(expect.stringContaining('1'), 'success')
        expect(wrapper.emitted('changed')).toHaveLength(1)
    })

    it('offers to set a place and a field', () => {
        const wrapper = bar()

        expect(wrapper.find('[data-testid="batch-set-place"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="batch-set-field"]').exists()).toBe(true)
    })

    it('shows why the ids could not be taken away', async () => {
        calls.clearIdsBatch.mockRejectedValue(new Error('offline'))
        const wrapper = bar()

        await wrapper.find('[data-testid="batch-clear-ids"]').trigger('click')
        wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()

        expect(wrapper.findComponent(FailureAlert).props('failure')).not.toBeNull()
        expect(wrapper.emitted('changed')).toBeUndefined()
    })

    it('offers no place to somebody who may not put pieces away', () => {
        calls.permissions = new Set()

        expect(bar().find('[data-testid="batch-set-place"]').exists()).toBe(false)
    })
})
