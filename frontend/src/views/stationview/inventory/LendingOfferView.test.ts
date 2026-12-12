/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {ref} from 'vue'
import {createI18n} from 'vue-i18n'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {OfferProduct} from '@/api/generated/schema'
import BulkActions from './lendingofferview/BulkActions.vue'
import OfferCard from './lendingofferview/OfferCard.vue'
import LendingOfferView from './LendingOfferView.vue'

const getOffer = vi.fn()
vi.mock('@/api/lending', () => ({getOffer: (partnerId?: number) => getOffer(partnerId)}))
const listPartners = vi.fn()
vi.mock('@/api/federation', () => ({listPartners: () => listPartners()}))
vi.mock('@/api/federationGroups', () => ({
    overview: () => Promise.resolve({groups: [], waiting: []}),
    detail: () => Promise.resolve({members: []}),
}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({loaded: ref(true), hasPermission: () => true})}))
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

/** The offer page filters by its address, reads through a partner, and gathers rows for bulk changes. */
describe('LendingOfferView', () => {
    beforeEach(() => {
        query.filter.value = 'all'
        query.viewAs.value = ''
        getOffer.mockReset().mockResolvedValue([product(1, true), product(2, false)])
        listPartners.mockReset().mockResolvedValue([{partner: {id: 9}, partnerStationName: 'Nord'}])
    })

    it('reads the offer again after a change and the partners only once', async () => {
        const wrapper = await view()
        wrapper.findAllComponents(OfferCard)[0]!.vm.$emit('changed')
        await flushPromises()

        expect(getOffer).toHaveBeenCalledTimes(2)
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
        query.viewAs.value = '9'
        await flushPromises()
        expect(getOffer).toHaveBeenLastCalledWith(9)
    })

    it('gathers ticked rows for the bulk actions', async () => {
        const wrapper = await view()
        expect(wrapper.findComponent(BulkActions).exists()).toBe(false)

        wrapper.findAllComponents(OfferCard)[1]!.vm.$emit('toggle', 'inventory:2', true)
        await flushPromises()
        expect(wrapper.findComponent(BulkActions).props('rows').map((row: {key: string}) => row.key)).toEqual(['inventory:2'])
    })
})
