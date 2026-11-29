/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {ref} from 'vue'
import {describe, expect, it, vi} from 'vitest'
import BlockFormBody from './lendingblockscreateview/BlockFormBody.vue'
import LendingBlocksCreateView from './LendingBlocksCreateView.vue'

const createBlock = vi.fn()
const push = vi.fn()
vi.mock('@/api/lending', () => ({createBlock: (request: unknown) => createBlock(request)}))
vi.mock('@/api', () => ({
    inventory: {
        listInventories: () => Promise.resolve([{id: 1, name: 'Spiele'}, {id: 2, name: 'Funk'}]),
        listItems: () => Promise.resolve([]),
    },
    inventoryArts: {listArts: () => Promise.resolve([])},
}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({loaded: ref(true)})}))
vi.mock('vue-router', async (original) => ({...await original<typeof import('vue-router')>(), useRouter: () => ({push})}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

/** A block over several inventories is one request each, built from what of each is held back. */
describe('LendingBlocksCreateView', () => {
    it('writes one block per inventory with its cover', async () => {
        createBlock.mockResolvedValue({})
        const wrapper = shallowMount(LendingBlocksCreateView, {global: {plugins: [i18n], renderStubDefaultSlot: true}})
        await flushPromises()
        const body = wrapper.findComponent(BlockFormBody)
        await body.vm.$emit('update:blockFrom', '2030-06-01')
        await body.vm.$emit('update:blockTo', '2030-06-02')
        for (const id of ['1', '2']) {
            await body.vm.$emit('update:addInventoryId', id)
            await body.vm.$emit('add')
            await flushPromises()
        }
        const [games, radios] = body.props('entries')
        await body.vm.$emit('cover', games, {mode: 'PIECES', artId: null, quantity: 1, itemIds: [4, 5]})
        await body.vm.$emit('cover', radios, {mode: 'COUNT', artId: 7, quantity: 3, itemIds: []})
        await body.vm.$emit('create')
        await flushPromises()

        expect(createBlock).toHaveBeenCalledTimes(2)
        expect(createBlock).toHaveBeenNthCalledWith(1,
            {blockFrom: '2030-06-01', blockTo: '2030-06-02', reason: '', inventoryId: 1, artId: null, itemIds: [4, 5], quantity: null})
        expect(createBlock).toHaveBeenNthCalledWith(2,
            {blockFrom: '2030-06-01', blockTo: '2030-06-02', reason: '', inventoryId: 2, artId: 7, itemIds: [], quantity: 3})
        expect(push).toHaveBeenCalled()
    })
})
