/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {
    InventoryAttachmentLevel,
    LendingDocumentOwner,
    type InventoryAttachment,
    type RemoteLendingDocument,
} from '@/api/generated/schema'
import type {AttachmentReader, RemoteAttachmentReader} from '@/components/attachments/attachment'
import {documentMarks} from '@/components/inventory/inventoryDocuments'

type Translate = (key: string) => string

function sample(
    id: number, level: InventoryAttachmentLevel, label: string, fileName: string, extra: Partial<InventoryAttachment> = {},
): InventoryAttachment {
    return {
        id, level, ownerId: 1, fileId: id, label, internal: false, sharedInLending: false, sharedPublicly: false, sortOrder: id,
        createdAt: '2026-11-02T08:00:00Z', fileName, mimeType: 'application/pdf', fileSize: 184_320 * id,
        contentHash: `sample-${id}`, ...extra,
    }
}

/** The documents a ladder shows on its page in the help: its own test certificate, its kind's manual, its inventory's rules. */
export function samplePieceDocuments(t: Translate): InventoryAttachment[] {
    return [
        sample(1, InventoryAttachmentLevel.PIECE, t('helpCenter.inventoryDocuments.certificate'), 'pruefbericht-2026.pdf'),
        sample(2, InventoryAttachmentLevel.KIND, t('helpCenter.inventoryDocuments.manual'), 'steckleiter-anleitung.pdf',
            {sharedInLending: true}),
        sample(3, InventoryAttachmentLevel.INVENTORY, t('helpCenter.inventoryDocuments.rules'), 'geraeteraum-regeln.pdf'),
    ]
}

/** The documents of an inventory as a whole, as its page shows them in the help, one of them internal. */
export function sampleInventoryDocuments(t: Translate): InventoryAttachment[] {
    return [
        sample(3, InventoryAttachmentLevel.INVENTORY, t('helpCenter.inventoryDocuments.rules'), 'geraeteraum-regeln.pdf'),
        sample(5, InventoryAttachmentLevel.INVENTORY, t('helpCenter.inventoryDocuments.supplierList'), 'lieferanten.pdf',
            {internal: true}),
    ]
}

/** The documents of a jacket handed to a member, as the member's documents dialog shows them in the help. */
export function sampleMemberDocuments(t: Translate): InventoryAttachment[] {
    return [
        sample(6, InventoryAttachmentLevel.KIND, t('helpCenter.inventoryDocuments.careLabel'), 'pflegehinweise.pdf'),
    ]
}

/** The documents of one kind as the kind's documents dialog shows them in the help. */
export function sampleKindDocuments(t: Translate): InventoryAttachment[] {
    return [
        sample(2, InventoryAttachmentLevel.KIND, t('helpCenter.inventoryDocuments.manual'), 'steckleiter-anleitung.pdf',
            {sharedInLending: true}),
        sample(4, InventoryAttachmentLevel.KIND, t('helpCenter.inventoryDocuments.testInstructions'), 'pruefanweisung.pdf'),
    ]
}

/**
 * A reader handing out fixed sample documents. With a translator it marks them like the piece page marks its
 * kind's and inventory's; without one it marks nothing, like the inventory page.
 */
export function sampleReader(documents: InventoryAttachment[], t?: Translate): AttachmentReader<InventoryAttachment> {
    const marks = t ? documentMarks(t) : null
    return {
        list: async () => documents,
        fileUrl: () => '',
        pictureUrl: () => '',
        sourceOf: marks ? document => document.level === InventoryAttachmentLevel.KIND ? marks.kind
            : document.level === InventoryAttachmentLevel.INVENTORY ? marks.inventory : null : undefined,
    }
}

/** A reader handing out what a lending partner shows with a kind, for the product page in the help. */
export function sampleLendingReader(t: Translate, kindName: string): RemoteAttachmentReader<RemoteLendingDocument> {
    const shown: RemoteLendingDocument[] = [{
        id: 2, owner: LendingDocumentOwner.KIND, ownerId: 1, name: t('helpCenter.inventoryDocuments.manual'),
        fileName: 'steckleiter-anleitung.pdf', mimeType: 'application/pdf', fileSize: 368_640,
    }]
    return {list: async () => shown, fileUrl: () => '', sourceOf: () => kindName}
}
