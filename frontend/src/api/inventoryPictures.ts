/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import {uploadFile} from './upload'
import type {PictureResponse} from './generated/schema'
import {prepareImageUpload} from '@/util/imageUpload'

/**
 * The address of a photo with its key in it. Every photo is kept under a key that changes with each
 * upload, so a browser never shows a cached older photo after a new one was sent.
 *
 * <p>Every address here is relative to the API client, because the photos are fetched through it with the
 * session (`AuthImage`), and the client puts its own base path in front. An address that carried the base
 * path already reached the server with it twice and was not found.
 */
function withKey(path: string, pictureKey: string, size?: number): string {
    const params = new URLSearchParams({v: pictureKey})
    if (size) params.set('size', String(size))
    return `${path}?${params.toString()}`
}

/** Sends a new photo for an inventory, shrunk in the browser first, and answers with its key. */
export async function uploadInventoryPicture(inventoryId: number, file: File): Promise<string> {
    const answer = await uploadFile<PictureResponse>(
        `/inventories/${inventoryId}/picture`, {image: await prepareImageUpload(file)}, 'put')
    return answer.pictureKey
}

export async function removeInventoryPicture(inventoryId: number): Promise<void> {
    await client.delete(`/inventories/${inventoryId}/picture`)
}

/** Sends a new photo for a kind, shown on its pieces before the inventory's, and answers with its key. */
export async function uploadArtPicture(inventoryId: number, artId: number, file: File): Promise<string> {
    const answer = await uploadFile<PictureResponse>(
        `/inventories/${inventoryId}/arts/${artId}/picture`, {image: await prepareImageUpload(file)}, 'put')
    return answer.pictureKey
}

export async function uploadItemPicture(itemId: number, file: File): Promise<string> {
    const answer = await uploadFile<PictureResponse>(
        `/inventory-items/${itemId}/picture`, {image: await prepareImageUpload(file)}, 'put')
    return answer.pictureKey
}

export async function removeItemPicture(itemId: number): Promise<void> {
    await client.delete(`/inventory-items/${itemId}/picture`)
}

export async function removeArtPicture(inventoryId: number, artId: number): Promise<void> {
    await client.delete(`/inventories/${inventoryId}/arts/${artId}/picture`)
}

export function inventoryPictureUrl(inventoryId: number, pictureKey: string, size?: number): string {
    return withKey(`/inventories/${inventoryId}/picture`, pictureKey, size)
}

export function artPictureUrl(inventoryId: number, artId: number, pictureKey: string, size?: number): string {
    return withKey(`/inventories/${inventoryId}/arts/${artId}/picture`, pictureKey, size)
}

/**
 * The photo a piece is shown with. The key is the one the page resolved itself, the piece's own before
 * the kind's before the inventory's, which is what keeps the address changing whenever that photo does.
 */
export function itemPictureUrl(itemId: number, pictureKey: string, size?: number): string {
    return withKey(`/inventory-items/${itemId}/picture`, pictureKey, size)
}

/** A photo of one of this station's inventories or kinds by its key alone, for lists that carry only the key. */
export function pictureUrl(pictureKey: string, size?: number): string {
    const base = `/inventory-pictures/${encodeURIComponent(pictureKey)}`
    return size ? `${base}?size=${size}` : base
}

/**
 * The photo a partner station shows offered gear with, served from this instance's own copy. The
 * partner's key is part of the address, so a new photo there is a new address here.
 */
export function partnerPictureUrl(stationUid: string, pictureKey: string, size?: number): string {
    const base = `/federated/lending/pictures/${stationUid}/${encodeURIComponent(pictureKey)}`
    return size ? `${base}?size=${size}` : base
}
