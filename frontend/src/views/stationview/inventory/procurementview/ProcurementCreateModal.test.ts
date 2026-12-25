/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {createI18n} from 'vue-i18n'
import type {Inventory, ItemOwner} from '@/api/generated/schema'
import ProcurementCreateModal from './ProcurementCreateModal.vue'
import ProcurementFields from './ProcurementFields.vue'
import ProcurementStorageLines from './ProcurementStorageLines.vue'
import type {ReplacementSeed} from './replacement'

const createProcurement = vi.fn()
const createForStorage = vi.fn()
vi.mock('@/api', () => ({
    procurement: {
        createProcurement: (request: unknown) => createProcurement(request),
        createForStorage: (request: unknown) => createForStorage(request),
    },
    inventory: {listSizes: vi.fn(async () => [])},
}))

const routes = vi.hoisted(() => ({member: 'station-member' as string | undefined}))
vi.mock('@/composables/useInventoryRoutes', () => ({useInventoryRoutes: () => routes}))

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})

const MIXED = {id: 5, name: 'Gemischt', inventoryType: 'MIXED', homogeneous: true} as Inventory
const EXTERNAL = {id: 6, name: 'Vom Träger', inventoryType: 'EXTERNAL', homogeneous: true} as Inventory

const BUTTON = {
    props: ['disabled'],
    emits: ['click'],
    template: '<button :disabled="disabled" @click="$emit(\'click\')"><slot/></button>',
}

const STUBS = {
    Modal: {template: '<div><slot/></div>'},
    ButtonRow: {template: '<div><slot/></div>'},
    PrimaryButton: BUTTON,
    SecondaryButton: BUTTON,
}

/** Mounts the dialog closed and opens it, as the page does, which is when it starts from its preset. */
async function dialog(props: {presetOwner?: ItemOwner, replacing?: ReplacementSeed} = {}) {
    const wrapper = shallowMount(ProcurementCreateModal, {
        props: {modelValue: false, inventories: [MIXED, EXTERNAL], members: [], ...props},
        global: {plugins: [i18n], stubs: STUBS, renderStubDefaultSlot: true},
    })
    await wrapper.setProps({modelValue: true})
    return wrapper
}

type Dialog = Awaited<ReturnType<typeof dialog>>

function fields(wrapper: Dialog) {
    return wrapper.findComponent(ProcurementFields)
}

async function choose(wrapper: Dialog, values: Record<string, string>) {
    for (const [name, value] of Object.entries(values)) fields(wrapper).vm.$emit(`update:${name}`, value)
    await flushPromises()
}

function submit(wrapper: Dialog) {
    return wrapper.find('[data-testid="procurement-submit"]')
}

/** Whose piece an order brings is asked only where the inventory leaves it open, and only of a station. */
describe('ProcurementCreateModal', () => {
    beforeEach(() => {
        routes.member = 'station-member'
        createProcurement.mockReset().mockResolvedValue({})
        createForStorage.mockReset().mockResolvedValue([])
    })

    it('holds back an order in a mixed inventory until it is given its owner', async () => {
        const wrapper = await dialog()
        await choose(wrapper, {inventoryId: '5', memberId: '3'})

        expect(submit(wrapper).attributes('disabled')).toBeDefined()

        await choose(wrapper, {owner: 'CLUSTER'})
        expect(submit(wrapper).attributes('disabled')).toBeUndefined()
    })

    it('sends the owner for a mixed inventory and leaves it to the type elsewhere', async () => {
        const wrapper = await dialog({presetOwner: 'CLUSTER'})
        await choose(wrapper, {inventoryId: '5', memberId: '3'})
        await submit(wrapper).trigger('click')
        await flushPromises()
        expect(createProcurement).toHaveBeenLastCalledWith(expect.objectContaining({inventoryId: 5, owner: 'CLUSTER'}))

        const external = await dialog({presetOwner: 'CLUSTER'})
        await choose(external, {inventoryId: '6', memberId: '3'})
        await submit(external).trigger('click')
        await flushPromises()
        expect(createProcurement).toHaveBeenLastCalledWith(expect.objectContaining({inventoryId: 6, owner: undefined}))
    })

    it('starts again from the owner it was opened for', async () => {
        const wrapper = await dialog({presetOwner: 'CLUSTER'})
        await choose(wrapper, {owner: 'STATION'})

        await wrapper.setProps({modelValue: false})
        await wrapper.setProps({modelValue: true})

        expect(fields(wrapper).props('owner')).toBe('CLUSTER')
    })

    it('orders for storage without a member, as lines of pieces, and drops the single size menu', async () => {
        const wrapper = await dialog()
        await choose(wrapper, {inventoryId: '6'})

        expect(fields(wrapper).props('asksSize')).toBe(false)
        const lines = wrapper.findComponent(ProcurementStorageLines)
        expect(lines.exists()).toBe(true)
        lines.vm.$emit('update:modelValue', [
            {key: 1, sizeId: '8', quantity: 2, priceCents: 4500, priceInvalid: false},
            {key: 2, sizeId: '7', quantity: 1, priceCents: null, priceInvalid: false},
        ])
        await flushPromises()

        expect(submit(wrapper).attributes('disabled')).toBeUndefined()
        await submit(wrapper).trigger('click')
        await flushPromises()
        expect(createProcurement).not.toHaveBeenCalled()
        expect(createForStorage).toHaveBeenLastCalledWith(expect.objectContaining({
            inventoryId: 6,
            lines: [{sizeId: 8, quantity: 2, priceCents: 4500}, {sizeId: 7, quantity: 1, priceCents: undefined}],
        }))
    })

    it('holds back an order for storage while a line asks for no piece or holds no amount', async () => {
        const wrapper = await dialog()
        await choose(wrapper, {inventoryId: '6'})
        const lines = wrapper.findComponent(ProcurementStorageLines)

        lines.vm.$emit('update:modelValue', [{key: 1, sizeId: '', quantity: 0, priceCents: null, priceInvalid: false}])
        await flushPromises()
        expect(submit(wrapper).attributes('disabled')).toBeDefined()

        lines.vm.$emit('update:modelValue', [{key: 1, sizeId: '', quantity: 1, priceCents: null, priceInvalid: true}])
        await flushPromises()
        expect(submit(wrapper).attributes('disabled')).toBeDefined()
    })

    it('orders one piece for a member the single way', async () => {
        const wrapper = await dialog()
        await choose(wrapper, {inventoryId: '6', memberId: '3'})

        expect(wrapper.findComponent(ProcurementStorageLines).exists()).toBe(false)
        await submit(wrapper).trigger('click')
        await flushPromises()
        expect(createForStorage).not.toHaveBeenCalled()
        expect(createProcurement).toHaveBeenLastCalledWith(expect.objectContaining({inventoryId: 6, memberId: 3}))
    })

    it('asks an association nothing, and its mixed order brings its own piece', async () => {
        routes.member = undefined
        const wrapper = await dialog()
        await choose(wrapper, {inventoryId: '5'})

        expect(fields(wrapper).props('asksOwner')).toBe(false)
        await submit(wrapper).trigger('click')
        await flushPromises()
        expect(createForStorage).toHaveBeenLastCalledWith(expect.objectContaining({inventoryId: 5, owner: 'CLUSTER'}))
    })

    it('starts an order that replaces a piece from that piece, offers only its inventory and sends what it replaces', async () => {
        const wrapper = await dialog({replacing: {itemId: 41, inventoryId: 6, sizeId: null, memberId: 3, notes: 'Ersatz für Jacke (J-1)'}})
        await flushPromises()

        expect(fields(wrapper).props('inventories')).toEqual([EXTERNAL])
        expect(fields(wrapper).props('inventoryId')).toBe('6')
        expect(fields(wrapper).props('memberId')).toBe('3')
        expect(fields(wrapper).props('notes')).toBe('Ersatz für Jacke (J-1)')

        await submit(wrapper).trigger('click')
        await flushPromises()
        expect(createProcurement).toHaveBeenCalledWith(expect.objectContaining({inventoryId: 6, memberId: 3, replacesItemId: 41}))
    })
})
