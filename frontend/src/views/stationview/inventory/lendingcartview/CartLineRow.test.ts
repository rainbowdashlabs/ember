/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {computed} from 'vue'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import type {CartLineView} from '@/api/generated/schema'
import IconButton from '@/components/button/IconButton.vue'
import QuantityStepper from '@/components/input/number/QuantityStepper.vue'
import {ownCatalogSource, type CatalogSource} from '@/components/lending/catalogSource'
import {CATALOG_SOURCE} from '@/composables/useCatalogSource'
import CartLineRow from './CartLineRow.vue'

const i18n = createI18n({
    legacy: false,
    locale: 'de-DE',
    messages: {'de-DE': {
        lendingCartPage: {onlyFree: 'Nur {free} von {quantity} frei', gone: 'weg', singlePiece: 'Einzelstück'},
        lendingOwnList: {remove: '{name} von meiner Liste nehmen'},
        lendingOffer: {unit: {PER_DAY: 'pro Tag'}},
    }, en: {}},
    missingWarn: false,
    fallbackWarn: false,
})

function row(line: Partial<CartLineView>, check?: {free: number; state: 'FREE' | 'SHORT' | 'GONE' | 'UNREACHABLE'}, source?: CatalogSource) {
    const full: CartLineView = {id: 4, stationId: 'b1', stationName: 'Nord', inventoryId: 7, artId: 3, itemId: null, quantity: 3,
        inventoryName: 'Funk', lineName: 'FuG 8b', pictureKey: null, setId: null, price: null, cover: null, ...line}
    const provide = source ? {[CATALOG_SOURCE]: computed(() => source)} : {}
    return mount(CartLineRow, {props: {line: full, check: check && {lineId: 4, ...check}}, global: {plugins: [i18n], provide}})
}

/** One line of the cart with its count, and what is wrong with it after the check. */
describe('CartLineRow', () => {
    it('shows the members\' price of a line on the own list and reads its texts from the source', () => {
        const own = ownCatalogSource('own')
        const priced = row({price: {dayCents: 250, weekendCents: null, weekCents: null, rentalCents: null, note: null},
            cover: {cents: 750, parts: [{unit: 'PER_DAY', count: 3, cents: 750}]}}, undefined, own)

        expect(priced.find('[data-testid="lending-price"]').text()).toContain('2,50')
        expect(priced.find('[data-testid="lending-price-cover"]').exists()).toBe(true)
        expect(priced.findAllComponents(IconButton).map(button => button.props('label'))).toContain('FuG 8b von meiner Liste nehmen')
        expect(row({price: {dayCents: 250, weekendCents: null, weekCents: null, rentalCents: null, note: null}}).find('[data-testid="lending-price"]').exists()).toBe(false)
    })

    it('shows how many are free where fewer are than asked for', () => {
        expect(row({}, {free: 2, state: 'SHORT'}).get('[data-testid="lending-cart-line-problem"]').text()).toBe('Nur 2 von 3 frei')
        expect(row({}, {free: 3, state: 'FREE'}).find('[data-testid="lending-cart-line-problem"]').exists()).toBe(false)
        expect(row({}, {free: 0, state: 'GONE'}).text()).toContain('weg')
    })

    it('marks a set line as asking for the parts of the set, and counts whole sets', () => {
        const set = row({artId: null, itemId: null, setId: 5, lineName: 'Funkpaket'})

        expect(set.find('[data-testid="lending-cart-set-line"]').exists()).toBe(true)
        expect(set.findComponent(QuantityStepper).exists()).toBe(true)
        expect(row({}).find('[data-testid="lending-cart-set-line"]').exists()).toBe(false)
    })

    it('changes a count and removes a line, and shows a piece without a count', async () => {
        const counted = row({})
        await counted.findComponent(QuantityStepper).vm.$emit('update:modelValue', 2)
        expect(counted.emitted('quantity')?.[0]).toEqual([2])
        await counted.findAllComponents(IconButton).at(-1)!.vm.$emit('click')
        expect(counted.emitted('remove')).toHaveLength(1)

        const piece = row({artId: null, itemId: 14, quantity: 1, lineName: 'Catan'})
        expect(piece.findComponent(QuantityStepper).exists()).toBe(false)
        expect(piece.text()).toContain('Einzelstück')
    })
})
