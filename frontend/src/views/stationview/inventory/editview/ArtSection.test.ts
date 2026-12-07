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
    {id: 3, inventoryId: 22, name: 'Pumpe', note: '', position: 0, icon: null, color: null},
    {id: 4, inventoryId: 22, name: 'Schlauch', note: '', position: 1, icon: null, color: null},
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

/** Each kind offers its documents in its menu and shows how many it has. */
describe('ArtSection documents', () => {
    async function section() {
        const wrapper = await mountSuspended(ArtSection, {
            props: {inventoryId: 22, inventoryType: InventoryType.INTERNAL, loosePieces: []},
            global: {stubs: {InventoryDocumentsCard: true, LendingShareButton: true, Modal: {template: '<div><slot/></div>'}}},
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

    it('opens the kind\'s documents at the kind\'s address from its menu', async () => {
        const wrapper = await section()

        document.querySelector<HTMLElement>('[data-testid="art-menu-3-trigger"]')?.click()
        await flushPromises()
        document.querySelector<HTMLElement>('[data-testid="art-documents-3"]')?.click()
        await flushPromises()

        expect(wrapper.find('[data-testid="art-documents-dialog"]').exists()).toBe(true)
        expect(wrapper.findComponent({name: 'InventoryDocumentsCard'}).props('at')).toBe('/inventories/22/arts/3/attachments')
        wrapper.unmount()
    })
})
