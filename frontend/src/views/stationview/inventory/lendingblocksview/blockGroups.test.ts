/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {BlockScope, type BlockListing} from '@/api/generated/schema'
import {groupBlocks, kindInventories} from './blockGroups'

function listing(id: number, scope: BlockListing['scope'], inventoryId: number | null, extra: Partial<BlockListing['block']> = {},
                 pieces: string[] = [], stock: number | null = null, reason = 'Fest'): BlockListing {
  return {
    block: {id, stationId: 'hafenstadt', inventoryId, artId: null, itemIds: [], quantity: null, blockFrom: '2030-06-01', blockTo: '2030-06-02', reason, ...extra},
    scope,
    pieces: pieces.map((name, index) => ({blockId: id, itemId: index, artId: null, name, internalId: index === 0 ? null : `SP-${index}`})),
    stock,
  }
}

const names = {inventory: (id: number) => `Inventar ${id}`, kind: (id: number) => `Art ${id}`}

/** The block list groups blocks of one period and reason and shows what each holds back. */
describe('groupBlocks', () => {
  it('groups by period and reason and names the station, a kind, a number and pieces', () => {
    const groups = groupBlocks([
      listing(1, BlockScope.STATION, null),
      listing(2, BlockScope.KIND, 3, {artId: 7}),
      listing(3, BlockScope.PRODUCT, 4, {quantity: 4}, [], 3),
      listing(4, BlockScope.PIECES, 5, {itemIds: [1, 2]}, ['Catan', 'Uno']),
      listing(5, BlockScope.PRODUCT, 6, {}, [], null, 'Anderes'),
    ], names)

    expect(groups.map(group => group.blockIds)).toEqual([[1, 2, 3, 4], [5]])
    const [fest] = groups
    expect(fest!.isFullBlock).toBe(true)
    expect(fest!.lines).toEqual([
      {blockId: 2, inventoryName: 'Inventar 3', kindName: 'Art 7', pieces: [], quantity: null, stock: null},
      {blockId: 3, inventoryName: 'Inventar 4', kindName: null, pieces: [], quantity: 4, stock: 3},
      {blockId: 4, inventoryName: 'Inventar 5', kindName: null, pieces: ['Catan', 'Uno (SP-1)'], quantity: null, stock: null},
    ])
  })

  it('reads the kinds once per inventory', () => {
    expect(kindInventories([listing(1, BlockScope.KIND, 3, {artId: 7}), listing(2, BlockScope.KIND, 3, {artId: 8}), listing(3, BlockScope.PRODUCT, 4)])).toEqual([3])
  })
})
