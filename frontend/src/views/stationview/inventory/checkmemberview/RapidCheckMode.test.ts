/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {mount} from '@vue/test-utils'
import {afterEach, describe, expect, it} from 'vitest'
import {
    InventoryType,
    ItemCustody,
    ItemOwner,
    MovementState,
    StationModule,
    StepActor,
    type InventoryItem,
    type MovementStanding,
    type RequiredInventoryItem,
} from '@/api/generated/schema'
import RapidCheckMode from './RapidCheckMode.vue'
import {sessionWriter} from '@/util/sessionState'
import {createSessionInfo} from '@/test/mocks/factories'

const jackets: RequiredInventoryItem = {
    inventoryId: 1, inventoryName: 'Jacken', assignedQuantity: 1, requiredQuantity: 1, inExchangeQuantity: 0,
    hasSizes: false, homogeneous: true, inventoryType: InventoryType.INTERNAL, sizes: [],
}

const jacket: InventoryItem = {
    id: 5, inventoryId: 1, name: 'Jacke', internalId: 'INV-5', sizeId: null, artId: null, assignedTo: 1, containerId: null,
    custody: ItemCustody.WITH_MEMBER, custodyMovementId: null, custodyPartnerStationId: null, custodyStationId: null,
    loanRequestItemId: null, lostAt: null, lostNote: null, lostNoteBy: null, defectAt: null, defectNote: null, defectBy: null, lastContainerId: null, metadata: {fields: {}},
    ownerClusterId: null, ownerKind: ItemOwner.STATION, ownerStationId: null,
}

function walkOver(running: MovementStanding | null) {
    return mount(RapidCheckMode, {
        props: {
            uncheckedEntries: [{type: 'item', item: jacket, req: jackets, position: 1, total: 1}],
            availableForInventory: () => [],
            itemLabel: (item: InventoryItem) => item.name,
            sizeLabel: () => '',
            itemNotes: new Map<number, string>(),
            movementOf: () => running,
        },
    })
}

describe('RapidCheckMode', () => {
    it('says where a running exchange stands in the words of the movement list and offers no second one', () => {
        const wrapper = walkOver({
            id: 9, state: MovementState.OPEN, reachedStepLabel: 'Tausch angefordert', currentStepActor: StepActor.STATION,
            ownerKind: ItemOwner.STATION, ownerName: null,
        })

        expect(wrapper.find('[data-testid="movement-step"]').text()).toBe('Tausch angefordert')
        expect(wrapper.find('[data-testid="movement-turn"]').text()).toBe('Wartet auf: Organisation')
        expect(wrapper.find('[data-testid="rapid-exchange"]').exists()).toBe(false)
    })

    it('marks the piece in hand damaged as its own result', async () => {
        const view = walkOver(null)

        await view.get('[data-testid="rapid-damaged"]').trigger('click')

        expect(view.emitted('setResult')).toEqual([['DAMAGED']])
    })

    it('offers the swap where nothing runs on the piece', () => {
        const wrapper = walkOver(null)

        expect(wrapper.find('[data-testid="rapid-on-the-move"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="rapid-exchange"]').exists()).toBe(true)
    })

    describe('with the station\'s movements switched off', () => {
        afterEach(() => sessionWriter().setInfo(null))

        it('offers no swap, since a swap is a movement', () => {
            sessionWriter().setInfo(createSessionInfo({disabledModules: [StationModule.INVENTORY_MOVEMENTS]}))

            expect(walkOver(null).find('[data-testid="rapid-exchange"]').exists()).toBe(false)
        })
    })
})
