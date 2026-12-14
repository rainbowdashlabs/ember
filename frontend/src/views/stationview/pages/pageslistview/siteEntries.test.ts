/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {PublicSection, type PublicSectionResponse, type StationPage} from '@/api/generated/schema'
import {siteEntries, siteEntryKey, topLevelOrderAfterMove} from './siteEntries'

function page(id: number, sortOrder: number, parentId: number | null = null): StationPage {
    return {id, sortOrder, parentId, title: `Seite ${id}`, slug: `seite-${id}`} as StationPage
}

function section(name: PublicSection, sortOrder: number): PublicSectionResponse {
    return {section: name, title: null, sortOrder, shown: true, hideable: true, canSwitch: true}
}

describe('siteEntries', () => {
    it('puts pages and built-in pages into one order and each page above the pages under it', () => {
        const entries = siteEntries(
            [page(1, 2), page(2, 0), page(3, 0, 1)],
            [section(PublicSection.CALENDAR, 1), section(PublicSection.BLOG, 1_000_000)],
        )

        expect(entries.map(siteEntryKey)).toEqual([
            'page-2', 'section-CALENDAR', 'page-1', 'page-3', 'section-BLOG',
        ])
        expect(entries[3]).toMatchObject({kind: 'page', depth: 1})
    })

    it('orders the top level after a drag and leaves a dragged child page where it was', () => {
        const entries = siteEntries([page(1, 0), page(2, 2), page(3, 0, 1)], [section(PublicSection.CALENDAR, 1)])

        expect(topLevelOrderAfterMove(entries, 3, 0)).toEqual([
            {pageId: 2}, {pageId: 1}, {section: PublicSection.CALENDAR},
        ])
        expect(topLevelOrderAfterMove(entries, 1, 3)).toBeNull()
    })

    it('moves a built-in page among the pages, and a parent page keeps the pages under it', () => {
        const entries = siteEntries([page(1, 0), page(2, 2), page(3, 0, 1)], [section(PublicSection.CALENDAR, 1)])

        expect(topLevelOrderAfterMove(entries, 2, 0)).toEqual([
            {section: PublicSection.CALENDAR}, {pageId: 1}, {pageId: 2},
        ])

        const order = topLevelOrderAfterMove(entries, 0, 3)!
        const places = new Map(order.map((entry, index) => [entry.pageId ?? entry.section, index]))
        const moved = siteEntries(
            [page(1, places.get(1)!), page(2, places.get(2)!), page(3, 0, 1)],
            [section(PublicSection.CALENDAR, places.get(PublicSection.CALENDAR)!)],
        )
        expect(moved.map(siteEntryKey)).toEqual(['section-CALENDAR', 'page-2', 'page-1', 'page-3'])
    })
})
