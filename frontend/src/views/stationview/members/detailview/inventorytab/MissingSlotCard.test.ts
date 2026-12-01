/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {describe, expect, it} from 'vitest'
import type {ProcurementResponse} from '@/api/generated/schema'
import MissingSlotCard from './MissingSlotCard.vue'

/** A piece the member is owed: handed out, ordered, or standing for the order that fills it. */
describe('MissingSlotCard', () => {
    it('offers an order beside the hand-out where one may be placed', async () => {
        const card = await mountSuspended(MissingSlotCard, {props: {inventoryName: 'Helm', canHandOut: true, canProcure: true}})
        await card.find('[data-testid="gap-procure"]').trigger('click')
        expect(card.emitted('procure')).toHaveLength(1)

        const withoutRight = await mountSuspended(MissingSlotCard, {props: {inventoryName: 'Helm', canHandOut: true}})
        expect(withoutRight.find('[data-testid="gap-procure"]').exists()).toBe(false)
    })

    it('leads to the order filling the gap instead of offering another', async () => {
        const order = {id: 12, orderedAt: '2026-11-30T08:00:00Z'} as ProcurementResponse
        const card = await mountSuspended(MissingSlotCard, {props: {inventoryName: 'Helm', canHandOut: true, canProcure: true, order}})
        expect(card.find('[data-testid="gap-order"]').attributes('href')).toBe('/station/inventory/procurement?entry=12')
        expect(card.find('[data-testid="gap-order"]').text()).toBe('Beschaffung bestellt')
        expect(card.find('[data-testid="gap-procure"]').exists()).toBe(false)
    })
})
