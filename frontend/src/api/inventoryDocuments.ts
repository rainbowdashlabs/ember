/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {InventoryAttachment} from '@/api/generated/schema'

/**
 * Where the documents of an inventory as a whole are kept. Documents are kept at addresses of their own: the
 * inventory's, a kind's, a piece's (which lists the piece's own, its kind's and its inventory's together) and a
 * member's own piece; every call below takes such an address, so one set serves all of them.
 */
export function inventoryDocumentsAt(inventoryId: number): string {
    return `/inventories/${inventoryId}/attachments`
}

/** Where the documents of a kind are kept. */
export function kindDocumentsAt(inventoryId: number, artId: number): string {
    return `/inventories/${inventoryId}/arts/${artId}/attachments`
}

/** Where a piece's documents are kept, and where everything the piece shows is read. */
export function pieceDocumentsAt(itemId: number): string {
    return `/inventory-items/${itemId}/attachments`
}

/** Where a member reads the documents of a piece handed to them. */
export function myPieceDocumentsAt(itemId: number): string {
    return `/my-inventory-items/${itemId}/attachments`
}

export async function listDocuments(at: string): Promise<InventoryAttachment[]> {
    const res = await client.get<InventoryAttachment[]>(at)
    return res.data
}

export async function attachDocument(
    at: string, fileId: number, label: string | null, internal: boolean): Promise<InventoryAttachment> {
    const res = await client.post<InventoryAttachment>(at, {fileId, label, internal})
    return res.data
}

export async function updateDocument(
    at: string,
    attachmentId: number,
    label: string | null,
    internal: boolean,
    sharedInLending?: boolean,
    sharedPublicly?: boolean,
): Promise<void> {
    await client.put(`${at}/${attachmentId}`, {label, internal, sharedInLending, sharedPublicly})
}

export async function reorderDocuments(at: string, attachmentIds: number[]): Promise<void> {
    await client.put(`${at}/order`, {attachmentIds})
}

export async function detachDocument(at: string, attachmentId: number): Promise<void> {
    await client.delete(`${at}/${attachmentId}`)
}

/** Where the file of a document is fetched. */
export function documentFileUrl(at: string, attachmentId: number): string {
    return `${at}/${attachmentId}/file`
}

/** Where the picture of a document is fetched, at the width the tile showing it wants. */
export function documentPictureUrl(at: string, attachmentId: number, width: number): string {
    return `${at}/${attachmentId}/picture?w=${width}`
}

/** How many documents each kind of an inventory has, as the reader sees them, by kind. */
export async function kindDocumentCounts(inventoryId: number): Promise<Record<number, number>> {
    const res = await client.get<Record<number, number>>(`/inventories/${inventoryId}/attachment-counts`)
    return res.data
}
