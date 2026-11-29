/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {BlockScope, type BlockListing} from '@/api/generated/schema'
import {blockPieceLabel} from '@/components/inventory/blockCover'
import type {GroupedBlock} from './types'

/** The names a block list shows for inventories and kinds it knows only by id. */
export interface BlockNames {
  inventory: (id: number) => string
  kind: (id: number) => string
}

/**
 * Blocks sharing a date range and a reason, shown as one, the earliest first. A block of the whole station
 * marks its group as stopping everything; every other block is a line naming its inventory and what of
 * it it holds back.
 */
export function groupBlocks(listings: readonly BlockListing[], names: BlockNames): GroupedBlock[] {
  const groups = new Map<string, GroupedBlock>()
  for (const {block, scope, pieces, stock} of listings) {
    const key = `${block.blockFrom}|${block.blockTo}|${block.reason}`
    let group = groups.get(key)
    if (!group) {
      group = {key, blockFrom: block.blockFrom, blockTo: block.blockTo, reason: block.reason, isFullBlock: false, lines: [], blockIds: []}
      groups.set(key, group)
    }
    group.blockIds.push(block.id)
    if (scope === BlockScope.STATION || block.inventoryId == null) {
      group.isFullBlock = true
      continue
    }
    group.lines.push({
      blockId: block.id,
      inventoryName: names.inventory(block.inventoryId),
      kindName: scope === BlockScope.KIND && block.artId != null ? names.kind(block.artId) : null,
      pieces: pieces.map(blockPieceLabel),
      quantity: block.quantity ?? null,
      stock: stock ?? null,
    })
  }
  return [...groups.values()].sort((a, b) => a.blockFrom.localeCompare(b.blockFrom))
}

/** The kinds the blocks cover, by the inventory they belong to, so their names are read once per inventory. */
export function kindInventories(listings: readonly BlockListing[]): number[] {
  return [...new Set(listings
      .filter(listing => listing.scope === BlockScope.KIND && listing.block.inventoryId != null)
      .map(listing => listing.block.inventoryId!))]
}
