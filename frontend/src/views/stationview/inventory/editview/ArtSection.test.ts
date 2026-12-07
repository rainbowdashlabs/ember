/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {InventoryType, type InventoryArt} from '@/api/generated/schema'
import ArtSection from './ArtSection.vue'

const ARTS = [
    {id: 3, inventoryId: 22, name: 'Pumpe', note: '', description: '', position: 0, icon: null, color: null},
    {id: 4, inventoryId: 22, name: 'Schlauch', note: '', description: '', position: 1, icon: null, color: null},
] as unknown as InventoryArt[]

vi.mock('@/api', () => ({
    inventoryArts: {listArts: async () => ARTS, artStock: async () => []},
    inventorySets: {listSets: async () => []},
    inventoryPictures: {},
}))
vi.mock('@/api/inventoryDocuments', async original => ({
    ...(await original<typeof import('@/api/inventoryDocuments')>()),
    kindDocumentCounts: async () => ({3: 2}),
}))

/** Each kind opens in place with its documents and shows how many it has. */
describe('ArtSection documents', () => {
    async function section() {
        const wrapper = await mountSuspended(ArtSection, {
            props: {inventoryId: 22, inventoryType: InventoryType.INTERNAL, loosePieces: []},
            global: {stubs: {InventoryDocumentsCard: true, InventoryFieldsPanel: true, InventoryPictureField: true, LendingShareButton: true, Modal: {template: '<div><slot/></div>'}}},
            attachTo: document.body,
        })
        await flushPromises()
        return wrapper
    }

    it('signs the kinds that have documents with their count', async () => {
        const wrapper = await section()

        expect(wrapper.get('[data-testid="art-documents-sign-3"]').text()).toContain('2')
        expect(wrapper.find('[data-testid="art-documents-sign-4"]').exists()).toBe(false)
        wrapper.unmount()
    })

    it('opens a kind in place with its documents at the kind\'s address', async () => {
        const wrapper = await section()

        expect(wrapper.find('[data-testid="art-panel-3"]').exists()).toBe(false)
        await wrapper.get('[data-testid="art-toggle-3"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="art-panel-3"]').exists()).toBe(true)
        expect(wrapper.findComponent({name: 'InventoryDocumentsCard'}).props('at')).toBe('/inventories/22/arts/3/attachments')
        wrapper.unmount()
    })

    it('folds an open kind again on a second click', async () => {
        const wrapper = await section()

        await wrapper.get('[data-testid="art-toggle-3"]').trigger('click')
        await wrapper.get('[data-testid="art-toggle-3"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="art-panel-3"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="art-toggle-3"]').attributes('aria-expanded')).toBe('false')
        wrapper.unmount()
    })
})
