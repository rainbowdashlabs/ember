/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {PublicSection, type PublicPageSummary} from '@/api/generated/schema'
import {sidebarItems} from './sidebarItems'

function page(id: number, sortOrder: number): PublicPageSummary {
    return {id, sortOrder, parentId: null, title: `Seite ${id}`, slug: `s${id}`, path: `s${id}`} as PublicPageSummary
}

describe('sidebarItems', () => {
    it('lists own pages and built-in pages in the order the organisation gave them', () => {
        const items = sidebarItems(
            [page(1, 2), page(2, 0)],
            [
                {section: PublicSection.SEAL, title: null, sortOrder: 1},
                {section: PublicSection.BLOG, title: 'Neues', sortOrder: 1_000_000},
            ],
        )

        expect(items.map(item => item.key)).toEqual(['page-2', 'section-SEAL', 'page-1', 'section-BLOG'])
    })

    it('puts a page before a built-in page that shares its place', () => {
        const items = sidebarItems([page(1, 3)], [{section: PublicSection.CALENDAR, title: null, sortOrder: 3}])

        expect(items.map(item => item.key)).toEqual(['page-1', 'section-CALENDAR'])
    })
})
