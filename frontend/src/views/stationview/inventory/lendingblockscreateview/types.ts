/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {BlockCover, CoverKind, CoverPiece} from '@/components/inventory/blockCover'

/** One inventory the block being written covers, with what of it it holds back. */
export interface BlockEntry {
  inventoryId: number
  inventoryName: string
  cover: BlockCover
  kinds: CoverKind[]
  /** The pieces free to choose. */
  pieces: CoverPiece[]
  loadingItems: boolean
}
