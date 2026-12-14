/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {PublicPageSummary, PublicSectionLink} from '@/api/generated/schema'

/** One top-level entry of the public sidebar: an own page or a built-in page. */
export type SidebarItem =
    | {kind: 'page', key: string, order: number, page: PublicPageSummary}
    | {kind: 'section', key: string, order: number, link: PublicSectionLink}

/**
 * The organisation's own top-level pages and the built-in pages its site shows, in the one order it gave them,
 * pages before built-in pages where two share a place.
 *
 * @param pages    the top-level pages the sidebar lists, without the landing page
 * @param sections the built-in pages the site shows
 */
export function sidebarItems(pages: PublicPageSummary[], sections: PublicSectionLink[]): SidebarItem[] {
    const items: SidebarItem[] = [
        ...pages.map(page => ({kind: 'page' as const, key: `page-${page.id}`, order: page.sortOrder, page})),
        ...sections.map(link => ({kind: 'section' as const, key: `section-${link.section}`, order: link.sortOrder, link})),
    ]
    return items.sort((a, b) => a.order - b.order)
}
