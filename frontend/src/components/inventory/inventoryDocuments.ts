/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {
    attachDocument,
    detachDocument,
    documentFileUrl,
    documentPictureUrl,
    listDocuments,
    reorderDocuments,
    updateDocument,
} from '@/api/inventoryDocuments'
import {InventoryAttachmentLevel, type InventoryAttachment} from '@/api/generated/schema'
import type {AttachmentPort, AttachmentReader} from '@/components/attachments/attachment'

/**
 * The documents kept at one address, as the shared editing card writes them.
 *
 * @param at     the address, from `inventoryDocumentsAt`, `kindDocumentsAt` or `pieceDocumentsAt`
 * @param levels the levels the card lists and writes, all where left out; a piece's address lists its kind's
 *               and its inventory's documents too, which are written at their own addresses
 */
export function documentPort(at: string, levels?: readonly InventoryAttachmentLevel[]): AttachmentPort<InventoryAttachment> {
    return {
        list: async () => ofLevels(await listDocuments(at), levels),
        attach: (fileId, label, internal) => attachDocument(at, fileId, label, internal),
        update: (attachmentId, label, internal, sharedInLending, sharedPublicly) =>
            updateDocument(at, attachmentId, label, internal, sharedInLending, sharedPublicly),
        reorder: attachmentIds => reorderDocuments(at, attachmentIds),
        detach: attachmentId => detachDocument(at, attachmentId),
    }
}

/** The marks a piece's list puts on the documents of its kind and its inventory. */
export interface DocumentMarks {
    kind: string
    inventory: string
}

/**
 * The documents read at one address, as the shared reading panel lists them.
 *
 * @param at     the address
 * @param marks  the marks of a kind's and an inventory's documents, where the list mixes them with a piece's
 * @param levels the levels the list shows, all where left out
 */
export function documentReader(
    at: string, marks?: DocumentMarks, levels?: readonly InventoryAttachmentLevel[]): AttachmentReader<InventoryAttachment> {
    return {
        list: async () => ofLevels(await listDocuments(at), levels),
        fileUrl: attachmentId => documentFileUrl(at, attachmentId),
        pictureUrl: (attachmentId, width) => documentPictureUrl(at, attachmentId, width),
        sourceOf: marks ? document => markOf(document, marks) : undefined,
    }
}

/**
 * The marks a piece's list puts on the documents of its kind and its inventory, in the reader's language.
 *
 * @param t the translator
 */
export function documentMarks(t: (key: string) => string): DocumentMarks {
    return {kind: t('inventory.documents.kindMark'), inventory: t('inventory.documents.inventoryMark')}
}

function ofLevels(documents: InventoryAttachment[], levels?: readonly InventoryAttachmentLevel[]): InventoryAttachment[] {
    return levels ? documents.filter(document => levels.includes(document.level)) : documents
}

function markOf(document: InventoryAttachment, marks: DocumentMarks): string | null {
    switch (document.level) {
        case InventoryAttachmentLevel.KIND:
            return marks.kind
        case InventoryAttachmentLevel.INVENTORY:
            return marks.inventory
        default:
            return null
    }
}
