/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {
    InventoryType,
    ItemCustody,
    ItemOwner,
    MovementParty,
    MovementPurpose,
    MovementState,
    StepActor,
    StepSubject,
    type MovementResponse,
    type MyInventoryItem,
    type RequiredInventoryItem,
} from '@/api/generated/schema'

/** A piece the member holds with nothing about it out of the ordinary. */
function piece(fields: Pick<MyInventoryItem, 'id' | 'inventoryId' | 'inventoryName' | 'name'> & Partial<MyInventoryItem>): MyInventoryItem {
    return {
        color: null, custody: ItemCustody.WITH_MEMBER, icon: null, internalId: null, inventoryHomogeneous: true,
        lostAt: null, lostNote: null, lostNoteBy: null, movement: null,
        ownerClusterId: null, ownerKind: ItemOwner.STATION, sizeId: null, sizeName: null, lastContainerId: null, ...fields,
    }
}

const helmet = piece({id: 1, inventoryId: 1, inventoryName: 'Helme', name: 'Helm', sizeName: 'M', sizeId: 2, internalId: 'INV-0001'})
const lostHelmet = piece({
    id: 2, inventoryId: 1, inventoryName: 'Helme', name: 'Helm', sizeName: 'S', sizeId: 1, internalId: 'INV-0003',
    custody: ItemCustody.LOST, lostAt: '2026-05-01T08:00:00Z',
})
const jacket = piece({
    id: 3, inventoryId: 2, inventoryName: 'Jacken', name: 'Jacke', sizeName: 'L', sizeId: 3, internalId: 'INV-0015',
    movement: {id: 1, state: 'OPEN', reachedStepLabel: 'Tausch angefordert', currentStepActor: 'STATION', ownerKind: 'STATION', ownerName: null},
})

/** Two helmets, one of them lost, and a jacket that is already being exchanged. */
export const items: MyInventoryItem[] = [helmet, lostHelmet, jacket]

/** Two jackets are required and one is held, so the jacket block shows one gap. */
export const requirements: RequiredInventoryItem[] = [{
    inventoryId: 2, inventoryName: 'Jacken', inventoryType: InventoryType.INTERNAL, requiredQuantity: 2, assignedQuantity: 1,
    inExchangeQuantity: 0, hasSizes: false, homogeneous: true, sizes: [],
}]

/** A planned hand-out of a second helmet, picked off the shelf and waiting for the station to hand it over. */
export const incoming: MovementResponse[] = [{
    actionable: true, belongsOnAnotherFlow: false, orderId: null, closedAt: null, closeReason: null, color: null,
    createdAt: '2026-05-02T08:00:00Z', currentStepActor: StepActor.STATION, currentStepCustody: ItemCustody.WITH_MEMBER,
    currentStepLabel: 'Ausgegeben', currentStepSubject: StepSubject.INCOMING, icon: null, id: 12,
    incomingItemId: 4, incomingItemName: 'Helm', inventoryId: 1, inventoryName: 'Helme', inventoryType: InventoryType.INTERNAL,
    itemId: null, itemInternalId: null, itemName: null, itemSizeName: null, itemStillWithMember: false, memberId: 1,
    memberIdentity: null, memberName: null, newSizeId: null, newSizeName: null, oldSizeId: null, oldSizeName: null,
    ownerAnswersHere: true, ownerClusterId: null, ownerKind: ItemOwner.STATION, ownerName: null, party: MovementParty.MEMBER,
    purpose: MovementPurpose.ISSUE, reachedStepLabel: 'Ausgabe geplant', reason: '', state: MovementState.OPEN,
    updatedAt: '2026-05-02T08:00:00Z',
}]
