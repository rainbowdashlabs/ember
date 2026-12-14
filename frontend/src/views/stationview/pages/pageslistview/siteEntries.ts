/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {PublicSectionResponse, SiteOrderEntry, StationPage} from '@/api/generated/schema'
import {moveWithin} from '@/util/reorder'

/** One row of the page list: a page at its depth in the tree, or a built-in page of the public site. */
export type SiteEntry =
    | {kind: 'page', page: StationPage, depth: number}
    | {kind: 'section', section: PublicSectionResponse}

/** A key that tells pages and built-in pages apart in one list. */
export function siteEntryKey(entry: SiteEntry): string {
    return entry.kind === 'page' ? `page-${entry.page.id}` : `section-${entry.section.section}`
}

/** Whether the entry stands at the top of the tree, where pages and built-in pages share one order. */
export function isTopLevel(entry: SiteEntry): boolean {
    return entry.kind === 'section' || entry.page.parentId == null
}

/**
 * The page list as rows: the top-level pages and the built-in pages in their shared order, each page followed by
 * the pages under it in theirs.
 *
 * @param pages    every page of the organisation
 * @param sections the built-in pages it can have
 */
export function siteEntries(pages: StationPage[], sections: PublicSectionResponse[]): SiteEntry[] {
    const children = new Map<number, StationPage[]>()
    for (const page of pages) {
        if (page.parentId == null) continue
        children.set(page.parentId, [...(children.get(page.parentId) ?? []), page])
    }
    const bySortOrder = (a: StationPage, b: StationPage) => a.sortOrder - b.sortOrder || a.id - b.id

    const result: SiteEntry[] = []
    function walk(page: StationPage, depth: number) {
        result.push({kind: 'page', page, depth})
        for (const child of [...(children.get(page.id) ?? [])].sort(bySortOrder)) walk(child, depth + 1)
    }

    const top: Array<{order: number, tie: number, entry: () => void}> = [
        ...pages.filter(page => page.parentId == null)
            .map(page => ({order: page.sortOrder, tie: page.id, entry: () => walk(page, 0)})),
        ...sections.map(section => ({
            order: section.sortOrder,
            tie: Number.MAX_SAFE_INTEGER,
            entry: () => result.push({kind: 'section', section}),
        })),
    ]
    top.sort((a, b) => a.order - b.order || a.tie - b.tie).forEach(item => item.entry())
    return result
}

/**
 * The order of the top level after a row was dragged, or null where the drag moved a page under another page:
 * those keep their place below their parent.
 *
 * @param entries the rows before the drag
 * @param from    where the dragged row stood
 * @param to      where it was dropped
 */
export function topLevelOrderAfterMove(entries: SiteEntry[], from: number, to: number): SiteOrderEntry[] | null {
    const dragged = entries[from]
    if (!dragged || !isTopLevel(dragged)) return null
    return moveWithin(entries, from, to)
        .filter(isTopLevel)
        .map(entry => entry.kind === 'page' ? {pageId: entry.page.id} : {section: entry.section.section})
}
