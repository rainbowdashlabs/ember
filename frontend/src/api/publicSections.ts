/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {PublicSection, PublicSectionResponse, SiteOrderEntry} from '@/api/generated/schema'

/** The built-in pages of the public site the organisation can have, in their order. */
export async function listPublicSections(): Promise<PublicSectionResponse[]> {
    const res = await client.get<PublicSectionResponse[]>('/pages/site/sections')
    return res.data
}

/** Puts the top-level pages and the built-in pages into one order, top first. */
export async function saveSiteOrder(entries: SiteOrderEntry[]): Promise<void> {
    await client.put('/pages/site/order', {entries})
}

/** Gives a built-in page its own name, or its default name back where the name is empty. */
export async function renamePublicSection(section: PublicSection, title: string): Promise<void> {
    await client.put(`/pages/site/sections/${section}/title`, {title})
}

/** Shows a built-in page on the public site or hides it. */
export async function setPublicSectionShown(section: PublicSection, shown: boolean): Promise<void> {
    await client.put(`/pages/site/sections/${section}/shown`, {shown})
}
