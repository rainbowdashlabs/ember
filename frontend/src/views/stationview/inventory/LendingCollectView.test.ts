/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {SetOffer} from '@/api/generated/schema'
import LendingCollectView from './LendingCollectView.vue'
import PartnerOffers from './lendingcollectview/PartnerOffers.vue'
import CollectedList from './lendingcollectview/CollectedList.vue'

const listKindOffers = vi.fn()
const createRequest = vi.fn()
const sendMessage = vi.fn()
const checkCollected = vi.fn()
const ownOffers = vi.fn()
const reservations = vi.fn()
const reserve = vi.fn()
const releaseReservation = vi.fn()

vi.mock('@/api', () => ({
    lending: {
        listKindOffers: (options: unknown) => listKindOffers(options),
        createRequest: (body: unknown) => createRequest(body),
        sendMessage: (id: number, text: string) => sendMessage(id, text),
    },
    equipment: {
        checkCollected: (...args: unknown[]) => checkCollected(...args),
        coverage: () => Promise.resolve([]),
        reservations: (...args: unknown[]) => reservations(...args),
        reserve: (...args: unknown[]) => reserve(...args),
        releaseReservation: (...args: unknown[]) => releaseReservation(...args),
    },
    events: {getEvent: () => Promise.resolve({name: 'Sommerfest'})},
}))
vi.mock('@/components/lending/catalogSource', () => ({
    ownStockForAppointment: (eventId: number, date: string) => ({
        key: `own-${eventId}-${date}`,
        listKindOffers: () => ownOffers(eventId, date),
        pictureUrl: () => '',
    }),
}))
vi.mock('vue-router', () => ({useRoute: () => ({query: {eventId: '3', date: '2030-06-12'}})}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const TENT: SetOffer = {
    inventoryId: 7, inventoryName: 'Fest', setId: 4, name: 'Zeltpaket', stationId: 'north', stationName: 'Nord',
    availableCount: 2, pictureKey: null,
    parts: [{artId: 3, itemId: null, quantity: 4, name: 'Bierbank'}, {artId: null, itemId: 14, quantity: 1, name: 'Lampe'}],
}

const BENCHES: SetOffer = {...TENT, setId: 5, name: 'Sitzgruppe', parts: [{artId: 3, itemId: null, quantity: 4, name: 'Bierbank'}]}

const OWN_BENCH = {inventoryId: 2, inventoryName: 'Bänke', artId: 9, artName: 'Bierbank', stationId: 'own', stationName: 'Hier',
    availableCount: 6, pictureKey: null, icon: null, color: null, homogeneous: false}

/** The offers of the partners, which come from the page's own source rather than one handed in. */
function partnerOffers(wrapper: ReturnType<typeof shallowMount>) {
    return wrapper.findAllComponents(PartnerOffers).find(panel => !panel.props('source'))!
}

/** The station's own offers for the appointment's date. */
function ownPanel(wrapper: ReturnType<typeof shallowMount>) {
    return wrapper.findAllComponents(PartnerOffers).find(panel => !!panel.props('source'))!
}

async function view() {
    const wrapper = shallowMount(LendingCollectView, {global: {plugins: [i18n], renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

/** Sets picked for an appointment are asked for as their parts, and the request names them first. */
describe('LendingCollectView', () => {
    beforeEach(() => {
        listKindOffers.mockReset().mockResolvedValue({offers: [], sets: [TENT, BENCHES], emptyReason: null})
        createRequest.mockReset().mockResolvedValue({request: {id: 41}})
        sendMessage.mockReset().mockResolvedValue({})
        checkCollected.mockReset().mockResolvedValue({lines: []})
        ownOffers.mockReset().mockResolvedValue({offers: [OWN_BENCH], sets: [], emptyReason: null})
        reservations.mockReset().mockResolvedValue([])
        reserve.mockReset().mockResolvedValue({})
        releaseReservation.mockReset().mockResolvedValue(undefined)
    })

    it('sends a picked set as the lines of its parts and names it in the first message', async () => {
        const wrapper = await view()
        expect(partnerOffers(wrapper).props('sets')).toEqual([TENT, BENCHES])

        partnerOffers(wrapper).vm.$emit('pickSet', TENT)
        await flushPromises()
        partnerOffers(wrapper).vm.$emit('pickSet', BENCHES)
        await flushPromises()
        expect(checkCollected.mock.calls.at(-1)![2]).toEqual([
            {owningStationId: 'north', inventoryId: 7, artId: 3, itemId: null, quantity: 8, needId: null},
            {owningStationId: 'north', inventoryId: 7, artId: null, itemId: 14, quantity: 1, needId: null},
        ])

        wrapper.findComponent(CollectedList).vm.$emit('send')
        await flushPromises()

        expect(createRequest).toHaveBeenCalledWith(expect.objectContaining({
            owningStationId: 'north',
            items: [
                {inventoryId: 7, itemId: null, artId: 3, quantity: 8, needId: null},
                {inventoryId: 7, itemId: 14, artId: null, quantity: 1, needId: null},
            ],
        }))
        expect(sendMessage).toHaveBeenCalledWith(41, '1x Zeltpaket, 1x Sitzgruppe')
    })

    it('shows that the first message did not arrive while the request went out', async () => {
        sendMessage.mockRejectedValue(new Error('offline'))
        const wrapper = await view()

        partnerOffers(wrapper).vm.$emit('pickSet', TENT)
        await flushPromises()
        wrapper.findComponent(CollectedList).vm.$emit('send')
        await flushPromises()

        expect(wrapper.find('[data-testid="collected-sent"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="collected-messages-missing"]').exists()).toBe(true)
    })

    it('turns the set off once every free set is picked, and forgets the sets of a station emptied', async () => {
        const wrapper = await view()
        const one = {...TENT, availableCount: 1}
        listKindOffers.mockResolvedValue({offers: [], sets: [one], emptyReason: null})
        const offers = () => partnerOffers(wrapper)

        offers().vm.$emit('pickSet', one)
        await flushPromises()
        expect(offers().props('canPick')(one)).toBe(false)

        for (const entry of wrapper.findComponent(CollectedList).props('entries')) {
            wrapper.findComponent(CollectedList).vm.$emit('remove', entry.key)
            await flushPromises()
        }
        expect(offers().props('canPick')(one)).toBe(true)
    })

    it('sends no first message for a list without sets', async () => {
        listKindOffers.mockResolvedValue({
            offers: [{inventoryId: 7, inventoryName: 'Fest', artId: 3, artName: 'Bierbank', stationId: 'north', stationName: 'Nord',
                availableCount: 4, pictureKey: null, icon: null, color: null, homogeneous: false}],
            sets: [], emptyReason: null,
        })
        const wrapper = await view()

        partnerOffers(wrapper).vm.$emit('pick', partnerOffers(wrapper).props('offers')[0])
        await flushPromises()
        wrapper.findComponent(CollectedList).vm.$emit('send')
        await flushPromises()

        expect(createRequest).toHaveBeenCalledTimes(1)
        expect(sendMessage).not.toHaveBeenCalled()
    })

    it('shows the own stock first and reserves it at once for the appointment', async () => {
        const wrapper = await view()
        const panels = wrapper.findAllComponents(PartnerOffers)
        expect(panels[0]!.props('source')).toBeTruthy()
        expect(ownPanel(wrapper).props('offers')).toEqual([OWN_BENCH])
        expect(ownOffers).toHaveBeenCalledWith(3, '2030-06-12')
        const readBefore = reservations.mock.calls.length

        ownPanel(wrapper).vm.$emit('pick', OWN_BENCH)
        await flushPromises()

        expect(reserve).toHaveBeenCalledWith(3, '2030-06-12', [{inventoryId: 2, artId: 9, quantity: 1, itemIds: null, needId: null}])
        expect(createRequest).not.toHaveBeenCalled()
        expect(reservations.mock.calls.length).toBeGreaterThan(readBefore)
    })

    it('reserves an own set whole, in one request', async () => {
        const wrapper = await view()

        ownPanel(wrapper).vm.$emit('pickSet', TENT)
        await flushPromises()

        expect(reserve).toHaveBeenCalledTimes(1)
        expect(reserve.mock.calls[0]![2]).toEqual([
            {inventoryId: 7, artId: 3, quantity: 4, itemIds: null, needId: null},
            {inventoryId: 7, artId: null, quantity: null, itemIds: [14], needId: null},
        ])
    })

    it('gives a reservation back from the list', async () => {
        const held = {id: 12, inventoryId: 2, inventoryName: 'Bänke', artId: 9, artName: 'Bierbank', quantity: 2, itemIds: [], eventDate: null}
        reservations.mockResolvedValue([held])
        const wrapper = await view()
        expect(wrapper.findComponent(CollectedList).props('reservations')).toEqual([held])

        wrapper.findComponent(CollectedList).vm.$emit('release', 12)
        await flushPromises()

        expect(releaseReservation).toHaveBeenCalledWith(3, 12)
    })
})
