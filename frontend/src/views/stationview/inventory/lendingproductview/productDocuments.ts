/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {listProductDocuments, productDocumentFileUrl} from '@/api/lending'
import type {RemoteLendingDocument} from '@/api/generated/schema'
import type {RemoteAttachmentReader} from '@/components/attachments/attachment'

/**
 * The documents a lending partner shows with one of its products, narrowed to those a part of the page shows:
 * the kinds' documents on the product page, one piece's in its panel.
 *
 * @param stationUid  the lending partner
 * @param inventoryId the partner's inventory the product is
 * @param shows       whether a document belongs to this part of the page
 * @param sourceOf    the mark a document carries, such as the name of its kind, where the part mixes several
 */
export function productDocumentReader(
    stationUid: string,
    inventoryId: number,
    shows: (document: RemoteLendingDocument) => boolean,
    sourceOf?: (document: RemoteLendingDocument) => string | null,
): RemoteAttachmentReader<RemoteLendingDocument> {
    return {
        list: async () => (await listProductDocuments(stationUid, inventoryId)).filter(shows),
        fileUrl: documentId => productDocumentFileUrl(stationUid, inventoryId, documentId),
        sourceOf,
    }
}
