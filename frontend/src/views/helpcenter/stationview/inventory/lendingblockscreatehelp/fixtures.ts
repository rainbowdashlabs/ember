/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Inventory} from '@/api/generated/schema'
import {wholeCover, type CoverPiece} from '@/components/inventory/blockCover'
import type {BlockEntry} from '@/views/stationview/inventory/lendingblockscreateview/types'

/** The period and reason of the block being written. */
export const blockPeriod = {from: '2026-06-20', to: '2026-06-22', reason: 'Stadtfest 2026'}

/** A free jacket in the station's store, as the scope picker lists it. */
function jacket(id: number, internalId: string): CoverPiece {
  return {id, name: 'Jacke', internalId, artId: null}
}

/**
 * One inventory blocked whole and one blocked piece by piece, with two of three jackets chosen.
 * Built per call, since an entry carries its own cover.
 */
export function blockEntries(): BlockEntry[] {
  return [
    {
      inventoryId: 1,
      inventoryName: 'Helme',
      cover: wholeCover(),
      kinds: [],
      pieces: [],
      loadingItems: false,
    },
    {
      inventoryId: 2,
      inventoryName: 'Jacken',
      cover: {mode: 'PIECES', artId: null, quantity: 1, itemIds: [10, 11]},
      kinds: [],
      pieces: [jacket(10, 'INV-0010'), jacket(11, 'INV-0011'), jacket(12, 'INV-0012')],
      loadingItems: false,
    },
  ]
}

/** The inventory still left to add. */
export const availableInventories: Inventory[] = [
  {
    borrowed: false,
    color: null,
    description: '',
    hasSizes: true,
    homogeneous: false,
    icon: null,
    id: 3,
    inventoryType: 'INTERNAL',
    name: 'Stiefel',
    pictureKey: null,
    stationId: 'hafenstadt',
  },
]
