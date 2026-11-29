/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** One block inside a group: the inventory it is in and what of it it holds back. */
export interface BlockLine {
  blockId: number
  inventoryName: string
  /** The kind it covers, or null where it covers the inventory or names pieces. */
  kindName: string | null
  /** The pieces it holds back by name, each with its number where it has one; empty for none. */
  pieces: string[]
  /** How many pieces it holds back, or null for all it covers. */
  quantity: number | null
  /** How many there are to hold back now, for a number; null otherwise. */
  stock: number | null
}

/** Blocks sharing a date range and a reason, shown and lifted as one. */
export interface GroupedBlock {
  key: string
  blockFrom: string
  blockTo: string
  reason: string
  isFullBlock: boolean
  lines: BlockLine[]
  blockIds: number[]
}
