/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import {
    TemplateFinanceKind,
    type DocumentTemplateResponse,
    type LibraryEntry,
    type PreviewResponse,
} from './generated/schema'

const LIBRARY = '/document-template-library'

/** The key of the library entry that draws each kind of document about no member. */
const KEY_OF_KIND: Partial<Record<TemplateFinanceKind, string>> = {
    [TemplateFinanceKind.RENTAL_AGREEMENT]: 'rental-agreement',
    [TemplateFinanceKind.INVOICE]: 'invoice',
    [TemplateFinanceKind.DONATION_RECEIPT]: 'donation-receipt',
    [TemplateFinanceKind.COLLECTIVE_RECEIPT]: 'collective-receipt',
}

/** @return the key of the library entry of a kind, or null where the library holds none of it */
export function libraryKeyOf(kind: TemplateFinanceKind): string | null {
    return KEY_OF_KIND[kind] ?? null
}

/** The templates of the library, with whether the reader may load each and whether its kind is in use already. */
export async function libraryEntries(): Promise<LibraryEntry[]> {
    const res = await client.get<LibraryEntry[]>(LIBRARY)
    return res.data
}

/** Draws an entry of the library with made-up values, before it is loaded. */
export async function previewLibraryEntry(key: string): Promise<PreviewResponse> {
    const res = await client.post<PreviewResponse>(`${LIBRARY}/${encodeURIComponent(key)}/preview`)
    return res.data
}

/** Loads an entry of the library as a new template of the station, archived where its kind is in use already. */
export async function loadLibraryEntry(key: string): Promise<DocumentTemplateResponse> {
    const res = await client.post<DocumentTemplateResponse>(`${LIBRARY}/${encodeURIComponent(key)}`)
    return res.data
}
