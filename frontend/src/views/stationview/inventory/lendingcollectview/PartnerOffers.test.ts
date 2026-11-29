/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import type {SetOffer} from '@/api/generated/schema'
import PartnerOffers from './PartnerOffers.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const TENT: SetOffer = {
    inventoryId: 7, inventoryName: 'Fest', setId: 4, name: 'Zeltpaket', stationId: 'north', stationName: 'Nord',
    availableCount: 2, pictureKey: null, parts: [{artId: 3, itemId: null, quantity: 4, name: 'Bierbank'}],
}

function offers(canPick: boolean) {
    return mount(PartnerOffers, {props: {offers: [], sets: [TENT], emptyReason: null, canPick: () => canPick},
        global: {plugins: [i18n]}})
}

/** The partners' sets stand beside their kinds, each picked as a whole while it can be. */
describe('PartnerOffers', () => {
    it('lists a set with its contents instead of the empty text, and hands it on when picked', async () => {
        const view = offers(true)

        expect(view.find('[data-testid="offers-empty"]').exists()).toBe(false)
        expect(view.get('[data-testid="partner-set-offer"]').text()).toContain('4× Bierbank')
        await view.get('[data-testid="set-offer-add"]').trigger('click')
        expect(view.emitted('pickSet')).toEqual([[TENT]])
    })

    it('turns the button off where the set cannot be picked once more', () => {
        expect(offers(false).get('[data-testid="set-offer-add"]').attributes('disabled')).toBeDefined()
    })
})
