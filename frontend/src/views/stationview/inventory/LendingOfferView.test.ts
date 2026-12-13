/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, shallowMount} from '@vue/test-utils'
import {ref} from 'vue'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import type {OfferProduct} from '@/api/generated/schema'
import BulkActions from './lendingofferview/BulkActions.vue'
import OfferCard from './lendingofferview/OfferCard.vue'
import LendingPeriodCard from './lendingofferview/LendingPeriodCard.vue'
import type {OfferLevels} from './lendingofferview/offerRows'
import LendingOfferView from './LendingOfferView.vue'

enableAutoUnmount(afterEach)

const getOffer = vi.fn()
vi.mock('@/api/lending', () => ({getOffer: (reading: unknown) => getOffer(reading)}))
const listTerms = vi.fn()
const getLendingSettings = vi.fn()
vi.mock('@/api/lendingTerms', () => ({
    listTerms: (audience: string) => listTerms(audience),
    getLendingSettings: () => getLendingSettings(),
}))
const listPartners = vi.fn()
vi.mock('@/api/federation', () => ({listPartners: () => listPartners()}))
vi.mock('@/api/federationGroups', () => ({
    overview: () => Promise.resolve({groups: [], waiting: []}),
    detail: () => Promise.resolve({members: []}),
}))
const granted = {all: true}
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({loaded: ref(true), hasPermission: (permission: string) => granted.all || permission !== 'INVENTORY_LENDING_MANAGER'}),
}))
const query = {filter: ref('all'), viewAs: ref('')}
vi.mock('@/composables/useRouteQueryRef', () => ({useRouteQueryRef: (key: 'filter' | 'viewAs') => query[key]}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function product(inventoryId: number, offered: boolean): OfferProduct {
    return {inventoryId, name: `P${inventoryId}`, description: '', pictureKey: null, icon: null, color: null, homogeneous: true,
        pieceCount: 1, share: offered ? {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: [], groups: []} : null, offered, visible: null, kinds: [], pieces: [], sets: []}
}

async function view() {
    const wrapper = shallowMount(LendingOfferView, {global: {plugins: [i18n], renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

/** The offer page reads every level at once, filters by its address, reads through a borrower, and gathers rows for bulk changes. */
describe('LendingOfferView', () => {
    beforeEach(() => {
        query.filter.value = 'all'
        query.viewAs.value = ''
        getOffer.mockReset().mockResolvedValue([product(1, true), product(2, false)])
        listTerms.mockReset().mockResolvedValue([])
        getLendingSettings.mockReset().mockResolvedValue({longestDays: 14})
        granted.all = true
        listPartners.mockReset().mockResolvedValue([{partner: {id: 9}, partnerStationName: 'Nord'}])
    })

    it('reads every level again after a change and the partners only once', async () => {
        const wrapper = await view()
        expect(getOffer).toHaveBeenCalledTimes(3)
        wrapper.findAllComponents(OfferCard)[0]!.vm.$emit('changed')
        await flushPromises()

        expect(getOffer).toHaveBeenCalledTimes(6)
        for (const audience of ['PARTNERS', 'MEMBERS', 'PUBLIC']) expect(getOffer).toHaveBeenCalledWith({audience})
        expect(listTerms).toHaveBeenCalledWith('MEMBERS')
        expect(listTerms).toHaveBeenCalledWith('PUBLIC')
        expect(listPartners).toHaveBeenCalledTimes(1)
    })

    it('keeps the cards in place while it reads the offer again, so a dialog opened from one stays open', async () => {
        const wrapper = await view()
        const card = wrapper.findAllComponents(OfferCard)[0]!
        getOffer.mockReturnValue(new Promise(() => {}))

        card.vm.$emit('changed')
        await flushPromises()

        expect(wrapper.findAllComponents(OfferCard)).toHaveLength(2)
        expect(card.exists()).toBe(true)
    })

    it('shows a product offered to members only under "offered", and narrows to one level', async () => {
        getOffer.mockImplementation(async (reading: {audience: string}) =>
            [product(1, reading.audience === 'MEMBERS'), product(2, false)])
        const wrapper = await view()
        const ids = () => wrapper.findAllComponents(OfferCard).map(card => card.props('product').inventoryId)

        query.filter.value = 'offered'
        await flushPromises()
        expect(ids()).toEqual([1])
        query.filter.value = 'notOffered'
        await flushPromises()
        expect(ids()).toEqual([2])
        query.filter.value = 'PARTNERS'
        await flushPromises()
        expect(ids()).toEqual([])
        query.filter.value = 'MEMBERS'
        await flushPromises()
        expect(ids()).toEqual([1])
    })

    it('hands every card the rules and terms of all three levels', async () => {
        getOffer.mockImplementation(async (reading: {audience: string}) =>
            [product(1, reading.audience !== 'PUBLIC'), product(2, reading.audience === 'PARTNERS')])
        listTerms.mockImplementation(async (audience: string) => [{id: 1, audience, inventoryId: 1, artId: null, itemId: null,
            price: {dayCents: audience === 'MEMBERS' ? 1000 : 5000, weekendCents: null, weekCents: null, rentalCents: null, note: null},
            maxPerRequest: null, longestDays: null, position: 0}])
        const wrapper = await view()

        const levels = wrapper.findComponent(OfferCard).props('levels') as OfferLevels
        expect(levels.terms.get('MEMBERS')?.get('inventory:1')?.price.dayCents).toBe(1000)
        expect(levels.terms.get('PUBLIC')?.get('inventory:1')?.price.dayCents).toBe(5000)
        expect(levels.shares.get('PARTNERS')?.get('inventory:2')).not.toBeNull()
        expect(levels.shares.get('PUBLIC')?.get('inventory:2')).toBeNull()
    })

    it('reads the offer as a partner, a member or the public sees it', async () => {
        const wrapper = await view()
        getOffer.mockClear()

        query.viewAs.value = '9'
        await flushPromises()
        expect(getOffer).toHaveBeenCalledWith({audience: 'PARTNERS', partnerId: 9, viewAs: false})

        query.viewAs.value = 'MEMBERS'
        await flushPromises()
        expect(getOffer).toHaveBeenCalledWith({audience: 'MEMBERS', partnerId: undefined, viewAs: true})
        expect(wrapper.findComponent(OfferCard).props('viewedAt')).toBe('MEMBERS')
    })

    it('gathers ticked rows for the bulk actions', async () => {
        const wrapper = await view()
        expect(wrapper.findComponent(BulkActions).exists()).toBe(false)

        wrapper.findAllComponents(OfferCard)[1]!.vm.$emit('toggle', 'inventory:2', true)
        await flushPromises()
        expect(wrapper.findComponent(BulkActions).props('rows').map((row: {key: string}) => row.key)).toEqual(['inventory:2'])
    })

    it('shows the station\'s longest period to those who manage lending only', async () => {
        expect((await view()).findComponent(LendingPeriodCard).exists()).toBe(true)

        granted.all = false
        expect((await view()).findComponent(LendingPeriodCard).exists()).toBe(false)
    })
})
