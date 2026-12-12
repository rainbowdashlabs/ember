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
import type {OfferLevel} from './lendingofferview/offerRows'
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
const query = {filter: ref('all'), viewAs: ref(''), audience: ref('PARTNERS')}
vi.mock('@/composables/useRouteQueryRef', () => ({useRouteQueryRef: (key: 'filter' | 'viewAs' | 'audience') => query[key]}))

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

/** The offer page filters by its address, reads through a partner, and gathers rows for bulk changes. */
describe('LendingOfferView', () => {
    beforeEach(() => {
        query.filter.value = 'all'
        query.viewAs.value = ''
        query.audience.value = 'PARTNERS'
        getOffer.mockReset().mockResolvedValue([product(1, true), product(2, false)])
        listTerms.mockReset().mockResolvedValue([])
        getLendingSettings.mockReset().mockResolvedValue({longestDays: 14})
        granted.all = true
        listPartners.mockReset().mockResolvedValue([{partner: {id: 9}, partnerStationName: 'Nord'}])
    })

    it('reads the offer again after a change and the partners only once', async () => {
        const wrapper = await view()
        wrapper.findAllComponents(OfferCard)[0]!.vm.$emit('changed')
        await flushPromises()

        expect(getOffer).toHaveBeenCalledTimes(4)
        expect(getOffer).toHaveBeenLastCalledWith({audience: 'PARTNERS', partnerId: undefined, viewAs: false})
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

    it('narrows to what the filter asks for', async () => {
        const wrapper = await view()
        expect(wrapper.findAllComponents(OfferCard)).toHaveLength(2)

        query.filter.value = 'notOffered'
        await flushPromises()
        expect(wrapper.findAllComponents(OfferCard).map(card => card.props('product').inventoryId)).toEqual([2])
    })

    it('reads the offer again through the partner chosen', async () => {
        await view()
        getOffer.mockClear()
        query.viewAs.value = '9'
        await flushPromises()
        expect(getOffer).toHaveBeenCalledWith({audience: 'PARTNERS', partnerId: 9, viewAs: false})
        expect(getOffer).toHaveBeenCalledTimes(1)
        expect(listTerms).not.toHaveBeenCalled()

        query.viewAs.value = 'true'
        await flushPromises()
        expect(getOffer).toHaveBeenLastCalledWith({audience: 'PARTNERS', partnerId: undefined, viewAs: false})
    })

    it('edits the members with their terms beside the public price, and marks how the other levels offer each row', async () => {
        getOffer.mockImplementation(async (reading: {audience: string}) =>
            [product(1, reading.audience !== 'PUBLIC'), product(2, reading.audience === 'PARTNERS')])
        listTerms.mockImplementation(async (audience: string) => [{id: 1, audience, inventoryId: 1, artId: null, itemId: null,
            price: {dayCents: audience === 'MEMBERS' ? 1000 : 5000, weekendCents: null, weekCents: null, rentalCents: null, note: null},
            maxPerRequest: null, longestDays: null, position: 0}])
        query.audience.value = 'MEMBERS'
        const wrapper = await view()

        expect(listTerms).toHaveBeenCalledWith('MEMBERS')
        expect(listTerms).toHaveBeenCalledWith('PUBLIC')
        const level = wrapper.findComponent(OfferCard).props('level') as OfferLevel
        expect(level.audience).toBe('MEMBERS')
        expect(level.terms.get('inventory:1')?.price.dayCents).toBe(1000)
        expect(level.otherTerms?.terms.get('inventory:1')?.price.dayCents).toBe(5000)
        expect(level.others.map(other => [other.audience, other.marks.get('inventory:2')]))
            .toEqual([['PARTNERS', 'all'], ['PUBLIC', 'none']])
    })

    it('reads the offer as a member sees it', async () => {
        query.audience.value = 'MEMBERS'
        await view()
        getOffer.mockClear()

        query.viewAs.value = 'true'
        await flushPromises()
        expect(getOffer).toHaveBeenCalledWith({audience: 'MEMBERS', partnerId: undefined, viewAs: true})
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
