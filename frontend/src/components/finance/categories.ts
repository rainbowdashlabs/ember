/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {CategoryDirection, type FinanceCategory} from '@/api/generated/schema'

/** The directions in the order every choice offers them: money coming in, going out, either way. */
export const CATEGORY_DIRECTION_ORDER: readonly CategoryDirection[] = [CategoryDirection.INCOME, CategoryDirection.EXPENSE, CategoryDirection.BOTH]

/** One category in its place in the tree: at the top, or one level below its parent. */
export interface CategoryNode {
    category: FinanceCategory
    depth: 0 | 1
    /** Whether categories sit below it, which keeps it from moving below another one. */
    hasChildren: boolean
}

/**
 * The categories as a tree read from top to bottom: each top-level category followed by the ones
 * below it, both in the order they came in. Categories go one level deep, so that is all the depth
 * there is. A category whose parent is not among them stands at the top rather than vanishing.
 *
 * @param categories the station's categories
 */
export function categoryTree(categories: readonly FinanceCategory[]): CategoryNode[] {
    const known = new Set(categories.map(category => category.id))
    const childrenOf = (id: number) => categories.filter(category => category.parentId === id)
    const isTop = (category: FinanceCategory) => category.parentId === null || !known.has(category.parentId)
    return categories.filter(isTop).flatMap(parent => {
        const children = childrenOf(parent.id)
        return [
            {category: parent, depth: 0 as const, hasChildren: children.length > 0},
            ...children.map(child => ({category: child, depth: 1 as const, hasChildren: false})),
        ]
    })
}

/**
 * The categories another one can be put below: those at the top that are in use, leaving out the
 * category itself. The category's current parent is always among them, archived or not, so a dialog
 * shows where it sits and saving it unchanged keeps it there.
 *
 * @param categories the station's categories
 * @param self       the category being placed, or nothing for a new one
 */
export function parentChoices(categories: readonly FinanceCategory[], self?: FinanceCategory | null): FinanceCategory[] {
    return categories.filter(category => category.parentId === null && category.id !== self?.id
        && (!category.archived || category.id === self?.parentId))
}
