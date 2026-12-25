/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import {createI18n} from 'vue-i18n'
import ProcurementList from './ProcurementList.vue'
import {testOrder} from './testOrders'

vi.mock('@/composables/useInventoryRoutes', () => ({useInventoryRoutes: () => ({member: 'station-member'})}))

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})

function list(selectable: boolean, selected: number[] = []) {
    return mount(ProcurementList, {
        props: {
            entries: [testOrder({id: 1}), testOrder({id: 2})],
            canManageProcurement: true,
            selectable,
            selected,
        },
        global: {plugins: [i18n], stubs: {ProcurementEntryDetails: true}},
    })
}

/** Orders are chosen for one invoice by their boxes, which show only where choosing is possible. */
describe('ProcurementList', () => {
    it('shows no boxes where orders cannot be chosen', () => {
        expect(list(false).find('[data-testid="procurement-select"]').exists()).toBe(false)
    })

    it('adds a chosen order and lets a chosen one go', async () => {
        const wrapper = list(true, [2])
        const boxes = wrapper.findAll('[data-testid="procurement-select"]')
        expect((boxes[1]!.element as HTMLInputElement).checked).toBe(true)

        await boxes[0]!.setValue(true)
        expect(wrapper.emitted('update:selected')?.at(-1)).toEqual([[2, 1]])

        await boxes[1]!.setValue(false)
        expect(wrapper.emitted('update:selected')?.at(-1)).toEqual([[1]])
    })
})
