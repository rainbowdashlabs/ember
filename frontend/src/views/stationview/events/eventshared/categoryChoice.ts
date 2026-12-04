/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {EventCategory} from '@/api/generated/schema'

/** The categories an appointment or event group can be filed under by the reader, and whether one is a must. */
export interface CategoryChoice {
    categories: EventCategory[]
    /** Whether filing under no category is not offered, which holds for a manager of categories. */
    required: boolean
}

/**
 * What the reader may file under. Whoever edits every appointment picks any category or none; a manager
 * of categories picks only among theirs and has to pick one, as the server allows nothing else.
 *
 * @param categories  the station's categories
 * @param editsEvery  whether the reader edits every appointment
 * @param managedIds  the categories the reader manages
 */
export function categoryChoice(
    categories: readonly EventCategory[],
    editsEvery: boolean,
    managedIds: readonly number[],
): CategoryChoice {
    if (editsEvery) return {categories: [...categories], required: false}
    return {categories: categories.filter(category => managedIds.includes(category.id)), required: true}
}

/**
 * The category a form holds once it fits the choice: kept where it may be chosen, otherwise the first one
 * the reader may choose, which is how a template's or a copied appointment's other category gets replaced.
 * Whoever may file under any category keeps whatever the form holds, and so does a form with nothing to
 * choose from.
 *
 * @param current the category the form holds, as the select writes it, empty for none
 * @param choice  what the reader may choose
 */
export function fittingCategory(current: string, choice: CategoryChoice): string {
    if (!choice.required) return current
    if (choice.categories.some(category => String(category.id) === current)) return current
    const first = choice.categories[0]
    return first ? String(first.id) : current
}
