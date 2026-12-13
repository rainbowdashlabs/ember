/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, shallowMount} from '@vue/test-utils'
import {ref} from 'vue'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {clearNuxtState} from '#app'
import type {CartDetails, CartLineView, CartView, CheckoutView, OwnLoanView} from '@/api/generated/schema'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import {mergedCatalogSource, type CatalogSource} from '@/components/lending/catalogSource'
import StationBadge from '@/components/badge/StationBadge.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {stubCatalogSource} from '@/test/catalogSource'
import CartDetailsForm from './lendingcartview/CartDetailsForm.vue'
import CartLineRow from './lendingcartview/CartLineRow.vue'
import CheckoutOutcome from './lendingcartview/CheckoutOutcome.vue'
import LendingCartView from './LendingCartView.vue'

enableAutoUnmount(afterEach)

const checkCart = vi.fn()
const checkoutCart = vi.fn()
const setDetails = vi.fn()
let stored: CartView
let source: CatalogSource

/** A list kept the way the server keeps it: every change answers with the whole list. */
function keptCart(): CatalogSource {
    return stubCatalogSource({cart: {
        read: vi.fn(async () => stored),
        setQuantity: vi.fn(async (lineId: number, quantity: number) => {
            stored = {...stored, lines: stored.lines.map(entry => entry.id === lineId ? {...entry, quantity} : entry)}
            return stored
        }),
        remove: vi.fn(async (lineId: number) => {
            stored = {...stored, lines: stored.lines.filter(entry => entry.id !== lineId)}
            return stored
        }),
        setDetails: vi.fn(async (details: CartDetails) => {
            setDetails(details)
            stored = {...stored, dateFrom: details.dateFrom ?? null, dateTo: details.dateTo ?? null}
            return stored
        }),
        check: () => checkCart(),
        checkout: () => checkoutCart(),
    }})
}

const query = ref<Record<string, string>>({station: 'own'})
vi.mock('vue-router', async original => ({
    ...(await original<typeof import('vue-router')>()),
    useRoute: () => ({query: query.value}),
    useRouter: () => ({push: vi.fn(), resolve: () => ({href: '/x'})}),
}))

const i18n = createI18n({
    legacy: false,
    locale: 'de-DE',
    messages: {'de-DE': {
        lendingOwn: {listEstimate: 'Voraussichtlich {price}'},
        lendingOwnList: {groupTitle: 'Für dich bei der eigenen Organisation'},
        lendingCartPage: {requestTo: 'Anfrage an'},
    }, en: {}},
    missingWarn: false,
    fallbackWarn: false,
})

function line(id: number, stationId: string): CartLineView {
    return {id, stationId, stationName: stationId, inventoryId: 7, artId: 3, itemId: null, quantity: 1, inventoryName: 'Funk', lineName: '', pictureKey: null, setId: null, price: null, cover: null}
}

async function page() {
    const wrapper = shallowMount(LendingCartView, {props: {source}, global: {plugins: [i18n], renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

function sendButton(wrapper: Awaited<ReturnType<typeof page>>) {
    return wrapper.findAllComponents(PrimaryButton).find(button => button.attributes('data-testid') === 'lending-cart-send')!
}

function sendable(wrapper: Awaited<ReturnType<typeof page>>): boolean {
    return sendButton(wrapper).attributes('disabled') !== 'true'
}

/** The cart page asks the stations what is free and sends only a cart that is free on a chosen day. */
describe('LendingCartView', () => {
    beforeEach(() => {
        clearNuxtState('useCatalogCart')
        stored = {dateFrom: '2030-06-12', dateTo: null, occasion: '', note: '', estimateCents: null, longestDays: null, depositCents: null, lines: [line(1, 'a'), line(2, 'b')]}
        source = keptCart()
        checkCart.mockReset().mockResolvedValue([
            {lineId: 1, free: 1, state: 'FREE'},
            {lineId: 2, free: 0, state: 'SHORT'},
        ])
        checkoutCart.mockReset()
        setDetails.mockReset()
        query.value = {station: 'own'}
    })

    it('takes the days chosen in the catalog into a cart without days', async () => {
        stored = {...stored, dateFrom: null, occasion: 'Fest'}
        query.value = {station: 'own', from: '2030-06-12', to: '2030-06-14'}
        await page()

        expect(setDetails).toHaveBeenCalledWith({dateFrom: '2030-06-12', dateTo: '2030-06-14', occasion: 'Fest', note: ''})
    })

    it('keeps the days of a cart that has its own', async () => {
        query.value = {station: 'own', from: '2030-07-01'}
        await page()

        expect(setDetails).not.toHaveBeenCalled()
    })

    it('shows the estimate of the list only where the catalog carries prices, and the deposit it asks', async () => {
        stored = {...stored, estimateCents: 4500, depositCents: 3000}
        expect((await page()).find('[data-testid="lending-cart-estimate"]').exists()).toBe(false)

        source = {...keptCart(), showsPrices: true}
        const priced = await page()
        expect(priced.find('[data-testid="lending-cart-estimate"]').text()).toContain('45,00')
        expect(priced.find('[data-testid="lending-cart-deposit"]').exists()).toBe(true)
    })

    it('heads the own station\'s lines of a manager\'s list as the manager\'s own, beside the partner\'s request', async () => {
        const partners = stubCatalogSource({key: 'partners', stationUid: null, cart: {read: vi.fn(async () => ({...stored, lines: [line(1, 'b')]}))}})
        const own = stubCatalogSource({
            key: 'own', stationUid: 'own-uid', showsStations: false,
            labels: {...partners.labels, list: {...partners.labels.list, groupTitle: 'lendingOwnList.groupTitle'}},
            cart: {read: vi.fn(async () => ({...stored, lines: [line(2, 'own-uid')]}))},
        })
        source = mergedCatalogSource(partners, own)
        const wrapper = await page()
        const groups = wrapper.findAll('[data-testid="lending-cart-station"]')

        expect(groups.map(group => group.findComponent(SubHeader).text())).toEqual(['Anfrage an', 'Für dich bei der eigenen Organisation'])
        expect(groups.map(group => group.findComponent(StationBadge).exists())).toEqual([true, false])
    })

    it('marks a line by what the stations answered and holds sending back', async () => {
        const wrapper = await page()

        expect(wrapper.findAllComponents(CartLineRow).map(row => row.props('check')?.state)).toEqual(['FREE', 'SHORT'])
        expect(sendable(wrapper)).toBe(false)
    })

    it('sends a cart that is free in full and shows what was sent', async () => {
        checkCart.mockResolvedValue([{lineId: 1, free: 1, state: 'FREE'}, {lineId: 2, free: 1, state: 'FREE'}])
        const outcome: CheckoutView = {sent: [], failed: ['b'], notesMissing: []}
        const loans = [{id: 9} as OwnLoanView]
        checkoutCart.mockResolvedValue({outcome, loans})
        const wrapper = await page()

        expect(sendable(wrapper)).toBe(true)
        await sendButton(wrapper).vm.$emit('click')
        await flushPromises()
        expect(checkoutCart).toHaveBeenCalled()
        expect(source.cart.read).toHaveBeenCalledTimes(2)
        expect(wrapper.findComponent(CheckoutOutcome).props('outcome')).toEqual(outcome)
        expect(wrapper.findComponent(CheckoutOutcome).props('loans')).toEqual(loans)
    })

    it('counts a changed quantity from the last check without asking the stations again', async () => {
        const wrapper = await page()

        await wrapper.findAllComponents(CartLineRow)[0]!.vm.$emit('quantity', 2)
        await flushPromises()

        expect(checkCart).toHaveBeenCalledTimes(1)
        expect(wrapper.findAllComponents(CartLineRow).map(row => row.props('check')?.state)).toEqual(['SHORT', 'SHORT'])
    })

    it('asks the stations again when the days change, and not for a note', async () => {
        const wrapper = await page()
        const form = wrapper.findComponent(CartDetailsForm)

        await form.vm.$emit('change', {dateFrom: '2030-06-12', dateTo: null, occasion: '', note: 'Abholung freitags'})
        await new Promise(resolve => setTimeout(resolve, 450))
        await flushPromises()
        expect(checkCart).toHaveBeenCalledTimes(1)

        await form.vm.$emit('change', {dateFrom: '2030-06-13', dateTo: null, occasion: '', note: 'Abholung freitags'})
        await new Promise(resolve => setTimeout(resolve, 450))
        await flushPromises()
        expect(checkCart).toHaveBeenCalledTimes(2)
    })

    it('holds sending back while changed days wait for their check', async () => {
        checkCart.mockResolvedValue([{lineId: 1, free: 1, state: 'FREE'}, {lineId: 2, free: 1, state: 'FREE'}])
        const wrapper = await page()
        expect(sendable(wrapper)).toBe(true)

        await wrapper.findComponent(CartDetailsForm).vm.$emit('change', {dateFrom: '2030-06-13', dateTo: null, occasion: '', note: ''})
        await flushPromises()
        expect(sendable(wrapper)).toBe(false)

        await new Promise(resolve => setTimeout(resolve, 450))
        await flushPromises()
        expect(sendable(wrapper)).toBe(true)
    })

    it('checks again on coming back to the page only once the last check is older than a minute', async () => {
        await page()
        window.dispatchEvent(new Event('focus'))
        await flushPromises()
        expect(checkCart).toHaveBeenCalledTimes(1)

        const now = Date.now()
        const clock = vi.spyOn(Date, 'now').mockReturnValue(now + 61_000)
        try {
            window.dispatchEvent(new Event('focus'))
            await flushPromises()
            expect(checkCart).toHaveBeenCalledTimes(2)
        } finally {
            clock.mockRestore()
        }
    })

    it('drops a removed line from what is checked', async () => {
        const wrapper = await page()
        await wrapper.findAllComponents(CartLineRow)[1]!.vm.$emit('remove')
        await flushPromises()

        expect(wrapper.findAllComponents(CartLineRow).map(row => row.props('check')?.state)).toEqual(['FREE'])
        expect(sendable(wrapper)).toBe(true)
        expect(checkCart).toHaveBeenCalledTimes(1)
    })

    it('holds a cart without a first day back without asking anybody to send', async () => {
        stored = {...stored, dateFrom: null}
        checkCart.mockResolvedValue([{lineId: 1, free: 1, state: 'FREE'}, {lineId: 2, free: 1, state: 'FREE'}])
        const wrapper = await page()

        expect(wrapper.get('[data-testid="lending-cart-block"]').text()).toBe('lendingCartPage.needsDay')
        expect(sendable(wrapper)).toBe(false)
    })
})
