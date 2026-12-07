/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, vi} from 'vitest'
import {LendingDocumentOwner, type RemoteLendingDocument} from '@/api/generated/schema'
import {productDocumentReader} from './productDocuments'

const listProductDocuments = vi.hoisted(() => vi.fn())
vi.mock('@/api/lending', async original => ({
    ...(await original<typeof import('@/api/lending')>()),
    listProductDocuments,
}))

function document(id: number, owner: LendingDocumentOwner, ownerId: number): RemoteLendingDocument {
    return {id, owner, ownerId, name: `Dokument ${id}`, fileName: `d-${id}.pdf`, mimeType: 'application/pdf', fileSize: 8}
}

/** A part of the lending product page lists only the partner's documents that belong to it. */
describe('productDocumentReader', () => {
    it('lists the documents a part of the page shows and fetches them through the partner', async () => {
        listProductDocuments.mockResolvedValue([
            document(1, LendingDocumentOwner.KIND, 3),
            document(2, LendingDocumentOwner.PIECE, 11),
            document(3, LendingDocumentOwner.PIECE, 12),
        ])
        const reader = productDocumentReader(
            'partner-uid', 7, found => found.owner === LendingDocumentOwner.PIECE && found.ownerId === 11)

        expect((await reader.list()).map(found => found.id)).toEqual([2])
        expect(listProductDocuments).toHaveBeenCalledWith('partner-uid', 7)
        expect(reader.fileUrl(2)).toBe('/federated/lending/products/partner-uid/7/documents/2/file')
    })
})
