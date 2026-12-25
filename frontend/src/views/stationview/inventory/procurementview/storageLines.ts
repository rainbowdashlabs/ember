/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {StorageProcurementLine} from '@/api/generated/schema'

/** The most pieces one line may ask for, as the server allows. */
export const MAX_QUANTITY = 100

/**
 * One line of pieces bought for storage while it is being typed: a size, how many, and what one piece cost.
 *
 * @property key          tells the lines apart while they are added and removed
 * @property sizeId       the size as the menu holds it, empty for none
 * @property quantity     how many pieces, empty while the field is cleared
 * @property priceCents   what one piece cost, null while no price is typed
 * @property priceInvalid whether the price field holds text that is no amount
 */
export interface StorageLineDraft {
    key: number
    sizeId: string
    quantity: number | undefined
    priceCents: number | null
    priceInvalid: boolean
}

/**
 * A fresh line for one piece of no particular size and no price yet.
 *
 * @param existing the lines it joins, whose keys it does not repeat
 */
export function newStorageLine(existing: StorageLineDraft[] = []): StorageLineDraft {
    const key = existing.reduce((highest, line) => Math.max(highest, line.key), -1) + 1
    return {key, sizeId: '', quantity: 1, priceCents: null, priceInvalid: false}
}

/** Whether a line can be sent: a whole number of pieces within the limit and a price that is an amount or none. */
export function storageLineValid(line: StorageLineDraft): boolean {
    const quantity = line.quantity
    return quantity !== undefined
        && Number.isInteger(quantity)
        && quantity >= 1
        && quantity <= MAX_QUANTITY
        && !line.priceInvalid
        && (line.priceCents === null || line.priceCents >= 0)
}

/** How many pieces all lines ask for together, counting only lines that can be sent. */
export function storagePieceCount(lines: StorageLineDraft[]): number {
    return lines.filter(storageLineValid).reduce((sum, line) => sum + (line.quantity ?? 0), 0)
}

/** The lines as the server takes them. */
export function storageLinesToRequest(lines: StorageLineDraft[]): StorageProcurementLine[] {
    return lines.map(line => ({
        sizeId: line.sizeId ? Number(line.sizeId) : undefined,
        quantity: line.quantity ?? 0,
        priceCents: line.priceCents ?? undefined,
    }))
}
