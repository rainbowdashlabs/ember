/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {InventoryAttachmentLevel, type InventoryAttachment} from '@/api/generated/schema'
import {kindDocumentsAt, pieceDocumentsAt} from '@/api/inventoryDocuments'
import {documentPort, documentReader} from './inventoryDocuments'

const client = vi.hoisted(() => ({get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn()}))
vi.mock('@/api/client', () => ({default: client}))

function document(id: number, level: InventoryAttachmentLevel): InventoryAttachment {
    return {
        id, level, ownerId: 1, fileId: 40, label: null, internal: false, sharedInLending: false, sharedPublicly: false, sortOrder: 0,
        createdAt: '2026-12-07T10:00:00Z', fileName: 'a.pdf', mimeType: 'application/pdf', fileSize: 8, contentHash: 'h',
    }
}

/** Every address takes the same calls, and a piece's list marks what comes from its kind and its inventory. */
describe('inventoryDocuments', () => {
    it('writes the documents of a kind at the kind\'s address', async () => {
        client.post.mockResolvedValue({data: document(5, InventoryAttachmentLevel.KIND)})
        const port = documentPort(kindDocumentsAt(2, 9))

        await port.attach(40, null, true)
        await port.update(5, 'Anleitung', false)
        await port.reorder([5])
        await port.detach(5)

        expect(client.post).toHaveBeenCalledWith('/inventories/2/arts/9/attachments', {fileId: 40, label: null, internal: true})
        expect(client.put).toHaveBeenCalledWith('/inventories/2/arts/9/attachments/5', {label: 'Anleitung', internal: false})
        expect(client.put).toHaveBeenCalledWith('/inventories/2/arts/9/attachments/order', {attachmentIds: [5]})
        expect(client.delete).toHaveBeenCalledWith('/inventories/2/arts/9/attachments/5')
    })

    it('reads a piece\'s documents, marking its kind\'s and its inventory\'s, and keeps the levels asked for', async () => {
        client.get.mockResolvedValue({data: [
            document(1, InventoryAttachmentLevel.PIECE),
            document(2, InventoryAttachmentLevel.KIND),
            document(3, InventoryAttachmentLevel.INVENTORY),
        ]})
        const marks = {kind: 'Art', inventory: 'Inventar'}
        const all = documentReader(pieceDocumentsAt(7), marks)
        const inherited = documentReader(pieceDocumentsAt(7), marks, [InventoryAttachmentLevel.KIND, InventoryAttachmentLevel.INVENTORY])

        const listed = await all.list()
        expect(listed.map(found => all.sourceOf?.(found))).toEqual([null, 'Art', 'Inventar'])
        expect((await inherited.list()).map(found => found.id)).toEqual([2, 3])
        expect(all.fileUrl(3)).toBe('/inventory-items/7/attachments/3/file')
        expect(all.pictureUrl(3, 192)).toBe('/inventory-items/7/attachments/3/picture?w=192')
        expect(documentReader(pieceDocumentsAt(7)).sourceOf).toBeUndefined()
    })

    it('lists and writes only the levels a port is made for', async () => {
        client.get.mockResolvedValue({data: [
            document(1, InventoryAttachmentLevel.PIECE),
            document(2, InventoryAttachmentLevel.KIND),
        ]})

        const own = await documentPort(pieceDocumentsAt(7), [InventoryAttachmentLevel.PIECE]).list()

        expect(own.map(found => found.id)).toEqual([1])
    })
})
