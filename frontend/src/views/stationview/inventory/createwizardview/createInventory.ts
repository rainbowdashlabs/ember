/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {inventory, inventoryArts, inventoryFields} from '@/api'
import {fieldCreateRequest} from '@/components/inventory/fields/drafts'
import {requirementRequest} from '../requirementsview/types'
import {keepsSizes, type InventoryWizardAnswers} from './inventoryWizard'

/** A part of a new inventory that is created after the inventory itself. */
export const InventoryParts = {
    SIZES: 'sizes',
    ARTS: 'arts',
    FIELDS: 'fields',
    REQUIREMENTS: 'requirements',
} as const

export type InventoryPart = (typeof InventoryParts)[keyof typeof InventoryParts]

/** An inventory that exists, with the part of it that could not be created. */
export interface PartlyCreatedInventory {
    inventoryId: number
    part: InventoryPart
}

/** How creating went once the inventory itself exists. */
export interface InventoryCreation {
    inventoryId: number
    /** The part that could not be created in full, or null where everything is there. */
    failedPart: InventoryPart | null
    /** What went wrong with that part. */
    error: unknown
}

/**
 * Creates the inventory the wizard's answers describe, then its sizes, kinds with their fields, its own
 * fields and its requirements, in that order and through the routes the editor uses.
 *
 * <p>Creating the inventory itself failing throws, since nothing exists yet and the reader may simply try
 * again. Once it exists a failing part stops the rest and is reported instead of thrown: the inventory is
 * there, and a reader told plainly that creating failed would create it a second time.
 */
export async function createInventoryFromAnswers(answers: InventoryWizardAnswers): Promise<InventoryCreation> {
    const created = await inventory.createInventory(inventory.inventoryCreateRequest({
        name: answers.name,
        owner: answers.owner,
        hasSizes: keepsSizes(answers),
        homogeneous: answers.homogeneous,
        icon: answers.icon,
        color: answers.color,
    }))
    const inventoryId = created.id

    const parts: [InventoryPart, () => Promise<void>][] = [
        [InventoryParts.SIZES, async () => {
            if (keepsSizes(answers)) await inventory.createSizes(inventoryId, answers.sizes)
        }],
        [InventoryParts.ARTS, async () => {
            if (answers.homogeneous) return
            for (const [position, art] of answers.arts.entries()) {
                const saved = await inventoryArts.createArt(inventoryId, inventoryArts.artRequest(art, position))
                for (const field of art.fields) {
                    await inventoryFields.createField(inventoryId, fieldCreateRequest(field, saved.id))
                }
            }
        }],
        [InventoryParts.FIELDS, async () => {
            for (const field of answers.fields) {
                await inventoryFields.createField(inventoryId, fieldCreateRequest(field))
            }
        }],
        [InventoryParts.REQUIREMENTS, async () => {
            if (!answers.homogeneous) return
            for (const requirement of answers.requirements) {
                await inventory.createRequirement(requirementRequest(requirement, inventoryId, requirement.quantity))
            }
        }],
    ]

    for (const [part, create] of parts) {
        try {
            await create()
        } catch (error) {
            return {inventoryId, failedPart: part, error}
        }
    }
    return {inventoryId, failedPart: null, error: null}
}
