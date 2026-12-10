/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {clearNuxtState} from '#app'
import type {CartLineView, CartView, RemoteProduct} from '@/api/generated/schema'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import QuantityStepper from '@/components/input/number/QuantityStepper.vue'
import type {CatalogSource} from '@/components/lending/catalogSource'
import {useCatalogCart} from '@/composables/useCatalogCart'
import {emptyCartView, stubCatalogSource} from '@/test/catalogSource'
import AddCountToCart from './AddCountToCart.vue'
import AddPieceToCart from './AddPieceToCart.vue'
import AddSetToCart from './AddSetToCart.vue'
import {setContents} from './setContents'

enableAutoUnmount(afterEach)

let source: CatalogSource

function holding(lines: CartLineView[]): CartView {
    return {...emptyCartView(), lines}
}

/** Puts the lines in the source's list, as the product page finds it when it opens. */
async function held(lines: CartLineView[]) {
    vi.mocked(source.cart.read).mockResolvedValue(holding(lines))
    await useCatalogCart(source).load()
}

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {lendingCart: {inCart: '{count} in der Anfrageliste', setsInCartOne: '1 Set in der Anfrageliste', setsInCart: '{count} Sets in der Anfrageliste'}}, en: {}}, missingWarn: false, fallbackWarn: false})

const PRODUCT: RemoteProduct = {
    inventoryId: 7, name: 'Funk', description: '', pictureKey: 'inv', icon: null, color: null, address: null,
    kinds: [{artId: 3, name: 'FuG 8b', description: '', pictureKey: null, icon: null, color: null, free: 4, fields: null, pieces: null}],
    pieces: [{itemId: 14, name: 'Catan', description: '', pictureKey: 'box', free: true, fields: null}],
    sets: [{setId: 5, name: 'Funkpaket', description: '', pictureKey: null, free: 3,
        parts: [{artId: 3, itemId: null, quantity: 2, name: 'FuG 8b'}, {artId: null, itemId: 14, quantity: 1, name: 'Catan'}]}],
    viaGroups: [],
}

function cartLine(line: Partial<CartLineView>): CartLineView {
    return {id: 1, stationId: 'b1', stationName: 'Nord', inventoryId: 7, artId: null, itemId: null, quantity: 1, inventoryName: 'Funk', lineName: '', pictureKey: null, setId: null, priceCents: null, priceUnit: null, priceNote: null, ...line}
}

/** Gear goes in the cart from the product page as a count of a row or as one piece. */
describe('add to cart', () => {
    beforeEach(() => {
        clearNuxtState('useCatalogCart')
        source = stubCatalogSource()
    })

    it('puts the chosen count of a kind in the cart with the photo it was shown with', async () => {
        const wrapper = mount(AddCountToCart, {props: {source, stationId: 'b1', product: PRODUCT, kind: PRODUCT.kinds[0]!}, global: {plugins: [i18n]}})

        expect(wrapper.findComponent(QuantityStepper).props('max')).toBe(4)
        await wrapper.findComponent(QuantityStepper).vm.$emit('update:modelValue', 2)
        await wrapper.findComponent(PrimaryButton).vm.$emit('click')
        await flushPromises()
        expect(source.cart.add).toHaveBeenCalledWith({
            lendingStationUid: 'b1', inventoryId: 7, artId: 3, itemId: null, quantity: 2,
            inventoryName: 'Funk', lineName: 'FuG 8b', pictureKey: 'inv',
        })
    })

    it('puts whole sets in the cart, no more than their kinds still free allow', async () => {
        const wrapper = mount(AddSetToCart, {props: {source, stationId: 'b1', product: PRODUCT, set: PRODUCT.sets[0]!}, global: {plugins: [i18n]}})

        expect(wrapper.findComponent(QuantityStepper).props('max')).toBe(2)
        await wrapper.findComponent(PrimaryButton).vm.$emit('click')
        await flushPromises()
        expect(source.cart.add).toHaveBeenCalledWith({
            lendingStationUid: 'b1', inventoryId: 7, artId: null, itemId: null, setId: 5, quantity: 1,
            inventoryName: 'Funk', lineName: 'Funkpaket', pictureKey: 'inv',
        })
    })

    it('shows the sets held, and takes the gear they hold off the kind and the piece', async () => {
        await held([cartLine({setId: 5, quantity: 1, lineName: 'Funkpaket'})])
        const set = mount(AddSetToCart, {props: {source, stationId: 'b1', product: PRODUCT, set: PRODUCT.sets[0]!}, global: {plugins: [i18n]}})
        const kind = mount(AddCountToCart, {props: {source, stationId: 'b1', product: PRODUCT, kind: PRODUCT.kinds[0]!}, global: {plugins: [i18n]}})
        const piece = mount(AddPieceToCart, {props: {source, stationId: 'b1', product: PRODUCT, piece: PRODUCT.pieces[0]!}, global: {plugins: [i18n]}})

        expect(set.get('[data-testid="lending-row-in-cart"]').text()).toBe('1 Set in der Anfrageliste')
        expect(set.findComponent(PrimaryButton).attributes('disabled')).toBeDefined()
        expect(kind.findComponent(QuantityStepper).props('max')).toBe(2)
        expect(piece.find('[data-testid="lending-piece-in-cart"]').exists()).toBe(true)
    })

    it('names what a set holds, a kind with its number and a piece by name', () => {
        expect(setContents(PRODUCT.sets[0]!)).toBe('2× FuG 8b, Catan')
    })

    it('does not count a set line as a count of the copies row', async () => {
        await held([cartLine({setId: 5, quantity: 2})])
        const copies = {...PRODUCT.kinds[0]!, artId: null, name: ''}
        const wrapper = mount(AddCountToCart, {props: {source, stationId: 'b1', product: PRODUCT, kind: copies}, global: {plugins: [i18n]}})

        expect(wrapper.find('[data-testid="lending-row-in-cart"]').exists()).toBe(false)
    })

    it('shows how many of a kind the cart holds, and offers nothing to put in where none is free', async () => {
        await held([cartLine({artId: 3, quantity: 2}), cartLine({id: 2, artId: 5, quantity: 9})])
        const wrapper = mount(AddCountToCart, {props: {source, stationId: 'b1', product: PRODUCT, kind: {...PRODUCT.kinds[0]!, free: 0}}, global: {plugins: [i18n]}})

        expect(wrapper.get('[data-testid="lending-row-in-cart"]').text()).toContain('2')
        const room = mount(AddCountToCart, {props: {source, stationId: 'b1', product: PRODUCT, kind: PRODUCT.kinds[0]!}, global: {plugins: [i18n]}})
        expect(room.findComponent(QuantityStepper).props('max')).toBe(2)
        expect(wrapper.findComponent(PrimaryButton).attributes('disabled')).toBeDefined()
    })

    it('puts a piece in once and then shows it is in the cart', async () => {
        vi.mocked(source.cart.add).mockResolvedValue(holding([cartLine({itemId: 14})]))
        const wrapper = mount(AddPieceToCart, {props: {source, stationId: 'b1', product: PRODUCT, piece: PRODUCT.pieces[0]!}, global: {plugins: [i18n]}})

        await wrapper.findComponent(SecondaryButton).vm.$emit('click')
        await flushPromises()
        expect(source.cart.add).toHaveBeenCalledWith(expect.objectContaining({itemId: 14, artId: null, quantity: 1, lineName: 'Catan', pictureKey: 'box'}))
        expect(wrapper.find('[data-testid="lending-piece-in-cart"]').exists()).toBe(true)
    })
})
