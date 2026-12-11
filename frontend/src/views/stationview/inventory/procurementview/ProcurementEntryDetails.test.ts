/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import ProcurementEntryDetails from './ProcurementEntryDetails.vue'
import {testOrder} from './testOrders'
import {InvoiceStatus, type ItemOwner, type ProcurementResponse} from '@/api/generated/schema'

const routes = vi.hoisted(() => ({member: 'station-member' as string | undefined, movement: 'station-movement'}))

vi.mock('@/composables/useInventoryRoutes', () => ({useInventoryRoutes: () => routes}))

const i18n = createI18n({
    legacy: false,
    locale: 'de-DE',
    missingWarn: false,
    fallbackWarn: false,
    messages: {'de-DE': {}, en: {}},
})

function order(movementId: number | null, owner: ItemOwner = 'STATION'): ProcurementResponse {
    return testOrder({movementId, owner})
}

/** What an order shows about itself on the procurement page. */
describe('ProcurementEntryDetails', () => {
    it('leads to the swap an order is waiting for, and nowhere for an order of its own', () => {
        const forSwap = mount(ProcurementEntryDetails, {global: {plugins: [i18n]}, props: {entry: order(31)}})
        const ownOrder = mount(ProcurementEntryDetails, {global: {plugins: [i18n]}, props: {entry: order(null)}})

        expect(forSwap.find('[data-testid="procurement-for-swap"]').exists()).toBe(true)
        expect(ownOrder.find('[data-testid="procurement-for-swap"]').exists()).toBe(false)
    })

    it('marks a station\'s order of the association\'s piece as asked of the association', () => {
        const asked = mount(ProcurementEntryDetails, {global: {plugins: [i18n]}, props: {entry: order(null, 'CLUSTER')}})
        const own = mount(ProcurementEntryDetails, {global: {plugins: [i18n]}, props: {entry: order(null)}})

        expect(asked.find('[data-testid="procurement-from-association"]').exists()).toBe(true)
        expect(own.find('[data-testid="procurement-from-association"]').exists()).toBe(false)
    })

    it('leaves the mark out on an association\'s own list, where every piece is its own', () => {
        routes.member = undefined
        try {
            const wrapper = mount(ProcurementEntryDetails, {
                global: {plugins: [i18n]},
                props: {entry: order(null, 'CLUSTER')},
            })

            expect(wrapper.find('[data-testid="procurement-from-association"]').exists()).toBe(false)
        } finally {
            routes.member = 'station-member'
        }
    })

    it('shows an open order as planned until it is ordered, and when and by whom it was ordered', () => {
        const planned = mount(ProcurementEntryDetails, {global: {plugins: [i18n]}, props: {entry: testOrder()}})
        const ordered = mount(ProcurementEntryDetails, {
            global: {plugins: [i18n]},
            props: {entry: testOrder({orderedAt: '2026-05-03T08:00:00Z', orderedByName: 'Rita'})},
        })

        expect(planned.find('[data-testid="procurement-stage"]').text()).toBe('procurement.planned')
        expect(ordered.find('[data-testid="procurement-stage"]').text()).toBe('procurement.ordered')
        expect(ordered.text()).toContain('procurement.orderedOnBy')
    })

    it('names the lost or damaged piece an order replaces', () => {
        const replacing = mount(ProcurementEntryDetails, {
            global: {plugins: [i18n]},
            props: {entry: testOrder({replaces: {id: 9, name: 'Jacke', internalId: 'J-1', lost: true}})},
        })

        expect(replacing.find('[data-testid="procurement-replaces"]').text()).toBe('procurement.replacesLost')
    })

    it('shows the invoice of an order only where the station keeps its finances, and its price either way', () => {
        const invoice = {status: InvoiceStatus.OPEN, procurements: 1, readable: false, id: null, invoiceNumber: null, counterpartyName: null, amountCents: null}
        const entry = testOrder({priceCents: 4_590, invoice})
        const withFinances = mount(ProcurementEntryDetails, {global: {plugins: [i18n]}, props: {entry, withFinances: true}})
        const without = mount(ProcurementEntryDetails, {global: {plugins: [i18n]}, props: {entry}})

        expect(withFinances.find('[data-testid="procurement-invoice"]').exists()).toBe(true)
        expect(without.find('[data-testid="procurement-invoice"]').exists()).toBe(false)
        expect(without.find('[data-testid="procurement-price-shown"]').exists()).toBe(true)
    })

    it('shows the budget by name to its readers, that one is chosen to everybody else, and whether the reimbursement is paid', () => {
        const readable = testOrder({budget: {readable: true, budgetId: 7, name: 'Westen', categoryName: 'Ausrüstung', year: 2026}, reimbursement: {paid: true}})
        const hidden = testOrder({budget: {readable: false, budgetId: null, name: null, categoryName: null, year: null}})
        const shown = mount(ProcurementEntryDetails, {global: {plugins: [i18n]}, props: {entry: readable, withFinances: true}})
        const withheld = mount(ProcurementEntryDetails, {global: {plugins: [i18n]}, props: {entry: hidden, withFinances: true}})
        const without = mount(ProcurementEntryDetails, {global: {plugins: [i18n]}, props: {entry: readable}})

        expect(shown.find('[data-testid="procurement-budget"]').text()).toContain('Westen (Ausrüstung)')
        expect(shown.find('[data-testid="procurement-reimbursement-paid"]').exists()).toBe(true)
        expect(withheld.find('[data-testid="procurement-budget"]').text()).toContain('procurement.budgetChosen')
        expect(without.find('[data-testid="procurement-budget"]').exists()).toBe(false)
        expect(without.find('[data-testid="procurement-reimbursement"]').exists()).toBe(false)
    })
})
