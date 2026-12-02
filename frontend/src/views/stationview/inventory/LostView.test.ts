/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {createI18n} from 'vue-i18n'
import LostView from './LostView.vue'

const markReplaced = vi.fn()
const markFound = vi.fn()
const listItems = vi.fn()
const listOpen = vi.fn()
vi.mock('@/api', () => ({
    inventory: {
        listInventories: vi.fn(async () => [{id: 3, name: 'Jacken', inventoryType: 'INTERNAL', hasSizes: false, homogeneous: true}]),
        listItems: () => listItems(),
        listSizes: vi.fn(async () => []),
        markReplaced: (id: number) => markReplaced(id),
        markFound: (id: number) => markFound(id),
    },
    stationMembers: {listMembers: vi.fn(async () => [{id: 21, name: 'Rita Ersatz', identity: null}])},
    procurement: {listOpen: () => listOpen()},
}))

const session = vi.hoisted(() => ({edits: true, procures: false}))
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({
        hasPermission: (permission: string) => permission === 'INVENTORY_EDIT' ? session.edits : session.procures,
        isModuleEnabled: () => session.procures,
    }),
}))
vi.mock('@/util/toast', () => ({showToast: vi.fn()}))
vi.mock('vue-router', async (original) => ({
    ...await original<typeof import('vue-router')>(),
    useRouter: () => ({resolve: () => ({href: '/station/inventory/procurement'})}),
}))

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})

const STUBS = {
    ViewContent: {template: '<div><slot/></div>'},
    AsyncSection: {template: '<div><slot/></div>'},
    LostTable: {props: ['items'], template: '<div><div v-for="row in items" :key="row.item.id"><slot name="actions" :row="row"/></div></div>'},
    ButtonRow: {template: '<div><slot/></div>'},
    ConfirmDeleteModal: {props: ['modelValue'], emits: ['confirm'], template: '<button v-if="modelValue" data-testid="confirm" @click="$emit(\'confirm\')"/>'},
}

function view() {
    return mount(LostView, {global: {plugins: [i18n], stubs: STUBS}})
}

/** Whoever edits the inventory books a lost piece as replaced or as found again from the list. */
describe('LostView', () => {
    beforeEach(() => {
        session.edits = true
        session.procures = false
        listOpen.mockReset().mockResolvedValue([])
        markReplaced.mockReset().mockResolvedValue({})
        markFound.mockReset().mockResolvedValue({})
        listItems.mockReset().mockResolvedValue([
            {id: 41, inventoryId: 3, name: 'Jacke', internalId: 'J-1', lostAt: '2026-05-01T08:00:00Z', assignedTo: 21, sizeId: null},
            {id: 42, inventoryId: 3, name: 'Jacke', internalId: 'J-2', lostAt: null, assignedTo: null, sizeId: null},
        ])
    })

    it('books a piece as replaced once asked, and as found again at once', async () => {
        const wrapper = view()
        await flushPromises()

        expect(wrapper.findAll('[data-testid="lost-replaced"]')).toHaveLength(1)
        await wrapper.find('[data-testid="lost-replaced"]').trigger('click')
        expect(markReplaced).not.toHaveBeenCalled()
        await wrapper.find('[data-testid="confirm"]').trigger('click')
        await flushPromises()
        expect(markReplaced).toHaveBeenCalledWith(41)

        await wrapper.find('[data-testid="lost-found"]').trigger('click')
        await flushPromises()
        expect(markFound).toHaveBeenCalledWith(41)
    })

    it('offers neither to whoever only reads the inventory', async () => {
        session.edits = false
        const wrapper = view()
        await flushPromises()

        expect(wrapper.find('[data-testid="lost-replaced"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="lost-found"]').exists()).toBe(false)
    })

    it('shows how far the order replacing a lost piece has come and offers one for the others', async () => {
        session.procures = true
        listItems.mockResolvedValue([
            {id: 41, inventoryId: 3, name: 'Jacke', internalId: 'J-1', lostAt: '2026-05-01T08:00:00Z', assignedTo: 21, sizeId: null},
            {id: 43, inventoryId: 3, name: 'Jacke', internalId: 'J-3', lostAt: '2026-05-02T08:00:00Z', assignedTo: null, sizeId: null},
        ])
        listOpen.mockResolvedValue([{id: 9, replaces: {id: 41, name: 'Jacke', internalId: 'J-1', lost: true}, orderedAt: '2026-05-03T08:00:00Z'}])
        const wrapper = view()
        await flushPromises()

        expect(wrapper.findAll('[data-testid="replacement-stage"]').map(stage => stage.text())).toEqual(['procurement.replacementOrdered'])
        expect(wrapper.findAll('[data-testid="replacement-procure"]')).toHaveLength(1)
    })
})
