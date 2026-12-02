/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import {createI18n} from 'vue-i18n'
import ProcurementEntryRow from './ProcurementEntryRow.vue'
import {testOrder} from './testOrders'

vi.mock('@/composables/useInventoryRoutes', () => ({useInventoryRoutes: () => ({member: 'station-member'})}))

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})

function row(orderedAt: string | null) {
    return mount(ProcurementEntryRow, {
        props: {entry: testOrder({id: 4, orderedAt}), canManageProcurement: true},
        global: {plugins: [i18n], stubs: {ProcurementEntryDetails: true}},
    })
}

/** A planned order is marked ordered from its row, and an ordered one put back to planned. */
describe('ProcurementEntryRow', () => {
    it('marks a planned order ordered', async () => {
        const planned = row(null)
        const toggle = planned.find('[data-testid="procurement-ordered"]')

        expect(toggle.text()).toBe('procurement.markOrdered')
        await toggle.trigger('click')
        expect(planned.emitted('ordered')).toEqual([[4, true]])
    })

    it('puts an ordered order back to planned', async () => {
        const ordered = row('2026-05-03T08:00:00Z')
        const toggle = ordered.find('[data-testid="procurement-ordered"]')

        expect(toggle.text()).toBe('procurement.markPlanned')
        await toggle.trigger('click')
        expect(ordered.emitted('ordered')).toEqual([[4, false]])
    })
})
