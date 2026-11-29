/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import {createScopedCrudResource} from './crud'
import {uploadFile} from './upload'
import type {InventorySet, PictureResponse, SetRequest} from './generated/schema'
import {prepareImageUpload} from '@/util/imageUpload'

const sets = createScopedCrudResource<InventorySet, SetRequest, SetRequest>(
    (inventoryId: number) => `/inventories/${inventoryId}/sets`,
)

/** The sets of gear an inventory offers for lending, in their order. */
export const listSets = sets.list
export const createSet = sets.create
export const updateSet = sets.update
export const deleteSet = sets.remove

/** Sends a new photo for a set, shrunk in the browser first, and answers with its key. */
export async function uploadSetPicture(inventoryId: number, setId: number, file: File): Promise<string> {
    const answer = await uploadFile<PictureResponse>(
        `/inventories/${inventoryId}/sets/${setId}/picture`, {image: await prepareImageUpload(file)}, 'put')
    return answer.pictureKey
}

export async function removeSetPicture(inventoryId: number, setId: number): Promise<void> {
    await client.delete(`/inventories/${inventoryId}/sets/${setId}/picture`)
}
