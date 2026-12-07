/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {CellContentType} from '@/api/generated/schema'
import {STATION_LOGO} from '@/components/content/blockeditor/blockImage'

/**
 * Whether rows show a picture of a media library, rather than only the logo of the station a letter is
 * drawn at, in any block, those stacked in a column included. A letter keeps such a picture as its own
 * only where it comes from its own owner's library.
 *
 * @param rows the rows, as saved or as the editor holds them
 * @returns whether a picture block names a file of a library
 */
export function showsLibraryPictures(rows: unknown): boolean {
    if (Array.isArray(rows)) return rows.some(showsLibraryPictures)
    if (!rows || typeof rows !== 'object') return false
    const block = rows as {contentType?: unknown, content?: unknown}
    if (block.contentType === CellContentType.IMAGE && block.content !== STATION_LOGO && block.content !== '') return true
    return Object.values(rows).some(showsLibraryPictures)
}
