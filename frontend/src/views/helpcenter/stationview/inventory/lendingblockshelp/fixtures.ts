/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {GroupedBlock} from '@/views/stationview/inventory/lendingblocksview/types'

/** A block stopping all lending, one for a single inventory, and one holding back four helmets where only three are left, a kind of radios and four games, sorted by start as the screen sorts them. */
export const blockGroups: GroupedBlock[] = [
  {
    key: 'full',
    blockFrom: '2026-06-20',
    blockTo: '2026-06-22',
    reason: 'Stadtfest 2026',
    isFullBlock: true,
    lines: [],
    blockIds: [1],
  },
  {
    key: 'inventory',
    blockFrom: '2026-08-05',
    blockTo: '2026-08-07',
    reason: 'Wachenwettbewerb',
    isFullBlock: false,
    lines: [{blockId: 5, inventoryName: 'Stiefel', kindName: null, pieces: [], quantity: null, stock: null}],
    blockIds: [5],
  },
  {
    key: 'mixed',
    blockFrom: '2026-09-10',
    blockTo: '2026-09-11',
    reason: 'Jahreshauptübung',
    isFullBlock: false,
    lines: [
      {blockId: 2, inventoryName: 'Helme', kindName: null, pieces: [], quantity: 4, stock: 3},
      {blockId: 3, inventoryName: 'Funkgeräte', kindName: 'Motorola DP3441e', pieces: [], quantity: null, stock: null},
      {blockId: 4, inventoryName: 'Spiele', kindName: null, pieces: ['Catan', 'Uno', 'Twister', 'Memory'], quantity: null, stock: null},
    ],
    blockIds: [2, 3, 4],
  },
]
